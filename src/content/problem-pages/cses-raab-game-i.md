---
problemId: cses-raab-game-i
title: Raab Game I
source: cses
sourceUrl: https://cses.fi/problemset/task/3399
difficulty: easy
patterns: [introductory, constructive-algorithms, permutations, cyclic-shift]
relatedLessons: [a9-permutations, a9-pruning, a14-brute-force-first, a1-time-complexity]
companies: []
timeToSolve: 25
---

## 1. Problem restatement

Two players each have n cards with the numbers 1 to n. In every turn, both put one card on the table. The higher card scores one point for its owner. Two equal cards score nothing. After n turns all cards are played.

You get n and the final score: a points for the first player and b for the second. Decide whether a game can end like this. If yes, print `YES` and show one such game: the cards of player 1 in the order they are played, and below them the cards of player 2. If no, print `NO`. There are t such tests.

**Example 1** (the CSES example)

```text
Input     Output of my program
5
4 1 2     YES
          1 2 3 4
          1 3 4 2
2 0 1     NO
3 0 0     YES
          1 2 3
          1 2 3
2 1 1     YES
          1 2
          2 1
4 4 1     NO
```

In the first game, turn 1 is a tie. Player 2 wins the turns 2 and 3, and player 1 wins turn 4 with 4 against 2. That is 1 : 2. The CSES page prints a different game for this test, and both are right.

**Example 2** (an extra example)

- Input: `5 2 1` gives `YES`, for example with the rows `1 2 3 4 5` and `1 2 5 3 4`.
- Input: `4 3 0` gives `NO`.

**What the problem statement guarantees**

- 1 ≤ t ≤ 1000.
- 1 ≤ n ≤ 100 and 0 ≤ a, b ≤ n.
- Any valid game is accepted.
- Time limit: 1 second (memory limit 512 MB).

## 2. Practice first: try it before reading on

If you have not solved this yet, stop here and try. Two rows of small paper cards are a good tool.

**How to practise**

1. Set a timer for 25 minutes and talk out loud.
2. Play with n = 3. Write down all scores that you can reach.
3. Look at the scores that you can't reach. Try to say why.
4. Find a game for n = 5 that ends 2 : 3. Then find one that ends 4 : 1.
5. Write the program and test it with both examples.

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> A turn gives one point or none. How many turns must be ties if the score is a : b? Which cards would you use for the ties?

> [!HINT] Hint 2: the kind of tool you need
> Let player 1 play the cards in rising order. Now slide the row of player 2 by some places, and move the cards that fall off the end to the front (a cyclic shift). Count the points for each shift of five cards.

> [!HINT] Hint 3: almost the whole plan
> The answer is NO if a + b > n, or if exactly one of a and b is 0. Otherwise, let the cards 1 to n − a − b be ties. Among the remaining m = a + b cards, player 2 answers each card with the card that is a higher. If that card does not exist, subtract m. The last a cards of player 1 then meet smaller cards.

**Check yourself before revealing the walkthrough**

- [ ] `3 0 0` gives YES with two equal rows
- [ ] `2 0 1` and `4 3 0` give NO, and I can say why
- [ ] `4 2 2` works, where no turn is a tie
- [ ] `1 1 1` gives NO
- [ ] I can prove that my program never says NO by mistake

## 3. Interview script: understand the problem (≈3 min)

**Me:** Both players have the same cards, 1 to n, and each card is played exactly once?

**Interviewer:** Yes.

**Me:** So a game is two permutations of 1 to n. A **permutation** is an order in which each number comes once. And any game with the right score is fine?

**Interviewer:** Any one of them.

**Me:** The score only depends on which cards meet, not on the turn in which they meet. So I can sort the turns by the card of player 1. Then his row is always 1, 2, …, n, and I only have to find the row of player 2.

**Interviewer:** Good. That's one unknown row less.

**Me:** Let me try n = 3 by hand and list all six rows of player 2.

