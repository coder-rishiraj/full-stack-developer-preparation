---
problemId: nc-stone-game-ii
title: Stone Game II
source: neetcode
sourceUrl: https://leetcode.com/problems/stone-game-ii/
difficulty: medium
patterns: [2d-dp, game-theory, memoization, prefix-sum]
relatedLessons: [a11-2d-dp, a11-memoization, a11-tabulation, a10-local-vs-global, a1-recursion]
companies: []
timeToSolve: 35
---

## 1. Problem restatement

There is a row of piles of stones, and `piles[i]` is the number of stones in pile i. Alice and Bob take turns, and Alice starts. All piles are taken from the front of the row. There is a number M that both players share. At the beginning, M is 1. In a turn, a player takes the first X piles that are left, where X can be any number from 1 to 2M. After the turn, M becomes the larger one of M and X. The game ends when all piles are taken. Both players want as many stones as possible and play as well as possible. Return the number of stones that Alice gets.

**Example 1** (from LeetCode)

- Input: `piles = [2,7,9,4,4]`
- Output: `10`
- Why: Alice takes one pile, the 2. M stays 1, so Bob can take one or two piles. The best for Bob is two, 7 + 9, and now M is 2. Alice takes the last two piles. That is 2 + 4 + 4 = 10. If Alice starts with two piles, M is 2 at once, and Bob takes all three remaining piles. Then Alice has only 2 + 7 = 9.

**Example 2** (from LeetCode)

- Input: `piles = [1,2,3,4,5,100]`
- Output: `104`
- Why: Alice wants the 100 at the end and must not let Bob come near it with a large M. Alice takes only the 1. If Bob takes the 2, Alice takes only the 3. Now three piles are left and Bob may take at most two, so the last pile goes to Alice. Bob gets at most 2 + 4 + 5 = 11 of the 115 stones.

**What the problem statement guarantees**

- 1 ≤ `piles.length` ≤ 100.
- 1 ≤ `piles[i]` ≤ 10^4.

## 2. Practice first: try it before reading on

If you have not solved this yet, stop here and try. The rules are short, but the number M makes the game harder to think about than it looks.

**How to practise**

1. Set a timer for 35 minutes and talk out loud.
2. Play `[2,7,9,4,4]` on paper. Write down M after each turn.
3. Stop the game in the middle. What must a new player know to continue as well as possible? Write down everything that is needed, and cross out what is not.
4. Say a first solution. How much work is it for 30 piles?
5. Write a solution for 100 piles, and check it with both examples.

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> Taking many piles gives stones now. But it also changes what the other player may do next. So the number of stones in this turn is not enough to compare two moves.

> [!HINT] Hint 2: the kind of tool you need
> A moment of the game is described by two numbers: the first pile that is left, and M. For each such pair, find the most stones that the player to move can still get. The two players share what is left, so one number is enough for both.

> [!HINT] Hint 3: almost the whole plan
> Prepare the number of stones from each pile to the end. If a player may take everything that is left, that is the best move. Otherwise try each X. The player gets all remaining stones except those that the other player then gets from the new pair. So look for the X after which the other player gets least. Store the result for each pair, or fill a table from the last pile to the first one.

**Check yourself before revealing the walkthrough**

- [ ] `[2,7,9,4,4]` gives 10
- [ ] `[1,2,3,4,5,100]` gives 104
- [ ] One or two piles: Alice takes everything
- [ ] 100 piles finish at once
- [ ] I can explain why the position in the row alone is not enough

## 3. Interview script: understand the problem (≈5 min)

**Me:** Let me say the rules back. In my turn I take the first X piles, all stones in them. X is at least 1 and at most 2M. Then M becomes the larger one of M and X. Is M shared, or does each player have their own?

**Interviewer:** Shared. One M for the game.

**Me:** So if I take many piles, I also give the other player more freedom. And M never gets smaller?

**Interviewer:** Right, it never shrinks.

**Me:** Suppose 2M is larger than the number of piles left. Then X is limited by the piles that exist?

**Interviewer:** Yes. The player can take all of them.

**Me:** Let me play the example and write M down.

```text
piles   2    7    9    4    4            M = 1, X may be 1 or 2

plan A: Alice takes 1 pile
        2 |  7    9    4    4            M = 1    Alice 2
        2 |  7    9 |  4    4            M = 2    Bob 16
        2 |  7    9 |  4    4 |          M = 2    Alice 2 + 8 = 10

plan B: Alice takes 2 piles
        2    7 |  9    4    4            M = 2    Alice 9
        2    7 |  9    4    4 |          M = 3    Bob 17
```

