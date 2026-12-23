---
problemId: cses-mex-grid-queries
title: Mex Grid Queries
source: cses
sourceUrl: https://cses.fi/problemset/task/1157
difficulty: medium
patterns: [additional, bit-manipulation, xor, divide-and-conquer]
relatedLessons: [a13-and-or-xor, a13-xor-tricks, a13-powers-of-two, a1-recursion, a1-time-complexity]
companies: []
timeToSolve: 35
---

## 1. Problem restatement

There is a very large grid. Its rows and columns are numbered from 1. Every square gets a number by one rule: take the smallest number from 0, 1, 2, 3, … that is not yet in the same row to the left, and not yet in the same column above.

You get one position: row y and column x. Print the number in this square.

"The smallest number from 0 upwards that is missing in a group" has a short name, **mex** (minimum excluded number). For example, the mex of 0, 1, 3 is 2.

**Example 1** (the CSES example)

- Input: `3 5`
- Output: `6`

This is the grid down to row 3 and column 5:

```text
           column
           1  2  3  4  5
row 1      0  1  2  3  4
row 2      1  0  3  2  5
row 3      2  3  0  1  6
```

Look at row 3, column 5. To the left are 2, 3, 0, 1. Above are 4 and 5. So 0 to 5 are all used, and the smallest missing number is 6.

**Example 2** (an extra example)

- Input: `7 4`
- Output: `5`
- Why: in row 7, the numbers to the left of column 4 are 6, 7, 4. Above, in column 4, are 3, 2, 1, 0, 7, 6. The smallest number that is in neither group is 5.

**What the problem statement guarantees**

- 1 ≤ y, x ≤ 10^9.
- The input is one line, with y (the row) first and x (the column) second.
- Time limit: 1 second (memory limit 512 MB).

## 2. Practice first: try it before reading on

If you have not solved this yet, stop here and try. You need paper. The whole difficulty is to discover something in the grid, and that works much better if you fill in some rows with your own hand.

**How to practise**

1. Set a timer for 35 minutes and talk out loud.
2. Fill a grid of 8 rows and 8 columns by the rule.
3. Write the program that fills the grid. How many squares would it fill for y = x = 10^9?
4. Look for something regular in your 8 × 8 grid. Say it in one sentence.
5. Then try to explain why it must go on like this. A pattern that you only saw is not yet a solution.

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> Draw a thick line after row 4 and after column 4 in your 8 × 8 grid. Compare the four parts. Then do the same inside one part, with lines after row 2 and column 2.

> [!HINT] Hint 2: the kind of tool you need
> The sizes 1, 2, 4, 8, … are special here. Count rows and columns from 0 instead of 1, and write the row number, the column number and the value in binary, one below the other. Compare them digit by digit.

> [!HINT] Hint 3: almost the whole plan
> With r = y − 1 and c = x − 1, a binary digit of the value is 1 exactly when r and c have different digits at this place. This is the operation XOR, in Java `r ^ c`. To prove it, show two things. First: no square to the left or above has the same XOR. Second: each smaller number v does appear to the left or above. For the second part, look at the highest binary digit where v and `r ^ c` differ.

**Check yourself before revealing the walkthrough**

- [ ] `3 5` gives 6 and `7 4` gives 5
- [ ] Every square with y = x gives 0
- [ ] I know the value in row 1 and in column 1 without any calculation
- [ ] I can say why the pattern goes on forever, not only in the part I drew
- [ ] I know the largest possible answer, and that it is larger than 10^9

## 3. Interview script: understand the problem (≈4 min)

**Me:** Each square gets the smallest number that is missing to its left and above it. So I have to fill the grid in an order in which the left and upper squares are ready, for example row by row. Is that the right picture?

**Interviewer:** Yes. The rule fixes every value.

**Me:** Let me do the first rows. Row 1 has nothing above, so it is 0, 1, 2, 3, and so on. The same holds for column 1. In row 2, the first square has a 0 above, so it's 1. The next one has a 1 to the left and a 1 above, so it's 0.

```text
row 2, column 3:   left: 1, 0      above: 2        smallest missing: 3
row 2, column 4:   left: 1, 0, 3   above: 3        smallest missing: 2
```

**Me:** Interesting, the numbers are swapped in pairs: 1 0 3 2 5 4. Only one square is asked, right? Not many squares, although the title says "queries"?

**Interviewer:** One square. But y and x can be up to 10^9.

