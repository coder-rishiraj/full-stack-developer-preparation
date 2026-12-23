---
problemId: cses-network-renovation
title: Network Renovation
source: cses
sourceUrl: https://cses.fi/problemset/task/1704
difficulty: hard
patterns: [advanced-graphs, bridges, trees, dfs, constructive]
relatedLessons: [a8-bridges, a6-dfs, a6-nary-trees, a8-graph-representation, a5-stack]
companies: []
timeToSolve: 40
---

## 1. Problem restatement

A network has n computers and n − 1 connections. Data can get from every computer to every other one. But there is nothing to spare: if any connection breaks, some computers can no longer reach each other.

Add as few new connections as possible, so that the network survives the loss of **any single connection**: all computers must still be able to reach each other. Print the number k of new connections, and then the k connections. Every solution with the smallest k is accepted.

**Example 1** (the CSES example)

- Input: `5`, then the connections `1 2`, `1 3`, `3 4`, `3 5`
- Output: `2`, then `2 4` and `4 5`
- Why: with the new connections 2–4 and 4–5, each of the four old connections can fail and there is a way around it. One new connection is not enough. The computers 2, 4 and 5 hang on one connection each, and one new connection helps at most two of them.

**Example 2** (an extra example)

- Input: `8`, then the connections `1 2`, `1 3`, `3 4`, `2 5`, `2 7`, `4 6`, `4 8`
- Output: `2`, then `5 6` and `7 8`
- Why: if 1–3 breaks, for example, data can go over 5–6 or over 7–8. The two new connections 5–7 and 6–8 would not work: then 1–3 could still cut the network in two.

**What the problem statement guarantees**

- 3 ≤ n ≤ 10^5.
- 1 ≤ a, b ≤ n for each connection.
- There are exactly n − 1 connections, and it is possible to send data between any two computers.
- Time limit: 1 second (memory limit 512 MB).

## 2. Practice first: try it before reading on

If you have not solved this yet, stop here and try. The final program is short. The difficulty is to find a rule that always works, and to be sure about it.

**How to practise**

1. Set a timer for 40 minutes and talk out loud.
2. Draw Example 2. Add the connection 5–7. Which old connections may fail now? Then try 5–6 instead.
3. Find a lower limit for k: a number of new connections that you need in any case.
4. Try to reach this limit for Example 2, and for a centre with five computers around it.
5. Write a rule for choosing the connections, and test it on ten small networks that you draw yourself. Look for one that breaks your rule.

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> Look at the computers that have only one connection. What has to happen to each of them? How many of them can one new connection help?

> [!HINT] Hint 2: the kind of tool you need
> The network is a tree. A new connection between two computers protects all old connections on the way between them. So you want to pair the leaves of the tree in such a way that every edge lies between the two ends of some pair. The order in which a depth-first search meets the leaves is useful: the leaves behind any edge stand next to each other in it.

> [!HINT] Hint 3: almost the whole plan
> Collect the leaves in depth-first order, L of them. Connect number i with number i + L/2 (rounded down), for the first half. If L is odd, one leaf gets two connections. That makes (L + 1)/2 new connections, rounded down. Use your own stack instead of recursion.

**Check yourself before revealing the walkthrough**

- [ ] Example 1 needs 2 connections, although it has only 3 computers with a single connection
- [ ] In Example 2, my solution protects 1–2, 1–3 and 3–4 as well
- [ ] A centre with 5 computers around it needs 3
- [ ] I can say why fewer connections are impossible
- [ ] A chain of 100,000 computers is fast and does not crash

## 3. Interview script: understand the problem (≈5 min)

**Me:** The network has n − 1 connections and everything is connected. So it's a tree, and there is exactly one way between any two computers. That's why every connection is a weak point.

**Interviewer:** Yes. And how do you want to fix that?

**Me:** With extra connections. First I'd like to know what may fail. Can a new connection break as well?

**Interviewer:** Any single connection. Does it matter?

**Me:** If a new one breaks, the whole old tree is still there, so everything is connected. So I only have to look at the old ones. Can a computer get more than one new connection?

**Interviewer:** The statement doesn't forbid it.

**Me:** And only one connection fails at a time, and computers never fail?

**Interviewer:** Right.

**Me:** Then let me play with Example 2. I add 5–7 first.

```text
              1                       after adding 5-7:
            /   \
           2     3                    2-5 breaks:  5 - 7 - 2     fine
          / \    |                    2-7 breaks:  7 - 5 - 2     fine
         5 + 7   4                    1-2 breaks:  no way out    broken
                / \                   1-3, 3-4, 4-6, 4-8:        broken
               6   8
```

**Me:** The new connection makes a circle 2, 5, 7. In a circle I can always go the other way round. So exactly the connections on the way from 5 to 7 are protected. If I take 5–6 instead, the circle is 5, 2, 1, 3, 4, 6, and five of the seven old connections are safe. Only 2–7 and 4–8 are left, and 7–8 protects them.

**Interviewer:** So two are enough here. Could one be enough?

