---
problemId: nc-stone-game
title: Stone Game
source: neetcode
sourceUrl: https://leetcode.com/problems/stone-game/
difficulty: medium
patterns: [2d-dp, interval-dp, game-theory, math]
relatedLessons: [a11-partition-dp, a11-2d-dp, a11-memoization, a11-tabulation, a10-local-vs-global]
companies: []
timeToSolve: 30
---

## 1. Problem restatement

There is a row of piles of stones. The number of piles is even, and `piles[i]` is the number of stones in pile i. Alice and Bob take turns, and Alice starts. In a turn, a player takes one whole pile, either the first or the last one of the row. When the row is empty, the player with more stones wins. The total number of stones is odd, so there is no tie. Both play as well as possible. Return `true` if Alice wins and `false` if Bob wins.

**Example 1** (from LeetCode)

- Input: `piles = [5,3,4,5]`
- Output: `true`
- Why: Alice takes the first 5, and `[3,4,5]` is left. If Bob takes the 3, Alice takes the other 5 and has 10. If Bob takes the 5, Alice takes the 4 and has 9. There are 17 stones, so 9 are enough to win.

**Example 2** (from LeetCode)

- Input: `piles = [3,7,2,3]`
- Output: `true`
- Why: Alice takes the last 3, and `[3,7,2]` is left. Whatever Bob takes, the 7 is then at an end, and Alice takes it. That is 10 of 15 stones.

**What the problem statement guarantees**

- 2 ≤ `piles.length` ≤ 500, and `piles.length` is even.
- 1 ≤ `piles[i]` ≤ 500.
- The sum of all `piles[i]` is odd.

## 2. Practice first: try it before reading on

If you have not solved this yet, stop here and try. There are two very different ways to a correct solution. Try to find the general one first. Then ask yourself what the special conditions in the statement are good for.

**How to practise**

1. Set a timer for 30 minutes and talk out loud.
2. Play `[5,3,4,5]` and `[3,7,2,3]` on paper. Then play `[2,3,1,1]`.
3. Describe what a player has to know when it is their turn.
4. Write a solution that would also be right for an odd number of piles.
5. Only then: try to invent a row in which Alice loses. What stops you?

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> Do not count the stones of both players. Think only about how far the player to move can get ahead of the other one.

> [!HINT] Hint 2: the kind of tool you need
> The rest of the game depends only on which piles are left, and these are always neighbours in the row. There are at most 125,250 such pieces for 500 piles. Store one number for each.

> [!HINT] Hint 3: almost the whole plan
> For one pile, the lead is its size. For more piles, take one end and subtract the lead that the other player then has on the rest. Keep the better of both ends, and go from short pieces to long ones. Alice wins if the lead for the whole row is positive. For the surprise at the end, colour the piles in turn black and white, and look at the colours of the two ends on each turn.

**Check yourself before revealing the walkthrough**

- [ ] `[5,3,4,5]` and `[3,7,2,3]` give true
- [ ] My general solution says that the first player loses on `[1,8,2]`, although this row is not a legal input
- [ ] It finishes for 500 piles
- [ ] I tried to find a legal row in which Alice loses, and I can say what I noticed
- [ ] I can name a row in which taking the larger end is a mistake

## 3. Interview script: understand the problem (≈4 min)

**Me:** Alice and Bob take whole piles from the ends of the row, and I return whether Alice wins. Is a player allowed to take a part of a pile?

**Interviewer:** No, always the whole pile.

**Me:** And both know all pile sizes from the beginning?

**Interviewer:** Yes. Nothing is hidden, and there is no luck.

**Me:** The statement promises an even number of piles and an odd total. I understand the odd total: no tie. What is the even number for?

**Interviewer:** What do you think?

**Me:** It means that both players take the same number of piles. Maybe there's more to it. I'll note it as a question and come back to it. First, a natural idea: take the larger end each time. Let me test it on a small row.

