---
problemId: cses-counting-bishops
title: Counting Bishops
source: cses
sourceUrl: https://cses.fi/problemset/task/2176
difficulty: hard
patterns: [counting, combinatorics, dp, backtracking]
relatedLessons: [a9-n-queens, a11-1d-dp, a11-2d-dp, a13-bitmasking, a1-time-complexity]
companies: []
timeToSolve: 45
---

## 1. Problem restatement

You have a chessboard with n rows and n columns, and k bishops. A bishop attacks along the diagonals, in all four diagonal directions and over any distance. Count the ways to put the k bishops on different squares so that no two of them are on the same diagonal.

The bishops all look the same, so only the set of occupied squares matters. Boards that look different after a rotation are counted separately. Print the number modulo 10^9 + 7, that is, its remainder when divided by 10^9 + 7.

**Example 1** (the CSES example)

- Input: `5 4`
- Output: `2728`

**Example 2** (an extra example)

- Input: `2 2`
- Output: `4`
- Why: there are 6 ways to choose 2 of the 4 squares. Two of these pairs are on a diagonal: the two opposite corners, in both directions. The other four pairs are neighbours in a row or a column, and bishops don't attack along rows and columns.

**What the problem statement guarantees**

- 1 ≤ n ≤ 500.
- 1 ≤ k ≤ n².
- Time limit: 1 second (memory limit 512 MB).

## 2. Practice first: try it before reading on

If you have not solved this yet, stop here and try. The final program is short. It's worth finding out on your own why the obvious order of work fails.

**How to practise**

1. Set a timer for 45 minutes and talk out loud.
2. Draw a 5 × 5 board and colour it like a chessboard. Put a bishop somewhere and mark what it attacks.
3. Write a program that tries all placements, and note the results for n = 3.
4. Look for a way to place bishops in which the number of free squares is known, without knowing where the earlier ones stand.
5. Test with `1 1`, `2 2`, `5 4`, and with more bishops than possible.

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> A bishop never leaves its colour. What does this say about the bishops on dark squares and those on light squares?

> [!HINT] Hint 2: the kind of tool you need
> Take one colour, and only the diagonals in one direction. Each of them holds at most one bishop. Go through these diagonals one after another and keep a table over the number of bishops. The question is how many squares of the next diagonal are attacked. For one special order of the diagonals, the answer depends only on the number of bishops.

> [!HINT] Hint 3: almost the whole plan
> Sort the diagonals of one colour by length. The squares of a shorter diagonal are attacked along the other direction only by lines that also cross every longer diagonal. So each earlier bishop blocks exactly one square of the next diagonal. With length L and j − 1 bishops before, there are L − (j − 1) free squares: ways[j] += ways[j − 1] · (L − (j − 1)). Do this for both colours, and combine: sum over i of dark[i] · light[k − i].

**Check yourself before revealing the walkthrough**

- [ ] `5 4` gives 2728 and `2 2` gives 4
- [ ] `1 1` gives 1
- [ ] `4 6` gives 16 and `4 7` gives 0
- [ ] I can say why the order of the diagonals matters
- [ ] I can say why the two colours are multiplied and not added

## 3. Interview script: understand the problem (≈4 min)

**Me:** Do bishops block each other's line, as in chess? If one stands between two others, do the outer two still attack each other?

**Interviewer:** The rule here is only: two bishops on the same diagonal attack each other. And in your case, the middle one would attack both anyway.

**Me:** Right, so it makes no difference. The bishops aren't numbered?

**Interviewer:** No, only the squares count.

**Me:** I'll look at the diagonals. I number rows and columns from 0. On a diagonal going up to the right, row + column is constant. I call them rising. On the other ones, going down to the right, row − column is constant. I call them falling. So every square has one rising and one falling diagonal.

```text
row + column (rising)            row - column (falling)
  0 1 2 3 4                        0 -1 -2 -3 -4
  1 2 3 4 5                        1  0 -1 -2 -3
  2 3 4 5 6                        2  1  0 -1 -2
  3 4 5 6 7                        3  2  1  0 -1
  4 5 6 7 8                        4  3  2  1  0
```

**Me:** The rule becomes: no two bishops have the same number in the left table, and no two have the same number in the right one.