**Me:** No. 5, 6, 7 and 8 have one connection each. If it fails, the computer is alone, unless it got a new one. One new connection has two ends, so for four such computers I need at least two.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| 3 ≤ n ≤ 10^5 | Testing each connection by a search is 10^10 steps. I need a rule that is right without testing. With n ≥ 3, two leaves are never neighbours. |
| n − 1 connections, all computers connected | It is a tree. There is exactly one way between two computers, and a new connection closes exactly one circle. |
| The number of new connections must be the minimum | I need a proof that fewer are impossible, not only a solution that works. |
| Any valid solution is accepted | I may choose the pairs that are easiest to compute. |
| Time limit 1 s | Fast input for about 200,000 numbers, and one print at the end. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| Any single connection may fail, also a new one | If a new one fails, the old tree is complete. So I only check old connections. |
| A computer may get several new connections | I need that for an odd number of leaves: one of them is used twice. |
| Only one failure at a time | One way around each connection is enough. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| The tree may be one long chain | The statement does not limit the depth. A recursive search could be 100,000 calls deep. |
| Computer 1 may have only one connection | I start my search at computer 1, and it must not be forgotten as a leaf. |

### Edge cases I will keep in mind

- A chain of 3, `1–2–3`, where computer 1 is an end: one new connection, `1 3`.
- A chain of 3 with computer 1 in the middle: one new connection, `2 3`.
- An odd number of leaves, as in Example 1: one leaf is used twice.
- A centre with five computers around it: 3 new connections.
- A chain of 100,000 computers: one new connection, and a very deep tree.
- A centre with 99,999 computers around it: 50,000 new connections.

## 4. Think out loud: from first idea to best solution

> "I could try sets of new connections until one works. That is hopeless for large n, but it shows me what a good set looks like: it uses the computers with a single connection. They also give me a lower limit. So I pair them up, and look at what goes wrong. If an old connection is still unprotected, the pairs on its two sides stay among themselves, and I can repair that by exchanging partners. Then I ask for an order of the leaves in which nothing ever has to be repaired."

A few words that I need, all for a **tree** (a connected network without circles):

- A **leaf** is a computer with exactly one connection.
- An old connection is **covered** by a new connection a–b if it lies on the way from a to b in the tree.
- A connection whose loss splits a network is called a **bridge**. [[cses-necessary-roads|Necessary Roads]] shows how to find bridges in any network. In a tree, every connection is one.

So the task is: add as few connections as possible, so that no bridge is left.

**Covered means safe, and not covered means a weak point.** Take an old connection e. Without e, the tree falls into two sides. A new connection a–b helps exactly if a is on one side and b is on the other. And that is exactly the case if the way from a to b in the tree uses e. All approaches rest on this one fact.

### Approach 1: Try every set of new connections (too slow)

#### What I say out loud

> "I try all single connections first. If none of them makes the network safe, I try all sets of two, then of three. To test a set, I break each old connection once and see if everything is still connected. The first set that passes is a smallest one."

#### Intuition

The question asks for the smallest number, so I try the numbers in increasing order. For a fixed k, I choose k pairs, one after the other. To avoid the same set in a different order, the next pair must not come before the last one in the list 1–2, 1–3, …, 2–3, ….

```mermaid title="Example 1: choosing k = 2 new connections"
flowchart TD
    S["k = 2"] --> A["1-2"]
    S --> B["1-3"]
    S --> C["1-4"]
    A --> A1["second pair 1-2 ... 4-5: 10 tests, none is safe"]
    B --> B1["second pair 1-3 ... 4-5: 9 tests, none is safe"]
    C --> C1["1-4: 1-2 is weak"]
    C --> C2["1-5: 1-2 is weak"]
    C --> C3["2-3: 3-5 is weak"]
    C --> C4["2-4: 3-5 is weak"]
    C --> C5["2-5: safe"]
```

Notice that the sets with 1–2 or 1–3 are a waste of time. These connections exist already, and doubling one of them protects only this one.

#### Algorithm

1. Store the old connections in the arrays `a` and `b`. New ones are appended behind them.
2. For k = 1, 2, 3, …: `choose` appends k pairs in all ways. A pair that did not lead to a solution is taken off again.
3. When k pairs are chosen, `isSafe` leaves out each old connection once and checks with `connectedWithout` that all computers can be reached from computer 1.
4. Print the first set that is safe.

`connectedWithout` goes through the list of connections again and again, and marks the second end of each connection that has one marked end. It stops when a round finds nothing new.

#### Why it is correct

A set is printed only if every old connection has been tested. New ones need no test, because without them the old tree is still complete. So the printed set is valid.

All smaller k were tried completely before, and none of their sets passed. So k is the minimum. The program ends: connecting one leaf with each other leaf covers everything, and such a set is found at the latest.

#### Dry run

Example 1. "Weak" names the first old connection whose loss splits the network.

| k | Tests | Sets | Result |
|---|---|---|---|
| 1 | 1 to 10 | each of the 10 pairs alone | none is safe; for example 4–5: 1–2 is weak |
| 2 | 11 to 20 | 1–2 with a second pair | none is safe, 1–2 with 4–5: 1–3 is weak |
| 2 | 21 to 29 | 1–3 with a second pair | none is safe, always 1–2 or 3–4 or 3–5 is weak |
| 2 | 30, 31 | 1–4 with 1–4, 1–5 | 1–2 is weak |
| 2 | 32, 33 | 1–4 with 2–3, 2–4 | 3–5 is weak |
| 2 | 34 | 1–4 with 2–5 | safe: print it |