```text
[2, 3, 1, 1]      total 7, Alice needs 4

larger end first:                    the other end first:
Alice takes 2      3 1 1 left        Alice takes 1      2 3 1 left
Bob takes 3        1 1 left          Bob takes 2        3 1 left
Alice takes 1      1 left            Alice takes 3      1 left
Bob takes 1                          Bob takes 1

Alice 3, Bob 4                       Alice 4, Bob 3
```

**Me:** The larger end loses here. By taking the 2, Alice opens the way to the 3. With the 1 at the other end, Alice wins in this line of play.

**Interviewer:** And if Bob answers differently on the right side?

**Me:** Then Bob takes the 1 instead of the 2, and `2 3` is left. Alice takes the 3 and has 4 again. So the first move with the 1 wins against both replies. I have to check every reply, not only one.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| 2 ≤ n ≤ 500 | There are 500 · 501 / 2 = 125,250 connected pieces of the row. A small calculation for each is no problem. |
| 1 ≤ `piles[i]` ≤ 500 | The total is at most 250,000, so `int` is enough. |
| The number of piles is even | A general solution does not need it. But it makes a shortcut possible. |
| The total is odd | The two scores can't be equal. So "Alice does not win" means "Bob wins". |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| Only whole piles from the two ends | At most two moves in each situation. |
| Both see everything | A situation is described by the piles that are left. No probabilities. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| Every input keeps the two promises | I don't check that n is even and the total is odd. My general solution would work without them, the shortcut would not. |
| The array should stay unchanged | Nobody told me that I may write into it. |

### Edge cases I will keep in mind

- The shortest row: `[1,2]`. Alice takes the larger pile.
- All piles but one are equal: `[1,1,1,2]`.
- The larger end is the wrong move: `[2,3,1,1]`.
- The largest input: 500 piles, one of them with 499 stones and all others with 500.

## 4. Think out loud: from first idea to best solution

> "I look at the lead of the player to move and try both ends. That's a recursion, and it repeats the same pieces of the row. So I store them, and then I fill them in a loop with one row of memory. This solves the general game. And then I use the two promises of the statement: with an even number of piles, Alice can decide to get all piles at even positions or all at odd ones. One of these groups is larger. So Alice always wins."

The general part is the topic of [[cses-removal-game|Removal Game]]. In short: the **lead** of a piece is the score of the player to move minus the score of the other player, counted on this piece only, if both play well. Taking a pile is worth its stones minus the lead on the rest, because after the move the other player is the one to move. On that page the score is wanted, and n is ten times larger. Here only the winner is wanted, and the main question is what the two promises are good for.

### Approach 1: Try both ends in every turn (too slow)

#### What I say out loud

> "lead(l, r) is how many stones the player to move can get ahead on the piles l to r. With one pile, it's the pile. Otherwise I take the left one or the right one, and subtract the lead of the other player on what's left. Alice wins if lead(0, n − 1) is positive."

#### Intuition

This is the beginning of the game for `[5,3,4,5]`.

```mermaid title="The first levels of lead for 5 3 4 5"
flowchart TD
    A["Alice moves: 5 3 4 5, lead 1"] -->|"take left 5"| B["Bob moves: 3 4 5, lead 4"]
    A -->|"take right 5"| C["Bob moves: 5 3 4, lead 4"]
    B -->|"take left 3"| D["Alice moves: 4 5, lead 1"]
    B -->|"take right 5"| E["Alice moves: 3 4, lead 1"]
    C -->|"take left 5"| F["Alice moves: 3 4 again, lead 1"]
    C -->|"take right 4"| G["Alice moves: 5 3, lead 2"]
```

Notice that Bob is ahead after both first moves, by 4 on the rest. But Alice has 5 stones already. 5 − 4 = 1, so Alice wins by one stone: 9 to 8. Notice also that the piece `3 4` appears twice.

#### Algorithm

1. If one pile is left, return its size.
2. Work out `piles[l]` − `lead(l + 1, r)`.
3. Work out `piles[r]` − `lead(l, r - 1)`.
4. Return the larger one. Alice wins if the result for the whole row is larger than 0.

#### Why it is correct

