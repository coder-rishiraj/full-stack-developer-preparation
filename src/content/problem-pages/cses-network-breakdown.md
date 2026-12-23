---
problemId: cses-network-breakdown
title: Network Breakdown
source: cses
sourceUrl: https://cses.fi/problemset/task/1677
difficulty: medium
patterns: [advanced-graphs, union-find, offline-queries, connected-components]
relatedLessons: [a8-union-find, a8-connected-components, a8-graph-representation]
companies: []
timeToSolve: 30
---

## 1. Problem restatement

A network has n computers and m connections. Computers that can send messages to each other, directly or over other computers, form a component. Now k connections break, one after the other. Nobody repairs them. After each breakdown, print how many components the network has.

**Example 1** (the CSES example)

- Input: `5 5 3`, then the connections `1 2`, `1 3`, `2 3`, `3 4`, `4 5`, then the breakdowns `3 4`, `2 3`, `4 5`.
- Output: `2 2 3`
- Why: without 3–4 the network falls into {1, 2, 3} and {4, 5}. Losing 2–3 changes nothing, because 2 and 3 still reach each other over 1. Without 4–5 there are {1, 2, 3}, {4} and {5}.

**Example 2** (an extra example)

- Input: `6 5 4`, then the connections `1 2`, `2 3`, `3 1`, `4 5`, `5 6`, then the breakdowns `2 1`, `6 5`, `3 2`, `4 5`.
- Output: `2 3 4 5`
- Why: there are two components at the start. The first breakdown leaves them whole. Each of the other three splits one.

**What the problem statement guarantees**

- 1 ≤ n ≤ 10^5, 1 ≤ m ≤ 2 · 10^5 and 1 ≤ k ≤ m.
- 1 ≤ a, b ≤ n.
- Each connection is between two different computers, and there is at most one connection between two computers.
- Time limit: 1 second (memory limit 512 MB).

Look at the first breakdown of Example 2. The connection is given as `1 2`, and the breakdown as `2 1`. The statement does not promise the same order.

## 2. Practice first: try it before reading on

The slow solution is easy to write. The fast one is hardly longer, but you have to look at the problem from an unusual side.

**How to practise**

1. Set a timer for 30 minutes and talk out loud.
2. Solve Example 1 by hand, breakdown by breakdown.
3. Write or describe a slow, correct solution. Count its steps for the largest input.
4. Ask which part of the task is hard, and whether you have to do it in that form.

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> By how much can the number of components change when one connection breaks? And by how much when one is added? Which of the two is easier to find out?

> [!HINT] Hint 2: the kind of tool you need
> There is a structure that merges groups very fast, but it cannot split them. You know all breakdowns before you have to print the first answer.

> [!HINT] Hint 3: almost the whole plan
> Start with the network after the last breakdown. Merge the two ends of every connection that never breaks, and count the groups. Then go through the breakdowns from the last to the first. Write down the current number of groups, then add the broken connection again. At the end, print the numbers in the right order.

**Check yourself before revealing the walkthrough**

- [ ] My program prints the right line for both examples
- [ ] It recognizes `2 1` as the connection `1 2`
- [ ] It writes down the number before it adds the connection back, and I can say why
- [ ] The number goes down only if two different groups were merged
- [ ] It handles 200,000 breakdowns

## 3. Interview script: understand the problem (≈3 min)

**Me:** After every breakdown I print the number of components. The breakdowns add up, right? The second answer is for a network without the first two connections.

**Interviewer:** Yes. Nothing is ever repaired.

**Me:** Is the network connected at the start?

**Interviewer:** Not necessarily. Some computers may have no connection at all.

**Me:** They count as components of their own, I assume. Then my second example starts with two components. Let me draw it.

```mermaid title="Example 2 before the first breakdown"
flowchart LR
    A((1)) --- B((2))
    B --- C((3))
    C --- A
    D((4)) --- E((5))
    E --- F((6))
```

**Me:** 2–1 breaks. They still reach each other over 3, so it stays at 2 components. Then 6–5: computer 6 is alone, 3 components. Then 3–2: now 2 is alone, because its other connection is gone already. 4. Then 4–5: 5 components. The answers are 2, 3, 4, 5.

**Interviewer:** Good. Did you notice how the breakdowns are written?

**Me:** The first one says `2 1`, and the connection was `1 2`. So I can't compare them as they are. I need the same name for both directions. Can the same connection break twice, or can a breakdown name one that doesn't exist?

**Interviewer:** No. Each breakdown names an existing connection that still works.

**Me:** Last question: may I read the whole input before I print the first answer? Or do I have to answer each breakdown before I see the next one?

**Interviewer:** Read everything first, if that helps you.

