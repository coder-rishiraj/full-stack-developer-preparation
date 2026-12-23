---
problemId: cses-transfer-speeds-sum
title: Transfer Speeds Sum
source: cses
sourceUrl: https://cses.fi/problemset/task/3111
difficulty: medium
patterns: [advanced-graphs, union-find, sorting, contribution-counting]
relatedLessons: [a8-union-find, a8-connected-components, a8-graph-representation]
companies: []
timeToSolve: 35
---

## 1. Problem restatement

A network has n computers and n − 1 connections, and every computer can reach every other one. Each connection has a speed. If two computers a and b exchange data, the slowest connection on the route between them sets the speed. This speed is called d(a, b). Add up d(a, b) over all pairs of computers, and print the sum.

**Example 1** (the CSES example)

- Input: `4`, then the connections `1 2 5`, `2 3 1`, `2 4 2`.
- Output: `12`
- Why: d(1,2) = 5, d(1,3) = 1, d(1,4) = 2, d(2,3) = 1, d(2,4) = 2 and d(3,4) = 1. Together 12.

**Example 2** (an extra example)

- Input: `6`, then `1 2 4`, `2 3 7`, `2 4 2`, `4 5 7`, `4 6 3`.
- Output: `46`
- Why: there are 15 pairs. For example d(1,3) = 4, because the route 1–2–3 has the speeds 4 and 7. And d(3,5) = 2, because the route has to use the connection 2–4.

**What the problem statement guarantees**

- 1 ≤ n ≤ 2 · 10^5.
- There are exactly n − 1 connections, and every pair of computers can exchange data.
- 1 ≤ x ≤ 10^6 for each speed x.
- Time limit: 1 second (memory limit 512 MB).

For n = 1 there is no connection and no pair, so the sum is 0. Two connections may have the same speed.

## 2. Practice first: try it before reading on

Computing d(a, b) for one pair is easy. There are far too many pairs, so the sum has to be found without looking at each of them.

**How to practise**

1. Set a timer for 35 minutes and talk out loud.
2. Draw Example 2 and write down d for a few pairs.
3. Work out how many pairs there are for n = 200,000, and how large the sum can get.
4. Turn the question around: do not start from a pair, start from one connection.

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> Look at the slowest connection of the whole network. For which pairs does it set the speed? How many are these?

> [!HINT] Hint 2: the kind of tool you need
> Each connection is responsible for some number of pairs. If you add the connections one after the other, in the right order, a new connection joins two groups of computers. What do you know about all connections inside the two groups?

> [!HINT] Hint 3: almost the whole plan
> Sort the connections from fast to slow and merge with union-find. When a connection with speed x joins groups with p and q computers, it is the slowest one on every route between the two groups. These are p · q pairs. Add x · p · q, and use `long` for all of it.

**Check yourself before revealing the walkthrough**

- [ ] My program prints 12 and 46 for the examples
- [ ] I can explain why each pair is counted exactly once
- [ ] Equal speeds do no harm, and I can say why
- [ ] It prints 0 for n = 1
- [ ] I have calculated the largest possible sum

## 3. Interview script: understand the problem (≈3 min)

**Me:** n − 1 connections, and everybody reaches everybody. So the network is a tree, and there is exactly one route between two computers. I never have to choose between routes.

**Interviewer:** Correct.

**Me:** The speed of a route is the smallest number on it, not the sum. A long route is not slower than a short one if its connections are fast.

**Interviewer:** Yes. The slowest part decides.

**Me:** Is a pair counted once? I mean, do (1, 2) and (2, 1) count as one pair? The example has six numbers for four computers, so I think once.

**Interviewer:** Once. And not a computer with itself.

**Me:** Let me draw my second example.

```mermaid title="Example 2: the numbers are the speeds"
flowchart LR
    C1((1)) ---|4| C2((2))
    C2 ---|7| C3((3))
    C2 ---|2| C4((4))
    C4 ---|7| C5((5))
    C4 ---|3| C6((6))
```

**Me:** The connection 2–4 is the slowest one. On the left of it are 1, 2 and 3, on the right 4, 5 and 6. Every pair with one computer on each side has to use it, so all these nine pairs have the speed 2. That's 18 at once. I'll keep that in mind.

**Interviewer:** How big can the answer get?