**Me:** Then I can't fill the grid. It would have up to 10^18 squares. I can't even walk along one row in a comfortable way. So I need a way to jump to the value directly.

**Interviewer:** How would you find it?

**Me:** I'd write the slow program first. It gives me a correct grid to look at, and later I can test my idea with it.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| y, x ≤ 10^9 | Up to 10^18 squares. I need a method that doesn't depend on the number of squares, for example a few steps per binary digit. |
| y comes first, then x | Row first, column second. In this problem, mixing them up doesn't change the answer, because the rule treats rows and columns alike. |
| Time limit 1 s | No problem for a formula. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| One square per input | No preparation for many questions is needed. |
| Only squares to the left and above count | Squares to the right and below are filled later and have no influence. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| The answer fits into an `int` | I will show it: the answer is always below 2^30. |
| The grid has no end | The value of a square depends only on squares to the left and above, so the size of the grid doesn't matter. |

### Edge cases I will keep in mind

- The corner, `1 1`.
- The first row and the first column.
- A square on the diagonal, y = x.
- Row and column exchanged: `4 5` and `5 4`.
- The largest position, `1000000000 1000000000`.
- A position whose answer is larger than y and x.

## 4. Think out loud: from first idea to best solution

> "The rule tells me directly how to fill the grid. That's slow, but correct. I start with that, and make it a bit faster by remembering which numbers are used. Then I stop calculating and look at the grid. If there is a pattern of blocks, I can go to the asked square by a few jumps. And maybe the jumps turn out to be a known operation."

### Approach 1: Fill the grid and search for each value (too slow)

#### What I say out loud

> "I go row by row. For each square, I try 0, then 1, then 2, and so on. For each candidate, I look through the row to the left and the column above. The first number that I don't find is the value."

#### Intuition

This is the statement as a program. There is no idea in it yet, and that is its strength: I can trust it.

#### Algorithm

1. Create a grid with y rows and x columns.
2. For each row from 1 to y, and each column from 1 to x: start with `value = 0`.
3. While `value` is to the left in this row or above in this column, add 1.
4. Store the value. At the end, print the square (y, x).

#### Why it is correct

It is correct by the definition. When a square is filled, all squares to its left and above it are already filled, because of the order. The search starts at 0 and goes up by 1, so it stops at the smallest number that is not used.

It always stops. A square has x − 1 squares to its left and y − 1 above. They hold at most (x − 1) + (y − 1) different numbers. So among 0, 1, …, (x − 1) + (y − 1), at least one number is free.

#### Dry run

Input `3 5`. The program fills these rows:

| Row | Values |
|---|---|
| 1 | 0, 1, 2, 3, 4 |
| 2 | 1, 0, 3, 2, 5 |
| 3 | 2, 3, 0, 1, 6 |

This is the search for the last square, row 3 and column 5:

| Candidate | Where it is found | Decision |
|---|---|---|
| 0 | to the left, column 3 | used, go on |
| 1 | to the left, column 4 | used, go on |
| 2 | to the left, column 1 | used, go on |
| 3 | to the left, column 2 | used, go on |
| 4 | above, row 1 | used, go on |
| 5 | above, row 2 | used, go on |
| 6 | nowhere | the value is 6 |

For each candidate, the same six squares are read again.

#### Java code

```java title="Approach 1: fill the grid and search for each value (only for small grids)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.StringTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        StringTokenizer st = new StringTokenizer(in.readLine());
        int y = Integer.parseInt(st.nextToken());           // row
        int x = Integer.parseInt(st.nextToken());           // column
        int[][] grid = new int[y + 1][x + 1];               // rows 1..y, columns 1..x
        for (int row = 1; row <= y; row++) {
            for (int col = 1; col <= x; col++) {
                int value = 0;
                while (isTaken(grid, row, col, value)) value++;
                grid[row][col] = value;
            }
        }
        System.out.println(grid[y][x]);
    }

    /** Is this value to the left in the same row, or above in the same column? */
    static boolean isTaken(int[][] grid, int row, int col, int value) {
        for (int c = 1; c < col; c++) if (grid[row][c] == value) return true;
        for (int r = 1; r < row; r++) if (grid[r][col] == value) return true;
        return false;
    }
}
```

#### Time complexity

**O(y · x · (y + x)²)** in the worst case. There are y · x squares. Each one tries at most y + x − 1 candidates, and each candidate reads at most y + x − 2 squares.

I counted the reads. A grid of 100 × 100 needs 32,455,072 of them, and 200 × 200 needs 513,196,864. Twice the side means about 16 times the work. At a rough 10^8 simple steps per second, 200 × 200 already takes some seconds.

