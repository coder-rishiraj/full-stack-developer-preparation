---
problemId: nc-burst-balloons
title: Burst Balloons
source: neetcode
sourceUrl: https://leetcode.com/problems/burst-balloons/
difficulty: hard
patterns: [2d-dp, partition-dp, memoization, dp]
relatedLessons: [a11-partition-dp, a11-2d-dp, a11-memoization, a11-tabulation, a11-bitmask-dp, a10-local-vs-global]
companies: []
timeToSolve: 45
---

## 1. Problem restatement

You have a row of balloons, and each one has a number on it. You burst them one after the other until none is left. When you burst a balloon, you get coins: its number times the number on its left neighbour times the number on its right neighbour. Neighbours are the balloons that are next to it **at that moment**, so the burst ones no longer count. If there is no balloon on one side, use the number 1 for that side. Return the largest total number of coins you can get.

**Example 1** (the first LeetCode example)

- Input: `nums = [3, 1, 5, 8]`
- Output: `167`
- Why: burst the 1 first (3 · 1 · 5 = 15), then the 5 (3 · 5 · 8 = 120), then the 3 (1 · 3 · 8 = 24), and at last the 8 (1 · 8 · 1 = 8). The sum is 167.

**Example 2** (the second LeetCode example)

- Input: `nums = [1, 5]`
- Output: `10`
- Why: burst the 1 first (1 · 1 · 5 = 5), then the 5 (1 · 5 · 1 = 5). The other order gives only 5 + 1 = 6.

**What the problem statement guarantees**

- n is the length of `nums`, and 1 ≤ n ≤ 300.
- 0 ≤ nums[i] ≤ 100.

## 2. Practice first: try it before reading on

If you have not solved this yet, stop here and try. The final code is about ten lines long. The hard part is one change of view, and you will remember it better if you have looked for it yourself.

**How to practise**

1. Set a timer for 45 minutes and talk out loud.
2. Play Example 1 on paper with two different orders, and write down the coins for each step.
3. Say a first solution that is slow but surely right. Estimate its work for 10 and for 300 balloons.
4. Try to split the row into two smaller questions. Check with numbers whether one side can influence the other.
5. Write a solution that can handle 300 balloons.

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> Burst the 5 in `[3, 1, 5, 8]` first. What does the 1 earn later? You can't tell, because it depends on whether the 8 is still there. Is there another balloon in the story, not the first one, whose neighbours you do know for sure?

> [!HINT] Hint 2: the kind of tool you need
> Think about the balloon that bursts last. When it goes, everything else is gone. Until then, it stands between its left side and its right side. Use this to describe smaller questions by two borders that stay, and store the answer for each pair of borders.

> [!HINT] Hint 3: almost the whole plan
> Put a 1 at both ends of the row. For two positions l and r, let the entry be the most coins for bursting everything strictly between them while l and r stay. Try each k in between as the last one: add the entries for (l, k) and (k, r), and the product of the three numbers at l, k and r. Fill the entries from close borders to distant ones.

**Check yourself before revealing the walkthrough**

- [ ] `[3, 1, 5, 8]` gives 167 and `[1, 5]` gives 10
- [ ] `[7]` gives 7 and `[0]` gives 0
- [ ] `[4, 0, 4]` gives 20
- [ ] 300 balloons with the number 100 give 298010100, without a long wait
- [ ] I can explain why the two sides of the last balloon do not influence each other

## 3. Interview script: understand the problem (≈5 min)

**Me:** I burst all balloons and collect coins. Let me check the word "neighbour". If I burst the 1 in 3, 1, 5, are the 3 and the 5 neighbours afterwards?

**Interviewer:** Yes. The row closes up.

**Me:** So the coins for a balloon depend on what was burst before. That makes the order important. And at the end of the row I multiply by 1?

**Interviewer:** Yes, as if a balloon with a 1 were there. But you can't burst that one.

**Me:** Then a single balloon with a 7 earns 1 · 7 · 1 = 7. Can a number be 0?

**Interviewer:** Yes.

**Me:** A zero earns nothing. Worse, it also makes its neighbours earn nothing while it's there. So I'd like to get rid of zeros early. Must I burst all balloons, or may I stop?

**Interviewer:** All of them. It wouldn't matter, though. Why?

**Me:** Because no number is negative, so one more balloon never costs anything. Good. Let me play the example with a simple rule first: always burst the smallest number.

```text
always the smallest number              the best order

[3  1  5  8]   burst 1:  3*1*5 =  15    [3  1  5  8]   burst 1:  3*1*5 =  15
[3  5  8]      burst 3:  1*3*5 =  15    [3  5  8]      burst 5:  3*5*8 = 120
[5  8]         burst 5:  1*5*8 =  40    [3  8]         burst 3:  1*3*8 =  24
[8]            burst 8:  1*8*1 =   8    [8]            burst 8:  1*8*1 =   8
                                  78                                     167
```

**Me:** 78 against 167. The rule fails, because it burst the 3 while the 3 could still have been a factor for the 5.