**Me:** With n = 200,000 there are 200,000 · 199,999 / 2 pairs, almost 2 · 10^10. Each has at most 10^6. So the sum is at most 19,999,900,000,000,000, about 2 · 10^16. That's far too large for `int`. A `long` goes up to about 9.2 · 10^18, so it fits.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| 1 ≤ n ≤ 2 · 10^5 | About 2 · 10^10 pairs. I can't visit each pair, not even once. |
| n − 1 connections, everything connected | A tree. Each connection splits the network into two sides. |
| 1 ≤ x ≤ 10^6 | The sum can reach 2 · 10^16, so I need `long`. |
| Time limit 1 s | Up to 600,000 numbers come in, so I use `BufferedReader`. `Scanner` is slow for that. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| There is only one route per pair | No shortest-path search is needed. |
| Every unordered pair counts once | A search from each computer must not count pairs twice. |
| A computer with itself is not a pair | n = 1 gives 0. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| Equal speeds can occur | The statement does not exclude them, so my argument must work for them. |
| Speeds are whole numbers | The constraints and the examples show it. |

### Edge cases I will keep in mind

- One computer: `1`.
- Two computers with the largest speed: `2` / `2 1 1000000`.
- All speeds equal: `4` / `1 2 3` / `2 3 3` / `3 4 3`.
- Speeds that rise along a chain: `4` / `1 2 1` / `2 3 2` / `3 4 3`.
- A star with equal speeds in it: `5` / `3 1 4` / `3 2 1` / `3 4 9` / `3 5 4`.

## 4. Think out loud: from first idea to best solution

> "I can search from every computer and carry the smallest speed with me. That visits every pair, so it's quadratic. But in the picture I saw nine pairs at once: the slowest connection decides for all pairs across it. So I should count pairs per connection. If I cut the slowest connection, two smaller networks are left, and the same argument works again. The cutting is expensive. But I've got the feeling that I can run it in the other direction."

### Approach 1: Search from every computer (too slow)

#### What I say out loud

> "I start at each computer and walk through the network. On the way I carry the slowest speed so far. For each computer I reach, that's d of the start and this computer. To count each pair once, I add only computers with a larger number than the start."

#### Intuition

There is one route from the start to each computer. If I know the speed of the route to c, and go on over a connection with speed x, the speed of the longer route is the smaller one of the two numbers.

#### Algorithm

1. Store the network as neighbour lists with speeds.
2. For each start: set its own speed to a very large number, since no connection is used yet. Put it on a stack.
3. Take a computer c from the stack. If c > start, add its speed to the sum. Give each neighbour that has not been seen `min(speed of c, x)`, and push it.
4. Print the sum over all starts.

#### Why it is correct

The search reaches each computer exactly once, over the only route. The value that it carries is the minimum over the connections of this route. For a pair a < b, the value is added in the search from a, and not in the search from b. So each pair is counted once.

#### Dry run

Example 2. The columns show the speed from the start to each computer.

| Start | to 1 | to 2 | to 3 | to 4 | to 5 | to 6 | Added (larger numbers only) |
|---|---|---|---|---|---|---|---|
| 1 | – | 4 | 4 | 2 | 2 | 2 | 14 |
| 2 | 4 | – | 7 | 2 | 2 | 2 | 13 |
| 3 | 4 | 7 | – | 2 | 2 | 2 | 6 |
| 4 | 2 | 2 | 2 | – | 7 | 3 | 10 |
| 5 | 2 | 2 | 2 | 7 | – | 3 | 3 |
| 6 | 2 | 2 | 2 | 3 | 3 | – | 0 |

14 + 13 + 6 + 10 + 3 + 0 = 46. Look at the block of twos: these are the nine pairs over the connection 2–4, each found one by one, and twice.

#### Java code

```java title="Approach 1: search from every computer (only for small inputs)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.ArrayList;
import java.util.List;
import java.util.StringTokenizer;

public class Main {
    static BufferedReader in;
    static StringTokenizer st;

    public static void main(String[] args) throws IOException {
        in = new BufferedReader(new InputStreamReader(System.in));
        st = new StringTokenizer("");
        int n = nextInt();
        List<List<int[]>> links = new ArrayList<>();   // links.get(a): {neighbour, speed}
        for (int c = 0; c <= n; c++) links.add(new ArrayList<>());
        for (int i = 0; i < n - 1; i++) {
            int a = nextInt(), b = nextInt(), x = nextInt();
            links.get(a).add(new int[] {b, x});
            links.get(b).add(new int[] {a, x});
        }
        long sum = 0;
        for (int start = 1; start <= n; start++) sum += speedsFrom(start, n, links);
        System.out.println(sum);
    }

    /** The sum of d(start, c) over all computers c with a larger number than start. */
    static long speedsFrom(int start, int n, List<List<int[]>> links) {
        int[] speed = new int[n + 1];                  // slowest connection on the route from start, 0 = not seen
        int[] stack = new int[n];
        int size = 0;
        stack[size++] = start;
        speed[start] = Integer.MAX_VALUE;              // no connection used yet
        long sum = 0;
        while (size > 0) {
            int c = stack[--size];
            if (c > start) sum += speed[c];            // count every pair only once
            for (int[] link : links.get(c)) {
                if (speed[link[0]] != 0) continue;
                speed[link[0]] = Math.min(speed[c], link[1]);
                stack[size++] = link[0];
            }
        }
        return sum;
    }

    static int nextInt() throws IOException {
        while (!st.hasMoreTokens()) st = new StringTokenizer(in.readLine());
        return Integer.parseInt(st.nextToken());
    }
}
```