**Me:** In plan B, Alice has more stones after the first turn, 9 against 2. But M is 2 then, so Bob may take up to four piles, and takes everything. So "take as many as possible" is wrong here.

**Interviewer:** And in plan A, could Bob do better with one pile?

**Me:** If Bob takes only the 7, then M is still 1, and Alice takes 9 + 4. Bob would get 7 + 4 = 11 in total. With two piles Bob gets 16. So two is right.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| 1 ≤ n ≤ 100 | A few hundred thousand steps are no problem at all. Trying all games is not possible. |
| 1 ≤ `piles[i]` ≤ 10^4 | The total is at most 10^6, so `int` is enough. Every pile has at least one stone. |
| 1 ≤ X ≤ 2M, and M = max(M, X) | The future depends on M, so M is part of the description of a moment. |
| M starts with 1 | The first turn takes one or two piles. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| M is shared and never shrinks | One number M is enough, whoever is to move. |
| X is limited by the piles that are left | If 2M is at least that number, the player can end the game. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| Both players want many stones, not only a win | The result is a number of stones. What one gets, the other one doesn't get, so this is the same as "leave little for the other one". |
| The input array should stay unchanged | I could turn it into running totals, but nobody allowed it. |

### Edge cases I will keep in mind

- One pile: `[1]`. Alice takes it.
- Two piles: `[3,8]`. Alice takes both, since X may be 2.
- Three piles: `[5,1,9]`. The first number of piles that Alice can't take at once.
- All the value is at the end: `[1,2,3,4,5,100]`.
- The largest input: 100 piles with 10,000 stones each, answer 500,000.

## 4. Think out loud: from first idea to best solution

> "I can follow all games with a recursion. A moment of the game is described by the first remaining pile i and by M. Whose turn it is does not matter, if I always ask for the stones of the player to move. The two players share what is left, so the other player's best result is what I don't get. There are few pairs (i, M), so I store them. Then I look at which pairs can happen at all, and fill only those in a table."

Two ideas come from other pages. A **state** is what I must know to ask a smaller question; see [[cses-dice-combinations|Dice Combinations]]. And in a game for two players, the other player's best result is my worst one; see [[cses-removal-game|Removal Game]]. There I store the difference of the two scores. Here I store the stones themselves, because they are what is asked for. Section 9 compares both choices.

### Approach 1: Follow both players through every game (too slow)

#### What I say out loud

> "alice(i, M, aliceMoves) is the number of stones that Alice still gets, when pile i is the first one left. If Alice is to move, I try each X and take the largest result. If Bob is to move, Alice gets nothing in this turn, and Bob picks the X that leaves least for Alice."

#### Intuition

This is the whole decision tree for `[2,7,9,4,4]`, except for the last moves at the bottom.

```mermaid title="Stones that Alice still gets, for 2 7 9 4 4"
flowchart TD
    A["Alice: i 0, M 1, gets 10"] -->|"X = 1, +2"| B["Bob: i 1, M 1, Alice gets 8"]
    A -->|"X = 2, +9"| C["Bob: i 2, M 2, Alice gets 0"]
    B -->|"X = 1"| D["Alice: i 2, M 1, gets 13"]
    B -->|"X = 2"| E["Alice: i 3, M 2, gets 8"]
    C -->|"X = 1"| F["Alice: i 3, M 2 again, gets 8"]
    C -->|"X = 2"| G["Alice: i 4, M 2, gets 4"]
    C -->|"X = 3"| H["nothing left, 0"]
```

At a Bob box, the smallest number below it goes up. At an Alice box, it is the largest sum of the arrow and the box. Notice that the box "i 3, M 2" appears twice. The piles before it were shared in a different way, but the rest of the game is the same.

#### Algorithm

1. If no pile is left, return 0.
2. For each X from 1 to 2M, as long as the piles exist: keep a running sum of the taken stones, and ask for the rest with the start i + X and the new M.
3. If Alice is to move, return the largest value of taken stones plus rest.
4. If Bob is to move, return the smallest rest.

#### Why it is correct

- **All games are covered:** every allowed X is tried in every turn.
- **Bob's choice:** Alice and Bob share the remaining stones. So Bob gets most when Alice gets least.
- **It ends:** X is at least 1, so i grows in each call.

#### Dry run

`[2,7,9,4,4]`. The calls of the first two levels, from the lowest one up.

| Call | X = 1 | X = 2 | X = 3 | Result | Calls for it |
|---|---|---|---|---|---|
| Bob, i = 1, M = 1 | 13 | 8 | | smallest: 8 | 12 |
| Bob, i = 2, M = 2 | 8 | 4 | 0 | smallest: 0 | 8 |
| Alice, i = 0, M = 1 | 2 + 8 = 10 | 9 + 0 = 9 | | largest: 10 | 21 |

