---
problemId: cses-removal-game
title: Removal Game
source: cses
sourceUrl: https://cses.fi/problemset/task/1097
difficulty: medium
patterns: [dp, interval-dp, game-theory, memoization]
relatedLessons: [a11-partition-dp, a11-2d-dp, a11-memoization, a11-tabulation, a10-local-vs-global, a1-recursion]
companies: []
timeToSolve: 35
---

## 1. Problem restatement

There is a row of n numbers. Two players take turns. In a turn, a player removes the first or the last number of the row and adds it to their own score. The game ends when the row is empty. Both players want a score as large as possible, and both play as well as possible. Print the score of the player who starts.

**Example 1** (the CSES example)

- Input: `4` and `4 5 1 3`
- Output: `8`
- Why: the first player takes the 3. The row is now 4 5 1. If the second player takes the 4, the first player takes the 5. If the second player takes the 1, the first player takes the 5 as well. In both cases the first player has 3 + 5 = 8.

**Example 2** (an extra example)

- Input: `3` and `2 9 4`
- Output: `6`
- Why: whatever the first player takes, the 9 is then at an end, and the second player takes it. The first player gets the other two numbers, 2 + 4.

**What the problem statement guarantees**

- 1 ≤ n ≤ 5000.
- −10^9 ≤ x_i ≤ 10^9.
- Time limit: 1 second (memory limit 512 MB).

## 2. Practice first: try it before reading on

If you have not solved this yet, stop here and try. This is a good first problem about a game with two players. The final program has about ten lines, but each of them needs a reason.

**How to practise**

1. Set a timer for 35 minutes and talk out loud.
2. Play `4 5 1 3` against yourself on paper. Try both first moves.
3. After some moves, what does the rest of the row look like? How many different rests are possible?
4. Say a first solution. How many games does it look at for n = 50?
5. Write a solution for n = 5000. Think about how large the scores can get.

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> After your move, the other player stands before a shorter row and has to move. That is the same situation as yours. What do you need to know about it, so that you can compare your two moves?

> [!HINT] Hint 2: the kind of tool you need
> The rest of the row is always one connected piece of the original row. For each piece, store one number: by how much the player to move will finish ahead of the other one, counting only this piece. That number can be negative.

> [!HINT] Hint 3: almost the whole plan
> For a piece with one number, the lead is that number. For a longer piece, there are two moves: take an end, then subtract the lead that the other player has on the remaining piece. Keep the larger result. Go from short pieces to long ones. At the end, the total of all numbers and the lead for the whole row give you the score.

**Check yourself before revealing the walkthrough**

- [ ] `4 5 1 3` gives 8, not 7
- [ ] `2 9 4` gives 6
- [ ] A single number `-5` gives -5
- [ ] 5000 numbers of 1000000000 give 2500000000000
- [ ] I can explain why taking the larger end is not always best

## 3. Interview script: understand the problem (≈4 min)

**Me:** Two players remove numbers from the two ends. What does "play optimally" mean exactly? Does each one want a large score, or do they want to win?

**Interviewer:** Each one wants their own score to be as large as possible.

**Me:** All numbers are taken in the end, so the two scores always have the same sum. What one player gets more, the other one gets less. So "make my score large" and "make your score small" are the same goal. For my calculation this means: the other player's best result is my worst one.

**Interviewer:** Right. Can a player pass?

**Me:** I'd say no, because the statement says that a player removes a number on each move. That matters, since the numbers can be negative. Then I may be forced to take a bad one.

**Interviewer:** Correct, no passing.

**Me:** Let me play the example. My first idea is to take the larger end each time.

```text
take the larger end            take the smaller end first

4 5 1 3    I take 4            4 5 1 3    I take 3
5 1 3      they take 5         4 5 1      they take 4  (or the 1)
1 3        I take 3            5 1        I take 5
1          they take 1         1          they take 1

I have 4 + 3 = 7               I have 3 + 5 = 8
```

**Me:** So the larger end is the wrong move, already in the example. Taking the 4 opens the way to the 5, and the other player gets it. I have to look at what my move leaves behind.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| 1 ≤ n ≤ 5000 | There are n · (n + 1) / 2, about 12.5 million, connected pieces. One small calculation for each is fine. Playing all games is not. |
| −10^9 ≤ x_i ≤ 10^9 | A score can reach 2500 · 10^9 = 2.5 · 10^12, so I need `long`. Negative numbers mean that 0 is not a safe starting value for a maximum. |
| Only the first or last number can be removed | What is left is always a connected piece. Two indices describe it. |
| Time limit 1 s, memory limit 512 MB | A full table of `long` values takes 200 MB. That is allowed, but large. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| Each player maximizes their own score | The sum of both scores is fixed, so this is the same as maximizing the difference. |
| Nobody can pass | Each piece with at least one number has exactly one or two possible moves. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| All numbers are on the second line | The statement says so. I read this one line and split it at the spaces. |
| Only the score is printed, not the moves | So I don't have to store decisions. That will save memory. |

### Edge cases I will keep in mind