#### Time complexity

**O(n²).** Each of the n searches visits all n computers and reads all 2(n − 1) list entries. I counted 1,000,000 visits for n = 1,000 and 4,000,000 for n = 2,000. For n = 200,000 it is 4 · 10^10. The rough guide is 10^8 simple steps per second.

#### Space complexity

**O(n)** for the lists and one search at a time.

#### The bridge to the next approach

> "The table has a block of nine twos on each side. I visit each of these pairs, and all of them get the same number from the same connection. So the question 'what is d of this pair?' is asked too often. Better: for how many pairs is this connection the slowest one?
>
> For the slowest connection of all, it's easy. Cut it. Every pair that is now separated had to use it, and nothing on its route was slower. With p computers on one side and q on the other, these are p · q pairs. The other pairs are inside one of the two parts, and don't use this connection. So I have the same problem again, twice, and smaller."

### Approach 2: Cut the slowest connection first (too slow)

#### What I say out loud

> "I sort the connections from slow to fast and cut them in this order. Whenever I cut one, I count the computers on both sides, p and q. This connection was the slowest one in its piece, so it decides for p times q pairs. I add x times p times q."

#### Intuition

Counting per connection instead of per pair is called **counting contributions**. Each connection contributes its speed times the number of pairs it decides for.

```text
Example 2: cutting from slow to fast

pieces                                  cut          p · q pairs · speed
------------------------------------------------------------------------
1-2-3-4-5-6 (all together)              2-4 (2)      3 · 3 · 2 = 18
{1, 2, 3}      {4, 5, 6}                4-6 (3)      2 · 1 · 3 =  6
{1, 2, 3}      {4, 5}   {6}             1-2 (4)      1 · 2 · 4 =  8
{1}   {2, 3}   {4, 5}   {6}             2-3 (7)      1 · 1 · 7 =  7
{1}   {2} {3}  {4, 5}   {6}             4-5 (7)      1 · 1 · 7 =  7
all computers alone                                         sum  46
```

Notice that 9 + 2 + 2 + 1 + 1 = 15. This is the number of all pairs, so each pair appears in exactly one row.

#### Algorithm

1. Read the connections. Put speed and number of each one into a single `long`, and sort these.
2. From slow to fast: mark the connection as cut. Count the computers that still hang together with each of its ends: p and q.
3. Add x · p · q to the sum.

#### Why it is correct

Take any pair. At the beginning, the two computers are in the same piece. At the end, everybody is alone. So there is exactly one cut that separates them. The cut connection lies on their route, because they were connected before. All other connections of the route have not been cut yet, so none of them is slower. So x is the speed of this pair, and the pair is counted in exactly this step.

#### Dry run

Example 2, in the order of the program.

| Cut | x | Count from the ends | x · p · q | Sum |
|---|---|---|---|---|
| 2–4 | 2 | 2 → 3 computers, 4 → 3 | 18 | 18 |
| 4–6 | 3 | 4 → 2, 6 → 1 | 6 | 24 |
| 1–2 | 4 | 1 → 1, 2 → 2 | 8 | 32 |
| 2–3 | 7 | 2 → 1, 3 → 1 | 7 | 39 |
| 4–5 | 7 | 4 → 1, 5 → 1 | 7 | 46 |

It prints `46`.

#### Java code

