---
problemId: nc-stone-game-iii
title: Stone Game III
source: neetcode
sourceUrl: https://leetcode.com/problems/stone-game-iii/
difficulty: hard
patterns: [1d-dp, game-theory, memoization, space-optimization]
relatedLessons: [a11-1d-dp, a11-memoization, a11-tabulation, a10-local-vs-global, a1-recursion]
companies: []
timeToSolve: 35
---

## 1. Problem restatement

There is a row of stones. Each stone has a value, given in the array `stoneValue`. Values can be negative. Alice and Bob take turns, and Alice starts. In a turn, a player takes 1, 2 or 3 stones from the front of the row and adds their values to their own score. Both scores start at 0. The game ends when all stones are taken. The player with the higher score wins, and equal scores are a tie. Both play as well as possible. Return `"Alice"`, `"Bob"` or `"Tie"`.

**Example 1** (from LeetCode)

- Input: `stoneValue = [1,2,3,7]`
- Output: `"Bob"`
- Why: the best that Alice can do is to take three stones, 1 + 2 + 3 = 6. Bob takes the 7 and wins by one point. If Alice takes fewer stones, Bob gets even more.

**Example 2** (from LeetCode)

- Input: `stoneValue = [1,2,3,-9]`
- Output: `"Alice"`
- Why: Alice takes three stones and has 6. Bob must take the last stone and has −9.

**Example 3** (from LeetCode)

- Input: `stoneValue = [1,2,3,6]`
- Output: `"Tie"`
- Why: Alice takes three stones and has 6. Bob takes the last stone and has 6 too. With any other first move, Alice loses.

**What the problem statement guarantees**

- 1 ≤ `stoneValue.length` ≤ 5 · 10^4.
- −1000 ≤ `stoneValue[i]` ≤ 1000.

## 2. Practice first: try it before reading on

If you have not solved this yet, stop here and try. It is marked as hard, but the final program is short. The difficulty is to find the right question to ask, and to treat negative values correctly.

**How to practise**

1. Set a timer for 35 minutes and talk out loud.
2. Play the three examples on paper. Then play `[1,1,1,1,3]` and `[4,-1,-6,3]`.
3. Ask yourself for each of them: does it help to take as much value as possible in every turn?
4. Say a first solution. How much work is it for 30 stones?
5. Write a solution for 50,000 stones, and test it with `[-5]`.

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> The result is only who wins. So you don't need two scores. One number is enough: how far the player to move finishes ahead of the other one.

> [!HINT] Hint 2: the kind of tool you need
> Stones are taken only from the front, so what is left is described by one position. Find the best lead for each position, and store it. A lead can be negative.

> [!HINT] Hint 3: almost the whole plan
> Start at the end of the row, where the lead is 0. For each position going backwards, try 1, 2 and 3 stones: the value taken minus the lead at the position after them. Keep the largest of the three. The sign of the number at position 0 is the answer. Look at how far back you ever read.

**Check yourself before revealing the walkthrough**

- [ ] The three examples give Bob, Alice and Tie
- [ ] `[-5]` gives Bob, not Tie
- [ ] `[1,1,1,1,3]` gives Alice
- [ ] 50,000 stones work without a crash
- [ ] I can say why a lead of 0 is not a good starting value for the maximum

## 3. Interview script: understand the problem (≈4 min)

**Me:** Two players take one, two or three stones from the front. The higher score wins. Can a player also take nothing?

**Interviewer:** No. At least one stone per turn, as long as there are stones.

**Me:** That's important, because values can be negative. A player can be forced to take a bad stone. And at the end of the row, if only two stones are left, the player can take one or two?

**Interviewer:** Yes.

**Me:** Do both players want a high score, or do they want to win?

**Interviewer:** Does it make a difference for the result?

**Me:** I think not, if I look at the difference between the scores. Alice wins if the difference is positive. Alice tries to make it large, and Bob tries to make it small. If the best possible difference for Alice is positive, Alice can force a win. If it's 0, a tie. If it's negative, Bob can force a win.

**Interviewer:** Good.

**Me:** Then a first idea: take as much value as possible in each turn. For the three examples that means three stones, and the results are right. Let me test another row, with only positive values.

