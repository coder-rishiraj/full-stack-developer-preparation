---
problemId: cses-functional-graph-distribution
title: Functional Graph Distribution
source: cses
sourceUrl: https://cses.fi/problemset/task/2415
difficulty: hard
patterns: [counting, combinatorics, functional-graphs, dp]
relatedLessons: [a8-connected-components, a8-cycle-detection, a11-1d-dp, a9-permutations, a1-time-complexity]
companies: []
timeToSolve: 50
---

## 1. Problem restatement

There are n nodes, numbered from 1 to n. Every node has exactly one outgoing arrow. It may point to any node, also to the node itself. Such a graph is called a functional graph.

Two nodes belong to the same component if they are connected when you ignore the direction of the arrows. So every graph has some number k of components, between 1 and n.

For each k from 1 to n, count the graphs with exactly k components. Print each count modulo 10^9 + 7, that is, its remainder when divided by 10^9 + 7.

**Example 1** (the CSES example)

- Input: `3`
- Output: `17`, `9`, `1` (one number per line)
- Why: each of the 3 nodes has 3 possible targets, so there are 27 graphs. Only one of them has three components: every node points to itself. In 9 graphs there is a component with two nodes and one with a single node. The other 17 are connected.

**Example 2** (an extra example)

- Input: `2`
- Output: `3`, `1`
- Why: there are 4 graphs. If both nodes point to themselves, there are two components. In the other three, at least one arrow joins the two nodes.

**What the problem statement guarantees**

- 1 ≤ n ≤ 5000.
- Time limit: 1 second (memory limit 512 MB).

## 2. Practice first: try it before reading on

If you have not solved this yet, stop here and try. A solution with three nested loops is a good first goal. The limit asks for two.

**How to practise**

1. Set a timer for 50 minutes and talk out loud.
2. Draw a functional graph with 8 nodes. Start at any node and follow the arrows. What always happens?
3. Write a program that tries all graphs, and note the results for n = 1 to 5.
4. Look for a description of a component that you can count.
5. Test with n = 1, 2, 3 and 4. For each n, the sum of all counts must be n^n.

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> Following the arrows, you must come back to a node you have seen, since there are only n of them. So every component contains a ring. How many rings can one component have?

> [!HINT] Hint 2: the kind of tool you need
> The number of components is the number of rings. So split the nodes into those on rings and all others. The ring nodes form a permutation, and the number of its cycles is what you want. The other nodes hang on the ring nodes like trees, and they don't change the number of components.

> [!HINT] Hint 3: almost the whole plan
> Go through c, the number of ring nodes. Choose them: C(n, c). Arrange them in k cycles: cycles(c, k) = cycles(c − 1, k − 1) + (c − 1) · cycles(c − 1, k). Attach the others: c · n^(n − c − 1) ways, and 1 way if c = n. The answer for k is the sum over c of the product. Keep one row of the cycle numbers and add it to the answers for each c.

**Check yourself before revealing the walkthrough**

- [ ] n = 3 gives 17, 9, 1 and n = 4 gives 142, 95, 18, 1
- [ ] n = 1 gives 1
- [ ] I can say why a component has exactly one ring
- [ ] I can explain the factor c · n^(n − c − 1) for n = 3 and c = 1
- [ ] I can say how many steps my program needs for n = 5000

## 3. Interview script: understand the problem (≈4 min)

**Me:** Every node has exactly one outgoing arrow. An arrow to itself is allowed?

**Interviewer:** Yes. For n = 3 and k = 3 the answer is 1, and that's the graph with three such loops.

**Me:** So there are n^n graphs in total. Let me draw one with 8 nodes and look for the components.

```mermaid title="A functional graph with 8 nodes and 2 components"
flowchart LR
    A["1"] --> B["2"]
    B --> C["3"]
    C --> A
    D["4"] --> B
    E["5"] --> D
    F["6"] --> G["7"]
    G --> G
    H["8"] --> G
```

**Me:** If I start at 5, I go 5, 4, 2, 3, 1, 2, and then I'm in the ring 1, 2, 3 forever. If I start at 6, I end in the loop at 7. A loop is a ring with one node.

**Interviewer:** Could a component have two rings?

**Me:** Let me think. From every node there is one single way forward, so it ends in one single ring. If an arrow goes from u to v, then u and v end in the same ring, because after one step u is at v. All nodes of a component are linked by such arrows. So all of them end in the same ring. A component has exactly one ring.

**Interviewer:** Then what are you going to count?