**Interviewer:** That sounds like rooks.

**Me:** Yes, like rooks on a strange board, in which the rows have different lengths. There's one more thing. Row + column and row − column are both even or both odd. So an even rising diagonal only crosses even falling ones. That's the colour of the square. The two colours have nothing to do with each other.

**Interviewer:** How large can k be?

**Me:** Up to n², but there are only 2n − 1 rising diagonals. So for large k the answer is 0.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| 1 ≤ n ≤ 500 | A table over diagonals and bishops has about 1000 · 500 entries. That's fine. |
| 1 ≤ k ≤ n² | k can be 250,000. An array index with k needs a check. |
| Answer modulo 10^9 + 7 | Sums and products are reduced at each step. |
| Time limit 1 s | Trying placements ends at very small boards. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| Two bishops on one diagonal always attack each other | At most one bishop per diagonal, in both directions. |
| Bishops can't be told apart | I count sets of squares, and don't multiply by k!. |
| 0 is a possible answer | For more bishops than fit, print 0. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| Rotated and mirrored boards count separately | The example 2 × 2 gives 4, which fits. |
| Rows and columns don't matter | Bishops attack only along diagonals. |

### Edge cases I will keep in mind

- n = 1, k = 1: one square, the answer is 1.
- One colour without squares: for n = 1 there is no square of the second colour.
- k = 2n − 2, the largest possible number for n ≥ 2.
- k = 2n − 1: there are enough rising diagonals, but the answer is 0.
- k much larger than any array, such as `500 250000`.

## 4. Think out loud: from first idea to best solution

> "I can decide square by square and mark diagonals. That explodes. Then I can go diagonal by diagonal and remember which falling diagonals are used. That's still 2 to the 2n − 1 sets. If I find an order in which only the number of used diagonals matters, the sets disappear."

### Approach 1: Decide square by square (too slow)

#### What I say out loud

> "I go through all squares. Each one stays empty, or it gets a bishop, if its two diagonals are free. When all k bishops are placed, I count one."

#### Intuition

This is **backtracking**: decide, go on, and take the decision back. It's the method from [[nc-n-queens|N-Queens]], with only the diagonals as a rule.

```mermaid title="n = 2, k = 2: the first bishop and what is left for the second one"
flowchart TD
    R["2 bishops, empty board"] --> A["first on (0,0)"]
    R --> B["first on (0,1)"]
    R --> C["first on (1,0)"]
    A --> A1["second on (0,1)"]
    A --> A2["second on (1,0)"]
    A --> A3["(1,1): same falling diagonal"]
    B --> B1["second on (1,1)"]
    B --> B2["(1,0): same rising diagonal"]
    C --> C1["second on (1,1)"]
```

Notice that the second bishop is always on a later square than the first. So each set of squares is found once. A first bishop on (1,1) isn't drawn, since no square is left after it.

#### Algorithm

1. `place(cell, left)`: if no bishop is left, return 1. If no square is left, return 0.
2. Count the ways in which this square stays empty.
3. If the rising and the falling diagonal are free, mark them, count the ways with a bishop here, and unmark them.

#### Why it is correct

Every set of k squares corresponds to one sequence of yes/no decisions. The check forbids exactly the sets with two bishops on one diagonal.

#### Dry run

`2 2`. These are the moments in which a bishop is placed.

| Bishops so far | Next square tried | Result |
|---|---|---|
| none | (0,0) | placed |
| (0,0) | (0,1) | free: **way 1** |
| (0,0) | (1,0) | free: **way 2** |
| (0,0) | (1,1) | the falling diagonal is used |
| none | (0,1) | placed |
| (0,1) | (1,0) | the rising diagonal is used |
| (0,1) | (1,1) | free: **way 3** |
| none | (1,0) | placed |
| (1,0) | (1,1) | free: **way 4** |
| none | (1,1) | placed, but no square is left for the second one |

There are 19 calls, because "stays empty" is a call too.

#### Java code