- **All moves are tried:** there are only two.
- **The subtraction:** after the move, the other player is to move and reaches their best lead on the rest. This lead counts against the first player.
- **The answer:** a positive lead for the whole row means more stones for Alice.
- **It ends:** each call has one pile less.

#### Dry run

`[5,3,4,5]`. The calls of the first two levels, from the lowest one up.

| Piece | Take the left end | Take the right end | Lead |
|---|---|---|---|
| `3 4 5` | 3 − 1 = 2 | 5 − 1 = 4 | 4 |
| `5 3 4` | 5 − 1 = 4 | 4 − 2 = 2 | 4 |
| `5 3 4 5` | 5 − 4 = 1 | 5 − 4 = 1 | 1 |

1 is positive, so the method returns `true`. It takes 15 calls.

#### Java code

```java title="Approach 1: try both ends in every turn (only for small rows)"
class Solution {
    public boolean stoneGame(int[] piles) {
        return lead(piles, 0, piles.length - 1) > 0;
    }

    /** Stones of the player to move minus stones of the other one, on piles l..r. */
    private static int lead(int[] piles, int l, int r) {
        if (l == r) return piles[l];
        int takeLeft = piles[l] - lead(piles, l + 1, r);
        int takeRight = piles[r] - lead(piles, l, r - 1);
        return Math.max(takeLeft, takeRight);
    }
}
```

#### Time complexity

**O(2^n).** Each call with more than one pile makes two calls with one pile less, so there are 2^n − 1 calls. I counted 1,048,575 for 20 piles and 16,777,215 for 24. For 500 piles this can never finish.

#### Space complexity

**O(n)** for the call stack.

#### The bridge to the next approach

> "24 piles make 16.8 million calls, but only 300 different pieces. The lead of a piece doesn't depend on who took which pile before. So each piece needs to be solved only once."

### Approach 2: Remember each piece

#### What I say out loud

> "I add a table with one place for each pair l, r. The lead can be negative or 0, so I can't use a number as the sign for 'not known yet'. I take an `Integer` table: `null` means not known."

#### Intuition

This is [[a11-memoization|memoization]]. The order of the moves gets lost, and that is what saves the work.

```text
two ways to the piece 3 4 in 5 3 4 5

first the left 5, then the right 5   \
                                      >  3 4 is left, Alice to move, lead 1
first the right 5, then the left 5   /
```

Notice that it is even clear whose turn it is: with an even number of piles left, Alice is to move. But the lead does not need this information.

#### Algorithm

1. Create a table of n × n places, all `null`.
2. In the recursion, return the pile if l = r, and the stored value if there is one.
3. Otherwise compute the lead as before, store it, and return it.

#### Why it is correct

The rule is the same as in Approach 1. A value is stored after both calls for the shorter pieces have returned, so it is final.

#### Dry run

`[5,3,4,5]`. The values are stored in this order.

| Order | Piece | Take the left end | Take the right end | Stored lead |
|---|---|---|---|---|
| 1 | `4 5` | 4 − 5 = −1 | 5 − 4 = 1 | 1 |
| 2 | `3 4` | 3 − 4 = −1 | 4 − 3 = 1 | 1 |
| 3 | `3 4 5` | 3 − 1 = 2 | 5 − 1 = 4 | 4 |
| 4 | `5 3` | 5 − 3 = 2 | 3 − 5 = −2 | 2 |
| 5 | `5 3 4` | 5 − 1 = 4, **read** | 4 − 2 = 2 | 4 |
| 6 | `5 3 4 5` | 5 − 4 = 1 | 5 − 4 = 1 | 1 |

There are 13 calls instead of 15, and the method returns `true`.

#### Java code

```java title="Approach 2: remember each piece"
class Solution {
    public boolean stoneGame(int[] piles) {
        int n = piles.length;
        return lead(piles, 0, n - 1, new Integer[n][n]) > 0;
    }

    /** Stones of the player to move minus stones of the other one, on piles l..r. */
    private static int lead(int[] piles, int l, int r, Integer[][] memo) {
        if (l == r) return piles[l];
        if (memo[l][r] != null) return memo[l][r];          // solved before
        int takeLeft = piles[l] - lead(piles, l + 1, r, memo);
        int takeRight = piles[r] - lead(piles, l, r - 1, memo);
        memo[l][r] = Math.max(takeLeft, takeRight);
        return memo[l][r];
    }
}
```