```text
[1, 1, 1, 1, 3]        total 7

most value first:                     one stone first:
Alice takes 1 1 1       1 3 left      Alice takes 1        1 1 1 3 left
Bob takes 1 3                         Bob takes 1 1 1      3 left
                                      Alice takes 3
Alice 3, Bob 4                        Alice 4, Bob 3
```

**Me:** So the idea is wrong, although all three examples accept it. By taking three stones, Alice lets Bob reach the 3. In the second game, Bob has other replies, but I'd have to check them all. That's what the program should do.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| 1 ≤ n ≤ 5 · 10^4 | One number per position is fine. A recursion that goes 50,000 calls deep is a risk. |
| −1000 ≤ `stoneValue[i]` ≤ 1000 | A score or a difference is at most 5 · 10^7 in size, so `int` is enough. Negative values forbid 0 as a starting value for a maximum. |
| 1, 2 or 3 stones per turn | Each position has at most three moves. |
| Three possible answers | I need the sign of the difference, and 0 has its own word. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| Nobody can pass | With one stone left, the lead is its value, even if it is negative. |
| Fewer stones at the end are fine | The moves are limited by the end of the row. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| The words are exactly `Alice`, `Bob` and `Tie` | The judge compares the text, so capital letters count. |
| The input array should stay unchanged | I could store results in it, but nobody allowed that. |

### Edge cases I will keep in mind

- One stone: `[5]`, `[-5]` and `[0]` give the three different answers.
- All values negative: `[-1,-2,-3]`, a tie.
- A negative stone that is worth taking: `[4,-1,-6,3]`.
- The three examples: the same start with a different last stone.
- The largest input: 50,000 stones of 1000. Alice wins by 2000.

## 4. Think out loud: from first idea to best solution

> "I look at the lead of the player to move. There are three moves, and each one leaves a shorter row for the other player. As a recursion this is right but slow. The rest of the row is given by one position, so there are only n + 1 different questions. I store the answers, then I fill them from the end with a loop. And since I read only three places, three variables are enough."

The page [[cses-removal-game|Removal Game]] introduces the **lead**: the score of the player to move minus the score of the other player, counted from now on, if both play well. After a move, the other player is to move, so their lead counts against me. The games there and in [[nc-stone-game|Stone Game]] take from both ends and need a table over pieces of the row. Here one position is enough. The new difficulty is that values can be negative and that a tie is possible.

### Approach 1: Try one, two and three stones (too slow)

#### What I say out loud

> "lead(i) is the best lead for the player to move when stone i is the first one left. If I take k stones, I'm ahead by their values, and then the other player has lead(i + k). So this move is worth the taken values minus lead(i + k). I take the largest of the three. With no stones left, the lead is 0."

#### Intuition

This is the beginning of the recursion for `[1,2,3,7]`.

```mermaid title="The first levels of lead for 1 2 3 7"
flowchart TD
    A["lead(0) = -1"] -->|"take 1: 1 - 12 = -11"| B["lead(1) = 12"]
    A -->|"take 1 2: 3 - 10 = -7"| C["lead(2) = 10"]
    A -->|"take 1 2 3: 6 - 7 = -1"| D["lead(3) = 7"]
    B -->|"take 2"| E["lead(2) = 10, again"]
    B -->|"take 2 3"| F["lead(3) = 7, again"]
    B -->|"take 2 3 7"| G["lead(4) = 0"]
    C -->|"take 3"| H["lead(3) = 7, again"]
    C -->|"take 3 7"| I["lead(4) = 0"]
```

Notice that all three moves of Alice end with a negative number. The best one is −1, so Bob wins by one point. Notice also how often `lead(3)` is asked.

#### Algorithm

1. If no stone is left, return 0.
2. Take 1, 2 and 3 stones in turn, as far as they exist, and keep a running sum of the taken values.
3. For each of them, work out the sum minus `lead` of the next position.
4. Return the largest of these numbers.
5. Translate the sign of `lead(0)`: positive is Alice, negative is Bob, 0 is a tie.

#### Why it is correct

