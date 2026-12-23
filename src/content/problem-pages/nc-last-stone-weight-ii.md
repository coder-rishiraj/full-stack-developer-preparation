---
problemId: nc-last-stone-weight-ii
title: Last Stone Weight II
source: neetcode
sourceUrl: https://leetcode.com/problems/last-stone-weight-ii/
difficulty: medium
patterns: [2d-dp, knapsack, subset-sum, dynamic-programming]
relatedLessons: [a11-knapsack, a11-memoization, a11-tabulation, a9-subsets, a1-time-complexity]
companies: []
timeToSolve: 35
---

## 1. Problem restatement

You have some stones, and you know the weight of each one. In every turn you pick any two stones and smash them together. If they have the same weight, both are gone. If not, the lighter one is gone, and the heavier one keeps the difference of the two weights. You go on until at most one stone is left. Choose the pairs so that the last stone is as light as possible, and return its weight. If no stone is left, return 0.

**Example 1** (a LeetCode example)

- Input: `stones = [31, 26, 33, 21, 40]`
- Output: `5`
- Why: one good game is 33 with 31 (leaves 2), 26 with 2 (leaves 24), 40 with 24 (leaves 16), and 21 with 16 (leaves 5). No game does better.

**Example 2** (an extra example)

- Input: `stones = [7, 3, 4, 5]`
- Output: `1`
- Why: 7 with 4 leaves 3, this 3 with the other 3 leaves nothing. Then only the 5 is left. That's 5. A better game: 7 with 5 leaves 2, 4 with 2 leaves 2, 3 with 2 leaves 1.

**What the problem statement guarantees**

- There are 1 to 30 stones.
- Each weight is between 1 and 100.

## 2. Practice first: try it before reading on

If you have not solved this yet, stop here and try. The code of the solution is short. Finding out what the question really asks is the hard part.

**How to practise**

1. Set a timer for 35 minutes and talk out loud.
2. Play Example 2 on paper in three different ways. Which last stones do you get?
3. Take one of your games. Write the last weight as a calculation with the original weights, such as 7 − 5 − … What do you notice?
4. Try the rule "always smash the two heaviest stones" on Example 1.
5. Write a solution, and test it with one stone, with two equal stones, and with `[10, 1, 1]`.

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> Write the weight of the last stone with the original weights only. Every original weight appears exactly once, with a plus or a minus in front of it.

> [!HINT] Hint 2: the kind of tool you need
> The plus signs and minus signs split the stones into two groups. The last stone is the difference of the two group weights. So split the stones into two groups that weigh as nearly the same as possible. Which group weights are possible at all?

> [!HINT] Hint 3: almost the whole plan
> Let `total` be the weight of all stones. The lighter group weighs at most `total / 2`. Keep an array of true and false for the weights 0 to `total / 2`, with 0 true at the start. For each stone, go downwards and mark w if w − stone is marked. The answer is `total` minus twice the largest marked weight.

**Check yourself before revealing the walkthrough**

- [ ] `[31, 26, 33, 21, 40]` gives 5, not 9
- [ ] `[5]` gives 5, and `[3, 3]` gives 0
- [ ] `[10, 1, 1]` gives 8
- [ ] I can explain why a good split into two groups can really be played as a game

## 3. Interview script: understand the problem (≈4 min)

**Me:** In each turn I choose two stones freely? In a similar problem, one must take the two heaviest.

**Interviewer:** Here you choose freely. And you want the last stone to be as light as possible.

**Me:** Must I play until the end? Or may I stop when I like?

**Interviewer:** You play until at most one stone is left.

**Me:** Then with a single stone at the start, there's no turn, and the answer is its weight.

**Interviewer:** Right.

**Me:** I first try the rule that comes to mind: always the two heaviest. With 31, 26, 33, 21, 40 that is 40 with 33, leaves 7. Then 31 with 26, leaves 5. Then 21 with 7, leaves 14. Then 14 with 5, leaves 9. But the example says 5. So this rule is not good enough.

**Interviewer:** What else can you try?

**Me:** I want to see what a game does with the original weights. I take 7, 3, 4, 5 and write each result as a calculation.

```text
turn 1:  7 and 5   leaves 2 = 7 - 5
turn 2:  4 and 2   leaves 2 = 4 - (7 - 5)      = 4 - 7 + 5
turn 3:  3 and 2   leaves 1 = 3 - (4 - 7 + 5)  = 3 - 4 + 7 - 5

last stone:        1 = (3 + 7) - (4 + 5) = 10 - 9
```