**Interviewer:** And always the balloon with the most coins at the moment?

**Me:** That would start with the 5, for 40 coins. The rest is then worth at most 56, so the total is at most 96. It fails too. I don't trust a simple rule here. I need to compare orders.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| 1 ≤ n ≤ 300 | There are n! orders, which is far too many. But there are only about n²/2 = 45,000 pairs of positions, and even n³ = 2.7 · 10^7 is fine. |
| 0 ≤ nums[i] ≤ 100 | One balloon earns at most 100³ = 10^6 coins. 300 balloons earn at most 3 · 10^8, which fits in an `int`. |
| A missing neighbour counts as 1 | I can add a 1 at both ends and then need no special cases. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| The row closes up after a burst | Neighbours change over time. This is the whole difficulty. |
| The outer 1s are never burst | They are borders, not balloons. |
| All balloons are burst | The smallest question is "no balloons left", with 0 coins. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| I return only the number, not the order | The signature returns an `int`. The order is a possible follow-up. |
| I leave `nums` unchanged | The statement does not ask for it, but it is good manners. I copy the numbers anyway to add the borders. |

### Edge cases I will keep in mind

- One balloon: `[7]`, answer 7.
- One zero: `[0]`, answer 0.
- Only zeros: `[0, 0, 0]`, answer 0. A stored 0 is then a real answer.
- A zero between two numbers: `[4, 0, 4]`, answer 20.
- All equal: `[1, 1, 1, 1]`, answer 4.
- The largest answer: 300 times the number 100, answer 298,010,100.

## 4. Think out loud: from first idea to best solution

> "First I try every order. That's right, but it's n factorial. Then I notice that different orders lead to the same remaining balloons, so I can store one answer per set. Still 2 to the n. To get further, I need smaller questions that are described by a few numbers. Splitting at the first balloon doesn't work, because the two sides become neighbours. Splitting at the last balloon does work. That gives one question per pair of borders."

The words "state" and "memoization" are explained on the page [[cses-dice-combinations|Dice Combinations]]. In short: a **state** is what I need to know to answer a smaller question, and each state should be solved only once. The search for the right state is the topic of this page.

### Approach 1: Try every order (too slow)

#### What I say out loud

> "I take the row as a list. I try each balloon as the next one: collect its coins, remove it, solve the shorter list in the same way, and put it back. The best of these totals is the answer."

#### Intuition

This is the first decision for Example 1. Each arrow is the balloon that bursts first.

```mermaid title="The first decision for [3, 1, 5, 8]"
flowchart TD
    A["[3, 1, 5, 8]: best 167"] -->|"burst 3: 3 coins"| B["[1, 5, 8]: 56"]
    A -->|"burst 1: 15 coins"| C["[3, 5, 8]: 152"]
    A -->|"burst 5: 40 coins"| D["[3, 1, 8]: 56"]
    A -->|"burst 8: 40 coins"| E["[3, 1, 5]: 35"]
    B -->|"burst 1"| F["[5, 8]: 48"]
    C -->|"burst 3"| G["[5, 8]: 48, again"]
```

Notice two things. The best first step earns only 15 coins, less than two of the others: what counts is the row it leaves behind. And `[5, 8]` appears below two different branches, because "3, then 1" and "1, then 3" leave the same balloons.

#### Algorithm

1. If the list is empty, the answer is 0.
2. For each position i: find the left and the right neighbour in the list, or 1 at the end.
3. Remove balloon i. Its total is left · number · right plus the answer for the shorter list.
4. Put it back at the same position, so that the next choice starts from the same row.
5. Return the largest total.

#### Why it is correct

Each order of bursting has a first balloon, and the loop tries all of them. The recursive call then tries all orders of the rest. So every order is played once, with the real neighbours at each moment. The largest total of all orders is the answer by definition.

#### Dry run

The input `[3, 1, 5, 8]`. The table shows the loop of the first call.

| Burst first | Coins now | List for the next call | Its answer | Total | `best` |
|---|---|---|---|---|---|
| 3 | 1 · 3 · 1 = 3 | `[1, 5, 8]` | 56 | 59 | 59 |
| 1 | 3 · 1 · 5 = 15 | `[3, 5, 8]` | 152 | 167 | 167 |
| 5 | 1 · 5 · 8 = 40 | `[3, 1, 8]` | 56 | 96 | 167 |
| 8 | 5 · 8 · 1 = 40 | `[3, 1, 5]` | 35 | 75 | 167 |

After each row the balloon is put back, and the list is `[3, 1, 5, 8]` again. The method returns `167` after 65 calls.

#### Java code