```java title="Approach 2: cut the slowest connection first (only for small inputs)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.StringTokenizer;

public class Main {
    static BufferedReader in;
    static StringTokenizer st;
    static List<List<int[]>> links;                    // links.get(a): {neighbour, number of the connection}
    static boolean[] cut;
    static int[] queue, from;                          // from[j]: the computer before queue[j]

    public static void main(String[] args) throws IOException {
        in = new BufferedReader(new InputStreamReader(System.in));
        st = new StringTokenizer("");
        int n = nextInt();
        int[] a = new int[n - 1], b = new int[n - 1];
        long[] order = new long[n - 1];                // speed and number of a connection in one long
        links = new ArrayList<>();
        for (int c = 0; c <= n; c++) links.add(new ArrayList<>());
        for (int i = 0; i < n - 1; i++) {
            a[i] = nextInt();
            b[i] = nextInt();
            order[i] = nextInt() * 1_000_000L + i;
            links.get(a[i]).add(new int[] {b[i], i});
            links.get(b[i]).add(new int[] {a[i], i});
        }
        Arrays.sort(order);

        cut = new boolean[n];
        queue = new int[n];
        from = new int[n];
        long sum = 0;
        for (long entry : order) {                     // from slow to fast
            long x = entry / 1_000_000;
            int i = (int) (entry % 1_000_000);
            cut[i] = true;
            long p = countPiece(a[i], b[i]);
            long q = countPiece(b[i], a[i]);
            sum += x * p * q;                          // connection i is the slowest one for p * q pairs
        }
        System.out.println(sum);
    }

    /** The number of computers that hang together with start. The connection to other is cut already. */
    static int countPiece(int start, int other) {
        int size = 0;
        from[size] = other;
        queue[size++] = start;
        for (int j = 0; j < size; j++) {
            for (int[] link : links.get(queue[j])) {
                if (cut[link[1]] || link[0] == from[j]) continue;
                from[size] = queue[j];
                queue[size++] = link[0];
            }
        }
        return size;
    }

    static int nextInt() throws IOException {
        while (!st.hasMoreTokens()) st = new StringTokenizer(in.readLine());
        return Integer.parseInt(st.nextToken());
    }
}
```

#### Time complexity

**O(n²) in the worst case.** Sorting takes O(n log n). The counting is the problem: after each cut, both pieces are visited completely.

Take a chain whose speeds rise from one end to the other. Each cut takes away one computer, and the rest is counted again: n + (n − 1) + … steps. I counted 500,499 visits for n = 1,000 and 2,000,999 for n = 2,000. For n = 200,000 that makes about 2 · 10^10. If every cut halves its piece, there are only about n · log₂ n visits. But I can't rely on this. A random tree with 200,000 computers and random speeds needed 2.7 · 10^9 visits.

#### Space complexity

**O(n)**: the lists, the sorted array, and a queue.

#### The bridge to the next approach

> "The formula is what I want: speed times p times q. Only finding p and q is expensive, because a piece doesn't know its size after a cut.
>
> Now read the table from the bottom to the top. At first everybody is alone. Then 4 and 5 are joined, then 2 and 3, then 1 comes to them. Each line backwards is a merge of two groups, and the size of the merged group is p + q. For that I don't have to count anything. Merging groups and knowing their sizes is what union-find does.
>
> So I go from fast to slow, and add connections instead of cutting them."

### Approach 3: Join groups from fast to slow (recommended)

#### What I say out loud

> "I sort the connections from fast to slow. At first, every computer is a group of its own. A connection with speed x joins two groups with p and q computers. Everything inside the groups is at least as fast as x. So for each pair with one computer in each group, x is the slowest speed on the route. I add x times p times q and merge."

#### Intuition

**Union-find** stores each group as a small tree of pointers. The computer at the top is the **root**, and it knows the size of its group. `find(x)` walks up to the root. Joining two groups means that one root points to the other, and the sizes are added. The details are in [[cses-road-construction|Road Construction]] and in the lesson [[a8-union-find|Union-Find]].

```text
Example 2: joining from fast to slow

     {1}  {2}  {3}  {4}  {5}  {6}
4-5   |    |    |    \____/    |      7 · 1 · 1 =  7
2-3   |    \____/       |      |      7 · 1 · 1 =  7
1-2   \______/          |      |      4 · 1 · 2 =  8
4-6       |             \______/      3 · 2 · 1 =  6
2-4       \_________________/         2 · 3 · 3 = 18
                                           sum    46
```

Notice the last join. At this moment, {1, 2, 3} contains only the speeds 7 and 4, and {4, 5, 6} only 7 and 3. All of them are faster than 2. That's why the 2 decides for all nine pairs.

#### Algorithm