- **All moves are tried**, and there is always at least one while stones are left.
- **The subtraction:** the lead after the move belongs to the other player, so it counts with the opposite sign.
- **The start value for the maximum** is the smallest `int`, not 0. A player who has only bad moves must still make one of them.
- **It ends:** i grows with each call.

#### Dry run

`[1,2,3,7]`. The positions are listed from the end, because the later ones finish first.

| i | 1 stone | 2 stones | 3 stones | `lead(i)` |
|---|---|---|---|---|
| 4 | | | | 0 |
| 3 | 7 − 0 = 7 | | | 7 |
| 2 | 3 − 7 = −4 | 10 − 0 = 10 | | 10 |
| 1 | 2 − 10 = −8 | 5 − 7 = −2 | 12 − 0 = 12 | 12 |
| 0 | 1 − 12 = −11 | 3 − 10 = −7 | 6 − 7 = −1 | −1 |

`lead(0)` is negative, so the method returns `"Bob"`. The recursion makes 15 calls for these 5 positions.

#### Java code

```java title="Approach 1: try one, two and three stones (only for small rows)"
class Solution {
    public String stoneGameIII(int[] stoneValue) {
        int lead = lead(stoneValue, 0);
        return lead > 0 ? "Alice" : lead < 0 ? "Bob" : "Tie";
    }

    /** Best lead of the player to move when the stones i, i + 1, ... are left. */
    private static int lead(int[] value, int i) {
        if (i == value.length) return 0;
        int best = Integer.MIN_VALUE;                       // not 0: every move can be bad
        int taken = 0;
        for (int next = i + 1; next <= i + 3 && next <= value.length; next++) {
            taken += value[next - 1];
            best = Math.max(best, taken - lead(value, next));
        }
        return best;
    }
}
```

#### Time complexity

**Exponential in n.** Each call makes up to three more calls. I counted 600 calls for 10 stones, 266,079 for 20 and 117,897,840 for 30. One more stone makes it about 1.84 times as many. For 50,000 stones it is hopeless.

#### Space complexity

**O(n)** for the call stack: if every turn takes one stone, n + 1 calls are open.

#### The bridge to the next approach

> "30 stones make 118 million calls, but there are only 31 positions. The lead at a position doesn't depend on how the stones before it were shared. So I store one number per position."

### Approach 2: Remember the lead for each position (only for small depth)

#### What I say out loud

> "I add an array with one place per position. What do I use as 'not known yet'? 0 is a real result: it means a tie on the rest. With 0 as the sign, such positions would be solved again and again. So I take an `Integer` array and use `null`."

#### Intuition

This is [[a11-memoization|memoization]]. The recursion first runs to the end of the row and fills the array on the way back.

```text
row [1, 2, 3, 7]          memo[0]  memo[1]  memo[2]  memo[3]

go to the end               .        .        .        .
finish position 3           .        .        .        7
finish position 2           .        .       10        7
finish position 1           .       12       10        7
finish position 0          -1       12       10        7
```

Notice that the array fills from right to left, without a single jump.

#### Algorithm

1. If no stone is left, return 0.
2. If `memo[i]` is not `null`, return it.
3. Otherwise compute the best of the three moves as before, store it, and return it.

#### Why it is correct

The rule is the one of Approach 1. The lead depends only on i, so one stored number per position is enough. It is stored after all moves were compared.

#### Dry run

`[1,2,3,7]`

| Position that finishes | New calls or reads | Stored |
|---|---|---|
| 3 | call for position 4 returns 0 | 7 |
| 2 | position 3 was called; position 4 returns 0 | 10 |
| 1 | position 2 was called; position 3 is **read**; position 4 returns 0 | 12 |
| 0 | position 1 was called; positions 2 and 3 are **read** | −1 |

There are 10 calls instead of 15. It returns `"Bob"`.

#### Java code