```java title="Approach 1: try every order (only for small rows)"
import java.util.ArrayList;
import java.util.List;

class Solution {
    public int maxCoins(int[] nums) {
        List<Integer> row = new ArrayList<>();
        for (int x : nums) row.add(x);
        return burstAny(row);
    }

    /** The most coins for the balloons that are still there. */
    static int burstAny(List<Integer> row) {
        int best = 0;                                       // no balloon left: no coins
        for (int i = 0; i < row.size(); i++) {
            int left = i == 0 ? 1 : row.get(i - 1);
            int right = i == row.size() - 1 ? 1 : row.get(i + 1);
            int mid = row.remove(i);                        // burst balloon i now
            best = Math.max(best, left * mid * right + burstAny(row));
            row.add(i, mid);                                // put it back for the next choice
        }
        return best;
    }
}
```

#### Time complexity

**At least n! calls.** With n balloons there are n · (n − 1) · … · 1 = n! orders, and each one ends in its own call with an empty list. I counted 65 calls for n = 4, 109,601 for n = 8 and 9,864,101 for n = 10. For n = 15 the same formula gives 3.6 · 10^12 calls, about ten hours at a rough 10^8 calls per second. The limit is 300. Removing and inserting in an `ArrayList` adds up to n steps per call.

#### Space complexity

**O(n)**: one list that is changed and restored, and n + 1 open calls.

#### The bridge to the next approach

> "In the picture, the row [5, 8] was solved twice. What the rest can earn doesn't depend on the order in which the others went away. It depends only on which balloons are still there. So I store one answer per set of remaining balloons."

### Approach 2: Remember each set of balloons (too slow)

#### What I say out loud

> "The state is the set of balloons that are left. I write it as a number: bit i is 1 if balloon i is still there. This number is an index into an array of answers. To find a neighbour, I walk over the bits until I meet one that is set."

#### Intuition

This is **[[a11-memoization|memoization]]** with a **[[a11-bitmask-dp|bitmask]]**, a whole number whose bits stand for the members of a set.

```text
balloon          i =   3    2    1    0
number                 8    5    1    3
alive = 1101 (13)      1    1    0    1      8, 5 and 3 are left

right neighbour of balloon 0:   i = 1 has bit 0, skip it
                                i = 2 has bit 1, stop: the number is 5
```

Notice that the picture shows the bits from right to left, as in a written number. Balloon 0 is the last bit.

#### Algorithm

1. Make an array `memo` with 2^n places, filled with −1 for "not known". Zero can't be the sign, because 0 is a possible answer.
2. `bySet(alive)`: if the set is empty, return 0. If the answer is stored, return it.
3. For each balloon in the set, look for the nearest living balloon on both sides, or use 1.
4. Its total is the product plus the answer for the set without it. Store and return the largest total.

#### Why it is correct

It is the calculation of Approach 1, and a stored value is read instead of being worked out again. That is allowed if the answer depends on the state alone. It does: the remaining balloons and their order in the row determine all future neighbours. How many coins I have so far does not change what is still possible.

#### Dry run

The input `[3, 1, 5, 8]`. These are the stored answers, grouped by the number of balloons.

| Balloons left | Answers |
|---|---|
| 1 | `[3]` 3, `[1]` 1, `[5]` 5, `[8]` 8 |
| 2 | `[3, 1]` 6, `[3, 5]` 20, `[1, 5]` 10, `[3, 8]` 32, `[1, 8]` 16, `[5, 8]` 48 |
| 3 | `[3, 1, 5]` 35, `[3, 1, 8]` 56, `[3, 5, 8]` 152, `[1, 5, 8]` 56 |
| 4 | max(3 + 56, 15 + 152, 40 + 56, 40 + 35) = **167** |

There are 15 non-empty sets and 33 calls instead of 65. The method returns `167`.

#### Java code

```java title="Approach 2: remember each set of balloons (only for small rows)"
import java.util.Arrays;

class Solution {
    public int maxCoins(int[] nums) {
        int[] memo = new int[1 << nums.length];             // one place per set of balloons
        Arrays.fill(memo, -1);
        return bySet(nums, (1 << nums.length) - 1, memo);
    }

    /** The most coins for the balloons whose bit is set in "alive". */
    static int bySet(int[] nums, int alive, int[] memo) {
        if (alive == 0) return 0;
        if (memo[alive] >= 0) return memo[alive];           // asked before
        int best = 0;
        for (int i = 0; i < nums.length; i++) {
            if ((alive >> i & 1) == 0) continue;            // already burst
            int left = 1, right = 1;
            for (int j = i - 1; j >= 0; j--) {
                if ((alive >> j & 1) == 1) { left = nums[j]; break; }
            }
            for (int j = i + 1; j < nums.length; j++) {
                if ((alive >> j & 1) == 1) { right = nums[j]; break; }
            }
            best = Math.max(best, left * nums[i] * right + bySet(nums, alive ^ (1 << i), memo));
        }
        memo[alive] = best;
        return best;
    }
}
```

#### Time complexity

**O(2^n · n²).** There are 2^n sets. For each one, the loop runs over n balloons, and each search for neighbours takes up to n steps. For n = 20 that is about 4 · 10^8 steps at most. For n = 300 there are about 2 · 10^90 sets. The shift `1 << n` in the code already stops being right at n = 31.