- One number, and it is negative: `-5`. The first player must take it.
- Two numbers, both negative: `-3 -1`, answer -1.
- The large number is in the middle: `2 9 4`, answer 6.
- All numbers are equal: `3 3 3 3 3`, answer 9.
- The largest score: 5000 times 1000000000, answer 2500000000000.

## 4. Think out loud: from first idea to best solution

> "I can play all games with a recursion, once for my turn and once for the other player's turn. Then I see that both turns are the same question if I look at the difference of the scores. The rest of the row is always one piece, and there are only 12.5 million pieces, so I store one number for each. I fill the table from short pieces to long ones, and in the end one row of it is enough."

The page [[cses-dice-combinations|Dice Combinations]] explains the words **state**, **memoization** and **table** from the beginning. In short: a state is what I must know to ask a smaller question, and each state is solved once. Here a state is an **interval**: the piece of the row from index l (left) to index r (right).

### Approach 1: Play every game to the end (too slow)

#### What I say out loud

> "mine(l, r, myTurn) is the score that I still collect from the piece l to r. If it's my turn, I try both ends and take the larger result. If it's the other player's turn, I get nothing in this move, and they choose the move that leaves less for me."

#### Intuition

The first player is called "I" and the second one "they". Here are the first two levels for `4 5 1 3`.

```mermaid title="The first two moves of 4 5 1 3"
flowchart TD
    A["I move: 4 5 1 3, larger is 8"] -->|"I take 4"| B["they move: 5 1 3, smaller is 3"]
    A -->|"I take 3"| C["they move: 4 5 1, smaller is 5"]
    B -->|"they take 5"| D["I move: 1 3, I get 3"]
    B -->|"they take 3"| E["I move: 5 1, I get 5"]
    C -->|"they take 4"| F["I move: 5 1 again, I get 5"]
    C -->|"they take 1"| G["I move: 4 5, I get 5"]
```

On the left side I have 4 + 3 = 7, on the right side 3 + 5 = 8. Notice two things. In the "they move" boxes the **smaller** number is passed up, because the other player decides there. And the piece `5 1` appears twice: 4 and 3 were taken in a different order, but the rest is the same.

Such an evaluation, where one level takes the maximum and the next level the minimum, is called **minimax**.

#### Algorithm

1. If the piece is empty, return 0.
2. Work out what I get after the left end was removed, and what I get after the right end was removed.
3. On my turn, add the removed number to each result and return the larger one.
4. On the other player's turn, return the smaller result.

#### Why it is correct

- **All games are covered:** each turn has two moves, and both are followed.
- **The minimum is right:** what is left in the piece is split between the two players. The other player gets most when I get least.
- **It ends:** each call has a piece that is shorter by one number.

#### Dry run

`4 5 1 3`. These are the calls of the first two levels, from the lowest one up.

| Whose turn | Piece | After the left end | After the right end | Result |
|---|---|---|---|---|
| they | `5 1 3` | I get 3 from `1 3` | I get 5 from `5 1` | smaller: 3 |
| they | `4 5 1` | I get 5 from `5 1` | I get 5 from `4 5` | smaller: 5 |
| I | `4 5 1 3` | 4 + 3 = 7 | 3 + 5 = 8 | larger: 8 |

It prints `8`. There are 31 calls for only four numbers.

#### Java code

```java title="Approach 1: play every game to the end (only for small n)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.StringTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        int n = Integer.parseInt(in.readLine().trim());
        StringTokenizer st = new StringTokenizer(in.readLine());
        int[] x = new int[n];
        for (int i = 0; i < n; i++) x[i] = Integer.parseInt(st.nextToken());
        System.out.println(mine(0, n - 1, true, x));
    }

    /** What the first player still collects from x[l..r]. */
    static long mine(int l, int r, boolean myTurn, int[] x) {
        if (l > r) return 0;                                // nothing left
        long afterLeft = mine(l + 1, r, !myTurn, x);
        long afterRight = mine(l, r - 1, !myTurn, x);
        if (myTurn) return Math.max(x[l] + afterLeft, x[r] + afterRight);
        return Math.min(afterLeft, afterRight);             // the other player leaves me less
    }
}
```

#### Time complexity

**O(2^n).** Each call for a non-empty piece makes two calls with one number less. That is exactly 2^(n+1) − 1 calls. I counted 2,047 for n = 10, 2,097,151 for n = 20 and 67,108,863 for n = 25. For n = 50 it would be 2 · 10^15, about 260 days at a rough 10^8 calls per second.

#### Space complexity

**O(n)** for the call stack, because each deeper call has one number less.

#### The bridge to the next approach

> "For n = 25 I make 67 million calls, but a row of 25 numbers has only 325 different pieces. So I should store results. What would I store? For each piece one value for my turn and one for their turn. But wait: a player who stands before the piece `5 1 3` has the same options, whoever it is. If I find a number that describes the piece from the view of the player to move, one value per piece is enough."

### Approach 2: Store the lead for each piece (only for small depth)

#### What I say out loud

