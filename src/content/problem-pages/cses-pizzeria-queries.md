---
problemId: cses-pizzeria-queries
title: Pizzeria Queries
source: cses
sourceUrl: https://cses.fi/problemset/task/2206
difficulty: medium
patterns: [range-queries, segment-tree, absolute-value-split, sqrt-decomposition]
relatedLessons: [a12-segment-trees, a2-prefix-suffix, a1-time-complexity]
companies: []
timeToSolve: 35
---

## 1. Problem restatement

There are n buildings on a street, numbered from 1 to n. Each building has a pizzeria with its own price. If you live in building k and order from building a, you pay the price there plus 1 for each building of distance: p_a + |a − k|. There are q queries of two kinds. The query `1 k x` sets the price in building k to x. The query `2 k` asks: you are in building k, what is the lowest total price you can get? Print the answer to each query of the second kind.

**Example 1** (the CSES example)

```text
Input                 Output
6 3
8 6 4 5 7 5
2 2                   5
1 5 1
2 2                   4
```

In building 2, the own pizza costs 6. Building 3 has the price 4 and is one step away, so it costs 5. Then the price in building 5 falls to 1. It is three steps away, so it costs 4 in total.

**Example 2** (an extra example)

- Input: `7 5`, then the prices `9 2 9 9 9 1 9`, then `2 3`, `2 5`, `1 6 9`, `2 5`, `2 7`
- Output: `3`, `2`, `5`, `7`
- Why: for building 3, building 2 is best with 2 + 1, although building 6 is cheaper before delivery. For building 5, it is building 6 with 1 + 1. When the price in building 6 rises to 9, building 2 is best for both: 2 + 3 and 2 + 5.

**What the problem statement guarantees**

- 1 ≤ n, q ≤ 2 · 10^5.
- 1 ≤ p_i, x ≤ 10^9.
- 1 ≤ k ≤ n.
- Time limit: 1 second (memory limit 512 MB).

## 2. Practice first: try it before reading on

If you have not solved this yet, stop here and try. The direct solution is one loop. The difficulty is that the same pizzeria has a different total price for each building.

**How to practise**

1. Set a timer for 35 minutes and talk out loud.
2. Write the direct solution. Count its steps for n = q = 200,000.
3. Fix one pizzeria a on your left. You move one building to the right. How does its total price change? What about all the other pizzerias on your left?
4. Now ask the same for the pizzerias on your right.
5. Test with both examples, with one building, and with a price that goes up.

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> Two pizzerias are both on your left. One of them is better for you by 3. You move further to the right. Is it still better, and by how much?

> [!HINT] Hint 2: the kind of tool you need
> Get rid of the absolute value. For a on the left of k, the total is (p_a − a) + k. For a on the right, it is (p_a + a) − k. The part in brackets doesn't depend on k. So each side is a question for the minimum of a range, in an array that changes at single places. A segment tree can do that.

> [!HINT] Hint 3: almost the whole plan
> Build two segment trees with minimums, one over p_a − a and one over p_a + a. For `2 k`, take the minimum of the first tree over 1 to k and add k. Take the minimum of the second tree over k to n and subtract k. Print the smaller one. For `1 k x`, set place k to x − k in the first tree and to x + k in the second one.

**Check yourself before revealing the walkthrough**

- [ ] Example 1 gives 5, 4
- [ ] Example 2 gives 3, 2, 5, 7
- [ ] The first and the last building work without a special case
- [ ] A price that goes up can make the answer larger
- [ ] I can say what goes wrong if I ignore which side a pizzeria is on

## 3. Interview script: understand the problem (≈3 min)

**Me:** I may also order from my own building, with no delivery cost?

**Interviewer:** Yes, the distance is 0.

**Me:** So the answer is never more than my own price. And the cheapest pizzeria on the street isn't always the best, because of the distance. Let me write down Example 1 for building 2.

```text
building a          1    2    3    4    5    6
price p_a           8    6    4    5    7    5
distance to 2       1    0    1    2    3    4
total               9    6    5    7   10    9
                              ^
                          smallest: 5
```

**Interviewer:** Good. What makes this harder than finding the minimum of an array?

**Me:** The numbers I minimise depend on k. For building 3 the last row is different in every column. If I stored the totals for all k, that would be n · n numbers.

**Interviewer:** And how do they change with k?

**Me:** If I go one building to the right, all pizzerias on my left get one more expensive, and all on my right get one cheaper. So within one side, everything shifts by the same amount. The order on a side stays the same. That sounds like something I can use.

**Interviewer:** Keep that thought.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| n, q ≤ 2 · 10^5 | Looking at all buildings for each question takes 4 · 10^10 steps. Too much. |
| p_i, x ≤ 10^9 | The largest number I store is a price plus a position, at most 1,000,200,000. That fits into an `int`. |
| 1 ≤ k ≤ n | There is always at least the own pizzeria, so each question has an answer. |
| Time limit 1 s | Fast input matters. The two kinds of queries have different lengths. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| Ordering in the own building is allowed | Building k belongs to the candidates. I may count it to the left side, to the right side, or to both. |
| Delivery costs exactly the distance | The total is the price plus the distance, and it can be split into two cases without absolute value. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| Prices can go up as well as down | It's not enough to remember the best price so far. |
| Changes and questions come in any mixture | Neither of them may be slow. |
| Only the lowest price is asked, not the building | If several pizzerias are equally good, it doesn't matter which one I find. |