**Me:** So the last stone is the difference between two groups of the original stones: 3 and 7 against 4 and 5. Every stone is in one of the groups. I think the whole question is about splitting the stones into two groups. But I have to check whether this works in both directions.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| 1 to 30 stones | 2^30 splits are about a billion. That's too slow, but not by an enormous factor. |
| Weights from 1 to 100 | All stones together weigh at most 3,000. A group weight can be an array index. |
| Return 0 if no stone is left | The difference 0 needs no special case. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| Any two stones may be chosen | The answer is a minimum over all games. |
| I play until at most one stone is left | I can't stop early with several light stones. |
| Only the weight is wanted, not the game | I may use a different way of thinking, as long as the number is right. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| I may read the array without changing it | My solution doesn't sort or change it. |

### Edge cases I will keep in mind

- One stone: `[5]`.
- Two equal stones: `[3, 3]`, nothing is left.
- One stone heavier than all others together: `[10, 1, 1]`.
- An odd total weight: the answer can't be 0.
- The largest input: 30 stones of weight 100.

## 4. Think out loud: from first idea to best solution

> "I could play every possible game, but there are far too many. By hand I saw that a game gives each stone a plus or a minus. If the smallest result of all sign choices is also the best game, I can forget the games. That needs a proof in both directions. Then I have a question about two groups: which weights can one group have? And that's a small table."

### Approach 1: Play every game (too slow)

#### What I say out loud

> "I take the statement literally. For each pair of stones, I smash them, and solve the rest in the same way. I return the smallest last weight."

#### Intuition

For the stones 7, 3, 4, 5 there are six possible first turns. The picture shows each one with the stones that remain, and the best result that is still possible after it.

```mermaid title="The six first turns for 7, 3, 4, 5"
flowchart TD
    S["7, 3, 4, 5"] -->|7 and 3| A["4, 5, 4: best 3"]
    S -->|7 and 4| B["3, 5, 3: best 1"]
    S -->|7 and 5| C["3, 4, 2: best 1"]
    S -->|3 and 4| D["7, 5, 1: best 1"]
    S -->|3 and 5| E["7, 4, 2: best 1"]
    S -->|4 and 5| F["7, 3, 1: best 3"]
```

Notice that some first turns already spoil the game, such as 7 with 3. The number of games is large, but the number of different results is tiny. All games together end with only three different weights: 1, 3 and 5.

#### Algorithm

1. With no stone, return 0. With one stone, return its weight.
2. For each pair: make a copy of the list without these two stones. If the weights differ, add the difference.
3. Solve the copy. Return the smallest result over all pairs.

#### Why it is correct

It is the statement, written as a program. Each legal turn is tried in each situation, and nothing else is.

#### Dry run

`[7, 3, 4, 5]`. The table shows all turns after the first turn "7 and 5", which leaves 3, 4 and 2.

| Second turn | Stones after it | Third turn leaves |
|---|---|---|
| 3 and 4 | 2, 1 | 1 |
| 3 and 2 | 4, 1 | 3 |
| 4 and 2 | 3, 2 | 1 |

So the best after "7 and 5" is 1. All six first turns give 3, 1, 1, 1, 1, 3, and the answer is `1`. In total there are 18 games: 8 of them end with 1, 6 with 3 and 4 with 5.

#### Java code

```java title="Approach 1: play every game (only for small n)"
import java.util.ArrayList;
import java.util.List;

class Solution {
    public int lastStoneWeightII(int[] stones) {
        List<Integer> all = new ArrayList<>();
        for (int s : stones) all.add(s);
        return play(all);
    }

    /** The smallest weight that can be left if I continue with these stones. */
    private static int play(List<Integer> stones) {
        if (stones.isEmpty()) return 0;
        if (stones.size() == 1) return stones.get(0);
        int best = Integer.MAX_VALUE;
        for (int i = 0; i < stones.size(); i++) {
            for (int j = i + 1; j < stones.size(); j++) {   // smash stones i and j
                List<Integer> next = new ArrayList<>(stones);
                next.remove(j);                             // j first: it is behind i
                next.remove(i);
                int rest = Math.abs(stones.get(i) - stones.get(j));
                if (rest > 0) next.add(rest);
                best = Math.min(best, play(next));
            }
        }
        return best;
    }
}
```