```java title="Approach 1: decide square by square (only for small inputs)"
import java.util.Scanner;

public class Main {
    public static void main(String[] args) {
        Scanner in = new Scanner(System.in);
        int n = in.nextInt(), k = in.nextInt();
        System.out.println(place(n, 0, k, new boolean[2 * n - 1], new boolean[2 * n - 1]) % 1_000_000_007);
    }

    /** Ways to put "left" more bishops on the cells from number "cell" on. */
    static long place(int n, int cell, int left, boolean[] up, boolean[] down) {
        if (left == 0) return 1;
        if (cell == n * n) return 0;
        int r = cell / n, c = cell % n;
        long ways = place(n, cell + 1, left, up, down);             // this cell stays empty
        if (!up[r + c] && !down[r - c + n - 1]) {
            up[r + c] = down[r - c + n - 1] = true;
            ways += place(n, cell + 1, left - 1, up, down);         // a bishop on this cell
            up[r + c] = down[r - c + n - 1] = false;                // undo
        }
        return ways;
    }
}
```

#### Time complexity

**Exponential:** at least one call for each way. I counted 12,226 calls for `5 4`, 427,148 for `6 6`, and 3,627,794 for `7 6`. For n = 500 this is out of reach.

#### Space complexity

**O(n²)** for the recursion, which goes through all n² squares. The marks need O(n).

#### The bridge to the next approach

> "Each rising diagonal holds at most one bishop. So I can go through the rising diagonals and choose one square or none. For the later diagonals, it only matters which falling diagonals are used. It doesn't matter which bishop used them. So I can put all placements with the same set together."

### Approach 2: One number per set of used diagonals (too slow)

#### What I say out loud

> "I go through the 2n − 1 rising diagonals. `ways[used]` is the number of placements that use exactly this set of falling diagonals. For the next rising diagonal, I either skip it or put a bishop on one of its squares. That adds one new falling diagonal to the set."

#### Intuition

A set of falling diagonals is stored as a number: bit i is 1 if diagonal i is used. This is called a **bitmask**. The number of bishops doesn't need a place of its own, since each bishop uses one falling diagonal: it's the number of ones.

```text
n = 2, falling diagonals:   bit 0 = {(0,1)}   bit 1 = {(0,0), (1,1)}
                            bit 2 = {(1,0)}

rising diagonal 0:  (0,0)          can use bit 1
rising diagonal 1:  (0,1), (1,0)   can use bit 0 or bit 2
rising diagonal 2:  (1,1)          can use bit 1
```

Notice that the rising diagonals 0 and 2 compete for the same falling diagonal, but diagonal 1 doesn't share anything with them. These are the two colours again.

#### Algorithm

1. `ways[0] = 1`: nothing placed.
2. For each rising diagonal, for each set `used` from large to small, and for each square of the diagonal: if its falling diagonal is in `used`, add `ways[used without it]`.
3. Add up `ways[used]` for all sets with k ones.

#### Why it is correct

A legal placement has at most one bishop on each rising diagonal. So it's determined by one decision per rising diagonal. The falling diagonal of a new bishop must be unused, and that's exactly the condition "the set without it was reached before".

Sets go from large to small, because `used` without one element is a smaller number. So its value still belongs to the time before the current diagonal, and no diagonal gets two bishops.

#### Dry run

`2 2`. The sets are written as bits 2, 1, 0.

| After rising diagonal | 000 | 001 | 010 | 011 | 100 | 101 | 110 | 111 |
|---|---|---|---|---|---|---|---|---|
| 0 | 1 | 0 | 1 | 0 | 0 | 0 | 0 | 0 |
| 1 | 1 | 1 | 1 | 1 | 1 | 0 | 1 | 0 |
| 2 | 1 | 1 | 2 | 2 | 1 | 0 | 2 | 0 |

The sets with two ones are 011, 101 and 110: 2 + 0 + 2 = 4. The set 101 stays 0, since both of its diagonals would have to be used from the same rising diagonal 1.

#### Java code