**Me:** Rings. The number of components is the number of rings. Here: the ring nodes are 1, 2, 3, 7, and the others are 4, 5, 6, 8. The others never change k.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| 1 ≤ n ≤ 5000 | n² = 2.5 · 10^7 steps fit. n³/6 is about 2 · 10^10 and doesn't. |
| Outdegree exactly 1 | n^n graphs. Each component has exactly one ring. |
| All k from 1 to n are asked | One calculation should fill all n answers. |
| Answer modulo 10^9 + 7 | n < p, so 1/c exists modulo p for each c ≤ n. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| An arrow to the node itself is allowed | A ring can have length 1. |
| Nodes are numbered | The same shape with other numbers counts again. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| Components are meant without looking at directions | The example fits: a node that points into a ring belongs to its component. |
| The answers are printed one per line, also when the remainder is 0 | There are always exactly n lines. |

### Edge cases I will keep in mind

- n = 1: one loop, so the answer is 1.
- n = 2: 3 and 1.
- k = n: always 1, because every node must point to itself.
- All nodes on rings (c = n): there is nothing to attach, and the formula has the exponent −1.
- The largest n = 5000.

## 4. Think out loud: from first idea to best solution

> "Trying all n^n graphs works for n up to 7. A better way is to take a graph apart: the component of node 1, and the rest. That gives a table, but it needs three loops. With the rings, I can separate the two questions 'how many components' and 'where are the other nodes', and then two loops are enough."

### Approach 1: Try all graphs (too slow)

#### What I say out loud

> "A graph is a list of n targets. I count through all lists like through numbers in base n. For each one I follow the arrows and count the rings."

#### Intuition

To count rings, I start a walk at every node, and each node remembers which walk came to it first. A walk stops at a node that already has a mark. If it's the mark of the same walk, the walk has closed a new ring.

```text
arrows 1->2  2->3  3->2  4->1

walk 1:  1, 2, 3, then 2 again. 2 has mark 1: a new ring
walk 2, walk 3: the start has mark 1 already: nothing new
walk 4:  4, then 1. 1 has mark 1, not 4: no new ring
                                         1 ring, so 1 component
```

#### Algorithm

1. Start with all arrows pointing to the first node.
2. Count the rings of the current graph and increase the counter for this number.
3. Go to the next list of targets: raise the first target by one. If it's already the last node, set it back and go on with the next place.
4. Stop after the list in which all targets are the last node.

#### Why it is correct

Counting in base n visits each list of targets once. For each ring, exactly one walk closes it: the first walk that enters it. All later walks into the ring stop at an older mark. As each component has exactly one ring, the number of rings is k.

#### Dry run

n = 2, all four graphs. The program numbers the nodes 0 and 1.

| Targets of (0, 1) | Rings | Counters for k = 1, 2 afterwards |
|---|---|---|
| (0, 0) | 0 → 0 | 1, 0 |
| (1, 0) | 0 → 1 → 0 | 2, 0 |
| (0, 1) | 0 → 0 and 1 → 1 | 2, 1 |
| (1, 1) | 1 → 1 | 3, 1 |

It prints 3 and 1.

#### Java code

```java title="Approach 1: try all graphs (only for small inputs)"
import java.util.Scanner;

public class Main {
    public static void main(String[] args) {
        int n = new Scanner(System.in).nextInt();
        long[] answer = new long[n + 1];
        int[] to = new int[n];                          // the arrow of every node, at first all to node 0
        boolean more = true;
        while (more) {
            answer[components(to)]++;
            int i = 0;                                  // the next list of arrows: count up in base n
            while (i < n && to[i] == n - 1) to[i++] = 0;
            if (i < n) to[i]++;
            else more = false;
        }
        StringBuilder out = new StringBuilder();
        for (int k = 1; k <= n; k++) out.append(answer[k] % 1_000_000_007).append('\n');
        System.out.print(out);
    }

    /** Each component has exactly one cycle, so this counts the cycles. */
    static int components(int[] to) {
        int n = to.length, cycles = 0;
        int[] seen = new int[n];                        // number of the walk that came here first, 0 = none
        for (int start = 0; start < n; start++) {
            int v = start;
            while (seen[v] == 0) {
                seen[v] = start + 1;
                v = to[v];
            }
            if (seen[v] == start + 1) cycles++;         // the walk ran into itself: a new cycle
        }
        return cycles;
    }
}
```

#### Time complexity

