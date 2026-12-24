---
problemId: cses-counting-grids
title: Counting Grids
source: cses
sourceUrl: https://cses.fi/problemset/task/2210
difficulty: hard
patterns: [mathematics, burnside, combinatorics, counting, matrix]
relatedLessons: [a2-matrix, a13-bitmasking, a1-time-complexity, a14-edge-cases]
companies: []
timeToSolve: 35
---

## 1. Problem restatement

You have a square grid with n rows and n columns. Each of its squares is black or white. You may turn the whole grid by 90, 180 or 270 degrees. Two grids are the same if one can be turned so that it looks like the other one. Count the different grids and print the count modulo 10^9 + 7, that is, its remainder when divided by 10^9 + 7.

**Example 1** (the CSES example)

- Input: `4`
- Output: `16456`
- Why: there are 2^16 = 65536 ways to colour 16 squares. Most grids look different in all four positions, so four of them count as one. A quarter of 65536 is 16384. The answer is a bit larger, because some grids look the same after a turn.

**Example 2** (an extra example)

- Input: `2`
- Output: `6`
- Why: with `#` for black and `.` for white, the six different grids are

```text
..     #.     ##     .#     ##     ##
..     ..     ..     #.     #.     ##
```

**What the problem statement guarantees**

- 1 ≤ n ≤ 10^9.
- Time limit: 1 second (memory limit 512 MB).

## 2. Practice first: try it before reading on

If you have not solved this yet, stop here and try. The input is one number, and it can be a billion. So the program must be a calculation without a loop over the squares.

**How to practise**

1. Set a timer for 35 minutes and talk out loud.
2. Draw all 16 grids for n = 2 and put equal ones together.
3. For n = 3 and n = 4, mark a corner. Where does it go when you turn the grid by 90 degrees, again and again?
4. Do the same for the other squares, and look for a rule.
5. Test with n = 1 (2), n = 3 (140), n = 5 (8390720) and n = 10^9 (179934857).

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> A grid that looks the same after a quarter turn is decided by about a quarter of its squares. Why? How many such grids are there for n = 4?

> [!HINT] Hint 2: the kind of tool you need
> Burnside's lemma: the number of different grids is the average, over the four turns (0, 90, 180, 270 degrees), of the number of grids that the turn leaves unchanged. For one turn, the squares form loops, and all squares of a loop must have the same colour.

> [!HINT] Hint 3: almost the whole plan
> Let s = n². The turn by 0 degrees leaves all 2^s grids unchanged. For 90 and for 270 degrees, the loops have four squares, and for an odd n the middle square is alone. That makes s / 4 loops, rounded up. For 180 degrees there are s / 2 loops, rounded up. So the answer is (2^s + 2 · 2^(s/4 up) + 2^(s/2 up)) / 4. Use fast powers, and divide with the inverse of 4.

**Check yourself before revealing the walkthrough**

- [ ] Example 1 gives 16456, Example 2 gives 6
- [ ] n = 1 gives 2
- [ ] n = 3 gives 140, so the middle square is treated correctly
- [ ] n² fits into my number type for n = 10^9
- [ ] I can explain why 90 and 270 degrees give the same number

## 3. Interview script: understand the problem (≈3 min)

**Me:** Two grids are equal if I can turn one into the other. Only turning, no mirroring?

**Interviewer:** Only turning.

**Me:** And black and white stay what they are? An all-black grid isn't the same as an all-white one?

**Interviewer:** Right, they are different.

**Me:** Let me see what happens for n = 2. I turn clockwise.

```text
#.  ->  .#  ->  ..  ->  ..  ->  #.       4 positions, all different
..      ..      .#      #.      ..

.#  ->  #.  ->  .#                       only 2 different positions
#.      .#      #.

##  ->  ##                               only 1 position
##      ##
```

**Me:** So a grid can have 4, 2 or 1 different positions. If all had 4, the answer would be 2^(n²) / 4. For n = 2 that's 4, but the right answer is 6. The symmetrical grids make the difference.

**Interviewer:** How large can the numbers get?

**Me:** n² can be 10^18. That's the exponent of 2. The number 2^(10^18) itself can't be written down. I need powers modulo 10^9 + 7.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| n ≤ 10^9 | Not even one step per row is comfortable, and one step per square is impossible. I need a formula. |
| n² ≤ 10^18 | It fits into a `long`, whose limit is about 9.2 · 10^18. It doesn't fit into an `int`. |
| Two colours | Every free choice is a factor 2. |
| Modulo 10^9 + 7 | A prime, so I can divide by 4 with an inverse. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| Turning, but no mirroring | There are exactly four moves: 0, 90, 180 and 270 degrees. |
| The colours may not be swapped | I don't divide by 2 for that. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| Turning by 0 degrees is one of the moves | It changes nothing, but it must be counted in the average. |
| The input is one number | There's no list of questions. |