```java title="Approach 2: one number per set of used diagonals (only for small inputs)"
import java.util.Scanner;

public class Main {
    static final long MOD = 1_000_000_007;

    public static void main(String[] args) {
        Scanner in = new Scanner(System.in);
        int n = in.nextInt(), k = in.nextInt();
        long[] ways = new long[1 << (2 * n - 1)];           // one number per set of used falling diagonals
        ways[0] = 1;
        for (int up = 0; up <= 2 * n - 2; up++) addDiagonal(ways, n, up);

        long answer = 0;
        for (int used = 0; used < ways.length; used++) {
            if (Integer.bitCount(used) == k) answer += ways[used];
        }
        System.out.println(answer % MOD);
    }

    /** Leaves the rising diagonal r + c = up empty, or puts one bishop on it. */
    static void addDiagonal(long[] ways, int n, int up) {
        for (int used = ways.length - 1; used >= 0; used--) {   // larger sets first: they read smaller, old ones
            for (int r = Math.max(0, up - n + 1); r <= Math.min(up, n - 1); r++) {
                int down = 1 << (r - (up - r) + n - 1);
                if ((used & down) != 0) ways[used] += ways[used ^ down];
            }
            ways[used] %= MOD;
        }
    }
}
```

#### Time complexity

**O(n² · 2^(2n − 1)).** Over all rising diagonals, each of the n² squares is looked at once per set. For n = 8 that's 64 · 32,768, about 2 million steps. For n = 12 it's already 144 · 8,388,608, about 1.2 billion.

#### Space complexity

**O(2^(2n − 1))** numbers. For n = 12 that's 64 MB.

#### The bridge to the next approach

> "I need the set only to know which squares of the next diagonal are attacked. If I always knew that every earlier bishop attacks exactly one square of the next diagonal, then the number of bishops would be enough. An earlier bishop blocks a falling diagonal. So I want an order in which every earlier falling diagonal also crosses the next rising one."

### Approach 3: One colour, short diagonals first (recommended)

#### What I say out loud

> "I treat the two colours separately. In one colour I sort the rising diagonals by length. All falling diagonals that cross a short rising diagonal also cross every longer one. So with j − 1 bishops placed, a diagonal with L squares has exactly L − (j − 1) free squares, wherever they stand. That gives a small table. In the end I share the k bishops between the colours."

#### Intuition

Here is one colour of the 5 × 5 board. For each rising diagonal I list the falling diagonals that cross it, by the number row − column.

```text
the colour with 13 squares     rising   crossed falling diagonals   length
                                 0               0                     1
   0  .  2  .  4                 8               0                     1
   .  2  .  4  .                 2          -2   0   2                 3
   2  .  4  .  6                 6          -2   0   2                 3
   .  4  .  6  .                 4      -4  -2   0   2   4             5
   4  .  6  .  8
 (number = row + column)
```

Notice the triangle: each list contains all the lists above it. That's the whole idea. A bishop that stands on a short diagonal blocks a falling diagonal, and that one crosses all longer rising diagonals too, each in exactly one square. Two bishops block two different squares there, because they are on different falling diagonals.

In the natural order 0, 2, 4, 6, 8 this fails: a bishop on the long diagonal 4 may stand at the edge, on falling diagonal 4. It doesn't attack anything on diagonal 6.

```mermaid title="A diagonal with 3 squares, one bishop placed before"
flowchart LR
    A["1 bishop so far, ways[1]"] -->|"leave the diagonal empty"| B["still 1 bishop"]
    A -->|"3 - 1 = 2 free squares"| C["2 bishops"]
    C --> D["ways[2] grows by ways[1] * 2"]
```

#### Algorithm

1. One colour has rising diagonals with 1, 3, 5, … squares, the other one with 2, 4, 6, … squares. Every length below n appears twice, and length n appears once (the long diagonal in the middle).
2. For one colour, start with `ways[0] = 1`. For each diagonal, from short to long, with L squares: for j from L down to 1,
   `ways[j] = ways[j] + ways[j - 1] * (L - (j - 1))`.
3. With `first` and `second` for the two colours, the answer is the sum over i of `first[i] * second[k - i]`, for all indices that exist.

#### Why it is correct

**The colours are independent.** On a rising diagonal, row + column is fixed, and a square has row − column of the same parity (both even or both odd), since the difference between the two is 2 · column. So squares of different colours never share a diagonal. Every legal placement is a pair of legal placements, one per colour. That's why the numbers are multiplied, and summed over all ways to split k.

**The lengths.** The rising diagonal with number s has the squares with row + column = s. For s ≤ n − 1 these are s + 1 squares, and the diagonal 2n − 2 − s has the same length by symmetry. So lengths 1 to n − 1 appear twice and n once. Two numbers s and s + 1 have different parity, so the lengths 1, 3, 5, … belong to one colour and 2, 4, 6, … to the other.