It returns `10`.

#### Java code

```java title="Approach 1: follow both players through every game (only for small rows)"
class Solution {
    public int stoneGameII(int[] piles) {
        return alice(piles, 0, 1, true);
    }

    /** The stones that Alice still gets when the piles i, i + 1, ... are left. */
    private static int alice(int[] piles, int i, int m, boolean aliceMoves) {
        int n = piles.length;
        if (i == n) return 0;
        int best = aliceMoves ? 0 : Integer.MAX_VALUE;
        int taken = 0;
        for (int x = 1; x <= 2 * m && i + x <= n; x++) {
            taken += piles[i + x - 1];
            int rest = alice(piles, i + x, Math.max(m, x), !aliceMoves);
            best = aliceMoves ? Math.max(best, taken + rest) : Math.min(best, rest);
        }
        return best;
    }
}
```

#### Time complexity

**Exponential in n.** The number of calls does not depend on the sizes of the piles. I counted 474 calls for 10 piles, 394,261 for 20 and 378,639,199 for 30. Ten more piles make it about 960 times as many. So 100 piles are out of reach.

#### Space complexity

**O(n)** for the call stack: each call has at least one pile less, so at most n + 1 calls are open.

#### The bridge to the next approach

> "What is repeated? The box 'i 3, M 2'. The answer depends on i, M and whose turn it is. But the last one is not really needed: a player who stands at (3, 2) has the same moves, whether it's Alice or Bob. If I ask for the stones of **the player to move**, one number per pair (i, M) is enough. And i and M are at most 100."

### Approach 2: Remember the stones for each pair (i, M)

#### What I say out loud

> "stones(i, M) is the most that the player to move can still collect. `left[i]` is the number of stones from pile i to the end. After I take X piles, the other player gets stones(i + X, max(M, X)). Everything else is mine: what I took now and what I collect later. So my result is left[i] minus the other player's result, and I look for the X that makes that result smallest."

#### Intuition

This picture shows the state (1, 1) in the example. 24 stones are left. The player to move does not have to add up single turns.

```text
piles from i = 1:    7    9    4    4       left[1] = 24,  M = 1

X = 1:  other player is at (2, 1) and gets 13     I get 24 - 13 = 11
X = 2:  other player is at (3, 2) and gets  8     I get 24 -  8 = 16

stones(1, 1) = 24 - min(13, 8) = 16
```

Notice that the 7 and the 9 do not appear in the calculation. They are inside the 24. That is why sums from each pile to the end are useful. They are called **suffix sums**, the mirror image of prefix sums.

There is also a shortcut. If 2M is at least the number of piles left, the player takes them all. More is not possible.

Storing the results of a recursion is called [[a11-memoization|memoization]]. As "not known yet" I can use 0, because every player to move gets at least one pile, and a pile has at least one stone.

#### Algorithm

1. Compute `left[i]` from the end.
2. `stones(i, M)`: if i + 2M ≥ n, return `left[i]`.
3. If the value for (i, M) is stored, return it.
4. Find the smallest `stones(i + X, max(M, X))` over X = 1 … 2M.
5. Store and return `left[i]` minus this number.

#### Why it is correct

- **The state is complete:** the possible moves depend only on i and M. Who has how many stones already does not change the moves, it only adds a constant.
- **The subtraction:** after the move, all remaining stones, and those taken now, belong to one of the two players in the end. The other player is to move and gets the best possible from the new state. The rest is for the player who moved now.
- **Taking all is best if allowed:** nobody can get more than `left[i]`.

#### Dry run

`[2,7,9,4,4]` with `left` = 26, 24, 17, 8, 4. The values are stored in this order.

| Order | (i, M) | X = 1 | X = 2 | Stored |
|---|---|---|---|---|
| 1 | (2, 1) | 17 − stones(3, 1) = 17 − 8 = 9 | 17 − stones(4, 2) = 17 − 4 = 13 | 13 |
| 2 | (1, 1) | 24 − stones(2, 1) = 24 − 13 = 11 | 24 − stones(3, 2) = 24 − 8 = 16 | 16 |
| 3 | (0, 1) | 26 − stones(1, 1) = 26 − 16 = 10 | 26 − stones(2, 2) = 26 − 17 = 9 | 10 |

The four other calls, (3, 1), (4, 2), (3, 2) and (2, 2), return at once, because the player can take everything. There are 7 calls instead of 21. It returns `10`.

#### Java code