### Edge cases I will keep in mind

- n = 1: one square. All turns leave it as it is.
- An odd n, such as 3 or 5: there's a square in the middle that never moves.
- An even n: there is no middle square.
- n = 46341: the first n for which n² doesn't fit into an `int`.
- n = 10^9: the largest input.

## 4. Think out loud: from first idea to best solution

> "Listing all grids works up to n = 4. After that I use the average over the four turns. For each turn I need to know how many squares I can colour freely. I can find this by following the squares around. For n = 10^9 I need it as a formula, but the loops are so regular that this is easy."

### Approach 1: List all grids (too slow)

#### What I say out loud

> "I write a grid as a number with n² bits, one bit per square. I go through all numbers. A grid counts only if none of its other three positions is a smaller number. So each group of equal grids is counted once."

#### Intuition

For n = 2, a turn leads from grid to grid like this. I write a grid as `first row / second row`.

```mermaid title="n = 2: one arrow = one quarter turn (three of the six groups)"
flowchart LR
    A["#. / .. ✓"] --> B[".# / .."] --> C[".. / .#"] --> D[".. / #."] --> A
    E[".# / #. ✓"] --> F["#. / .#"] --> E
    G["## / ## ✓"] --> G
```

The check mark is on the grid with the smallest number. Notice that every circle has one check mark, no matter how long it is.

#### Algorithm

1. Give the square (row, column) the bit `row * n + column`. Rows and columns count from 0.
2. For each number from 0 to 2^(n²) − 1: compute the three turned grids. A quarter turn moves the square (row, column) to (column, n − 1 − row).
3. Count the grid if none of the three is smaller.

#### Why it is correct

**The turn.** The top row becomes the right column. So a square in row 0 lands in column n − 1, and its old column becomes its new row. That's what (column, n − 1 − row) says.

**The count.** Among the positions of a grid, one has the smallest number. Only this one is counted.

#### Dry run

Example 2, n = 2. The bits are written from the square (1, 1) on the left to (0, 0) on the right.

| Number | Bits | After one quarter turn | Counted? | total |
|---|---|---|---|---|
| 0 | 0000 | 0000 | yes | 1 |
| 1 | 0001 | 0010 | yes | 2 |
| 2 | 0010 | 1000 | no, 0001 is smaller | 2 |
| 3 | 0011 | 1010 | yes | 3 |
| 4 | 0100 | 0001 | no | 3 |
| 5 | 0101 | 0011 | no | 3 |
| 6 | 0110 | 1001 | yes | 4 |
| 7 | 0111 | 1011 | yes | 5 |
| 8 to 14 | | | no, each has a smaller position | 5 |
| 15 | 1111 | 1111 | yes | **6** |

#### Java code

```java title="Approach 1: list all grids (only for small n)"
import java.util.Scanner;

public class Main {
    public static void main(String[] args) {
        int n = new Scanner(System.in).nextInt();
        long total = 0;
        for (long grid = 0; grid < 1L << (n * n); grid++) {     // bit row * n + column: 1 = black
            if (isSmallestTurn(grid, n)) total++;
        }
        System.out.println(total % 1_000_000_007);
    }

    static boolean isSmallestTurn(long grid, int n) {
        long turned = grid;
        for (int turn = 1; turn < 4; turn++) {
            turned = quarterTurn(turned, n);
            if (turned < grid) return false;                    // the same grid was counted before
        }
        return true;
    }

    /** Turns the grid clockwise: (row, column) moves to (column, n - 1 - row). */
    static long quarterTurn(long grid, int n) {
        long turned = 0;
        for (int row = 0; row < n; row++) {
            for (int column = 0; column < n; column++) {
                if ((grid >> (row * n + column) & 1) == 1) turned |= 1L << (column * n + n - 1 - row);
            }
        }
        return turned;
    }
}
```

`1L << i` is the number that has only bit i, and `grid >> i & 1` reads bit i. See [[a13-bitmasking|Bitmasking]].

#### Time complexity