**O(n^n · n).** Each node is marked once per graph. For n = 7 there are 823,543 graphs, for n = 8 there are 16,777,216, and for n = 10 there are 10^10.

#### Space complexity

**O(n)** for the targets, the marks and the counters.

#### The bridge to the next approach

> "Components are independent of each other. If I know which nodes form the component of node 1, the other nodes form a smaller problem of the same kind. So I need the number of connected graphs of each size, and then a table."

### Approach 2: Take away the component of node 1 (too slow)

#### What I say out loud

> "Node 1 is in exactly one component. Say it has s nodes. I choose the other s − 1 of them, and one of the connected graphs on these s nodes. What is left is a graph with m − s nodes and k − 1 components."

#### Intuition

All graphs with m nodes: m^m. A graph is connected if the component of node 1 is everything. So I subtract the graphs in which this component is smaller:

> connected(m) = m^m − sum over s = 1 … m − 1 of C(m − 1, s − 1) · connected(s) · (m − s)^(m − s).

```text
m = 3          component of node 1        ways
s = 1          {1}        rest 2 nodes    1 * 1 * 4  =  4
s = 2          {1,2} or {1,3}             2 * 3 * 1  =  6
s = 3          everything                 27 - 4 - 6 = 17
```

Notice that I choose s − 1 nodes out of m − 1, because node 1 is always in. The components have no order. Node 1 makes one of them special, so that no graph is counted twice.

#### Algorithm

1. Prepare binomial coefficients and the powers m^m.
2. `part[m][s] = C(m - 1, s - 1) * connected(s)` for s < m, and `part[m][m]` = connected(m) by subtraction.
3. Row for k = 0: one graph without nodes.
4. For each k: `next[m]` = sum over s of `part[m][s] * ways[m - s]`. Print `ways[n]`.

#### Why it is correct

The component of node 1 is unique, so every graph falls into exactly one case (its node set, its inner arrows, the rest). No arrow goes from the component to the rest or back, so the two parts are independent and the numbers multiply. In the rest, the smallest node plays the role of node 1.

**Invariant:** after round k, `ways[m]` is the number of functional graphs with m nodes and exactly k components.

The same idea with an *ordered* row of components is on [[cses-tournament-graph-distribution|Tournament Graph Distribution]]. There the first component is special, and C(m, s) appears instead.

#### Dry run

n = 3. The table `part` is [1] for m = 1, [1, 3] for m = 2, and [1, 6, 17] for m = 3.

| k | m = 0 | m = 1 | m = 2 | m = 3 | How the last number is made |
|---|---|---|---|---|---|
| 0 | 1 | 0 | 0 | 0 | start |
| 1 | 0 | 1 | 3 | **17** | 17 · 1 |
| 2 | 0 | 0 | 1 | **9** | 1 · 3 + 6 · 1 |
| 3 | 0 | 0 | 0 | **1** | 1 · 1 |

#### Java code

```java title="Approach 2: take away the component of node 1 (only for small inputs)"
import java.util.Scanner;

public class Main {
    static final long MOD = 1_000_000_007;

    public static void main(String[] args) {
        int n = new Scanner(System.in).nextInt();
        long[][] part = parts(n);

        long[] ways = new long[n + 1];                  // ways[m]: m nodes in exactly k components
        ways[0] = 1;                                    // k = 0
        StringBuilder out = new StringBuilder();
        for (int k = 1; k <= n; k++) {
            long[] next = new long[n + 1];
            for (int m = k; m <= n; m++) {
                long sum = 0;
                for (int s = 1; s <= m - k + 1; s++) sum = (sum + part[m][s] * ways[m - s]) % MOD;
                next[m] = sum;
            }
            ways = next;
            out.append(ways[n]).append('\n');
        }
        System.out.print(out);
    }

    /** part[m][s]: choose the s nodes of the component of node 1 among m nodes, and their arrows. */
    static long[][] parts(int n) {
        long[][] choose = new long[n + 1][n + 1];
        for (int a = 0; a <= n; a++) {
            choose[a][0] = 1;
            for (int b = 1; b <= a; b++) choose[a][b] = (choose[a - 1][b - 1] + choose[a - 1][b]) % MOD;
        }
        long[] all = new long[n + 1];                   // all[m] = m^m: every graph with m nodes
        all[0] = 1;
        for (int m = 1; m <= n; m++) {
            all[m] = 1;
            for (int i = 0; i < m; i++) all[m] = all[m] * m % MOD;
        }

        long[][] part = new long[n + 1][n + 1];
        for (int m = 1; m <= n; m++) {
            long connected = all[m];                    // take away: node 1 has a component with s < m nodes
            for (int s = 1; s < m; s++) {
                part[m][s] = choose[m - 1][s - 1] * part[s][s] % MOD;
                connected = (connected + MOD - part[m][s] * all[m - s] % MOD) % MOD;
            }
            part[m][m] = connected;
        }
        return part;
    }
}
```