**The lists are nested.** On a rising diagonal with L squares, row − column takes the values −(L − 1), −(L − 3), …, L − 1, in steps of 2. For s ≤ n − 1 this can be read off: the row goes from 0 to s, and row − column = 2 · row − s. For the diagonals in the other half, the board is symmetric. A longer diagonal of the same colour has the same parity and a wider range, so it contains all these values.

**The count.** Say j − 1 bishops stand on diagonals processed before. They block j − 1 different falling diagonals. All of them cross the current diagonal, each in one square. So exactly j − 1 of the L squares are attacked, and L − (j − 1) are free. If j − 1 = L, nothing is free, and the factor is 0.

**Invariant:** after some diagonals of one colour, `ways[j]` is the number of legal placements of j bishops on exactly these diagonals.

**The 25-second version:** "Bishops stay on their colour, so I count each colour alone and combine at the end. Within a colour, at most one bishop is on each rising diagonal. I process these diagonals from short to long. Every falling diagonal that crosses a shorter one also crosses the longer ones, so each earlier bishop takes away exactly one square. With j minus 1 bishops and length L there are L minus j plus 1 choices. That's n squared steps in total."

#### Dry run

`3 2`. The first colour has the lengths 1, 1, 3. The second one has 2, 2.

| Colour | Length | `ways` for 0, 1, 2, 3 bishops | How it is made |
|---|---|---|---|
| first | start | 1, 0, 0, 0 | |
| | 1 | 1, 1, 0, 0 | j = 1: 0 + 1 · 1 |
| | 1 | 1, 2, 0, 0 | j = 1: 1 + 1 · 1 |
| | 3 | 1, 5, 4, 0 | j = 3: 0 + 0 · 1, j = 2: 0 + 2 · 2, j = 1: 2 + 1 · 3 |
| second | start | 1, 0, 0, 0 | |
| | 2 | 1, 2, 0, 0 | j = 2: 0 + 0 · 1, j = 1: 0 + 1 · 2 |
| | 2 | 1, 4, 2, 0 | j = 2: 0 + 2 · 1, j = 1: 2 + 1 · 2 |

For k = 2: `first[0] * second[2]` + `first[1] * second[1]` + `first[2] * second[0]` = 1 · 2 + 5 · 4 + 4 · 1 = 26. A check: with one bishop, the first colour has 5 ways and the second one 4, and these are the numbers of squares.

#### Java code

```java title="Approach 3: one colour, short diagonals first (recommended)"
import java.util.Scanner;

public class Main {
    static final long MOD = 1_000_000_007;

    public static void main(String[] args) {
        Scanner in = new Scanner(System.in);
        int n = in.nextInt(), k = in.nextInt();
        long[] first = oneColour(n, 1);             // diagonals with 1, 3, 5, ... cells
        long[] second = oneColour(n, 2);            // diagonals with 2, 4, 6, ... cells

        long answer = 0;
        for (int i = 0; i <= Math.min(k, n); i++) {
            if (k - i <= n) answer = (answer + first[i] * second[k - i]) % MOD;
        }
        System.out.println(answer);
    }

    /** ways[j] = ways to put j bishops on the colour whose diagonals have shortest, shortest + 2, ... cells. */
    static long[] oneColour(int n, int shortest) {
        long[] ways = new long[n + 1];
        ways[0] = 1;
        for (int length = shortest; length <= n; length += 2) {
            int times = length < n ? 2 : 1;                 // two diagonals of each length, but one main diagonal
            for (int t = 0; t < times; t++) {
                for (int j = length; j >= 1; j--) {
                    ways[j] = (ways[j] + ways[j - 1] * (length - (j - 1))) % MOD;
                }
            }
        }
        return ways;
    }
}
```

#### Time complexity

**O(n²).** For a diagonal with L squares, the inner loop makes L steps. All rising diagonals together have n² squares, so there are exactly n² steps: 250,000 for n = 500. The last loop makes at most n + 1 steps.

#### Space complexity

**O(n)** for the two arrays.

## 5. Comparison table