**O(2^(n²) · n²)**: up to three turns per grid, and each turn looks at all squares. For n = 4 there are 65,536 grids. For n = 5 there are already 33,554,432, and for n = 6 about 6.9 · 10^10.

#### Space complexity

**O(1)**: a grid is one number.

#### The bridge to the next approach

> "I need the number of groups without visiting the grids. This is the situation of Counting Necklaces: groups of different sizes, and a few moves. There, the answer was the average number of arrangements that a move leaves unchanged. So I have to look at four turns, and for each one count the grids that look the same afterwards."

### Approach 2: Average over the four turns, with loops found by walking (too slow)

#### What I say out loud

> "The answer is the average of four numbers: how many grids stay unchanged under 0, 90, 180 and 270 degrees. For a turn, I follow each square until I'm back. All squares on this way must have the same colour. So each loop is one free choice, and there are 2^loops unchanged grids."

#### Intuition

**Why the average?** This is Burnside's lemma. [[cses-counting-necklaces|Counting Necklaces]] derives it from zero. Here is the short version for four turns. I count pairs of a grid and a turn that doesn't change it.

| Group with | Turns that leave each grid unchanged | Pairs in the group |
|---|---|---|
| 4 different positions | 0° | 4 · 1 = 4 |
| 2 different positions | 0°, 180° | 2 · 2 = 4 |
| 1 position | 0°, 90°, 180°, 270° | 1 · 4 = 4 |

Every group has exactly 4 pairs. So the number of groups is the number of pairs divided by 4. And the pairs can be counted turn by turn.

**The loops.** Take n = 3 and a quarter turn. A corner goes to the next corner. The middle of a side goes to the middle of the next side. The square in the centre stays.

```mermaid title="n = 3, quarter turn: squares as (row, column), three loops"
flowchart LR
    A["(0,0)"] --> B["(0,2)"] --> C["(2,2)"] --> D["(2,0)"] --> A
    E["(0,1)"] --> F["(1,2)"] --> G["(2,1)"] --> H["(1,0)"] --> E
    M["(1,1)"] --> M
```

If the grid looks the same after the turn, then each square has the colour of the square it lands on. So all four corners have one colour, all four side squares have one colour, and the centre is free. That's 2 · 2 · 2 = 8 grids.

#### Algorithm

1. For each number of quarter turns from 0 to 3: start at each square that hasn't been seen. Move it by this turn until you meet a seen square. That's one loop.
2. Add 2^loops to the sum.
3. Divide the sum by 4, by multiplying with the inverse of 4 modulo the prime 10^9 + 7. (See [[cses-binomial-coefficients|Binomial Coefficients]] for inverses.)

#### Why it is correct

**The table of groups is complete.** Turn a grid by one quarter after the other. Let d be the first number of quarter turns, from 1 to 4, after which it looks as before. d = 3 isn't possible: three quarter turns to the right are one quarter turn to the left. If this changes nothing, then one turn to the right changes nothing either, and d would be 1. So d is 1, 2 or 4. The group has d different positions, and the turns that change nothing are the multiples of d. There are 4 / d of them. This gives d · 4 / d = 4 pairs.

**The loops.** A grid is unchanged exactly if every square has the same colour as the square it moves to. This means one colour per loop. The loops don't overlap and cover the grid. So there are 2^loops unchanged grids.

#### Dry run

n = 3, with 512 possible grids. The squares are written as in the picture.

| Turn | Loops | Number | Unchanged grids | Sum |
|---|---|---|---|---|
| 0° | each square alone | 9 | 512 | 512 |
| 90° | corners, sides, centre | 3 | 8 | 520 |
| 180° | (0,0) (2,2) – (0,1) (2,1) – (0,2) (2,0) – (1,0) (1,2) – (1,1) | 5 | 32 | 552 |
| 270° | corners, sides, centre | 3 | 8 | 560 |

560 / 4 = **140**.

Example 1, n = 4: the turns have 16, 4, 8 and 4 loops. The sum is 65536 + 16 + 256 + 16 = 65824, and 65824 / 4 = **16456**.

#### Java code