#### Time complexity

**More than exponential.** With k stones there are k(k − 1)/2 pairs, and usually one stone fewer after each turn. So there are up to n! · (n − 1)! / 2^(n − 1) games. Each turn copies a list of at most n stones, so the time is O(n) for each game. I counted 2,700 games for 6 stones, 56,700 for 7 and 1,587,600 for 8. For 30 stones it is hopeless.

#### Space complexity

**O(n²)**: at most n calls are open, each with its own list of at most n stones.

#### The bridge to the next approach

> "18 games, but only 3 different results. The order of the turns must be mostly unimportant. In my calculation by hand, only the signs mattered: 3 + 7 − 4 − 5. So I look at sign choices instead of games. There are 2^n of them. But first I have to prove that this gives the same answer."

### Approach 2: Give each stone a sign (too slow for 30 stones)

#### What I say out loud

> "Every game gives each original stone a plus or a minus, and the last weight is the sum. So no game can be better than the best choice of signs. In the other direction, I must show that the best choice of signs can be played. Then the two minimums are equal, and I can search through the signs."

#### Intuition

Smashing x and y, with x ≤ y, leaves y − x. If x and y are calculations themselves, then all signs inside x flip. No stone is lost and no stone is used twice. So the last stone is always "plus group minus minus group".

The other direction needs a plan for playing. Take a split into two groups and **always smash one stone from each group**. What is left belongs to the group of the heavier stone. Here is the best split of Example 1, 33 + 40 = 73 against 31 + 26 + 21 = 78:

```text
group A            group B            weights    difference
33 40              31 26 21           73   78        5
33 and 31: 2 stays in A
2 40               26 21              42   47        5
2 and 26: 24 stays in B
40                 24 21              40   45        5
40 and 24: 16 stays in A
16                 21                 16   21        5
16 and 21: 5 stays in B
(empty)            5                   0    5        5
```

Notice the last column. Each smash takes the same weight from both groups, so the difference never changes. In the end, one group is empty and the difference is the last stone.

#### Algorithm

1. Go through the stones. Each one gets + or −.
2. After the last stone, the result of this choice is the absolute value of the sum.
3. Return the smallest result.

#### Why it is correct

I show that the best game and the best choice of signs have the same value. Let d be the smallest possible |sum| over all sign choices.

**Direction 1: no game ends below d.** During a game, every stone on the table is a sum of original stones with signs, and each original stone belongs to one stone on the table. This is true at the start: every stone is itself with a plus. A smash replaces x and y by y − x. That is the signs of y together with the flipped signs of x. If x = y, the result is 0. I imagine it as a stone of weight 0 that stays there and can be added with any sign. So at the end, the last weight is a sum of **all** original stones with signs. It is not negative, so it is one of the values |sum|, and therefore at least d.

**Direction 2: some game ends with exactly d.** Take the split that belongs to d. While both groups have a stone, smash one from each. Suppose their weights are x ≤ y. Then both groups lose exactly x: one loses the stone x, and in the other y becomes y − x. So the difference stays d. The number of stones gets smaller, so at some time one group is empty. The other group then weighs d in total.

Could this group still have two or more stones? Then I would have to smash two stones x ≤ y of the same group. Together they weighed x + y, and now y − x, so the total falls below d. Weights never grow again, so the last stone would be lighter than d. But Direction 1 says that this is impossible. So at most one stone is left, and it weighs d. (For d = 0, no stone is left.)

**Be careful with the statement:** I don't claim that *every* sign choice can be played. With 7, 3, 4, 5 the signs "+ + + +" give 19, but games only end with 1, 3 or 5. Only the smallest value is needed, and this one can be played.

#### Dry run

`[7, 3, 4, 5]`. There are 16 choices. The 8 choices with − for the 7 are the same with all signs flipped, so I show the 8 with +7.

| Signs | Sum | Absolute value | Best so far |
|---|---|---|---|
| + 7 + 3 + 4 + 5 | 19 | 19 | 19 |
| + 7 + 3 + 4 − 5 | 9 | 9 | 9 |
| + 7 + 3 − 4 + 5 | 11 | 11 | 9 |
| + 7 + 3 − 4 − 5 | 1 | 1 | 1 |
| + 7 − 3 + 4 + 5 | 13 | 13 | 1 |
| + 7 − 3 + 4 − 5 | 3 | 3 | 1 |
| + 7 − 3 − 4 + 5 | 5 | 5 | 1 |
| + 7 − 3 − 4 − 5 | −5 | 5 | 1 |