#### Time complexity

**O(n²).** There are n · (n − 1) / 2 pieces with more than one pile, and each makes two calls once. I counted 381 calls for 20 piles and 249,501 for 500 piles.

#### Space complexity

**O(n²)** for the table with 250,000 places, and O(n) for the call stack, at most 500 calls deep.

#### The bridge to the next approach

> "This is fast enough. But I can get rid of the recursion and of the table. A piece needs only the piece without its left pile and the piece without its right pile. If I let the left end run from right to left, one array is enough."

### Approach 3: One row, for any row of piles (recommended)

#### What I say out loud

> "`lead[r]` belongs to the piles l to r. In the round for l, I first set `lead[l]` to the pile itself. Then r goes up. The old `lead[r]` is the piece without pile l, and `lead[r - 1]`, which I wrote a moment ago, is the piece without pile r."

#### Intuition

Filling the values in a loop is called [[a11-tabulation|tabulation]]. Here are all rounds for `[5,3,4,5]`. Each line overwrites the one above it.

```text
piles         5     3     4     5
r             0     1     2     3

l = 3         .     .     .     5
l = 2         .     .     4     1       1 = lead of 4 5
l = 1         .     3     1     4       4 = lead of 3 4 5
l = 0         5     2     4     1       1 = lead of the whole row

entry at (l = 0, r = 3):
    5 - 4 = 1     uses the 4 above it:     take the left pile
    5 - 4 = 1     uses the 4 on its left:  take the right pile
```

Notice that each entry is made from the value above it and the value on its left.

#### Algorithm

1. For l from n − 1 down to 0: `lead[l] = piles[l]`.
2. For r from l + 1 to n − 1: `lead[r]` is the larger one of `piles[l]` − `lead[r]` and `piles[r]` − `lead[r - 1]`.
3. Return whether `lead[n - 1]` is positive.

#### Why it is correct

**Invariant:** after the round for l, `lead[r]` is the lead of the player to move on the piles l to r, for all r ≥ l.

In the round for l, the value read from `lead[r]` is from the round before, so it belongs to the piles l + 1 to r. The value in `lead[r - 1]` is from this round and belongs to the piles l to r − 1. These are the two pieces that a move can leave. After the last round, `lead[n - 1]` belongs to the whole row.

Nothing in this argument needs an even number of piles or an odd total.

**The 25-second version to say to the interviewer:**

> "For each connected piece of the row, I store how far the player to move gets ahead if both play well. Taking an end is worth its stones minus the other player's lead on the rest, and I keep the better end. One row of numbers is enough, if the left end runs down and the right end runs up. Alice wins if the lead for the whole row is positive. That's 125,000 small steps for 500 piles."

#### Dry run

`[5,3,4,5]`

| l | Steps | `lead` after the round |
|---|---|---|
| 3 | | `. . . 5` |
| 2 | r = 3: max(4 − 5, 5 − 4) = 1 | `. . 4 1` |
| 1 | r = 2: max(3 − 4, 4 − 3) = 1; r = 3: max(3 − 1, 5 − 1) = 4 | `. 3 1 4` |
| 0 | r = 1: max(5 − 3, 3 − 5) = 2; r = 2: max(5 − 1, 4 − 2) = 4; r = 3: max(5 − 4, 5 − 4) = 1 | `5 2 4 1` |

The lead is 1, so the method returns `true`.

#### Java code