> "I look at the **lead**: my score minus the other player's score, counted from now on. lead(l, r) is the best lead that the player to move can reach on this piece. If I take the left number, I'm ahead by x[l]. Then the other player is to move on the rest, and their lead there is lead(l + 1, r). For me this counts negative. So the move is worth x[l] minus that lead."

#### Intuition

This is the step that makes two-player games easy. We do not need two kinds of turns any more, because a change of the player is only a change of the sign.

```text
piece 5 1 3, any player to move

take the 5:   I am ahead by 5.  On "1 3" the other player leads by 2.
              my lead:   5 - 2 = 3
take the 3:   I am ahead by 3.  On "5 1" the other player leads by 4.
              my lead:   3 - 4 = -1

lead of the piece 5 1 3 = the larger one = 3
```

Notice that a lead can be negative: then every move leaves the player behind.

From the lead for the whole row, I get the score back. Let S be the sum of all numbers. The two scores have the sum S, and their difference is the lead. So first score + second score + (first score − second score) = S + lead, and this is twice the first score:

**first score = (S + lead) / 2**

The division has no remainder, because S + lead is twice a whole number. For the example it is (13 + 3) / 2 = 8.

The second idea is a table of stored results, called [[a11-memoization|memoization]]. As the sign for "not known yet", I use `Long.MIN_VALUE`. The value 0 would be wrong: a lead of 0 is a real result, for example for the piece `4 5 1`.

#### Algorithm

1. If l = r, return x[l]. There is only one move.
2. If the lead for (l, r) is stored, return it.
3. Work out x[l] − `lead(l + 1, r)` and x[r] − `lead(l, r - 1)`.
4. Store the larger one and return it.
5. Print (S + `lead(0, n - 1)`) / 2.

#### Why it is correct

- **The lead is the right goal:** S is fixed, so the largest score and the largest lead belong to the same game.
- **The subtraction is right:** after my move, the other player is the player to move on the rest. They reach their best lead there. My final lead is what I took now minus their lead.
- **One value per piece is enough:** the numbers that were taken before do not change what can still happen. They only add a constant to the scores.

#### Dry run

`4 5 1 3`. The leads are stored in this order.

| Order | Piece | Take the left end | Take the right end | Stored lead |
|---|---|---|---|---|
| 1 | `1 3` | 1 − 3 = −2 | 3 − 1 = 2 | 2 |
| 2 | `5 1` | 5 − 1 = 4 | 1 − 5 = −4 | 4 |
| 3 | `5 1 3` | 5 − 2 = 3 | 3 − 4 = −1 | 3 |
| 4 | `4 5` | 4 − 5 = −1 | 5 − 4 = 1 | 1 |
| 5 | `4 5 1` | 4 − 4 = 0, **read** | 1 − 1 = 0 | 0 |
| 6 | `4 5 1 3` | 4 − 3 = 1 | 3 − 0 = 3 | 3 |

There are 13 calls instead of 31. It prints (13 + 3) / 2 = `8`.

#### Java code

```java title="Approach 2: store the lead for each piece (only for small n)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.Arrays;
import java.util.StringTokenizer;

public class Main {
    static final long UNKNOWN = Long.MIN_VALUE;

    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        int n = Integer.parseInt(in.readLine().trim());
        StringTokenizer st = new StringTokenizer(in.readLine());
        int[] x = new int[n];
        long sum = 0;
        for (int i = 0; i < n; i++) {
            x[i] = Integer.parseInt(st.nextToken());
            sum += x[i];
        }
        long[][] memo = new long[n][n];
        for (long[] row : memo) Arrays.fill(row, UNKNOWN);
        System.out.println((sum + lead(0, n - 1, x, memo)) / 2);
    }

    /** Score of the player to move minus score of the other one, on x[l..r] only. */
    static long lead(int l, int r, int[] x, long[][] memo) {
        if (l == r) return x[l];
        if (memo[l][r] != UNKNOWN) return memo[l][r];
        long takeLeft = x[l] - lead(l + 1, r, x, memo);
        long takeRight = x[r] - lead(l, r - 1, x, memo);
        memo[l][r] = Math.max(takeLeft, takeRight);
        return memo[l][r];
    }
}
```

#### Time complexity

**O(n²).** Each piece with at least two numbers is worked out once and makes two calls. Together that is n² − n + 1 calls: 381 for n = 20, and 24,995,001 for n = 5000.

#### Space complexity

**O(n²)** for the table and O(n) for the call stack. For n = 5000 the table has 25 million `long` values of 8 bytes, which is 200 MB. The recursion gets n calls deep. With JDK 17 on my computer, 5000 open calls worked. But the size of the stack depends on the JVM and its settings, and in a browser this depth can be too much. So I don't want to rely on it.

#### The bridge to the next approach

> "The recursion always asks for pieces that are shorter by one number. So I know the order in advance: first the short pieces, then the long ones. Then I need no recursion and no sign for unknown values. I fill the table with two loops."

### Approach 3: Fill a table of all pieces

#### What I say out loud