It returns `1`: the groups 7 + 3 and 4 + 5. The program makes 31 calls.

#### Java code

```java title="Approach 2: give each stone a sign (only for small n)"
class Solution {
    public int lastStoneWeightII(int[] stones) {
        return trySigns(stones, 0, 0);
    }

    /** The stones before i have their signs, with this sum. The smallest |sum| I can reach at the end. */
    private static int trySigns(int[] stones, int i, int sum) {
        if (i == stones.length) return Math.abs(sum);
        int plus = trySigns(stones, i + 1, sum + stones[i]);
        int minus = trySigns(stones, i + 1, sum - stones[i]);
        return Math.min(plus, minus);
    }
}
```

#### Time complexity

**O(2^n)**: 2^(n + 1) − 1 calls. For n = 30 that is about 2.1 · 10^9, roughly 20 seconds at 10^8 simple steps per second. Fixing the sign of the first stone would halve this, which is not enough.

#### Space complexity

**O(n)** for the call stack, at most 31 calls deep.

#### The bridge to the next approach

> "A billion sign choices, but all stones together weigh at most 3,000. So there are at most 3,001 different weights for the plus group. Many choices must meet. For 7, 3, 4, 5: taking the 7, or taking the 3 and the 4, both give a plus group of 7. After that, only the 5 is open in both cases."

### Approach 3: Store the result for each stone and group weight

#### What I say out loud

> "I follow only the weight of the plus group. If the plus group weighs p, the minus group weighs total − p, and the difference is |total − 2p|. So the state is: the number of the next stone, and p. I store the result for each state."

#### Intuition

It is **[[a11-memoization|memoization]]** on a pair, like the second approach on the page [[cses-book-shop|Book Shop]]. Here is a part of the calls for 7, 3, 4, 5. A box shows (index of the next stone, weight of the plus group).

```mermaid title="Two ways to the state (3, 7)"
flowchart TD
    A["(0, 0)"] -->|"+ 7"| B["(1, 7)"]
    A -->|"- 7"| C["(1, 0)"]
    B -->|"- 3"| D["(2, 7)"]
    C -->|"+ 3"| E["(2, 3)"]
    D -->|"- 4"| F["(3, 7) = 5"]
    E -->|"+ 4"| F
```

Notice that both paths need the same answer: with 7 in the plus group and only the 5 open, what is the best difference? It is worked out once.

#### Algorithm

1. Compute `total`. Make a table for (i, plus), filled with −1.
2. `remember(i, plus)`: if all stones are decided, return |`total` − 2 · `plus`|.
3. If the pair is not known, compute the smaller result of "stone i in the plus group" and "stone i in the minus group", and store it.
4. Return `remember(0, 0)`.

#### Why it is correct

The result depends only on i and `plus`. The open stones are fixed by i, and the weight of the minus group follows from `plus` in the end. So two sign choices with the same pair have the same possible futures. The rest is Approach 2.

#### Dry run

`[7, 3, 4, 5]`, `total` = 19. The pairs in the order in which they are finished:

| Pair (i, plus) | Stone in plus group | Stone in minus group | Effect |
|---|---|---|---|
| (3, 14) | 19 | 9 | store 9 |
| (3, 10) | 11 | 1 | store 1 |
| (2, 10) | 9 | 1 | store 1 |
| (3, 11) | 13 | 3 | store 3 |
| (3, 7) | 5 | 5 | store 5 |
| (2, 7) | 3 | 5 | store 3 |
| (1, 7) | 1 | 3 | store 1 |
| (3, 7) again | | | **read 5** |
| (3, 3) | 3 | 13 | store 3 |
| (2, 3) | 5 | 3 | store 3 |
| (3, 4) | 1 | 11 | store 1 |
| (3, 0) | 9 | 19 | store 9 |
| (2, 0) | 1 | 9 | store 1 |
| (1, 0) | 3 | 1 | store 1 |
| (0, 0) | 1 | 1 | store 1 |

It returns `1`, after 29 calls instead of 31. For 30 random stones I counted 41,729 calls instead of 2.1 billion.

#### Java code