```java title="Approach 2: average over the turns, loops by walking (only for small n)"
import java.util.Scanner;

public class Main {
    static final long MOD = 1_000_000_007;

    public static void main(String[] args) {
        int n = new Scanner(System.in).nextInt();
        long sum = 0;
        for (int quarters = 0; quarters < 4; quarters++) {
            sum += power(2, loopsByWalking(n, quarters));       // grids that this turn does not change
        }
        System.out.println(sum % MOD * power(4, MOD - 2) % MOD);
    }

    /** Into how many closed loops do the squares fall if every square moves by this turn? */
    static int loopsByWalking(int n, int quarters) {
        boolean[][] seen = new boolean[n][n];
        int loops = 0;
        for (int r = 0; r < n; r++) {
            for (int c = 0; c < n; c++) {
                if (seen[r][c]) continue;
                loops++;
                int row = r, column = c;
                while (!seen[row][column]) {
                    seen[row][column] = true;
                    for (int q = 0; q < quarters; q++) {        // one quarter turn after the other
                        int old = row;
                        row = column;
                        column = n - 1 - old;
                    }
                }
            }
        }
        return loops;
    }

    static long power(long base, long e) {
        long result = 1;
        for (long square = base; e > 0; e >>= 1) {
            if ((e & 1) == 1) result = result * square % MOD;
            square = square * square % MOD;
        }
        return result;
    }
}
```

#### Time complexity

**O(n²)**: each of the four rounds visits every square once. For n = 10,000 that is 4 · 10^8 visits, already too much. For n = 10^9 it would be 4 · 10^18.

#### Space complexity

**O(n²)** for the marks. For n = 10^9 this is impossible as well.

#### The bridge to the next approach

> "The program walks around only to find four numbers: 16, 4, 8 and 4 for n = 4, and 9, 3, 5 and 3 for n = 3. These look like n² divided by 1, 4, 2 and 4, rounded up. If I can prove it, no walking is needed."

### Approach 3: Count the loops with a formula (recommended)

#### What I say out loud

> "Under a quarter turn, every square runs through four different places, except the middle square of an odd grid. So there are n² / 4 loops, rounded up. Under a half turn, the loops have two squares, so n² / 2, rounded up. Then the answer needs three fast powers and a division by 4."

#### Intuition

Let me number the loops, in the order in which the program finds them.

```text
quarter turn, n = 4            half turn, n = 4
 1  2  3  1                     1  2  3  4
 3  4  4  2                     5  6  7  8
 2  4  4  3                     8  7  6  5
 1  3  2  1                     4  3  2  1
4 loops with 4 squares         8 loops with 2 squares

quarter turn, n = 5            half turn, n = 5
 1  2  3  4  1                  1  2  3  4  5
 4  5  6  5  2                  6  7  8  9 10
 3  6 [7] 6  3                 11 12[13]12 11
 2  5  6  5  4                 10  9  8  7  6
 1  4  3  2  1                  5  4  3  2  1
6 loops with 4 squares         12 loops with 2 squares
and the middle square: 7       and the middle square: 13
```

Notice the brackets. For an odd n, one square is alone. So 25 squares give (25 − 1) / 4 + 1 = 7 loops.

**Rounding up.** For an even n, n² is a multiple of 4. For an odd n, n² is one more than a multiple of 4: with n = 2a + 1, it's 4a² + 4a + 1. So in both cases the number of loops is n² / 4, rounded up. In Java that's `(squares + 3) / 4`, because `/` rounds down. In the same way, the half turn has `(squares + 1) / 2` loops.

#### Algorithm

1. Compute `squares = n * n` as a `long`.
2. `none = 2^squares`, `quarter = 2^((squares + 3) / 4)`, `half = 2^((squares + 1) / 2)`, all modulo p.
3. The sum is `none + 2 * quarter + half`. The factor 2 is there because 90 and 270 degrees have the same loops.
4. Multiply by the inverse of 4.

#### Why it is correct

The average over the four turns was proved in Approach 2. What's left are the loops.

- **The half turn** moves (r, c) to (n − 1 − r, n − 1 − c). A square stays only if r = n − 1 − r and c = n − 1 − c, so if both are (n − 1) / 2. That's the middle square, and it exists only for an odd n. All other squares change places in pairs, because two half turns bring everything back.
- **The quarter turn.** After four of them, every square is back. If a square were back after one or two quarter turns, then a half turn would leave it in place. So it would be the middle square. And it can't be back after three: then four turns would lead one step further, but four turns lead back to the start. So the square would also be back after one. Therefore, all other squares are in loops of exactly four.
- **The turn by 270 degrees** is the quarter turn in the other direction. It runs through the same loops backwards.

**The 30-second version to say to the interviewer:**

> "By Burnside's lemma, the answer is the average number of grids that a turn leaves unchanged. For each turn, the squares form loops, and each loop has one colour. No turn: n squared loops. A quarter turn: loops of four, plus the middle square if n is odd. That's n squared over four, rounded up. The same for 270 degrees. A half turn: n squared over two, rounded up. So I add up two to these four exponents and divide by four, with fast powers and a modular inverse."