**Me:** I think it will.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| n ≤ 10^5, m ≤ 2 · 10^5 | One search over the network is cheap: about 5 · 10^5 steps. |
| k ≤ m, so up to 2 · 10^5 | One search *per breakdown* is about 10^11 steps. That is far too slow. |
| At most one connection between two computers | The pair of numbers is a name for the connection. |
| Each connection has two different ends | No loops. |
| Time limit 1 s | Up to 800,000 numbers come in, so I use `BufferedReader` and build one output string. `Scanner` and one print call per answer are slow. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| The network may be in several parts at the start | I count, and don't start from 1. |
| A breakdown may name the ends in either order | I build a name that ignores the order. |
| Each connection breaks at most once | Every breakdown really removes something. |
| I may read all breakdowns before I answer | I am free to work in a different order. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| The answers go into one line with spaces | The example and the stored official outputs look like this. |
| A space at the end of the line is fine | The checker compares numbers. |

### Edge cases I will keep in mind

- Two computers, written in the other order: `2 1 1` / `1 2` / `2 1`.
- A breakdown that splits nothing: `3 3 1` / `1 2` / `2 3` / `3 1` / `1 2`.
- Every connection breaks: `3 3 3` / `1 2` / `2 3` / `3 1` / `1 2` / `2 3` / `3 1`.
- Computers without any connection: `5 1 1` / `2 4` / `2 4`.
- A chain that breaks in the middle first: `4 3 3` / `1 2` / `2 3` / `3 4` / `2 3` / `1 2` / `3 4`.

## 4. Think out loud: from first idea to best solution

> "I can count components after each breakdown with a search. That is correct and much too slow. Then I notice that one breakdown adds at most one component. So I need only a yes or no: do the two ends still reach each other? That still needs a search. The other direction would be easy. If a connection is added, I merge two groups. And nobody forces me to go forwards."

### Approach 1: Count again after each breakdown (too slow)

#### What I say out loud

> "I store the network as neighbour lists and mark broken connections. After each breakdown I count the components from the start: go over all computers, and begin a search at each one I haven't seen. Every start is a new component."

#### Intuition

This follows the statement word by word. Counting components with searches is a standard step. The lesson [[a8-connected-components|Connected Components]] explains it. One search marks exactly one component, so the number of searches is the number of components.

A small problem is the name of a connection. The breakdown says `2 1`. I need the number of this connection, to mark it as broken. So I turn a pair into one number that is the same for both directions: smaller end times 1,000,000 plus larger end. For 1 and 2 this is 1,000,002, in both orders. A map leads from this key to the number of the connection.

#### Algorithm

1. Read the connections. Store each one in the lists of both ends, and its key in a map.
2. For each breakdown: find the number of the connection by its key, and mark it as broken.
3. Count the components with searches that skip broken connections. Append the count to the output.

#### Why it is correct

After breakdown i, exactly the first i connections of the list are marked. So the searches see the network as it is at that moment. A search from a computer visits exactly its component, and a computer that has been seen never starts a search. So each component is counted once.

#### Dry run

Example 2. Each pair of brackets is one search.

| Breakdown | Searches | Count |
|---|---|---|
| `2 1` | {1, 3, 2}, {4, 5, 6} | 2 |
| `6 5` | {1, 3, 2}, {4, 5}, {6} | 3 |
| `3 2` | {1, 3}, {2}, {4, 5}, {6} | 4 |
| `4 5` | {1, 3}, {2}, {4}, {5}, {6} | 5 |

It prints `2 3 4 5`. Computer 1 and 3 are found together four times, although nothing happens to them.

#### Java code

```java title="Approach 1: count again after each breakdown (only for small inputs)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.StringTokenizer;

public class Main {
    static BufferedReader in;
    static StringTokenizer st;

    public static void main(String[] args) throws IOException {
        in = new BufferedReader(new InputStreamReader(System.in));
        st = new StringTokenizer("");
        int n = nextInt(), m = nextInt(), k = nextInt();
        List<List<int[]>> links = new ArrayList<>();   // links.get(a): {neighbour, number of the connection}
        for (int c = 0; c <= n; c++) links.add(new ArrayList<>());
        Map<Long, Integer> number = new HashMap<>();
        for (int i = 0; i < m; i++) {
            int a = nextInt(), b = nextInt();
            links.get(a).add(new int[] {b, i});
            links.get(b).add(new int[] {a, i});
            number.put(key(a, b), i);
        }

        boolean[] broken = new boolean[m];
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < k; i++) {
            broken[number.get(key(nextInt(), nextInt()))] = true;
            out.append(countGroups(n, links, broken)).append(' ');
        }
        System.out.println(out);
    }

    /** One search per group, over the connections that still work. */
    static int countGroups(int n, List<List<int[]>> links, boolean[] broken) {
        boolean[] seen = new boolean[n + 1];
        int[] stack = new int[n];
        int groups = 0;
        for (int start = 1; start <= n; start++) {
            if (seen[start]) continue;
            groups++;                                  // no search has reached start: a new group
            int size = 0;
            stack[size++] = start;
            seen[start] = true;
            while (size > 0) {
                for (int[] link : links.get(stack[--size])) {
                    if (broken[link[1]] || seen[link[0]]) continue;
                    seen[link[0]] = true;
                    stack[size++] = link[0];
                }
            }
        }
        return groups;
    }

    /** The same number for "a b" and "b a". */
    static long key(int a, int b) {
        return Math.min(a, b) * 1_000_000L + Math.max(a, b);
    }

    static int nextInt() throws IOException {
        while (!st.hasMoreTokens()) st = new StringTokenizer(in.readLine());
        return Integer.parseInt(st.nextToken());
    }
}
```