#### Space complexity

**O(2^n)** for the array: 4 MB for n = 20, and 4 GB for n = 30. The call stack is n + 1 deep.

#### The bridge to the next approach

> "Storing helps, but there are too many states. I want states with only two numbers, for example 'the part from l to r'. So I ask: which event splits the row into two parts that I can solve alone? If I take the first balloon that bursts, its left and right side become neighbours. Then the coins on the left depend on what happens on the right. So the parts are not independent. What about the last balloon? It stays in the middle until both sides are gone."

### Approach 3: Choose the last balloon, and remember each pair of borders

#### What I say out loud

> "I turn the time around. Instead of 'which balloon bursts first', I ask 'which one bursts last'. Between two borders l and r that stay, suppose k is the last one. Then everything between l and k was burst while l and k were there. The same holds for k and r. At the end, k is alone between l and r, so it earns v[l] · v[k] · v[r]."

#### Intuition

First look at why the first balloon is a bad place to split. Take `[3, 1, 5, 8]` and burst the 5.

```text
split at the FIRST balloon            [3  1]  (5)  [8]

afterwards the 1 and the 8 are neighbours:
    1 bursts while the 8 is there:    3 * 1 * 8 = 24
    1 bursts after the 8 is gone:     3 * 1 * 1 =  3
the left part needs to know what the right part has done

split at the LAST balloon             [3  1]   5   [8]

the 5 stands between the parts until both are empty:
    1 bursts:   3 * 1 * 5   or   1 * 1 * 5      the 8 is never a factor
    8 bursts:   5 * 8 * 1                       the 1 is never a factor
```

Notice what the last balloon does: it is a wall. On the left side, the right border is always the 5. Nothing that happens behind the wall can be seen.

So a smaller question has two borders that stay. I write a 1 at both ends of the row, so that the whole row is such a question too:

```text
position      0    1    2    3    4    5
v             1    3    1    5    8    1
              l                        r      everything between 0 and 5
```

This is a **partition**, or **interval**, problem: see the lesson on [[a11-partition-dp|partition DP]]. The page [[cses-removal-game|Removal Game]] teaches tables over intervals from the beginning. In that problem, one element is taken from an end. Here the interval is split in the middle.

#### Algorithm

1. Copy the numbers into `v` with a 1 on both sides.
2. `between(l, r)` is the most coins for all balloons strictly between l and r. If nothing is between them, it is 0.
3. If the answer is stored, return it.
4. For each k between l and r: `between(l, k)` + `between(k, r)` + v[l] · v[k] · v[r]. Store and return the largest.
5. The answer is `between(0, n + 1)`.

#### Why it is correct

Fix two borders l and r, and look at any order for the balloons between them. One of them, k, bursts last.

- **The coins of k are fixed.** When k goes, all others between l and r are gone. Its neighbours are l and r.
- **The parts do not influence each other.** While a balloon between l and k bursts, both l and k are still there. So its neighbours are between l and k, or they are l and k themselves. No balloon to the right of k can be a factor. The same is true for the other side.
- **So the sum splits.** The total of this order is: coins of the left part, played in its own order, plus coins of the right part, plus the product for k. It is largest if both parts are played in the best way.
- **Every such combination can be played.** Burst the left part in its best order, then the right part, then k.
- **Nothing is missing,** because each order has a last balloon, and all k are tried.

#### Dry run

The input `[3, 1, 5, 8]`, so v = 1, 3, 1, 5, 8, 1. The table lists the pairs in the order in which their answers are stored.

| Order | l, r | Balloons between | Best last k | Answer |
|---|---|---|---|---|
| 1 | 3, 5 | 8 | 4 | 5 · 8 · 1 = 40 |
| 2 | 2, 4 | 5 | 3 | 1 · 5 · 8 = 40 |
| 3 | 2, 5 | 5, 8 | 4 | 40 + 0 + 8 = 48 |
| 4 | 1, 3 | 1 | 2 | 3 · 1 · 5 = 15 |
| 5 | 1, 4 | 1, 5 | 3 | 15 + 0 + 120 = 135 |
| 6 | 1, 5 | 1, 5, 8 | 4 | 135 + 0 + 24 = 159 |
| 7 | 0, 2 | 3 | 1 | 1 · 3 · 1 = 3 |
| 8 | 0, 3 | 3, 1 | 1 | 0 + 15 + 15 = 30 |
| 9 | 0, 4 | 3, 1, 5 | 1 | 0 + 135 + 24 = 159 |
| 10 | 0, 5 | 3, 1, 5, 8 | 4 | 159 + 0 + 8 = **167** |

There are 41 calls, and 10 pairs are worked out.

#### Java code