#### Time complexity

**O(n³).** The innermost line runs n(n + 1)(n + 2)/6 times. For n = 666 I counted 49,456,716 steps. For n = 5000 it would be about 2 · 10^10, which takes minutes.

#### Space complexity

**O(n²)** for `choose` and `part`. For n = 5000 these would be two tables of 200 MB each.

#### The bridge to the next approach

> "The table over k and m repeats the same sum n times. The reason is that a component mixes two things: its ring, and the nodes that hang on it. Only the ring matters for k. So let me not count component by component. I take all ring nodes of the whole graph at once, and all other nodes at once."

### Approach 3: First all rings, then all other nodes (recommended)

#### What I say out loud

> "Let c be the number of nodes on rings. I choose them. Their arrows form a permutation, and k is its number of cycles. The other n − c nodes only have to lead into the rings. There is a formula for that: c · n^(n − c − 1). So for each c, I have one row of cycle numbers, multiplied by one weight."

#### Intuition

```mermaid title="Three independent decisions for n = 3, c = 2"
flowchart TD
    G["graph with 3 nodes, 2 of them on rings"] --> A["which nodes: 3 ways"]
    G --> B["arrows of the ring nodes"]
    G --> C["arrow of the other node: 2 ways"]
    B --> B1["1 cycle: 1 way"]
    B --> B2["2 cycles: 1 way"]
    A --> W["weight 3 * 2 = 6"]
    C --> W
    W --> R1["k = 1 gets 6 * 1"]
    W --> R2["k = 2 gets 6 * 1"]
    B1 --> R1
    B2 --> R2
```

Notice that the weight is the same for all k. That's what saves one loop.

**Part 1: rings.** The ring nodes point to ring nodes, and each ring node is the target of exactly one ring node. So their arrows are a permutation of the c nodes. Let cycles(c, k) be the number of permutations of c things with exactly k cycles (these are called Stirling numbers of the first kind). Look at the last one, number c:

- it's a cycle of its own: cycles(c − 1, k − 1) ways;
- or it's inserted into an existing cycle, directly behind one of the c − 1 others: (c − 1) · cycles(c − 1, k) ways.

```text
insert 3 into the cycle (1 2):    1 -> 2 -> 1

behind 1:   1 -> 3 -> 2 -> 1
behind 2:   1 -> 2 -> 3 -> 1
alone:      1 -> 2 -> 1   and   3 -> 3        one more cycle
```

**Part 2: the other nodes.** Let F(n, c) be the number of ways to choose arrows for the n − c other nodes, so that from each of them you reach a ring node. The claim is

> F(n, c) = c · n^(n − c − 1) for c < n, and F(n, n) = 1.

For n = 3 and c = 1 this says 1 · 3¹ = 3. With ring node 1, the possibilities are: 2 → 1 and 3 → 1; or 2 → 1 and 3 → 2; or 3 → 1 and 2 → 3.

#### Algorithm

1. Prepare the powers of n, and 1/i modulo p for i ≤ n.
2. Start with the row for c = 0: `cycles[0] = 1`.
3. For c = 1 to n:
   - update `cycles` from c − 1 to c, with k from high to low, so that `cycles[k - 1]` is still the old value;
   - update C(n, c) = C(n, c − 1) · (n − c + 1) / c;
   - `weight` = C(n, c) · F(n, c);
   - add `weight * cycles[k]` to `answer[k]` for all k ≤ c.
4. Print `answer[1]` to `answer[n]`.

The rule 1/i = −⌊p/i⌋ · 1/(p mod i) gives all inverses in O(n). It follows from p = ⌊p/i⌋ · i + (p mod i), read modulo p. More about inverses is on [[cses-binomial-coefficients|Binomial Coefficients]].

#### Why it is correct

**The decomposition.** Every functional graph has a unique set of ring nodes. The arrows of these nodes form a permutation. The arrows of the others lead into the rings, and none of the others is on a ring itself. The other way round, any choice of a set, a permutation on it, and arrows of the others that all lead to the set gives a graph with exactly these ring nodes. So the three numbers multiply.

