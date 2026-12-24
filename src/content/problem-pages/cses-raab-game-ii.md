---
problemId: cses-raab-game-ii
title: Raab Game II
source: cses
sourceUrl: https://cses.fi/problemset/task/3400
difficulty: hard
patterns: [counting, combinatorics, dynamic-programming, precomputation]
relatedLessons: [a11-2d-dp, a9-permutations, a9-combinations, a1-time-complexity]
companies: []
timeToSolve: 45
---

## 1. Problem restatement

Two players each have n cards with the numbers 1 to n. In each turn, both put one of their cards on the table. The higher card gets one point. If the cards are equal, nobody gets a point. The game ends when all cards are played.

You get n and the final points: a for the first player and b for the second. Count the possible games with this result, modulo 10^9 + 7 (the remainder after dividing by 10^9 + 7). There are t such questions. Two games are different if in some turn a different card is played, so the order of the turns matters.

**Example 1** (the CSES example)

```text
Input      Output
5
3 1 2      6
2 0 1      0
5 2 2      4200
9 3 5      976757050
4 4 1      0
```

For `3 1 2`: the pairs of cards must be 1 against 2, 2 against 3, and 3 against 1. The second player wins two of them and the first player one. These three pairs can be played in 3! = 6 orders.

For `4 4 1`: four turns can't give 5 points.

**Example 2** (an extra example)

```text
Input      Output
3
3 1 1      18
4 2 2      168
4 0 0      24
```

For `4 0 0` every turn must be a tie. So both players play the same order, and there are 4! = 24 orders.

**What the problem statement guarantees**

- 1 ≤ t ≤ 1000 questions.
- 1 ≤ n ≤ 5000.
- 0 ≤ a, b ≤ n. Note that a + b may be larger than n.
- Time limit: 1 second (memory limit 512 MB).

## 2. Practice first: try it before reading on

If you have not solved this yet, stop here and try. The task has two orders of cards, two scores and ties. Look for ways to remove one of these difficulties after the other.

**How to practise**

1. Set a timer for 45 minutes and talk out loud.
2. Suppose the first player plays 1, 2, 3, … in this order. How many games are lost by this, compared with all games?
3. List all answers of the second player for n = 3, with their points.
4. Then think about what happens if both players get one more card, the highest one.
5. Test with both examples, with n = 1, with a = 0, and with a + b > n.

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> The order of the turns doesn't change the points. So let the first player play 1, 2, …, n, and multiply by n! at the end. And the ties: how many ways are there to choose which cards are ties? What is left then?

> [!HINT] Hint 2: the kind of tool you need
> Use dynamic programming over the points. Let `ways[a][b]` count the answers with a + b cards and no tie. Take the highest card n of both players out of the game. The two cards that were played against them now meet each other. What did this do to the points?

> [!HINT] Hint 3: almost the whole plan
> `ways[a][b] = a · ways[a][b-1] + b · ways[a-1][b] + (a+b-1) · ways[a-1][b-1]`, starting with `ways[0][0] = 1` and 0 for all other entries with a = 0. Fill one table for all questions, up to the largest a + b. As the table is symmetric, rows up to 2500 are enough. The answer is n! · C(n, a + b) · `ways[a][b]`, or 0 if a + b > n.

**Check yourself before revealing the walkthrough**

- [ ] Example 1 gives 6, 0, 4200, 976757050, 0
- [ ] `1 0 0` gives 1, and `1 1 0` gives 0
- [ ] I can say why a = 0 with b > 0 is impossible
- [ ] I can say where the three terms of the rule come from
- [ ] I can say how much memory my table needs

## 3. Interview script: understand the problem (≈4 min)

**Me:** A game is the whole course of play: which cards are played in turn 1, turn 2, and so on. So the same pairs in another order are another game?

**Interviewer:** Yes. That's why the answer for `3 1 2` is 6.

**Me:** Then I can sort the turns. I let the first player play 1, 2, …, n. Every game can be sorted like this, and each sorted game comes from n! games. So I count the answers of the second player and multiply by n!. Let me do n = 3.

```text
first player      1  2  3       points a, b      ties
second player     1  2  3         0, 0            3
                  1  3  2         1, 1            1
                  2  1  3         1, 1            1
                  3  2  1         1, 1            1
                  2  3  1         1, 2            0
                  3  1  2         2, 1            0
```

**Me:** So for 1 and 2 points there is one answer, times 3! = 6. For 1 and 1 points there are three answers, times 6 is 18.

**Interviewer:** Can one player win all the points?

**Me:** In the table there is no line with 0 and something else. The sum of both hands is the same. If nobody won a turn for the first player, but there was a turn for the second, the second hand would have a larger sum. That's impossible. So 0 points against more than 0 gives the answer 0.

**Interviewer:** And if a + b is larger than n?