```java title="Approach 3: store the result for each stone and group weight"
import java.util.Arrays;

class Solution {
    public int lastStoneWeightII(int[] stones) {
        int total = 0;
        for (int s : stones) total += s;
        int[][] memo = new int[stones.length][total + 1];
        for (int[] row : memo) Arrays.fill(row, -1);        // -1 = not known yet
        return remember(stones, total, 0, 0, memo);
    }

    /** The plus group of the stones before i weighs `plus`. The smallest difference I can reach. */
    private static int remember(int[] stones, int total, int i, int plus, int[][] memo) {
        if (i == stones.length) return Math.abs(total - 2 * plus);
        if (memo[i][plus] == -1) {
            memo[i][plus] = Math.min(
                    remember(stones, total, i + 1, plus + stones[i], memo),
                    remember(stones, total, i + 1, plus, memo));
        }
        return memo[i][plus];
    }
}
```

#### Time complexity

**O(n · T)**, where T is the weight of all stones. There are at most 30 · 3,001 pairs, about 90,000, and each makes two calls.

#### Space complexity

**O(n · T)** for the table: about 90,000 `int` values, or 360 KB. The calls are at most 31 deep.

#### The bridge to the next approach

> "This is already fast. But I store differences, although I only need one thing: which weights can a group have? That's a yes or no for each weight. And one group is always at most half of the total. So I only need the weights up to half."

### Approach 4: Find the group weight closest to one half (recommended)

#### What I say out loud

> "Let the lighter group weigh w. Then the answer is total − 2w. I want w as large as possible, but at most total / 2. So I compute which weights up to one half can be reached by some of the stones. possible[0] is true. For each stone I go downwards and mark w if w − stone is marked. Then I look for the largest marked weight."

#### Intuition

The question turned into **subset sum**: which sums can be made from some of the numbers? The page [[cses-money-sums|Money Sums]] solves exactly this, and [[cses-book-shop|Book Shop]] explains why the loop runs downwards: otherwise a stone could be used twice.

For 7, 3, 4, 5 the total is 19 and one half, rounded down, is 9.

```text
weight w         0  1  2  3  4  5  6  7  8  9 | half is 9
start            x  .  .  .  .  .  .  .  .  . |
after stone 7    x  .  .  .  .  .  .  X  .  . |
after stone 3    x  .  .  X  .  .  .  x  .  . |
after stone 4    x  .  .  x  X  .  .  x  .  . |
after stone 5    x  .  .  x  x  X  .  x  X  X |
                                            ^
                        lighter group 9, the other one 19 - 9 = 10
```

A small `x` is an old weight, a large `X` a new one. Notice that nothing right of the bar is stored. The group {7, 3} with weight 10 is not in the table, but its partner {4, 5} with weight 9 is.

#### Algorithm

1. Add up all stones: `total`. Let `half` be `total / 2`, rounded down.
2. Make `possible` with the places 0 to `half`, and set `possible[0] = true`.
3. For each stone, for w from `half` down to `stone`: if `possible[w - stone]`, set `possible[w] = true`.
4. Go down from `half` to the first possible weight, `lighter`.
5. Return `total - 2 * lighter`.

#### Why it is correct

- **From games to groups:** by the proof in Approach 2, the best last weight is the smallest difference of two groups.
- **Only the lighter group matters:** in each split, one group weighs at most `total / 2`. If it weighs w, the difference is `total` − 2w. It gets smaller when w gets larger.
- **The table is right:** after each stone, `possible[w]` is true exactly if some of the stones so far weigh w together. A new stone is left out, which keeps the old weights. Or it is taken, and then the others weigh w − `stone`. Going downwards, this entry doesn't contain the new stone yet.
- **Rounding down is fine:** group weights are whole numbers, so "at most `total / 2`" is the same as "at most `half`".
- **The search always ends,** at the latest at 0, because the empty group is possible.

**The 30-second version to say to the interviewer:**

> "Every game ends with a plus group minus a minus group. And the best split can be played: I always smash one stone from each group, which keeps the difference. So I need two groups with weights as close as possible. The lighter one weighs at most half of the total. I compute all reachable group weights up to one half with a true-false table, one stone after the other, from right to left. The answer is the total minus twice the largest reachable weight. That's at most 30 times 1,500 steps."

#### Dry run

`[7, 3, 4, 5]`, `total` = 19, `half` = 9.