```java title="Approach 2: remember the lead for each position (only for small depth)"
class Solution {
    public String stoneGameIII(int[] stoneValue) {
        int lead = remember(stoneValue, 0, new Integer[stoneValue.length]);
        return lead > 0 ? "Alice" : lead < 0 ? "Bob" : "Tie";
    }

    /** Best lead of the player to move when the stones i, i + 1, ... are left. */
    private static int remember(int[] value, int i, Integer[] memo) {
        if (i == value.length) return 0;
        if (memo[i] != null) return memo[i];                // solved before
        int best = Integer.MIN_VALUE;
        int taken = 0;
        for (int next = i + 1; next <= i + 3 && next <= value.length; next++) {
            taken += value[next - 1];
            best = Math.max(best, taken - remember(value, next, memo));
        }
        memo[i] = best;
        return best;
    }
}
```

#### Time complexity

**O(n).** The loop runs once per position, with at most 3 steps. For n ≥ 2 there are 3n − 2 calls: 88 for 30 stones, and 149,998 for 50,000 stones.

#### Space complexity

**O(n)** for the array and **O(n) for the call stack**. The second one is the problem. The first call asks for position 1, which asks for position 2, and so on to the end, so 50,001 calls would be open at once. I tried it with JDK 17 and default settings on my computer: 10,000 stones worked, 12,000 and more ended with a `StackOverflowError`. The exact limit depends on the JVM and its settings. But the statement allows 50,000 stones, so this version is not safe.

#### The bridge to the next approach

> "The time is fine, the depth is not. But look at the order: the array fills from right to left. So I don't need to run to the end with calls. I start at the end with a loop."

### Approach 3: Fill an array from the end

#### What I say out loud

> "`lead[i]` is the best lead for the player to move at stone i. `lead[n]` is 0, because nothing is left. Then i goes from n − 1 down to 0. Each entry needs the next three entries, and they are ready."

#### Intuition

This is [[a11-tabulation|tabulation]] over the **suffixes** of the row: each entry belongs to the stones from i to the end. The picture shows the last step for `[1,2,3,7]`.

```text
i            0     1     2     3     4
value        1     2     3     7     -
lead         ?    12    10     7     0

take 1:            1 - lead[1] = 1 - 12 = -11
take 1, 2:         3 - lead[2] = 3 - 10 =  -7
take 1, 2, 3:      6 - lead[3] = 6 -  7 =  -1    <- best

lead[0] = -1
```

Notice that `lead[4]` is not read any more. An entry looks at most three places ahead.

**Why from the end?** The end of the game is known: no stones, lead 0. At the beginning nothing is known, because the value of the first move depends on everything that follows.

#### Algorithm

1. Make an array `lead` with n + 1 places. `lead[n]` stays 0.
2. For i from n − 1 down to 0: try to take up to three stones, with a running sum. Store the largest value of sum minus `lead` at the next position.
3. Translate the sign of `lead[0]`.

#### Why it is correct

**Invariant:** when the loop arrives at i, the entries for all positions after i are final.

A move from i goes to i + 1, i + 2 or i + 3, so only final entries are read. The rule is the one of Approach 1. The loop condition stops at the end of the row, so no stone is invented.

#### Dry run

`[4,-1,-6,3]`, a row where negative stones matter.

| i | 1 stone | 2 stones | 3 stones | `lead[i]` |
|---|---|---|---|---|
| 4 | | | | 0 |
| 3 | 3 − 0 = 3 | | | 3 |
| 2 | −6 − 3 = −9 | −3 − 0 = −3 | | −3 |
| 1 | −1 − (−3) = 2 | −7 − 3 = −10 | −4 − 0 = −4 | 2 |
| 0 | 4 − 2 = 2 | 3 − (−3) = 6 | −3 − 3 = −6 | 6 |

It returns `"Alice"`. Look at the last row. Alice takes the −1 on purpose. That costs one point, but now the −6 is the first stone, and Bob must take it. Taking only the 4 looks better at first, but it leads to 2 instead of 6.

#### Java code

```java title="Approach 3: fill an array from the end"
class Solution {
    public String stoneGameIII(int[] stoneValue) {
        int n = stoneValue.length;
        int[] lead = new int[n + 1];                        // lead[n] = 0: no stones, no lead
        for (int i = n - 1; i >= 0; i--) {
            int best = Integer.MIN_VALUE;                   // not 0: every move can be bad
            int taken = 0;
            for (int next = i + 1; next <= i + 3 && next <= n; next++) {
                taken += stoneValue[next - 1];
                best = Math.max(best, taken - lead[next]);
            }
            lead[i] = best;
        }
        return lead[0] > 0 ? "Alice" : lead[0] < 0 ? "Bob" : "Tie";
    }
}
```