#### Dry run

| | Example 2, n = 2 | n = 3 | Example 1, n = 4 | n = 5 |
|---|---|---|---|---|
| `squares` | 4 | 9 | 16 | 25 |
| `(squares + 3) / 4` | 1 | 3 | 4 | 7 |
| `(squares + 1) / 2` | 2 | 5 | 8 | 13 |
| `none` | 16 | 512 | 65536 | 33554432 |
| `quarter` | 2 | 8 | 16 | 128 |
| `half` | 4 | 32 | 256 | 8192 |
| `sum` | 24 | 560 | 65824 | 33562880 |
| Output, sum / 4 | **6** | **140** | **16456** | **8390720** |

The program multiplies by 250000002, the inverse of 4. Indeed, 4 · 250000002 = 1000000008, which has the remainder 1.

#### Java code

```java title="Approach 3: count the loops with a formula (recommended)"
import java.util.Scanner;

public class Main {
    static final long MOD = 1_000_000_007;

    public static void main(String[] args) {
        long n = new Scanner(System.in).nextLong();
        long squares = n * n;                                   // at most 10^18, fits in a long
        long none = power(2, squares);                          // not turned: every square is free
        long quarter = power(2, (squares + 3) / 4);             // loops of four, and the middle square
        long half = power(2, (squares + 1) / 2);                // loops of two, and the middle square
        long sum = none + 2 * quarter + half;                   // the turns by 90 and by 270 degrees are alike
        System.out.println(sum % MOD * power(4, MOD - 2) % MOD);
    }

    /** base^e modulo MOD. */
    static long power(long base, long e) {
        long result = 1;
        for (long square = base; e > 0; e >>= 1) {
            if ((e & 1) == 1) result = result * square % MOD;
            square = square * square % MOD;
        }
        return result;
    }
}
```

#### Time complexity

**O(log n)**. Each fast power takes one round per bit of the exponent (see [[cses-exponentiation|Exponentiation]]). For n = 10^9, the three powers of 2 take 60, 58 and 59 rounds, and the inverse of 4 takes 30.

#### Space complexity

**O(1)**.

#### The bridge to the next approach

> "This is the answer. If I couldn't remember the lemma, there would be another way to the same number. I could sort the grids by their number of positions, and divide each kind by its own number."

### Alternative: Sort the grids by their number of positions

#### What I say out loud

> "Each grid has 1, 2 or 4 different positions. I count the grids of each kind and divide by 1, 2 or 4."

#### Intuition

A grid with one position looks the same after a quarter turn. There are 2^(quarter loops) of them. A grid that looks the same after a half turn has one or two positions. So the ones with exactly two are the rest of these. All other grids have four.

```text
n = 3:  all 512 grids
        |-- same after a half turn: 32
        |     |-- same after a quarter turn: 8    1 position     8 / 1 =   8
        |     '-- the others: 24                  2 positions   24 / 2 =  12
        '-- the others: 480                       4 positions  480 / 4 = 120
                                                                total    140
```

#### Algorithm

1. `one = 2^((squares + 3) / 4)`.
2. `two = 2^((squares + 1) / 2) - one`.
3. `four = 2^squares - 2^((squares + 1) / 2)`.
4. The answer is `one + two / 2 + four / 4`, with inverses instead of divisions.

#### Why it is correct

The proof of Approach 2 showed that the number of positions is 1, 2 or 4. If a quarter turn changes nothing, a half turn changes nothing either. So the first kind is contained in the grids that survive a half turn, and the subtractions are right. A group with d positions consists of d grids of the same kind. So dividing each kind by its d counts the groups.

If I put the three lines together, I get (2^s + 2 · 2^q + 2^h) / 4 again, where s is the number of squares, q the number of loops for a quarter turn, and h for a half turn. So both solutions are the same formula.

#### Dry run

| n | one | two | four | Answer |
|---|---|---|---|---|
| 1 | 2 | 0 | 0 | 2 |
| 2 | 2 | 2 | 12 | 2 + 1 + 3 = **6** |
| 3 | 8 | 24 | 480 | 8 + 12 + 120 = 140 |
| 4 | 16 | 240 | 65280 | 16 + 120 + 16320 = **16456** |

#### Java code

