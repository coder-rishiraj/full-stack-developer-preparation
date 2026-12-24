---
problemId: cses-tournament-graph-distribution
title: Tournament Graph Distribution
source: cses
sourceUrl: https://cses.fi/problemset/task/3232
difficulty: hard
patterns: [counting, dp, strongly-connected-components, combinatorics]
relatedLessons: [a8-scc, a11-1d-dp, a11-2d-dp, a9-combinations, a1-time-complexity]
companies: []
timeToSolve: 45
---

## 1. Problem restatement

There are n nodes, numbered from 1 to n. Between every two nodes there is exactly one arrow, in one of the two directions. Such a graph is called a tournament: think of n players, and each pair plays once. The arrow goes from the winner to the loser.

Two nodes belong to the same strongly connected component if you can walk along arrows from the first to the second and also back. So every tournament has some number k of components, between 1 and n.

For each k from 1 to n, count the tournaments with exactly k components. Print each count modulo 10^9 + 7, that is, its remainder when divided by 10^9 + 7.

**Example 1** (the CSES example)

- Input: `3`
- Output: `2`, `0`, `6` (one number per line)
- Why: with three nodes there are three pairs, so 2³ = 8 tournaments. Two of them are cycles: 1 → 2 → 3 → 1 and the same cycle backwards. There, everything is one component. The other six have a first, a second and a third place, and each node is a component of its own. Exactly two components are impossible.

**Example 2** (an extra example)

- Input: `4`
- Output: `24`, `16`, `0`, `24`
- Why: these are 2⁶ = 64 tournaments in total. The 16 with two components consist of a cycle of three nodes and one more node, which wins against all three or loses against all three.

**What the problem statement guarantees**

- 1 ≤ n ≤ 500.
- Time limit: 1 second (memory limit 512 MB).

## 2. Practice first: try it before reading on

If you have not solved this yet, stop here and try. The small cases tell you a lot about the shape of these graphs.

**How to practise**

1. Set a timer for 45 minutes and talk out loud.
2. Draw a tournament with 5 nodes and find its components. How are the arrows between two components directed?
3. Write a program that tries all tournaments. How large can n be?
4. Then try to describe a tournament by its components, and count the descriptions.
5. Test with n = 1, 2, 3 and 4. For each n, the sum of all counts must be the number of all tournaments.

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> Take two different components X and Y. Suppose one arrow goes from X to Y, and another one from Y to X. What does this mean for the nodes of X and Y?

> [!HINT] Hint 2: the kind of tool you need
> The components stand in a line, and all arrows between them go from the earlier one to the later one. So a tournament is an ordered list of groups of nodes, with a strongly connected tournament inside each group. Count with a table over "number of components" and "number of nodes".

> [!HINT] Hint 3: almost the whole plan
> There are T(m) = 2^(m(m − 1)/2) tournaments with m nodes. Let S(m) be the number of those with one single component. The others have a first component with s < m nodes: S(m) = T(m) − sum of C(m, s) · S(s) · T(m − s). Then let ways[k][m] be the number with k components. Choose the first component: ways[k][m] = sum over s of C(m, s) · S(s) · ways[k − 1][m − s].

**Check yourself before revealing the walkthrough**

- [ ] n = 3 gives 2, 0, 6 and n = 4 gives 24, 16, 0, 24
- [ ] n = 1 gives 1, and n = 2 gives 0, 2
- [ ] I can say why the components stand in a line
- [ ] I can say why I choose C(m, s) nodes and don't divide by k!
- [ ] I can say how many steps my program needs for n = 500

## 3. Interview script: understand the problem (≈4 min)

**Me:** The nodes are numbered. So the two cycles of three nodes are different graphs?

**Interviewer:** Yes. The answer for n = 3 and k = 1 is 2.

**Me:** Let me look at the shape. I draw a tournament with 4 nodes: 1, 2, 3 form a cycle, and node 4 loses against all of them.

```mermaid title="A tournament with 4 nodes and 2 components"
flowchart LR
    subgraph X["first component"]
        A["1"] --> B["2"]
        B --> C["3"]
        C --> A
    end
    subgraph Y["second component"]
        D["4"]
    end
    A --> D
    B --> D
    C --> D
```

**Me:** From 4 there is no way back. All three arrows between the two components point to the right. If one of them were turned around, say 4 → 1, then I could walk 2 → 4 → 1 → 2, and node 4 would join the cycle.

**Interviewer:** Is this always so?