The program prints `2`, `1 4`, `2 5`. That is another valid answer than the one in the statement. Note that it uses computer 1, which is not a leaf.

#### Java code

```java title="Approach 1: try every set of new connections (only for small inputs)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    static int n, lines;                                    // lines = how many connections are in a[], b[]
    static int[] a, b;                                      // 0 .. n-2 are the old ones, new ones follow

    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        n = read(in);
        a = new int[2 * n];
        b = new int[2 * n];
        for (lines = 0; lines < n - 1; lines++) {
            a[lines] = read(in);
            b[lines] = read(in);
        }
        int k = 1;
        while (!choose(k, 1, 2)) k++;                       // no solution with k: allow one more
        StringBuilder out = new StringBuilder().append(k).append('\n');
        for (int i = n - 1; i < lines; i++) out.append(a[i]).append(' ').append(b[i]).append('\n');
        System.out.print(out);
    }

    /** Adds k more pairs, starting with the pair (x, y), so that the network is safe. False if impossible. */
    static boolean choose(int k, int x, int y) {
        if (k == 0) return isSafe();
        for (; x < n; x++, y = x + 1) {
            for (; y <= n; y++) {
                a[lines] = x;
                b[lines++] = y;
                if (choose(k - 1, x, y)) return true;
                lines--;                                    // undo, and try the next pair
            }
        }
        return false;
    }

    /** Breaks each old connection once, and tests whether all computers are still connected. */
    static boolean isSafe() {
        for (int broken = 0; broken < n - 1; broken++) {
            if (!connectedWithout(broken)) return false;
        }
        return true;
    }

    static boolean connectedWithout(int broken) {
        boolean[] seen = new boolean[n + 1];
        seen[1] = true;
        int found = 1;
        for (boolean more = true; more; ) {                 // repeat until a round finds nothing new
            more = false;
            for (int i = 0; i < lines; i++) {
                if (i == broken || seen[a[i]] == seen[b[i]]) continue;
                seen[a[i]] = seen[b[i]] = true;
                found++;
                more = true;
            }
        }
        return found == n;
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

#### Time complexity

**Exponential in k.** There are p = n(n − 1)/2 pairs, so about pᵏ/k! sets of size k. Testing one set breaks up to n − 1 connections, and each test takes up to O(n²) steps in this plain version. In total that is up to O(pᵏ/k! · n³).

I counted the tested sets for a centre with L computers around it: 12 for L = 3, 50 for L = 4, 240 for L = 5, and 1,448 for L = 6. For a tree with 50,000 leaves, k is 25,000. This will never end.

#### Space complexity

**O(n)**: the list of connections and the marks. The calls of `choose` are at most k + 1 deep.

#### The bridge to the next approach

> "The search tests a lot of sets that can't work. I know more than it does. Every leaf needs a new connection, since otherwise it's lost when its only connection breaks. With L leaves, that takes at least L/2 new connections, rounded up. So let me start with exactly this number, and connect only leaves. If I'm lucky, it works. If not, I look at what is wrong and repair it."

### Approach 2: Pair the leaves, then repair (still too slow)

#### What I say out loud

> "I list the leaves by number and pair the first half with the second half. Then I mark every old connection that is covered. If one is not covered, no pair crosses it. So there's a pair completely on its left side, and one completely on its right side. I exchange their partners. Now both pairs cross this connection, and nothing that was covered gets lost."

#### Intuition

In Example 2, the leaves are 5, 6, 7, 8. The first try is 5–7 and 6–8.

```text
first try: 5-7 and 6-8                 after the exchange: 5-6 and 7-8

  5 ---+                +--- 6           5 ---+                +--- 6
  :    2 ==1==3== 4     :                .    2 --1--3-- 4     .
  7 ---+                +--- 8           7 ---+                +--- 8

  ==  is not covered: both pairs         both pairs go from the left
      stay on their own side             to the right
```

Notice that one exchange repaired three connections at once: 1–2, 1–3 and 3–4.

Why does the exchange lose nothing? Let e be the connection that was not covered, a–b the pair on the left, and c–d the pair on the right. Before, the ways a…b and c…d were covered. After it, there are the ways a…c and b…d. Both go over e. Together they still contain everything between a and b, as the next picture shows.

```text
      a ----+                 +---- c
            |                 |
            +----- - e - -----+
            |                 |
      b ----+                 +---- d