#### Time complexity

**O(n).** For each position, the inner loop has at most 3 steps. For 50,000 stones that is 149,997 steps.

#### Space complexity

**O(n)**: 50,001 `int` values, about 200 kB. There is no recursion.

#### The bridge to the next approach

> "Each entry reads the next three entries and nothing else. So everything further to the right can be forgotten. Three variables are enough."

### Approach 4: Keep only three numbers (recommended)

#### What I say out loud

> "`next1`, `next2` and `next3` are the leads one, two and three positions ahead. I work out the best move from them. Then I shift: what was one ahead is two ahead for the next position. I must shift from the far end, or I overwrite a number that I still need."

#### Intuition

```text
at i = 1:     position   1      2       3       4
                         ?     next1   next2   next3
                               10       7       0        best = 12

shift:        next3 = next2 (7),  next2 = next1 (10),  next1 = best (12)

at i = 0:     position   0      1       2       3
                         ?     next1   next2   next3
                               12      10       7        best = -1
```

Notice that the three names stay at the same distance from i, while i moves to the left.

At the end of the row, a move with two or three stones may not exist. The two `if` lines take care of that.

#### Algorithm

1. Set the three numbers to 0.
2. For i from n − 1 down to 0: `best` is the value of stone i minus `next1`.
3. If a second stone exists, compare with two stones minus `next2`. If a third stone exists, compare with three stones minus `next3`.
4. Shift the numbers: `next3 = next2`, `next2 = next1`, `next1 = best`.
5. Translate the sign of `next1`.

#### Why it is correct

**Invariant:** before the round for i, `next1`, `next2` and `next3` are the leads at the positions i + 1, i + 2 and i + 3, as far as these positions exist.

At the start, i is n − 1. `next1` belongs to position n, where the lead is 0. The other two are not read, because their moves do not exist. Each round computes the lead at i with the rule of Approach 1. The shift moves every number by one position, which is the invariant for i − 1. After the last round, `next1` is the lead at position 0.

**The 25-second version to say to the interviewer:**

> "I need only the lead: the score of the player to move minus the score of the other one. At each position there are three moves. A move is worth the taken values minus the lead that the other player then has. I go from the end to the front, because the lead with no stones is 0. Each step reads the next three leads, so three variables are enough. The sign of the final lead gives the winner, and 0 is a tie. Linear time, constant memory."

#### Dry run

`[1,2,3,7]`

| i | 1 stone | 2 stones | 3 stones | `best` | `next1`, `next2`, `next3` after |
|---|---|---|---|---|---|
| start | | | | | 0, 0, 0 |
| 3 | 7 − 0 = 7 | none | none | 7 | 7, 0, 0 |
| 2 | 3 − 7 = −4 | 10 − 0 = 10 | none | 10 | 10, 7, 0 |
| 1 | 2 − 10 = −8 | 5 − 7 = −2 | 12 − 0 = 12 | 12 | 12, 10, 7 |
| 0 | 1 − 12 = −11 | 3 − 10 = −7 | 6 − 7 = −1 | −1 | −1, 12, 10 |

`next1` is −1, so it returns `"Bob"`.

#### Java code

```java title="Approach 4: keep only three numbers (recommended)"
class Solution {
    public String stoneGameIII(int[] stoneValue) {
        int n = stoneValue.length;
        int next1 = 0, next2 = 0, next3 = 0;                // leads at i + 1, i + 2, i + 3
        for (int i = n - 1; i >= 0; i--) {
            int taken = stoneValue[i];
            int best = taken - next1;                       // this move always exists
            if (i + 1 < n) {
                taken += stoneValue[i + 1];
                best = Math.max(best, taken - next2);
            }
            if (i + 2 < n) {
                taken += stoneValue[i + 2];
                best = Math.max(best, taken - next3);
            }
            next3 = next2;                                  // shift, starting with the farthest
            next2 = next1;
            next1 = best;
        }
        return next1 > 0 ? "Alice" : next1 < 0 ? "Bob" : "Tie";
    }
}
```