#### Time complexity

**O(m + k · (n + m)).** One count visits n computers and reads all neighbour lists, 2m entries. For the largest input that is 5 · 10^5 steps per breakdown, and with k = 2 · 10^5 it becomes 10^11. The rough guide is 10^8 simple steps per second.

I counted for a chain in which every connection breaks. With n = 1,000, the program visits 999,000 computers. With n = 2,000 it visits 3,998,000. Twice the size, four times the work.

The map adds O(1) expected time per lookup, if the hash codes spread well.

#### Space complexity

**O(n + m)** for the lists and the map.

#### The bridge to the next approach

> "Each count starts from zero, although only one connection has changed. What can one breakdown do? If it splits a component, there are two parts, never three: every computer still reaches one of the two ends of the broken connection. So the count goes up by 0 or by 1.
>
> Then I don't need to count at all. I keep the number, and ask one question per breakdown: does a still reach b? All other components don't matter for that."

### Approach 2: Ask only whether the two ends still reach each other (too slow)

#### What I say out loud

> "I count the components once at the start. After each breakdown a–b, I start one search at a. If it finds b, there is a detour, and the number stays. If it doesn't, the component has fallen apart, and I add 1."

#### Intuition

Why can one breakdown create at most one new component? Take a computer c of the component. Before, it had a route to a. Follow this route. If it does not use the broken connection, c still reaches a. If it does, stop where the route first arrives at the broken connection. This is at a or at b. So every computer still reaches a or b, and there are at most two parts.

```text
        c still reaches a             c still reaches only b

   c - - - a     x     b           a     x     b - - - c
             broken                    broken
```

The search can stop as soon as it finds b. If there is a short detour, this is fast.

#### Algorithm

1. Read the network as in Approach 1. Count the components once.
2. For each breakdown `a b`: mark it, and search from a over working connections.
3. If the search ends without b, add 1 to the count. Append the count to the output.

A small trick saves time: `seen` stores the number of the search instead of true. Then it does not have to be cleared between two searches.

#### Why it is correct

If a still reaches b, nothing has changed: every route over a–b can use the detour. If not, the component has split into the part of a and the part of b, by the argument above. Other components are not touched. So the count is right after each breakdown if it was right before.

#### Dry run

Example 2. The first count gives 2: {1, 2, 3} and {4, 5, 6}.

| Breakdown | Search from the first end | Found the other end? | Count |
|---|---|---|---|
| `2 1` | 2, 3, then 1 | yes, over 3 | 2 |
| `6 5` | 6, and nothing else | no | 3 |
| `3 2` | 3, 1 | no | 4 |
| `4 5` | 4 | no | 5 |

It prints `2 3 4 5`.

#### Java code