```java title="Approach 2: remember the stones for each pair (i, M)"
class Solution {
    public int stoneGameII(int[] piles) {
        int n = piles.length;
        int[] left = new int[n + 1];                        // left[i] = stones in piles i, i + 1, ...
        for (int i = n - 1; i >= 0; i--) left[i] = left[i + 1] + piles[i];
        return stones(0, 1, left, new int[n][n / 2 + 1]);
    }

    /** The most stones that the player to move can still get. memo is 0 while unknown. */
    private static int stones(int i, int m, int[] left, int[][] memo) {
        int n = left.length - 1;
        if (i + 2 * m >= n) return left[i];                 // take everything
        if (memo[i][m] != 0) return memo[i][m];
        int other = Integer.MAX_VALUE;                      // what the other player gets afterwards
        for (int x = 1; x <= 2 * m; x++) {
            other = Math.min(other, stones(i + x, Math.max(m, x), left, memo));
        }
        memo[i][m] = left[i] - other;
        return memo[i][m];
    }
}
```

#### Time complexity

**O(n³).** There are at most n values of i and fewer than n / 2 values of M with i + 2M < n. Each pair has a loop of at most 2M < n steps, once. That is an upper limit, and the real number is much smaller. For 100 piles I counted 1,211 stored pairs and 20,885 calls.

#### Space complexity

**O(n²)** for the table, 100 · 51 numbers, and O(n) for the call stack. I measured at most 99 open calls for 100 piles.

#### The bridge to the next approach

> "This is already a good solution. Two questions are left. Only 1,211 of 5,100 places are used, so which pairs can really happen? And can I fill them in a fixed order, without recursion? Each pair asks only for larger i. So I can go from the last pile to the first one. For the order that's enough. Now I need a limit for M."

### Approach 3: Fill the pairs from the last pile to the first (recommended)

#### What I say out loud

> "To reach a large M, somebody must have taken many piles, and before that somebody must have taken half as many. So a large M can't happen near the front. The exact rule is i ≥ 2M − 2, so M is at most i / 2 + 1. I fill the table with i going down, and for each i only these values of M."

#### Intuition

How fast can M grow? The fastest way is to take 2M piles in each turn.

```text
turn           M before     X     M after    first pile left (i)
1                 1         2        2         2       2 * 2 - 2 = 2
2                 2         4        4         6       2 * 4 - 2 = 6
3                 4         8        8        14       2 * 8 - 2 = 14
```

Notice that i is exactly 2M − 2 after each of these turns. Any slower way needs even more piles for the same M.

So for the example, the table has the shape of a staircase:

```text
             M = 1    M = 2    M = 3      left[i]
i = 0         10                             26
i = 1         16                             24
i = 2         13       17*                   17
i = 3          8*       8*                    8
i = 4          4*       4*       4*           4        * = take everything

(0, 1) reads (1, 1) = 16 for X = 1 and (2, 2) = 17 for X = 2:   26 - 16 = 10
```

Notice that X = 1 goes one row down in the same column, and X = 2 goes two rows down and one column to the right. Filling a table in a fixed order is called [[a11-tabulation|tabulation]].

#### Algorithm

1. For i from n − 1 down to 0: add `piles[i]` to the number of stones left.
2. For M from 1 to i / 2 + 1: if i + 2M ≥ n, the entry is the number of stones left.
3. Otherwise find the smallest entry (i + X, max(M, X)) over X = 1 … 2M. The entry is the stones left minus this number.
4. Return the entry (0, 1).

#### Why it is correct

**Only pairs with i ≥ 2M − 2 can happen.** At the start it is 0 ≥ 2 · 1 − 2. Suppose it is true before a turn. If X ≤ M, then M stays and i grows, so it is still true. If X > M, the new M is X, and the new i is i + X. We have X ≤ 2M, so i ≥ 2M − 2 ≥ X − 2. Therefore i + X ≥ 2X − 2, which is the claim for the new pair. This also shows that every entry the loop reads is inside the staircase.

**Invariant:** when the loop arrives at row i, all rows below are final. Each move goes to a larger i, so everything that is read is final.

The rule for one entry is the one from Approach 2.

**The 30-second version to say to the interviewer:**

> "A moment of the game is the first remaining pile i and the number M. I store the most stones that the player to move can still get. If 2M covers the rest, they take everything. Otherwise they get all stones that are left minus what the other player gets from the next state, and they choose the X that makes this smallest. Every move goes to a larger i, so I fill the table from the back. M can be at most i / 2 + 1. For 100 piles that's about 22,000 steps."

#### Dry run

`[2,7,9,4,4]`, all entries in the order of the loops.