```java title="Alternative: sort the grids by their number of positions"
import java.util.Scanner;

public class Main {
    static final long MOD = 1_000_000_007;

    public static void main(String[] args) {
        long n = new Scanner(System.in).nextLong();
        long squares = n * n;
        long one = power(2, (squares + 3) / 4);                     // all four turns look the same
        long two = power(2, (squares + 1) / 2) - one;               // only the half turn looks the same
        long four = power(2, squares) - power(2, (squares + 1) / 2);    // all four turns differ
        long half = power(2, MOD - 2);                              // the inverse of 2
        long total = one + two * half % MOD + four * half % MOD * half % MOD;
        System.out.println(Math.floorMod(total, MOD));
    }

    static long power(long base, long e) {
        long result = 1;
        for (long square = base; e > 0; e >>= 1) {
            if ((e & 1) == 1) result = result * square % MOD;
            square = square * square % MOD;
        }
        return result;
    }
}
```

`two` and `four` are differences of remainders, so they can be negative. `Math.floorMod` gives a result from 0 to p − 1 at the end.

#### Time complexity

**O(log n)**: a few fast powers.

#### Space complexity

**O(1)**.

## 5. Comparison table

n = side of the grid. Nothing here depends on chance.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. List all grids (too slow) | O(2^(n²) · n²) | O(2^(n²) · n²) | O(1) |
| 2. Average, loops by walking (too slow) | O(n²) | O(n²) | O(n²) |
| 3. Average, loops by formula | O(log n) | O(log n) | O(1) |
| Alternative: sort by positions | O(log n) | O(log n) | O(1) |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. List all grids (too slow) | It is the definition | Ends at n = 4 or 5 | To check the formula |
| 2. Average, loops by walking (too slow) | No formula to prove | n² squares | For small n, and to find the pattern |
| 3. Average, loops by formula | Three powers and one division | The middle square needs care | The answer |
| Alternative: sort by positions | Needs no lemma | Gets harder with more kinds of moves | If you don't remember the lemma |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 3. Draw the loops for n = 3 and n = 4, and say why the middle square is special.

**Is it optimal?** For practical purposes, yes. The work is a few hundred multiplications for the largest input. The number of steps grows only with the number of digits of n.

**When another one is better in practice:** if you doubt the formula, run Approach 2 for n = 1 to 5 and compare the four loop counts. This takes two minutes and finds rounding mistakes.

**Where to stop:** here. One could compute 2^s from 2^(s/2) by squaring, but that saves nothing you could notice.

## 7. Interview script: code it and test it

### What I say while coding

> "n is a `long`, so `n * n` is computed as a `long`. The result is at most 10^18."

> "The exponents are used as they are. The fast power halves them, so 60 rounds are enough. I must not reduce them modulo 10^9 + 7."

> "`(squares + 3) / 4` rounds up. For an even n it changes nothing, for an odd n it adds the middle square."

> "The sum of the remainders is below 4 · 10^9 + 28, so I take the remainder once before I multiply by the inverse."

### Testing out loud

**The normal case, n = 4:** 65536 + 32 + 256 = 65824, divided by 4. It prints `16456`. Correct.

**n = 1:** all three exponents are 1. The sum is 2 + 4 + 2 = 8, divided by 4. It prints `2`: black or white. Correct.

**An odd n, n = 3:** the exponents are 9, 3 and 5. 512 + 16 + 32 = 560. It prints `140`. Correct.

**An even n, n = 2:** the exponents are 4, 1 and 2. 16 + 4 + 4 = 24. It prints `6`. Correct.

**n = 46341:** `squares` is 2147488281, a little above the limit of an `int`. It prints `543178516`. Correct, it agrees with my second calculation in the tests.

**The largest case, n = 10^9:** the exponents are 10^18, 2.5 · 10^17 and 5 · 10^17. It prints `179934857`, the same as the official test.

**Official tests:** the site stores all twelve CSES tests. Approach 3 and the alternative pass all of them. Approach 1 passes n = 1 to 4, and Approach 2 passes the nine tests with n up to 100. I didn't run them on the others. My own tests compute the sum modulo 4 · (10^9 + 7), where a real division by 4 is possible, and compare 200 random n.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 3 min | Turning only, the six grids for n = 2 |
| Listing | 3 min | A grid as a number, 2^(n²) |
| The average | 9 min | The table with 4, 2 and 1 positions |
| Loops | 8 min | Drawings for n = 3 and 4, the middle square |
| Code | 5 min | Three powers, the inverse |
| Test | 5 min | n = 1, 2, 3, 4 |
| Challenges and follow-ups | 10 min | Mirroring, more colours, large exponents |
| Reserve | 2 min | |