```java title="Approach 3: one row, for any row of piles (recommended)"
class Solution {
    public boolean stoneGame(int[] piles) {
        return lead(piles) > 0;
    }

    /** Alice's stones minus Bob's stones, if both play well. Works for every row of piles. */
    private static int lead(int[] piles) {
        int n = piles.length;
        int[] lead = new int[n];                            // lead[r] belongs to the piles l..r
        for (int l = n - 1; l >= 0; l--) {
            lead[l] = piles[l];
            for (int r = l + 1; r < n; r++) {
                int takeLeft = piles[l] - lead[r];          // old value: the piles l + 1 .. r
                int takeRight = piles[r] - lead[r - 1];     // new value: the piles l .. r - 1
                lead[r] = Math.max(takeLeft, takeRight);
            }
        }
        return lead[n - 1];
    }
}
```

#### Time complexity

**O(n²).** The inner loop runs n · (n − 1) / 2 times, which is 124,750 times for 500 piles.

#### Space complexity

**O(n)**: one array with n numbers.

#### The bridge to the next approach

> "Now back to my open question: why does the statement promise an even number of piles? I tried to invent a row in which Alice loses, and I couldn't. For `[1,8,2]` Alice loses, because the 8 is in the middle. But that has three piles. With four piles, nothing can be hidden in this way. Let me colour the piles black and white in turn and see which colours are at the ends."

### Approach 4: Always true, and the proof

#### What I say out loud

> "Index 0 is even, and the last index n − 1 is odd, because n is even. So Alice can choose between an even and an odd index. Say Alice takes the even one. Then both ends are odd, and Bob must take an odd one. After that, there's one even and one odd end again. So Alice can take **all** even piles, or **all** odd piles. The total is odd, so one of these groups has more stones. Alice picks that group and wins."

#### Intuition

`[3,7,2,3]` with E for an even index and O for an odd one. The even piles have 3 + 2 = 5 stones, the odd ones 7 + 3 = 10. So Alice always takes an O.

```text
index         0    1    2    3
piles         3    7    2    3
              E    O    E    O      ends E and O: Alice takes O (the last 3)

              3    7    2             ends E and E: Bob must take an E
              E    O    E

    Bob takes 3:   7    2             ends O and E: Alice takes O (the 7)
    Bob takes 2:   3    7             ends E and O: Alice takes O (the 7)

Alice has 3 + 7 = 10, Bob has 5
```

Notice the two kinds of moments. When Alice is to move, the ends have different letters. When Bob is to move, both ends have the same letter, so Bob has no real choice between the groups.

#### Algorithm

1. Return `true`.

If somebody wants to see the game: add up the piles at even indexes and at odd indexes. In each turn, Alice takes the end that belongs to the larger group.

#### Why it is correct

- **Alice always has the choice:** before each of Alice's turns, an even number of piles is left. The indexes in the rest are l to r with r − l odd, so one end is even and the other one is odd.
- **Bob never has it:** after Alice has taken one end, an odd number of piles is left. Both ends now have the same kind of index, and it is the kind that Alice did not take.
- **So Alice gets one complete group.** If Alice decides on the larger one before the first move, the result is more than half of the stones. The groups can't be equal, because two equal whole numbers would have an even sum.
- **Best play can't be worse:** this is one possible plan. If Alice plays as well as possible, the result is at least as good.

Both promises are needed. The table shows what happens without them; I ran Approach 3 on these rows.

| Row | Broken promise | Lead | Result |
|---|---|---|---|
| `[1,8,2]` | three piles | −5 | Bob wins |
| `[2,2]` | total is even | 0 | a tie, nobody wins |
| `[1,1,1,1]` | total is even | 0 | a tie, nobody wins |

#### Dry run

`[5,3,4,5]`: the even indexes have 5 + 4 = 9 stones, the odd ones 3 + 5 = 8. The method returns `true` without looking at the piles. The game below shows the plan behind it.

| Turn | Row | Kinds of the two ends | Move |
|---|---|---|---|
| Alice | `5 3 4 5` | even, odd | takes the even one: 5 |
| Bob | `3 4 5` | odd, odd | takes an odd one, for example 5 |
| Alice | `3 4` | odd, even | takes the even one: 4 |
| Bob | `3` | odd | takes 3 |

Alice has 9 and Bob has 8.

#### Java code