```text
player 1:   1 2 3
player 2:   1 2 3     0 : 0
            1 3 2     1 : 1
            2 1 3     1 : 1
            2 3 1     1 : 2
            3 1 2     2 : 1
            3 2 1     1 : 1
```

**Me:** The scores 1 : 0, 2 : 0 and 0 : 1 never appear. It looks as if one player can't score alone. I'll have to find a reason for that.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| n ≤ 100 | There are 100! orders, so I can't try them all. |
| t ≤ 1000 | Up to 100,000 cards per player in total. Even n² steps per test are fine: 10^7 together. |
| 0 ≤ a, b ≤ n | a + b can be larger than n. Then the answer is NO. |
| Any valid game is accepted | I may choose the game that is easiest to describe. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| Equal cards give no point | Ties are how I get rid of extra turns. |
| Each card is played exactly once | I must check that my row for player 2 is a permutation. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| Player 1 may play 1, 2, …, n in this order | Sorting the turns doesn't change the score. |
| A blank at the end of a line is fine | CSES compares the numbers, not the blanks. |

### Edge cases I will keep in mind

- n = 1 with 0 : 0 and with 1 : 1.
- 0 : 0, where all turns are ties.
- One player has 0 points and the other one has some.
- a + b = n, where there is no tie.
- a + b > n.

## 4. Think out loud: from first idea to best solution

> "I can try the rows of player 2 for small n. That shows me which scores exist. Then I look for a pattern that I can write down directly. Ties are easy, so the real question is how to get exactly a and b points from a + b cards."

### Approach 1: Search the order of player 2 (too slow)

#### What I say out loud

> "Player 1 plays 1, 2, …, n. For each card, I try all unused cards of player 2. I keep the score, and I stop a branch as soon as one player has too many points."

#### Intuition

This is **backtracking**: make a choice, go on, and take the choice back if it leads nowhere. The lesson [[a9-permutations|Permutations]] uses the same frame. Points never go away, so a branch with too many points can be cut. This is called [[a9-pruning|pruning]].

```mermaid title="The search for n = 3 and the score 1 : 1"
flowchart TD
    R["empty, 0 : 0"] --> A["1 meets 1, 0 : 0"]
    A --> B["2 meets 2, 0 : 0"]
    B --> C["3 meets 3, 0 : 0: wrong score"]
    A --> D["2 meets 3, 0 : 1"]
    D --> E["3 meets 2, 1 : 1: found"]
```

Notice that the first complete row fails, and the search only takes back the last two cards. The card 1 stays where it is.

#### Algorithm

1. `place(c, x, y)`: player 1 plays card c, and the score is x : y.
2. If x > a or y > b, return false. If all cards are placed, return whether the score is a : b.
3. Try each unused card d as the answer to c. Add a point for the higher card, and call `place` for c + 1.
4. If no card works, return false.

#### Why it is correct

The search goes through all rows of player 2. It leaves out only branches with too many points, and these can't lead to a : b. So it finds a game if there is one. A returned row has each card once, because `used` blocks a second use.

#### Dry run

The test `4 1 2`. The row shows the answers of player 2 so far.

| Call | Row of player 2 | Score | Decision |
|---|---|---|---|
| 1 | empty | 0 : 0 | try 1 |
| 2 | `1` | 0 : 0 | try 2 |
| 3 | `1 2` | 0 : 0 | try 3 |
| 4 | `1 2 3` | 0 : 0 | try 4 |
| 5 | `1 2 3 4` | 0 : 0 | complete, wrong score |
| 6 | `1 2 4` | 0 : 1 | try 3 |
| 7 | `1 2 4 3` | 1 : 1 | complete, wrong score |
| 8 | `1 3` | 0 : 1 | try 2 |
| 9 | `1 3 2` | 1 : 1 | try 4 |
| 10 | `1 3 2 4` | 1 : 1 | complete, wrong score |
| 11 | `1 3 4` | 0 : 2 | try 2 |
| 12 | `1 3 4 2` | 1 : 2 | complete, **found** |

#### Java code