```java title="Approach 2: ask only whether the ends still reach each other (only for small inputs)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.StringTokenizer;

public class Main {
    static BufferedReader in;
    static StringTokenizer st;

    public static void main(String[] args) throws IOException {
        in = new BufferedReader(new InputStreamReader(System.in));
        st = new StringTokenizer("");
        int n = nextInt(), m = nextInt(), k = nextInt();
        List<List<int[]>> links = new ArrayList<>();   // links.get(a): {neighbour, number of the connection}
        for (int c = 0; c <= n; c++) links.add(new ArrayList<>());
        Map<Long, Integer> number = new HashMap<>();
        for (int i = 0; i < m; i++) {
            int a = nextInt(), b = nextInt();
            links.get(a).add(new int[] {b, i});
            links.get(b).add(new int[] {a, i});
            number.put(key(a, b), i);
        }

        boolean[] broken = new boolean[m];
        int[] seen = new int[n + 1];                   // seen[c] = number of the last search that reached c
        int[] queue = new int[n];
        int groups = 0;
        for (int c = 1; c <= n; c++) {                 // the groups before the first breakdown
            if (seen[c] != 0) continue;
            groups++;
            reaches(c, 0, 1, links, broken, seen, queue);
        }
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < k; i++) {
            int a = nextInt(), b = nextInt();
            broken[number.get(key(a, b))] = true;
            if (!reaches(a, b, i + 2, links, broken, seen, queue)) groups++;      // the group fell apart
            out.append(groups).append(' ');
        }
        System.out.println(out);
    }

    /** Can start reach goal over working connections? Goal 0 does not exist, so then it visits the whole group. */
    static boolean reaches(int start, int goal, int search, List<List<int[]>> links, boolean[] broken,
                           int[] seen, int[] queue) {
        int size = 0;
        queue[size++] = start;
        seen[start] = search;
        for (int i = 0; i < size; i++) {
            for (int[] link : links.get(queue[i])) {
                int next = link[0];
                if (broken[link[1]] || seen[next] == search) continue;
                if (next == goal) return true;
                seen[next] = search;
                queue[size++] = next;
            }
        }
        return false;
    }

    /** The same number for "a b" and "b a". */
    static long key(int a, int b) {
        return Math.min(a, b) * 1_000_000L + Math.max(a, b);
    }

    static int nextInt() throws IOException {
        while (!st.hasMoreTokens()) st = new StringTokenizer(in.readLine());
        return Integer.parseInt(st.nextToken());
    }
}
```

#### Time complexity

**O(m + k · (n + m)) in the worst case**, the same as before. It is often much faster, but not always. Take a chain of n computers and break it from the far end, always naming the left computer first: each search goes through everything that is left. I counted 500,500 visited computers for n = 1,000 and 2,001,000 for n = 2,000. If the same chain breaks from the near end, there are only 1,999 and 3,999 visits.

#### Space complexity

**O(n + m)**, as before.

#### The bridge to the next approach

> "The question 'is there another route?' is the expensive part. To answer it I have to look for a route, and if there is none, I find out only after seeing the whole part.
>
> What about the opposite event? If a connection is *added*, the question is: are a and b in the same group already? That needs no route. If every group has a name, I compare two names. And if they differ, I merge the groups. There is a structure for exactly this. Its weakness is that it can't split groups.
>
> But I know all breakdowns in advance. If I play the film backwards, a breakdown becomes a repair. Splits become merges."

### Approach 3: Go backwards in time and merge (recommended)

#### What I say out loud

> "I start at the end, when all k connections are broken. I merge the ends of all connections that never break, with union-find, and count the groups. That's the last answer. Then I put the last broken connection back. If it joins two groups, there is one group less. That's the answer before. I go on until the first breakdown, and print the answers in the right order."

#### Intuition

Working on all questions together, in an order of my own choice, is called **offline**. The opposite, **online**, means that each answer is due before the next question is known.

The structure for merging is **union-find**. Each group is a small tree of pointers, and the computer at the top, the **root**, is the name of the group. `find(x)` walks up to the root. `union(a, b)` hangs one root below the other if they differ. [[cses-road-construction|Road Construction]] explains it in detail, and the lesson [[a8-union-find|Union-Find]] has the section on reversed deletions.

```text
Example 2

time      network                                 groups
-------------------------------------------------------------
end       1-3     2     4     5     6                5
          | put 4-5 back: joins two groups
          1-3     2     4-5   6                      4
          | put 3-2 back: joins two groups
          1-3-2   4-5   6                            3
          | put 6-5 back: joins two groups
          1-3-2   4-5-6                              2
          | put 2-1 back: same group already
start     1-3-2-1 4-5-6                              2
```

Read the numbers from the bottom to the top. The network *after* the first breakdown has 2 groups, after the second 3, then 4, then 5. The line at the bottom is the network before anything broke. It is not asked for.

That shows the order inside the loop. The state after breakdown i is the state **before** I put connection i back. So: first write down, then merge.

#### Algorithm

1. Read all connections and all breakdowns.
2. Turn each breakdown into a key that ignores the order of the ends. Sort the keys.
3. Every computer is a group: `groups = n`. For each connection whose key is not among the breakdowns, call `union`. If it merged two groups, subtract 1.
4. For i from k − 1 down to 0: `answer[i] = groups`, then `union` the ends of breakdown i.
5. Print `answer` from the first to the last.

#### Why it is correct

**Invariant:** before step i of the backward loop, union-find contains exactly the connections that work after breakdown i, and `groups` is the number of their components.

- **At the start:** after the last breakdown, the working connections are those that never break. These are the ones from step 3.
- **One step:** the networks after breakdown i − 1 and after breakdown i differ in one connection, number i. Putting it back turns one into the other. So the invariant holds for i − 1.
- **`groups` is right:** adding a connection between two groups makes them one. Adding one inside a group changes nothing. `union` treats these two cases in exactly this way.