#### Time complexity

**O(n)**: one round per stone with at most three subtractions. 50,000 stones are done at once.

#### Space complexity

**O(1)**: a few numbers, whatever n is.

## 5. Comparison table

n = the number of stones. No approach depends on chance.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Try one, two and three stones | exponential in n | exponential in n, about 1.84^n | O(n) call stack |
| 2. Remember the lead for each position | O(n) | O(n) | O(n) array, calls n deep |
| 3. Fill an array from the end | O(n) | O(n) | O(n) array |
| 4. Keep only three numbers | O(n) | O(n) | O(1) |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Try all moves | The definition of the lead in a few lines | Hopeless from about 35 stones | To explain the idea, and for tests |
| 2. Remember the lead | Little change to Approach 1 | Can overflow the call stack for 50,000 stones | If n is a few thousand |
| 3. Array from the end | Easy to print and to check; works for any number of stones per turn | 200 kB that are not needed | As the first full solution, or if the moves are wanted |
| 4. Three numbers | Constant memory, no inner loop | The order of the shift; fixed to three stones | The answer in an interview |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 4. Explain the rule with the array first, because it is easier to draw. Then say that only three entries are read, and write the version with three variables. If you are nervous, write Approach 3. It is correct and fast enough, and you can offer the smaller memory afterwards.

**Is it optimal?** Yes, up to constant factors. Take a row of zeros, which is a tie. If any single stone gets another value, one player ends ahead by it. So on such a row a correct algorithm must read every stone, which is an Ω(n) lower bound for the worst case. The memory is constant.

**When another one is better in practice:** Approach 3, if the interviewer wants to see the moves, or if the number of stones per turn is a parameter.

**Where to stop:** after three variables. There is nothing left to win.

## 7. Interview script: code it and test it

### What I say while coding

> "The loop runs from the last stone to the first one. `next1` is the lead one position ahead."

> "The first move, one stone, always exists. So `best` starts with it, and I need no special start value. That avoids the mistake with 0."

> "For the second and the third stone, I check that they exist, and I add their values to `taken`."

> "I shift from the farthest number to the nearest: `next3`, then `next2`, then `next1`."

> "At the end I look at the sign. Three cases, three words."

### Testing out loud

**Example 1 (normal case), `[1,2,3,7]`:** the table above. The lead is −1. It returns `"Bob"`. Correct.

**Example 2, `[1,2,3,-9]`:** the leads from the end are −9, 12, 14, 15. At i = 0, three stones give 6 − (−9) = 15. It returns `"Alice"`. Correct.

**Example 3, `[1,2,3,6]`:** the leads from the end are 6, 9, 11, 0. At i = 0: 1 − 11 = −10, 3 − 9 = −6, 6 − 6 = 0. It returns `"Tie"`. Correct.

**One stone, `[5]`, `[-5]`, `[0]`:** the only move gives 5, −5 and 0. The results are `"Alice"`, `"Bob"` and `"Tie"`. Correct. In the second case Alice must take the stone and loses.

**All values negative, `[-1,-2,-3]`:** i = 2 gives −3. i = 1: −2 − (−3) = 1 and −5 − 0 = −5, so 1. i = 0: −1 − 1 = −2, −3 − (−3) = 0, −6 − 0 = −6, so 0. It returns `"Tie"`. Correct: Alice takes −1 and −2, Bob takes −3.

**A negative stone that is worth taking, `[4,-1,-6,3]`:** the leads from the end are 3, −3, 2, 6. It returns `"Alice"`. Correct.

**The largest input, 50,000 stones of 1000:** the lead is 2000. It returns `"Alice"`. No number on the way can be larger than 50,000 · 1000 = 5 · 10^7, so `int` is safe.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 4 min | No passing, fewer stones at the end, tie |
| By hand | 5 min | An example, and `[1,1,1,1,3]` against "most value first" |
| Recursion | 6 min | The lead, three moves, the minus sign |
| Loop | 5 min | One number per position, from the end |
| Code | 6 min | Three variables, order of the shift |
| Test | 6 min | One stone with each sign, `[-1,-2,-3]`, `[4,-1,-6,3]` |
| Challenges and follow-ups | 13 min | Negative values, k stones, moves |