**Me:** I think so. If two components had arrows in both directions between them, I could walk from one to the other and back. Inside a component I can reach everything. So they would be one component. Between two different components, all arrows go in the same direction.

**Interviewer:** And with three components?

**Me:** Then each component wins or loses as a whole against each other one. They can't go around in a circle, because then they'd be one component. So there is a ranking of the components. That's what I want to use for counting.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| 1 ≤ n ≤ 500 | n³ = 1.25 · 10^8. A table with n³/6 short steps fits. |
| Exactly one arrow per pair | There are 2^(n(n − 1)/2) tournaments. For n = 500 the exponent is 124,750. |
| All k from 1 to n are asked | One calculation should produce all of them together. |
| Answer modulo 10^9 + 7 | Sums, products and differences are reduced at each step. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| The nodes are numbered | I choose *which* nodes belong to a component, so binomial coefficients appear. |
| Counts that are 0 are printed too | There are always exactly n lines. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| A single node is one component | Then n = 1 gives 1. |
| The number is printed as a remainder from 0 to 10^9 + 6 | A subtraction must not leave a negative number. |

### Edge cases I will keep in mind

- n = 1: one graph, one component.
- n = 2: never one component, so `0` and `2`.
- k = n − 1 for n ≥ 2: always 0, because there is no component with exactly two nodes.
- k = n: the components are single nodes in a line, so n! graphs.
- The largest n = 500.

## 4. Think out loud: from first idea to best solution

> "I can try all graphs for small n and count components. For larger n, I need a description of the graph that I can count: the ranking of the components. First I'd list all possible sizes, and then I'd put equal remainders together in a table."

### Approach 1: Try all tournaments (too slow)

#### What I say out loud

> "Each pair is one bit: 0 means the smaller number wins, 1 means the larger one wins. I go through all patterns of bits. For each one I compute who can reach whom, and count the components."

#### Intuition

There are n(n − 1)/2 pairs. A number with that many bits describes one tournament.

```text
n = 3, pairs in this order: pair 0 = (1,2), pair 1 = (1,3), pair 2 = (2,3)

bits (pair 2, 1, 0)   arrows                    components
010                   1->2   3->1   2->3        one: 1 -> 2 -> 3 -> 1
101                   2->1   1->3   3->2        one: 1 -> 3 -> 2 -> 1
000                   1->2   1->3   2->3        three: 1, then 2, then 3
```

Notice that only two of the eight patterns form a cycle.

#### Algorithm

1. For each pattern: build the table `reach[a][b]`, with `reach[a][a]` = true.
2. For each middle node `via`: if a reaches `via` and `via` reaches b, then a reaches b. This is the method of Floyd and Warshall, see [[cses-shortest-routes-ii|Shortest Routes II]].
3. Two nodes share a component if both reach each other. Count the nodes that are the smallest of their component.

#### Why it is correct

Every tournament is one pattern, and every pattern is one tournament. The table of step 2 is complete, since it allows each node as a middle node. Every component has exactly one smallest node.

#### Dry run

n = 3, all eight patterns, as the program saw them.

| Bits | Components | Counters for k = 1, 2, 3 afterwards |
|---|---|---|
| 000 | 3 | 0, 0, 1 |
| 001 | 3 | 0, 0, 2 |
| 010 | 1 | 1, 0, 2 |
| 011 | 3 | 1, 0, 3 |
| 100 | 3 | 1, 0, 4 |
| 101 | 1 | 2, 0, 4 |
| 110 | 3 | 2, 0, 5 |
| 111 | 3 | 2, 0, 6 |

#### Java code

```java title="Approach 1: try all tournaments (only for small inputs)"
import java.util.Scanner;

public class Main {
    public static void main(String[] args) {
        int n = new Scanner(System.in).nextInt();
        int pairs = n * (n - 1) / 2;
        long[] answer = new long[n + 1];
        for (long arrows = 0; arrows < 1L << pairs; arrows++) {
            answer[components(n, arrows)]++;
        }
        StringBuilder out = new StringBuilder();
        for (int k = 1; k <= n; k++) out.append(answer[k] % 1_000_000_007).append('\n');
        System.out.print(out);
    }

    /** Bit number p of "arrows" is the direction of pair p. */
    static int components(int n, long arrows) {
        boolean[][] reach = new boolean[n][n];
        int p = 0;
        for (int a = 0; a < n; a++) {
            reach[a][a] = true;
            for (int b = a + 1; b < n; b++, p++) {
                if ((arrows >> p & 1) == 0) reach[a][b] = true;
                else reach[b][a] = true;
            }
        }
        for (int via = 0; via < n; via++) {
            for (int a = 0; a < n; a++) {
                for (int b = 0; b < n; b++) if (reach[a][via] && reach[via][b]) reach[a][b] = true;
            }
        }
        int found = 0;
        for (int a = 0; a < n; a++) {
            boolean smallest = true;                    // is a the smallest node of its component?
            for (int b = 0; b < a; b++) if (reach[a][b] && reach[b][a]) smallest = false;
            if (smallest) found++;
        }
        return found;
    }
}
```