n = side of the board, k = number of bishops. Nothing here depends on chance.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Decide square by square (too slow) | O(2^(n²)) | O(2^(n²)) | O(n²) |
| 2. One number per set of used diagonals (too slow) | O(n² · 2^(2n − 1)) | O(n² · 2^(2n − 1)) | O(2^(2n − 1)) |
| 3. One colour, short diagonals first (recommended) | O(n²) | O(n²) | O(n) |

The first line is a rough upper bound. The rule about the diagonals cuts most of the tree.

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Decide square by square (too slow) | Shows the placements, needs no idea | Ends at about n = 7 | To test the others |
| 2. One number per set of used diagonals (too slow) | Works with blocked squares too | 2^(2n − 1) numbers | n up to about 10 with an irregular board |
| 3. One colour, short diagonals first (recommended) | A dozen lines, all k at once | Needs the full, square board | The answer |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 3. Draw the triangle of falling diagonals for n = 5. With this picture, the formula explains itself.

**Is it optimal?** I don't claim that. The input has only two numbers, so the size of the input gives no useful lower bound. 250,000 steps are far below any limit that matters.

**When another one is better in practice:** Approach 2, if some squares may not be used and the board is tiny. Then the lists of free squares are not nested any more.

**Where to stop:** after Approach 3. An early exit for k > 2n − 2 is possible, but the program doesn't need it.

## 7. Interview script: code it and test it

### What I say while coding

> "I write one method for a colour. Its parameter is the length of the shortest diagonal, 1 or 2. The lengths grow in steps of 2."

> "Every length below n is used twice, the length n once."

> "The inner loop goes down, because `ways[j]` needs `ways[j - 1]` from before this diagonal. It starts at the length: a diagonal with L squares can't be the L + 1-th to get a bishop, since all lists before it are inside its own."

> "The factor is length − (j − 1), at least 1 in this loop. So nothing becomes negative."

> "In the last loop, i is the number of bishops on the first colour. Both i and k − i must fit into the arrays. For a huge k, no term is added, and the answer is 0."

### Testing out loud

**A normal case, `5 4`:** the first colour gives 1, 13, 46, 46, 8, 0. The second one gives 1, 12, 38, 32, 4, 0. The sum is 1 · 4 + 13 · 32 + 46 · 38 + 46 · 12 + 8 · 1 = 4 + 416 + 1748 + 552 + 8 = 2728. Correct.

**`2 2`:** both colours give 1, 2, 0. 1 · 0 + 2 · 2 + 0 · 1 = 4. Correct.

**`1 1`, one colour without squares:** the first colour gives 1, 1. For the second one, the loop doesn't start, because 2 > 1, so it stays 1, 0. The sum is 1 · 0 + 1 · 1 = 1. Correct.

**k = 2n − 2, `4 6`:** both colours give 1, 8, 14, 4, 0. Only 3 + 3 fits: 4 · 4 = 16. Correct.

**k = 2n − 1, `4 7`:** one colour would need 4 bishops, and `first[4]` = `second[4]` = 0. The answer is 0. Correct.

**A huge k, `500 250000`:** i goes from 0 to 500, but k − i is always larger than 500. It prints 0. Correct.

**Official tests:** the site stores 12 of the 13 CSES tests. Approach 3 passes all 12. Seven of them have n = 123 or n = 500, or n = 8 with 8 bishops. Approach 2 passes the 6 tests with n ≤ 8. Approach 1 passes the 5 tests with n ≤ 2. I did not run the slow ones on the others.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 3 min | Same diagonal, not numbered, 0 possible |
| Rising and falling diagonals | 5 min | Row + column, row − column, two colours |
| Slow solutions | 6 min | Square by square, then sets of diagonals |
| The order | 10 min | Triangle for n = 5, why every bishop blocks one square |
| Code | 6 min | One method, two calls, combination |
| Test | 5 min | `1 1`, `2 2`, `3 2`, a large k |
| Follow-ups | 8 min | Largest k, rectangular boards, blocked squares |
| Reserve | 2 min | |

**Where the time should go:** into the order of the diagonals. Say first why the natural order fails. Then the solution looks necessary and not like a trick.

**If you get stuck:**

1. Rotate the board by 45 degrees in your mind, or write the table of falling diagonals per rising diagonal.
2. Count for n = 3 by hand, one colour at a time.
3. If the order doesn't come, write Approach 2 and ask what you'd need to replace the set by its size.