> "`lead[l][r]` needs two neighbours: `lead[l + 1][r]`, the row below, and `lead[l][r - 1]`, the place to the left. So I let l run from the last index down to 0, and r from l + 1 upwards. Then both are ready."

#### Intuition

Filling a table with loops is called [[a11-tabulation|tabulation]]. This is the finished table for `4 5 1 3`.

```text
lead[l][r]     r = 0    1    2    3
               x = 4    5    1    3

      l = 0        4    1    0   [3]      row filled last
      l = 1             5    4    3 (a)
      l = 2                  1    2
      l = 3                       3       row filled first

[3] reads:  (a) below it: 4 - 3 = 1      take the left end, 4
            0 to its left: 3 - 0 = 3     take the right end, 3
```

Notice that the diagonal holds the numbers themselves: pieces of length 1. Each step to the right or up makes the piece longer by one. The lower left half stays empty, because l can't be larger than r. A table like this, with one place for each connected piece, is called **[[a11-partition-dp|interval DP]]**.

You can also fill it by length: all pieces of length 2, then all of length 3, and so on. That is the same calculation in another valid order. Going row by row is kinder to the memory, because neighbours in a row are stored next to each other.

#### Algorithm

1. For l from n − 1 down to 0: set `lead[l][l] = x[l]`.
2. For r from l + 1 to n − 1: `lead[l][r]` is the larger one of x[l] − `lead[l + 1][r]` and x[r] − `lead[l][r - 1]`.
3. Print (S + `lead[0][n - 1]`) / 2.

#### Why it is correct

**Invariant:** when the loops arrive at (l, r), all rows below l are final, and in row l all places before r are final.

The entry reads one place from the row below and one from the same row further left. Both are final. The rule is the one from Approach 2, and the diagonal holds the pieces with only one move.

#### Dry run

`4 5 1 3`, all entries in the order of the loops.

| l | r | Piece | x[l] − below | x[r] − left | `lead[l][r]` |
|---|---|---|---|---|---|
| 3 | 3 | `3` | | | 3 |
| 2 | 2 | `1` | | | 1 |
| 2 | 3 | `1 3` | 1 − 3 = −2 | 3 − 1 = 2 | 2 |
| 1 | 1 | `5` | | | 5 |
| 1 | 2 | `5 1` | 5 − 1 = 4 | 1 − 5 = −4 | 4 |
| 1 | 3 | `5 1 3` | 5 − 2 = 3 | 3 − 4 = −1 | 3 |
| 0 | 0 | `4` | | | 4 |
| 0 | 1 | `4 5` | 4 − 5 = −1 | 5 − 4 = 1 | 1 |
| 0 | 2 | `4 5 1` | 4 − 4 = 0 | 1 − 1 = 0 | 0 |
| 0 | 3 | `4 5 1 3` | 4 − 3 = 1 | 3 − 0 = 3 | 3 |

It prints `8`.

#### Java code

```java title="Approach 3: fill a table of all pieces"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.StringTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        int n = Integer.parseInt(in.readLine().trim());
        StringTokenizer st = new StringTokenizer(in.readLine());
        int[] x = new int[n];
        long sum = 0;
        for (int i = 0; i < n; i++) {
            x[i] = Integer.parseInt(st.nextToken());
            sum += x[i];
        }

        long[][] lead = new long[n][n];                     // lead[l][r] belongs to the piece x[l..r]
        for (int l = n - 1; l >= 0; l--) {
            lead[l][l] = x[l];
            for (int r = l + 1; r < n; r++) {
                long takeLeft = x[l] - lead[l + 1][r];
                long takeRight = x[r] - lead[l][r - 1];
                lead[l][r] = Math.max(takeLeft, takeRight);
            }
        }
        System.out.println((sum + lead[0][n - 1]) / 2);
    }
}
```

#### Time complexity

**O(n²).** The inner loop runs n · (n − 1) / 2 times in total. For n = 5000 these are 12,497,500 steps with two subtractions and one comparison each. At a rough 10^8 simple steps per second, that is well below the limit of 1 second.

#### Space complexity

**O(n²)**: 5000 · 5000 · 8 bytes = 200 MB. Almost half of it is never used. The limit of 512 MB allows it, but it is a lot of memory for one number.

#### The bridge to the next approach

> "Row l reads only row l + 1 and itself. All rows further down are never read again. So two rows are enough. And if I look closely, one is enough: the value below is exactly the old value of the place that I'm about to overwrite."

### Approach 4: Keep one row (recommended)

#### What I say out loud

> "I keep one array `lead`, with one place for each right end r. Before I write `lead[r]`, it still holds the value for the piece l + 1 to r. That's the row below. And `lead[r - 1]` was already overwritten in this round, so it holds the piece l to r − 1. These are exactly the two values I need."

#### Intuition

This is the round for l = 0 in the example, at the moment when r = 3 is worked out.

```text
              r = 0       1       2       3
lead            4       1       0      |  3
              new     new     new      |  old: piece 5 1 3
              l = 0   l = 0   l = 0    |  l = 1

lead[3] = max( x[0] - lead[3] , x[3] - lead[2] )
        = max(   4  -    3    ,   3  -    0    ) = 3
                      old             new
```