**The formula for F.** I prove it by induction on m = n − c, the number of other nodes. For m = 1, the one node points to one of the c ring nodes: c ways, and c · n⁰ = c. Now let m > 1.

1. Let j be the number of other nodes that point *directly* to a ring node. There is at least one, or nobody would arrive. Choose them and their targets: C(m, j) · c^j ways.
2. The remaining m − j nodes point only to the m other nodes, and must reach one of the j chosen ones. That's the same task with m nodes and j targets: F(m, j) = j · m^(m − j − 1) ways. For j = m this expression is m · m^(−1) = 1, which is right too.
3. Sum up, and use j · C(m, j) = m · C(m − 1, j − 1):

```text
sum over j of  C(m,j) * c^j * j * m^(m-j-1)
  = sum over j of  C(m-1,j-1) * c^j * m^(m-j)
  = c * sum over i of  C(m-1,i) * c^i * m^(m-1-i)          (i = j - 1)
  = c * (c + m)^(m-1)                                 (binomial theorem)
  = c * n^(n-c-1)                                          (c + m = n)
```

**Invariant:** after round c, `cycles[k]` is the number of permutations of c things with k cycles, and `answer[k]` is the number of graphs with k components and at most c ring nodes.

**The 25-second version:** "Every component of a functional graph has exactly one ring, so I count rings. Fix the number c of ring nodes. Choose them in n over c ways. Their arrows are a permutation, and the number of permutations with k cycles has a short recurrence. All other nodes must lead into the rings, and there are c times n to the n minus c minus 1 ways for that. I add up over c. Two nested loops, n squared steps."

#### Dry run

n = 3, copied from a run.

| c | `cycles[1..3]` | C(3, c) | F(3, c) | Weight | `answer[1..3]` afterwards |
|---|---|---|---|---|---|
| 1 | 1, 0, 0 | 3 | 1 · 3 = 3 | 9 | 9, 0, 0 |
| 2 | 1, 1, 0 | 3 | 2 · 1 = 2 | 6 | 15, 6, 0 |
| 3 | 2, 3, 1 | 1 | 1 | 1 | 17, 9, 1 |

It prints 17, 9, 1. The nine graphs with two components are 6 graphs with two loops and one node that hangs on, and 3 graphs with a loop and a ring of two.

#### Java code

```java title="Approach 3: first all rings, then all other nodes (recommended)"
import java.util.Scanner;

public class Main {
    static final long MOD = 1_000_000_007;

    public static void main(String[] args) {
        int n = new Scanner(System.in).nextInt();
        long[] powers = new long[n + 1];                // powers[i] = n^i
        powers[0] = 1;
        for (int i = 1; i <= n; i++) powers[i] = powers[i - 1] * n % MOD;
        long[] inverse = new long[n + 1];               // inverse[i] = 1/i
        inverse[1] = 1;
        for (int i = 2; i <= n; i++) inverse[i] = (MOD - MOD / i) * inverse[(int) (MOD % i)] % MOD;

        long[] answer = new long[n + 1];
        long[] cycles = new long[n + 1];                // cycles[k]: c nodes arranged in exactly k cycles
        cycles[0] = 1;                                  // c = 0
        long choose = 1;                                // (n choose c)
        for (int c = 1; c <= n; c++) {
            for (int k = c; k >= 1; k--) cycles[k] = (cycles[k - 1] + (c - 1) * cycles[k]) % MOD;
            cycles[0] = 0;
            choose = choose * (n - c + 1) % MOD * inverse[c] % MOD;
            long trees = c == n ? 1 : c * powers[n - c - 1] % MOD;
            long weight = choose * trees % MOD;
            for (int k = 1; k <= c; k++) answer[k] = (answer[k] + weight * cycles[k]) % MOD;
        }

        StringBuilder out = new StringBuilder();
        for (int k = 1; k <= n; k++) out.append(answer[k]).append('\n');
        System.out.print(out);
    }
}
```

#### Time complexity

**O(n²).** Round c has two loops over c values each, one for the cycle numbers and one for the answers. Together that's n(n + 1), about 2.5 · 10^7 steps for n = 5000, each with one multiplication and one remainder. By the rough guide of 10^8 simple steps per second, it's about a quarter of a second. On one laptop, the whole program with n = 5000 took about 0.13 seconds, including the start of Java.

#### Space complexity

**O(n)** for four arrays: powers, inverses, the row of cycle numbers, and the answers.

## 5. Comparison table