#### Time complexity

**O(2^(n(n − 1)/2) · n³).** For n = 6 there are 32,768 graphs, for n = 7 there are 2,097,152, and for n = 8 there are 268,435,456. This ends at n = 7.

#### Space complexity

**O(n²)** for the table `reach`.

#### The bridge to the next approach

> "The program looks at every arrow, although most arrows are forced: between two components they all point the same way. If I know the components and their order, only the arrows inside the components are free. So I count lists of components instead of graphs."

### Approach 2: List the sizes of the components (too slow)

#### What I say out loud

> "First I need the number of tournaments that are one single component. I get it by subtracting: all tournaments, minus those that have a first component which isn't everything. Then I go through all ordered lists of sizes that add up to n. For each list I multiply: choose the nodes, and choose a strongly connected tournament for each group."

#### Intuition

**The components stand in a line.** Here is the full argument.

1. Between two different components, all arrows have the same direction. Otherwise I could go there and back, and they would be one component.
2. There is a component that wins against all others. To find it, start at any component. If another one wins against it, go there, and repeat. I can never return to a component I left, since that would be a walk in a circle, and all components on it would be one. So I must stop, at a component against which nobody wins.
3. Remove it and repeat. This gives a first, a second, a third component, and so on. The order is unique, because at each step only one component wins against all others that are left.

```text
   { 2, 5, 6 }   ===>   { 3 }   ===>   { 1, 4, 7 }
     cycle              alone            cycle

   all arrows between the groups point to the right
   free: which nodes are in which group, and the arrows inside a group
```

Notice that the other direction works too. Any ordered list of groups, with a strongly connected tournament inside each one, gives exactly one tournament. No two lists give the same.

**Counting one single component.** Let T(m) be the number of all tournaments with m nodes, and S(m) the number of those that are strongly connected. If a tournament isn't strongly connected, its first component has s < m nodes. Choose these nodes: C(m, s) ways. Choose their arrows: S(s) ways. The other m − s nodes may form any tournament: T(m − s) ways. So

> S(m) = T(m) − sum over s = 1 … m − 1 of C(m, s) · S(s) · T(m − s).

#### Algorithm

1. Compute the binomial coefficients with Pascal's triangle, `C(a, b) = C(a − 1, b − 1) + C(a − 1, b)`.
2. Compute T(m) = T(m − 1) · 2^(m − 1): the new node m has m − 1 arrows.
3. Compute S(m) for m = 1 to n with the rule above.
4. `split(left, parts, ways)`: if no node is left, add `ways` to the answer for `parts`. Otherwise try every size for the next component, choose its nodes among the `left` ones, and go on.

#### Why it is correct

By the argument above, a tournament corresponds to exactly one ordered list of node sets with strongly connected insides. For a fixed list of sizes, the nodes are chosen one group after the other, and each choice is independent of the arrows. So the product counts these lists. The recursion visits every ordered list of sizes once.

#### Dry run

n = 4. T is 1, 1, 2, 8, 64 for m = 0 to 4. The program computes S(1) = 1, S(2) = 0, S(3) = 2, S(4) = 24. For example, S(4) = 64 − 4 · 1 · 8 − 6 · 0 · 2 − 4 · 2 · 1 = 24.

| Sizes | Product | Components | Ways |
|---|---|---|---|
| 1, 1, 1, 1 | 4 · 3 · 2 · 1 | 4 | 24 |
| 1, 1, 2 | contains S(2) = 0 | 3 | 0 |
| 1, 2, 1 | contains S(2) = 0 | 3 | 0 |
| 1, 3 | (4 · 1) · (1 · 2) | 2 | 8 |
| 2, 1, 1 | contains S(2) = 0 | 3 | 0 |
| 2, 2 | contains S(2) = 0 | 2 | 0 |
| 3, 1 | (4 · 2) · (1 · 1) | 2 | 8 |
| 4 | 1 · 24 | 1 | 24 |

The sums are 24, 16, 0, 24, and together 64. The two lines with 8 are the two orders of "cycle" and "single node".

