---
problemId: cses-stack-weights
title: Stack Weights
source: cses
sourceUrl: https://cses.fi/problemset/task/2425
difficulty: hard
patterns: [additional, segment-tree]
relatedLessons: [a12-segment-trees, a12-fenwick, a14-deriving-optimization, a14-brute-force-first, a14-edge-cases]
companies: []
timeToSolve: 35
---

## 1. Problem restatement

There are n coins, numbered 1 to n, all with different weights. You do not know the weights. You only know the order: coin 2 is heavier than coin 1, coin 3 is heavier than coin 2, and so on.

The coins are put on two stacks, left and right, one coin per move. A coin never leaves its stack. After every move, say which stack is heavier, if that is certain:

- `>` if the left stack is heavier **whatever the weights are**,
- `<` if the right stack is heavier whatever the weights are,
- `?` if it depends on the weights.

The input has n, and then n lines `c s`: coin `c` goes to stack `s`, where 1 is left and 2 is right.

**Example 1** (from the CSES statement)

| Move | Left | Right | Answer | Why |
|---|---|---|---|---|
| `2 1` | 2 | | `>` | The right stack is empty |
| `3 2` | 2 | 3 | `<` | Coin 3 is heavier than coin 2 |
| `1 1` | 1, 2 | 3 | `?` | Weights 2, 3, 4 give 5 against 4. Weights 1, 2, 5 give 3 against 5 |

**Example 2** (an extra example)

With n = 4 and the moves `3 2`, `4 1`, `1 2`, `2 1`, the answers are `<`, `>`, `?`, `>`. At the end the left stack has coins 2 and 4, and the right one has 1 and 3. Coin 4 beats coin 3, and coin 2 beats coin 1, so left is heavier for certain.

**What the problem statement guarantees**

- 1 ≤ n ≤ 2 · 10^5, and there are n moves.
- Coin i is always heavier than coin i − 1.
- Time limit: 1 second.

## 2. Practice first: try it before reading on

If you have not solved this yourself yet, stop here. The difficult part is not the code. It is finding out what "certain" means in a form a program can check. Everything below this section stays hidden until you ask for it.

**How to practise**

1. Set a timer for 35 minutes and talk out loud.
2. Take four coins and try several ways to split them. For each split, look for weights that make the left side win, and for weights that make the right side win.
3. Collect the splits where you found only one kind. What do they have in common?
4. Write the check for one fixed split first, without caring about speed.
5. Then ask how much of that check changes when one coin is added.

Open a hint only after two minutes without progress. After each hint, close it and try again before opening the next one.

> [!HINT] Hint 1: a small nudge
> The top coins can be as heavy as you like compared with the others. So look at the coins from the heaviest down. When can you be sure that the right side never gets ahead?

> [!HINT] Hint 2: the kind of tool you need
> For every coin c, count: how many coins with number c or higher are on the left, minus how many are on the right. Look at the signs of all these numbers. Then ask what one move does to them, and which data structure handles that kind of change.

> [!HINT] Hint 3: almost the whole plan
> Call the number for coin c its suffix sum. The left stack is certainly heavier when no suffix sum is negative. Placing coin c adds +1 or −1 to the suffix sums of coins 1 to c. You need the smallest and the largest suffix sum after every move, so use a segment tree.

**Check yourself before revealing the walkthrough**

- [ ] I can say why counting the coins on each side is not enough
- [ ] I can say why comparing only the heaviest coins is not enough
- [ ] My rule gives `>`, `<`, `?` for Example 1
- [ ] My program does not scan all coins after every move
- [ ] It handles n = 1

## 3. Interview script: understand the problem (≈3 min)

**Me:** The weights are unknown, but the order is known. After each move I say which side is heavier, but only if every possible choice of weights agrees?

**Interviewer:** Yes. Otherwise print a question mark.

**Me:** Are the weights positive? A coin should weigh something.

**Interviewer:** Yes, positive and all different.

**Me:** And they don't have to be whole numbers or stay under some limit?

**Interviewer:** No limit. Any increasing positive weights.

**Me:** Then for coins 1 and 2 on the left and 3 on the right: if coin 3 is huge, right wins. If all three are nearly the same, left wins with two coins. So it's a question mark.

**Interviewer:** Right.

**Me:** Can "both are equal" be an answer?

**Interviewer:** No. If they could be equal, you can't be sure that one is heavier.