**Me:** Then the answer is 0 as well. I have to catch this before I use a table.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| n ≤ 5000 | A table with about n² / 2 entries is possible, n³ is not. |
| t ≤ 1000 | A table per question is too slow. One table must serve all questions. |
| 0 ≤ a, b ≤ n | a + b > n is a legal input with the answer 0. |
| Memory limit 512 MB | 5001 · 5001 `int` values are 100 MB. It fits, but less is possible. |
| Answers modulo 10^9 + 7 | Factorials and binomial coefficients need modular inverses. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| The order of the turns matters | A factor n! at the end. |
| Equal cards give no point | There are n − a − b ties. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| I may read all questions first | Then the table only gets as large as the largest possible a + b. |
| 10^9 + 7 is a prime above n | So the inverses of all factorials exist. |

### Edge cases I will keep in mind

- n = 1.
- a + b > n.
- a = 0 and b > 0, or the other way round.
- a = b = 0: only ties.
- a > b, for example `5 4 1`.
- n = 5000 with a = b = 2500, the largest part of the table.

## 4. Think out loud: from first idea to best solution

> "The order of the turns is a factor n!. After that, I count the answers of the second player, so permutations. To get a rule, I give both players one more card, the highest one, and see how the points change. That works with ties too, but needs three dimensions. If I choose the ties separately, two dimensions are enough, and the table no longer depends on n."

### Approach 1: Try all answers (too slow)

#### What I say out loud

> "The first player plays 1, 2, …, n. For the second player I try every order and count the points on the way. At the end I multiply by n!."

#### Intuition

Without the sorting, I'd have to try n! · n! pairs of orders. Sorting the turns removes one n! at once. For n = 3 this leaves the six lines from the interview.

#### Algorithm

1. For card i = 1 to n of the first player, try every card that the second player still has.
2. If i is higher, one of the a points is used up. If it is lower, one of the b points.
3. After the last card, the answer counts if both remaining points are 0.
4. Multiply the count by n!.

#### Why it is correct

Every game can be described by its sorted form and by the order in which the first player really played. There are n! such orders for each sorted form. The points only depend on the pairs, so they are the same. The search tries each answer once.

#### Dry run

`3 1 1`: the answers that end with 0 and 0 remaining points are 1 3 2, then 2 1 3, then 3 2 1. That's 3, and 3 · 3! = 18.

`4 2 2` has these answers:

| Answer to 1 2 3 4 | Turns won by the first | Turns won by the second |
|---|---|---|
| 2 1 4 3 | 2, 4 | 1, 3 |
| 2 4 1 3 | 3, 4 | 1, 2 |
| 3 1 4 2 | 2, 4 | 1, 3 |
| 3 4 1 2 | 3, 4 | 1, 2 |
| 3 4 2 1 | 3, 4 | 1, 2 |
| 4 3 1 2 | 3, 4 | 1, 2 |
| 4 3 2 1 | 3, 4 | 1, 2 |

That's 7, and 7 · 4! = 168.

#### Java code