**Where the time should go:** into the definition of the lead and into the tests with negative values. The loop itself is short.

**If you get stuck:**

1. If two players confuse you, play the end of a row by hand: one stone left, then two, then three. Write the lead under each position. The rule appears by itself.
2. If you don't like the lead, store the best **score** of the player to move. It is the sum of all stones left minus the smallest score of the other player at the next three positions. Then compare twice this score with the total.
3. If the shift confuses you, keep the array.

## 9. Interviewer challenges

### About negative values

#### What changes because values can be negative?

**What they are testing:** whether you noticed that a common starting value is wrong here.

**How to reason:** go through the code and ask where a positive value was assumed.

**What I say:** "Two things. First, taking more stones is not always more value, so I must compare all three moves even at the end of the row. Second, the maximum must not start with 0. That would mean that a player may do nothing. For `[-5]` such a code finds the lead 0 and returns Tie, but Alice has to take the stone, and Bob wins. In my code, `best` starts with the move of one stone, which always exists."

**Nuance:** the lead can be negative even if all values are positive, as in Example 1. So 0 is also useless as a sign for "not known yet".

#### Would a player ever take a negative stone if they could avoid it?

**What they are testing:** whether you trust the calculation more than a feeling.

**How to reason:** find a row where the stone after it is much worse.

**What I say:** "Yes. In `[4,-1,-6,3]`, Alice takes the 4 and the −1. Then the −6 is in front, and Bob has to take it. The lead is 6. If Alice takes only the 4, Bob takes the −1, and Alice has to take the −6. The lead is then only 2."

**Nuance:** it is the same idea as in the positive case. A move is judged by what it leaves to the other player, not only by its own value.

### About the method

#### All three examples work if everybody takes the most value. Why not do that?

**What they are testing:** whether you believe a rule because the examples pass.

**How to reason:** look for a row where three small stones protect a larger one.

**What I say:** "The examples are too short to show it. In `[1,1,1,1,3]`, the most value is three stones. Then Bob takes the rest, 1 + 3, and wins 4 to 3. If Alice takes only one stone, the lead is 1, whatever Bob does. So the rule fails even with positive values only."

**Nuance:** with only positive values, the rule is right as soon as at most three stones are left: then taking everything is best. Longer rows need the calculation.

#### Why do you go from the end to the front?

**What they are testing:** whether the direction is a decision or a habit.

**How to reason:** what must be known before a move can be judged?

**What I say:** "To judge a move, I must know how the game continues. The only position where I know that without a calculation is the end. From there, each position needs the three after it. If I went from the front, I would read entries that are still 0, and `[1,2,3,7]` would give Alice."

**Nuance:** the recursion starts at the front, but it finishes its calculations from the end as well. The direction of the calls and the direction of the results are different.

## 10. Follow-up questions the interviewer might ask

**"What are the two scores?"**
The sum of all values is the sum of both scores, and the lead is their difference. So Alice has (total + lead) / 2 and Bob has (total − lead) / 2. For Example 1: (13 − 1) / 2 = 6 and 7. O(n) time, O(1) space.

**"A player may take up to k stones."**
Use the array and let the inner loop run up to k: O(n · k) time, O(n) space. For large k, use running totals. With P[j] = the sum of the first j values, `lead[i]` is the largest value of P[j] − `lead[j]` over the next k positions j, minus P[i]. That is the maximum of a moving range, as in [[cses-sliding-window-minimum|Sliding Window Minimum]]. O(n) time, O(n) space.

**"Print the moves."**
Keep for each position the best number of stones, in a `byte` array. Then walk from position 0 and jump by this number. O(n) time and space.

**"The limit for a move grows during the game."**
Then the position alone is not enough, and the limit belongs to the state. That is [[nc-stone-game-ii|Stone Game II]].