```java title="Approach 1: search the order of player 2 (only for small n)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.StringTokenizer;

public class Main {
    static int n, a, b;
    static int[] second;                                    // second[c] = the card that answers card c
    static boolean[] used;

    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        int t = Integer.parseInt(in.readLine().trim());
        StringBuilder out = new StringBuilder();
        while (t-- > 0) {
            StringTokenizer st = new StringTokenizer(in.readLine());
            n = Integer.parseInt(st.nextToken());
            a = Integer.parseInt(st.nextToken());
            b = Integer.parseInt(st.nextToken());
            second = new int[n + 1];
            used = new boolean[n + 1];
            if (!place(1, 0, 0)) {
                out.append("NO\n");
                continue;
            }
            out.append("YES\n");
            for (int c = 1; c <= n; c++) out.append(c).append(' ');
            out.append('\n');
            for (int c = 1; c <= n; c++) out.append(second[c]).append(' ');
            out.append('\n');
        }
        System.out.print(out);
    }

    /** Player 1 plays card c now. The score so far is x : y. Can the rest be completed to a : b? */
    static boolean place(int c, int x, int y) {
        if (x > a || y > b) return false;                   // points never go away
        if (c > n) return x == a && y == b;
        for (int d = 1; d <= n; d++) {
            if (used[d]) continue;
            used[d] = true;
            second[c] = d;
            if (place(c + 1, c > d ? x + 1 : x, c < d ? y + 1 : y)) return true;
            used[d] = false;
        }
        return false;
    }
}
```

#### Time complexity

**O(n! · n)** in the worst case. The search has at most about 2.72 · n! calls, and each one tries n cards. The hard inputs are those with no solution and high limits, because then nothing is cut. For `10 9 9`, I counted 9,864,101 calls. For n = 12 that would be more than 10^9. An unlucky YES is slow too: `12 6 6` needed 104,371,328 calls.

#### Space complexity

**O(n)** for the row, the marks and the recursion.

#### The bridge to the next approach

> "The rows that I find have a shape. For `4 1 2` it's `1 3 4 2`: a tie, and then the cards 2, 3, 4 moved by one place. For n = 3, the rows `2 3 1` and `3 1 2` are also moved rows, with 1 : 2 and 2 : 1. So maybe I don't need all orders. There are only m different shifts of m cards. I can count the points for each of them."

### Approach 2: Ties, then try every shift

#### What I say out loud

> "Exactly a + b turns give a point. So n − a − b turns must be ties. I use the smallest cards for them. For the other cards I try every cyclic shift, count the points, and take a shift with the right score."

#### Intuition

A **cyclic shift** moves all cards by the same number of places. Cards that fall off one end come back in at the other end. Here are all shifts of three cards:

```text
player 1     1 2 3
shift 0      1 2 3     = = =     0 : 0
shift 1      2 3 1     < < >     1 : 2
shift 2      3 1 2     < > >     2 : 1
```

Notice the pattern of the signs. First come some turns that player 2 wins, and then some turns that player 1 wins. Each further step of the shift turns one `<` into a `>`.

#### Algorithm

1. Let m = a + b. If m > n, the answer is NO.
2. The cards 1 to n − m of player 2 meet equal cards.
3. For each shift from 0 to m − 1: card c among the largest m cards meets `c + shift`, or `c + shift - m` if that is above n. Count the points of both players.
4. Take the first shift with the score a : b. If there is none, the answer is NO.

#### Why it is correct

A printed game has the right score, because the program counted it. Each row is a permutation, since a cyclic shift only moves cards.

But is a NO always right? The program tries only a few games. I need a proof that these are enough. It comes in the next approach. For now I have evidence: the search of Approach 1 and the shifts agree for all scores with n up to 7.

#### Dry run

The test `4 1 2`: m = 3, and card 1 is a tie.

| `shift` | Row of player 2 | Score | Decision |
|---|---|---|---|
| 0 | `1 2 3 4` | 0 : 0 | go on |
| 1 | `1 3 4 2` | 1 : 2 | **found** |