#### Space complexity

**O(y · x)** for the grid.

#### The bridge to the next approach

> "For one square, I search the same row and the same column again for every candidate. What I want to know is only: is this number used in this row, or in this column? I can note that down when I place a number. Then a candidate costs one look instead of a search."

### Approach 2: Remember the used numbers (too slow)

#### What I say out loud

> "For each row and each column, I keep a list of marks: number v is used, yes or no. To fill a square, I try 0, 1, 2, … and look at two marks for each candidate. When I place a number, I set both marks."

#### Intuition

It is like a list next to each row and each column on which I cross out the used numbers. I fill row by row, so I need only one list for the current row. But I need one list for each column, because I come back to every column in each row.

#### Algorithm

1. Create marks `above[column][value]`, all false. The values are smaller than y + x, as shown in Approach 1.
2. For each row, start with new marks `left[value]`, all false.
3. For each column, take the smallest value with neither mark. Set both marks.
4. The value placed last belongs to the square (y, x).

#### Why it is correct

**Invariant:** when the program comes to a square, `left` has marks for exactly the numbers to the left in this row, and `above[col]` for exactly the numbers above in this column. Both are empty at the start, and each placed number is marked once for its row and once for its column. So the loop finds the same smallest free number as Approach 1.

#### Dry run

Input `3 5`, the last row. The rows before are `0 1 2 3 4` and `1 0 3 2 5`.

| Column | Marked in the row | Marked in the column | First number without a mark |
|---|---|---|---|
| 1 | none | 0, 1 | 2 |
| 2 | 2 | 0, 1 | 3 |
| 3 | 2, 3 | 2, 3 | 0 |
| 4 | 0, 2, 3 | 2, 3 | 1 |
| 5 | 0, 1, 2, 3 | 4, 5 | 6 |

#### Java code

```java title="Approach 2: remember the used numbers (only for small grids)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.StringTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        StringTokenizer st = new StringTokenizer(in.readLine());
        int y = Integer.parseInt(st.nextToken());           // row
        int x = Integer.parseInt(st.nextToken());           // column
        System.out.println(fill(y, x));
    }

    /** Fills the grid row by row and returns the last value, the one of (y, x). */
    static int fill(int y, int x) {
        int values = x + y;                                 // every value is at most (x - 1) + (y - 1)
        boolean[][] above = new boolean[x + 1][values];     // above[col][v]: v is already in this column
        int value = 0;
        for (int row = 1; row <= y; row++) {
            boolean[] left = new boolean[values];           // left[v]: v is already in this row
            for (int col = 1; col <= x; col++) {
                value = 0;
                while (left[value] || above[col][value]) value++;
                left[value] = true;
                above[col][value] = true;
            }
        }
        return value;
    }
}
```

#### Time complexity

**O(y · x · (y + x))** in the worst case: each square tries at most y + x − 1 candidates with two looks each. For 200 × 200, the program tries 4,837,152 candidates. Approach 1 read 513,196,864 squares for the same grid.

It is much better, but the direction is wrong. Even with a single step per square, y = x = 10^9 means 10^18 squares. That is about 10^10 seconds at a rough 10^8 steps per second, more than 300 years.

#### Space complexity

**O(x · (y + x))** for the marks of the columns.

#### The bridge to the next approach

> "No way of filling the grid can work, however fast it is. So I use the program for something else: I print a part of the grid and look at it."

```text
   0  1 | 2  3 || 4  5 | 6  7
   1  0 | 3  2 || 5  4 | 7  6
   -----+------++------+-----
   2  3 | 0  1 || 6  7 | 4  5
   3  2 | 1  0 || 7  6 | 5  4
   ============++============
   4  5 | 6  7 || 0  1 | 2  3
   5  4 | 7  6 || 1  0 | 3  2
   -----+------++------+-----
   6  7 | 4  5 || 2  3 | 0  1
   7  6 | 5  4 || 3  2 | 1  0
```

> "The lower right quarter is equal to the upper left one. The other two quarters are equal to each other, and they are the upper left quarter plus 4. The same thing happens inside each quarter, with plus 2, and again with plus 1. If this is always true, I don't have to fill anything. I only have to ask in which quarter my square lies."

### Approach 3: Go down through the quarters

#### What I say out loud