Notice the border between new and old values. It moves to the right with r. That is why r must go **upwards**. If r ran downwards, `lead[r - 1]` would still be an old value, and it would belong to the wrong piece.

#### Algorithm

1. For l from n − 1 down to 0: add x[l] to the sum, and set `lead[l] = x[l]`.
2. For r from l + 1 to n − 1: `lead[r]` becomes the larger one of x[l] − `lead[r]` and x[r] − `lead[r - 1]`.
3. Print (sum + `lead[n - 1]`) / 2.

#### Why it is correct

**Invariant:** after the round for l, `lead[r]` is the lead for the piece l to r, for every r ≥ l.

- For r = l, the piece has one number, and the value is set directly.
- For r > l, the right side reads `lead[r]` before it is overwritten. By the invariant of the round before, it belongs to the piece l + 1 to r. The place `lead[r - 1]` was finished a moment ago and belongs to the piece l to r − 1.
- After the last round, l is 0, and `lead[n - 1]` belongs to the whole row.

**The 30-second version to say to the interviewer:**

> "What's left is always a connected piece. For each piece I store the lead: the score of the player to move minus the score of the other one, if both play well. Taking an end is worth that number minus the lead on the rest, because then the other player is to move. I take the better of the two ends. Pieces grow to the left in the outer loop and to the right in the inner loop, so both smaller pieces are ready. The score is the sum plus the lead, divided by two."

#### Dry run

`4 5 1 3`. A dot stands for a place that has no meaning yet.

| l | Steps for r = l + 1, … | `lead` after the round |
|---|---|---|
| 3 | none | `. . . 3` |
| 2 | r = 3: max(1 − 3, 3 − 1) = 2 | `. . 1 2` |
| 1 | r = 2: max(5 − 1, 1 − 5) = 4; r = 3: max(5 − 2, 3 − 4) = 3 | `. 5 4 3` |
| 0 | r = 1: max(4 − 5, 5 − 4) = 1; r = 2: max(4 − 4, 1 − 1) = 0; r = 3: max(4 − 3, 3 − 0) = 3 | `4 1 0 3` |

The sum is 13. It prints (13 + 3) / 2 = `8`.

#### Java code

```java title="Approach 4: keep one row (recommended)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.StringTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        int n = Integer.parseInt(in.readLine().trim());
        StringTokenizer st = new StringTokenizer(in.readLine());
        int[] x = new int[n];
        for (int i = 0; i < n; i++) x[i] = Integer.parseInt(st.nextToken());

        long sum = 0;
        long[] lead = new long[n];                          // lead[r] belongs to the piece x[l..r]
        for (int l = n - 1; l >= 0; l--) {
            sum += x[l];
            lead[l] = x[l];
            for (int r = l + 1; r < n; r++) {
                long takeLeft = x[l] - lead[r];             // old value: the piece l + 1 .. r
                long takeRight = x[r] - lead[r - 1];        // new value: the piece l .. r - 1
                lead[r] = Math.max(takeLeft, takeRight);
            }
        }
        System.out.println((sum + lead[n - 1]) / 2);
    }
}
```

#### Time complexity

**O(n²)**, the same 12,497,500 steps for n = 5000.

#### Space complexity

**O(n)**: 5000 `long` values, which is 40 kB instead of 200 MB.

#### The bridge to the alternative

> "For n = 5000 I'm done. But 12.5 million pieces would become 5 · 10^11 for a million numbers. There is a trick for this, and it starts from the greedy idea that failed: when is taking the larger end right after all?"

### Alternative: Remove the peaks, then take the larger end (O(n), hard to prove)

#### What I say out loud

> "Taking the larger end is wrong if it opens the way to something bigger. In `4 5 1 3` the 5 is such a hidden peak. If the row has no peak inside, the largest remaining number is always at an end, and nothing bigger is hidden. So I get rid of the peaks first."

#### Intuition

Take three neighbours a, b, c, where b is at least as large as a and c. Nobody likes to take a, because then the other player gets b. If it happens anyway, the natural order is: one player takes a, the other one b, and the first one c. The first one gains a − b + c, and then the other one is to move. That is the same as taking **one** number a − b + c. So the rule is to replace the three by this one number.

```text
4 5 1 3      5 is a peak between 4 and 1:   4 - 5 + 1 = 0
0 3          no peak inside, take the larger end each time:

first player takes 3, second player takes 0:   lead 3 - 0 = 3
score = (13 + 3) / 2 = 8
```

Notice that the sum 13 is the sum of the original numbers. The short row is used only for the lead.

#### Algorithm

1. Go through the numbers and put each on a stack. While the middle one of the top three is at least as large as its two neighbours, replace the three by a − b + c.
2. Now the row falls first and then rises. Take the larger end again and again. Add it for the first player and subtract it for the second one.
3. Print (sum + lead) / 2.

#### Why it is correct