**"The stones arrive one by one from the front, as a stream. Can you keep the answer up to date?"**
Not with this method: a new last stone can change every lead. Storing all stones and calculating again takes O(n) per question. If the stones arrive from the back, each new stone costs O(1), because it is the next step of the loop.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Taking the most value in each turn.** `[1,1,1,1,3]` then ends 3 to 4, and Alice loses a row that can be won (verified). The three official examples do not show the mistake.
- **Adding the lead of the next position.** `[1,2,3,7]` returns `"Alice"` instead of `"Bob"` (verified).
- **Allowing a player to pass.** This is hidden in a maximum that starts with 0.
- **Forgetting the tie.** `lead >= 0 ? "Alice" : "Bob"` is wrong for Example 3.

### Implementation mistakes

> [!MISTAKE] Starting the maximum with 0
> With `int best = 0`, the row `[-5]` returns `"Tie"` instead of `"Bob"` (verified). All three official examples have positive stones in front, and Example 2 still gives `"Alice"` with a wrong lead of 6 instead of 15. Start with the first move or with `Integer.MIN_VALUE`.

- **Shifting in the wrong order.** With `next1 = best` first, all three numbers become equal. `[1,2,3,6]` returns `"Bob"` instead of `"Tie"` (verified).
- **Filling the array from the front.** `[1,2,3,7]` returns `"Alice"` instead of `"Bob"` (verified).
- **Using 0 for "not known yet" in Approach 2.** The result stays right, but for 24 stones with the value 0, I counted 3,045,153 calls instead of 70.
- **Reading past the end.** With one or two stones left, the moves with more stones do not exist. Check the index before you read the value.

## 12. Pattern recognition

**The pattern:** a two-player game on a row where things are taken only from the front. One lead per position, calculated from the end. It is one-dimensional dynamic programming over suffixes.

**Signals in the problem statement:**

- Two players take turns, and both play optimally.
- Things are taken from one side, so one index describes the rest.
- A small fixed number of moves per turn.
- Only the winner is asked for, so the difference is enough.
- n is up to 50,000, which asks for about O(n).

**Related problems in this list:**

- [[cses-removal-game|Removal Game]]: from both ends, with intervals as states.
- [[nc-stone-game|Stone Game]]: both ends, and a shortcut because of an even number of piles.
- [[nc-stone-game-ii|Stone Game II]]: from the front, with a limit that changes.
- [[nc-climbing-stairs|Climbing Stairs]]: also a few steps ahead and a few variables, but without a second player.
- [[nc-house-robber|House Robber]]: one player on a row, two variables.

**Takeaway:** for "who wins", store the lead of the player to move. A move is worth its gain minus the lead after it.

## 13. 60-second revision card

**Key insight:** `lead[i]` = the largest of (values of 1, 2 or 3 stones) minus `lead` after them. The sign of `lead[0]` is the answer.

**Invariant:** before the round for i, the three variables are the leads at i + 1, i + 2 and i + 3.

**Complexity:** O(n) time, O(1) space.

**Code skeleton:**

```java fragment="public String stoneGameIII(int[] stoneValue)" title="Stone Game III with three variables"
int n = stoneValue.length, next1 = 0, next2 = 0, next3 = 0;
for (int i = n - 1; i >= 0; i--) {
    int best = stoneValue[i] - next1;
    if (i + 1 < n) best = Math.max(best, stoneValue[i] + stoneValue[i + 1] - next2);
    if (i + 2 < n) best = Math.max(best, stoneValue[i] + stoneValue[i + 1] + stoneValue[i + 2] - next3);
    next3 = next2;
    next2 = next1;
    next1 = best;
}
return next1 > 0 ? "Alice" : next1 < 0 ? "Bob" : "Tie";
```

**Main traps:**

- Never start the maximum with 0: nobody can pass.
- Subtract the lead after the move.
- Shift `next3` first.
- 0 is a tie, and it needs its own case.
- Go from the end to the front.

**What to say in one breath:** "I store how far the player to move finishes ahead. For each stone from the back, I try to take one, two or three stones: their values minus the lead that the other player then has. The best of the three is the lead here. Only three later leads are read, so three variables are enough. A positive lead at the front means Alice, a negative one Bob, and 0 is a tie."