#### Java code

```java title="Approach 2: list the sizes of the components (only for small inputs)"
import java.util.Scanner;

public class Main {
    static final long MOD = 1_000_000_007;

    public static void main(String[] args) {
        int n = new Scanner(System.in).nextInt();
        long[][] choose = new long[n + 1][n + 1];
        for (int a = 0; a <= n; a++) {
            choose[a][0] = 1;
            for (int b = 1; b <= a; b++) choose[a][b] = (choose[a - 1][b - 1] + choose[a - 1][b]) % MOD;
        }
        long[] all = new long[n + 1];                   // all[m] = 2^(m(m-1)/2): every tournament
        all[0] = 1;
        long two = 1;                                   // 2^(m-1)
        for (int m = 1; m <= n; m++, two = two * 2 % MOD) all[m] = all[m - 1] * two % MOD;

        long[] strong = new long[n + 1];                // strong[m]: one single component
        for (int m = 1; m <= n; m++) {
            strong[m] = all[m];
            for (int first = 1; first < m; first++) {
                long split = choose[m][first] * strong[first] % MOD * all[m - first] % MOD;
                strong[m] = (strong[m] + MOD - split) % MOD;
            }
        }

        long[] answer = new long[n + 1];
        split(n, 0, 1, choose, strong, answer);
        StringBuilder out = new StringBuilder();
        for (int k = 1; k <= n; k++) out.append(answer[k]).append('\n');
        System.out.print(out);
    }

    /** "left" nodes are not in a component yet; "ways" belongs to the "parts" components chosen so far. */
    static void split(int left, int parts, long ways, long[][] choose, long[] strong, long[] answer) {
        if (left == 0) {
            answer[parts] = (answer[parts] + ways) % MOD;
            return;
        }
        for (int size = 1; size <= left; size++) {
            long next = ways * choose[left][size] % MOD * strong[size] % MOD;
            split(left - size, parts + 1, next, choose, strong, answer);
        }
    }
}
```

#### Time complexity

**O(2^n)** for the recursion. Each of the n − 1 borders between nodes in a row is either a cut or not, so there are 2^(n − 1) ordered lists of sizes. The recursion makes 2^n calls; I counted 1,048,576 for n = 20. The preparation costs O(n²).

#### Space complexity

**O(n²)** for the table of binomial coefficients. The recursion is at most n calls deep.

#### The bridge to the next approach

> "Whether I started with 1, 3 or with 3, 1: afterwards, the same number of nodes is left and the same number of components is made. The rest of the work is identical. So I need only one number for each pair (components, nodes). There are n² pairs instead of 2^n lists."

### Approach 3: A table over components and nodes (recommended)

#### What I say out loud

> "`ways[k][m]` is the number of tournaments with m nodes and exactly k components. I decide on the first component: its size s, its nodes, its arrows. What remains is a tournament with m − s nodes and k − 1 components. One row for k is enough, since it only reads the row for k − 1."

#### Intuition

```mermaid title="ways[2][4]: decide on the first component"
flowchart TD
    W["4 nodes, 2 components"] -->|"first has 1 node: 4 ways"| A["3 nodes, 1 component: 2"]
    W -->|"first has 2 nodes: 0 ways"| B["2 nodes, 1 component: 0"]
    W -->|"first has 3 nodes: 8 ways"| C["1 node, 1 component: 1"]
    A --> S["4 * 2 + 0 * 0 + 8 * 1 = 16"]
    B --> S
    C --> S
```

Notice the 8 ways for three nodes: C(4, 3) = 4 choices of nodes times S(3) = 2 cycles.

The product C(m, s) · S(s) doesn't depend on k. So I compute it once for all m and s and call it `first[m][s]`. The diagonal `first[m][m]` is S(m), because the first component contains all nodes in exactly this case.

#### Algorithm

1. Prepare `choose` and `all` as before.
2. For each m from 1 to n: for s < m, set `first[m][s] = C(m, s) * first[s][s]`. Subtract `first[m][s] * all[m - s]` from `all[m]`. What is left is `first[m][m]`.
3. Row for k = 0: `ways[0] = 1`, all others 0. No nodes and no components: one empty graph.
4. For k = 1 to n: `next[m]` = the sum of `first[m][s] * ways[m - s]` over s. Since the k − 1 other components need at least one node each, s goes up to m − k + 1.
5. Print `ways[n]` after each round.

This is a [[a11-2d-dp|table of partial results]] in two directions, stored row by row.

#### Why it is correct