The test `5 2 1` gives 0 : 0 for shift 0, 1 : 2 for shift 1 with `1 2 4 5 3`, and 2 : 1 for shift 2 with `1 2 5 3 4`.

#### Java code

```java title="Approach 2: ties, then try every shift"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.StringTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        int t = Integer.parseInt(in.readLine().trim());
        StringBuilder out = new StringBuilder();
        while (t-- > 0) {
            StringTokenizer st = new StringTokenizer(in.readLine());
            int n = Integer.parseInt(st.nextToken());
            int a = Integer.parseInt(st.nextToken());
            int b = Integer.parseInt(st.nextToken());
            int shift = findShift(n, a, b);
            if (shift < 0) {
                out.append("NO\n");
                continue;
            }
            out.append("YES\n");
            for (int c = 1; c <= n; c++) out.append(c).append(' ');
            out.append('\n');
            for (int c = 1; c <= n; c++) out.append(answer(c, n, a + b, shift)).append(' ');
            out.append('\n');
        }
        System.out.print(out);
    }

    /** Tries every shift of the largest a + b cards. Returns -1 if no shift gives the score a : b. */
    static int findShift(int n, int a, int b) {
        int m = a + b;
        if (m > n) return -1;                               // more points than turns
        for (int shift = 0; shift == 0 || shift < m; shift++) {
            int x = 0, y = 0;
            for (int c = 1; c <= n; c++) {
                int d = answer(c, n, m, shift);
                if (c > d) x++;
                if (c < d) y++;
            }
            if (x == a && y == b) return shift;
        }
        return -1;
    }

    /** The card that player 2 plays against card c: equal for small cards, shifted for the largest m. */
    static int answer(int c, int n, int m, int shift) {
        if (c <= n - m) return c;
        return c + shift <= n ? c + shift : c + shift - m;
    }
}
```

The loop condition `shift == 0 || shift < m` makes sure that shift 0 is tried for m = 0 too.

#### Time complexity

**O(n²)** per test: up to m ≤ n shifts, and n cards for each. For n = 100 and t = 1000 that is at most 10^7 comparisons. At a rough 10^8 simple steps per second, it's fast enough.

#### Space complexity

**O(1)** besides the output.

#### The bridge to the next approach

> "This would pass. But I still trust a pattern that I haven't proved. And in both examples the right shift was a itself: shift 1 for 1 : 2, shift 2 for 2 : 1. If that is always so, I don't have to search, and the proof comes for free."

### Approach 3: Shift by a (recommended)

#### What I say out loud

> "Among m cards with a shift by s, the last s cards of player 1 meet the smallest cards, so he wins exactly s turns. I need a wins, so s = a. This works when both have at least one point. If only one player has points, it's impossible, because both rows have the same sum."

#### Intuition

Let me look at m = 5 cards with a = 2 and b = 3.

```text
player 1       1   2   3 | 4   5
player 2       3   4   5 | 1   2
               <   <   < | >   >
               b = 3       a = 2
```

Notice the two blocks. On the left, player 2 is always a = 2 higher. On the right, two cards of player 2 fell off the end and came back as 1 and 2. There player 2 is b = 3 lower. So the size of the right block is the shift.

**Why can't one player score alone?** Compare the sums. Both rows contain the cards 1 to n, so both have the same sum. If player 1 won some turns and all others were ties, his cards would have a larger sum. That's a contradiction.

#### Algorithm

1. Let m = a + b. If m > n, print NO.
2. If exactly one of a and b is 0, print NO.
3. Otherwise print YES and the row 1, 2, …, n.
4. For player 2, print c for each card c ≤ n − m. For the others, print c + a, or c + a − m if c + a is above n.

#### Why it is correct

**NO is right.** Each turn gives at most one point, so a + b ≤ n is necessary. If b = 0 and a > 0, every card of player 1 is at least as high as the card it meets, and at least one is higher. Then his sum would be larger, but both sums are 1 + 2 + … + n. For a = 0 and b > 0 it's the same with the players swapped.