| i | Stones left | M | Calculation | Entry |
|---|---|---|---|---|
| 4 | 4 | 1, 2, 3 | take everything | 4, 4, 4 |
| 3 | 8 | 1, 2 | take everything, 3 + 2 ≥ 5 | 8, 8 |
| 2 | 17 | 1 | X = 1: entry (3, 1) = 8; X = 2: entry (4, 2) = 4; 17 − 4 | 13 |
| 2 | 17 | 2 | take everything, 2 + 4 ≥ 5 | 17 |
| 1 | 24 | 1 | X = 1: entry (2, 1) = 13; X = 2: entry (3, 2) = 8; 24 − 8 | 16 |
| 0 | 26 | 1 | X = 1: entry (1, 1) = 16; X = 2: entry (2, 2) = 17; 26 − 16 | 10 |

It returns `10`.

#### Java code

```java title="Approach 3: fill the pairs from the last pile to the first (recommended)"
class Solution {
    public int stoneGameII(int[] piles) {
        int n = piles.length;
        int[][] stones = new int[n][n / 2 + 2];             // stones[i][m] for the player to move
        int left = 0;                                       // stones in piles i, i + 1, ...
        for (int i = n - 1; i >= 0; i--) {
            left += piles[i];
            for (int m = 1; m <= i / 2 + 1; m++) {          // a larger m cannot happen at pile i
                if (i + 2 * m >= n) {
                    stones[i][m] = left;                    // take everything
                    continue;
                }
                int other = Integer.MAX_VALUE;              // what the other player gets afterwards
                for (int x = 1; x <= 2 * m; x++) {
                    other = Math.min(other, stones[i + x][Math.max(m, x)]);
                }
                stones[i][m] = left - other;
            }
        }
        return stones[0][1];
    }
}
```

#### Time complexity

**O(n³)**: at most n · (n / 2 + 1) entries with at most n steps each. The conditions make the real number small. For 100 piles, 1,250 entries need the inner loop, and it makes 22,100 steps in total. For 1,000 piles I counted 20,958,500 steps, about n³ / 48.

#### Space complexity

**O(n²)** for the table: 100 · 52 numbers, about 20 kB. The array `left` is not needed any more, because i goes down one by one.

#### The bridge to the alternative

> "For 100 piles there's nothing left to gain. But the inner loop always looks for the smallest number in a range. When I go to the next entry, this range moves only a little. For thousands of piles I could keep the minimum of a moving range instead of searching again."

### Alternative: Keep the minimum of two moving ranges (O(n²), for thousands of piles)

#### What I say out loud

> "The choices fall into two groups. With X up to M, M stays, so I read the column M in the next M rows. With X from M to 2M, I read the entries (i + X, X), which lie on a diagonal. Both are ranges that only move in one direction. So I use the technique of the sliding window minimum."

#### Intuition

```text
entry (i, M)

group 1, X = 1 .. M:      column M, rows i + 1 .. i + M
                          next i is smaller by 1: the range moves up a row

group 2, X = M .. 2M:     diagonal (i + X, X) for X = M .. 2M
                          next M is larger by 1: X = M + 1 .. 2M + 2
```

Notice that X = M is in both groups. That does no harm for a minimum. For a moving range, a **monotonic queue** gives the minimum: throw away every older value that is not smaller than the new one, and remove the first one when it leaves the range. The page [[cses-sliding-window-minimum|Sliding Window Minimum]] explains this structure.

#### Algorithm

1. Keep one queue of row numbers for each M, and one new queue of X values for each i.
2. For the entry (i, M): put row i + 1 into the queue of M, and remove a row larger than i + M from its front.
3. If i + 2M ≥ n, the player takes everything.
4. Otherwise put all X up to 2M into the queue of i, and remove X smaller than M from its front.
5. The other player gets the smaller one of the two front values.

#### Why it is correct

The two groups together contain exactly the choices X = 1 … 2M. A value that leaves a queue early is followed by a newer value that is not larger and stays in the range longer. So it can never be the only minimum again. For group 1, i goes down by one in each round, so exactly one new row comes in for every M that is still possible. For group 2, both borders grow with M.

#### Dry run

`[2,7,9,4,4]`. Only the entries that are not "take everything":

| (i, M) | Group 1, column M | Group 2, diagonal | Smallest | Entry |
|---|---|---|---|---|
| (2, 1) | row 3: 8 | X = 1: 8, X = 2: 4 | 4 | 17 − 4 = 13 |
| (1, 1) | row 2: 13 | X = 1: 13, X = 2: 8 | 8 | 24 − 8 = 16 |
| (0, 1) | row 1: 16 | X = 1: 16, X = 2: 17 | 16 | 26 − 16 = 10 |