1. Read the connections. Put `speed · 1,000,000 + number` into a `long[]` and sort it.
2. Every computer is its own group with size 1.
3. Go through the sorted array from the end to the beginning. For the connection a–b with speed x: find the roots of a and b, add x · (size of one) · (size of the other), and merge the groups.
4. Print the sum.

#### Why it is correct

**Invariant:** after some connections, the sum contains d(a, b) for exactly those pairs that are in the same group.

- **At the start,** everybody is alone and the sum is 0.
- **One step:** the connection joins the groups P and Q. They are different, because the network is a tree and a connection inside a group would close a circle. The pairs that are new in one group are those with one computer in P and one in Q. There are p · q of them.
- **Their speed is x:** the only route between them goes through P, over the new connection, and through Q. The parts inside P and Q use connections that were added before, so their speed is at least x. The smallest number on the route is x.
- **At the end,** all computers are in one group, so all pairs are counted, each one once.

**Equal speeds:** "at least x" is all I need. If two connections have the same speed, it doesn't matter which one comes first. The pairs may be credited to the other connection, but with the same number.

**The 30-second version to say to the interviewer:**

> "I count pairs per connection. I add the connections from fast to slow. When one with speed x joins two groups of sizes p and q, everything inside the groups is at least as fast. So x is the slowest speed for all p times q pairs between them. Each pair becomes connected exactly once, so it's counted once. Union-find gives me the sizes. The sort costs n log n, the rest is almost linear. The sum can reach 2 times 10 to the 16, so I use long."

#### Dry run

Example 2. The sorted array ends with 7000003 and before that 7000001: speed 7, connection number 3 (4–5) and number 1 (2–3). So 4–5 comes first.

| Connection | x | Roots and sizes | Pairs | Sum | Parents of 1 … 6 |
|---|---|---|---|---|---|
| start | | all have size 1 | | 0 | 1, 2, 3, 4, 5, 6 |
| 4–5 | 7 | 4 (1), 5 (1) | 1 | 7 | 1, 2, 3, 4, 4, 6 |
| 2–3 | 7 | 2 (1), 3 (1) | 1 | 14 | 1, 2, 2, 4, 4, 6 |
| 1–2 | 4 | 1 (1), 2 (2) | 2 | 22 | 2, 2, 2, 4, 4, 6 |
| 4–6 | 3 | 4 (2), 6 (1) | 2 | 28 | 2, 2, 2, 4, 4, 4 |
| 2–4 | 2 | 2 (3), 4 (3) | 9 | 46 | 2, 2, 2, 2, 4, 4 |

It prints `46`. In the row of 1–2, the group of 2 is larger, so 1 goes below 2.

#### Java code

```java title="Approach 3: join groups from fast to slow (recommended)"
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

    public static void main(String[] args) throws IOException {
        in = new BufferedReader(new InputStreamReader(System.in));
        st = new StringTokenizer("");
        int n = nextInt();
        int[] a = new int[n - 1], b = new int[n - 1];
        long[] order = new long[n - 1];                // speed and number of a connection in one long
        for (int i = 0; i < n - 1; i++) {
            a[i] = nextInt();
            b[i] = nextInt();
            order[i] = nextInt() * 1_000_000L + i;
        }
        Arrays.sort(order);

        parent = new int[n + 1];
        size = new int[n + 1];
        for (int c = 1; c <= n; c++) {
            parent[c] = c;                             // every computer is its own group
            size[c] = 1;
        }
        long sum = 0;
        for (int j = n - 2; j >= 0; j--) {             // from fast to slow
            long x = order[j] / 1_000_000;
            int i = (int) (order[j] % 1_000_000);
            sum += x * join(a[i], b[i]);
        }
        System.out.println(sum);
    }

    /** Joins the groups of a and b, and returns how many pairs of computers this connects. */
    static long join(int a, int b) {
        int ra = find(a), rb = find(b);                // never the same: the network is a tree
        if (size[ra] < size[rb]) {
            int t = ra;
            ra = rb;
            rb = t;
        }
        long pairs = (long) size[ra] * size[rb];       // one end in each group
        parent[rb] = ra;                               // the smaller group goes below the larger one
        size[ra] += size[rb];
        return pairs;
    }

    /** The representative of the group of x. Shortens the path on the way. */
    static int find(int x) {
        while (parent[x] != x) {
            parent[x] = parent[parent[x]];
            x = parent[x];
        }
        return x;
    }

    static int nextInt() throws IOException {
        while (!st.hasMoreTokens()) st = new StringTokenizer(in.readLine());
        return Integer.parseInt(st.nextToken());
    }
}
```