n = number of nodes. Nothing here depends on chance.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Try all graphs (too slow) | O(n^n · n) | O(n^n · n) | O(n) |
| 2. Take away the component of node 1 (too slow) | O(n³) | O(n³) | O(n²) |
| 3. First all rings, then all other nodes (recommended) | O(n²) | O(n²) | O(n) |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Try all graphs (too slow) | Needs no theory, checks everything else | Ends at about n = 8 | To test a formula |
| 2. Take away the component of node 1 (too slow) | Works for any kind of graph whose total number is known | Three loops, much memory | Up to about n = 600, or if you don't know the formula for the trees |
| 3. First all rings, then all other nodes (recommended) | Short, little memory | You need the formula for F and its proof | The answer |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 3. Explain the rings first, since this idea is worth more than the formulas. If you don't remember the number F, say what it counts, compute it for n = 3, and derive it.

**Is it optimal?** I don't claim that. The answer has n numbers. The rows of cycle numbers are products of simple polynomials, and there are faster methods for those. n = 5000 doesn't need them.

**When another one is better in practice:** Approach 2 is more general. If the task changes to a kind of graph without a formula for the rest, only the total number of graphs of each size is needed.

**Where to stop:** after Approach 3. With 25 million short steps, it's well inside the limit.

## 7. Interview script: code it and test it

### What I say while coding

> "I need the powers of n up to n − 2, and the inverses of 1 to n. Both take one loop."

> "`cycles` is one row. I go from high k to low k, because `cycles[k]` needs the old value of `cycles[k - 1]`."

> "After the first round `cycles[0]` must be 0: a permutation of at least one thing has at least one cycle."

> "For c = n, the exponent n − c − 1 would be −1. There's nothing to attach, so the factor is 1. I handle this case separately."

> "The factor c − 1 is below 5000, and `cycles[k]` is below about 10^9. So the product and the sum fit easily into a `long`."

> "The weight doesn't depend on k, so I compute it once per round."

### Testing out loud

**A normal case, n = 4:** the weights for c = 1 to 4 are 64, 48, 12, 1. The answers grow like this: 64; then 112, 48; then 136, 84, 12; then 142, 95, 18, 1. The sum is 256 = 4⁴. Correct.

**n = 1:** only c = 1 = n. `cycles` = [0, 1], the weight is 1. It prints 1. Correct.

**n = 2:** c = 1 has weight 2 · 1 = 2, so `answer[1]` = 2. c = 2 has weight 1 and the cycle numbers 1, 1. It prints 3 and 1. Correct.

**k = n:** only c = n contributes, with exactly one permutation, the one in which everyone points to themselves. The last line was 1 in all runs. Correct.

**All nodes on rings, c = n:** in the last round for n = 3, the weight is 1 and the row 2, 3, 1 is added. There are 3! = 6 such graphs, and 2 + 3 + 1 = 6. Correct.

**n = 5000:** I can't check this by hand. My tests check that the sum of all lines is n^n modulo p, and compare the lines with a second program that builds the numbers in another way.

**Official tests:** the site stores 6 of the 8 CSES tests, the largest with n = 666. Approaches 2 and 3 pass all six. Approach 1 passes the one with n = 5. I did not run it on the others.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 3 min | Loops allowed, numbered nodes, all k |
| Structure | 6 min | One ring per component, draw one graph |
| First solutions | 6 min | All graphs, then the component of node 1 |
| Rings and permutations | 7 min | Recurrence for the cycle numbers |
| The other nodes | 9 min | Meaning of F, small case, proof or citation |
| Code | 6 min | Two loops, one special case |
| Test | 4 min | n = 1, 2, 3 and the sum n^n |
| Follow-ups | 4 min | Average number of components |

**Where the time should go:** into separating the rings from the rest. Once "k is the number of cycles of a permutation" is said, the plan is there.

**If you get stuck:**

1. Colour the ring nodes in a drawing. Remove the others. What's left?
2. If you don't know F, count it for one ring node and 2 or 3 others. You get 3 and 16. These are powers: 3¹ and 4².
3. If no formula comes, write Approach 2. It's correct, and you can say that it is too slow by a factor of about n.

## 9. Interviewer challenges

### About the structure

#### Why is there always a ring, and only one per component?

**What they are testing:** the basic fact behind the whole solution.

**How to reason:** follow the arrows forward, and then compare two nodes joined by an arrow.