### Edge cases I will keep in mind

- One building, asked before and after a change.
- The best pizzeria is at the other end of the street, on the left or on the right.
- The own pizzeria is the best one.
- The best price goes up.
- All prices are 10^9.

## 4. Think out loud: from first idea to best solution

> "One question is a minimum over all buildings, but with numbers that depend on k. I'll start with the loop. Then I look for a form in which the stored numbers don't depend on k. The idea of two sides should lead there."

### Approach 1: Look at every pizzeria (too slow)

#### What I say out loud

> "For a question I go through all buildings and compute price plus distance. A change writes one price."

#### Intuition

It is the formula from the statement in a loop.

#### Algorithm

1. Read the prices.
2. For `1 k x`: set the price at k to x.
3. For `2 k`: compute the minimum of p_a + |a − k| over all a from 1 to n.

#### Why it is correct

The array holds the current prices, and the loop computes the total of every possible order.

#### Dry run

Example 1.

| Query | Totals for a = 1 to 6 | `best` after each | Output |
|---|---|---|---|
| `2 2` | 9, 6, 5, 7, 10, 9 | 6, 6, 5, 5, 5, 5 | 5 |
| `1 5 1` | | | the price in building 5 is now 1 |
| `2 2` | 9, 6, 5, 7, 4, 9 | 6, 6, 5, 5, 4, 4 | 4 |

`best` starts with the own price, 6. That is why it is 6 after the first building.

#### Java code