**Me:** And coins that haven't been placed don't count at all.

**Interviewer:** Correct.

### Given constraints

| Constraint | How it shapes the solution |
|---|---|
| n up to 2 · 10^5, one answer per move | Work per move must be far below n. Scanning all coins each time is 4 · 10^10 steps. |
| Coin i is heavier than coin i − 1 | The order is the only information, so the answer depends only on which numbers are on which side. |
| Coins never leave a stack | Each coin changes the state once. |
| 1 second | About n log n steps, or n√n with a small constant. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| Weights are positive, with no upper limit | I can choose "one coin is huge" and "all are nearly equal" as test cases |
| No answer for "equal" | Three output characters are enough |

### My assumptions

| Assumption | Why I state it |
|---|---|
| Every coin appears exactly once in the moves | There are n moves and n coins, and a coin is never moved again |

### Edge cases I will keep in mind

- n = 1: a single coin, the answer is its side.
- All coins on one side: always the same certain answer.
- Coins placed in pairs that cancel each other: suffix sums of 0 are not negative and not positive.
- A decision that depends only on coin 1, the lightest: Example 2 after its third move.

## 4. Think out loud: from first idea to best solution

> "Before I think about speed, I need a rule for 'certain'. Let me find that first."

**Finding the rule.** Look at the difference D = weight of the left stack − weight of the right stack.

Write every weight as a sum of steps. Coin 1 weighs g1. Coin 2 weighs g1 + g2. Coin 3 weighs g1 + g2 + g3, and so on. The steps g1, g2, g3, … are positive, because the weights are positive and increasing. Apart from that they can be anything.

How often is step g_c counted in D? Every coin with number c or higher contains it: +1 for each on the left, −1 for each on the right. Call that number the **suffix sum** S(c):

S(c) = (left coins with number ≥ c) − (right coins with number ≥ c)

So D = S(1) · g1 + S(2) · g2 + … + S(n) · gn. Now the rule can be read off:

| Suffix sums | Answer | Reason |
|---|---|---|
| None is negative | `>` | Every part of D is at least 0. The heaviest placed coin c is on the left, so S(c) = 1 and D is more than 0 |
| None is positive | `<` | The same with the sides exchanged |
| Both signs occur | `?` | Make the step of a positive S huge and the others tiny: left wins. Do it with a negative S: right wins |

All S(c) = 0 cannot happen after a move: for the heaviest placed coin c, S(c) is 1 or −1.

So the answer needs only two numbers: the **smallest** and the **largest** suffix sum. Every approach below maintains them, and differs only in how.

### Approach 1: Recompute all suffix sums (too slow)

#### What I say out loud

> "The direct way: after each move, walk from coin n down to coin 1, add plus one or minus one, and remember the smallest and the largest value."

#### Intuition

Walking from the heaviest coin down, I count who is ahead. If left is never behind, each right coin has its own heavier left coin.

#### Algorithm

1. Store the side of each placed coin: +1 for left, −1 for right, 0 if not placed.
2. After each move, set `sum = 0`, `min = 0`, `max = 0`, and go through c = n, …, 1: add `side[c]`, update `min` and `max`.
3. `min ≥ 0` prints `>`, otherwise `max ≤ 0` prints `<`, otherwise `?`.

#### Why it is correct

After coin c has been added, `sum` is S(c) by definition. So `min` and `max` are the smallest and the largest suffix sum, with 0 included. Including 0 does not change the two tests "is any negative?" and "is any positive?". The rule above does the rest.

#### Dry run

Example 1:

| Move | S(3) | S(2) | S(1) | min | max | Answer |
|---|---|---|---|---|---|---|
| `2 1` | 0 | 1 | 1 | 0 | 1 | `>` |
| `3 2` | −1 | 0 | 0 | −1 | 0 | `<` |
| `1 1` | −1 | 0 | 1 | −1 | 1 | `?` |

#### Java code