#### Time complexity

**O(n log n).** Sorting n − 1 numbers takes O(n log n), for n = 200,000 roughly 200,000 · 18 = 3.6 · 10^6 comparisons. Then there are n − 1 joins. Each costs O(α(n)) amortised, where α is the inverse Ackermann function, at most 4 in practice. For a random tree of the largest size, all calls of `find` together followed 193,798 pointers. Approach 2 needed 2.7 · 10^9 visits for the same tree.

#### Space complexity

**O(n)**: the ends of the connections, the sorted array, and two arrays for union-find. No neighbour lists are needed.

## 5. Comparison table

n = computers. The network has n − 1 connections. Nothing here depends on chance.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Search from every computer | O(n²) | O(n²), 4 · 10^10 visits | O(n) |
| 2. Cut the slowest connection first | O(n²) | O(n²), 2 · 10^10 visits for a chain with rising speeds | O(n) |
| 3. Join groups from fast to slow | O(n log n) | O(n log n) | O(n) |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Search from every computer | Gives d for each single pair | Visits all pairs | If the single values are needed, or to test |
| 2. Cut the slowest connection first | Leads to the formula p · q | Has to count the pieces again after each cut | As a step in the explanation |
| 3. Join groups from fast to slow | Short; sizes come for free | The order and the `long` arithmetic must be right | The answer |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 3. The way there is worth telling: "the slowest connection decides for p · q pairs", and then "backwards, cutting becomes joining".

**Is it optimal?** Nearly. Each connection must be read, so Ω(n) is a lower bound. The sort adds the factor log n. As the speeds are whole numbers up to 10^6, one could sort by counting in O(n + 10^6). For n = 200,000 this makes no real difference.

**When another one is better in practice:** if somebody wants the speed for each single pair of a small network, Approach 1 is right. The output itself then has about n² / 2 numbers.

**Where to stop:** after Approach 3 and the calculation of the largest sum.

## 7. Interview script: code it and test it

### What I say while coding

> "I don't sort objects. Each connection becomes one `long`: speed times a million plus its number. The number is below a million, so the two parts don't mix. Then `Arrays.sort` works on plain numbers, without a comparator."

> "`nextInt() * 1_000_000L`: the L makes the multiplication a `long` one. The value can be 10^12."

> "Sorting is ascending, so I walk from the end to the beginning. The last index is n − 2."

> "`(long) size[ra] * size[rb]`: the cast stands before the multiplication. Two groups with 100,000 computers have 10^10 pairs. That doesn't fit into an `int`."

> "I read the sizes at the roots, not at a and b. And I read them before I change them."

> "For n = 1, the arrays have the length 0 and the loop starts at −1. So nothing happens, and it prints 0."

### Testing out loud

**Example 1 (normal case):** 1–2 with speed 5: one pair, 5. 2–4 with 2: groups of 2 and 1, 4 more, 9. 2–3 with 1: groups of 3 and 1, 3 more. Prints `12`. Correct.

**Example 2:** see the dry run. Prints `46`. Correct.

**One computer:** no connection. Prints `0`. Correct.

**Two computers with the largest speed:** one pair. Prints `1000000`. Correct.

**All speeds equal:** a chain of 4 with speed 3. Joined in the order 3–4, 2–3, 1–2 with 1, 2 and 3 pairs. (1 + 2 + 3) · 3 = 18, and that is 6 pairs times 3. Correct.

**Speeds that rise along a chain:** 3–4 first: 3 · 1. Then 2–3: 2 · 2. Then 1–2: 1 · 3. Prints `10`. Correct.

**A star with equal speeds in it:** 9 for 3–4, then 3–5 with 4 · 2, then 3–1 with 4 · 3, then 3–2 with 1 · 4. 9 + 8 + 12 + 4 = 33. Correct.

**Official tests:** all three approaches pass the 2 CSES tests stored with this site. One is Example 1, the other has 1,000 computers. My own largest tests for Approach 3 have 200,000 computers: a random tree with all speeds 10^6, which gives the largest sum 19,999,900,000,000,000, a chain and a star.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 4 min | Tree, smallest speed, pairs once, size of the sum |
| Search from everywhere | 4 min | O(n²), and the block of equal numbers |
| The slowest connection | 7 min | p · q pairs, cutting, why it is slow |
| Joining | 5 min | Turn the order round, sizes from union-find |
| Code | 9 min | Packed sort, join, `long` |
| Trace | 4 min | Example 2 |
| Challenges and follow-ups | 12 min | Equal speeds, circles in the network, single queries |