**Where the time should go:** into the drawings of the loops. The code has ten lines, and a wrong rounding is the most likely mistake.

**If you get stuck:**

1. Solve n = 2 completely by drawing. Then test every idea on it: the sum must be 24.
2. If the lemma is gone, use the alternative with 1, 2 and 4 positions.
3. If you aren't sure about the rounding, take n = 1. There's one loop for each turn, so all exponents must be 1.

## 9. Interviewer challenges

### About the counting

#### Why do 90 and 270 degrees both appear? They look like the same symmetry.

**What they are testing:** whether you understand what the average runs over.

**How to reason:** the lemma averages over the moves, not over the kinds of symmetry.

**What I say:** "A grid that survives 90 degrees also survives 270 degrees. But they are two different moves, and I divide by four moves. In the table of pairs, a grid with one position must have four pairs: with 0, 90, 180 and 270 degrees. If I leave out 270, it has only three, and the sum isn't divisible by 4 any more. For n = 2 the sum would be 22."

**Nuance:** the program then prints 500000009 for n = 2, a typical sign of a division that doesn't work out. For n = 4 the result is 16452. This looks plausible and is wrong by 4.

#### How would you handle mirroring as well?

**What they are testing:** whether you can use the method for new moves.

**How to reason:** there are four mirror lines. Count the squares that each one leaves in place.

**What I say:** "Then there are eight moves, and I divide by 8. A diagonal mirror line keeps n squares and swaps the others, so it has (n² + n) / 2 loops. There are two of these. A horizontal or vertical line keeps the middle row or column if n is odd. This gives (n² + n) / 2 loops for odd n, and n² / 2 for even n."

**Nuance:** I checked this against a list of all grids: 2, 6, 102 and 8548 for n = 1 to 4. For n = 2, mirroring makes no difference.

### About the numbers

#### May you reduce the exponent modulo 10^9 + 7?

**What they are testing:** the difference between a base and an exponent.

**How to reason:** 2^e is a product of e factors. When does it repeat?

**What I say:** "No. Powers modulo a prime p repeat with the length p − 1, by Fermat's theorem. So an exponent may be reduced modulo 10^9 + 6, but not modulo 10^9 + 7. I don't have to reduce at all, because a `long` holds 10^18, and the fast power needs only 60 rounds."

**Nuance:** with the wrong modulus, n = 10^9 gives 495762873. That is the right answer for n = 7: 10^9 is 7 less than the modulus, so its square leaves the remainder 49. Up to n = 31622, the square is smaller than the modulus, so small tests don't show the mistake.

#### Your program prints 179934857 for n = 6 and also for n = 10^9. Is that a bug?

**What they are testing:** whether you panic or reason.

**How to reason:** use the rule from the last question, with 10^9 = (10^9 + 6) − 6.

**What I say:** "It looks suspicious, but it's right. Exponents count modulo 10^9 + 6. There, 10^9 is the same as −6, and its square is the same as 36, the square of 6. So 2^(n²) has the same remainder for both. The two smaller powers agree as well: 512 and 262144 in both cases. So the sums are equal, and both numbers are in the official tests."

**Nuance:** for the quarter turn, the exponent 2.5 · 10^17 leaves the remainder 500000012 modulo 10^9 + 6, not 9. The difference is half of 10^9 + 6, and 2 to this half has the remainder 1. I computed that. For another base, this power could also be −1, and then the two results would differ.

## 10. Follow-up questions the interviewer might ask

**"What if there are c colours instead of two?"**
Replace the base 2 by c: (c^s + 2 · c^q + c^h) / 4, with the same exponents. O(log n) time, O(1) space.

**"What if the grid is a rectangle with h rows and w columns, h ≠ w?"**
Then only 0 and 180 degrees lead to a grid of the same shape. There are two moves, so the answer is (2^(hw) + 2^(hw / 2 rounded up)) / 2. O(log(hw)) time, O(1) space.

**"What if n is up to 10^18?"**
Then n² doesn't fit into a `long`. Reduce the exponents modulo p − 1 = 10^9 + 6. But divide by 4 and by 2 before reducing. For an even n, the quarter loops are (n / 2)², a product of whole numbers that can be reduced step by step. For an odd n, they are (n − 1) / 2 · (n + 1) / 2 + 1. The half turn has twice as many loops, without counting the middle square. O(log p) time, O(1) space.