```java title="Approach 1: recompute all suffix sums (too slow for n = 200,000)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.StringTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        int n = Integer.parseInt(in.readLine().trim());
        int[] side = new int[n + 1];             // +1 left, -1 right, 0 not placed yet
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < n; i++) {
            StringTokenizer st = new StringTokenizer(in.readLine());
            int coin = Integer.parseInt(st.nextToken());
            int sign = st.nextToken().equals("1") ? 1 : -1;      // left +1, right -1
            side[coin] = sign;
            out.append(recompute(n, side)).append('\n');
        }
        System.out.print(out);
    }

    /** Adds up the coins from the heaviest to the lightest. O(n) for every move. */
    static char recompute(int n, int[] side) {
        int sum = 0;                             // left coins minus right coins, from coin c up
        int min = 0;
        int max = 0;
        for (int c = n; c >= 1; c--) {
            sum += side[c];
            min = Math.min(min, sum);
            max = Math.max(max, sum);
        }
        return answer(min, max);
    }

    /** '>' if no suffix sum is negative, '<' if none is positive, '?' if both signs occur. */
    static char answer(int min, int max) {
        if (min >= 0) return '>';
        if (max <= 0) return '<';
        return '?';
    }
}
```

#### Time complexity

**O(n²)**: n moves with a walk over n coins. I measured about 0.25 seconds for n = 20,000. Ten times more coins means a hundred times more work, so about 25 seconds for the full size (estimated), against a limit of 1 second.

#### Space complexity

**O(n) auxiliary** for the sides. The output text is O(n) as well.

#### The bridge to the next approach

> "What does one move change? Coin c is contained in S(1) up to S(c), so exactly these change, all by the same +1 or −1. The others stay. I recompute everything although a whole stretch only moves up or down by one. If I group the suffix sums into blocks and note 'add 1 to this whole block' once, most of the work disappears."

### Approach 2: Blocks of about √n suffix sums

#### What I say out loud

> "I cut the suffix sums into blocks of 512. For every block I keep its smallest value, its largest value, and a pending add for the whole block. A move touches the blocks before coin c in one step each, and goes through single values only in the block that contains c."

#### Intuition

If all the values of a block go up by 1, its smallest and largest go up by 1 as well. Nothing inside has to be looked at. Only one block is changed in part, and only that one is recomputed.

#### Algorithm

For a move of coin c with sign ±1:

1. For each block that lies completely before c's block: add the sign to its pending add.
2. In c's block, add the sign to the values from the block's start up to c, and find the block's minimum and maximum again.
3. Combine all blocks: the smallest `min + add` and the largest `max + add`.

#### Why it is correct

The true value S(i) is always `suffix[i] + add[block of i]`. Step 1 raises the values of full blocks through `add`, step 2 raises the others directly, so exactly S(1) to S(c) change. A block's `min` and `max` ignore the pending add, and step 3 puts it back.

The arrays start at index 0, which belongs to no coin. It gets every change, so it always equals S(1) and does not disturb the minimum or maximum.

#### Dry run

n = 8 with the moves `6 1`, `8 2`, `3 1`, `7 1`. The program uses blocks of 512. To see something, this table uses blocks of 4: indices 0–3, 4–7 and 8. Each cell shows the block's smallest and largest value with its pending add included.

| Move | S(1) … S(8) | Block 0–3 | Block 4–7 | Block 8 | Answer |
|---|---|---|---|---|---|
| `6 1` | 1 1 1 1 1 1 0 0 | 1, 1 | 0, 1 | 0, 0 | `>` |
| `8 2` | 0 0 0 0 0 0 −1 −1 | 0, 0 | −1, 0 | −1, −1 | `<` |
| `3 1` | 1 1 1 0 0 0 −1 −1 | 1, 1 | −1, 0 | −1, −1 | `?` |
| `7 1` | 2 2 2 1 1 1 0 −1 | 2, 2 | 0, 1 | −1, −1 | `?` |

#### Java code