Every tournament with k ≥ 1 components has exactly one first component. After removing it, the ranking of the others stays the same, so k − 1 components are left. The other way round, put a strongly connected tournament in front of any tournament with k − 1 components, with all arrows pointing away from it. The result has exactly k components, because nothing leads back to the new nodes. So the sum over the first component counts every tournament once.

**Invariant:** after round k, `ways[m]` is the number of tournaments with m numbered nodes and exactly k components, for every m ≤ n.

**Why no division by k!:** the components have a fixed order given by the arrows. "First" is not a choice of mine.

**The 25-second version:** "The strongly connected components of a tournament stand in a line, and all arrows between them point forward. So a tournament is an ordered list of groups with a strongly connected tournament in each. I count strongly connected tournaments by subtracting those with a smaller first component. Then a table over the number of components and nodes: choose the first component, and look up the rest. That's about n cubed over 6 steps."

#### Dry run

n = 4. First the table `first[m][s]`:

| m | s = 1 | s = 2 | s = 3 | s = 4 |
|---|---|---|---|---|
| 1 | 1 | | | |
| 2 | 2 | 0 | | |
| 3 | 3 | 0 | 2 | |
| 4 | 4 | 0 | 8 | 24 |

Then the rounds. The last column is printed.

| k | m = 0 | m = 1 | m = 2 | m = 3 | m = 4 | How the last number is made |
|---|---|---|---|---|---|---|
| 0 | 1 | 0 | 0 | 0 | 0 | start |
| 1 | 0 | 1 | 0 | 2 | **24** | only s = 4 meets a value ≠ 0: 24 · 1 |
| 2 | 0 | 0 | 2 | 0 | **16** | 4 · 2 + 0 · 0 + 8 · 1 |
| 3 | 0 | 0 | 0 | 6 | **0** | 4 · 0 + 0 · 2 |
| 4 | 0 | 0 | 0 | 0 | **24** | 4 · 6 |

In round 1, the loop also passes s = 1, 2, 3. These steps multiply with `ways[3]`, `ways[2]`, `ways[1]` of round 0, which are 0.

#### Java code

```java title="Approach 3: a table over components and nodes (recommended)"
import java.util.Scanner;

public class Main {
    static final long MOD = 1_000_000_007;

    public static void main(String[] args) {
        int n = new Scanner(System.in).nextInt();
        long[][] choose = new long[n + 1][n + 1];
        for (int a = 0; a <= n; a++) {
            choose[a][0] = 1;
            for (int b = 1; b <= a; b++) choose[a][b] = (choose[a - 1][b - 1] + choose[a - 1][b]) % MOD;
        }
        long[] all = new long[n + 1];                   // all[m] = 2^(m(m-1)/2): every tournament
        all[0] = 1;
        long two = 1;                                   // 2^(m-1)
        for (int m = 1; m <= n; m++, two = two * 2 % MOD) all[m] = all[m - 1] * two % MOD;

        // first[m][s]: choose the s nodes of the first component of m nodes, and their arrows
        long[][] first = new long[n + 1][n + 1];
        for (int m = 1; m <= n; m++) {
            long strong = all[m];                       // take away: a first component with s < m nodes
            for (int s = 1; s < m; s++) {
                first[m][s] = choose[m][s] * first[s][s] % MOD;
                strong = (strong + MOD - first[m][s] * all[m - s] % MOD) % MOD;
            }
            first[m][m] = strong;
        }

        long[] ways = new long[n + 1];                  // ways[m]: m nodes in exactly k components
        ways[0] = 1;                                    // k = 0
        StringBuilder out = new StringBuilder();
        for (int k = 1; k <= n; k++) {
            long[] next = new long[n + 1];
            for (int m = k; m <= n; m++) {
                long sum = 0;
                for (int s = 1; s <= m - k + 1; s++) sum = (sum + first[m][s] * ways[m - s]) % MOD;
                next[m] = sum;
            }
            ways = next;
            out.append(ways[n]).append('\n');
        }
        System.out.print(out);
    }
}
```

#### Time complexity

**O(n³).** The innermost line runs 1 + 2 + … + (n − k + 1) times in round k. Over all rounds this is n(n + 1)(n + 2)/6. For n = 500 that's 20,958,500 steps (I counted them), each with one multiplication and one remainder. By the rough guide of 10^8 simple steps per second, this is a fraction of a second. The preparation costs O(n²).

#### Space complexity

**O(n²)** for `choose` and `first`: two tables with 501 · 501 numbers of 8 bytes, about 2 MB each. The rounds need only two rows.