```

The way from a goes to the left end of e, and so does the way from b. These two ways together contain the whole way from a to b. The same is true on the right side.

#### Algorithm

1. Hang the tree up at computer 1: store `parent` and `depth` for each computer, and a list `order` in which parents stand before their children.
2. Collect the leaves by number. With L leaves, make k = (L + 1)/2 pairs (rounded down): leaf number i with leaf number i + L/2. If L is odd, one leaf is in two pairs.
3. For each pair, `coverPath` marks the connections between the two. From two computers, the deeper one goes one step up, until they meet.
4. For each computer v = 2, …, n: if the connection from v to its parent is not covered, call `repair`. It marks the side below v, looks for a pair on each side, exchanges the partners, and marks the new ways.
5. Print the pairs.

`covered[v]` belongs to the connection between v and `parent[v]`. So every connection has its place.

#### Why it is correct

**There is always a pair on each side.** Without the connection e, each side is a smaller tree, and each side contains a leaf of the whole tree. If a side is a single computer, this computer had only e, so it is a leaf. If it has more, then it has at least two computers with a single connection inside this side, and only one of them can be the end of e. Every leaf is in a pair. If e is not covered, the pair of this leaf lies completely on its side.

**An exchange keeps everything covered**, as shown in the picture. So the number of covered connections only grows, and e itself is new. After at most n − 1 repairs, all are covered.

**k is the minimum.** Each leaf must be an end of a new connection, because otherwise the loss of its only connection cuts it off. k connections have 2k ends. So 2k ≥ L, which means k ≥ L/2, rounded up. The program uses exactly this number, and exchanging partners doesn't change it.

#### Dry run

Example 2. The tree hangs at 1, and the leaves by number are 5, 6, 7, 8. So L = 4 and k = 2.

| Step | Pairs | Newly covered (computer below) | Not covered yet |
|---|---|---|---|
| pair 5 with 7 | 5–7 | 5, 7 | 2, 3, 4, 6, 8 |
| pair 6 with 8 | 5–7, 6–8 | 6, 8 | 2, 3, 4 |
| v = 2: not covered | side of 2: {2, 5, 7}, with the pair 5–7. Other side: the pair 6–8 | | |
| exchange | 5–6, 7–8 | 2, 3, 4 | none |
| v = 3 to 8 | | | all covered, nothing to do |

It prints `2`, `5 6`, `7 8`. In Example 1, the pairs 2–4 and 4–5 cover everything at once, and there is no repair.

#### Java code

```java title="Approach 2: pair the leaves, then repair (only for small inputs)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    static int[] parent, depth;
    static boolean[] covered;                               // covered[v]: the connection v - parent[v] is safe

    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in);
        int[] head = new int[n + 1];                        // head[v] = first link of v, 0 = none
        int[] next = new int[2 * n];                        // next[e] = the link after e in the same list
        int[] to = new int[2 * n];                          // to[e] = the computer that link e leads to
        int[] degree = new int[n + 1];
        for (int i = 1, e = 1; i < n; i++) {
            int a = read(in), b = read(in);
            to[e] = b; next[e] = head[a]; head[a] = e++;    // a -> b
            to[e] = a; next[e] = head[b]; head[b] = e++;    // b -> a
            degree[a]++;
            degree[b]++;
        }

        parent = new int[n + 1];
        depth = new int[n + 1];
        covered = new boolean[n + 1];
        int[] order = new int[n];                           // parents stand before their children
        order[0] = 1;
        for (int i = 0, size = 1; i < n; i++) {
            int v = order[i];
            for (int e = head[v]; e != 0; e = next[e]) {
                if (to[e] == parent[v]) continue;
                parent[to[e]] = v;
                depth[to[e]] = depth[v] + 1;
                order[size++] = to[e];
            }
        }

        int[] leaf = new int[n];
        int leaves = 0;
        for (int v = 1; v <= n; v++) if (degree[v] == 1) leaf[leaves++] = v;
        int k = (leaves + 1) / 2, half = leaves / 2;
        int[] x = new int[k], y = new int[k];               // pair i connects x[i] and y[i]
        for (int i = 0; i < k; i++) {
            x[i] = leaf[i];                                 // odd number: leaf[half] is in two pairs
            y[i] = leaf[i + half];
            coverPath(x[i], y[i]);
        }

        for (int v = 2; v <= n; v++) {
            if (!covered[v]) repair(v, order, x, y);
        }
        StringBuilder out = new StringBuilder().append(k).append('\n');
        for (int i = 0; i < k; i++) out.append(x[i]).append(' ').append(y[i]).append('\n');
        System.out.print(out);
    }

    /** No pair crosses v - parent[v]: takes one pair from each side, and exchanges partners. */
    static void repair(int v, int[] order, int[] x, int[] y) {
        boolean[] below = new boolean[order.length + 1];    // the side of v
        for (int u : order) below[u] = u == v || below[parent[u]];
        int p = 0, q = 0;
        while (!below[x[p]]) p++;                           // a pair on the side of v
        while (below[x[q]]) q++;                            // a pair on the other side
        int t = y[p];
        y[p] = x[q];
        x[q] = t;
        coverPath(x[p], y[p]);
        coverPath(x[q], y[q]);
    }

    /** Marks all connections on the way from a to b. */
    static void coverPath(int a, int b) {
        while (a != b) {
            if (depth[a] < depth[b]) { int t = a; a = b; b = t; }
            covered[a] = true;                              // the deeper end goes one step up
            a = parent[a];
        }
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

#### Time complexity

**O(n²)** in the worst case, for two reasons.

- `coverPath` can be long. For a chain of n/2 computers with n/4 leaves at each end, every pair walks along the chain. I counted 500,500 steps for n = 2,000 and 2,001,000 for n = 4,000. For n = 100,000 it is 1,250,025,000.
- One `repair` looks at all n computers, and there can be many. With n = 4,000, I found a tree with 1,332 repairs: a centre with many branches of two leaves each, where the numbers pair up the two leaves of the same branch.

#### Space complexity

**O(n)** for the links, the tree and the marks. There is no recursion.

#### The bridge to the next approach

> "What went wrong with the first try? A pair stayed inside a branch. 5 and 7 are neighbours in the tree, but in my list they were at distance two, because the list was sorted by number. And the numbers know nothing about the tree. I want a list in which the leaves of each branch stand together, as one block. Then I pair over a large distance, so that a pair can't hide inside a small block. A depth-first search gives me such a list: it finishes one branch before it starts the next."

### Approach 3: Pair the leaves in depth-first order (recommended)

#### What I say out loud

> "I run a depth-first search from computer 1 and write down the leaves in the order in which I meet them. Then I pair number i with number i plus half of the leaves. Every connection cuts the list into a block and the rest. The smaller of these two parts has at most half of the leaves, so it is too short for a complete pair. So a leaf in it has its partner on the other side, and that pair covers the connection."

#### Intuition

Example 2 with the leaves in the order in which the search meets them:

```text
              1
            /   \
           2     3
          / \    |                place      0    1    2    3
         5   7   4                leaf       5    7    6    8
                / \
               6   8              below 2:  [5    7]
                                  below 3:            [6    8]
                                  below 4:            [6    8]
                                  below 7:       [7]

               pairs (distance 2):   5 ------- 6
                                          7 ------- 8
```

Notice the square brackets. Below each computer, the leaves form one block without gaps. And each block is left by at least one pair.

Why a block without gaps? A depth-first search that enters a branch finishes the whole branch before it does anything else. So no leaf from outside can get in between.

Why the distance of half the list? Because the partners should be as far apart as possible. Then no branch is large enough to hide a pair, unless it has more than half of all leaves. And in that case, the leaves outside of the branch have their partners in it.

#### Algorithm

1. Read the tree and count the connections of each computer in `degree`.
2. Put computer 1 on a stack. While the stack is not empty: take the top computer v. If `degree[v]` is 1, append v to the list `leaf`. Put all neighbours except the parent on the stack.
3. With L leaves, k = (L + 1)/2 and half = L/2, both rounded down.
4. Print k, and the pairs `leaf[i]`, `leaf[i + half]` for i = 0, …, k − 1.

For L = 5, the pairs are at the places (0, 2), (1, 3), (2, 4). The leaf at place 2 has two connections. For L = 6, they are (0, 3), (1, 4), (2, 5).

**Does this simple stack visit a branch completely?** Yes. When v is taken, its children are put on top. Everything below them on the stack has to wait until they and all their descendants are gone. So the whole branch of v comes before anything else.

#### Why it is correct

**The number is the smallest possible.** Every leaf needs an end of a new connection. That needs at least L/2 connections, rounded up. The program uses (L + 1)/2, rounded down, which is the same number.

**Every old connection is covered.** Take the connection between v and its parent. The leaves below v form a block in the list. Now bend the list into a circle, so that the first leaf follows after the last one. Then the leaves on the other side of the connection stand together, too. So the circle is cut into two arcs, one for each side.

```text
        5     7           the circle of Example 2: 5, 7, 6, 8
     -------------        the connection 1-3 separates {5, 7} from {6, 8}
        8     6           pairs: 5-6 and 7-8, across the middle
```

1. Both arcs contain at least one leaf, because both sides of a connection contain a leaf (see Approach 2).
2. The smaller arc has at most `half` leaves, since `half` is L/2 rounded down.
3. The two leaves of a pair are `half` steps apart in one direction, and L − `half` steps in the other. L − `half` is at least `half`. So an arc that contains both has at least `half` + 1 leaves.
4. So the smaller arc contains no complete pair. But it contains a leaf, and every leaf is in a pair. The partner of this leaf must be in the other arc.

This pair crosses the connection, so the connection is safe. The argument works for every connection, and for odd L as well.

**The 30-second version to say to the interviewer:**

> "Each leaf needs a new connection, so I need at least half as many connections as leaves, rounded up. To reach that, I list the leaves in depth-first order and pair each with the one half a list further. The leaves behind any connection are a block in this list. So a connection cuts the list into two parts, if I read the list as a circle. The smaller part has at most half of the leaves, and that's too short for both ends of a pair. So a leaf in the smaller part has its partner on the other side, and this pair is the way around."

#### Dry run

Example 2. The top of the stack is on the right.

| Taken | Leaf? | Stack after | `leaf` |
|---|---|---|---|
| 1 | no | 3 2 | |
| 2 | no | 3 7 5 | |
| 5 | yes | 3 7 | 5 |
| 7 | yes | 3 | 5 7 |
| 3 | no | 4 | 5 7 |
| 4 | no | 8 6 | 5 7 |
| 6 | yes | 8 | 5 7 6 |
| 8 | yes | empty | 5 7 6 8 |

L = 4, so k = 2 and half = 2. The pairs are the places (0, 2) and (1, 3). It prints `2`, `5 6`, `7 8`.

For Example 1, the list is 2, 4, 5. With L = 3, k = 2 and half = 1, the pairs are (0, 1) and (1, 2). It prints `2`, `2 4`, `4 5`.

#### Java code

```java title="Approach 3: pair the leaves in depth-first order (recommended)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in);
        int[] head = new int[n + 1];                        // head[v] = first link of v, 0 = none
        int[] next = new int[2 * n];                        // next[e] = the link after e in the same list
        int[] to = new int[2 * n];                          // to[e] = the computer that link e leads to
        int[] degree = new int[n + 1];                      // number of connections of v
        for (int i = 1, e = 1; i < n; i++) {
            int a = read(in), b = read(in);
            to[e] = b; next[e] = head[a]; head[a] = e++;    // a -> b
            to[e] = a; next[e] = head[b]; head[b] = e++;    // b -> a
            degree[a]++;
            degree[b]++;
        }

        int[] stack = new int[n], parent = new int[n + 1];  // parent[1] stays 0
        int[] leaf = new int[n];                            // the leaves in depth-first order
        int size = 0, leaves = 0;
        stack[size++] = 1;
        while (size > 0) {
            int v = stack[--size];
            if (degree[v] == 1) leaf[leaves++] = v;
            for (int e = head[v]; e != 0; e = next[e]) {
                if (to[e] == parent[v]) continue;           // the way we came from
                parent[to[e]] = v;
                stack[size++] = to[e];
            }
        }

        int k = (leaves + 1) / 2, half = leaves / 2;
        StringBuilder out = new StringBuilder().append(k).append('\n');
        for (int i = 0; i < k; i++) {
            out.append(leaf[i]).append(' ').append(leaf[i + half]).append('\n');
        }
        System.out.print(out);
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

#### Time complexity

**O(n).** Every computer is put on the stack once and taken off once, and each of the 2(n − 1) links is looked at once. The output has at most n/2 lines. For n = 100,000 that is less than a million simple steps, far below one second at a rough 10^8 per second.

#### Space complexity

**O(n)**: `next` and `to` with 2n places, and five arrays with about n places. That is 9n `int` values, about 3.6 MB for the largest input. There is no recursion, so a chain is harmless.

## 5. Comparison table

n = number of computers, L = number of leaves, k = (L + 1)/2 rounded down = number of new connections, p = n(n − 1)/2 = number of possible pairs. No approach depends on chance.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Try every set | O(pᵏ/k! · n³) | O(pᵏ/k! · n³) | O(n) |
| 2. Pair the leaves, then repair | O(n · (k + repairs)) | O(n²) | O(n) |
| 3. Depth-first order | O(n) | O(n) | O(n) |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Try every set | Needs no idea, and finds the smallest k by itself | Only for about 10 computers | As a reference for tests |
| 2. Pair, then repair | The proof is an exchange that you can draw | Quadratic, and the longest program here | To explain why L/2 is always enough |
| 3. Depth-first order | One search and one loop | The pairing needs a proof | The answer in an interview |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 3. Say the lower limit first (each leaf needs a new connection), then the pairing. This order shows that you know what you are aiming at.

**Is it optimal?** Yes, twice. The number of new connections is the minimum. And the time is linear, which is needed in the worst case: a correct program must read essentially the whole tree, because moving one leaf can change the answer.

**When another one is better in practice:** the exchange from Approach 2 is useful if you already have some pairs that should be kept as far as possible, for example because of cable lengths, and only want to repair the weak points.

**Where to stop:** after Approach 3. There is nothing left to gain.

## 7. Interview script: code it and test it

### What I say while coding

> "Each connection is stored as two links, one in each direction. The link numbers start at 1, because 0 means the end of a list."

> "I count the degree while reading. A leaf is a computer with degree 1. I don't say 'has no children', because computer 1 can be a leaf and still have a child."

> "The stack is an array. I pop first and then push the neighbours. In a tree, that's enough for a real depth-first order. I never push a computer twice, because I skip the parent."

> "`half` is rounded down and `k` is rounded up. With an odd number of leaves, the last pair ends at `leaves / 2 + (leaves + 1) / 2 - 1`, which is `leaves - 1`. So I don't leave the array."

### Testing out loud

**A normal case, Example 2:** the list is 5, 7, 6, 8, and the pairs are 5–6 and 7–8. 2–5, 1–2, 1–3, 3–4 and 4–6 are on the way from 5 to 6. 2–7 and 4–8 are on the way from 7 to 8. All seven are covered. Correct.

**An odd number of leaves, Example 1:** the list is 2, 4, 5. It prints `2`, `2 4`, `4 5`. Leaf 4 has two new connections. Correct.

**A chain 1–2–3:** computer 1 has degree 1, so it is the first leaf. Then 2 is taken, then 3. The list is 1, 3. It prints `1`, `1 3`. Correct.

**A chain of 3 with 1 in the middle:** the connections are 1–2 and 1–3. The list is 2, 3. It prints `1`, `2 3`. Correct.

**A centre with five computers around it:** the list is 2, 3, 4, 5, 6. k = 3 and half = 2. It prints `3`, `2 4`, `3 5`, `4 6`. Every outer computer is there. Correct.

**A chain of 100,000 computers:** the stack never holds more than one computer. It prints `1`, `1 100000`. Correct.

**A centre with 99,999 computers around it:** the stack holds 99,999 computers at once, and it has n places. k is 50,000. The first lines are `2 50001` and `3 50002`. Correct.

**Official tests:** all three approaches pass the 12 CSES tests stored with this site. These have at most 10 computers. My output often differs from the stored one, since many answers are valid. So my tests check the number k and look for connections that are still weak.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 5 min | It is a tree; what may fail; what one new connection protects |
| Lower limit | 4 min | Each leaf needs a new end, so L/2 rounded up |
| First pairs | 6 min | A pairing that fails, and the exchange that repairs it |
| The right order | 7 min | Depth-first order, blocks, distance half |
| Code | 8 min | Links, degree, stack, output |
| Test | 5 min | Odd number of leaves, chain, centre |
| Challenges and follow-ups | 8 min | Why half, any network instead of a tree |
| Reserve | 2 min | |

**Where the time should go:** into the block argument. The code is a search that you have written many times. The pairing is what the interviewer wants to hear about.

**If you get stuck:**

1. Forget about k for a moment. Ask what one new connection protects. The circle gives the answer.
2. If your pairing fails on an example, look at the connection that is still weak, and exchange partners across it. This is a correct solution already, though a slow one.
3. If you don't remember the distance, try "neighbours in the list" on a small tree and see how it fails. The pairs must be longer than a branch.

## 9. Interviewer challenges

### About the pairing

#### Why not connect neighbours in the list: first with second, third with fourth?

**What they are testing:** whether the distance of half the list is a reason or a memory.

**How to reason:** neighbours in a depth-first list are often in the same branch. What does such a pair cover?

**What I say:** "In Example 2, the list is 5, 7, 6, 8. Neighbours would be 5–7 and 6–8. Both pairs stay in their branch. So 1–2, 1–3 and 3–4 are not covered. I tried it, and that's what happens. With the distance of half the list, a pair inside a branch would mean that the branch has more than half of the leaves. Then the leaves outside of it have their partners in it."

**Nuance:** the first with the last, the second with the last but one, fails too. Take 1–2, 1–4, 1–3, 4–5, 4–6 in this input order. The list is 2, 5, 6, 3, and the pair 5–6 stays in the branch of 4.

#### Does it matter where the search starts?

**What they are testing:** the special role of the root, and whether you handle a root that is a leaf.

**How to reason:** which part of the proof uses the root? The block below v. What if the root itself is in the list?

**What I say:** "No. I can start anywhere. The proof looks at the block below v, for any v that isn't the start. This block is contiguous, whatever the start is. If the start is a leaf, it's the first in the list, and it's outside of every such block. What I must not do is forget it. That's why I test the degree and not the number of children."

**Nuance:** many descriptions say "start at an inner computer". That's safe too, and with n ≥ 3 there is always one. But it isn't needed.

#### Can your program add a connection that exists already?

**What they are testing:** whether you think about odd outputs before the judge does.

**How to reason:** the program only connects leaves. When are two leaves neighbours?

**What I say:** "No. If two leaves were neighbours, each would have only the other one, and the network would have two computers. But n is at least 3. The same pair also can't come twice, since the places are different each time. And a leaf is never paired with itself, because with n ≥ 3 there are at least two leaves, so half is at least 1."

**Nuance:** for n = 2 the program would print the connection 1–2 a second time. A double cable would even be a sensible answer there, but the statement excludes this case.

### About the program

#### Would a breadth-first search also do?

**What they are testing:** which property of the order you use.

**How to reason:** a queue takes the computers level by level. Do the leaves of a branch stay together?

**What I say:** "No. The leaves of one branch can be on different levels, and then leaves of other branches come between them. I built an example with 9 computers: 1–2, 1–3, 2–4, 2–5, 3–6, 3–7, 5–8, 7–9. With a queue, my program lists 6, 4, 9, 8. It pairs 6–9 and 4–8, and both pairs stay in their branch. 1–2 and 1–3 are still weak. With the stack, the pairs are 4–6 and 8–9, and everything is safe."

**Nuance:** the difference in the code is one line, and both given examples still work with the queue. Such a mistake is only found by the proof or by random tests.

## 10. Follow-up questions the interviewer might ask

**"The network isn't a tree but any connected network. What changes?"**
Connections that lie on a circle are safe already. Find all bridges, as in [[cses-necessary-roads|Necessary Roads]], and merge everything that is connected without bridges into one group. The groups and the bridges form a tree. Use the program on this tree, and connect any computer of one leaf group with any computer of the other. If there is only one group, the answer is 0. O(n + m) time and space for m connections.

**"I only need the number k."**
Count the computers with one connection while reading, and print (L + 1)/2. O(n) time and O(n) space, without any search.

**"What if a computer may fail instead of a connection?"**
That is harder. Then the most connected computer counts as well: if it fails, a tree falls into as many parts as it had neighbours, and these parts need new connections among themselves. The minimum is the larger one of L/2 (rounded up) and the largest degree minus 1. I compared this formula with a complete search for 80 random trees with up to 6 computers. For a centre with five computers around it, that is 4 instead of 3. A linear algorithm exists, but it is not something to invent in an interview.

**"Each possible connection has a price. Find the cheapest set."**
Then pairing by position is no longer enough, because a more expensive leaf partner might be avoided by using an inner computer. In general this is NP-hard, so no fast exact method is known. In practice one uses approximations or a solver.

**"Check a proposed set of k new connections."**
Search for bridges in the network with all n − 1 + k connections. The set is valid exactly if there is none. O(n + k) time and space.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Connecting all leaves with one of them.** This makes the network safe, but it needs L − 1 connections, almost twice as many as necessary.
- **Pairing the leaves by their numbers.** In Example 2 this gives 5–7 and 6–8, and three connections stay weak (verified). Numbers know nothing about the tree.
- **Stopping at the lower limit.** "Each leaf has a new connection" is necessary, but not enough. The pairs 5–7 and 6–8 fulfil it, too.
- **Believing that a pair inside a branch is always wrong.** If a branch has more than half of all leaves, some pairs must be inside. What counts is that at least one pair leaves the branch.

### Implementation mistakes

> [!MISTAKE] Rounding k down for an odd number of leaves
> With `k = leaves / 2`, Example 1 gives only `2 4`, and computer 5 still hangs on one connection (verified). Example 2 has an even number and doesn't show the mistake.

- **Rounding `half` up.** With `half = (leaves + 1) / 2`, the last index is one too large for odd numbers. Example 1 then prints the pair `4 0`, and computer 0 does not exist (verified).
- **Forgetting that computer 1 can be a leaf.** If the test is "has no children" or skips computer 1, the chain 1–2–3 has only one leaf. The program then prints the connection `3 3` (verified).
- **Using a queue.** The leaves of one branch are no longer a block, see section 9.
- **A recursive search.** For a chain it goes 100,000 calls deep, which is too much for the default call stack of Java. [[cses-finding-a-centroid|Finding a Centroid]] shows measurements.

## 12. Pattern recognition

**The pattern:** leaves in depth-first order. Everything below an edge of a tree becomes one block of a list, and a question about edges becomes a question about blocks. The second half of the pattern is a lower limit that everybody can see, together with a construction that reaches it.

**Signals in the problem statement:**

- "Add the minimum number of connections" so that "any single one may break down".
- n computers and n − 1 connections: a tree.
- Any valid solution is accepted. This often means that there is a construction.
- The elements with only one connection give a limit from below.

**Related problems in this list:**

- [[cses-necessary-roads|Necessary Roads]]: finds the weak connections in any network.
- [[cses-strongly-connected-edges|Strongly Connected Edges]]: gives each edge a direction, which works exactly if there are no weak connections.
- [[cses-new-flight-routes|New Flight Routes]]: the same question with one-way flights: the fewest new ones, by connecting dead ends with starting points.
- [[cses-subtree-queries|Subtree Queries]]: also uses that a branch is one block of the depth-first order.

**Takeaway:** find what every solution must do. Then look for an order in which doing only that is enough.

## 13. 60-second revision card

**Key insight:** each leaf needs a new connection. In depth-first order, the leaves behind any connection form a block. Partners at the distance of half the list cannot both be on the smaller side.

**Invariant:** while a branch is being visited, only leaves of this branch are appended to the list.

**Complexity:** O(n) time, O(n) space, no recursion. k = L/2, rounded up.

**Code skeleton:**

```java title="Network Renovation with leaves in depth-first order"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in);
        int[] head = new int[n + 1], next = new int[2 * n], to = new int[2 * n], degree = new int[n + 1];
        for (int i = 1, e = 1; i < n; i++) {
            int a = read(in), b = read(in);
            to[e] = b; next[e] = head[a]; head[a] = e++;
            to[e] = a; next[e] = head[b]; head[b] = e++;
            degree[a]++;
            degree[b]++;
        }
        int[] stack = new int[n], parent = new int[n + 1], leaf = new int[n];
        int size = 1, leaves = 0;
        stack[0] = 1;
        while (size > 0) {
            int v = stack[--size];
            if (degree[v] == 1) leaf[leaves++] = v;
            for (int e = head[v]; e != 0; e = next[e]) {
                if (to[e] == parent[v]) continue;
                parent[to[e]] = v;
                stack[size++] = to[e];
            }
        }
        int k = (leaves + 1) / 2;
        StringBuilder out = new StringBuilder().append(k).append('\n');
        for (int i = 0; i < k; i++) out.append(leaf[i]).append(' ').append(leaf[i + leaves / 2]).append('\n');
        System.out.print(out);
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

**Main traps:**

- k is rounded up, the distance is rounded down.
- Computer 1 can be a leaf. Test the degree.
- Depth-first order, not level order and not the order of the numbers.
- Your own stack instead of recursion.

**What to say in one breath:** "The network is a tree, and a new connection protects everything on the way between its ends. Each leaf needs one, so at least half as many as leaves, rounded up. I list the leaves in depth-first order and connect each one with the one half a list further. A connection cuts the list into two parts, and the smaller one is too short for a complete pair. So some pair always crosses. That's one search, linear time."