```java title="Approach 2: blocks of about √n"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.StringTokenizer;

public class Main {
    static final int SIZE = 512;                 // about sqrt(n) for n = 2 * 10^5

    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        int n = Integer.parseInt(in.readLine().trim());
        int blocks = n / SIZE + 1;
        int[] suffix = new int[n + 1];           // without the block's pending add
        int[] add = new int[blocks];             // to be added to every value of the block
        int[] min = new int[blocks];             // smallest and largest value of the block,
        int[] max = new int[blocks];             // also without the pending add
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < n; i++) {
            StringTokenizer st = new StringTokenizer(in.readLine());
            int coin = Integer.parseInt(st.nextToken());
            int sign = st.nextToken().equals("1") ? 1 : -1;      // left +1, right -1

            int last = coin / SIZE;              // suffix sums 1 .. coin change by sign
            for (int b = 0; b < last; b++) {
                add[b] += sign;                  // whole block: one step
            }
            int from = last * SIZE;
            for (int c = from; c <= coin; c++) {
                suffix[c] += sign;
            }
            int to = Math.min(n, from + SIZE - 1);
            min[last] = Integer.MAX_VALUE;
            max[last] = Integer.MIN_VALUE;
            for (int c = from; c <= to; c++) {
                min[last] = Math.min(min[last], suffix[c]);
                max[last] = Math.max(max[last], suffix[c]);
            }

            int lowest = 0;
            int highest = 0;
            for (int b = 0; b < blocks; b++) {
                lowest = Math.min(lowest, min[b] + add[b]);
                highest = Math.max(highest, max[b] + add[b]);
            }
            out.append(answer(lowest, highest)).append('\n');
        }
        System.out.print(out);
    }

    /** '>' if no suffix sum is negative, '<' if none is positive, '?' if both signs occur. */
    static char answer(int min, int max) {
        if (min >= 0) return '>';
        if (max <= 0) return '<';
        return '?';
    }
}
```

#### Time complexity

**O(n√n)**: a move costs O(B) inside one block and O(n / B) over all blocks. With B = 512 and n = 200,000 there are 391 blocks. I measured 0.3 to 0.4 seconds, so it fits into the limit, but not by a large factor.

#### Space complexity

**O(n) auxiliary** for the suffix sums, and O(n / B) for the blocks.

#### The bridge to the next approach

> "Two levels: single values and blocks. Every move still visits all blocks, some hundred of them. If blocks were grouped into larger blocks, and those into even larger ones, I'd have a tree with about 18 levels, and I'd touch only a few nodes per level. That's a segment tree with a range update."

### Approach 3: Segment tree with range add

#### What I say out loud

> "A segment tree over the suffix sums. Each node stores the smallest and the largest value of its range, and an add that applies to the whole range. A move adds plus or minus 1 to the range 1 to c. The root then has the two numbers I need."

#### Intuition

It is the block idea on every level. The range 1 to c is made of at most about log n complete nodes. Each complete node takes the change in one step. On the way back up, the parents recombine their two children ([[a12-segment-trees|Segment Trees]]).

#### Algorithm

`addToPrefix(node, last, delta)`:

1. If the node's range ends at or before `last`, add `delta` to its `add`, `min` and `max`, and stop.
2. Otherwise go to the left child, and to the right child if `last` reaches it.
3. Set `min` to the smaller child minimum plus the node's own `add`. The same for `max`.

#### Why it is correct

For every node, `min` and `max` are the extremes of its range, counting the adds stored in the node and below it. Adds stored above it are included further up. Step 1 keeps that for complete nodes, step 3 for the nodes on the path. At the root nothing is above, so `min[1]` and `max[1]` are the true extremes. The adds never have to be pushed down, because only the root is ever read.

#### Dry run

Example 2, n = 4. Each cell shows `min, max` of the node:

| Move | Node 1–2 | Node 3–4 | Root (own add) | Answer |
|---|---|---|---|---|
| `3 2`: −1 on 1..3 | −1, −1 | −1, 0 | −1, 0 (add 0) | `<` |
| `4 1`: +1 on 1..4 | −1, −1 | −1, 0 | 0, 1 (add 1) | `>` |
| `1 2`: −1 on 1..1 | −2, −1 | −1, 0 | −1, 1 (add 1) | `?` |
| `2 1`: +1 on 1..2 | −1, 0 | −1, 0 | 0, 1 (add 1) | `>` |

In the second move the whole tree is covered, so only the root changes.

#### Java code