**"How many different grids have exactly k black squares?"**
Now I must choose which loops are black. For a quarter turn, k = 4 · x, plus 1 if the middle square is black, and there are C(q', x) ways, where q' is the number of loops with four squares. The other turns work in the same way. Then take the average. O(n²) time for tables of factorials, so n can be some thousands.

**"What about a cube whose six faces are coloured?"**
A cube has 24 rotations. Sort them into kinds, count the loops of faces for each one, and take the average over 24. A program can do it like Approach 2, by following the faces. It's a constant number of steps.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Dividing 2^(n²) by 4.** For n = 2 that is 4 instead of 6. Symmetrical grids have fewer than four positions.
- **Leaving out the turn by 270 degrees.** n = 4 gives 16452 instead of 16456 (verified).
- **Forgetting the middle square.** With exponents that are rounded down, n = 3 gives `134` instead of 140, and n = 5 gives `8389664` instead of 8390720 (verified). All even n stay right.
- **Counting mirrored grids as equal.** For n = 3, that would give 102 instead of 140.

### Implementation mistakes

> [!MISTAKE] Reading n as an `int`
> `n * n` then overflows from n = 46341 on. The program prints `1` for n = 46341 and also for n = 10^9 (verified). All tests up to n = 46340 are right.

- **Reducing the exponent modulo 10^9 + 7.** n = 31623 gives `434433050` instead of 625311342 (verified).
- **Writing `/ 4` for remainders.** Up to n = 6, the result is right by luck. n = 7 gives `245762871` instead of 495762873 (verified).
- **Reducing n² modulo 10^9 + 6 first and dividing by 4 afterwards.** The division belongs to the exact exponent, so it must come first. Otherwise n = 31623 gives `273063380` instead of 625311342 (verified). For n = 10^9 the result is right by luck.
- **Overwriting `row` before `column` is computed in a turn.** Then the square lands in a wrong place. In Approach 2, n = 3 gives `192` instead of 140 (verified). Keep the old value.

## 12. Pattern recognition

**The pattern:** count colourings that are equal under a few moves. Take the average over the moves (Burnside's lemma), and count the loops of places for each move.

**Signals in the problem statement:**

- "Two of them are different if it's not possible to rotate one of them so that they look the same."
- A huge n, but only a constant number of moves.
- Every place has the same free choice of colours.

**Related problems in this list:**

- [[cses-counting-necklaces|Counting Necklaces]]: the lemma from zero, with n rotations of a ring.
- [[nc-rotate-image|Rotate Image]]: the same quarter turn, carried out on a matrix.
- [[cses-exponentiation|Exponentiation]]: the fast power.
- [[cses-exponentiation-ii|Exponentiation II]]: why exponents are reduced modulo p − 1.
- [[cses-binomial-coefficients|Binomial Coefficients]]: dividing modulo a prime.

**Takeaway:** follow one place through the move until it's back. The number of such loops is the number of free choices.

## 13. 60-second revision card

**Key insight:** the answer is the average number of grids that the turns by 0, 90, 180 and 270 degrees leave unchanged. A turn with L loops of squares leaves 2^L grids unchanged.

**Invariant:** every group of equal grids contributes exactly 4 pairs of a grid and a turn that doesn't change it.

**Complexity:** O(log n) time, O(1) space.

**Code skeleton:**

```java title="Counting Grids with Burnside's lemma"
import java.util.Scanner;

public class Main {
    static final long MOD = 1_000_000_007;

    public static void main(String[] args) {
        long n = new Scanner(System.in).nextLong(), squares = n * n;
        long sum = power(2, squares) + 2 * power(2, (squares + 3) / 4) + power(2, (squares + 1) / 2);
        System.out.println(sum % MOD * power(4, MOD - 2) % MOD);
    }

    static long power(long base, long e) {
        long result = 1;
        for (; e > 0; e >>= 1, base = base * base % MOD) if ((e & 1) == 1) result = result * base % MOD;
        return result;
    }
}
```

**Main traps:**

- `long` for n, because of n².
- Round the exponents up, for the middle square.
- 270 degrees counts too.
- Divide by 4 with the inverse, and never reduce exponents modulo p.

**What to say in one breath:** "Burnside with four turns: no turn leaves two to the n squared grids unchanged, each quarter turn two to the n squared over four, rounded up, and the half turn two to the n squared over two, rounded up. Add the four numbers and multiply by the inverse of four."