So `answer[i]` is written at the moment when `groups` belongs to breakdown i.

**The 30-second version to say to the interviewer:**

> "Union-find can add connections but not remove them. All breakdowns are known, so I process them backwards, and each removal becomes an addition. I begin with the connections that survive everything. Then, for i from last to first, the current number of groups is the answer after breakdown i. After writing it down, I put connection i back. Each connection is merged once, so it's almost linear, plus the sorting for matching the pairs."

#### Dry run

Example 2. The keys of the breakdowns, sorted, are 1000002, 2000003, 4000005, 5000006. Only the connection `3 1` is not among them. It is merged first: 1 hangs below 3, and `groups` is 5.

| i | Breakdown | `answer[i]` | Roots of the ends | What `union` does | groups | Parents of 1 … 6 |
|---|---|---|---|---|---|---|
| | | | | start | 5 | 3, 2, 3, 4, 5, 6 |
| 3 | `4 5` | 5 | 4 and 5 | 5 goes below 4 | 4 | 3, 2, 3, 4, 4, 6 |
| 2 | `3 2` | 4 | 3 and 2 | 2 goes below 3, the larger group | 3 | 3, 3, 3, 4, 4, 6 |
| 1 | `6 5` | 3 | 6 and 4 | 6 goes below 4, the larger group | 2 | 3, 3, 3, 4, 4, 4 |
| 0 | `2 1` | 2 | 3 and 3 | same root, nothing | 2 | unchanged |

`answer` is `[2, 3, 4, 5]`. It prints `2 3 4 5`.

#### Java code

```java title="Approach 3: go backwards in time and merge (recommended)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.Arrays;
import java.util.StringTokenizer;

public class Main {
    static BufferedReader in;
    static StringTokenizer st;
    static int[] parent;
    static int[] size;
    static int groups;

    public static void main(String[] args) throws IOException {
        in = new BufferedReader(new InputStreamReader(System.in));
        st = new StringTokenizer("");
        int n = nextInt(), m = nextInt(), k = nextInt();
        int[] a = new int[m], b = new int[m];
        for (int i = 0; i < m; i++) {
            a[i] = nextInt();
            b[i] = nextInt();
        }
        int[] c = new int[k], d = new int[k];          // the breakdowns, in the order of the input
        long[] breaks = new long[k];                   // the same as keys, sorted for searching
        for (int i = 0; i < k; i++) {
            c[i] = nextInt();
            d[i] = nextInt();
            breaks[i] = key(c[i], d[i]);
        }
        Arrays.sort(breaks);

        parent = new int[n + 1];
        size = new int[n + 1];
        for (int x = 1; x <= n; x++) {
            parent[x] = x;
            size[x] = 1;
        }
        groups = n;
        for (int i = 0; i < m; i++) {                  // the network after the last breakdown
            if (Arrays.binarySearch(breaks, key(a[i], b[i])) < 0) union(a[i], b[i]);
        }

        int[] answer = new int[k];
        for (int i = k - 1; i >= 0; i--) {
            answer[i] = groups;                        // first the state after breakdown i ...
            union(c[i], d[i]);                         // ... then undo breakdown i
        }
        StringBuilder out = new StringBuilder();
        for (int value : answer) out.append(value).append(' ');
        System.out.println(out);
    }

    /** The same number for "a b" and "b a". */
    static long key(int a, int b) {
        return Math.min(a, b) * 1_000_000L + Math.max(a, b);
    }

    /** The representative of the group of x. Shortens the path on the way. */
    static int find(int x) {
        while (parent[x] != x) {
            parent[x] = parent[parent[x]];
            x = parent[x];
        }
        return x;
    }

    /** Joins the groups of a and b. If they were two groups, there is one group less. */
    static void union(int a, int b) {
        int ra = find(a), rb = find(b);
        if (ra == rb) return;
        if (size[ra] < size[rb]) {
            int t = ra;
            ra = rb;
            rb = t;
        }
        parent[rb] = ra;                               // the smaller group goes below the larger one
        size[ra] += size[rb];
        groups--;
    }

    static int nextInt() throws IOException {
        while (!st.hasMoreTokens()) st = new StringTokenizer(in.readLine());
        return Integer.parseInt(st.nextToken());
    }
}
```

#### Time complexity

**O((m + k) · log k + (n + m) · α(n)).** Sorting k keys takes O(k log k). Each of the m connections is looked up with a binary search, O(log k). Then each connection is merged exactly once, before the loop or in it. α is the inverse Ackermann function, at most 4 in practice.

In numbers: 200,000 lookups with at most 18 comparisons are 3.6 · 10^6 steps, and the sort is of the same size. For a random network with n = 100,000 and m = k = 200,000, all calls of `find` together followed 291,663 pointers. Reading the input is the slowest part.