## 5. Comparison table

n = number of nodes. Nothing here depends on chance.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Try all tournaments (too slow) | O(2^(n(n − 1)/2) · n³) | O(2^(n(n − 1)/2) · n³) | O(n²) |
| 2. List the sizes of the components (too slow) | O(2^n) | O(2^n) | O(n²) |
| 3. A table over components and nodes (recommended) | O(n³) | O(n³) | O(n²) |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Try all tournaments (too slow) | Needs no theory | Ends at n = 7 | To check the formulas |
| 2. List the sizes of the components (too slow) | Shows the structure directly, one product per list | 2^(n − 1) lists | As a step in the explanation, up to about n = 20 |
| 3. A table over components and nodes (recommended) | Short, all k together, also all smaller n | You must prove the line of components | The answer |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 3. Prove the line of components first, then write the two rules.

**Is it optimal?** I don't claim that. The output has only n numbers, and the rounds are repeated polynomial products, for which faster methods exist. For n = 500, 21 million steps are enough.

**When another one is better in practice:** if only k = 1 is asked, stop after the numbers S(m). That's O(n²).

**Where to stop:** after Approach 3. If the interviewer asks for more speed, say that the inner sum can add several products before it takes a remainder, as each product is below about 10^18 and a `long` holds up to 9.2 · 10^18.

## 7. Interview script: code it and test it

### What I say while coding

> "Pascal's triangle is enough for n = 500. I don't need inverses."

> "`all[m]` grows by a factor of 2^(m − 1), one factor 2 for each arrow of the new node."

> "`first[m][s]` is: which s nodes come first, and how are they connected inside. For s = m, I compute it by subtraction. The loop over m must go upwards, because it needs the smaller diagonal values."

> "In the subtraction I add MOD before I take the remainder, so that it doesn't become negative."

> "Then the rounds. I start with `ways[0] = 1`, the empty graph. I write into a new row, because the sum needs the values of the round before."

> "After each round I append `ways[n]`. All other entries are for smaller n."

### Testing out loud

**A normal case, n = 4:** the rounds give 24, 16, 0, 24. The sum is 64 = 2⁶. Correct.

**n = 1:** `first[1][1]` = 1. Round 1: `ways` = [0, 1]. It prints 1. Correct.

**n = 2:** `first[2]` is [–, 2, 0], since 2 − 2 · 1 · 1 = 0. Round 1 gives `ways[2]` = 0. Round 2 gives 2 · 1 = 2. It prints 0 and 2. Correct.

**k = n − 1:** in the runs for n = 2, 3, 4, 5, the last but one line is 0. n nodes in n − 1 components need one component with two nodes, and `first[2][2]` is 0. Correct.

**k = n:** the last lines are 1, 2, 6, 24, 120. That's n!. Correct.

**n = 5:** it prints 544, 240, 120, 0, 120. The sum is 1024 = 2¹⁰. Approach 1 prints the same. Correct.

**n = 500:** I can't check it by hand. The program's output agrees with the official test.

**Official tests:** the site stores all 10 CSES tests. Approach 3 passes them all. For n = 500, the whole run took less than 0.2 seconds, including the start of Java, measured on one laptop. Approach 2 passes the 5 tests with n ≤ 10. Approach 1 passes the 4 tests with n ≤ 4. I did not run the slow ones on larger tests.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 3 min | Numbered nodes, one arrow per pair, all k |
| Small cases | 5 min | n = 3 and n = 4 by hand |
| Structure | 9 min | One direction between components, the line, uniqueness |
| Counting one component | 6 min | Subtract by the first component |
| The table | 6 min | Rounds, start value, limits of the loop |
| Code | 7 min | Pascal, T, `first`, rounds |
| Test | 4 min | n = 1, 2, 3, sum check |
| Follow-ups | 5 min | Only k = 1, average number of components |

**Where the time should go:** into the structure. After that, both formulas are the same thought: "decide on the first component".

**If you get stuck:**

1. Draw the 16 tournaments for n = 4 and k = 2. All of them have a cycle and a single node.
2. If you don't find S(m), ask what a tournament looks like that is *not* strongly connected.
3. If the table doesn't come, write the recursion over lists of sizes. Then ask on what the rest of the recursion depends.

## 9. Interviewer challenges

### About the structure

#### Why can't the components form a circle?

**What they are testing:** whether you can prove the central claim.

**How to reason:** assume a circle and follow the arrows.