> "I count rows and columns from 0 now. I take a square block whose side is a power of two and which contains my position. I cut it into four quarters. In the upper left and in the lower right quarter, the value is the same as in the upper left one. In the other two, I add half of the side. Then I continue in the quarter, until only one square is left. This square has the value 0."

#### Intuition

Let A be the block of the first s rows and s columns, where s is a power of two. Then the block of double size looks like this:

```text
                 columns 0 .. s-1     columns s .. 2s-1
rows 0 .. s-1          A                   A + s
rows s .. 2s-1       A + s                   A
```

"A + s" means: the same block, with s added to each number. Notice that only one question matters: is the position in the same half for rows and columns, or in different halves? Only in the second case something is added.

This is the way for Example 2, which is r = 6 and c = 3 when counted from 0:

```mermaid title="From the block of side 8 down to one square, for r = 6 and c = 3"
flowchart TD
    A["side 8: r = 6, c = 3"] -->|"lower left: add 4"| B["side 4: r = 2, c = 3"]
    B -->|"lower right: add 0"| C["side 2: r = 0, c = 1"]
    C -->|"upper right: add 1"| D["side 1: value 0"]
    D --> E["result: 0 + 1 + 0 + 4 = 5"]
```

Notice how r and c get smaller. If a position is in the lower or right half, half of the side is subtracted, so that the quarter again starts at 0.

#### Algorithm

1. Set r = y − 1 and c = x − 1. Start with the side 2^30, because this is more than 10^9.
2. If the side is 1, the value is 0.
3. Otherwise let `half` be half of the side. Check whether r is in the lower half, and whether c is in the right half.
4. Subtract `half` from r if it is in the lower half, and from c if it is in the right half. Find the value in the quarter with side `half`.
5. If exactly one of the two answers in step 3 was yes, add `half`. Return the result.

#### Why it is correct

I have to show that the picture with the four quarters is true for every power of two. I prove two statements together:

1. In the block of the first s rows and columns, each row and each column contains every number from 0 to s − 1 exactly once.
2. The block with side 2s has the four quarters A, A + s, A + s, A.

For s = 1, the block is the single number 0, and statement 1 is true. Now let statement 1 be true for s. I look at the three new quarters:

- **Upper right.** To the left of this quarter, each row of A contains all the numbers 0 to s − 1. So these numbers are used, and each value here is at least s. The numbers from s upwards can only come from squares inside this quarter, because there is nothing above it. So the quarter is filled by the same rule as A, except that the counting starts at s instead of 0. This gives A + s.
- **Lower left.** The same argument with rows and columns exchanged. This gives A + s too.
- **Lower right.** To the left is the quarter A + s, and above is the quarter A + s. They contain only numbers from s to 2s − 1. So none of the numbers 0 to s − 1 is used from outside. Inside, the rule works as in A, and it never needs a number above s − 1. This gives A.

Now each row of the large block consists of a row of A and a row of A + s. Together they contain every number from 0 to 2s − 1 exactly once. The same is true for the columns. So statement 1 holds for 2s, and I can repeat the step for the next power of two.

This way of proving is called **induction**: true for the first size, and true for the next size whenever it is true for the current one.

The program follows statement 2 at each level, so its result is right.

#### Dry run

Input `7 4`, so r = 6 and c = 3. For the sides from 2^30 down to 16, the position is always in the upper left quarter and nothing is added. The interesting part:

| Side | r, c | Lower half? | Right half? | Added | Result of this level |
|---|---|---|---|---|---|
| 8 | 6, 3 | yes | no | 4 | 1 + 4 = 5 |
| 4 | 2, 3 | yes | yes | 0 | 1 |
| 2 | 0, 1 | no | yes | 1 | 0 + 1 = 1 |
| 1 | 0, 0 | | | | 0 |

Read the last column from the bottom to the top, because each call waits for the result of the next smaller block. For the input `3 5`, the program adds 4 at side 8 and 2 at side 4, which gives 6.

#### Java code

```java title="Approach 3: go down through the quarters"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.StringTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        StringTokenizer st = new StringTokenizer(in.readLine());
        int y = Integer.parseInt(st.nextToken());           // row
        int x = Integer.parseInt(st.nextToken());           // column
        System.out.println(value(y - 1, x - 1, 1 << 30));   // 2^30 is more than 10^9
    }

    /** The value at row r, column c (both from 0) in a square with this side length, a power of two. */
    static int value(int r, int c, int side) {
        if (side == 1) return 0;                            // one cell, and it holds 0
        int half = side / 2;
        boolean lower = r >= half, right = c >= half;
        int inside = value(lower ? r - half : r, right ? c - half : c, half);
        return lower == right ? inside : inside + half;
    }
}
```