| Stone | w runs over | New possible weights | All possible weights |
|---|---|---|---|
| start | | | 0 |
| 7 | 9 to 7 | 7 | 0 7 |
| 3 | 9 to 3 | 3 | 0 3 7 |
| 4 | 9 to 4 | 4 (7 is reached again as 3 + 4) | 0 3 4 7 |
| 5 | 9 to 5 | 9, 8, 5 | 0 3 4 5 7 8 9 |

`lighter` starts at 9, and 9 is possible. It returns 19 − 2 · 9 = `1`.

#### Java code

```java title="Approach 4: the group weight closest to one half (recommended)"
class Solution {
    public int lastStoneWeightII(int[] stones) {
        int total = 0;
        for (int s : stones) total += s;
        int half = total / 2;

        boolean[] possible = new boolean[half + 1];         // possible[w]: some stones weigh w together
        possible[0] = true;                                 // no stone
        for (int stone : stones) {
            for (int w = half; w >= stone; w--) {           // downwards: each stone at most once
                if (possible[w - stone]) possible[w] = true;
            }
        }

        int lighter = half;
        while (!possible[lighter]) lighter--;               // stops at 0 at the latest
        return total - 2 * lighter;
    }
}
```

#### Time complexity

**O(n · T)**, with T the weight of all stones. There are n rounds with at most T/2 steps each. For 30 stones and T = 3,000 that is at most 45,000 steps, plus at most 1,500 for the search.

#### Space complexity

**O(T)**: at most 1,501 `boolean` values.

## 5. Comparison table

n = the number of stones (at most 30), T = the weight of all stones (at most 3,000). No approach depends on chance.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Play every game | O(n · number of games) | O(n · number of games), up to n! · (n − 1)! / 2^(n − 1) games | O(n²) |
| 2. Give each stone a sign | O(2^n) | O(2^n) | O(n) call stack |
| 3. Store stone and group weight | O(n · T) | O(n · T) | O(n · T) |
| 4. Group weight closest to one half | O(n · T) | O(n · T) | O(T) |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Play every game | Needs no proof; a good judge for the other ones | Hopeless from about 9 stones | As a reference in tests |
| 2. Give each stone a sign | Shows the main idea; doesn't care how heavy the stones are | Too slow for 30 stones | With at most about 25 very heavy stones |
| 3. Store each pair | A small step from Approach 2 | A larger table and recursion | If you think in recursions |
| 4. Closest to one half | Shortest code, 45,000 steps | Needs the whole chain of arguments | The answer here |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 4. The way there matters more than the code: from the game to the signs, from the signs to two groups, from the groups to one weight close to one half. Say each step out loud.

**Is it optimal?** For these limits, 45,000 steps are nothing. For arbitrary large weights the problem is hard: splitting numbers into two groups as evenly as possible is an NP-hard problem, so no method is known that is fast for all inputs.

**When another one is better in practice:** if the weights are around 10^9, the table is impossible. Then split the 30 stones into two halves with 15 each. List the 2^15 sums of each half, sort them, and search for the best pair with two pointers.

**Where to stop:** after Approach 4. Packing the table into bits would work, as on the page [[cses-money-sums|Money Sums]], but 1,500 places are too few to gain anything.

## 7. Interview script: code it and test it

### What I say while coding

> "First the total. It's at most 3,000. `half` is rounded down by the integer division, and that's what I want."

> "`possible[w]` is about one group: can some of the stones weigh exactly w together?"

> "`possible[0]` is true, the empty group."

> "A stone can be heavier than `half`. Then the inner loop doesn't run at all. That's right: such a stone can't be in the lighter group."

> "Downwards, so that a stone isn't used twice."

> "In the end I go down from `half` to the first possible weight. I return the difference of the groups, `total - 2 * lighter`, not `half - lighter`."

### Testing out loud

**A normal case, `[31, 26, 33, 21, 40]`:** `total` = 151, `half` = 75. The largest possible weights are 71 and 73 = 33 + 40. It returns 151 − 146 = `5`. Correct.

**One stone, `[5]`:** `half` = 2. The inner loop would start at 2 and needs w ≥ 5, so it doesn't run. `lighter` goes from 2 to 0. It returns 5 − 0 = `5`. Correct.

**Two equal stones, `[3, 3]`:** `half` = 3. The first stone makes 3 possible. It returns 6 − 6 = `0`. Correct.