**What I say:** "Suppose X wins against Y, Y wins against Z, and Z wins against X. Then I can walk from any node in X to Y, then to Z, and back to X. Inside each component I can reach everything. So any node of the three can reach any other one. That means they are one component, and not three."

**Nuance:** in a general graph, the components also have no circle, but they needn't form a line, since two components can have no arrow between them. In a tournament, each pair of nodes has an arrow. That's what makes the order unique.

#### Why is it C(m, s) and not C(m − 1, s − 1)?

**What they are testing:** ordered against unordered groups.

**How to reason:** ask what makes the chosen group special.

**What I say:** "The first component is special because it wins against all others. It can contain any nodes. If the groups had no order, I'd avoid counting them twice by saying 'the group that contains node 1', and that would be C(m − 1, s − 1). Here, that would be wrong: node 1 doesn't have to be in the first component."

**Nuance:** the version with node 1 is the right one for [[cses-functional-graph-distribution|Functional Graph Distribution]], where the components have no order. With C(m − 1, s − 1) in this program, n = 3 gives 4, 3, 1 (I ran it).

### About the counting

#### Are you sure that no tournament is subtracted twice in the rule for S(m)?

**What they are testing:** whether the cases exclude each other.

**How to reason:** find the one property by which the cases are sorted.

**What I say:** "The cases are sorted by the first component. A tournament that isn't strongly connected has exactly one first component, so it's in exactly one case. That's why no alternating signs are needed. The nodes behind may do what they want, so I use T and not S for them."

**Nuance:** with S(m − s) instead of T(m − s), I'd subtract only the tournaments with exactly two components. For n = 3 the first number would be 8 instead of 2 (I ran it).

#### How do you know that the results are right if you can't check n = 500 by hand?

**What they are testing:** testing habits for counting problems.

**How to reason:** look for a sum or a special value that is known in another way.

**What I say:** "The sum over all k must be 2^(n(n − 1)/2). That's a check for every n. The last number must be n!, and the one before must be 0. For n up to 6, I compare with the program that tries all graphs."

**Nuance:** the sum alone isn't enough. An error in the split between k values can leave the sum unchanged.

#### Do most tournaments have one component?

**What they are testing:** a feeling for the numbers.

**How to reason:** look at the small values.

**What I say:** "For n = 3 it's 2 of 8, for n = 4 it's 24 of 64, for n = 5 it's 544 of 1024, for n = 6 it's 22,320 of 32,768. So the share grows, from 25 to 68 percent. To be split, there must be a group that wins every game against the rest, and with many nodes there are many games."

**Nuance:** this is an observation on four values plus a reason, and not a proof. The formula for the average in the follow-ups makes it precise.

## 10. Follow-up questions the interviewer might ask

**"I only need the strongly connected tournaments."**
That's S(n), the diagonal of `first`. O(n²) time, and O(n²) space for the binomials, or O(n) with factorials and inverse factorials.

**"Answer many questions (n, k) with n up to 500."**
Keep all rows of `ways`. Round k already contains the numbers for all m ≤ 500. O(N³) time once for the largest N, O(N²) space, and O(1) per question.

**"What is the average number of components of a random tournament?"**
Count the ways to cut the line: for each s from 1 to n, the number of sets of s nodes that win against all others. The number of components equals the number of such non-empty sets, with the set of all nodes included. A fixed set of s nodes wins all its s(n − s) games with probability 1/2^(s(n − s)). So the average is the sum over s of C(n, s) / 2^(s(n − s)). For n = 3 this is 3/4 + 3/4 + 1 = 2.5, and from the example I get (1 · 2 + 3 · 6)/8 = 2.5 too. O(n) time after the preparation.

**"Now you get one tournament. How many components does it have?"**
Any algorithm for strongly connected components works, see [[a8-scc|strongly connected components]]. With the line, it's shorter: sort the nodes by the number of games they won, largest first. After each prefix of s nodes, check if the sum of wins is s(s − 1)/2 + s(n − s), which means that the prefix won every game against the rest. The number of such prefixes is the answer. O(n²) time for counting the wins, which is the size of the input, and O(n) space.

**"What if a pair may also have no arrow?"**
Then the components no longer stand in a line, as two of them may be without any connection. The rule "take away the first component" fails, since there can be several components without an incoming arrow. The known way counts sets of such components with alternating signs. I'd need more time to derive it.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Dividing by k!.** The components have an order, so nothing is counted several times. For n = 3, the 6 graphs with three components would become 1.
- **Forgetting to choose the nodes.** Without the binomial coefficient, n = 3 gives `5 2 1` (verified). The nodes are numbered.
- **Using all tournaments for the first component.** With T(s) instead of S(s), n = 3 gives `1000000003 6 6` (verified). The first number is −4 as a remainder.
- **Forgetting the arrows of the rest.** Without the factor T(m − s) in the subtraction, n = 3 gives `5 0 6` instead of `2 0 6` (verified).