```java title="Approach 4: always true"
class Solution {
    public boolean stoneGame(int[] piles) {
        // An even number of piles and an odd total: Alice can take all piles at even
        // indexes or all piles at odd indexes, and one of the two groups is larger.
        return true;
    }
}
```

#### Time complexity

**O(1).** The input is not even read.

#### Space complexity

**O(1).**

## 5. Comparison table

n = the number of piles. No approach depends on chance.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Try both ends in every turn | O(2^n) | O(2^n) | O(n) call stack |
| 2. Remember each piece | O(n²) | O(n²) | O(n²), calls n deep |
| 3. One row, for any row of piles | O(n²) | O(n²) | O(n) |
| 4. Always true | O(1) | O(1) | O(1) |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Try both ends | The rules in four lines | Hopeless from about 35 piles | To explain the lead |
| 2. Remember each piece | A small step from Approach 1 | A table that is not needed | If the loops don't come to you |
| 3. One row | Right for every row; also gives the lead | You must defend the overwriting | As the code you write in the interview |
| 4. Always true | Nothing can go wrong | Only with both promises; tells nothing about the scores | After you have proved it |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** write Approach 3, and then present Approach 4 with its proof. Why not only `return true`? An interviewer wants to see how you solve a game. If you start with the short answer, it looks as if you remembered it. If you end with it, it shows that you read the conditions carefully.

If you find the proof early, say it early, and offer to write the general solution as well: "For this exact statement the answer is always true, and here is why. Shall I also write the version for any row?"

**Is it optimal?** O(1) can't be improved. For the general game with any number of piles, Approach 3 is fast enough for 500 piles. A linear method exists too; the page Removal Game shows it as an alternative.

**When another one is better in practice:** as soon as a promise may be broken, only the Approaches 1 to 3 are right. In real software I would choose Approach 3: a later change of the rules must not turn the result into a silent mistake.

**Where to stop:** after the proof. Then use the time for the follow-ups.

## 7. Interview script: code it and test it

### What I say while coding

> "I put the general game into its own method that returns the lead. Then the public method only asks whether it is positive."

> "The array `lead` has one place for each right end. The outer loop goes from the last pile to the first one."

> "`lead[l] = piles[l]` is the piece with one pile."

> "The inner loop must run upwards. Taking the left pile needs the old value at r, taking the right pile needs the new value at r − 1."

> "The answer is `lead > 0`. With an odd total, 0 can't happen."

### Testing out loud

**Example 1 (normal case), `[5,3,4,5]`:** the last row is `5 2 4 1`. The lead is 1. It returns `true`. Correct.

**Example 2, `[3,7,2,3]`:** the rounds give `. . . 3`, then `. . 2 1`, then `. 7 5 6`, then `3 4 -2 5`. The lead is 5: Alice has 10 and Bob has 5. It returns `true`. Correct.

**The shortest row, `[1,2]`:** l = 1 gives `. 2`. For l = 0 and r = 1: max(1 − 2, 2 − 1) = 1. It returns `true`. Correct.

**All equal but one, `[1,1,1,2]`:** the rounds give `. . . 2`, `. . 1 1`, `. 1 0 2`, `1 0 1 1`. The lead is 1. It returns `true`. Correct: Alice takes the 2, and then Bob, Alice and Bob take one stone each. That is 3 to 2.

**The larger end is wrong, `[2,3,1,1]`:** the rounds give `. . . 1`, `. . 1 0`, `. 3 2 3`, `2 1 0 1`. In the last step, taking the left 2 is worth 2 − 3 = −1, and taking the right 1 is worth 1 − 0 = 1. It returns `true`. Correct, and it shows that Alice must start at the right end.

**The largest input, one pile of 499 and 499 piles of 500:** I put the smaller pile at index 250. The total is odd, and the lead is 1. It returns `true` after 124,750 steps. In general, no lead can be larger than the total of 250,000, so `int` is enough.