It returns `10`. With M = 1 the ranges are too short to save anything. The gain comes with large M.

#### Java code

```java title="Alternative: keep the minimum of two moving ranges"
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;

class Solution {
    public int stoneGameII(int[] piles) {
        int n = piles.length;
        int[][] stones = new int[n + 1][n / 2 + 2];         // row n stays 0: nothing left
        List<ArrayDeque<Integer>> column = new ArrayList<>();
        for (int m = 0; m <= n / 2 + 1; m++) column.add(new ArrayDeque<>());
        int left = 0;
        for (int i = n - 1; i >= 0; i--) {
            left += piles[i];
            ArrayDeque<Integer> diagonal = new ArrayDeque<>();
            int next = 1;                                   // the next x for the diagonal
            for (int m = 1; m <= i / 2 + 1; m++) {
                ArrayDeque<Integer> rows = column.get(m);   // rows i + 1 .. i + m of column m
                while (!rows.isEmpty() && stones[rows.peekLast()][m] >= stones[i + 1][m]) rows.pollLast();
                rows.addLast(i + 1);
                if (rows.peekFirst() > i + m) rows.pollFirst();
                if (i + 2 * m >= n) {
                    stones[i][m] = left;
                    continue;
                }
                for (; next <= 2 * m; next++) {             // entries (i + x, x) for x = m .. 2m
                    int value = stones[i + next][next];
                    while (!diagonal.isEmpty()
                            && stones[i + diagonal.peekLast()][diagonal.peekLast()] >= value) {
                        diagonal.pollLast();
                    }
                    diagonal.addLast(next);
                }
                while (diagonal.peekFirst() < m) diagonal.pollFirst();
                int x = diagonal.peekFirst();
                stones[i][m] = left - Math.min(stones[rows.peekFirst()][m], stones[i + x][x]);
            }
        }
        return stones[0][1];
    }
}
```

#### Time complexity

**O(n²).** For each entry, one row number is added to a queue. For each i, each X is added at most once. Everything that is added is removed at most once. For 2,000 piles I counted about 3.2 million additions and removals at the back of the queues, against 167 million steps of the inner loop in Approach 3.

#### Space complexity

**O(n²)** for the table and for the queues.

## 5. Comparison table

n = the number of piles. No approach depends on chance.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Follow both players | exponential in n | exponential in n | O(n) call stack |
| 2. Remember each pair (i, M) | O(n³) | O(n³) | O(n²), calls up to n deep |
| 3. Fill the pairs from the back | O(n³), about n³ / 48 steps | O(n³) | O(n²) |
| Alternative: two moving ranges | O(n²) | O(n²) | O(n²) |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Follow both players | Follows the rules word by word | Hopeless from about 30 piles | To explain the game |
| 2. Remember each pair | Short, and it visits only pairs that can happen | Recursion | If you think in recursions; it is as good as Approach 3 here |
| 3. Fill from the back | No recursion; the limit for M is proved | Needs the argument about M, or a larger table | The answer in an interview |
| Alternative: two moving ranges | Much faster for thousands of piles | Long, easy to get wrong | Only if n is far larger than 100 |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 2 or Approach 3. For 100 piles they do nearly the same work: 1,211 pairs against 1,250. I recommend Approach 3, because there is no recursion to defend and the order is easy to see. If you find the recursion easier, write Approach 2. Nobody will complain.

**If the limit for M does not come to you:** use M up to n and write `Math.min(n, Math.max(m, x))` for the column. For 100 piles that makes 83,300 steps instead of 22,100, which is still nothing.

**Is it optimal?** No. The alternative needs O(n²). For 100 piles both finish at once, so the shorter code is the better one.

**Where to stop:** after Approach 3. Mention in one sentence that the inner loop is a minimum over moving ranges.

## 7. Interview script: code it and test it

### What I say while coding

> "`stones[i][m]` is for the player to move, not for Alice. At (0, 1) the player to move is Alice, so that's my answer."

> "I go from the last pile to the first one, and `left` grows by one pile each time."

> "If i + 2m reaches the end, the player takes everything. This check also protects the inner loop: when it runs, i + x is always smaller than n."

> "In the inner loop I look for the smallest result of the other player. The new M is the larger one of m and x."

> "Then the entry is `left` minus that number."

### Testing out loud

**Example 1 (normal case), `[2,7,9,4,4]`:** the table above. It returns `10`. Correct.

**All the value at the end, `[1,2,3,4,5,100]`:** here are the entries with a calculation.