```java title="Approach 1: try all answers (only for small n)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    static final int MOD = 1_000_000_007;

    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int t = read(in);
        StringBuilder out = new StringBuilder();
        while (t-- > 0) {
            int n = read(in), a = read(in), b = read(in);
            long games = count(new int[n + 1], 1, a, b);    // the first player plays 1, 2, ..., n
            for (int i = 2; i <= n; i++) games = games * i % MOD;
            out.append(games).append('\n');
        }
        System.out.print(out);
    }

    /** The second player answers card i, i + 1, ... in every way; a and b are the points still to come. */
    static long count(int[] answer, int i, int a, int b) {
        int n = answer.length - 1;
        if (i > n) {
            return a == 0 && b == 0 ? 1 : 0;
        }
        long found = 0;
        for (int card = 1; card <= n; card++) {
            boolean free = true;
            for (int j = 1; j < i; j++) if (answer[j] == card) free = false;
            if (!free) continue;
            answer[i] = card;
            found += count(answer, i + 1, i > card ? a - 1 : a, i < card ? b - 1 : b);
        }
        return found;
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

#### Time complexity

**O(n! · n²)** per question as a safe bound. For n = 10 that is already more than 10^8.

#### Space complexity

**O(n)** for the answer and the recursion of depth n.

#### The bridge to the next approach

> "The answers for n = 4 contain the answers for n = 3 in some form. If I take the highest card away from both players, a smaller game is left. If I know how many smaller games there are for each score, I don't need to list them. So how does the highest card change the points?"

### Approach 2: Give both players the next card, ties included (too slow)

#### What I say out loud

> "I take a finished answer for n − 1 cards and give both players the card n. Either n meets n, a tie. Or I choose one old pair x against y and break it up: x now meets the new n, and the other n meets y. The first of these goes to the second player, the other one to the first player. So the points depend only on who had won the old pair."

#### Intuition

I write a pair as "card of the first : card of the second". Before, there was the pair x : y. Afterwards there are x : n and n : y. The second player wins x : n, and the first player wins n : y.

```text
old pair broken up        points lost       points won        change
2 : 1  (first won)        first  - 1        both + 1          b + 1
1 : 2  (second won)       second - 1        both + 1          a + 1
2 : 2  (tie)              none              both + 1          a + 1, b + 1
none, n meets n           none              none              nothing
```

Notice that after breaking up a pair won by the first player, the first player has as many points as before. One is lost, and one is won with the n.

#### Algorithm

Let `ways[n][a][b]` be the number of answers for n cards with a and b points. There are n − a − b ties.

1. `ways[0][0][0] = 1`.
2. For each n and each a, b with a + b ≤ n, add up:
   - `ways[n-1][a][b]`: n meets n,
   - `a · ways[n-1][a][b-1]`: one of the a pairs won by the first is broken up,
   - `b · ways[n-1][a-1][b]`: one of the b pairs won by the second,
   - `(n-a-b+1) · ways[n-1][a-1][b-1]`: one of the ties. The old answer had n − 1 − (a − 1) − (b − 1) = n − a − b + 1 of them.
3. The answer is `ways[n][a][b]` · n!, or 0 if a + b > n.

#### Why it is correct

**Every answer is built once.** Take an answer for n cards. If n meets n, remove this pair. Otherwise the first player's n meets some y, and the second player's n meets some x. Take both n away and let x meet y. This gives one answer for n − 1 cards and one pair in it. Breaking up this pair gives the original answer back. So there is exactly one way to build each answer.

**The points** change as in the table above. An answer with a and b points after breaking up a pair won by the first came from one with a and b − 1 points. It had a such pairs. The other cases work in the same way.

#### Dry run

The tables for n = 1 to 4. A line belongs to one a, and the entries are b = 0, 1, 2, …:

| n | a = 0 | a = 1 | a = 2 | a = 3 | a = 4 |
|---|---|---|---|---|---|
| 1 | 1 0 | 0 | | | |
| 2 | 1 0 0 | 0 1 | 0 | | |
| 3 | 1 0 0 0 | 0 3 1 | 0 1 | 0 | |
| 4 | 1 0 0 0 0 | 0 6 4 1 | 0 4 7 | 0 1 | 0 |

For n = 4, a = 2, b = 2 the sum has no first term, since a + b = n. Then 2 · 1 + 2 · 1 + 1 · 3 = 7. So `4 2 2` gives 7 · 24 = 168, and `3 1 1` gives 3 · 6 = 18.

#### Java code

```java title="Approach 2: give both players the next card, ties included (only for small n)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    static final int MOD = 1_000_000_007;

    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int t = read(in), largest = 0;
        int[] n = new int[t], a = new int[t], b = new int[t];
        for (int i = 0; i < t; i++) {
            n[i] = read(in);
            a[i] = read(in);
            b[i] = read(in);
            largest = Math.max(largest, n[i]);
        }
        int[][][] ways = allScores(largest);
        long[] fact = new long[largest + 1];
        fact[0] = 1;
        for (int i = 1; i <= largest; i++) fact[i] = fact[i - 1] * i % MOD;

        StringBuilder out = new StringBuilder();
        for (int i = 0; i < t; i++) {
            boolean possible = a[i] + b[i] <= n[i];
            out.append(possible ? ways[n[i]][a[i]][b[i]] * fact[n[i]] % MOD : 0).append('\n');
        }
        System.out.print(out);
    }

    /** ways[n][a][b]: the first player plays 1..n in order; how many answers give the points a and b. */
    static int[][][] allScores(int largest) {
        int[][][] ways = new int[largest + 1][][];
        ways[0] = new int[][] {{1}};
        for (int n = 1; n <= largest; n++) {
            ways[n] = new int[n + 1][];
            for (int a = 0; a <= n; a++) {
                ways[n][a] = new int[n - a + 1];
                for (int b = 0; a + b <= n; b++) {
                    long sum = 0;
                    if (a + b < n) sum += ways[n - 1][a][b];                            // n meets n
                    if (b > 0) sum += (long) a * ways[n - 1][a][b - 1];                 // into a pair won by the first
                    if (a > 0) sum += (long) b * ways[n - 1][a - 1][b];                 // into a pair won by the second
                    if (a > 0 && b > 0) sum += (n - a - b + 1L) * ways[n - 1][a - 1][b - 1];    // into a tie
                    ways[n][a][b] = (int) (sum % MOD);
                }
            }
        }
        return ways;
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

#### Time complexity

**O(N³ + t)**, where N is the largest n. The tables for all n up to N have about N³/6 entries. For N = 5000 that is 2.1 · 10^10, a few minutes by the rough rule of 10^8 simple steps per second.

#### Space complexity

**O(N³)**. 2.1 · 10^10 `int` values are about 83 GB, so memory fails first. Keeping two values of n at a time would repair the memory, but not the time.

#### The bridge to the next approach

> "Why do I need n as a dimension? Only for the ties: n − a − b is their number. But ties are boring. If the card 3 is a tie, it takes no part in the rest. So I could first choose which cards are ties, and then count answers without ties for the other cards. For these, only the order of the cards matters and not their numbers. So I can call them 1 to a + b. Then n is gone from the table."

### Approach 3: Choose the ties first, one table for all questions (recommended)

#### What I say out loud

> "a + b cards decide the points, the others are ties. I choose the ties in C(n, a + b) ways. For the other m = a + b cards I need answers without any tie. The rule for the highest card is the same as before, with one difference: I must never create a tie. The table has only a and b, so all questions share it."

#### Intuition

**Choosing the ties.** For `5 2 2` one card is a tie: C(5, 4) = 5 ways. The other four cards, for example 1, 2, 4, 5, are compared only by size. So they behave like 1, 2, 3, 4, and Approach 1 found 7 answers for them. So 5 · 7 · 5! = 4200.

**The rule without ties.** Take an answer without ties for m cards, and look at the highest card m of both players. The first player's m meets some y. The second player's m meets some x. Remove both m and let x meet y. There are two cases:

```text
x and y different:    x : m  and  m : y      ->   x : y      a normal pair
x and y equal:        x : m  and  m : x      ->   x : x      a tie!
```

In the first case, an answer without ties for m − 1 cards is left, and it has a pair x : y. In the second case, the two players exchanged the cards x and m. Then I remove x as well, and m − 2 cards are left without a tie. There are m − 1 choices for x.

```mermaid title="Where ways[2][2] comes from, with m = 4 cards"
flowchart LR
    A["ways[2][1] = 1"] -->|"break up 1 of 2 pairs won by the first"| R["ways[2][2] = 7"]
    B["ways[1][2] = 1"] -->|"break up 1 of 2 pairs won by the second"| R
    C["ways[1][1] = 1"] -->|"exchange 4 with one of 3 cards"| R
```

Notice the numbers: 2 · 1 + 2 · 1 + 3 · 1 = 7.

**Half of the table is enough.** If the two players change their roles, a and b are exchanged. So `ways[a][b] = ways[b][a]`, and I only store rows for the smaller one. This is at most 2500, since a + b ≤ 5000.

#### Algorithm

1. Read all questions. For the possible ones, find the largest a + b (`points`), the largest min(a, b) (`rows`) and the largest n.
2. Compute factorials and inverse factorials, as in [[cses-binomial-coefficients|Binomial Coefficients]].
3. Row a = 0: `ways[0][0] = 1`, all others 0.
4. For a = 1 to `rows`, for b = 1 to `points - a`:
   `ways[a][b] = a · ways[a][b-1] + b · ways[a-1][b] + (a+b-1) · ways[a-1][b-1]`.
5. For each question: 0 if a + b > n. Otherwise n! · C(n, a + b) · `ways[min(a, b)][max(a, b)]`.

#### Why it is correct

**The ties.** Every answer has a set of tie cards, n − a − b many. If I remove them, an answer without ties is left on the other cards. The points depend only on which card is higher, so I may number these cards 1 to a + b. The other way round, a set of ties and an answer without ties give exactly one answer.

**The rule.** Each answer without ties for m = a + b cards falls into one of three groups.

- *The pair x : y was won by the first player.* Breaking it up takes one point from the first player and gives one to each. So the old points were a and b − 1. Each such old answer has a pairs won by the first, so there are a · `ways[a][b-1]` answers.
- *It was won by the second player.* In the same way there are b · `ways[a-1][b]`.
- *An exchange.* The pairs x : m and m : x give one point to each player. The other m − 2 cards have the points a − 1 and b − 1. With m − 1 choices for x, there are (a + b − 1) · `ways[a-1][b-1]`.

The groups don't overlap, and in each group the way back is unique, as in Approach 2.

**The border.** With no cards there is one empty answer, so `ways[0][0] = 1`. With a = 0 and b > 0 there is none: the sums of both hands are equal, so not all decided turns can go to one player. For b = 0 and a > 0 it's the same, so these entries stay 0.

**The 30-second version to say to the interviewer:**

> "I sort the turns by the first player's card. That's a factor n!. Then I choose which cards are ties. What is left are a + b cards without a tie. I take out the highest card of both players and let their two opponents meet. Either this is a normal pair, won by the first or the second player, or the opponents were the same card, an exchange. That gives a rule with three terms. The table depends only on a and b, so one table with rows up to 2500 answers all questions."

#### Dry run

Example 1. The possible questions have at most 8 points together (`9 3 5`), and the largest smaller score is 3. So the table has the rows 0 to 3:

| a | b = 0 | 1 | 2 | 3 | 4 | 5 | 6 | 7 | 8 |
|---|---|---|---|---|---|---|---|---|---|
| 0 | 1 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 |
| 1 | 0 | 1 | 1 | 1 | 1 | 1 | 1 | 1 | |
| 2 | 0 | 1 | 7 | 21 | 51 | 113 | 239 | | |
| 3 | 0 | 1 | 21 | 161 | 813 | 3361 | | | |

For example `ways[3][3]` = 3 · 21 + 3 · 21 + 5 · 7 = 161.

| Question | C(n, a + b) | `ways` | n! | Output |
|---|---|---|---|---|
| `3 1 2` | 1 | `ways[1][2]` = 1 | 6 | 6 |
| `2 0 1` | 2 | `ways[0][1]` = 0 | 2 | 0 |
| `5 2 2` | 5 | `ways[2][2]` = 7 | 120 | 4200 |
| `9 3 5` | 9 | `ways[3][5]` = 3361 | 362880 | 976757050 |
| `4 4 1` | | a + b > n | | 0 |

The exact number for `9 3 5` is 9 · 3361 · 362880 = 10,976,757,120. Its remainder is 976,757,050.

#### Java code

```java title="Approach 3: choose the ties first, one table for all questions (recommended)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    static final int MOD = 1_000_000_007;

    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int t = read(in), points = 0, rows = 0, largest = 0;
        int[] n = new int[t], a = new int[t], b = new int[t];
        for (int i = 0; i < t; i++) {
            n[i] = read(in);
            a[i] = read(in);
            b[i] = read(in);
            if (a[i] + b[i] > n[i]) continue;               // impossible, the answer is 0
            points = Math.max(points, a[i] + b[i]);
            rows = Math.max(rows, Math.min(a[i], b[i]));
            largest = Math.max(largest, n[i]);
        }
        long[] fact = new long[largest + 1], inverse = new long[largest + 1];
        fact[0] = 1;
        for (int i = 1; i <= largest; i++) fact[i] = fact[i - 1] * i % MOD;
        inverse[largest] = power(fact[largest], MOD - 2);   // inverse[i] = the inverse of i!
        for (int i = largest; i >= 1; i--) inverse[i - 1] = inverse[i] * i % MOD;

        int[][] ways = noTies(points, rows);
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < t; i++) {
            long games = 0;
            if (a[i] + b[i] <= n[i]) {
                int decided = a[i] + b[i];                  // the other n - decided cards are ties
                long chooseTies = fact[n[i]] * inverse[decided] % MOD * inverse[n[i] - decided] % MOD;
                long answers = ways[Math.min(a[i], b[i])][Math.max(a[i], b[i])];
                games = chooseTies * answers % MOD * fact[n[i]] % MOD;
            }
            out.append(games).append('\n');
        }
        System.out.print(out);
    }

    /** ways[a][b]: a + b cards, played in order by the first player, points a and b, no tie. */
    static int[][] noTies(int points, int rows) {
        int[][] ways = new int[rows + 1][];
        ways[0] = new int[points + 1];
        ways[0][0] = 1;                                     // no cards; without a point for a, b must be 0 as well
        for (int a = 1; a <= rows; a++) {
            ways[a] = new int[points - a + 1];
            for (int b = 1; b <= points - a; b++) {
                long sum = (long) a * ways[a][b - 1]        // the largest cards go into a pair won by the first
                        + (long) b * ways[a - 1][b]         // or into a pair won by the second
                        + (a + b - 1L) * ways[a - 1][b - 1];    // or they form an exchange with one other card
                ways[a][b] = (int) (sum % MOD);
            }
        }
        return ways;
    }

    /** base^e modulo MOD. */
    static long power(long base, long e) {
        long result = 1;
        for (long square = base % MOD; e > 0; e >>= 1) {
            if ((e & 1) == 1) result = result * square % MOD;
            square = square * square % MOD;
        }
        return result;
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

#### Time complexity

**O(P² + N + t)**, where P is the largest possible a + b and N the largest n. Row a has P − a + 1 places. For P = 5000 and rows up to 2500, that's 9.4 million entries with three multiplications and one remainder each. A question then costs a few multiplications. On my laptop, 1000 questions with n = 5000 took about 0.12 seconds, with the start of the JVM.

#### Space complexity

**O(P²)**: 9,381,251 `int` values, about 37.5 MB. The full square would need 100 MB. The factorials need 80 KB.

#### The bridge to the next approach

> "The time is fine, and the memory is far below 512 MB. But a row only needs the row before. The questions are the only reason to keep all of them. If I know all questions in advance, I can answer each one when its row is there."

### Alternative: One row, questions answered on the way

#### What I say out loud

> "I keep only the current row a. After building it, I go through all questions and answer those with min(a, b) equal to this row. Then I overwrite it with the next row."

#### Intuition

This is called working **offline**: the answers are found in another order than the questions. The new entry at b needs three old values:

```text
row a - 1        ...   [b-1]    [b]   ...
                          \      |
row a            ...   [b-1] -  new   ...
```

Going from left to right in one array, the place b still holds row a − 1, and the place b − 1 already holds row a. Only the old value at b − 1 is lost. I keep it in the variable `left`.

#### Algorithm

1. Read all questions and compute the factorials as before.
2. Start with row 0: 1, 0, 0, ….
3. For each row a: if a > 0, turn the row into the next one. Then answer all possible questions with min(a, b) = this row.
4. Print the answers in the original order.

#### Why it is correct

The rule is the one from Approach 3, and each of the three values is read before it is overwritten. Every possible question has one row min(a, b), so it's answered once. Impossible questions keep the 0.

#### Dry run

Example 1:

| Row | Contents | Questions answered |
|---|---|---|
| 0 | 1 0 0 0 0 0 0 0 0 | question 2: place 1 is 0, so 0 |
| 1 | 0 1 1 1 1 1 1 1 | question 1: place 2 is 1, so 6 |
| 2 | 0 1 7 21 51 113 239 | question 3: place 2 is 7, so 4200 |
| 3 | 0 1 21 161 813 3361 | question 4: place 5 is 3361, so 976757050 |

Question 5 is impossible and keeps the 0.

#### Java code

```java title="Alternative: one row, questions answered on the way"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    static final int MOD = 1_000_000_007;

    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int t = read(in), points = 0, rows = 0, largest = 0;
        int[] n = new int[t], a = new int[t], b = new int[t];
        for (int i = 0; i < t; i++) {
            n[i] = read(in);
            a[i] = read(in);
            b[i] = read(in);
            if (a[i] + b[i] > n[i]) continue;               // impossible, the answer is 0
            points = Math.max(points, a[i] + b[i]);
            rows = Math.max(rows, Math.min(a[i], b[i]));
            largest = Math.max(largest, n[i]);
        }
        long[] fact = new long[largest + 1], inverse = new long[largest + 1];
        fact[0] = 1;
        for (int i = 1; i <= largest; i++) fact[i] = fact[i - 1] * i % MOD;
        inverse[largest] = power(fact[largest], MOD - 2);   // inverse[i] = the inverse of i!
        for (int i = largest; i >= 1; i--) inverse[i - 1] = inverse[i] * i % MOD;

        long[] answer = new long[t];                        // stays 0 for impossible scores
        long[] row = new long[points + 1];                  // row[b] = ways for the points a and b without a tie
        row[0] = 1;
        for (int a0 = 0; a0 <= rows; a0++) {
            if (a0 > 0) nextRow(row, a0, points - a0);
            for (int i = 0; i < t; i++) {                   // answer the tests that need this row
                int decided = a[i] + b[i];
                if (decided > n[i] || Math.min(a[i], b[i]) != a0) continue;
                long chooseTies = fact[n[i]] * inverse[decided] % MOD * inverse[n[i] - decided] % MOD;
                answer[i] = chooseTies * row[decided - a0] % MOD * fact[n[i]] % MOD;
            }
        }
        StringBuilder out = new StringBuilder();
        for (long games : answer) out.append(games).append('\n');
        System.out.print(out);
    }

    /** Turns row a - 1 into row a, for the places 0..last. */
    static void nextRow(long[] row, int a, int last) {
        long left = row[0];                                 // the old value one place to the left
        row[0] = 0;
        for (int b = 1; b <= last; b++) {
            long old = row[b];
            row[b] = (a * row[b - 1] + b * old + (a + b - 1) * left) % MOD;
            left = old;
        }
    }

    /** base^e modulo MOD. */
    static long power(long base, long e) {
        long result = 1;
        for (long square = base % MOD; e > 0; e >>= 1) {
            if ((e & 1) == 1) result = result * square % MOD;
            square = square * square % MOD;
        }
        return result;
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

#### Time complexity

**O(P² + N + t · P)**. The rows cost the same as in Approach 3. In addition, each of the at most 2501 rows looks at all t questions: 2.5 million comparisons. Sorting the questions by row would avoid this.

#### Space complexity

**O(P + N + t)**: one row of 5001 `long` values, the factorials, the questions and the answers. Together that is well below 1 MB.

## 5. Comparison table

N = the largest n, P = the largest possible a + b, t = number of questions. Nothing here depends on chance.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Try all answers (too slow) | O(t · N! · N²) | O(t · N! · N²) | O(N) |
| 2. Next card, ties included (too slow) | O(N³ + t) | O(N³ + t) | O(N³) |
| 3. Choose the ties first, one table | O(P² + N + t) | O(P² + N + t) | O(P² + N + t) |
| Alternative: one row, offline | O(P² + N + t · P) | O(P² + N + t · P) | O(P + N + t) |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Try all answers (too slow) | The definition | Ends at about n = 9 | To check the rule |
| 2. Next card, ties included (too slow) | No binomial coefficients | One dimension too many | As the step that leads to the rule |
| 3. Choose the ties first, one table | Answers in any order, simple loops | 37.5 MB | The answer |
| Alternative: one row, offline | Almost no memory | All questions must be known first | If memory is tight |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 3. Say the three reductions in this order: sort the turns, choose the ties, take out the highest card.

**Is it optimal?** I know no proof that n² is needed. For the limits it's good enough: 9.4 million entries for all questions together.

**When another one is better in practice:** if the memory limit were a few megabytes, take the alternative. If there is one question only, its table needs a · b entries, and one row is enough.

**Where to stop:** after Approach 3. Name the version with one row in a sentence.

## 7. Interview script: code it and test it

### What I say while coding

> "I read all questions first. Impossible ones don't make the table larger, because I skip them with `continue`."

> "Row a has the places 0 to `points - a`. The row before is one longer. So `ways[a - 1][b]` always exists."

> "Column 0 stays 0 for a > 0, so the loop starts with b = 1."

> "Each product is at most 5000 · 10^9, and I add three of them. That's far below the limit of `long`. But I have to cast to `long` before multiplying two `int` values."

> "I look up with the smaller score as the row. That's the symmetry."

### Testing out loud

**A normal case, `5 2 2`:** four cards are decided. `ways[2][2]` = 2 · 1 + 2 · 1 + 3 · 1 = 7. C(5, 4) = 5, and 5! = 120. It prints 4200. Correct.

**n = 1:** `1 0 0` uses `ways[0][0]` = 1 and prints 1. `1 1 0` uses row 0, place 1, which is 0. `1 1 1` has a + b = 2 > 1 and prints 0. Correct.

**a + b > n, `4 4 1`:** the program prints 0 without looking at the table. Correct.

**a = 0 and b > 0, `2 0 1`:** row 0, place 1 is 0. It prints 0. Correct.

**Only ties, `4 0 0`:** `ways[0][0]` = 1, C(4, 0) = 1, and 4! = 24. It prints 24. Correct.

**a > b, `5 4 1`:** it reads row 1, place 4, which is 1. It prints 120, the same as `5 1 4`. Correct.

**The largest table, `5000 2500 2500`:** the last row has the places 0 to 2500, so the lookup is the last place of the table. My tests compare this value with a second method that uses the counts from [[cses-collecting-numbers-distribution|Collecting Numbers Distribution]].

**Official tests:** the site stores all three CSES tests, with n up to 5000. Approach 3 and the alternative pass all of them. Approach 2 passes the one with n up to 12. Approach 1 could not run on any of them in reasonable time, so I checked it with my own small cases.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 4 min | Order of turns, the six answers for n = 3, impossible scores |
| All answers | 2 min | Name it, factor n! |
| Highest card | 11 min | Break up a pair, count the pairs, the exchange |
| Ties | 5 min | Choose them first, drop a dimension |
| Code | 10 min | Factorials, table, lookup |
| Test | 5 min | `5 2 2`, `3 1 2`, a + b > n |
| Challenges and follow-ups | 6 min | Memory, symmetry |
| Reserve | 2 min | |

**Where the time should go:** into the highest card. The rule is short, but each factor needs a reason.

**If you get stuck:**

1. Write the answers for n = 3 and give both players a 4.
2. If the ties confuse you, count with ties first, as in Approach 2. Then ask why n is needed.
3. If you don't trust a factor, compare with the small table: the numbers for four cards without ties are 1, 7, 1.

## 9. Interviewer challenges

### About the idea

#### Where does the third term come from? Isn't every pair won by somebody?

**What they are testing:** whether you noticed that removing the highest card can leave the set you are counting.

**How to reason:** remove the highest cards from an answer without ties. Can a tie appear?

**What I say:** "Yes, if the two players exchanged the card m with the same card x. Then x would meet x. That smaller answer has a tie, so it isn't in my table. So I count these answers separately: m − 1 choices for x, and the other m − 2 cards have no tie."

**Nuance:** without this term the table never gets started. `ways[1][1]` would need `ways[1][0]` or `ways[0][1]`, and both are 0. The program then prints 0 for `3 1 2` (verified).

#### How do you know that both hands having the same sum forbids a = 0?

**What they are testing:** whether you can prove the border of the table.

**How to reason:** add up the differences over all turns.

**What I say:** "Take the first card minus the second card in each turn. The sum over all turns is 0, because both hands are the same. If the first player never wins, no difference is positive. Then all must be 0, so all turns are ties, and b is 0 too."

**Nuance:** one point is enough to balance many: `ways[1][b]` is 1 for each b ≥ 1. The first player loses b turns by 1 and wins with the highest card against the lowest one.

### About the costs

#### What happens with the memory if you store the full table?

**What they are testing:** whether you compute sizes before writing code.

**How to reason:** entries times bytes, then symmetry, then the shape a + b ≤ 5000.

**What I say:** "5001 · 5001 `int` values are 100 MB, with `long` 200 MB. That fits into 512 MB, but it isn't needed. a + b ≤ 5000 cuts off half, and by symmetry I stop at row 2500. That leaves 9.4 million entries, about 37.5 MB. If that's still too much, I answer the questions row by row and keep one row."

**Nuance:** I could also store only b ≥ a and save a third of it. Then `ways[a][b - 1]` for b = a must be read through the symmetry. The simple loop is worth the few megabytes.

## 10. Follow-up questions the interviewer might ask

**"The first player's order is known. How many answers of the second player are there?"**
Then leave out the factor n!. The rest stays the same: O(P²) time for the table and O(1) per question.

**"How many games end in a draw, for one n? And how many does the first player win?"**
Add up the results for a = b from 0 to n/2. That's the number E of draws. All games together are n! · n!, and by symmetry both players win equally often. So the first player wins (n!² − E) / 2 games, with an inverse of 2 modulo p. O(n²) for the table, then O(n).

**"Ties don't matter: count the answers where the first player gets a points, for any b."**
These counts are Eulerian numbers. For n = 4 and a = 1, the row 0 6 4 1 of Approach 2 has the sum 11, a number from [[cses-collecting-numbers-distribution|Collecting Numbers Distribution]]. There is a simple rule with two terms: O(n²) time and O(n) space.

**"Give me one game with the points a and b."**
That's [[cses-raab-game-i|Raab Game I]]. Make the last n − a − b cards ties. On the first m = a + b cards, let the second player play them shifted by a places. If a = 0 or b = 0 but not both, there is none. O(n) time and space.

**"The questions arrive one after another and must be answered at once."**
Then the version with one row doesn't work. Build the table of Approach 3 for n = 5000 at the start: O(P²) time once and 37.5 MB, then O(1) per question.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Forgetting that the order of the turns matters.** Without n!, Example 1 gives 1 0 35 30249 0 (verified).
- **Forgetting to choose the ties.** Without C(n, a + b), `3 1 1` gives 6 instead of 18 (verified). `4 2 2` stays right, as it has no tie.
- **Leaving out the exchange.** `5 2 2` gives 0 instead of 4200 (verified).
- **Thinking that a pair won by the first gives a point to the first.** After breaking it up, the first player has lost one and won one. The new point goes to the second player.

### Implementation mistakes

> [!MISTAKE] Swapping the factors a and b
> With `b · ways[a][b-1] + a · ways[a-1][b]`, `3 1 2` gives 12 instead of 6, and `5 2 2` gives 6600 instead of 4200 (verified). `ways[a][b-1]` belongs to the pairs that the first player had won, and there are a of them.

- **No test for a + b > n.** For `4 4 1` the program reads the place −1 of the factorials and ends with an `ArrayIndexOutOfBoundsException` (verified).
- **Multiplying `int` values.** Without the casts, `20 9 10` gives 101397967 instead of 877453953 (verified). Small questions stay right.
- **Looking up `ways[a][b]` without the smaller score first.** `5 4 1` ends with an `ArrayIndexOutOfBoundsException` (verified).
- **a + b instead of a + b − 1 in the third factor.** m can't be exchanged with itself. `3 1 2` gives 12 (verified).
- **In the version with one row: reading the new value instead of `left`.** `3 1 2` gives 0 (verified).

## 12. Pattern recognition

**The pattern:** count pairs of orders by a score. Remove symmetric freedom first (the order of the turns), then parts that don't take part (the ties). Then take out the largest element and close the gap.

**Signals in the problem statement:**

- Two players with the same cards, so a permutation in disguise.
- The score counts places with "higher" and "lower".
- Many questions with n up to a few thousand, so one table of size n² for all.
- An equal case that can be separated.

**Related problems in this list:**

- [[cses-raab-game-i|Raab Game I]]: build one such game instead of counting all.
- [[cses-christmas-party|Christmas Party]]: permutations in which nobody gets their own number, so no ties, without points.
- [[cses-collecting-numbers-distribution|Collecting Numbers Distribution]]: the same counts if ties are not separated.
- [[cses-counting-permutations|Counting Permutations]]: another table that grows by the largest element.
- [[cses-binomial-coefficients|Binomial Coefficients]]: factorials and their inverses.

**Takeaway:** if a dimension of the table only counts elements that do nothing, choose these elements in advance and drop the dimension.

## 13. 60-second revision card

**Key insight:** answer = n! · C(n, a + b) · (answers without ties for a + b cards). For these, take out the highest card of both players and let their opponents meet.

**Invariant:** `ways[a][b]` is the number of answers to 1, …, a + b without a tie in which the first player gets a points and the second b.

**Complexity:** O(P²) for one table with P ≤ 5000, O(1) per question, 37.5 MB.

**Code skeleton:**

```java title="Raab Game II with one table"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    static final long MOD = 1_000_000_007;

    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int t = read(in), max = 0;
        int[][] test = new int[t][3];
        for (int[] x : test) {
            for (int i = 0; i < 3; i++) x[i] = read(in);
            max = Math.max(max, x[0]);
        }
        long[] fact = new long[max + 1];
        fact[0] = 1;
        for (int i = 1; i <= max; i++) fact[i] = fact[i - 1] * i % MOD;
        int[][] ways = new int[max / 2 + 1][];              // ways[a][b]: points a and b, no tie
        ways[0] = new int[max + 1];
        ways[0][0] = 1;
        for (int a = 1; a <= max / 2; a++) {
            ways[a] = new int[max - a + 1];
            for (int b = 1; a + b <= max; b++) {
                ways[a][b] = (int) (((long) a * ways[a][b - 1] + (long) b * ways[a - 1][b]
                        + (a + b - 1L) * ways[a - 1][b - 1]) % MOD);
            }
        }
        StringBuilder out = new StringBuilder();
        for (int[] x : test) {
            int n = x[0], a = Math.min(x[1], x[2]), b = Math.max(x[1], x[2]), ties = n - a - b;
            if (ties < 0) {
                out.append("0\n");
                continue;
            }
            long choose = fact[n] * power(fact[ties] * fact[a + b] % MOD, MOD - 2) % MOD;
            out.append(choose * ways[a][b] % MOD * fact[n] % MOD).append('\n');
        }
        System.out.print(out);
    }

    /** base^e modulo MOD. */
    static long power(long base, long e) {
        long result = 1;
        for (long square = base % MOD; e > 0; e >>= 1) {
            if ((e & 1) == 1) result = result * square % MOD;
            square = square * square % MOD;
        }
        return result;
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

**Main traps:**

- a + b > n gives 0, and must be caught first.
- The third term, for exchanged cards.
- a belongs to `ways[a][b-1]`.
- Cast to `long` before multiplying.

**What to say in one breath:** "The order of the turns gives n!. The ties are chosen in C(n, a + b) ways. For the rest without ties, I take out the highest card of both players. Their opponents then form a pair: won by the first, a times ways[a][b−1]; won by the second, b times ways[a−1][b]; or the same card, a + b − 1 times ways[a−1][b−1]. One table answers all questions."