```java title="Approach 3: choose the last balloon, and remember each pair of borders"
import java.util.Arrays;

class Solution {
    public int maxCoins(int[] nums) {
        int n = nums.length;
        int[] v = new int[n + 2];                           // v[0] and v[n + 1] are the borders
        v[0] = 1;
        v[n + 1] = 1;
        for (int i = 0; i < n; i++) v[i + 1] = nums[i];
        int[][] memo = new int[n + 2][n + 2];
        for (int[] line : memo) Arrays.fill(line, -1);
        return between(v, 0, n + 1, memo);
    }

    /** The most coins for all balloons strictly between l and r, while l and r stay. */
    static int between(int[] v, int l, int r, int[][] memo) {
        if (l + 1 == r) return 0;                           // nothing in between
        if (memo[l][r] >= 0) return memo[l][r];             // asked before
        int best = 0;
        for (int k = l + 1; k < r; k++) {                   // k = the balloon that bursts last
            int coins = between(v, l, k, memo) + between(v, k, r, memo) + v[l] * v[k] * v[r];
            best = Math.max(best, coins);
        }
        memo[l][r] = best;
        return best;
    }
}
```

#### Time complexity

**O(n³).** There are (n + 1) · n / 2 pairs with at least one balloon between them, and for each the loop runs over at most n balloons, once. For n = 300 I counted 45,150 pairs and 9,090,201 calls. Most calls return at once with a stored value.

The memory is needed here too. Without `memo` the same recursion makes 3^n calls: 81 for n = 4 and 14,348,907 for n = 15 (counted).

#### Space complexity

**O(n²)** for `memo`: 302 · 302 `int` values, about 365 kB. The call stack is at most n + 1 deep, 301 calls for the largest input. That is no problem.

#### The bridge to the next approach

> "The time is fine now. I can still remove the recursion. The answer for (l, r) needs pairs whose borders are closer together. So if I go through the pairs by distance, small distances first, everything is ready when I read it."

### Approach 4: Fill the table from close borders to distant ones (recommended)

#### What I say out loud

> "`best[l][r]` is the most coins for everything strictly between l and r, while l and r stay. Borders next to each other have 0. I fill the table by the gap r − l, from 2 up to n + 1. For each pair I try every k in between as the last balloon. The answer is `best[0][n + 1]`."

#### Intuition

The table for Example 1. To fill the entry in the corner, I read pairs: one from the row l, one from the column r.

```text
best[l][r]     r = 0    1     2     3     4      5
      l = 0        .    0 a   3 b  30 c  159 d   ?        v: 1 3 1 5 8 1
      l = 1        .    .     0    15    135    159 a
      l = 2        .    .     .     0     40     48 b
      l = 3        .    .     .     .      0     40 c
      l = 4        .    .     .     .      .      0 d

a: k = 1 is last      0 + 159 + 1*3*1 = 162
b: k = 2 is last      3 +  48 + 1*1*1 =  52
c: k = 3 is last     30 +  40 + 1*5*1 =  75
d: k = 4 is last    159 +   0 + 1*8*1 = 167     the best one
```

Notice that the entries with the same letter share the position k: it is the right border of one part and the left border of the other. All of them are closer to the diagonal than the corner. So filling diagonal by diagonal works.

#### Algorithm

1. Copy the numbers into `v` with a 1 on both sides.
2. Make a table with n + 2 rows and columns, filled with 0.
3. For each gap from 2 to n + 1, and each l with r = l + gap inside the table: try all k with l < k < r, and keep the largest sum.
4. Return `best[0][n + 1]`.

#### Why it is correct

**Invariant:** when the outer loop starts with a gap, all entries with a smaller gap are final.

The entry (l, r) reads (l, k) and (k, r). Both k − l and r − k are smaller than r − l, so these entries are final. The rule is the one of Approach 3: some balloon is the last one between l and r, it earns v[l] · v[k] · v[r], and it separates the two parts until they are empty. The entries with gap 1 have no balloon inside, and 0 is right for them.

**The 30-second version to say to the interviewer:**

> "I look at the last balloon k between two borders l and r. When it bursts, only the borders are left, so it earns the product of the three numbers. Until then it separates the two sides, so the coins on the left never depend on the right. That makes them two independent smaller questions. I store one number per pair of borders and fill the table by growing distance. With 300 balloons that's about 4.5 million steps."

#### Dry run

The input `[3, 1, 5, 8]`. Each sum is written as left entry + right entry + product.

| Gap | l, r | k and its sum | `best[l][r]` |
|---|---|---|---|
| 2 | 0, 2 | k = 1: 0 + 0 + 3 | 3 |
| 2 | 1, 3 | k = 2: 0 + 0 + 15 | 15 |
| 2 | 2, 4 | k = 3: 0 + 0 + 40 | 40 |
| 2 | 3, 5 | k = 4: 0 + 0 + 40 | 40 |
| 3 | 0, 3 | k = 1: 0 + 15 + 15 = **30**, k = 2: 3 + 0 + 5 = 8 | 30 |
| 3 | 1, 4 | k = 2: 0 + 40 + 24 = 64, k = 3: 15 + 0 + 120 = **135** | 135 |
| 3 | 2, 5 | k = 3: 0 + 40 + 5 = 45, k = 4: 40 + 0 + 8 = **48** | 48 |
| 4 | 0, 4 | k = 1: 0 + 135 + 24 = **159**, k = 2: 3 + 40 + 8 = 51, k = 3: 30 + 0 + 40 = 70 | 159 |
| 4 | 1, 5 | k = 2: 0 + 48 + 3 = 51, k = 3: 15 + 40 + 15 = 70, k = 4: 135 + 0 + 24 = **159** | 159 |
| 5 | 0, 5 | k = 1: 162, k = 2: 52, k = 3: 75, k = 4: 159 + 0 + 8 = **167** | 167 |