**What I say:** "There are n nodes, so a walk of n steps visits some node twice. Between the two visits it went around a ring. After that it stays there, since every node has only one way out. If u points to v, both end in the same ring. A component is held together by such arrows, so all its nodes end in the same ring. A second ring in the same component would end in itself, which contradicts that."

**Nuance:** this needs outdegree exactly 1. If some nodes had no arrow, a component could have no ring at all.

#### Couldn't one of the "other" nodes create a new ring?

**What they are testing:** whether the count for F fits its use.

**How to reason:** look at the condition in the definition of F.

**What I say:** "F counts only the choices in which every other node reaches a ring node. If some others formed a ring among themselves, they'd never get there. So these choices aren't counted. That's why the number is c · n^(n − c − 1), and not n^(n − c)."

**Nuance:** with n^(n − c), n = 3 gives 38, 12, 1 (I ran it). The sum is more than 27, so the sum check finds the mistake at once.

### About the formulas

#### Can you check the formula for the trees without the proof?

**What they are testing:** whether you can test a formula you remember.

**How to reason:** look for a case with a known total.

**What I say:** "If I sum up over all c and all permutations, I must get all graphs: the sum of C(n, c) · c! · c · n^(n − c − 1), with 1 instead of the last part for c = n, has to be n^n. For n = 3 it's 3 · 1 · 3 = 9, then 3 · 2 · 2 = 12, then 6. Together 27. It fits."

**Nuance:** a check for small n is not a proof. In the interview I'd say "I remember this formula, it's a version of Cayley's formula for trees", do the check, and offer the induction.

#### Why do you update the row from high k to low k?

**What they are testing:** care with a table stored in one row.

**How to reason:** see which old values each new value needs.

**What I say:** "The new `cycles[k]` needs the old `cycles[k]` and the old `cycles[k - 1]`. Going down, `cycles[k - 1]` hasn't been touched yet. If I went up, I'd read the new one. For n = 3, that prints 17, 10, 4 (I ran it)."

**Nuance:** the first line is still right with this mistake, because `cycles[0]` doesn't change during the loop. So look at all lines of a test.

#### Which value of c contributes most?

**What they are testing:** a feeling for the numbers, maybe a shortcut.

**How to reason:** write the number of graphs with c ring nodes.

**What I say:** "There are C(n, c) · c! · c · n^(n − c − 1) graphs with c ring nodes. For n = 4 that's 64, 96, 72, 24. So neither extreme is typical. I can't skip any c, because I need exact remainders, and small contributions count as much as large ones."

**Nuance:** if approximate answers were enough, one could stop at some c, since the numbers fall quickly after their maximum.

## 10. Follow-up questions the interviewer might ask

**"How many graphs have exactly c nodes on rings?"**
Leave out the split by k. It's C(n, c) · c! · c · n^(n − c − 1), and n! for c = n. For n = 4 I checked it by listing: 64, 96, 72, 24. O(n) time for all c.

**"No node may point to itself."**
Only rings can contain loops, so only the permutations change: cycles of length 1 are forbidden. The recurrence becomes d(c, k) = (c − 1) · (d(c − 1, k) + d(c − 2, k − 1)), as on [[cses-christmas-party|Christmas Party]]. I compared this with a full list for n = 3, 4, 5; for n = 4 the numbers are 78 and 3. O(n²) time, O(n) space with three rows.

**"What is the average number of components of a random functional graph?"**
Count the rings by their node sets. A set of c nodes can form (c − 1)! rings, and a given ring appears with probability 1/n^c. So the average is the sum over c of C(n, c) · (c − 1)! / n^c. For n = 3 that's 1 + 1/3 + 2/27 = 38/27, and the example gives (17 + 2 · 9 + 3 · 1)/27 = 38/27. O(n) time, O(1) space.

**"Now you get one functional graph with 200,000 nodes. Count its components."**
Follow the arrows with marks, exactly as in the helper of Approach 1. O(n) time and space. A related task is [[cses-planets-cycles|Planets Cycles]].

**"Can you save one of the two inner loops?"**
Yes. The answers are the coefficients of a polynomial: the sum over c of weight(c) · x(x + 1)…(x + c − 1), because this product has the cycle numbers as coefficients. Evaluate it from the inside: start with weight(n), and for c = n − 1 down to 1 multiply by (x + c) and add weight(c). At the end multiply by x. That's one row and one multiplication per step. Still O(n²) time and O(n) space.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Letting the other nodes point anywhere.** With n^(n − c) instead of F, n = 3 gives `38 12 1` (verified). New rings are created and counted again.
- **Forgetting the factor c.** With n^(n − c − 1) alone, n = 3 gives `14 6 1` (verified). That's the number for one single root.
- **Forgetting to choose the ring nodes.** Without C(n, c), n = 3 gives `7 5 1` (verified).
- **Treating the components as ordered.** In Approach 2, C(m, s) instead of C(m − 1, s − 1) gives `9 12 6` for n = 3 (verified).