## 9. Interviewer challenges

### About the order

#### What exactly goes wrong if you process the diagonals from corner to corner?

**What they are testing:** whether you know why the sorting is needed.

**How to reason:** find a bishop that doesn't attack the next diagonal.

**What I say:** "After the long middle diagonal come shorter ones. A bishop at the edge of the middle diagonal, in the corner of the board, is on a falling diagonal with one square only. It attacks nothing on the later diagonals. But my formula would take away one square for it. So the number of free squares would depend on where the bishops stand."

**Nuance:** the 2 × 2 board still gives the right answer with this order, but `3 2` gives 24 instead of 26 (I ran it). Later the factor even becomes negative.

#### Could you sort all diagonals of both colours together?

**What they are testing:** whether the split into colours is really needed.

**How to reason:** check the nesting for a diagonal of length 1 and one of length 2.

**What I say:** "No. The diagonal with one square is crossed by falling diagonal 0. The one with two squares is crossed by −1 and 1. So the short list isn't inside the longer one, and an earlier bishop of the other colour attacks nothing here. One table for everything would subtract too much."

**Nuance:** I ran this too: `2 2` gives 2 instead of 4. The split is not an optimization here. It's needed for the answer to be right.

### About the counting

#### Why do two bishops never block the same square of the next diagonal?

**What they are testing:** the exact number of blocked squares.

**How to reason:** ask through which line a blocked square is attacked.

**What I say:** "A square of the current rising diagonal is attacked along its falling diagonal. The other bishops on this rising diagonal don't exist, as each rising diagonal gets at most one. Two earlier bishops stand on two different falling diagonals, because they don't attack each other. Different falling diagonals cross my diagonal in different squares. So j − 1 bishops block exactly j − 1 squares."

**Nuance:** both parts are needed: "at least one each" comes from the nested lists, and "not the same one" comes from the rule of the game.

#### Why does the inner loop run downwards?

**What they are testing:** updates in one row.

**How to reason:** look at what `ways[j - 1]` should mean at the moment it is read.

**What I say:** "It must be the number of placements without the current diagonal. Going down, `ways[j - 1]` is updated after `ways[j]`. If I went up, I'd put several bishops on the same rising diagonal."

**Nuance:** with an upward loop, `2 2` gives 6 (I ran it). The pair (0,1), (1,0) on the same rising diagonal is added, and even twice, once for each order.

#### What is the largest number of bishops?

**What they are testing:** whether you can reason about the limit without the table.

**How to reason:** one bishop per rising diagonal, and then look at the two corners.

**What I say:** "There are 2n − 1 rising diagonals, so at most 2n − 1 bishops. The first and the last one have only one square each, two opposite corners. Both corners are on the same falling diagonal. So only one of them can be used, and for n ≥ 2 the limit is 2n − 2."

**Nuance:** this shows that more is impossible. That 2n − 2 is really possible follows from the values of the table, for example 16 ways for `4 6`.

## 10. Follow-up questions the interviewer might ask

**"Count for all k at once."**
The two arrays already contain everything. Multiply them like polynomials: the answer for k is the sum over i. O(n²) time for all k, O(n) space.

**"How many ways are there for k = 2n − 2?"**
For n = 2 to 6 my table gives 4, 8, 16, 32, 64. That looks like 2^n. I found it from these values, and I haven't proved it here.

**"Rooks instead of bishops."**
Choose k rows and k columns and pair them: C(n, k)² · k!. O(n) time with factorials, as on [[cses-binomial-coefficients|Binomial Coefficients]]. The nested lists aren't needed, because all rows have the same length.

**"The board has different numbers of rows and columns."**
Then the lists aren't nested any more. With 2 rows and 4 columns, one rising diagonal is crossed by the falling diagonals −1 and 1 (column − row), and another one of the same colour by 1 and 3. Neither contains the other. A table over the set of used falling diagonals still works for small boards: with r rows and c columns that's O(r · c · 2^(r + c − 1)) time and O(2^(r + c − 1)) space.

**"Some squares are blocked."**
The lists can be anything then, and the nesting is lost. For small boards, use Approach 2 and leave the blocked squares out. O(n² · 2^(2n − 1)) time.