**A test outside the promises, `[1,8,2]`:** the lead is −5, so the general method says `false`. This shows that it is not always `true` by accident. I would tell the interviewer that this is not a legal input.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 4 min | Whole piles, both see everything, the two promises |
| By hand | 4 min | `[2,3,1,1]`; the larger end is wrong |
| Recursion | 5 min | Lead of the player to move |
| Table | 6 min | One row, both directions |
| Code | 6 min | General method and `> 0` |
| Test | 5 min | `[5,3,4,5]`, `[1,2]`, `[1,8,2]` |
| The shortcut | 6 min | Even and odd indexes, proof, what breaks without the promises |
| Challenges and follow-ups | 9 min | Score, odd number of piles, Bob starts |

**Where the time should go:** into the general solution first, and then into the proof. A clean proof in five sentences makes a stronger impression than a faster loop.

**If you get stuck:**

1. If the lead confuses you, play a row with three piles and write down only the difference after each move.
2. If you don't see the shortcut, don't worry. The general solution is a complete answer. You can say: "The even number of piles must be there for a reason. I'd like to try some small rows."
3. If you want to find it, write E and O under the piles and mark the two ends in each turn.

## 9. Interviewer challenges

### About the shortcut

#### Is `return true` a serious answer?

**What they are testing:** whether you can prove it, or only read it somewhere.

**How to reason:** what can Alice force, whatever Bob does?

**What I say:** "With an even number of piles, one end has an even index and the other one an odd index when Alice is to move. Alice takes the even one, and then Bob sees two odd ends. So Alice can collect all even piles, or in the same way all odd ones. The total is odd, so one group is larger, and Alice chooses it before the first move. So yes, it's true for every legal input."

**Nuance:** the proof does not use that the piles are positive. It needs only the even number and two different group sums.

#### Does this plan give Alice the most stones?

**What they are testing:** the difference between "good enough to win" and "best".

**How to reason:** compare the plan with the table on a small row.

**What I say:** "No. In `[4,2,1,2]` the even piles have 5 stones and the odd ones 4. So the plan wins by 1. But the table says that Alice can win by 3. After the 4, `[2,1,2]` is left. Bob takes a 2, and Alice takes the other 2. That's 6 to 3. Here Alice changes from the even group to the odd group in the middle of the game."

**Nuance:** if the question is "how many stones", you need the table. The plan gives only a lower limit.

### About the general method

#### Which promise do you need for what?

**What they are testing:** whether you understand the conditions one by one.

**How to reason:** drop one condition at a time and look for a counterexample.

**What I say:** "Without the even number, Alice's control over the groups is lost. In `[1,8,2]` both ends are even, so Alice has to open the way to the 8 and loses 3 to 8. Without the odd total, the groups can be equal, for example `[2,2]`. Then Alice can force at least a tie, but not always a win. The table in Approach 3 needs neither of the two."

**Nuance:** with an even number of piles and an even total, Alice never loses, because one group has at least half of the stones.

#### Why is a move worth the pile minus the lead of the rest?

**What they are testing:** the core of the general solution.

**How to reason:** who is to move on the rest?

**What I say:** "The lead always belongs to the player to move. After Alice's move, that's Bob. Bob's lead on the rest is Bob's stones minus Alice's stones. For Alice this counts with the opposite sign. So the final difference is the pile that Alice took, minus Bob's lead."

**Nuance:** you can store the number of stones instead of the lead. Then you also need the sum of each piece, and Alice wins with more than half of the total.

## 10. Follow-up questions the interviewer might ask

**"How many stones does Alice get?"**
Compute the lead with Approach 3. The number is (total + lead) / 2. For `[5,3,4,5]` it is (17 + 1) / 2 = 9. This is [[cses-removal-game|Removal Game]]. O(n²) time, O(n) space.

**"The number of piles may be odd, and ties are possible. Does the first player win or tie?"**
Return `lead >= 0` from the general method. O(n²) time, O(n) space. For an even number of piles, the answer is still always `true`.

**"Bob starts. Who wins?"**
Bob, by the same proof with the names exchanged. O(1).

**"Tell Alice which pile to take in each turn, with as little memory as possible."**
Add up the even and the odd piles once, in O(n). Then only one bit is needed: which group is larger. In each turn, Alice takes the end with this kind of index, in O(1). This wins every legal game, but not always with the largest lead.