The method returns `167`. To see the order of bursting, read the bold choices from the bottom: 8 is last between 0 and 5, then 3 is last between 0 and 4, then 5 is last between 1 and 4, and the 1 goes first. That is the order from Example 1.

#### Java code

```java title="Approach 4: fill the table from close borders to distant ones (recommended)"
class Solution {
    public int maxCoins(int[] nums) {
        int n = nums.length;
        int[] v = new int[n + 2];                           // v[0] and v[n + 1] are the borders
        v[0] = 1;
        v[n + 1] = 1;
        for (int i = 0; i < n; i++) v[i + 1] = nums[i];

        int[][] best = new int[n + 2][n + 2];               // best[l][r]: burst all strictly between
        for (int gap = 2; gap <= n + 1; gap++) {            // gap = r - l, small gaps first
            for (int l = 0; l + gap <= n + 1; l++) {
                int r = l + gap;
                for (int k = l + 1; k < r; k++) {           // k = the balloon that bursts last
                    int coins = best[l][k] + best[k][r] + v[l] * v[k] * v[r];
                    best[l][r] = Math.max(best[l][r], coins);
                }
            }
        }
        return best[0][n + 1];
    }
}
```

#### Time complexity

**O(n³).** The three loops choose three positions l < k < r out of n + 2. That is (n + 2) · (n + 1) · n / 6 steps, which is 4,545,100 for n = 300. Each step is a few reads, additions and multiplications. At a rough 10^8 simple steps per second, this takes a small part of a second.

#### Space complexity

**O(n²)**: 302 · 302 `int` values, about 365 kB. Only the half above the diagonal is used. Single rows can't be thrown away, because the entry (l, r) reads the whole row l and the whole column r.

## 5. Comparison table

n = the number of balloons. No approach depends on chance.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Try every order | at least n! | at least n! | O(n) |
| 2. Remember each set | O(2^n · n²) | O(2^n · n²) | O(2^n) |
| 3. Last balloon with memory | O(n³) | O(n³) | O(n²), calls up to n + 1 deep |
| 4. Fill the table | O(n³) | O(n³) | O(n²) |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Try every order | Follows the rules of the game directly | Hopeless from about 12 balloons | To explain the problem, and as a reference for tests |
| 2. Remember each set | Needs no new idea, only a store | Too much memory from about 30 balloons | If the coins depended on everything that is left, not only on two neighbours |
| 3. Last balloon with memory | The rule stands in the code as I say it | 9 million calls | If the order of filling is unclear to you |
| 4. Fill the table | Short, no recursion | The loop limits need care | The answer in an interview |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 4. Say the recursive rule first and explain the independence. Then write the loops. Approach 3 is an equally good answer if you are more comfortable with recursion.

**Is it optimal?** I don't know a proof that O(n³) is necessary, and I would say so. For 300 balloons it needs 4.5 million steps, so there is no reason to search for more.

**When another one is better in practice:** Approach 3 is easier to change when the rule gets special cases, because it finds the order of filling by itself.

**Where to stop:** after Approach 4. A small extra is to remove zeros at the start. Bursting a zero first earns 0 and never hurts, since it only separates numbers that could be factors for each other. It makes the row shorter but does not change the worst case.

## 7. Interview script: code it and test it

### What I say while coding

> "I add a 1 at each end, so the array has n + 2 places. Real balloons are at the positions 1 to n."

> "I write the meaning of the table as a comment: burst all balloons strictly between l and r. The borders are not included. This one word, 'strictly', decides all indices."

> "The outer loop is the gap. It starts at 2, because with gap 1 nothing is in between. It ends at n + 1, which is the whole row."

> "k is the last balloon between l and r. So the product is v[l] · v[k] · v[r], not the original neighbours of k."

> "k is a border for both parts. That's why I read `best[l][k]` and `best[k][r]`, without plus or minus 1."

> "An `int` is enough: at most 300 times one million."

### Testing out loud

**Example 1 (normal case), `[3, 1, 5, 8]`:** the table above. It returns `167`. Correct.

**Example 2, `[1, 5]`:** v = 1, 1, 5, 1. Gap 2: (0, 2) is 1 · 1 · 5 = 5, and (1, 3) is 1 · 5 · 1 = 5. Gap 3: k = 1 gives 0 + 5 + 1 = 6, and k = 2 gives 5 + 0 + 5 = 10. It returns `10`. Correct.