**One heavy stone, `[10, 1, 1]`:** `half` = 6. The 10 changes nothing. The two ones make 1 and 2 possible. It returns 12 − 4 = `8`. Correct, since 10 − 1 − 1 = 8.

**An odd total, `[7, 3, 4, 5]`:** I traced it above, it returns `1`. With an odd total, `total - 2 * lighter` is always odd, so it can't be 0. Correct.

**The largest input, 30 stones of weight 100:** `half` = 1500 = 15 · 100 is possible. It returns `0`. If one of them weighs 99, the result is `1`. Correct.

In my tests, the program is compared with all games for up to 6 stones, and with all splits for up to 14 stones.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 3 min | Free choice of pairs, play to the end |
| Play by hand | 6 min | Two heaviest fails; write the result with signs |
| Signs and proof | 9 min | Both directions |
| Two groups, one half | 5 min | `total - 2 * lighter` |
| Code | 6 min | Table and search |
| Test | 5 min | One stone, equal stones, one heavy stone |
| Challenges and follow-ups | 9 min | Proof details, heavy weights |
| Reserve | 2 min | |

**Where the time should go:** into the step from the game to the two groups. Without it, no table helps.

**If you get stuck:**

1. Play one game with four stones and write every result with the original weights. The signs become visible.
2. If you can't prove the second direction, say so. State it as a guess, test it with a small example, and go on. Come back to it later.
3. If you don't see the table, ask only one question: "Can some stones weigh exactly 9 together?"

## 9. Interviewer challenges

### About the step from the game to the groups

#### You found signs with the difference 5. Who says that a game can really produce them?

**What they are testing:** whether you noticed that there are two directions.

**How to reason:** give a plan for playing, and find something that stays the same.

**What I say:** "I put the plus stones on the left and the minus stones on the right, and always smash one from each side. If they weigh x and y, with x ≤ y, both sides get lighter by x. So the difference of the sides stays the same. When one side is empty, the other side weighs exactly this difference."

**Nuance:** there could be several stones left on this side. For the best split this can't happen: smashing them would give a last stone lighter than the smallest difference, and that is impossible, since every game is a choice of signs.

#### So can every choice of signs be played?

**What they are testing:** whether you claim more than you have proved.

**How to reason:** try the extreme choice.

**What I say:** "No. All plus signs would mean a last stone with the weight of all stones together, and a smash never adds weights. For 7, 3, 4, 5 the signs can give 1, 3, 5, 9, 11, 13 and 19, but the games end only with 1, 3 or 5. I need only the smallest value, and that one can be played."

**Nuance:** for this reason the same method doesn't answer "what is the **largest** possible last stone?" without more thought.

#### Why not always smash the two heaviest stones?

**What they are testing:** whether you can disprove a natural rule.

**How to reason:** one counterexample is enough.

**What I say:** "In the first example it gives 9 instead of 5. A smaller one is 2, 2, 2, 3, 3: the rule leaves 2, but 2 + 2 + 2 = 3 + 3, so 0 is possible. The rule looks only at the next turn. It pairs the threes with each other, although they belong into the same group."

**Nuance:** the rule is known as a good approximation for splitting numbers into two groups, the differencing method of Karmarkar and Karp. It is fast and often close, but not exact.

### About the table

#### Why is it enough to look at weights up to one half?

**What they are testing:** whether you use the symmetry of the two groups.

**How to reason:** what do you know about the second group if you know the first?

**What I say:** "The two groups together weigh the total. So one of them weighs at most one half. If w is possible for one group, the other one weighs total − w. I don't lose a split by looking only at the lighter group. The table gets half as large, and the search for the best weight is a walk down from the middle."

**Nuance:** a table up to the full total works as well. Then I'd have to take the smallest |`total` − 2w| over all possible w.

## 10. Follow-up questions the interviewer might ask

**"Return the turns of a best game."**
Store for each weight which stone made it possible for the first time. Walk back from `lighter` to collect the lighter group. All other stones are the second group. Then smash one stone from each group until one is empty. O(n · T) time, O(T) space, and at most n − 1 turns.

**"You must always take the two heaviest stones."**
Then there is no choice, and the game is a simulation with a max-heap: [[nc-last-stone-weight|Last Stone Weight]]. O(n log n) time, O(n) space.