**"The players may take one, two or three piles, but only from the front."**
Then the rest is described by one index, and the table has only one dimension. See [[nc-stone-game-iii|Stone Game III]]. O(n) time.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Taking the larger end.** In `[2,3,1,1]` Alice then gets 3 of 7 stones and loses (verified with a program in which Bob plays well).
- **Using `return true` for a changed problem.** With `[1,8,2]` it is wrong. Always say the two conditions together with the answer.
- **Believing that the group plan is the best play.** In `[4,2,1,2]` it wins by 1, and 3 is possible (verified).
- **Comparing only the two group sums and returning `even > odd`.** For `[3,7,2,3]` that gives `false` (5 against 10), although Alice wins with the odd group.

### Implementation mistakes

> [!MISTAKE] A wrong solution that passes every test
> All legal inputs have the answer `true`. So LeetCode can't show you a mistake in your table, as long as the lead comes out positive. If you add the lead of the rest instead of subtracting it, every test still passes. Test the general method on rows outside the promises, such as `[1,8,2]` with the lead −5 and `[2,2]` with the lead 0.

- **Using 0 as "not known yet" in Approach 2.** A lead of 0 is possible for a part of the row, for example for `1 1`. The result stays right, but such pieces are solved again and again.
- **Running r downwards in Approach 3.** Then `lead[r - 1]` is an old value and belongs to the wrong piece.
- **Forgetting that `memo` is an `Integer` table.** Reading a `null` into an `int` throws a `NullPointerException`. Check for `null` first.

## 12. Pattern recognition

**The pattern:** a two-player game on a row, solved with one lead for each connected piece. On top of it, a **parity argument**: look at even and odd positions and find something that one player can always control.

**Signals in the problem statement:**

- Two players take turns, both play well, nothing is hidden.
- Things are taken from the two ends.
- There is a condition such as "the number is even" that a general solution does not need. That is a hint at a shortcut.
- The answer is only yes or no.

**Related problems in this list:**

- [[cses-removal-game|Removal Game]]: the general game with the score and n = 5000.
- [[nc-stone-game-ii|Stone Game II]]: from the front only, with a growing limit.
- [[nc-stone-game-iii|Stone Game III]]: from the front only, with negative values and ties.
- [[nc-burst-balloons|Burst Balloons]]: a table over intervals without a second player.

**Takeaway:** solve the general game first. Then ask what each special condition in the statement is good for.

## 13. 60-second revision card

**Key insight:** general game: a move is worth the pile minus the other player's lead on the rest. This statement: Alice can take all even or all odd positions, so the answer is always `true`.

**Invariant:** after the round for l, `lead[r]` is the best lead of the player to move on the piles l to r. In the shortcut: before each of Alice's turns, one end is even and the other one is odd.

**Complexity:** general: O(n²) time and O(n) space. Shortcut: O(1).

**Code skeleton:**

```java title="Stone Game, general version"
class Solution {
    public boolean stoneGame(int[] piles) {
        return lead(piles) > 0;                             // always true for legal inputs
    }

    private static int lead(int[] piles) {
        int n = piles.length;
        int[] lead = new int[n];
        for (int l = n - 1; l >= 0; l--) {
            lead[l] = piles[l];
            for (int r = l + 1; r < n; r++) {
                lead[r] = Math.max(piles[l] - lead[r], piles[r] - lead[r - 1]);
            }
        }
        return lead[n - 1];
    }
}
```

**Main traps:**

- The larger end can lose: `[2,3,1,1]`.
- `true` needs both an even number of piles and an odd total.
- The judge can't find a mistake in your table: test `[1,8,2]` yourself.
- l runs down, r runs up.

**What to say in one breath:** "For any row, I store the lead of the player to move for each connected piece, and a move is the pile minus the lead of the rest. That's O(n²) with one array. But here the number of piles is even, so Alice always sees one even and one odd end and can collect a whole group. The total is odd, so one group is larger, and Alice always wins."