**YES is right.** The remaining case is a + b ≤ n with both zero or both positive.

- If both are 0, then m = 0 and all turns are ties.
- If both are positive, look at the largest m cards. I number them k = 1 to m.
  - For k ≤ b, card k meets k + a. This is at most m, and it's higher. So player 2 wins these b turns.
  - For k > b, card k meets k + a − m = k − b. This is lower. So player 1 wins these m − b = a turns.
  - The answers are a + 1, …, m and then 1, …, a. Each card comes once.

**The 30-second version to say to the interviewer:**

> "I sort the turns by the card of player 1. The smallest n − a − b cards are ties. The other cards of player 2 are shifted by a. The first b of them are higher, and the last a wrap around and are lower. So the score is a : b. It's impossible if there are more points than turns. It's also impossible if only one player scores, because both rows have the same sum."

#### Dry run

The test `5 2 1`: m = 3, so the cards 1 and 2 are ties.

| c | c + a | Above n = 5? | d | Result | Score |
|---|---|---|---|---|---|
| 1 | | tie | 1 | equal | 0 : 0 |
| 2 | | tie | 2 | equal | 0 : 0 |
| 3 | 5 | no | 5 | player 2 | 0 : 1 |
| 4 | 6 | yes, minus 3 | 3 | player 1 | 1 : 1 |
| 5 | 7 | yes, minus 3 | 4 | player 1 | 2 : 1 |

For `4 1 2`, the row of player 2 is `1 3 4 2`, the same as in the other approaches.

#### Java code

```java title="Approach 3: shift by a (recommended)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.StringTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        int t = Integer.parseInt(in.readLine().trim());
        StringBuilder out = new StringBuilder();
        while (t-- > 0) {
            StringTokenizer st = new StringTokenizer(in.readLine());
            int n = Integer.parseInt(st.nextToken());
            int a = Integer.parseInt(st.nextToken());
            int b = Integer.parseInt(st.nextToken());
            int m = a + b;                                  // turns that give a point
            if (m > n || (a == 0) != (b == 0)) {
                out.append("NO\n");
                continue;
            }
            out.append("YES\n");
            for (int c = 1; c <= n; c++) out.append(c).append(' ');
            out.append('\n');
            for (int c = 1; c <= n; c++) {
                int d = c;                                  // the cards 1..n-m end in a tie
                if (c > n - m) d = c + a <= n ? c + a : c + a - m;
                out.append(d).append(' ');
            }
            out.append('\n');
        }
        System.out.print(out);
    }
}
```

#### Time complexity

**O(n)** per test, so O(t · n) in total: about 10^5 cards per player. No program can be faster in general, because it must print 2n numbers for a YES.

#### Space complexity

**O(1)** besides the output, which has O(t · n) characters times the length of a number.

## 5. Comparison table

n = number of cards, t = number of tests. All times are for one test. No approach depends on chance.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Search the order | up to O(n! · n) | O(n! · n) | O(n) |
| 2. Try every shift | O(n²) | O(n²) | O(1) |
| 3. Shift by a | O(n) | O(n) | O(1) |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Search the order | Its NO needs no proof | Hopeless from about n = 12 | To discover the pattern, and to test |
| 2. Try every shift | You needn't know which shift is right | Its NO needs the same proof as Approach 3 | If you see the pattern but not the formula |
| 3. Shift by a | One pass, with a short proof | You must see why the shift is a | The answer in an interview |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 3. Say the two reasons for NO first, then draw the picture with the two blocks.

**Is it optimal?** Yes. The output has 2n numbers, and the program does a constant amount of work for each.

**When another one is better:** if you get lost in the formula, write Approach 2. It's fast enough here, and it finds the shift by itself.

**Where to stop:** after the proof. There is nothing left to save.

## 7. Interview script: code it and test it

### What I say while coding

> "`m` is the number of turns with a point. I name it, because it appears in every condition."

> "The condition `(a == 0) != (b == 0)` is true if exactly one of them is 0. I don't write `a == 0 || b == 0`, since 0 : 0 is possible."