### Implementation mistakes

> [!MISTAKE] Writing into the row you read from
> With `next = ways` instead of a new array, a value of the current round is used as if it came from the round before. n = 3 prints `8 6 6` (verified).

- **Starting with `ways[0] = 0`.** Then every answer is `0` (verified). The empty graph is the end of every line of components.
- **One arrow too many.** T(m) = T(m − 1) · 2^m counts an arrow from a node to itself. n = 1 then gives `2` (verified).
- **A negative remainder.** Without `+ MOD`, the results are right up to n = 9. For n = 10, the first line is `-90040351` (verified). Small tests don't show this mistake.
- **Loop limits.** s may only go up to m − k + 1. If it goes up to m, the result is still right, because the extra values are 0, but the number of steps grows.

## 12. Pattern recognition

**The pattern:** count graphs by their structure. Find a unique way to take the graph apart, count the pieces, and multiply. "Exactly one piece" is computed as everything minus the graphs with a smaller first piece.

**Signals in the problem statement:**

- "Count all graphs with n numbered nodes and k components."
- All possible graphs of a kind are easy to count, but the connected ones are not.
- n = 500 allows a table with n² entries and O(n) steps for each.

**Related problems in this list:**

- [[cses-functional-graph-distribution|Functional Graph Distribution]]: components without an order, so node 1 marks the piece.
- [[cses-planets-and-kingdoms|Planets and Kingdoms]]: find the strongly connected components of one graph.
- [[cses-counting-reorders|Counting Reorders]]: pieces in a row, with signs.
- [[cses-creating-strings-ii|Creating Strings II]]: the number of ways to distribute numbered things to groups of fixed sizes.
- [[cses-strongly-connected-edges|Strongly Connected Edges]]: choose directions so that everything is one component.
- [[cses-binomial-coefficients|Binomial Coefficients]]: the factor "which nodes".

**Takeaway:** ask for the *first* piece of a structure. If it's unique, one sum over its size gives you both the connected objects and the distribution.

## 13. 60-second revision card

**Key insight:** the components of a tournament stand in a line. A tournament is an ordered list of node groups, each strongly connected inside.

**Invariant:** after round k, `ways[m]` = number of tournaments with m nodes and exactly k components.

**Complexity:** O(n³) time with a factor of 1/6, O(n²) space.

**Code skeleton:**

```java title="Tournament Graph Distribution, compact"
import java.util.Scanner;

public class Main {
    public static void main(String[] args) {
        final long P = 1_000_000_007;
        int n = new Scanner(System.in).nextInt();
        long[][] c = new long[n + 1][n + 1], first = new long[n + 1][n + 1];
        long[] all = new long[n + 1], ways = new long[n + 1];
        c[0][0] = all[0] = ways[0] = 1;
        long two = 1;
        for (int m = 1; m <= n; m++) {
            c[m][0] = 1;
            for (int s = 1; s <= m; s++) c[m][s] = (c[m - 1][s - 1] + c[m - 1][s]) % P;
            all[m] = all[m - 1] * two % P;
            two = two * 2 % P;
            first[m][m] = all[m];
            for (int s = 1; s < m; s++) {
                first[m][s] = c[m][s] * first[s][s] % P;
                first[m][m] = (first[m][m] + P - first[m][s] * all[m - s] % P) % P;
            }
        }
        for (int k = 1; k <= n; k++) {
            long[] next = new long[n + 1];
            for (int m = k; m <= n; m++) {
                for (int s = 1; s <= m; s++) next[m] = (next[m] + first[m][s] * ways[m - s]) % P;
            }
            ways = next;
            System.out.println(ways[n]);
        }
    }
}
```

**Main traps:**

- C(m, s), without a division by k!.
- The rest of the graph is T(m − s) in the subtraction, but `ways[k − 1][m − s]` in the rounds.
- `ways[0] = 1`, a new row per round, and `+ MOD` before the remainder.

**What to say in one breath:** "Between two components all arrows point the same way, so the components form a line. S of m is all tournaments minus those with a smaller first component. Then ways of k and m is the sum over the size s of the first component: m choose s, times S of s, times ways of k minus 1 and m minus s."