**One balloon, `[7]`:** v = 1, 7, 1. Only gap 2 exists, with k = 1: 1 · 7 · 1. It returns `7`. Correct.

**One zero, `[0]`:** the only product is 0. It returns `0`. Correct.

**Only zeros, `[0, 0, 0]`:** all products are 0, and all entries stay 0. It returns `0`. Correct. In Approach 3 a stored 0 is recognised, because "not known" is −1.

**A zero in the middle, `[4, 0, 4]`:** v = 1, 4, 0, 4, 1. The entries with gap 2 are 0, 0 and 0, because each of them has the zero as a factor. With gap 3, (0, 3) is 0 + 0 + 1 · 4 · 4 = 16 for k = 1, and (1, 4) is 16 for k = 3. At the end, k = 1 gives 0 + 16 + 4 = 20. It returns `20`. That's the order 0, 4, 4. Correct.

**All equal, `[1, 1, 1, 1]`:** every balloon earns 1 whenever it bursts. The table has gap − 1 in each entry. It returns `4`. Correct.

**The largest answer, 300 times 100:** it returns `298010100`. I can check this. Two bursts at the end have fewer than two real neighbours: the last one earns 100, the one before it 100 · 100 = 10,000. The other 298 can each earn 1,000,000, if I always burst one from the inside. Together that's 298,010,100. Correct.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 4 min | Neighbours change, borders count as 1, zeros |
| By hand | 5 min | Two orders for Example 1; the simple rules fail |
| Slow solutions | 6 min | n! orders, then 2^n sets |
| Find the split | 10 min | First balloon fails, last balloon works, and why |
| Code | 7 min | Borders, three loops |
| Test | 5 min | `[1, 5]`, `[7]`, `[4, 0, 4]` |
| Challenges and follow-ups | 8 min | Independence, order of filling, the order of bursting |

**Where the time should go:** into the search for the split. An interviewer learns more from "the first balloon doesn't work, because…" than from a table that appears from nowhere.

**If you get stuck:**

1. Say what you have: "I can solve it with one answer per set. I need fewer states."
2. Take the row `[3, 1, 5, 8]`, choose a split, and write down which numbers can become factors on the left side. If a number from the right side appears, the split is wrong.
3. Turn the question around: first and last, left and right, take and keep. Here "last" helps.
4. If the loops confuse you, write Approach 3. The recursion does not need an order of filling.

## 9. Interviewer challenges

### About the idea

#### Why can't you split at the first balloon?

**What they are testing:** whether you understand the independence or only remember the trick.

**How to reason:** burst one balloon in the middle and ask what the balloons beside the gap earn later.

**What I say:** "After the first burst, its two neighbours stand next to each other. In 3, 1, 5, 8 without the 5, the 1 earns 24 if the 8 is still there, and 3 if it's gone. So the best value of the left part isn't one number. It depends on the state of the right part. If I ignore this and let every balloon earn the product of its original neighbours, I get 98 for this row instead of 167."

**Nuance:** the first balloon is a correct choice for a recursion. Approach 1 uses it. It only doesn't produce two *independent* parts, so the state must contain everything that is left.

#### Is it allowed to add the best left part and the best right part? They happen at the same time.

**What they are testing:** whether you see that the order between the two parts does not matter.

**How to reason:** mix the steps of both parts in any way. Does the number of coins of a single step change?

**What I say:** "While k is there, a balloon on the left has only neighbours up to k, and a balloon on the right only from k on. So a step on one side gives the same coins, whatever the other side has done. I may play the left side completely, then the right side, then k. The sum is the same for every mixture."

**Nuance:** this also explains why the borders l and r must stay. If l could burst in between, the balloons beside it would get another neighbour.

### About the table

#### Can you fill it row by row from the top instead?

**What they are testing:** whether you derive the order from what is read.

**How to reason:** which rows does the entry (l, r) read?

**What I say:** "It reads the row l and also the rows k with k larger than l. So from top to bottom is wrong: those rows aren't filled yet, and for Example 1 the result is 63. From bottom to top works: l goes from n − 1 down to 0, and r from l + 2 up. Going by the gap works as well."

**Nuance:** the number of steps is the same in both correct orders. The one from bottom to top needs one variable less.

#### Can you make it faster than n³ by limiting k?

**What they are testing:** whether you check a well-known speed-up before you apply it.

**How to reason:** for some interval problems, the best split of (l, r) always lies between the best splits of (l, r − 1) and (l + 1, r). Then the loop over k gets much shorter. Does that hold here?

**What I say:** "I tested it with small random rows, and it fails. For 2, 8, 2, 1 and the borders l = 1 and r = 5, the best last balloon is at position 2. The limits from the smaller pairs would be 3 and 4. So this trick would miss the answer."

**Nuance:** the trick, often called Knuth's optimization, needs a cost that depends only on l and r. Here the cost also contains v[k].

## 10. Follow-up questions the interviewer might ask