If you are new to methods that call themselves, read [[a1-recursion|the lesson about recursion]] first.

#### Time complexity

**O(log M)** in the worst case, where M is the side of the first block. Each call halves the side and does a constant number of steps. From 2^30 down to 1 that is 31 calls, for every input.

#### Space complexity

**O(log M)** for the calls that wait for each other: 31 at the deepest point. A loop would need O(1).

#### The bridge to the next approach

> "At each level, I ask whether r is at least half of the side. For powers of two, this is the question whether one binary digit of r is 1. I ask the same about c. And I add exactly when the two digits differ. 'Digit by digit, 1 if different' is an operation that every processor has."

### Approach 4: XOR of row and column (recommended)

#### What I say out loud

> "With r = y − 1 and c = x − 1, the value is r XOR c. I print this one expression. The code is one line, so most of my work is the proof."

#### Intuition

**XOR** compares two numbers in binary, digit by digit. A digit of the result is 1 if the two digits are different, and 0 if they are equal. In Java it is written `^`. The lesson [[a13-and-or-xor|AND, OR and XOR]] explains it from the beginning.

```text
Example 1: y = 3, x = 5            Example 2: y = 7, x = 4

place value    4  2  1             place value    4  2  1
r = 2          0  1  0             r = 6          1  1  0
c = 4          1  0  0             c = 3          0  1  1
               -------                            -------
r XOR c        1  1  0  = 6        r XOR c        1  0  1  = 5
```

Compare the right side with the diagram in Approach 3. The place 4 is the level with side 8: r is in the lower half (digit 1), c is in the left half (digit 0), so 4 is added. At place 2, both digits are 1, and nothing is added. Each column of this drawing is one level of the quarters.

#### Algorithm

1. Read y and x.
2. Print `(y - 1) ^ (x - 1)`.

#### Why it is correct

Approach 3 already proves it, if you see each level as one binary digit. But there is also a direct proof from the rule. It is worth knowing, because it doesn't need the picture.

I assume that all squares to the left and above already have the value "row XOR column". I must show that the smallest missing number at (r, c) is t = r XOR c. This needs two parts.

**Part 1: t is not used.** A square to the left has the same row r and another column c'. If r XOR c' were equal to r XOR c, then c' would be equal to c, because r XOR (r XOR c) gives c back. So it is a different number. For a square above, the same argument works with the rows.

**Part 2: each number v smaller than t is used.** Look at the highest place where v and t have different digits. Since v is smaller, v has a 0 there, and t has a 1. The digit of t is 1, so exactly one of r and c has a 1 at this place.

- Say it is c. Then take the column c' = r XOR v. This square holds r XOR c' = v. Is it to the left? At all higher places, v and t agree, so c' and c agree. At the place itself, c has a 1 and c' has a 0. So c' is smaller than c, and the square is to the left.
- If it is r, take the row r' = v XOR c. In the same way, r' is smaller than r. The square is above and holds v.

So t is free, and everything below t is used. The mex is t. The first square has nothing to the left or above, and its value is 0 = 0 XOR 0. From there, the argument goes on square by square.

Here is part 2 for a real number. In Example 2, r = 6, c = 3 and t = 5. Where is v = 2?

```text
t = 5        1  0  1
v = 2        0  1  0      highest difference: place 4
r = 6        1  1  0      r has the 1 at place 4, so change the row
r' = v XOR c = 010 XOR 011 = 001 = 1

row 1 is above row 6, and 1 XOR 3 = 2 = v
```

**The 30-second version to say to the interviewer:**

> "Counted from 0, the value is row XOR column. In the same row, another column gives another XOR, so the value itself is not used yet. For a smaller number v, look at the highest binary digit where it differs from the value. There the value has a 1, so either the row or the column has a 1. If I change that one so that the XOR becomes v, it gets smaller. So v stands to the left or above. Therefore the value is the smallest missing number."

#### Dry run

| Input | r | c | r in binary | c in binary | Places that differ | Output |
|---|---|---|---|---|---|---|
| `3 5` | 2 | 4 | 010 | 100 | 4 and 2 | 6 |
| `7 4` | 6 | 3 | 110 | 011 | 4 and 1 | 5 |

There is only one step, so I have shown two inputs.

#### Java code