The second step can be proved in a few lines. After step 1, the largest number of any remaining piece is at one of its ends. So "take the larger end" takes the numbers in falling order: a₁ ≥ a₂ ≥ a₃ …, with the lead a₁ − a₂ + a₃ − …. Now use induction over the length: suppose this is right for all shorter rows. If a player takes the k-th largest number first instead, both continue in falling order on the shorter row. The signs of all later numbers stay the same, and the lead gets smaller by 2 · (a₁ − a₂ + … ± a₍ₖ₋₁₎) for odd k, or by 2 · (a₁ − a₂ + … − aₖ) for even k. Both sums consist of pairs a₁ − a₂, a₃ − a₄, … that are never negative. So the change never helps.

For the first step I have only given the reason why it is plausible. It has to be shown that no player gains by stopping in the middle of a, b, c, and that proof is long. I did not write it down here. Instead I compared the program with the table on 2,000,000 random rows of up to 10 small numbers, negative ones included, and on one row with 5000 large numbers. There was no difference. In an interview I would say exactly this: a known trick, tested, not proved by me.

#### Dry run

`4 5 1 3`. First the stack:

| Next number | Top three with a peak? | Stack after |
|---|---|---|
| 4 | no, only one number | `4` |
| 5 | no, only two numbers | `4 5` |
| 1 | yes, 5 between 4 and 1: 4 − 5 + 1 = 0 | `0` |
| 3 | no, only two numbers | `0 3` |

Then the larger end: the first player takes 3, the second one takes 0. The lead is 3 − 0 = 3. It prints (13 + 3) / 2 = `8`.

#### Java code

```java title="Alternative: remove the peaks, then take the larger end"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.StringTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        int n = Integer.parseInt(in.readLine().trim());
        StringTokenizer st = new StringTokenizer(in.readLine());
        long sum = 0;
        long[] s = new long[n];                             // a stack; s[0..size-1] has no inner peak
        int size = 0;
        for (int i = 0; i < n; i++) {
            int x = Integer.parseInt(st.nextToken());
            sum += x;
            s[size++] = x;
            while (size >= 3 && s[size - 2] >= s[size - 3] && s[size - 2] >= s[size - 1]) {
                s[size - 3] = s[size - 3] - s[size - 2] + s[size - 1];
                size -= 2;
            }
        }

        long lead = 0;
        int sign = 1;                                       // +1: first player, -1: second player
        for (int i = 0, j = size - 1; i <= j; sign = -sign) {
            long larger = s[i] >= s[j] ? s[i++] : s[j--];
            lead += sign * larger;
        }
        System.out.println((sum + lead) / 2);
    }
}
```

#### Time complexity

**O(n).** Each number is put on the stack once, and each replacement makes the stack shorter by two. So there are fewer than n / 2 replacements. The second loop takes at most n steps.

#### Space complexity

**O(n)** for the stack.

## 5. Comparison table

n = the length of the row. No approach depends on chance.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Play every game | O(2^n) | O(2^n) | O(n) call stack |
| 2. Store the lead for each piece | O(n²) | O(n²) | O(n²), calls n deep |
| 3. Fill a table of all pieces | O(n²) | O(n²) | O(n²), 200 MB for n = 5000 |
| 4. Keep one row | O(n²) | O(n²) | O(n), 40 kB for n = 5000 |
| Alternative: remove the peaks | O(n) | O(n) | O(n) |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Play every game | Follows the rules word by word | Hopeless from about n = 30 | To explain "best for me, worst for them", and for tests |
| 2. Store the lead | Short; the order comes by itself | 200 MB and 5000 open calls | If you think in recursions and n is small |
| 3. Table of all pieces | Easy to draw and to check; answers questions about every piece | 200 MB | If the moves are wanted, or many pieces are asked for |
| 4. One row | The same work with almost no memory | The direction of the inner loop must be right | The answer in an interview |
| Alternative: remove the peaks | Fast for millions of numbers | The proof is long, and it is easy to forget the rule | Only if n is far too large for n² |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 4. Say the recursion with the lead first. It contains the whole idea. Draw the small table, and then write the version with one row.

**Is it optimal?** Not in theory, since the alternative needs only O(n). For n = 5000 it makes no practical difference: 12.5 million small steps are enough. Every number must be read, so O(n) is a lower limit for any method.

**When another one is better in practice:** Approach 3, if you must print the moves or answer questions about other pieces of the same row.

**Where to stop:** after Approach 4. Mention that a linear method exists if you know it, and say honestly that you would have to look up the proof.

## 7. Interview script: code it and test it

### What I say while coding

> "All values are `long`. The sum of 5000 numbers of 10^9 is 5 · 10^12, and an `int` ends at about 2.1 · 10^9."

> "The outer loop moves the left end from right to left. I add up the sum in the same loop."

> "`lead[l] = x[l]` starts the round. It's the piece with one number."

> "The inner loop goes upwards. `lead[r]` on the right side is the old value, for the piece without x[l]. `lead[r - 1]` is new, for the piece without x[r]."

> "At the end I print the sum plus the lead, divided by two. This division is always exact, also for negative values."

I read the input with a `BufferedReader` and a `StringTokenizer`. For 5000 numbers a `Scanner` would be fast enough too, but this way is a good habit on CSES.