**"Return the order in which to burst the balloons."**
Store the best k for each pair (l, r). Then write a method that handles (l, k), then (k, r), and then adds k to the list. The last balloon comes last. For Example 1 this gives the positions 2, 3, 1, 4, so the numbers 1, 5, 3, 8. Same time, O(n²) more space.

**"What is the smallest number of coins?"**
The parts are still independent, so I replace the maximum by a minimum and start each entry with a very large number. Example 1 gives 49. Same time and space.

**"What if numbers can be negative?"**
The rule stays right. But a best total can now be below 0, so `best[l][r]` must not start with 0. I start it with the first sum or with `Integer.MIN_VALUE`. And in Approach 3, −1 is no longer a safe sign for "not known". Removing zeros at the start is not allowed any more, because a zero can protect against a loss. O(n³) time.

**"Balloons are added at the right end, and you must know the answer after each one."**
All pairs of two real borders stay valid. A new balloon at position r needs the new column r, filled from l = r − 2 down to 0. And the column for the right border 1 must be computed again. Each column costs O(n²), so one new balloon costs O(n²) instead of O(n³).

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Trusting a simple rule.** Always bursting the smallest number gives `78` for Example 1, and always taking the most coins at the moment gives `96` (both verified). The answer is 167.
- **Splitting at the first balloon.** The two parts become neighbours. With the original neighbours for each product, the result is `98` (verified).
- **Thinking that O(n²) states mean O(n²) time.** Each entry has its own loop over k.
- **Not saying whether the borders are included.** Both versions are possible, "strictly between" and "from l to r". Mixing them gives wrong indices.

### Implementation mistakes

> [!MISTAKE] Reading past the last balloon
> With "strictly between", k is the border of both parts. If you write `best[l][k - 1]` and `best[k + 1][r]`, as in the version with included ends, balloons next to k are never burst. Example 1 then gives `41` (verified).

- **Filling row by row from the top.** `63` for Example 1 (verified). The rows below are still 0.
- **Using 0 for the borders.** Then the whole row's last balloon earns nothing, and Example 1 gives `135` (verified). The statement asks for 1.
- **Stopping the gap at n.** `best[0][n + 1]` is never filled, and the method returns `0` (verified).
- **Using 0 as "not known" in Approach 3.** The result stays right, but a row of zeros is worked out again and again: that is the version with 3^n calls.

## 12. Pattern recognition

**The pattern:** dynamic programming over **intervals**, where the split is the **last** action. The answer for an interval is the best over all split points of left part + right part + a price that depends on the two ends and the split.

**Signals in the problem statement:**

- An action changes who is next to whom.
- The order of the actions decides the result.
- n is only a few hundred, which leaves room for three nested loops.
- Splitting at the first action makes the parts depend on each other.

**Related problems in this list:**

- [[cses-removal-game|Removal Game]]: also a table over intervals, but elements leave only at the ends.
- [[cses-empty-string|Empty String]]: neighbours are removed and the string closes up; the split is the partner of the first character.
- [[cses-rectangle-cutting|Rectangle Cutting]]: the first cut already leaves independent parts, so no reversal is needed.
- [[nc-stone-game|Stone Game]]: two players and an interval.

**Takeaway:** if the first step makes the parts depend on each other, ask what the last step looks like.

## 13. 60-second revision card

**Key insight:** the balloon that bursts last between l and r earns v[l] · v[k] · v[r], and until then it separates the two sides completely.

**Invariant:** `best[l][r]` is the most coins for everything strictly between l and r while both stay. All smaller gaps are final before a gap starts.

**Complexity:** O(n³) time, 4,545,100 steps for n = 300. O(n²) space.

**Code skeleton:**

```java title="Burst Balloons with a table over pairs of borders" fragment="public int maxCoins(int[] nums)"
        int n = nums.length;
        int[] v = new int[n + 2];
        v[0] = 1;
        v[n + 1] = 1;
        System.arraycopy(nums, 0, v, 1, n);
        int[][] best = new int[n + 2][n + 2];
        for (int gap = 2; gap <= n + 1; gap++) {
            for (int l = 0, r = gap; r <= n + 1; l++, r++) {
                for (int k = l + 1; k < r; k++) {
                    best[l][r] = Math.max(best[l][r], best[l][k] + best[k][r] + v[l] * v[k] * v[r]);
                }
            }
        }
        return best[0][n + 1];
```

**Main traps:**

- k is the last balloon, not the first.
- The product uses the borders l and r, not the original neighbours of k.
- Borders are 1, and they are never burst.
- Read `best[l][k]` and `best[k][r]`, without plus or minus 1.
- Go up to the gap n + 1.

**What to say in one breath:** "I add a 1 at both ends. For two borders that stay, I choose the balloon k that bursts last between them. It earns the product of l, k and r, and it keeps the two sides apart until they're empty, so I add their two stored answers. I fill the table by growing distance, which is n cubed over six steps, about 4.5 million."