```java title="Approach 4: XOR of row and column (recommended)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.StringTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        StringTokenizer st = new StringTokenizer(in.readLine());
        int y = Integer.parseInt(st.nextToken());           // row
        int x = Integer.parseInt(st.nextToken());           // column
        System.out.println((y - 1) ^ (x - 1));              // count from 0, then XOR
    }
}
```

The brackets are not needed by the rules of Java, because minus is evaluated before `^`. I write them anyway, since many readers don't know this order.

#### Time complexity

**O(1)**: two subtractions and one XOR. If you count single binary digits, it is one step for each of the 30 digits, but the processor does them all at once.

#### Space complexity

**O(1)**: two numbers.

## 5. Comparison table

y and x are the row and the column from the input, and M = 2^30 is the side of the first block in Approach 3. No approach depends on chance.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Search for each value | O(y · x · (y + x)²) | O(y · x · (y + x)²) | O(y · x) |
| 2. Remember the used numbers | O(y · x · (y + x)) | O(y · x · (y + x)) | O(x · (y + x)) |
| 3. Quarters | O(log M) | O(log M) | O(log M) for the calls |
| 4. XOR | O(1) | O(1) | O(1) |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Search for each value | Follows the statement word by word | Slow from a side of about 200 on | To get a grid that you can trust |
| 2. Remember the used numbers | Still follows the rule, much faster | Cannot reach large positions | To print a larger part, or to test a guess |
| 3. Quarters | You can find it by looking; easy to prove | More code than needed | If you see the blocks but not the XOR |
| 4. XOR | One line, no size problem | You need the proof to trust it | The answer in an interview |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 4, together with the way to it. If you only write down `^`, it looks as if you had learned it by heart. Show the small grid, the quarters, and then the proof.

**Is it optimal?** Yes. The program must read two numbers, and it does a constant number of steps with them.

**When another one is better in practice:** for the value itself, never. But the slow program stays useful. If the rule of the grid is changed a little, you don't know whether the formula survives. Then you fill a small grid and compare.

**Where to stop:** after the proof. There is nothing left to optimize in the code. Use the remaining time for the follow-ups, where the rule changes.

## 7. Interview script: code it and test it

### What I say while coding

> "Two numbers, row first. I subtract 1 from both, because the pattern starts at 0. With counting from 1 it is not visible."

> "Both numbers are below 2^30. An XOR of two numbers never has a digit at a place where both have none. So the result is also below 2^30, and `int` is enough."

> "I print the XOR. That's the program. I'd like to test it against the slow version for all squares up to 130 × 130. If I had a mistake in the pattern, it would show up there."

### Testing out loud

**A normal case, `7 4`:** r = 6 is 110, c = 3 is 011. The digits differ at the places 4 and 1. It prints `5`. That's what I found by hand from the row and the column. Correct.

**The corner, `1 1`:** 0 XOR 0. It prints `0`. Nothing is to the left or above. Correct.

**The first row, `1 7`, and the first column, `7 1`:** 0 XOR 6 and 6 XOR 0. Both print `6`. The first row is 0, 1, 2, …, so column 7 holds 6. Correct.

**The diagonal, `6 6`:** 5 XOR 5. It prints `0`. A number XOR itself is always 0. Correct.

**Row and column exchanged, `4 5` and `5 4`:** 3 XOR 4 and 4 XOR 3, that is 011 and 100. Both print `7`. All three digits differ. Correct.

**The largest position, `1000000000 1000000000`:** it is on the diagonal and prints `0`. This is one of the official tests. Correct.

**An answer larger than y and x, `1000000000 73741825`:** r = 999,999,999 and c = 73,741,824. These two have no common 1 in binary, and together they fill all 30 places. It prints `1073741823`, which is 2^30 − 1. This is the largest answer that is possible, and it fits into an `int`. Correct.

**Official tests:** this site stores 12 CSES tests. Nine of them are the squares up to 3 × 3, and all four programs pass these. The other three have large positions, and Approaches 3 and 4 pass them. Approaches 1 and 2 cannot run them. I also compared Approaches 3 and 4 with a filled grid of 130 × 130 squares, and Approaches 1 and 2 with the smaller squares of it.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 4 min | Meaning of the rule, one square, the limit 10^9 |
| Slow program | 5 min | Say it, give its cost, explain why no filling can work |
| Small grid on paper | 9 min | 8 × 8, the four quarters |
| From quarters to XOR | 7 min | Count from 0, binary digits |
| Proof | 9 min | Not used, and everything smaller is used |
| Code and tests | 4 min | One line, corner, diagonal, largest answer |
| Follow-ups | 6 min | Three dimensions, sum, limited view |
| Reserve | 1 min | |