```java title="Approach 1: look at every pizzeria (only for small inputs)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in), q = read(in);
        int[] p = new int[n + 1];                           // buildings 1..n
        for (int a = 1; a <= n; a++) p[a] = read(in);

        StringBuilder out = new StringBuilder();
        for (int j = 0; j < q; j++) {
            int type = read(in), k = read(in);
            if (type == 1) p[k] = read(in);
            else out.append(walk(p, k)).append('\n');
        }
        System.out.print(out);
    }

    /** The cheapest pizza for building k, delivery included. */
    static int walk(int[] p, int k) {
        int best = p[k];
        for (int a = 1; a < p.length; a++) best = Math.min(best, p[a] + Math.abs(a - k));
        return best;
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

A query has two or three numbers, so the program reads the third one only for a change. `StreamTokenizer` is fast enough for the input, and one `StringBuilder` collects the output.

#### Time complexity

**O(n · q)** in the worst case: n steps for each question. With 200,000 questions that is 4 · 10^10 steps. At a rough 10^8 simple steps per second, this takes several minutes.

#### Space complexity

**O(1)** besides the prices. The output needs O(q), here and in all other approaches.

#### The bridge to the next approach

> "Neighbours ask almost the same question. If building 4 can get a pizza for 5, then building 5 can get the same one for 6. So maybe I can compute the answers of all buildings together, each from its neighbour, and then only read them."

### Approach 2: All answers in two passes (too slow)

#### What I say out loud

> "A pizza comes from the left or from the right. If it comes from the left, it also passes my left neighbour, where it costs one less. So one pass from left to right handles all pizzas from the left. A second pass from right to left handles the others. I repeat this when prices have changed."

#### Intuition

```text
building                     1   2   3   4   5   6
price                        8   6   4   5   7   5
pass from left to right      8   6   4   5   6   5    min(price, left + 1)
pass from right to left      6   5   4   5   6   5    min(so far, right + 1)
```

In the first pass, building 5 gets 6: that's the 5 of building 4 plus one step. In the second pass, building 2 gets 5 from building 3, and building 1 gets 6. Notice that each side is handled by itself. This splitting into left and right stays useful until the end.

#### Algorithm

1. For a question, check whether a price has changed since the last computation. If so:
   - From left to right: `best[k]` = the smaller one of `p[k]` and `best[k - 1] + 1`.
   - From right to left: `best[k]` = the smaller one of `best[k]` and `best[k + 1] + 1`.
2. Print `best[k]`.
3. For a change, write the price and remember that `best` is out of date.

#### Why it is correct

- **Never too small:** every number in `best` belongs to a real order. It is a price plus one for each step that it was carried.
- **Never too large, order from the left:** take a pizzeria a ≤ k. In the first pass, `best[a]` is at most p_a. Each step to the right adds at most 1. So `best[k]` is at most p_a + (k − a).
- **Order from the right:** the same argument for the second pass, which starts with values that are at most p_a.

So `best[k]` is exactly the lowest total.

#### Dry run

Example 1.

| Query | What happens | Output |
|---|---|---|
| `2 2` | first pass `8 6 4 5 6 5`, second pass `6 5 4 5 6 5`; read place 2 | 5 |
| `1 5 1` | price 5 is now 1, `best` is out of date | |
| `2 2` | first pass `8 6 4 5 1 2`, second pass `5 4 3 2 1 2`; read place 2 | 4 |

One changed price changed all six answers.

#### Java code

```java title="Approach 2: all answers in two passes (only for small inputs)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in), q = read(in);
        int[] p = new int[n + 1];                           // buildings 1..n
        for (int a = 1; a <= n; a++) p[a] = read(in);
        int[] best = new int[n + 1];                        // best[k] = the answer for building k
        boolean changed = true;                             // is best out of date?

        StringBuilder out = new StringBuilder();
        for (int j = 0; j < q; j++) {
            int type = read(in), k = read(in);
            if (type == 1) {
                p[k] = read(in);
                changed = true;
            } else {
                if (changed) sweep(p, best);
                changed = false;
                out.append(best[k]).append('\n');
            }
        }
        System.out.print(out);
    }

    /** Computes the answers of all buildings. */
    static void sweep(int[] p, int[] best) {
        int n = p.length - 1;
        best[1] = p[1];
        for (int k = 2; k <= n; k++) best[k] = Math.min(p[k], best[k - 1] + 1);         // pizzas from the left
        for (int k = n - 1; k >= 1; k--) best[k] = Math.min(best[k], best[k + 1] + 1);  // and from the right
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

#### Time complexity

**O(n · q)** in the worst case. A question right after another question is O(1). But if changes and questions alternate, both passes run for every question. That's 100,000 times 2n steps, so again 4 · 10^10. If all changes come first, one computation of O(n) is enough.

#### Space complexity

**O(n)** for the answers.

#### The bridge to the next approach

> "The answers depend on k, and so one price reaches into many of them. I want to store something that doesn't depend on k. For a pizzeria on the left, the total is p_a + k − a. I can sort these three numbers: p_a − a belongs to the pizzeria, and k belongs to me. The k is the same for all pizzerias on the left. So the best one on the left is the one with the smallest p_a − a, wherever I live. On the right it's p_a + a. These numbers can be stored, and a change touches only one place."

### Approach 3: Two minimums per block

#### What I say out loud

> "For each pizzeria I store price minus position and price plus position. I cut the street into blocks of √n buildings and store the minimum of both numbers for each block. A question uses the first minimum for blocks on the left, the second one for blocks on the right, and looks at each building in its own block."

#### Intuition

Here is the split for building 2 in Example 1:

```text
building a        1    2  |  3    4    5    6
price p_a         8    6  |  4    5    7    5

left:  p_a - a    7    4  |                        min 4,   4 + 2 = 6
right: p_a + a            |  7    9   12   11      min 7,   7 - 2 = 5
```

The left side has its best offer at building 2 itself, for 6. The right side has building 3, for 5. The answer is the smaller one.

Notice that the bracketed parts are the same for every k. If I live in building 4, I use the same numbers 7, 4, … and only add a different k. What changes with k is the border between the two sides.

#### Algorithm

1. Let `size` be √n, rounded down. For each block, store the smallest p_a − a (`minus`) and the smallest p_a + a (`plus`).
2. For a change: write the price and compute both minimums of its block again.
3. For a question from building k:
   - For each block on the left of the own block: `minus` + k.
   - For each block on the right: `plus` − k.
   - For each building in the own block: price plus distance.
4. Print the smallest of all these numbers.

The code counts buildings from 0. This makes no difference, because only the distance a − k matters, and it stays the same.

#### Why it is correct

For a block on the left, every a in it is smaller than k, so |a − k| = k − a. The totals in this block are p_a − a + k. Adding the same k to all of them doesn't change which one is smallest. So the minimum total is the stored minimum plus k. On the right, |a − k| = a − k, and the same argument works with p_a + a. The own block is looked at directly, because it has buildings on both sides of k. So every pizzeria is considered once, with its true total.

#### Dry run

Example 1, `size` = 2. With buildings counted from 0, `minus` is `5 2 0` and `plus` is `7 6 10`. Building 2 has the index 1.

| Query | Steps | `best` after each | Output |
|---|---|---|---|
| `2 2` | own price 6. Block 2: 6 − 1 = 5. Block 3: 10 − 1 = 9. Own block: 8 + 1 = 9 and 6 + 0 = 6 | 6, 5, 5, 5, 5 | 5 |
| `1 5 1` | block 3 is computed again: `minus` = −3, `plus` = 5 | | |
| `2 2` | own price 6. Block 2: 6 − 1 = 5. Block 3: 5 − 1 = 4. Own block: 9 and 6 | 6, 5, 4, 4, 4 | 4 |

#### Java code

```java title="Approach 3: two minimums per block"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in), q = read(in);
        int size = (int) Math.sqrt(n);                      // buildings per block
        int[] p = new int[n];                               // buildings from 0
        for (int a = 0; a < n; a++) p[a] = read(in);
        int blocks = (n - 1) / size + 1;
        int[] minus = new int[blocks], plus = new int[blocks];  // smallest p[a] - a and p[a] + a of a block
        for (int c = 0; c < blocks; c++) repairBlock(p, size, c, minus, plus);

        StringBuilder out = new StringBuilder();
        for (int j = 0; j < q; j++) {
            int type = read(in), k = read(in) - 1, own = k / size;
            if (type == 1) {
                p[k] = read(in);
                repairBlock(p, size, own, minus, plus);
            } else {
                int best = p[k];
                for (int c = 0; c < own; c++) best = Math.min(best, minus[c] + k);              // blocks on the left
                for (int c = own + 1; c < blocks; c++) best = Math.min(best, plus[c] - k);      // blocks on the right
                for (int a = own * size; a < Math.min(n, (own + 1) * size); a++) {              // the own block
                    best = Math.min(best, p[a] + Math.abs(a - k));
                }
                out.append(best).append('\n');
            }
        }
        System.out.print(out);
    }

    /** Computes both minimums of block c again. */
    static void repairBlock(int[] p, int size, int c, int[] minus, int[] plus) {
        minus[c] = plus[c] = Integer.MAX_VALUE;
        for (int a = c * size; a < Math.min(p.length, (c + 1) * size); a++) {
            minus[c] = Math.min(minus[c], p[a] - a);
            plus[c] = Math.min(plus[c], p[a] + a);
        }
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

#### Time complexity

**O(n + q · √n).** For n = 200,000 there are 448 blocks with up to 447 buildings. A question takes at most 894 steps: 447 other blocks and 447 buildings. A change reads one block. So all queries together take at most about 1.8 · 10^8 steps.

That is a little too much by the rough rule of 10^8 simple steps per second, but these are very simple loops. For 200,000 random questions, three runs on one laptop took 0.2 to 0.3 seconds, including the start of the JVM (JDK 17).

#### Space complexity

**O(√n)** besides the prices: two numbers per block.

#### The bridge to the next approach

> "The hard part is done: no absolute value, and one place per change. What's left are two minimums over ranges, 1 to k and k to n, in arrays that change at single places. This is a well-known question, and a segment tree answers it in O(log n)."

### Approach 4: Two segment trees (recommended)

#### What I say out loud

> "I build one segment tree over p_a − a and one over p_a + a, both with minimums. A question asks the first tree for 1 to k and the second for k to n, and corrects both results by k. A change writes one leaf in each tree."

#### Intuition

A **[[a12-segment-trees|segment tree]]** is a binary tree over an array. Each leaf holds one value, and each inner node holds the minimum of its two children. A change corrects one node per level. The minimum of a range is put together from at most two nodes per level. [[cses-dynamic-range-minimum-queries|Dynamic Range Minimum Queries]] explains this from the beginning, and I use the same two methods here.

```mermaid title="How a question from building k is answered"
flowchart TD
    Q["question from building k"] --> L["buildings 1 to k: distance k − a"]
    Q --> R["buildings k to n: distance a − k"]
    L --> LT["tree minus: smallest p_a − a in 1..k"]
    R --> RT["tree plus: smallest p_a + a in k..n"]
    LT --> LA["add k"]
    RT --> RA["subtract k"]
    LA --> M["print the smaller one"]
    RA --> M
```

Notice that building k is in both ranges. That is allowed: its total is p_k in both cases, since the distance is 0. And it means that neither range is ever empty.

**Why must the ranges stop at k?** It is tempting to take the minimum of each whole tree, which is stored in the root. But |a − k| is the *larger* one of a − k and k − a. If I use the formula of the wrong side, I subtract the distance instead of adding it:

```text
Example 1, question from building 2, whole trees:

pizzeria 6, price 5, distance 4
right formula    p_a + a - k  =  5 + 6 - 2  =  9     true total
wrong formula    p_a - a + k  =  5 - 6 + 2  =  1     too small
```

So the wrong formula gives a total that nobody offers, and a minimum would choose it.

#### Algorithm

1. Take the smallest power of two that is at least n as the number of leaves. Building a gets the leaf `leaves + a - 1`.
2. Fill `minus` with p_a − a and `plus` with p_a + a. Unused leaves get a very large number. Compute the inner nodes from the bottom up.
3. For `1 k x`: write x − k into the leaf of `minus` and x + k into the leaf of `plus`. Compute the nodes above both leaves again.
4. For `2 k`: `fromLeft` is the minimum of `minus` over 1 to k, plus k. `fromRight` is the minimum of `plus` over k to n, minus k. Print the smaller one.

#### Why it is correct

**The trees are right:** a price is used in only one leaf of each tree. A change writes both leaves and corrects all nodes above them.

**`fromLeft` is the lowest total among the buildings 1 to k.** For each of them the total is p_a + (k − a) = (p_a − a) + k. The k is the same for all, so the smallest total belongs to the smallest p_a − a.

**`fromRight` is the lowest total among the buildings k to n,** by the same argument with (p_a + a) − k.

**Together** the two ranges contain every building, and only true totals are compared. So the smaller one is the answer.

**The 25-second version to say to the interviewer:**

> "On my left, the distance is k minus a, so the total is price minus position, plus k. On my right it's price plus position, minus k. The first part doesn't depend on me, so I can store it. I keep both arrays in segment trees with minimums. A question is one range on each side, and a change is one leaf in each tree. I have to respect the sides, because the wrong formula would subtract the distance."

#### Dry run

Example 1. There are 8 leaves, and building a has the leaf 8 + a − 1.

```text
building         1    2    3    4    5    6    -    -
leaf             8    9   10   11   12   13   14   15
minus            7    4    1    1    2   -1
plus             9    8    7    9   12   11

node             1    2    3    4    5    6    7
minus           -1    1   -1    4    1   -1    -
plus             7    7   11    8    7   11    -
```

A dash stands for the very large number.

| Query | Tree `minus` | Tree `plus` | Output |
|---|---|---|---|
| `2 2` | 1..2: node 4 (4), plus 2 = 6 | 2..6: node 9 (8), node 5 (7), node 6 (11). Minimum 7, minus 2 = 5 | 5 |
| `1 5 1` | leaf 12 = 1 − 5 = −4. The nodes 6, 3, 1 become −4 | leaf 12 = 1 + 5 = 6. The nodes 6, 3, 1 become 6 | |
| `2 2` | 1..2: node 4 (4), plus 2 = 6 | 2..6: node 9 (8), node 5 (7), node 6 (6). Minimum 6, minus 2 = 4 | 4 |

After the change, the root of `minus` is −4. The question didn't use it, because it belongs to building 5, on the right.

Example 2, the last question `2 7`: `minus` over 1..7 uses node 14 (2), node 6 (3) and node 2 (0). The minimum is 0, plus 7 is 7. `plus` over 7..7 uses node 14 (16), minus 7 is 9. The answer is 7: building 2 with price 2 and distance 5.

#### Java code

```java title="Approach 4: two segment trees (recommended)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;
import java.util.Arrays;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in), q = read(in);
        int leaves = 1;
        while (leaves < n) leaves *= 2;                     // building a has the leaf leaves + a - 1
        int[] minus = new int[2 * leaves], plus = new int[2 * leaves];  // minimums of p[a] - a and of p[a] + a
        Arrays.fill(minus, Integer.MAX_VALUE);
        Arrays.fill(plus, Integer.MAX_VALUE);
        for (int a = 1; a <= n; a++) {
            int price = read(in);
            minus[leaves + a - 1] = price - a;
            plus[leaves + a - 1] = price + a;
        }
        for (int v = leaves - 1; v >= 1; v--) {
            minus[v] = Math.min(minus[2 * v], minus[2 * v + 1]);
            plus[v] = Math.min(plus[2 * v], plus[2 * v + 1]);
        }

        StringBuilder out = new StringBuilder();
        for (int j = 0; j < q; j++) {
            int type = read(in), k = read(in), leaf = leaves + k - 1;
            if (type == 1) {
                int price = read(in);
                set(minus, leaf, price - k);
                set(plus, leaf, price + k);
            } else {
                int fromLeft = rangeMin(minus, leaves, leaf) + k;               // buildings 1..k
                int fromRight = rangeMin(plus, leaf, leaves + n - 1) - k;       // buildings k..n
                out.append(Math.min(fromLeft, fromRight)).append('\n');
            }
        }
        System.out.print(out);
    }

    /** Leaf v gets a new value: compute every node above it again. */
    static void set(int[] node, int v, int value) {
        node[v] = value;
        for (v /= 2; v >= 1; v /= 2) node[v] = Math.min(node[2 * v], node[2 * v + 1]);
    }

    /** The smallest value in the leaves l..r. */
    static int rangeMin(int[] node, int l, int r) {
        int best = Integer.MAX_VALUE;
        while (l <= r) {
            if (l % 2 == 1) best = Math.min(best, node[l++]);   // a right child: its parent reaches too far left
            if (r % 2 == 0) best = Math.min(best, node[r--]);   // a left child: its parent reaches too far right
            l /= 2;
            r /= 2;
        }
        return best;
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

#### Time complexity

**O(n + q log n).** For n = 200,000 there are 262,144 leaves and 19 levels.

- A change writes two leaves and computes 2 · 18 nodes.
- A question asks for two ranges. I counted the nodes for every possible k: both ranges together use at most 23.

So 200,000 queries need fewer than 10^7 node computations, far below the rough 10^8 per second.

#### Space complexity

**O(n)**: two arrays with 524,288 `int` values each, about 4.2 MB together.

#### The bridge to the next approach

> "This is my answer. While drawing the ranges, I noticed something. The ranges 1 to k and k to n meet at k and cover everything. So their nodes are exactly those that hang on the way from leaf k to the root. This gives a shorter loop."

### Alternative: One walk from the leaf to the root

#### What I say out loud

> "I start with my own price and go up from leaf k. On each level there's one sibling, the other child of my parent. If it's on my left, I use its `minus`. If it's on my right, I use its `plus`."

#### Intuition

Go up from leaf 9, which is building 2, with the prices of Example 1:

```text
level       node on the way     sibling
leaves      9  (building 2)     8  (building 1)        left:  use minus
above       4  (1 to 2)         5  (3 to 4)            right: use plus
above       2  (1 to 4)         3  (5 to 8)            right: use plus
root        1  (everything)     none: finished
```

Notice that building 2 and the three siblings together cover the whole street, and no building appears twice. Each sibling lies completely on one side of building 2.

#### Algorithm

1. Build both trees and handle changes as before. A change can correct both trees in one loop.
2. For `2 k`: start with `best` = the own price and v = leaf of k.
3. While v is not the root: if v is odd, the sibling v − 1 is on the left; compare with `minus[v - 1] + k`. Otherwise the sibling v + 1 is on the right; compare with `plus[v + 1] - k`. Go to v / 2.

#### Why it is correct

**Invariant:** `best` is the lowest total among all buildings below v. At the leaf, this is the own price. The parent of v covers the buildings below v and those below the sibling. All buildings below the sibling lie on the same side of k, because blocks don't overlap. So the formula of this side gives their true totals. At the root, all buildings are covered.

A sibling may consist of unused leaves only. Then `plus` holds the very large number, and minus k it is still larger than every total. Unused leaves are never on the left.

#### Dry run

Example 1.

| Query | Steps | `best` after each | Output |
|---|---|---|---|
| `2 2` | own price: 4 + 2 = 6. Leaf 8 on the left: 7 + 2 = 9. Node 5 on the right: 7 − 2 = 5. Node 3 on the right: 11 − 2 = 9 | 6, 6, 5, 5 | 5 |
| `1 5 1` | leaf 12, then the nodes 6, 3, 1 become −4 in `minus` and 6 in `plus` | | |
| `2 2` | 6. Leaf 8: 9. Node 5: 5. Node 3: 6 − 2 = 4 | 6, 6, 5, 4 | 4 |

#### Java code

```java title="Alternative: one walk from the leaf to the root"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;
import java.util.Arrays;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in), q = read(in);
        int leaves = 1;
        while (leaves < n) leaves *= 2;                     // building a has the leaf leaves + a - 1
        int[] minus = new int[2 * leaves], plus = new int[2 * leaves];  // minimums of p[a] - a and of p[a] + a
        Arrays.fill(minus, Integer.MAX_VALUE);
        Arrays.fill(plus, Integer.MAX_VALUE);
        for (int a = 1; a <= n; a++) {
            int price = read(in);
            minus[leaves + a - 1] = price - a;
            plus[leaves + a - 1] = price + a;
        }
        for (int v = leaves - 1; v >= 1; v--) join(minus, plus, v);

        StringBuilder out = new StringBuilder();
        for (int j = 0; j < q; j++) {
            int type = read(in), k = read(in), v = leaves + k - 1;
            if (type == 1) {
                int price = read(in);
                minus[v] = price - k;
                plus[v] = price + k;
                for (v /= 2; v >= 1; v /= 2) join(minus, plus, v);
            } else {
                int best = minus[v] + k;                    // the own pizzeria
                for (; v > 1; v /= 2) {
                    if (v % 2 == 1) best = Math.min(best, minus[v - 1] + k);    // the sibling lies on the left
                    else best = Math.min(best, plus[v + 1] - k);                // the sibling lies on the right
                }
                out.append(best).append('\n');
            }
        }
        System.out.print(out);
    }

    /** Computes both minimums of node v from its children. */
    static void join(int[] minus, int[] plus, int v) {
        minus[v] = Math.min(minus[2 * v], minus[2 * v + 1]);
        plus[v] = Math.min(plus[2 * v], plus[2 * v + 1]);
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

#### Time complexity

**O(n + q log n).** A question reads the own leaf and 18 siblings for n = 200,000, always the same number. A change computes 18 nodes in each tree.

#### Space complexity

**O(n)**: the same two trees.

## 5. Comparison table

n = number of buildings, q = number of queries. No approach depends on chance.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Look at every pizzeria | O(n) per question, O(1) per change | O(n · q) | O(1) |
| 2. All answers in two passes | O(n) for each question that follows a change | O(n · q) | O(n) |
| 3. Two minimums per block | O(n + q · √n) | O(n + q · √n) | O(√n) |
| 4. Two segment trees | O(n + q log n) | O(n + q log n) | O(n) |
| Alternative: one walk to the root | O(n + q log n) | O(n + q log n) | O(n) |

The prices and the output are not counted here.

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Look at every pizzeria | The formula in one loop | 4 · 10^10 steps for many questions | If there are few questions, and as a reference for tests |
| 2. All answers in two passes | O(1) per question without changes; very short | Everything is lost after one change | If prices never change |
| 3. Two minimums per block | Shows the split without a tree | Up to 894 steps per question | If you can't write a segment tree |
| 4. Two segment trees | Uses a standard tree without changes | Two trees must be kept in step | The answer in an interview |
| Alternative: one walk to the root | One short loop per question | You must see why the siblings cover the street | If you know the tree well and want less code |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 4. The main point is the split into two sides. Show it on Example 1 before you mention any data structure. After that, the trees are a standard tool.

**Is it optimal?** In the worst case a correct program has to read essentially all n prices and q queries, so O(n + q) is a lower bound. The trees add a factor of a few dozen steps. For these limits nothing is gained below that.

**When another one is better in practice:** if prices never change, use the two passes of Approach 2 once. This takes O(n), and each answer is one read.

**Where to stop:** after Approach 4. The walk to the root is a nice remark. It has the same O(log n), so there's no need to rewrite working code.

## 7. Interview script: code it and test it

### What I say while coding

> "`minus` holds price minus position, and `plus` holds price plus position. I count positions from 1 in both, and I must do the same in the question."

> "Numbers in `minus` can be negative: with price 1 at building 200,000 it's −199,999. That's fine for a minimum."

> "The largest number is 10^9 plus 200,000. An `int` can hold it."

> "`rangeMin` includes both ends. I use 1 to k and k to n, so both ranges contain building k. This saves me the special cases k = 1 and k = n."

> "A change must reach both trees. I write the two calls directly below each other."

> "The query of the second kind has only two numbers. I read the price inside the branch for changes."

### Testing out loud

**A normal case, Example 1:** from the left 4 + 2 = 6, from the right 7 − 2 = 5. After the change, the right side has 6 − 2 = 4. It prints `5 4`. Correct.

**One building, price 7, then 3:** the only leaf is the root. `minus` is 6 and `plus` is 8, so both sides give 7. After the change they are 2 and 4, and both sides give 3. It prints `7 3`. Correct.

**The best pizzeria is at the other end:** for `1 9 9 9 9` and building 5, the left side uses leaf 12 (4) and node 2 (0). 0 + 5 = 5, and the right side has 14 − 5 = 9. It prints `5`. For `9 9 9 9 1` and building 1, the right side uses leaf 12 (6) and node 2 (10). 6 − 1 = 5. It prints `5` too. Correct.

**The own pizzeria is the best, `5 4 5`:** for building 2, both sides give 4. For the buildings 1 and 3, the own price 5 and the neighbour with 4 + 1 are equal. It prints `5 4 5`. Correct.

**The best price goes up, `1 9 9` and building 3:** first 0 + 3 = 3. After `1 1 20`, node 2 of `minus` is computed from both children and becomes 7. Now 6 + 3 = 9 is the best on the left, which is the own price. For building 1 the answer is 11 − 1 = 10, from building 2. It prints `3 9 10`. Correct.

**All prices 10^9, two buildings:** both sides give 1000000000 for both buildings. It prints this number twice, without an overflow. Correct.

**Official tests:** the site stores one CSES test for this problem, with n = 100 and 1,000 queries. All programs on this page pass it. I also compared them with the direct formula for every building of small random streets, before and after changes. Approaches 3 and 4 and the alternative also ran with n = q = 200,000 against a separate reference program.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 3 min | Own building allowed, prices go up and down |
| Loop | 3 min | The formula, 4 · 10^10 steps |
| Split into two sides | 9 min | p_a − a and p_a + a on Example 1, why k can be added later |
| Tree | 5 min | Two trees, two ranges, one leaf per change |
| Code | 10 min | Build, `set`, `rangeMin`, the question |
| Test | 5 min | Example, first and last building, a price that goes up |
| Challenges and follow-ups | 8 min | Wrong side, both ranges with k, no changes |
| Reserve | 2 min | |

**Where the time should go:** into the split. If you can explain why the order on one side doesn't depend on k, the rest is a known task.

**If you get stuck:**

1. Move from building k to building k + 1 on paper, and write down how each total changes. All totals on one side change by the same amount.
2. Remove the absolute value by writing two cases. Then put everything with a together and everything with k together.
3. If the segment tree doesn't come back to you, use blocks of √n buildings. The split is the same.

## 9. Interviewer challenges

### About the idea

#### Why can you ignore k when you build the trees?

**What they are testing:** whether you understand the main step.

**How to reason:** compare two pizzerias on the same side. What happens to the difference of their totals when k changes?

**What I say:** "Take two pizzerias a and b on my left. Their totals are p_a − a + k and p_b − b + k. In the difference, k disappears. So the better one is better for every k on the right of both. That's why I can compare them without knowing k, and add k at the end."

**Nuance:** this holds only while both are on the same side. A pizzeria on my left and one on my right can change places when I move. That is why I need one minimum per side.

#### Do you need the ranges? The minimum of a whole tree is in the root.

**What they are testing:** whether you know what the wrong formula does.

**How to reason:** |a − k| is the larger one of a − k and k − a. Is the wrong one too large or too small?

**What I say:** "I need them. For a pizzeria on the wrong side, the formula subtracts the distance instead of adding it. The result is too small, and a minimum would pick it. With whole trees, Example 1 gives 1 and −2 instead of 5 and 4. I tried it."

**Nuance:** if the question were about the *highest* total, the wrong formula would do no harm. It would be too small, so a maximum would ignore it. Then the two roots would be enough.

#### Building k is in both ranges. Isn't it counted twice?

**What they are testing:** whether you know when an overlap matters.

**How to reason:** what does each side compute for a = k?

**What I say:** "Both sides give p_k, since the distance is 0. In a minimum, the same candidate twice changes nothing. For a sum it would be a mistake. Having k in both ranges is useful: no range is empty, also for the first and the last building."

**Nuance:** with the range 1 to k − 1, building 1 has an empty range. Then `rangeMin` returns the largest `int`, and adding k overflows. For one building with price 7, the program prints −2147483648 (I ran it).

### About other solutions

#### Can you do it with one tree?

**What they are testing:** whether you see what a node must know.

**How to reason:** both trees have the same shape. What does a parent need from its children?

**What I say:** "Yes, with two numbers per node. The structure is the same, and only the stored minimums differ. Then a question can go from leaf k to the root and look at the sibling on each level: on the left it uses the first number, on the right the second one. It's the same amount of memory, but only one loop."

**Nuance:** one number per node is not enough. A block is seen from the left by some buildings and from the right by others, and its best pizzeria may differ. For the prices 1, 2, 1 in a block, a building on the left prefers the first one, and a building on the right the last one.

## 10. Follow-up questions the interviewer might ask

**"Prices never change."**
Two passes over the street give all answers: from the left and from the right, each time the smaller one of the own value and the neighbour plus 1. O(n) time and space, then O(1) per question. That is Approach 2, run once.

**"Tell me which pizzeria is the best, too."**
Store the building number in the nodes and compare the prepared values at these numbers. For equal totals, agree on a rule, such as the smaller number. O(log n) per query, O(n) space.

**"Delivery costs c per building instead of 1."**
Use p_a − c · a and p_a + c · a, and add or subtract c · k. The time stays O(log n). For large c the numbers need `long`.

**"The buildings have positions on a line, not the numbers 1 to n."**
Sort them by position and use the position in the formulas instead of the number. The tree is still over the sorted order. To ask from any point, find the border between left and right by binary search. O(log n) per query after O(n log n) for sorting.

**"Now I want the most expensive total for building k."**
The larger one of (maximum of p_a + a) − k and (maximum of p_a − a) + k, over the whole street. The wrong side can only give a smaller number, so no ranges are needed. The two maximums are in the roots. O(1) per question, O(log n) per change.

**"The street is a circle."**
Then a pizza can come from both directions, and the distance is the smaller one of |a − k| and n − |a − k|. Write each price three times in a row, at a, a + n and a + 2n, and ask from the place k + n in the middle copy. The minimum finds the shorter way by itself. O(log n) per query with three times the memory, and a change writes three leaves per tree.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Taking the cheapest pizzeria on the street.** For Example 2 this gives `4 2 5 7` instead of `3 2 5 7` (verified): building 6 has the price 1 but is three steps away from building 3.
- **Using the minimum of the whole tree.** Example 1 gives `1 -2` instead of `5 4` (verified). The wrong side subtracts the distance.
- **Walking away from k until the total gets worse.** The totals can go up and then down again. For `1 9 9 9 9` and building 5, this gives `9` instead of `5` (verified).
- **Remembering only the best price so far.** When it goes up, the second best is needed. A tree node knows its other child.

### Implementation mistakes

> [!MISTAKE] Changing only one of the two trees
> If a change writes `minus` but not `plus`, Example 1 prints `5 5` instead of `5 4` (verified). The question looks to the right, and there the old price is still stored.

- **Writing the plain price into the leaf.** With x instead of x − k and x + k, Example 1 prints `5 -1` (verified).
- **Mixing up the trees.** With `plus` on the left and `minus` on the right, Example 1 prints `1 -2` (verified). Remember: on the left the distance is k − a, so a has a minus sign.
- **Forgetting to add k at the end.** Without `+ k` on the left side, Example 1 prints `4 4` (verified).
- **Leaving out the second pass in Approach 2.** Only pizzas from the left are found. Example 1 prints `6 6` (verified).
- **Reading three numbers for every query.** A question has only two. The third number would be taken from the next line.

## 12. Pattern recognition

**The pattern:** remove an absolute value by splitting into two sides. Then separate what belongs to the stored element from what belongs to the question. What is left are minimums over ranges with changes of single values, so two segment trees.

**Signals in the problem statement:**

- A cost with a distance such as |a − b| is minimised.
- The question gives one of the two positions, and all others are candidates.
- Single values change between the questions.
- n and q are around 10^5, so a loop over all candidates is too slow.

**Related problems in this list:**

- [[cses-dynamic-range-minimum-queries|Dynamic Range Minimum Queries]]: the tree that is used here twice.
- [[cses-hotel-queries|Hotel Queries]]: also one tree over a street, but it looks for a position.
- [[cses-dynamic-range-sum-queries|Dynamic Range Sum Queries]]: changes of single values and sums of ranges.
- [[cses-polynomial-queries|Polynomial Queries]]: here, too, a number that depends on the position is split into fixed parts.
- [[nc-walls-and-gates|Walls and Gates]]: the nearest target for every cell of a grid, without changes.

**Takeaway:** write the cost as "something of the candidate" plus "something of the question". If that works for each side, only the first part has to be stored.

## 13. 60-second revision card

**Key insight:** on the left the total is (p_a − a) + k, on the right (p_a + a) − k. The brackets don't depend on k.

**Invariant:** leaf a holds p_a − a in the tree `minus` and p_a + a in the tree `plus`, always for the current price. Each inner node is the minimum of its children.

**Complexity:** O(n) to build, O(log n) per query, O(n) space. The skeleton below builds with single changes, which takes O(n log n).

**Code skeleton:**

```java title="Pizzeria Queries with two segment trees"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;
import java.util.Arrays;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in), q = read(in), leaves = 1;
        while (leaves < n) leaves *= 2;
        int[] minus = new int[2 * leaves], plus = new int[2 * leaves];
        Arrays.fill(minus, Integer.MAX_VALUE);
        Arrays.fill(plus, Integer.MAX_VALUE);
        for (int a = 1; a <= n; a++) {
            int price = read(in);
            set(minus, leaves + a - 1, price - a);          // n log n, a little shorter than the linear build
            set(plus, leaves + a - 1, price + a);
        }
        StringBuilder out = new StringBuilder();
        while (q-- > 0) {
            int type = read(in), k = read(in), leaf = leaves + k - 1;
            if (type == 1) {
                int price = read(in);
                set(minus, leaf, price - k);
                set(plus, leaf, price + k);
            } else {
                int left = rangeMin(minus, leaves, leaf) + k, right = rangeMin(plus, leaf, leaves + n - 1) - k;
                out.append(Math.min(left, right)).append('\n');
            }
        }
        System.out.print(out);
    }

    static void set(int[] node, int v, int value) {
        node[v] = value;
        for (v /= 2; v >= 1; v /= 2) node[v] = Math.min(node[2 * v], node[2 * v + 1]);
    }

    static int rangeMin(int[] node, int l, int r) {
        int best = Integer.MAX_VALUE;
        for (; l <= r; l /= 2, r /= 2) {
            if (l % 2 == 1) best = Math.min(best, node[l++]);
            if (r % 2 == 0) best = Math.min(best, node[r--]);
        }
        return best;
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

**Main traps:**

- Ranges 1 to k and k to n, not the whole trees.
- A change goes into both trees, as x − k and x + k.
- Add k on the left, subtract k on the right.
- Building k belongs to both ranges, so none is empty.

**What to say in one breath:** "On my left, the total is price minus position, plus k. On my right, it's price plus position, minus k. The first parts don't depend on me, so I store them in two segment trees with minimums. A question takes 1 to k from one tree and k to n from the other, and a change writes one leaf in each. The sides matter, because the wrong formula subtracts the distance."