**"The weights are up to 10^9, with 30 stones."**
Split the stones into two halves with 15 stones. List the sums of all 2^15 selections for each half and sort them. For each sum of the first half, find the partner that brings the total closest to one half, with two pointers. O(2^(n/2) · n) time and O(2^(n/2)) space. [[cses-meet-in-the-middle|Meet in the Middle]] uses this idea.

**"In how many ways can the signs be chosen so that the sum is a given value?"**
Count instead of marking true: the sum of the plus group is fixed by the wanted value. O(n · T) time, O(T) space. That is [[nc-target-sum|Target Sum]].

**"Can the stones be destroyed completely?"**
Only if the total is even and one half is a possible weight: [[nc-partition-equal-subset-sum|Partition Equal Subset Sum]]. O(n · T) time, O(T) space.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Smashing the two heaviest stones.** `[31, 26, 33, 21, 40]` gives `9` instead of `5` (verified).
- **Filling two groups greedily.** "Heaviest stone first, always into the lighter group" gives `19` for the same stones (verified).
- **Proving only one direction.** "Every game is a choice of signs" shows that the answer is at least d. That d can be reached needs its own argument.
- **Claiming that all sign choices can be played.** They can't, and an interviewer will find the counterexample with all plus signs.

### Implementation mistakes

> [!MISTAKE] The loop over the weights runs upwards
> Then a stone can be used several times. `[31, 26, 33, 21, 40]` gives `1` instead of `5`, and `[10, 1, 1]` gives `0` instead of `8` (verified). `[2, 7, 4, 1, 8, 1]` still gives the right 1, so the first LeetCode example does not show the mistake.

- **Returning `half - lighter`.** That is half of the difference, rounded down. `[7, 3, 4, 5]` gives `0` instead of `1` (verified).
- **Writing `w > stone`.** Then a stone alone never becomes a group. `[3, 3]` gives `6` (verified).
- **Letting the inner loop run down to 0.** For `[5]` the program stops with an `ArrayIndexOutOfBoundsException` for index −3 (verified).
- **A table up to `total`, but the search still from its end.** The whole set is always possible, so `[3, 3]` gives `-6` (verified). Search from one half.

## 12. Pattern recognition

**The pattern:** a disguised partition problem. The story is about a game, but the result is "plus group minus minus group". Then it is subset sum, a form of the 0/1 knapsack. See [[a11-knapsack|Knapsack]].

**Signals in the problem statement:**

- Things are combined two at a time, and what stays is a difference.
- You choose the order freely and want the smallest result.
- Few things with small weights, so the total is small: here at most 3,000.
- "As close as possible to equal" is hidden behind the story.

**Related problems in this list:**

- [[nc-partition-equal-subset-sum|Partition Equal Subset Sum]]: the special case with the answer 0.
- [[nc-target-sum|Target Sum]]: also plus and minus signs, but the ways are counted.
- [[cses-money-sums|Money Sums]]: prints all possible sums; the same table.
- [[cses-two-sets-ii|Two Sets II]]: counts the splits into two equal groups.
- [[nc-last-stone-weight|Last Stone Weight]]: the same story without a choice. There, a heap is the tool.

**Takeaway:** write the final result with the original numbers. If only signs are left, the order was never important.

## 13. 60-second revision card

**Key insight:** the last stone is the difference of two groups. The smallest difference comes from the group weight closest to one half of the total.

**Invariant:** after each stone, `possible[w]` is true exactly if some of the stones so far weigh w together.

**Complexity:** O(n · T) time, at most 45,000 steps. O(T) space.

**Code skeleton:**

```java fragment="public int lastStoneWeightII(int[] stones)" title="Last Stone Weight II"
int total = 0;
for (int s : stones) total += s;
boolean[] possible = new boolean[total / 2 + 1];
possible[0] = true;
for (int stone : stones) {
    for (int w = total / 2; w >= stone; w--) possible[w] |= possible[w - stone];
}
int lighter = total / 2;
while (!possible[lighter]) lighter--;
return total - 2 * lighter;
```

**Main traps:**

- The two heaviest stones are not always the right pair.
- Weights run downwards.
- Return `total - 2 * lighter`, not `half - lighter`.
- The proof has two directions.

**What to say in one breath:** "Each game gives every stone a plus or a minus, and the best split can be played by smashing one stone from each group. So I need two groups with nearly the same weight. I mark all group weights up to one half that some stones can make, take the largest one, and return the total minus twice this weight."