**Where the time should go:** into the grid on paper and the proof. The code takes one minute.

**If you get stuck:**

1. If you see no pattern, make the grid larger. With 4 × 4 you see little, with 8 × 8 a lot.
2. If you see the quarters but not the XOR, write Approach 3. It is fast enough for every input. Say that you suspect a shorter form.
3. If the proof doesn't come, say what must be shown: "the value is not used" and "each smaller number is used". Naming the two parts is already half of it.

## 9. Interviewer challenges

### About the pattern

#### You saw the pattern in an 8 × 8 grid. Why should it hold at 10^9?

**What they are testing:** whether you know the difference between an observation and a proof.

**How to reason:** a pattern can break outside of the part you have seen. You need an argument that goes from one size to the next, or from one square to the next.

**What I say:** "The small grid only gave me the guess. The proof doesn't use the size at all. If all squares to the left and above have the value row XOR column, then this square has it too, because its XOR is not used and every smaller number is used. The first square is 0, and from there it goes on square by square."

**Nuance:** in the official example `3 5`, wrong formulas work too. The sum r + c gives 6 as well, and so does r OR c. Only a second example shows the difference: for `7 4`, the sum gives 9 and OR gives 7, but the value is 5 (verified).

#### In your proof, why is the changed column smaller?

**What they are testing:** whether you understand the central step, or only repeat it.

**How to reason:** two binary numbers are compared at the highest place where they differ.

**What I say:** "The new column is r XOR v, the old one is r XOR t. They differ at exactly the places where v and t differ. The highest of these places decides which column is smaller. There, the old column has a 1. I chose the column and not the row for this reason. So the new one has a 0 there, and it is smaller."

**Nuance:** at lower places, the new column may have a 1 where the old one has a 0. That does no harm, because all lower places together are worth less than the highest one.

### About the code

#### Can the result be larger than 10^9? Is int safe?

**What they are testing:** whether you check the size of a result, instead of assuming it is as small as the input.

**How to reason:** how many binary digits do the inputs have?

**What I say:** "10^9 is smaller than 2^30 = 1,073,741,824. So both numbers use only the 30 lowest places, and the XOR does too. The result is at most 2^30 − 1. That is more than 10^9, but less than the limit of `int`, which is 2^31 − 1. For row 1,000,000,000 and column 73,741,825, this largest value really appears."

**Nuance:** an array of size 10^9 + 1 indexed by the value would be too small. The input limit is not a limit for the output.

#### Do you know this from somewhere else?

**What they are testing:** whether you can connect ideas. It's not a trick question.

**How to reason:** "left or above" means: make one of two numbers smaller. That is a move in a game.

**What I say:** "It's the game Nim with two piles. A position is (r, c), the sizes of the piles. A move takes any amount from one pile. That is a step to the left or upwards in the grid. In game theory, a position gets the mex of the values that can be reached in one move. That's exactly our rule. The known result is that Nim positions have the XOR of the pile sizes as their value. The 0 on the diagonal means that the player to move loses with two equal piles."

**Nuance:** this number is called the **Grundy value** of a position. [[cses-nim-game-i|Nim Game I]] is about it. You don't need the theory for this problem, the proof above is complete.

## 10. Follow-up questions the interviewer might ask

**"There are q questions instead of one."**
Each question is one XOR. O(q) time and O(1) space besides the output. No preparation is needed.

**"In which column of row y does the number v appear?"**
Counted from 0, the column is r XOR v, because r XOR (r XOR v) = v. So each number appears exactly once in each row of the endless grid. O(1) time and space.

**"What is the sum of all values in the first y rows and x columns?"**
Handle each binary place alone. Count how many of the row numbers 0 to y − 1 have a 1 there, and how many of the column numbers. A square adds this place value if the two digits differ. So the number of such squares is (ones in rows · zeros in columns) + (zeros in rows · ones in columns). That is O(log(max(y, x))) time and O(1) space. For y = x = 10^9, the sum is about 5.3 · 10^26. This is too large for `long`, so use `BigInteger` or ask for a modulus.

**"The grid has three directions, and a value looks back along all three."**
The value is a XOR b XOR c. The proof is the same: at the highest differing place, the total has a 1, so at least one of the three numbers has a 1 there and can be made smaller. I checked it for a cube of side 9 with a small program. O(1).