> "I print player 1's row as 1 to n. For player 2, I start with a tie and overwrite it for the large cards."

> "The wrap-around subtracts m, not n. The shifted block has only m cards."

### Testing out loud

**A normal case, `4 1 2`:** m = 3. Card 1 is a tie. Card 2 meets 3, card 3 meets 4, card 4 meets 5 − 3 = 2. The score is 1 : 2. Correct.

**n = 1:** for `1 0 0`, m = 0, and it prints `1` against `1`. For `1 1 1`, m = 2 is more than n, so it prints NO. Correct.

**`3 0 0`:** m = 0, so no card is above n − m = 3. Both rows are `1 2 3`. Correct.

**One player scores alone, `4 3 0`:** m = 3 is fine, but only b is 0. It prints NO. `2 0 1` is stopped by the same condition. Correct.

**No tie, `4 2 2`:** m = 4. The cards 1, 2, 3, 4 meet 3, 4, 1, 2. The score is 2 : 2. Correct.

**Too many points, `4 4 1`:** m = 5 is more than 4. It prints NO. Correct.

**More tests:** Approaches 2 and 3 pass the official CSES test that is stored with this site. It has 818 lines. I also compared the rule for NO with a complete search for all scores with n up to 6.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 4 min | Same cards, ties, any valid game |
| Small cases | 7 min | List n = 3, notice the missing scores |
| Construction | 8 min | Ties, then the two blocks |
| Proof | 6 min | Equal sums, wins in each block |
| Code | 6 min | One loop per test |
| Test | 4 min | Ties only, no ties, NO cases |
| Challenges and follow-ups | 8 min | Other constructions, counting |
| Reserve | 2 min | |

**Where the time should go:** into small cases. The complete list for n = 3 shows both the shifts and the impossible scores.

**If you get stuck:**

1. Solve it for a + b = n first. Ties are easy to add later.
2. Start with a = 1. Player 1 wins one turn, with his highest card against a 1. The others all lose by one. That's a shift by 1.
3. If you can't explain a missing score, compare the sums of both rows.

## 9. Interviewer challenges

### About the proof

#### How can you be sure that 3 : 0 is impossible for every n?

**What they are testing:** whether you can prove that something does not exist.

**How to reason:** look for a quantity that is the same in every game.

**What I say:** "Both players play the cards 1 to n, so both rows have the same sum. If player 2 never wins, each card of player 1 is at least as high as its partner. With three wins, the sum of player 1 would be at least 3 larger. That can't be."

**Nuance:** the argument needs equal sets of cards. With different cards, one player can win every turn.

#### Why may you fix the row of player 1?

**What they are testing:** whether you know when a simplification is safe.

**How to reason:** ask what changes if two turns are swapped.

**What I say:** "The points of a turn depend only on the two cards in it. If I reorder the turns, the same pairs of cards meet, so the score is the same. So every game has a version in which player 1 plays 1 to n."

**Nuance:** this doesn't hold if you count games. Then different orders of the turns are different games.

### About the construction

#### You put the ties at the small cards. Would the large cards work too?

**What they are testing:** whether you understand which parts of the construction matter.

**How to reason:** what do the two blocks need from their cards?

**What I say:** "Yes. A tie uses the same card on both sides. After removing it, both players still have equal sets. The shift only compares cards inside this set, so any m cards work. With the small cards as ties, the formula is short."

**Nuance:** the ties must be equal cards on both sides. I can't leave out a 1 for player 1 and a 2 for player 2.

## 10. Follow-up questions the interviewer might ask

**"How many different games have this score?"**
Now one example isn't enough. You must count the rows of player 2 by their number of wins, with dynamic programming, and multiply by n! for the order of the turns. This is [[cses-raab-game-ii|Raab Game II]].

**"Player 1's order is given. Find the order of player 2."**
Use the same rule for each card c in his row: c for a tie, c + a or c + a − m otherwise. O(n) time and O(1) extra space.