```java title="Approach 3: segment tree with range add"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.StringTokenizer;

public class Main {
    static int[] add;                            // added to every suffix sum below this node
    static int[] min;                            // smallest and largest suffix sum of the node,
    static int[] max;                            // including its own add

    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        int n = Integer.parseInt(in.readLine().trim());
        add = new int[4 * n];
        min = new int[4 * n];
        max = new int[4 * n];
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < n; i++) {
            StringTokenizer st = new StringTokenizer(in.readLine());
            int coin = Integer.parseInt(st.nextToken());
            int sign = st.nextToken().equals("1") ? 1 : -1;      // left +1, right -1
            addToPrefix(1, 1, n, coin, sign);
            out.append(answer(min[1], max[1])).append('\n');
        }
        System.out.print(out);
    }

    /** Adds delta to the suffix sums of coins 1 .. last. The node covers coins from .. to. */
    static void addToPrefix(int node, int from, int to, int last, int delta) {
        if (to <= last) {                        // the whole node is inside 1 .. last
            add[node] += delta;
            min[node] += delta;
            max[node] += delta;
            return;
        }
        int mid = (from + to) / 2;
        addToPrefix(2 * node, from, mid, last, delta);
        if (last > mid) {
            addToPrefix(2 * node + 1, mid + 1, to, last, delta);
        }
        min[node] = Math.min(min[2 * node], min[2 * node + 1]) + add[node];
        max[node] = Math.max(max[2 * node], max[2 * node + 1]) + add[node];
    }

    /** '>' if no suffix sum is negative, '<' if none is positive, '?' if both signs occur. */
    static char answer(int min, int max) {
        if (min >= 0) return '>';
        if (max <= 0) return '<';
        return '?';
    }
}
```

#### Time complexity

**O(n log n)**. The updated range always starts at 1, so on every level only one node is split further, and at most one more is taken completely. That is O(log n) nodes per move. Measured: about 0.05 to 0.1 seconds for n = 200,000.

#### Space complexity

**O(n) auxiliary**: three arrays of 4n integers, plus a recursion depth of about 18.

#### The bridge to the next approach

> "This is fast enough. But the update is a range update, with an add in every node that has to be treated correctly. The move itself changes only one coin. If a node stores facts about its own coins only, instead of final suffix sums, then one coin changes one leaf and its ancestors. No pending adds, no recursion."

### Approach 4: Segment tree over the coins (recommended)

#### What I say out loud

> "Each leaf is one coin: plus 1, minus 1 or 0. A node stores the sum of its coins, and the smallest and largest suffix sum inside its own range. To combine two children, the suffixes that start in the heavy half are the heavy child's. The ones that start in the light half contain the whole heavy half, so I add its sum. One move changes one leaf and the path to the root."

#### Intuition

A run of coins that ends at the heavy end either stays inside the heavy half, or it takes the whole heavy half and continues into the light half:

```text
      light half          heavy half
 |                    |                |
                           ←———————————|    stays in the heavy half
          ←————————————————————————————|    sum(heavy) + a run in the light half
```

So the two halves can be summarised separately and combined with one addition. The same trick finds the best subarray sum with a tree.

#### Algorithm

1. Take a power of two of leaves, at least n. All values start at 0.
2. For a move, set the coin's leaf: `sum = ±1`, `min = min(0, sum)`, `max = max(0, sum)`.
3. Go up to the root. In each node, with the children `light` and `heavy`:
   - `sum = sum[light] + sum[heavy]`
   - `min = min(min[heavy], sum[heavy] + min[light])`
   - `max = max(max[heavy], sum[heavy] + max[light])`
4. Read the answer from the root's `min` and `max`.

#### Why it is correct

**The invariant:** in every node, `sum` is the sum of its coins, and `min` and `max` are the smallest and largest sum over all runs that end at the node's heavy end, the empty run included.

- **Leaf:** there are two runs, the empty one with 0 and the coin itself with ±1 or 0.
- **Inner node:** a run lies in the heavy half, or it is the whole heavy half plus a run of the light half. The two formulas cover both cases.
- **Only the path changes:** the other nodes do not contain the coin.
- **Root:** its runs are exactly the suffixes, so `min` and `max` are the extremes of 0 and all S(c). Extra leaves beyond n are 0 and change nothing.

**The 30-second version to say to the interviewer:**

> "Writing each weight as a sum of positive steps shows that left is certainly heavier exactly when no suffix sum of plus and minus ones is negative. I need the minimum and maximum suffix sum after every move. A segment tree node keeps the sum, the minimum and the maximum suffix of its range. Combining two halves is one addition and one comparison each, so one placed coin costs log n."

#### Dry run

Example 2, n = 4. Each cell shows `sum; min; max`:

| Move | Changed leaf | Coins 1–2 | Coins 3–4 | Root | Answer |
|---|---|---|---|---|---|
| `3 2` | coin 3: −1; −1; 0 | 0; 0; 0 | −1; −1; 0 | −1; −1; 0 | `<` |
| `4 1` | coin 4: 1; 0; 1 | 0; 0; 0 | 0; 0; 1 | 0; 0; 1 | `>` |
| `1 2` | coin 1: −1; −1; 0 | −1; −1; 0 | 0; 0; 1 | −1; −1; 1 | `?` |
| `2 1` | coin 2: 1; 0; 1 | 0; 0; 1 | 0; 0; 1 | 0; 0; 1 | `>` |