#### Space complexity

**O(n + m)**: the connections and breakdowns must be stored, because they are used in a different order than they arrive. Union-find needs two arrays with n + 1 numbers.

## 5. Comparison table

n = computers, m = connections, k = breakdowns. α is the inverse Ackermann function. Approaches 1 and 2 use a hash map with m lookups at O(1) expected time each, if the hash codes spread well.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Count again after each breakdown | O(k · (n + m)) | O(k · (n + m)), about 10^11 | O(n + m) |
| 2. Ask whether the ends still reach each other | O(k · (n + m)) | O(k · (n + m)), often much less | O(n + m) |
| 3. Go backwards and merge | O((m + k) log k + (n + m) α(n)) | the same, nothing depends on chance | O(n + m) |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Count again after each breakdown | Follows the statement; easy to trust | Repeats the whole work every time | To check other programs, or for a handful of breakdowns |
| 2. Ask whether the ends still reach each other | Works online; stops early if there is a detour | A real split costs a full search of one part | If answers are due at once and components are small |
| 3. Go backwards and merge | Almost linear; short | Needs all breakdowns in advance | The answer |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 3. Tell the first two in one minute. The sentence "a breakdown adds 0 or 1" is useful for all of them.

**Is it optimal?** Nearly. Every program has to read essentially all n + m + k numbers in the worst case, so Ω(m + k) is a lower bound. The sort adds a factor of log k. A hash set would remove it on average, but the sort is fast enough here and has no bad inputs.

**When another one is better in practice:** if the breakdowns arrive live, going backwards is impossible. Then Approach 2 is an honest start.

**Where to stop:** when the backward loop and the matching of pairs are explained. Replacing the sort is not worth interview time.

## 7. Interview script: code it and test it

### What I say while coding

> "I have to store the connections and the breakdowns, since I use them later and in another order."

> "`key` takes the smaller end first, so `2 1` and `1 2` get the same number. The multiplication uses `1_000_000L`. With an `int`, 99,999 times a million would overflow."

> "I sort `breaks`, but not `c` and `d`. The order of the breakdowns is the time, and I still need it. The sorted keys are only for looking up."

> "`binarySearch` returns a negative number if the key is missing. These connections never break, so I merge them now."

> "In the loop, the answer comes first, then the merge."

> "`groups--` stands behind the check for equal roots. A connection inside a group must not count."

### Testing out loud

**Example 1 (normal case):** the connections `1 2` and `1 3` never break. After them there are 3 groups: {1, 2, 3}, {4}, {5}. Backwards: `answer[2]` = 3, then 4–5 merges, 2 groups. `answer[1]` = 2, then 2–3 changes nothing. `answer[0]` = 2, then 3–4 merges. Prints `2 2 3`. Correct.

**Example 2:** see the dry run. Prints `2 3 4 5`. Correct.

**Two computers, other order:** `2 1 1` / `1 2` / `2 1`. Both keys are 1000002, so the connection is recognized as broken. 2 groups. Prints `2`. Correct.

**A breakdown that splits nothing:** the triangle with one breakdown. 2–3 and 3–1 are merged first, so there is 1 group. Prints `1`. Correct.

**Every connection breaks:** the triangle with three breakdowns. No connection is left, 3 groups. Backwards: 3, then 3–1 merges; 2, then 2–3 merges; 1. Prints `1 2 3`. Correct.

**Computers without a connection:** `5 1 1` / `2 4` / `2 4`. 5 groups. Prints `5`. Correct.

**A chain that breaks in the middle first:** nothing is left at the end, 4 groups. Backwards: 4, 3, 2. Prints `2 3 4`. Correct.

**Official tests:** all three approaches give the right answers for the 6 CSES tests stored with this site. These are small, with up to 10 computers. In one of them, a breakdown names the ends in the other order. My own largest tests for Approach 3 have 100,000 computers and 200,000 connections, which all break.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 4 min | Breakdowns add up, order of the ends, may I read everything first? |
| Slow ideas | 6 min | Count again, then "0 or 1", then one search |
| Backwards | 6 min | Why merging is easier than splitting; write down first, then merge |
| Code | 10 min | Keys, union-find, two loops |
| Trace | 5 min | Example 2 from the end to the start |
| Challenges and follow-ups | 12 min | Online version, repairs, largest component |
| Reserve | 2 min | |

**Where the time should go:** into the question whether you may answer offline. It decides which solution is possible. Ask it early, and say why you ask.

**If you get stuck:**

1. Say what is hard: splitting a group. Then ask what would be easy.
2. Draw the network after the last breakdown. Its answer is easy to count. Then ask how to get the answer before.
3. If matching the pairs costs too much time, use a `HashSet<Long>` with the keys and mention the sort later.