| (i, M) | Stones left | X = 1: other gets | X = 2: other gets | Entry |
|---|---|---|---|---|
| (3, 1) | 109 | 105 | 100 | 9 |
| (2, 1) | 112 | 9 | 105 | 103 |
| (1, 1) | 114 | 103 | 109 | 11 |
| (0, 1) | 115 | 11 | 112 | 104 |

It returns `104`. The game: Alice takes the 1. If Bob takes one pile, the 2, Alice also takes one, the 3. Now Bob is at pile 3 with M = 1: three piles are left, and only two can be taken. Whatever Bob does, Alice gets the 100. If Bob starts with two piles, 2 + 3, then M is 2 and Alice takes all three remaining piles. So Bob gets at most 11.

**One pile, `[1]`:** 0 + 2 ≥ 1, so take everything. It returns `1`. Correct.

**Two piles, `[3,8]`:** 0 + 2 ≥ 2. It returns `11`. Correct.

**Three piles, `[5,1,9]`:** at (0, 1) not everything can be taken. X = 1: the other player is at (1, 1) and gets 10. X = 2: the other player is at (2, 2) and gets 9. 15 − 9 = 6. It returns `6`. Correct: Alice takes 5 + 1 and leaves the 9.

**The largest input, 100 piles of 10,000:** it returns `500000`, half of all stones. The total of 10^6 fits into an `int`.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 5 min | M is shared, never shrinks, X is limited by the piles left |
| By hand | 5 min | `[2,7,9,4,4]` with M written down |
| Recursion | 6 min | State (i, M), stones of the player to move |
| Store results | 5 min | Suffix sums, "left minus the other player" |
| Code | 7 min | Approach 2 or 3 |
| Test | 6 min | Both examples, one, two and three piles |
| Challenges and follow-ups | 11 min | Greedy, limit for M, more piles |

**Where the time should go:** into the state. Say out loud why i alone is not enough, and why the scores so far are not needed.

**If you get stuck:**

1. If two players confuse you, write Approach 1 with a boolean for the turn. Then ask what the boolean is good for.
2. If you don't see the subtraction, write "stones left = mine + theirs" and solve it for mine.
3. If the table size worries you, make it n × (n + 1). It is small enough.

## 9. Interviewer challenges

### About the game

#### Why not take as many piles as possible in each turn?

**What they are testing:** whether you see the second effect of a move.

**How to reason:** what does a large X give to the other player?

**What I say:** "A large X gives me stones now, and M grows for both. In the first example, two piles give 9 stones, but then Bob may take four and takes everything. If Alice always takes as many as possible, and Bob plays well, Alice gets only 9 in the first example and 3 of 115 in the second one."

**Nuance:** there is one moment when "as many as possible" is right: when it ends the game.

#### Why do you need M in the state?

**What they are testing:** whether your state is complete.

**How to reason:** find two games that stand at the same pile with different futures.

**What I say:** "At pile 2 of the first example, M can be 1 or 2. With M = 1, the player can take two of the three remaining piles and gets 13. With M = 2, they can take all three and get 17. So the same i has two different answers. If I store results by i only, `[1,2,2,2,2,1,1]` gives 7 instead of 5."

**Nuance:** the reverse question is as important: what may be left out? Whose turn it is and the scores so far are not needed, because they don't change the possible moves.

### About the method

#### How large can M get, and why?

**What they are testing:** whether you can prove the limit of your table.

**How to reason:** M grows only if somebody takes that many piles.

**What I say:** "To get to M, somebody took M piles in one turn. Before that turn, the old M was at least half as large, and that also cost piles. Adding it up, at least 2M − 2 piles are gone. So at pile i, M is at most i / 2 + 1. And if 2M covers the rest, no calculation is needed. For 100 piles, only values up to 25 ever need the inner loop."

**Nuance:** without this proof you can use M up to n. The result is the same, only the table is larger.

#### Why do you store the stones and not the difference, as in other games?

**What they are testing:** whether you choose a definition or only repeat one.

**How to reason:** write down both rules and compare them.

**What I say:** "Both work. With the difference, the rule is: taken stones minus the other player's lead. At the end I would have to compute (total + lead) / 2. With the stones, the rule is: stones left minus the other player's stones. The second one gives the answer directly, and I don't have to add up the taken piles."

**Nuance:** if the question were only who wins, I would take the difference, as in [[nc-stone-game-iii|Stone Game III]].

## 10. Follow-up questions the interviewer might ask

**"Print Alice's moves."**
Store the best X for each pair next to its result. Then start at (0, 1) and follow the choices of both players. O(n²) more space, and at most n steps to print.