In the third move, the root's minimum is `min(0, 0 + (−1)) = −1`: coin 1 alone makes the difference.

#### Java code

```java title="Approach 4: segment tree over the coins (recommended)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.StringTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        int n = Integer.parseInt(in.readLine().trim());
        int leaves = 1;
        while (leaves < n) leaves *= 2;
        int[] sum = new int[2 * leaves];         // left coins minus right coins in the node
        int[] min = new int[2 * leaves];         // smallest and largest sum of a run of coins
        int[] max = new int[2 * leaves];         // that ends at the node's heavy end (0 = empty run)
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < n; i++) {
            StringTokenizer st = new StringTokenizer(in.readLine());
            int coin = Integer.parseInt(st.nextToken());
            int sign = st.nextToken().equals("1") ? 1 : -1;      // left +1, right -1

            int node = leaves + coin - 1;
            sum[node] = sign;
            min[node] = Math.min(0, sign);
            max[node] = Math.max(0, sign);
            for (node /= 2; node >= 1; node /= 2) {
                int light = 2 * node;
                int heavy = 2 * node + 1;
                sum[node] = sum[light] + sum[heavy];
                min[node] = Math.min(min[heavy], sum[heavy] + min[light]);
                max[node] = Math.max(max[heavy], sum[heavy] + max[light]);
            }
            out.append(answer(min[1], max[1])).append('\n');
        }
        System.out.print(out);
    }

    /** '>' if no suffix sum is negative, '<' if none is positive, '?' if both signs occur. */
    static char answer(int min, int max) {
        if (min >= 0) return '>';
        if (max <= 0) return '<';
        return '?';
    }
}
```

#### Time complexity

**O(n log n)**: each move updates one leaf and at most 18 ancestors for n = 200,000, with a constant amount of work each. Measured: about 0.05 to 0.1 seconds, reading and printing included.

#### Space complexity

**O(n) auxiliary**: three arrays with at most 4n integers each.

## 5. Comparison table

n is the number of coins and moves, B = 512 the block size. Nothing is randomised, so expected and worst case have the same bound.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Recompute everything | O(n²) | O(n²) | O(n) |
| 2. Blocks | O(n√n) with B ≈ √n | O(n√n) | O(n) |
| 3. Tree with range add | O(n log n) | O(n log n) | O(n) |
| 4. Tree over the coins | O(n log n) | O(n log n) | O(n) |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Recompute everything | A few lines; follows the rule directly | Far too slow for the limit | n up to a few thousand, or to test the others |
| 2. Blocks | No tree; easy to explain | The slowest that passes; a partial and a full case | When you do not remember segment trees |
| 3. Tree with range add | Works for any "add to a range, ask for min and max" | Pending adds, recursion | When whole ranges really change |
| 4. Tree over the coins | A point update and a short loop | The combine step must respect the order | The answer to give |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** the segment tree over the coins (Approach 4). It has no pending adds and no recursion, and the combine step is three lines.

**Is it optimal?** Reading n moves and printing n answers takes O(n), so that is a lower bound. I don't have a linear method to offer. At n = 200,000 the factor log n is about 18, and most of the running time goes into reading and printing.

**When another approach is better:** the blocks are a fair answer if the tree does not come back to you under pressure. They pass the limit and use the same rule.

**When to stop:** when the rule is proved and the update costs O(log n). The points are in the rule. Spend the time there.

## 7. Interview script: code it and test it

### What I say while coding

> "Leaf for coin c is at leaves + c - 1. The left child has the lower coin numbers, so I call the children light and heavy to keep the direction right."

> "For the minimum: either the heavy child's minimum, or the heavy child's sum plus the light child's minimum. The maximum is the same with max."

> "The answer reads the root: minimum at least 0 is '>', maximum at most 0 is '<', else '?'. After a move they can't both be 0, so the order of the two tests doesn't matter."

> "I collect the output in a StringBuilder. With 200,000 lines, printing each one separately would cost more than the tree."

### Testing out loud

**Normal case, Example 1:** `>`, `<`, `?`, as in the first dry run.