## 9. Interviewer challenges

### About the idea

#### Why can't union-find remove a connection?

**What they are testing:** whether you know the limits of the structure, not only its strengths.

**How to reason:** ask what the structure still knows after some merges.

**What I say:** "It stores which computers are in one group, but not why. Take a triangle. After three calls of `union`, there are two pointers to one root. The third connection left no trace at all. If I now remove one of the three, the group must stay. In a chain of three computers the pointers can look the same, and there the group must split. So the same pointers would need two different answers."

**Nuance:** *undoing the latest merge* is possible, if I keep a list of changes and don't shorten paths in `find`. That is called rollback. It doesn't allow me to remove any connection I like.

#### Why is the answer written down before the merge, and not after it?

**What they are testing:** the most common mistake with reversed time.

**How to reason:** say in words which network belongs to `answer[i]`.

**What I say:** "`answer[i]` is the number after breakdown i, so connection i must still be missing. If I merge first, I get the network before breakdown i. In Example 1 that prints `1 2 2` instead of `2 2 3`. I tried it. All numbers move by one place."

**Nuance:** some variants of the problem ask for the number *before* each breakdown. Then merging first is right.

#### What if the same connection were listed twice among the breakdowns?

**What they are testing:** whether you know where you use the guarantee.

**How to reason:** go backwards and look at the second entry in time. It would bring the connection back too early.

**What I say:** "Then my loop would be wrong. Take the chain 1–2–3 and the breakdowns `1 2` and `1 2` again. The right answers are 2 and 2. My program puts 1–2 back at the later entry and prints `1 2`. To be safe, I'd let only the first breakdown of a connection count, and give the later ones the answer before them."

**Nuance:** only Approach 1 survives such an input. It marks the connection as broken twice, which does no harm. Approach 2 prints `2 3`, because its second search fails again and it adds 1 a second time.

### About the code

#### Why do you sort the keys instead of using a `HashSet`?

**What they are testing:** whether you think about boxing and bad inputs.

**How to reason:** compare the two costs, then look for a weak point.

**What I say:** "Both work. The set has O(1) lookups on average if the hash codes spread well, but it stores an object per key. The sorted `long[]` has no objects, and it has a guaranteed O(log k). There is also a trap: with the key `(long) a << 32 | b`, the hash code in Java is `a ^ b`. If the pairs are 2–3, 4–5, 6–7 and so on, `a ^ b` is always 1. Then 49,999 different keys have the same hash code."

**Nuance:** current Java versions turn a crowded bucket into a balanced tree, which helps for `Long` keys. That is how `HashMap` is implemented, and not a promise. Multiplying instead of shifting, as in my `key`, avoids this pattern.

## 10. Follow-up questions the interviewer might ask

**"Print the size of the largest component as well."**
Union-find knows the sizes. Going backwards, groups only grow, so I keep a maximum and update it at each merge. The value is written down together with the number of groups. Same time and space.

**"Broken connections can be repaired. The whole list of events is known."**
Then going backwards does not help, because there are removals in both directions. Each connection works during some intervals of time. Put these intervals into a tree over the time, and walk through it with a union-find that can undo its latest merges. With q events this takes O((m + q) · log q · log n) time and O(n + (m + q) · log q) space. This is [[cses-dynamic-connectivity|Dynamic Connectivity]].

**"The answers are needed at once, before the next breakdown is known."**
Start with Approach 2: O(n + m) per breakdown in the worst case. Searching from both ends in turns, one step each, stops when the smaller part is finished. That helps if the splits are uneven. There are structures with much better guarantees, but they are too long for an interview.

**"For a given pair of computers, after which breakdown do they lose contact?"**
Go backwards and look for the moment when their roots become equal: they lose contact at that breakdown. For one pair, check it after each merge, O(k · α(n)). For many pairs, give each connection the time when it breaks, and look for the route whose earliest breakdown is as late as possible. That is the idea behind [[cses-new-roads-queries|New Roads Queries]], with time running the other way.

**"The breakdowns depend on a level: at level x, all connections weaker than x break."**
Sort the connections by strength and merge from the strongest to the weakest. The levels then take the place of the time: O(m log m) time, O(n + m) space. [[cses-transfer-speeds-sum|Transfer Speeds Sum]] works like this.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Trying to teach union-find to split.** The information is gone. Change the order of the work instead.
- **Starting with the full network.** The backward loop must start with the connections that never break. If everything is merged at the beginning, the loop has nothing left to do.
- **Thinking that each breakdown adds a component.** A connection inside a circle can break without any effect. Example 1 has one.

### Implementation mistakes