**"Each square only looks at the K nearest squares to the left and above."**
Then the pattern repeats: the value is (r mod (K + 1)) XOR (c mod (K + 1)). In the game, this means that you can take at most K from a pile. I compared it with a filled 20 × 20 grid for K from 1 to 6. O(1).

**"The diagonal to the upper left counts too."**
Then the XOR is wrong. The grid starts with the rows `0 1 2 3 4`, `1 2 0 4 5`, `2 0 1 5 3`. I know no short formula for its values. For small sizes, fill the grid. O(y · x · (y + x)) time with marks for rows, columns and diagonals.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Trying to make the filling faster.** 10^18 squares are too many for any method that touches each of them. The way out is to find a structure, not a better array.
- **Testing a guess only with the official example.** For `3 5`, the sum, OR and XOR all give 6. Always use an example in which both numbers have a common 1 in binary.
- **Stopping at the pattern.** "I saw it in the grid" is a guess. In the follow-up with the diagonal, a similar grid has no such simple rule.
- **Believing the answer is at most 10^9.** It can be up to 2^30 − 1.

### Implementation mistakes

> [!MISTAKE] Forgetting to count from 0
> `y ^ x` without the two subtractions gives 6 for Example 1, which is right by luck. For Example 2, it gives 3 instead of 5 (verified).

- **Subtracting 1 from only one number.** `y ^ x - 1` subtracts only from x. Example 1 gives 7, and Example 2 gives 4 (verified).
- **Writing `r ^ c` for "r to the power of c".** In Java, `^` is XOR. For this problem that's what you want, but know the difference when you explain it.
- **A first block that is too small in Approach 3.** With 2^29 instead of 2^30, the position `1000000000 1` gives 536870911 instead of 999999999 (verified). The block must contain the position.
- **Adding half of the side for the lower right quarter as well.** Then the result is r OR c. Example 1 is still right, but Example 2 gives 7 (verified).
- **In Approach 2: marks that are too short.** Values can be as large as y + x − 2 as far as we know before the proof. So each list of marks needs y + x − 1 places.

## 12. Pattern recognition

**The pattern:** a rule defines a huge table step by step, and only one entry is asked. Produce a small table with a slow program, find the structure, and prove it by induction. If blocks of size 1, 2, 4, 8 appear, look at the binary digits.

**Signals in the problem statement:**

- The limits are so large that you can't even touch each square.
- One simple rule, and no other input that could make it irregular.
- "The smallest number that does not appear", the mex. Together with "make one of two numbers smaller", this often leads to XOR.
- Powers of two in the small table.

**Related problems in this list:**

- [[cses-mex-grid-construction|Mex Grid Construction]]: the same rule for a small grid that you print completely. There, Approach 2 is enough.
- [[cses-nim-game-i|Nim Game I]]: the game behind this grid.
- [[cses-stick-game|Stick Game]]: decide from smaller positions whether a position wins; the pattern there comes from a list of allowed moves.
- [[cses-gray-code|Gray Code]]: another list with a structure of doubled blocks, and a short form with XOR.
- [[cses-sliding-window-mex|Sliding Window Mex]]: the mex as a data structure problem, with no formula behind it.

**Takeaway:** if the input is too large to simulate, simulate a small one and read it. The formula is the easy part. The proof is what makes it a solution.

## 13. 60-second revision card

**Key insight:** counted from 0, the value at (r, c) is r XOR c.

**Invariant:** all squares to the left and above hold row XOR column. Then the XOR of this square is not used, and each smaller number is used.

**Complexity:** O(1) time, O(1) space.

**Code skeleton:**

```java title="Mex Grid Queries as one XOR"
import java.util.Scanner;

public class Main {
    public static void main(String[] args) {
        Scanner in = new Scanner(System.in);                // two numbers only, so Scanner is fine here
        int row = in.nextInt() - 1, column = in.nextInt() - 1;
        System.out.println(row ^ column);
    }
}
```

**Main traps:**

- Subtract 1 from both numbers.
- Don't trust Example 1 alone: sum and OR give 6 as well.
- The answer can be larger than 10^9, but it stays below 2^30.
- Have the two parts of the proof ready.

**What to say in one breath:** "The grid has up to 10^18 squares, so I can't fill it. In a small grid I see four quarters: equal ones on the diagonal, and plus half of the side in the other two. That is a comparison of binary digits, so the value is (y − 1) XOR (x − 1). It isn't used yet, because another column gives another XOR. And each smaller number is used, because at the highest differing digit the row or the column has a 1, and I can make that one smaller."