**n = 1:** `leaves` is 1, and the leaf is node 1, which is also the root. The loop does not run. Coin on the left: `min` 0, so `>`. On the right: `min` −1, `max` 0, so `<`.

**All coins on the right, n = 3:** every suffix sum is 0 or negative, so `<` three times.

**Pairs that cancel, Example 2:** the final sums are S(4) = 1, S(3) = 0, S(2) = 1, S(1) = 0. None is negative, so `>`. Zero counts as "not behind".

**Coin 1 decides:** Example 2 after the third move: 4 on the left, 1 and 3 on the right. S(1) = −1 and S(4) = 1, so `?`. With weights 5, 6, 7, 8 right wins 12 to 8. With 1, 2, 3, 10 left wins 10 to 4.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Understand | 3 min | "Certain" means for all weights; positive; no equality |
| Find the rule | 10 min | Suffix sums, with the argument for each of the three answers |
| Brute force | 3 min | O(n) per move, and which values one move changes |
| Data structure | 4 min | What a node stores and how two nodes combine |
| Code | 8 min | About 30 lines |
| Test | 4 min | Example 1, n = 1, the coin 1 case |

**Where the time should go:** the rule. A fast program with the rule "more coins" or "heaviest coin" is wrong.

**If you are stuck on the rule:** use two extreme weight choices. All coins nearly equal: the side with more coins wins. One coin and everything above it huge: the side with more of *those* wins. Trying this for every coin gives the suffix sums.

**If you are stuck on the data structure:** present the O(n²) version, say what a move changes, and offer blocks.

## 9. Interviewer challenges

### About the rule

#### Why is it enough to look at suffix sums? There are infinitely many weights.

**What they are testing:** whether you can turn "for all weights" into a finite check.

**How to reason:** find variables that are independent of each other. Weights are not, since they are ordered. The steps between them are.

**What I say:** "I replace the weights by their steps. Each step can be any positive number, independent of the others, and any choice of steps gives valid weights. The difference between the stacks is the sum of step times suffix sum. If all factors are at least 0, it can't be negative. If two factors have different signs, I can make either one dominate."

**Nuance:** this uses that weights are positive, through S(1). If coin 1 could weigh less than nothing, g1 could be negative, and any S(1) other than 0 would make the result uncertain.

#### Can you explain the same rule with pairs of coins?

**What they are testing:** a second, more visual argument.

**How to reason:** give each right coin a heavier partner on the left.

**What I say:** "Left is certain exactly when each right coin can be paired with its own heavier left coin. Going down from the heaviest coin, left must never be behind in the count. It's the same condition as in a bracket sequence, where no closing bracket comes too early."

**Nuance:** the pairing shows that `>` is safe. For `?` you still need the example weights, because "I found no pairing" is not yet a proof that right can win.

### About the tree

#### Why does the combine step add `sum[heavy]` to the light child's values?

**What they are testing:** whether the tree is understood or memorised.

**How to reason:** take a suffix that starts in the light half and say which coins it contains.

**What I say:** "A suffix goes up to the heaviest coin. If it starts in the light half, it contains the entire heavy half. The light child only knows the part inside its own range, so the heavy sum has to be added."

**Nuance:** exchanging the children computes prefix sums, from the lightest coin. That is a different question: for Example 1 it answers `>` after all three moves.

#### Is a Fenwick tree enough?

**What they are testing:** whether you know what each structure can do.

**How to reason:** a Fenwick tree gives sums. The question here is about the minimum over all suffix sums.

**What I say:** "A Fenwick tree gives me a single suffix sum in log n, but I need the minimum and maximum over all of them after each move. That needs a structure that combines ranges, so a segment tree."

**Nuance:** the output needs only signs, not the values. Still, a single sum does not tell whether any of the others is negative.

## 10. Follow-up questions the interviewer might ask

**"Coins can also be taken off or change sides."**
Set the leaf to 0 or to the opposite sign and update the path. The same O(log n). This works because each node depends only on the current coins.

**"Also give weights that prove a question mark."**
Find a coin a with S(a) > 0 and a coin b with S(b) < 0 by going down the tree, which takes O(log n). To make left win, use step a = n² + 1 and 1 for all other steps. The others can pull back by less than n · n in total, because each suffix sum lies between −n and n. The same with b makes right win.

**"What if some weights may be equal?"**
The steps after the first may then be 0. If all of them are 0, only S(1) · g1 is left of the difference. So left is certainly heavier only if S(1) > 0 and no suffix sum is negative.