**Where the time should go:** into the change from "speed per pair" to "pairs per connection". After that, the program follows from two sentences.

**If you get stuck:**

1. Take the slowest connection of a small drawing and mark all pairs that use it.
2. If you see the cutting but not the joining, write Approach 2 and say that the counting is the slow part. Then read your own table from the end.
3. If you are not sure about the order, test it with Example 1. The wrong order gives 20.

## 9. Interviewer challenges

### About the idea

#### Why must you go from fast to slow? What happens in the other direction?

**What they are testing:** whether the order is understood or guessed.

**How to reason:** ask what is known about the connections inside the two groups when a new one comes.

**What I say:** "When I add x, everything inside the groups must be at least as fast. Then x is the minimum. From slow to fast, everything inside is slower or equal, so x is the *maximum* on the route. The program then computes the sum of the fastest connections. For Example 1 that's 20 instead of 12."

**Nuance:** so the same code solves two problems. For "the most expensive toll on the route", the ascending order is the right one.

#### Two connections have the same speed. Does the result depend on which one comes first?

**What they are testing:** whether the proof has a hole at equal values.

**How to reason:** look for the place where the proof compares two speeds. Is it "greater" or "at least"?

**What I say:** "No. I only need that everything inside the groups is at least as fast as x. With equal speeds that's still true. A pair can have two slowest connections on its route. The one that is added last gets the pair, and both have the same speed. So the sum stays the same."

**Nuance:** the single contributions do depend on the order. In a chain of four with equal speeds, going from right to left gives the connections 1, 2 and 3 pairs. If the middle one came last, it would get 4 pairs, and the outer ones 1 each. The total is 6 both times.

#### Could you make the cutting version fast as well?

**What they are testing:** whether you can improve an idea instead of dropping it.

**How to reason:** after a cut, the size of the whole piece is known from before. So it is enough to count one side.

**What I say:** "Yes. I'd search from both ends at the same time, one step each, and stop when one side is finished. That's the smaller side, and the other size is the difference. Each computer is on the smaller side at most log₂ n times, because its piece at least halves each time. So it's O(n log n). But I'd have to store the sizes of the pieces and take cut connections out of the lists. Joining needs none of that."

**Nuance:** this version is useful if the connections are cut in an order that is not known in advance. Union-find can't do that.

### About the code

#### Where exactly do you need `long`?

**What they are testing:** care with overflow, beyond "use long everywhere".

**How to reason:** go through each product and put in the largest values.

**What I say:** "In three places. The number of pairs of one join can be 100,000 · 100,000 = 10^10. The sum can be 2 · 10^16. And the packed sort value can be 10^12. For the pairs, the cast must come before the multiplication. `(long) (p * q)` would multiply two `int` values first, and convert the wrong result."

**Nuance:** two groups of 46,341 computers are enough for an overflow. The smaller tests will not show it. For a chain of 100,000 computers with its slowest connection, speed 1, in the middle and speed 2 elsewhere, the right sum is 7,499,900,000. With `int` pairs I got 3,204,932,704.

## 10. Follow-up questions the interviewer might ask

**"The network has more than n − 1 connections. The speed of a pair is that of its best route."**
Use the same loop, but skip a connection if both ends are in the same group already. They are connected by faster routes, so it can't help. The connections that remain form a maximum spanning tree. With m connections: O(m log m) time, O(n + m) space. [[cses-road-reparation|Road Reparation]] uses the same loop from cheap to expensive.

**"Answer many questions: what is d(a, b)?"**
Keep the union-find tree without shortening paths, and store at each pointer the speed of the join that created it. Because the smaller group always goes below the larger one, the tree is at most log₂ n high. Climb from a and b until they meet. The slowest speed on the way is d(a, b). O(log n) per question, O(n) space. [[cses-new-roads-queries|New Roads Queries]] works like this.

**"For many values s: how many pairs have a speed of at least s?"**
While joining, write down the speed and the number of pairs connected so far. This list is sorted. Each question is a binary search. O(n log n + q log n) time for q questions, O(n) space.

**"Now the speed is replaced by a length, and d(a, b) is the sum of the lengths on the route."**
Then no order is needed. Each connection lies on the route of all pairs that it separates in the whole tree. With s computers on one side, it contributes x · s · (n − s). One search computes all s. O(n) time and space. [[cses-tree-distances-ii|Tree Distances II]] is close to this.