**"Both have n arbitrary cards, all different. What is the highest number of points for player 1?"**
Sort both sets. Let each card of player 1, from small to large, beat the smallest card of player 2 that is still left, if it can. O(n log n) time, O(1) space besides the sorting.

**"Which scores are possible for a given n?"**
0 : 0, and all pairs with a, b ≥ 1 and a + b ≤ n. That are n(n − 1)/2 + 1 scores. For n = 3 it's 4: 0 : 0, 1 : 1, 1 : 2 and 2 : 1. O(1) time and space.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Checking only a + b ≤ n.** Then `2 0 1` prints YES with `1 2` and `1 2`, which is 0 : 0 (verified).
- **Rejecting every 0.** With the condition `a == 0 || b == 0`, the test `3 0 0` prints NO (verified).
- **Trusting the pattern without a reason for NO.** The shifts only show which scores you can reach in this way. The sums show that there is no other way.

### Implementation mistakes

> [!MISTAKE] Subtracting n instead of m
> For `4 1 2`, the row of player 2 becomes `1 3 4 1` (verified). The 1 is there twice, because it was already used for the tie.

- **Shifting by b.** Then the score is reversed. For `4 1 2` the program prints `1 4 2 3`, which is 2 : 1 (verified).
- **Mixing up the two blocks.** Card c is in the shifted block if c > n − m. With the condition `c <= m`, the row for `4 1 2` becomes `2 3 4 4` (verified), which has the 4 twice.
- **Printing the rows after a NO.** The word NO stands alone.

## 12. Pattern recognition

**The pattern:** a construction with a simple shape. Take care of the extra elements first (ties), and then use a regular pattern, such as a cyclic shift, for the core.

**Signals in the problem statement:**

- "Any valid example" is accepted.
- You must print an arrangement of 1 to n.
- Some targets are impossible, and the reason is a quantity that never changes, such as a sum.

**Related problems in this list:**

- [[cses-raab-game-ii|Raab Game II]]: the same game, but all results are counted.
- [[cses-permutations|Permutations]]: arrange 1 to n under a simple rule.
- [[cses-two-sets|Two Sets]]: a sum decides whether a construction exists.
- [[cses-inverse-inversions|Inverse Inversions]]: build a permutation with an exact number of wrong pairs.
- [[cses-third-permutation|Third Permutation]]: a permutation that must differ from two others everywhere.

**Takeaway:** list all results for a tiny n. The list shows you the pattern that works and the cases that need a proof of impossibility.

## 13. 60-second revision card

**Key insight:** shift m cards by a. The last a cards wrap around and win for player 1, and the other b lose.

**Invariant:** both rows have the sum 1 + 2 + … + n, so one player can't score alone.

**Complexity:** O(n) per test, O(1) extra space.

**Code skeleton:**

```java title="Raab Game I: ties, then a shift by a"
import java.util.Scanner;

public class Main {
    public static void main(String[] args) {
        Scanner in = new Scanner(System.in);
        StringBuilder out = new StringBuilder();
        for (int t = in.nextInt(); t > 0; t--) {
            int n = in.nextInt(), a = in.nextInt(), b = in.nextInt(), m = a + b;
            if (m > n || (a == 0) != (b == 0)) {
                out.append("NO\n");
                continue;
            }
            StringBuilder first = new StringBuilder(), second = new StringBuilder();
            for (int c = 1; c <= n; c++) {
                first.append(c).append(' ');
                second.append(c <= n - m ? c : c + a <= n ? c + a : c + a - m).append(' ');
            }
            out.append("YES\n").append(first).append('\n').append(second).append('\n');
        }
        System.out.print(out);
    }
}
```

**Main traps:**

- 0 : 0 is possible, but 0 : b with b > 0 is not.
- Wrap around with m, not with n.
- Shift by a, not by b.

**What to say in one breath:** "Player 1 plays 1 to n. The smallest n − a − b cards are ties. Player 2's other cards are shifted by a, so he wins b turns, and player 1 wins the a turns at the end. More points than turns is impossible, and so is a single scorer, because both rows have the same sum."