### Testing out loud

**Example 1 (normal case), `4 5 1 3`:** the table above ends with `4 1 0 3`. The sum is 13. It prints `8`. Correct.

**One negative number, `-5`:** `lead` is `-5`, the sum is −5. (−5 − 5) / 2 = −5. It prints `-5`. Correct: the player must take it.

**Two negative numbers, `-3 -1`:** l = 1 gives `. -1`. For l = 0 and r = 1: max(−3 − (−1), −1 − (−3)) = max(−2, 2) = 2. The sum is −4, so (−4 + 2) / 2 = −1. It prints `-1`. Correct: I take the −1 and leave the −3.

**The large number in the middle, `2 9 4`:** l = 2 gives `. . 4`. l = 1 gives `. 9 5`. For l = 0: r = 1 gives max(2 − 9, 9 − 2) = 7, and r = 2 gives max(2 − 5, 4 − 7) = −3. The sum is 15, so (15 − 3) / 2 = 6. It prints `6`. Correct. The lead is negative: the first player is behind by 3.

**All equal, `3 3 3 3 3`:** a piece with an odd length has the lead 3, one with an even length has 0. The sum is 15, so (15 + 3) / 2 = 9. It prints `9`. Correct: three of the five numbers.

**The largest score, 5000 times 1000000000:** the length is even, so the lead is 0. The sum is 5 · 10^12. It prints `2500000000000`. Correct.

**Official tests:** Approaches 2, 3 and 4 and the alternative pass all 10 CSES tests stored with this site. Approach 1 passes the seven tests with at most 10 numbers. The other three have 5000 numbers.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 4 min | No passing, negative numbers, fixed sum of both scores |
| By hand | 5 min | `4 5 1 3`; the larger end is wrong |
| Recursion | 6 min | Two moves, the lead, subtract the other player's lead |
| Table | 6 min | One value per piece, order of filling, 12.5 million steps |
| Code | 6 min | One row, `long`, score from sum and lead |
| Test | 5 min | `4 5 1 3`, `-5`, `2 9 4` |
| Challenges and follow-ups | 13 min | Greedy, weak opponents, moves, longer rows |

**Where the time should go:** into the definition of the lead. If you can say "the player to move, minus the other one, on this piece only", the code is short.

**If you get stuck:**

1. If the change of players confuses you, write two functions, one for each player. Merge them later.
2. If you don't like the lead, store the score of the player to move. Then a move is worth x[l] plus the sum of the rest minus the other player's score there. It needs the sum of each piece in addition, but it is correct.
3. If the order of filling is unclear, draw the small triangle for four numbers and mark which two places an entry reads.

## 9. Interviewer challenges

### About the game

#### Why not always take the larger end?

**What they are testing:** whether you test a natural rule before you use it.

**How to reason:** what becomes available for the other player after this move?

**What I say:** "The example refutes it. In `4 5 1 3` the larger end is 4. Then the 5 is free, and the other player takes it. I end with 7. If I take the 3 first, the 5 is still behind the 4 and the 1. Whichever of them is removed, I get the 5, so I reach 8."

**Nuance:** the rule is right if no larger number is hidden behind the ends, that means if the row first falls and then rises, such as `5 1 3`. The alternative above is built on this.

#### What if the other player makes mistakes?

**What they are testing:** whether you know what "optimal" promises.

**How to reason:** I computed the best result against the strongest reply. What happens after a weaker reply?

**What I say:** "The number is a guarantee. If I always play by the table, I get at least this score, whatever the other player does. The table contains every piece, so I can continue from any position. A mistake by the other player can only help me."

**Nuance:** against a player with a known weakness, another first move could bring even more. For that I would need a model of this player. The problem doesn't ask for it.

### About the method

#### Why do you subtract the lead of the rest?

**What they are testing:** the central idea of the solution.

**How to reason:** who is the player to move after my move?

**What I say:** "`lead` is always seen from the player to move. After my move, that's the other player. So `lead` of the rest is their score minus mine. I want mine minus theirs, so I turn the sign. If I added it, I would pretend that we work together."

**Nuance:** this works because the sum of both scores is fixed. Such games are called **zero-sum** games after taking differences: what one gains, the other loses. With three players one number per piece would not be enough.

#### In the one-row version, how do you know which values are old and which are new?

**What they are testing:** whether you can defend the memory trick or have only memorized it.

**How to reason:** follow one place through one round.

**What I say:** "In the round for l, places before r are already written and belong to pieces that start at l. The place r and everything after it still belong to pieces that start at l + 1. Taking the left end leads to l + 1, so I need the old value at r. Taking the right end leads to r − 1 with the same l, so I need the new value at r − 1."

**Nuance:** if the inner loop runs downwards, `4 5 1 3` gives 7 instead of 8. For `2 9 4` the wrong loop still gives 6 by luck, so one test is not enough.

## 10. Follow-up questions the interviewer might ask