### Implementation mistakes

> [!MISTAKE] The exponent −1
> Without the special case for c = n, the program reads `powers[-1]` and stops with an `ArrayIndexOutOfBoundsException` for every n (verified).

- **Updating the row upwards.** n = 3 prints `17 10 4` (verified).
- **The wrong factor for inserting.** With c instead of c − 1, n = 3 gives `27 11 1` (verified). A new thing can stand behind each of the c − 1 others.
- **Leaving `cycles[0] = 1`.** n = 3 gives `26 10 1` (verified).
- **Dividing a remainder by c.** C(n, c) with a normal division is right for n = 20, but for n = 40 the first line is `689080018` instead of `966304277` (verified). After a remainder was taken, only the inverse is correct.
- **Printing line by line.** 5000 lines are not many, but one `StringBuilder` costs nothing and is the better habit.

## 12. Pattern recognition

**The pattern:** split a structure into a core that decides the answer and a rest that only adds a factor. Here the core is the set of rings, and the rest are the trees.

**Signals in the problem statement:**

- Every node has exactly one outgoing arrow.
- The question depends only on cycles or components.
- n = 5000: a sum over one size parameter, with one row of numbers for each value.

**Related problems in this list:**

- [[cses-tournament-graph-distribution|Tournament Graph Distribution]]: the same question for tournaments, with components in a line.
- [[cses-planets-cycles|Planets Cycles]]: rings and trees in one given graph.
- [[cses-planets-queries-ii|Planets Queries II]]: distances in such a graph.
- [[cses-pr-fer-code|Prüfer Code]]: another way to count trees with numbered nodes.
- [[cses-permutation-rounds|Permutation Rounds]]: what the cycles of one permutation tell you.
- [[cses-christmas-party|Christmas Party]]: permutations without loops.

**Takeaway:** ask which part of the object determines the number you are counting by. Count this part exactly, and give everything else one common factor.

## 13. 60-second revision card

**Key insight:** components = rings. Choose c ring nodes, arrange them as a permutation with k cycles, and attach the other nodes in c · n^(n − c − 1) ways.

**Invariant:** after round c, `cycles[k]` counts the permutations of c things with k cycles, and `answer[k]` counts the graphs with k components and at most c ring nodes.

**Complexity:** O(n²) time, O(n) space.

**Code skeleton:**

```java title="Functional Graph Distribution, compact"
import java.util.Scanner;

public class Main {
    public static void main(String[] args) {
        final long P = 1_000_000_007;
        int n = new Scanner(System.in).nextInt();
        long[] pow = new long[n + 1], inv = new long[n + 1], cycles = new long[n + 1], answer = new long[n + 1];
        pow[0] = inv[1] = cycles[0] = 1;
        for (int i = 1; i <= n; i++) pow[i] = pow[i - 1] * n % P;
        for (int i = 2; i <= n; i++) inv[i] = (P - P / i) * inv[(int) (P % i)] % P;
        long choose = 1;
        for (int c = 1; c <= n; c++) {
            for (int k = c; k >= 1; k--) cycles[k] = (cycles[k - 1] + (c - 1) * cycles[k]) % P;
            cycles[0] = 0;
            choose = choose * (n - c + 1) % P * inv[c] % P;
            long weight = c == n ? 1 : choose * c % P * pow[n - c - 1] % P;
            for (int k = 1; k <= c; k++) answer[k] = (answer[k] + weight * cycles[k]) % P;
        }
        StringBuilder out = new StringBuilder();
        for (int k = 1; k <= n; k++) out.append(answer[k]).append('\n');
        System.out.print(out);
    }
}
```

**Main traps:**

- c = n: the factor is 1.
- The row of cycle numbers goes from high k to low k, and `cycles[0]` becomes 0.
- The insertion factor is c − 1.

**What to say in one breath:** "Each component has exactly one ring. For each number c of ring nodes, I choose them, take the permutations of c things with k cycles from a one-row recurrence, and multiply by c times n to the n minus c minus 1, the number of ways in which all other nodes lead into the rings. Summed over c, that's n squared steps."