**"Queens instead of bishops."**
Queens also attack along rows and columns. The two colours are then linked, and no short table is known to me. Backtracking works for small n, see [[nc-n-queens-ii|N-Queens II]].

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Using the natural order of the diagonals.** `3 2` gives `24` instead of `26` (verified).
- **Processing the longest diagonal first.** `3 2` gives `22` (verified). The nesting has to go from the inside to the outside.
- **Putting both colours into one table.** `2 2` gives `2` instead of `4` (verified).
- **Adding the colours instead of multiplying.** `2 2` gives `6` (verified). Every placement on one colour goes together with every placement on the other.
- **Multiplying or dividing by k!.** The table chooses squares diagonal by diagonal in a fixed order, so each set of squares is counted once.

### Implementation mistakes

> [!MISTAKE] Using the long diagonal twice
> There is only one diagonal with n squares. If every length is used twice, `1 1` gives `2` and `2 2` gives `10` (verified).

- **Running the inner loop upwards.** `2 2` gives `6` (verified).
- **The factor length − j.** `1 1` gives `0` (verified). Before the j-th bishop, there are j − 1 others.
- **No check for a large k.** Without `k - i <= n`, `2 4` stops with an `ArrayIndexOutOfBoundsException` (verified). k can be n².
- **An array of size k + 1.** It works, but for k = 250,000 it's 500 times larger than needed.

## 12. Pattern recognition

**The pattern:** place things on lines that block each other. Find an order in which every earlier choice takes away exactly one option. Then the number of earlier choices is enough, and no set is needed.

**Signals in the problem statement:**

- Pieces that attack along lines, and only a count is asked.
- The board falls into parts that don't influence each other.
- The lists of options are nested, or can be sorted so that they are.

**Related problems in this list:**

- [[nc-n-queens-ii|N-Queens II]]: backtracking with marked diagonals.
- [[cses-chessboard-and-queens|Chessboard and Queens]]: the same with blocked squares.
- [[cses-two-knights|Two Knights]]: all pairs minus the attacking pairs.
- [[cses-grid-completion|Grid Completion]]: one letter per row and column, with collisions.
- [[cses-hamiltonian-flights|Hamiltonian Flights]]: a table over sets, as in Approach 2.
- [[cses-creating-strings-ii|Creating Strings II]]: independent choices, multiplied.

**Takeaway:** if a table needs to know *which* things are used, look for an order in which it's enough to know *how many*. Nested lists, smallest first, give you this order.

## 13. 60-second revision card

**Key insight:** colours are independent. In one colour, process the rising diagonals from short to long. Then each earlier bishop blocks exactly one square of the next diagonal.

**Invariant:** `ways[j]` = legal placements of j bishops on the diagonals of this colour processed so far.

**Complexity:** O(n²) time, O(n) space.

**Code skeleton:**

```java title="Counting Bishops, compact"
import java.util.Scanner;

public class Main {
    static final long P = 1_000_000_007;

    public static void main(String[] args) {
        Scanner in = new Scanner(System.in);
        int n = in.nextInt(), k = in.nextInt();
        long[] odd = colour(n, 1), even = colour(n, 2);
        long answer = 0;
        for (int i = 0; i <= n; i++) {
            if (k - i >= 0 && k - i <= n) answer = (answer + odd[i] * even[k - i]) % P;
        }
        System.out.println(answer);
    }

    static long[] colour(int n, int shortest) {
        long[] ways = new long[n + 1];
        ways[0] = 1;
        for (int length = shortest; length <= n; length += 2) {
            for (int t = length < n ? 2 : 1; t > 0; t--) {
                for (int j = length; j > 0; j--) ways[j] = (ways[j] + ways[j - 1] * (length - j + 1)) % P;
            }
        }
        return ways;
    }
}
```

**Main traps:**

- Lengths below n twice, length n once.
- The inner loop runs downwards, with the factor length − (j − 1).
- k can be much larger than the arrays.

**What to say in one breath:** "Bishops stay on their colour, so I count both colours and combine them. In one colour each rising diagonal holds at most one bishop. From short to long, all earlier bishops attack one square each on the next diagonal, so the j-th bishop has length minus j plus 1 choices. That's n squared steps for the whole board."