**"Who wins, and by how much?"**
Print the sign and the size of `lead[n - 1]`. The sum is not needed. O(n²) time, O(n) space. If n is even and all numbers are positive, there is a surprising shortcut: see [[nc-stone-game|Stone Game]].

**"Print the moves of a perfect game."**
With one row the decisions are lost. Store one bit for each piece: left or right. That is 12.5 million bits for the used half, or 25 million bits (about 3 MB) for a full square. Then start with the whole row and follow the bits. O(n²) time, and the printing takes n steps.

**"Many questions: what is the score if the game is played on x[a..b]?"**
Fill the full table once in O(n²) and keep it. Add running totals for the sums. Each answer is then (sum of a..b + `lead[a][b]`) / 2 in O(1). The memory is O(n²).

**"A player may take between 1 and k numbers from one of the ends."**
The state is the same. An entry now has up to 2k moves, and each one is the sum of the taken numbers minus the lead of the rest. O(n² · k) time. The table must keep k rows and k columns back, so I would keep the full table: O(n²) space.

**"What if n is one million?"**
n² is 10^12, too slow. The alternative above needs O(n) time and space. I would say that its first step needs a proof that I can't give from memory.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Taking the larger end.** `4 5 1 3` gives `7` instead of `8` (verified).
- **Adding the lead of the rest.** With `x[l] + lead[r]` and `x[r] + lead[r - 1]`, every number is added, and `4 5 1 3` prints `13` (verified), the sum of the whole row.
- **Printing the lead.** The lead for `4 5 1 3` is 3, but the score is asked for: (13 + 3) / 2 = 8.
- **Assuming that the first player always gets at least half.** In `2 9 4` the first player gets 6 of 15.

### Implementation mistakes

> [!MISTAKE] Using int
> For three numbers of 1000000000, a version with `int` prints `-147483648` instead of `2000000000` (verified): the sum plus the lead is 4 · 10^9, and that does not fit. The CSES tests stored with this site contain only small numbers, so they do not show the mistake. The limits in the statement do.

- **Letting l run upwards in the table.** Then `lead[l + 1][r]` is still 0. `4 5 1 3` prints `8` by luck, but `2 9 4` prints `8` instead of `6` (verified).
- **Letting r run downwards in the one-row version.** `4 5 1 3` prints `7` (verified).
- **Forgetting `lead[l] = x[l]`.** `2 9 4` prints `5` (verified).
- **Using 0 as "not known yet" in Approach 2.** The results stay right, but pieces with the lead 0 are worked out again each time. A row of only zeros becomes exponential.

## 12. Pattern recognition

**The pattern:** a game for two players on a row, solved with a table over intervals. The entry is the lead of the player to move, and a move is worth its gain minus the entry of the rest.

**Signals in the problem statement:**

- Two players move alternately, and both play optimally.
- What one player gets, the other one does not get.
- Things are removed only at the ends, so the rest is a connected piece.
- n is at most a few thousand, so n² pieces are fine.

**Related problems in this list:**

- [[nc-stone-game|Stone Game]]: the same rules with an even number of positive piles, and only the question who wins.
- [[nc-stone-game-ii|Stone Game II]]: taking only from the front, with a limit that grows during the game.
- [[nc-stone-game-iii|Stone Game III]]: one to three stones from the front, with negative values.
- [[nc-burst-balloons|Burst Balloons]]: also a table over intervals, but with one player and a split in the middle.
- [[cses-rectangle-cutting|Rectangle Cutting]]: small sizes first, then larger ones.

**Takeaway:** in a two-player game, store the lead of the player to move. Then a change of turns is only a minus sign.

## 13. 60-second revision card

**Key insight:** taking an end is worth that number minus the other player's lead on the rest. Score = (sum + lead) / 2.

**Invariant:** after the round for l, `lead[r]` is the best lead of the player to move on x[l..r].

**Complexity:** O(n²) time, 12.5 million steps for n = 5000. O(n) space.

**Code skeleton:**

```java title="Removal Game with one row"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.StringTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        int n = Integer.parseInt(in.readLine().trim());
        StringTokenizer st = new StringTokenizer(in.readLine());
        int[] x = new int[n];
        for (int i = 0; i < n; i++) x[i] = Integer.parseInt(st.nextToken());
        long sum = 0;
        long[] lead = new long[n];
        for (int l = n - 1; l >= 0; l--) {
            sum += x[l];
            lead[l] = x[l];
            for (int r = l + 1; r < n; r++) lead[r] = Math.max(x[l] - lead[r], x[r] - lead[r - 1]);
        }
        System.out.println((sum + lead[n - 1]) / 2);
    }
}
```

**Main traps:**

- Subtract the lead of the rest, never add it.
- l runs downwards, r runs upwards.
- `long` for the sum and the leads.
- The larger end is not always the best move.
- Print the score, not the lead.

**What to say in one breath:** "The rest of the row is always a connected piece. For each piece I store how far the player to move finishes ahead. Taking an end is worth its value minus the lead on what remains, and I keep the better end. Left ends run down, right ends run up, one row is enough. The score is the sum plus the lead, divided by two, and it needs 64-bit numbers."