> [!MISTAKE] Comparing the pairs in the order in which they are written
> With the key `a * 1_000_000 + b`, the breakdown `2 1` does not match the connection `1 2`. So this connection is merged at the start, as if it never broke. Example 2 then prints `2 2 2 3` instead of `2 3 4 5`. Example 1 still prints the right answer, because its breakdowns have the same order as the connections (both verified).

- **Merging before writing down.** Example 1 prints `1 2 2` (verified).
- **Subtracting 1 for every connection.** Example 1 prints `1 2 3`: the connection 2–3 lies inside a group, and is counted all the same (verified).
- **Searching in keys that are not sorted.** `Arrays.binarySearch` gives no error then, only wrong results. Example 1 prints `1 1 2` (verified).
- **Printing in the order of the calculation.** The loop runs backwards, so the answers must be stored first. Otherwise Example 1 prints `3 2 2` (verified).

## 12. Pattern recognition

**The pattern:** a structure supports adding but not removing, and all removals are known. Then reverse the time, so that every removal becomes an addition.

**Signals in the problem statement:**

- "Breaks", "is deleted", "is removed", and after each step a number about components.
- Nothing is repaired, so the network only loses connections.
- All events are in the input, and nothing says that you must answer at once.
- n, m and k around 10^5, so one search per event is too slow.

**Related problems in this list:**

- [[cses-road-construction|Road Construction]]: the same question with connections that are added. No reversal is needed.
- [[cses-transfer-speeds-sum|Transfer Speeds Sum]]: the order of the merges comes from the speeds.
- [[cses-dynamic-connectivity|Dynamic Connectivity]]: connections are added and removed.
- [[cses-new-roads-queries|New Roads Queries]]: at which time do two cities become connected?
- [[cses-list-removals|List Removals]]: removals from a list, where a different structure can do them directly.

**Takeaway:** if removing is hard and adding is easy, start at the end.

## 13. 60-second revision card

**Key insight:** played backwards, every breakdown is a new connection, and union-find can handle that.

**Invariant:** before step i of the backward loop, union-find holds exactly the connections that work after breakdown i.

**Complexity:** O((m + k) log k + (n + m) α(n)) time, O(n + m) space.

**Code skeleton:**

```java title="Network Breakdown, backwards"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.Arrays;
import java.util.StringTokenizer;

public class Main {
    static int[] parent, size;
    static int groups;

    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        StringTokenizer st = new StringTokenizer(in.readLine());
        int n = Integer.parseInt(st.nextToken()), m = Integer.parseInt(st.nextToken());
        int k = Integer.parseInt(st.nextToken());
        int[][] all = read(in, m), breakdown = read(in, k);
        long[] breaks = new long[k];
        for (int i = 0; i < k; i++) breaks[i] = key(breakdown[i]);
        Arrays.sort(breaks);
        parent = new int[n + 1];
        size = new int[n + 1];
        for (int x = 1; x <= n; x++) {
            parent[x] = x;
            size[x] = 1;
        }
        groups = n;
        for (int[] e : all) if (Arrays.binarySearch(breaks, key(e)) < 0) union(e[0], e[1]);
        int[] answer = new int[k];
        for (int i = k - 1; i >= 0; i--) {
            answer[i] = groups;
            union(breakdown[i][0], breakdown[i][1]);
        }
        StringBuilder out = new StringBuilder();
        for (int value : answer) out.append(value).append(' ');
        System.out.println(out);
    }

    static int[][] read(BufferedReader in, int lines) throws IOException {
        int[][] pairs = new int[lines][2];
        for (int[] p : pairs) {
            StringTokenizer st = new StringTokenizer(in.readLine());
            p[0] = Integer.parseInt(st.nextToken());
            p[1] = Integer.parseInt(st.nextToken());
        }
        return pairs;
    }

    static long key(int[] e) {
        return Math.min(e[0], e[1]) * 1_000_000L + Math.max(e[0], e[1]);
    }

    static int find(int x) {
        while (parent[x] != x) x = parent[x] = parent[parent[x]];
        return x;
    }

    static void union(int a, int b) {
        a = find(a);
        b = find(b);
        if (a == b) return;
        if (size[a] < size[b]) { int t = a; a = b; b = t; }
        parent[b] = a;
        size[a] += size[b];
        groups--;
    }
}
```

**Main traps:**

- `a b` and `b a` are the same connection.
- Write the answer first, then merge.
- Merge the connections that never break before the loop.
- Subtract 1 only if two different groups were merged.
- Print the answers in the order of the input.

**What to say in one breath:** "Union-find can't split, so I reverse the time. I merge all connections that never break, then go from the last breakdown to the first: write down the number of groups, put the connection back, and subtract one if it joined two groups. The pairs are matched by a key that ignores their order. It's almost linear after a sort."