**"Answer only once, at the end."**
One pass from the heaviest coin down: O(n) time, no tree.

**"There are three stacks. Which one is certainly the heaviest?"**
Compare the pairs: stack A is certainly heavier than B if the suffix sums of A minus B are never negative. Three trees, one per pair, give O(log n) per move.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Comparing the number of coins.** In Example 1, left has two coins and right has one at the end, but the answer is `?`, not `>`.
- **Comparing only the heaviest coins.** In the same position the heaviest coin is on the right, but the answer is not `<` either.
- **Trying some random weights.** Finding both outcomes proves `?`. Finding only one outcome proves nothing.

### Implementation mistakes

> [!MISTAKE] Summing from the light end
> With prefix sums instead of suffix sums, Example 1 gives `>`, `>`, `>` instead of `>`, `<`, `?`. For Example 2 it gives `<` four times.

> [!MISTAKE] Printing after every move with `System.out.println`
> The logic is right, but 200,000 separate writes can take longer than the whole tree work. Collect the answers in a `StringBuilder`.

- **Updating S(c) to S(n) instead of S(1) to S(c).** Coin c counts for every start at or below c.
- **Forgetting the node's own add in Approach 3.** After the children are combined, `add[node]` has to be added again. Otherwise earlier changes of the whole range disappear.
- **Exchanging the two symbols.** `>` means the left stack is heavier. Stack 1 is left.

## 12. Pattern recognition

**The pattern:** turn "certain for all values" into a condition on signs, then keep the minimum and maximum of all suffix sums under point updates.

**Signals in the problem statement:**

- Only the order of the values is known, not the values.
- "If we can be sure": the answer must hold for every possible choice.
- One small change per step, and a question about the whole after each one.

**Related problems in this list:**

- [[nc-valid-parentheses|Valid Parentheses]]: "never behind while scanning" is the balance condition for brackets.
- [[cses-static-range-sum-queries|Static Range Sum Queries]]: sums over ranges when nothing changes.
- [[cses-sliding-window-mex|Sliding Window Mex]]: another question about a changing set, answered from the root of a structure.
- [[nc-boats-to-save-people|Boats to Save People]]: pairing heavy with light, with known weights.

**Takeaway:** when values are unknown but ordered, write them as sums of independent positive steps. The signs of the coefficients then decide everything.

## 13. 60-second revision card

**Key insight:** left is certainly heavier exactly when, for every coin c, left has at least as many coins with number ≥ c as right.

**Invariant:** each tree node knows the sum of its coins and the smallest and largest suffix sum of its range, with 0 included.

**Complexity:** O(log n) per move, O(n log n) in total, O(n) space.

**Code skeleton:**

```java title="Stack Weights, compact version"
import java.io.*;
import java.util.StringTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        int n = Integer.parseInt(in.readLine().trim()), leaves = Integer.highestOneBit(n) * 2;
        int[] sum = new int[2 * leaves], min = new int[2 * leaves], max = new int[2 * leaves];
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < n; i++) {
            StringTokenizer st = new StringTokenizer(in.readLine());
            int v = leaves + Integer.parseInt(st.nextToken());               // coin c is leaf c
            sum[v] = st.nextToken().equals("1") ? 1 : -1;
            min[v] = Math.min(0, sum[v]);
            max[v] = Math.max(0, sum[v]);
            for (v /= 2; v >= 1; v /= 2) {
                int light = 2 * v, heavy = light + 1;
                sum[v] = sum[light] + sum[heavy];
                min[v] = Math.min(min[heavy], sum[heavy] + min[light]);      // suffix sums
                max[v] = Math.max(max[heavy], sum[heavy] + max[light]);
            }
            out.append(min[1] >= 0 ? '>' : max[1] <= 0 ? '<' : '?').append('\n');
        }
        System.out.print(out);
    }
}
```

**Main traps:**

- Suffix sums from the heavy end, not prefix sums.
- Zero is fine for both sides: test `min >= 0`, not `min > 0`.
- More coins or the heaviest coin alone does not decide.
- Collect the output before printing.

**What to say in one breath:** "The difference is a sum of positive steps, each multiplied by a suffix sum of plus and minus ones. No negative suffix sum means left, no positive one means right, both signs mean unknown. A segment tree keeps the smallest and largest suffix sum, and each coin costs log n."