**"The speed of a connection changes, and you must print the new sum."**
Changing one speed can change the order, and so the joins after it. The easy way sorts again: O(n log n) per change. If only the slowest speeds change among themselves, the first joins stay the same and can be kept.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Adding p + q instead of p · q.** Each computer of one group forms a pair with each computer of the other. With p + q, Example 1 gives 20 (verified).
- **Counting with the sizes of the full tree.** The connection 1–2 in Example 2 separates 1 computer from 5. But it decides only for 1 · 2 pairs, because 2–4 is slower and takes the rest.
- **Leaving out the sort.** Joining in the order of the input, from the last line to the first, gives 19 for Example 1 and 71 for Example 2 (verified).

### Implementation mistakes

> [!MISTAKE] Reading the size at a and b instead of at their roots
> Only the root knows the size of its group. With `size[a] * size[b]`, Example 1 gives 8 instead of 12. Example 2 still gives 46, because there both ends happen to be roots at every join (both verified). So one passing example proves nothing here.

- **Sorting in the wrong direction.** Example 1 gives 20, and Example 2 gives 83 (verified).
- **`int` for the sum.** A chain of 3,000 computers with speed 10^6 has the sum 4,498,500,000,000. With `int` the program prints 1,669,241,088 (verified).
- **Counting each pair twice in Approach 1.** Without the condition `c > start`, Example 1 gives 24 (verified, with `c != start`).

## 12. Pattern recognition

**The pattern:** a value per pair is decided by one edge. So count for each edge how many pairs it decides for. Processing the edges in sorted order makes this a merge of groups.

**Signals in the problem statement:**

- "The sum over all pairs", with far too many pairs to visit.
- The value of a route is a minimum or a maximum, not a sum.
- The input is a tree, or only the best routes matter.
- All edges are known in advance, so I may choose their order.

**Related problems in this list:**

- [[cses-road-construction|Road Construction]]: union-find with sizes, in the order of the input.
- [[cses-network-breakdown|Network Breakdown]]: cutting turned into joining by going backwards in time.
- [[cses-road-reparation|Road Reparation]]: sort the edges and join, to build a cheapest network.
- [[cses-new-roads-queries|New Roads Queries]]: the slowest or latest edge between two given cities.
- [[cses-tree-distances-ii|Tree Distances II]]: sums over routes where every edge counts, not only one.

**Takeaway:** when one edge decides for a pair, don't ask each pair. Ask each edge.

## 13. 60-second revision card

**Key insight:** added from fast to slow, a connection with speed x that joins groups of p and q computers is the slowest one for exactly p · q pairs.

**Invariant:** the sum contains d(a, b) for exactly the pairs that are in the same group.

**Complexity:** O(n log n) time for the sort, O(n) space.

**Code skeleton:**

```java title="Transfer Speeds Sum"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.Arrays;
import java.util.StringTokenizer;

public class Main {
    static int[] parent;

    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        int n = Integer.parseInt(in.readLine().trim());
        int[] a = new int[n - 1], b = new int[n - 1], size = new int[n + 1];
        long[] order = new long[n - 1];
        for (int i = 0; i < n - 1; i++) {
            StringTokenizer st = new StringTokenizer(in.readLine());
            a[i] = Integer.parseInt(st.nextToken());
            b[i] = Integer.parseInt(st.nextToken());
            order[i] = Integer.parseInt(st.nextToken()) * 1_000_000L + i;
        }
        Arrays.sort(order);
        parent = new int[n + 1];
        for (int c = 1; c <= n; c++) {
            parent[c] = c;
            size[c] = 1;
        }
        long sum = 0;
        for (int j = n - 2; j >= 0; j--) {
            int i = (int) (order[j] % 1_000_000);
            int p = find(a[i]), q = find(b[i]);
            if (size[p] < size[q]) { int t = p; p = q; q = t; }
            sum += order[j] / 1_000_000 * size[p] * size[q];       // long from the first factor on
            parent[q] = p;
            size[p] += size[q];
        }
        System.out.println(sum);
    }

    static int find(int x) {
        while (parent[x] != x) x = parent[x] = parent[parent[x]];
        return x;
    }
}
```

**Main traps:**

- From fast to slow, not the other way.
- p · q pairs, as `long`, with the cast before the multiplication.
- Sizes are read at the roots.
- n = 1 gives 0.

**What to say in one breath:** "I sort the connections from fast to slow and join groups with union-find. A connection with speed x that joins p and q computers is the slowest one between them, so it adds x times p times q. Every pair is joined exactly once. O(n log n), with long for the sum."