**"What if there are 5,000 piles?"**
About n³ / 48 = 2.6 · 10^9 steps are too slow at a rough 10^8 steps per second. The alternative with two moving ranges needs O(n²) time. The table then has about 12.5 million numbers, 50 MB.

**"Each player has their own M."**
Then the state needs both numbers: the pile i, the M of the player to move, and the M of the other one. After a move they change places. That is O(n³) states and O(n⁴) time as an upper limit. These limits are far too high in practice: for 100 piles I counted 18,803 states that need a calculation, with 245,858 steps together.

**"M starts with another value."**
Approach 2 needs only a different first call. In Approach 3, the limit i ≥ 2M − 2 is no longer right for this start. Use M up to n instead. Same O(n³) time.

**"The players may only take up to three piles, always."**
Then M disappears, and the state is only i. That is Stone Game III, with O(n) time.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Taking as many piles as possible.** `[1,2,3,4,5,100]` gives Alice 3 instead of 104 (verified, with a Bob who plays well).
- **Storing results by i only.** `[1,2,2,2,2,1,1]` returns `7` instead of `5` (verified with Approach 2). Both official examples still pass, so they do not show the mistake.
- **Believing that the other player is kind.** If you subtract the largest result of the other player instead of the smallest one, you choose your worst move. `[2,7,9,4,4]` returns `9` (verified).
- **Forgetting that M can stay the same.** A small X does not make M smaller.

### Implementation mistakes

> [!MISTAKE] Setting M to X
> The new M is `Math.max(m, x)`. With `x` alone, both official examples still give the right result. But `[1,3,2,1,3,1,3,3]` returns `9` instead of `10` (verified). The mistake shows only when somebody takes fewer piles than M, so it needs a longer row.

- **Not changing M at all.** `[2,7,9,4,4]` returns `13` (verified).
- **Leaving out the check for "take everything".** Then Approach 3 reads rows that do not exist and stops with an `ArrayIndexOutOfBoundsException` (verified).
- **Returning the wrong place.** The answer is at (0, 1), not at (0, 0). Column 0 is never filled.
- **Going from the first pile to the last one.** Every entry needs larger i, so i must go down.

## 12. Pattern recognition

**The pattern:** a two-player game in which things are taken from the front. The state is the position plus the part of the rules that can change. The value is the best result for the player to move.

**Signals in the problem statement:**

- Two players take turns, and both play optimally.
- Things are taken from one side only, so one index describes the rest.
- A number in the rules changes during the game. It belongs to the state.
- n is at most about 100, so three nested loops are fine.

**Related problems in this list:**

- [[cses-removal-game|Removal Game]]: from both ends, so the state is an interval.
- [[nc-stone-game|Stone Game]]: both ends, and only the winner is asked for.
- [[nc-stone-game-iii|Stone Game III]]: from the front, without M, with negative values.
- [[cses-sliding-window-minimum|Sliding Window Minimum]]: the tool behind the alternative.

**Takeaway:** ask what a new player must know to continue the game. That is the state, no more and no less.

## 13. 60-second revision card

**Key insight:** state (i, M). The player to move gets all stones left minus the best result of the other player in the next state. Choose the X that makes the latter smallest.

**Invariant:** when row i is filled, all rows with a larger i are final. At pile i, M is at most i / 2 + 1.

**Complexity:** O(n³) time, about 22,000 steps for 100 piles. O(n²) space.

**Code skeleton:**

```java fragment="public int stoneGameII(int[] piles)" title="Stone Game II, from the last pile to the first"
int n = piles.length, left = 0;
int[][] stones = new int[n][n / 2 + 2];
for (int i = n - 1; i >= 0; i--) {
    left += piles[i];
    for (int m = 1; m <= i / 2 + 1; m++) {
        int other = i + 2 * m >= n ? 0 : Integer.MAX_VALUE;
        for (int x = 1; i + 2 * m < n && x <= 2 * m; x++) {
            other = Math.min(other, stones[i + x][Math.max(m, x)]);
        }
        stones[i][m] = left - other;
    }
}
return stones[0][1];
```

**Main traps:**

- M is part of the state.
- The new M is max(M, X), not X.
- Take the smallest result of the other player.
- If 2M covers the rest, take everything.
- The answer is at (0, 1).

**What to say in one breath:** "The game is described by the first remaining pile and M. For each pair I store the most stones that the player to move can get. That's everything left minus what the other player gets next, and I try all X from 1 to 2M to make this small. If 2M reaches the end, I take everything. I fill the pairs from the last pile to the first one, and the answer is at pile 0 with M equal to 1."
