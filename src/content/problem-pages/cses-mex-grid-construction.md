---
problemId: cses-mex-grid-construction
title: Mex Grid Construction
source: cses
sourceUrl: https://cses.fi/problemset/task/3419
difficulty: easy
patterns: [introductory, constructive-algorithms, xor, mex]
relatedLessons: [a13-xor-tricks, a13-and-or-xor, a2-matrix, a2-frequency-counting, a1-time-complexity]
companies: []
timeToSolve: 25
---

## 1. Problem restatement

Fill an n × n grid with numbers from 0 on. Each square gets the smallest number that appears neither to its left in the same row nor above it in the same column. Print the grid, row by row.

**Example 1** (the CSES example)

```text
Input     Output
5         0 1 2 3 4
          1 0 3 2 5
          2 3 0 1 6
          3 2 1 0 7
          4 5 6 7 0
```

Look at the last number of the second row. To its left are 1, 0, 3, 2, and above it is 4. The smallest number that is missing is 5.

**Example 2** (an extra example)

- Input: `3`
- Output: the rows `0 1 2`, `1 0 3`, `2 3 0`
- Why: the square in row 2, column 3 sees 1 and 0 on the left and 2 above. So it gets 3.

**What the problem statement guarantees**

- 1 ≤ n ≤ 100.
- There is exactly one right grid, because each square is determined by earlier ones.
- Time limit: 1 second (memory limit 512 MB).

## 2. Practice first: try it before reading on

If you have not solved this yet, stop here and try. A direct solution is short. After that, there is a surprise in the numbers.

**How to practise**

1. Set a timer for 25 minutes and talk out loud.
2. Fill the grid for n = 4 by hand.
3. Write the direct program and test it with n = 5.
4. Count its steps for n = 100.
5. Print the grid for n = 8 and look for blocks that repeat. Can you find the number of a square without looking at other squares?

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> In which order must you fill the squares, so that everything to the left and above is known? How can you find the smallest missing number without comparing each candidate with each number?

> [!HINT] Hint 2: the kind of tool you need
> For one square, mark the numbers that you see in a small array of booleans. That is fast enough. For the shortcut, number the rows and columns from 0, and write these numbers in binary. Compare them with the number in the square.

> [!HINT] Hint 3: almost the whole plan
> With rows and columns counted from 0, the square (r, c) holds the XOR of r and c: the bits in which the two numbers differ. To prove it, show two things. This number appears neither to the left nor above. And every smaller number does appear there.

**Check yourself before revealing the walkthrough**

- [ ] n = 5 gives the grid of the example
- [ ] n = 1 gives a single 0
- [ ] I know the largest number for n = 5, and why it isn't 4
- [ ] I can say what my program costs for n = 100
- [ ] I can explain why a pattern that I found is always right

## 3. Interview script: understand the problem (≈3 min)

**Me:** "Smallest nonnegative integer that doesn't appear" – so 0 is allowed, and it's the first candidate?

**Interviewer:** Yes. This number is often called the **mex**, for "minimum excluded".

**Me:** And only the squares to the left and above count, not those to the right or below?

**Interviewer:** Right.

**Me:** Then I can fill the grid row by row, from left to right. When I come to a square, everything it needs is known. Let me fill the third row for n = 5 by hand.

```text
rows so far      0 1 2 3 4
                 1 0 3 2 5
column 1         above: 0 1                          -> 2
column 2         left: 2         above: 1 0          -> 3
column 3         left: 2 3       above: 2 3          -> 0
column 4         left: 2 3 0     above: 3 2          -> 1
column 5         left: 2 3 0 1   above: 4 5          -> 6
```

**Me:** The last one is 6, although n is only 5. So the numbers can be larger than n. How large?

**Interviewer:** You tell me.

**Me:** A square in row r and column c, counted from 0, sees r + c numbers. Even if they are all different, one of the numbers 0 to r + c is missing. So the mex is at most r + c, and that is at most 198 for n = 100.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| n ≤ 100 | There are 10,000 squares. I can afford a few thousand steps for each one. |
| Print the grid according to the example | Numbers with a blank between them, one row per line. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| 0 is the smallest candidate | The first square holds 0. |
| Only left and above count | I can fill the grid row by row. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| Counting rows and columns from 0 is fine inside the program | The output has no row numbers. It makes the pattern visible. |
| A blank at the end of a line is fine | CSES compares the numbers, not the blanks. |

### Edge cases I will keep in mind

- n = 1.
- n = 2, the smallest grid with a repeated number.
- n = 5, where numbers above n appear.
- n = 8, a power of two.
- n = 100, the largest grid.

## 4. Think out loud: from first idea to best solution

> "The definition is already an algorithm. I write it down, and then I remove repeated work: first the repeated comparisons, then the repeated walks along the row and the column. And then I look at the grid itself, because it's very regular."

In this section, r and c count from 0.

### Approach 1: Test each candidate

#### What I say out loud

> "For each square, I start with 0. I look through the row to the left and the column above. If I find the number, I try the next one."

#### Intuition

This is the definition, word for word.

#### Algorithm

1. Go through the squares row by row, from left to right.
2. Start with v = 0. While v appears to the left or above, add 1 to v.
3. Store v and print it.

#### Why it is correct

The loop tests 0, 1, 2, … in this order and stops at the first number that doesn't appear. That is the mex. It ends, because at most r + c numbers appear.

#### Dry run

n = 5, the square with r = 2 and c = 4. The left part is `2 3 0 1`, and above are `4 5`.

| `v` | Compared with | Result |
|---|---|---|
| 0 | 2, 3, 0 | found on the left |
| 1 | 2, 3, 0, 1 | found on the left |
| 2 | 2 | found on the left |
| 3 | 2, 3 | found on the left |
| 4 | 2, 3, 0, 1, then 4 | found above |
| 5 | 2, 3, 0, 1, then 4, 5 | found above |
| 6 | 2, 3, 0, 1, then 4, 5 | not found: the square gets **6** |

The numbers 2 and 3 were read again and again.

#### Java code

```java title="Approach 1: test each candidate"
import java.util.Scanner;

public class Main {
    public static void main(String[] args) {
        int n = new Scanner(System.in).nextInt();
        int[][] grid = new int[n][n];
        StringBuilder out = new StringBuilder();
        for (int r = 0; r < n; r++) {
            for (int c = 0; c < n; c++) {
                int v = 0;
                while (appears(grid, r, c, v)) v++;
                grid[r][c] = v;
                out.append(v).append(' ');
            }
            out.append('\n');
        }
        System.out.print(out);
    }

    /** Is v to the left of square (r, c) or above it? */
    static boolean appears(int[][] grid, int r, int c, int v) {
        for (int j = 0; j < c; j++) if (grid[r][j] == v) return true;
        for (int i = 0; i < r; i++) if (grid[i][c] == v) return true;
        return false;
    }
}
```

`Scanner` is fine here, because the input is one number. The output goes into one `StringBuilder`.

#### Time complexity

**O(n⁴)** as an upper bound. There are n² squares, up to r + c + 1 candidates per square, and up to r + c comparisons per candidate. For n = 100, I counted 32,455,072 comparisons. At a rough 10^8 simple steps per second, it passes.

#### Space complexity

**O(n²)** for the grid.

#### The bridge to the next approach

> "For every candidate, I read the same row and column again. One look at each neighbour should be enough. If I tick off the numbers that I see, the mex is the first number without a tick."

### Approach 2: Mark the numbers that are seen

#### What I say out loud

> "For each square I take a fresh array of booleans. I mark all numbers on the left and above. Then I walk from 0 to the first number that isn't marked."

#### Intuition

The marks answer "does v appear?" in one step.

```text
square r = 2, c = 4      left: 2 3 0 1      above: 4 5

number    0   1   2   3   4   5   6
seen      x   x   x   x   x   x   .
                                  ^  the first free number
```

Notice that the array needs only r + c + 1 places. The square sees r + c numbers, so at least one of the numbers 0 to r + c is free.

#### Algorithm

1. For each square, create `seen` with r + c + 1 places.
2. Mark each number on the left and each number above.
3. Take the first place that isn't marked.

#### Why it is correct

`seen[v]` is true exactly if v appears on the left or above. So the first false place is the mex. No index is too large: a neighbour on the left holds at most r + (c − 1), and a neighbour above at most (r − 1) + c. Both are below r + c + 1.

#### Dry run

n = 5, the row r = 2.

| c | Marked numbers | First free number |
|---|---|---|
| 0 | 0, 1 | **2** |
| 1 | 0, 1, 2 | **3** |
| 2 | 2, 3 | **0** |
| 3 | 0, 2, 3 | **1** |
| 4 | 0, 1, 2, 3, 4, 5 | **6** |

#### Java code

```java title="Approach 2: mark the numbers that are seen"
import java.util.Scanner;

public class Main {
    public static void main(String[] args) {
        int n = new Scanner(System.in).nextInt();
        int[][] grid = new int[n][n];
        StringBuilder out = new StringBuilder();
        for (int r = 0; r < n; r++) {
            for (int c = 0; c < n; c++) {
                boolean[] seen = new boolean[r + c + 1];    // at most r + c numbers are seen
                for (int j = 0; j < c; j++) seen[grid[r][j]] = true;
                for (int i = 0; i < r; i++) seen[grid[i][c]] = true;
                int v = 0;
                while (seen[v]) v++;
                grid[r][c] = v;
                out.append(v).append(' ');
            }
            out.append('\n');
        }
        System.out.print(out);
    }
}
```

#### Time complexity

**O(n³).** Each square costs r + c steps for the marks and at most r + c more for the walk. For n = 100, I counted 1,587,144 steps, about 20 times fewer than before.

#### Space complexity

**O(n²)** for the grid, and O(n) for the marks.

#### The bridge to the next approach

> "The square to the right sees almost the same row. Only one number is new. The square below sees almost the same column. So I shouldn't collect the marks again for each square. I can keep one set for the row and one set for each column."

### Approach 3: Keep the marks for the row and each column

#### What I say out loud

> "I keep a set for the current row and one set per column. Each new number is added to both. For a square, I need the first number that is in neither of the two sets."

#### Intuition

A `BitSet` is an array of bits that Java packs into `long` values, 64 per value. The call `nextClearBit(i)` returns the first number from i on that is not in the set.

```text
row r = 2, before c = 4        numbers   0 1 2 3 4 5 6 7
left (this row)                          1 1 1 1 . . . .
above[4] (this column)                   . . . . 1 1 . .
                                                     ^  free in both
```

#### Algorithm

1. Create an empty set `above[c]` for each column.
2. For each row, start with an empty set `left`.
3. For each square, take the first number that isn't in `left`. While it is in `above[c]`, take the next number that isn't in `left`.
4. Add the number to both sets.

#### Why it is correct

`left` holds exactly the numbers to the left, since it is new for each row and gets each printed number. `above[c]` holds exactly the numbers above, because it is never emptied. The loop goes through the numbers that are not in `left`, in rising order, and stops at the first one that is not in `above[c]` either.

#### Dry run

n = 5, the row r = 2.

| c | `left` | `above[c]` | Candidates | Number |
|---|---|---|---|---|
| 0 | {} | {0, 1} | 0, 1, 2 | **2** |
| 1 | {2} | {0, 1} | 0, 1, 3 | **3** |
| 2 | {2, 3} | {2, 3} | 0 | **0** |
| 3 | {0, 2, 3} | {2, 3} | 1 | **1** |
| 4 | {0, 1, 2, 3} | {4, 5} | 4, 5, 6 | **6** |

The candidate 2 is skipped for c = 1, because it's in `left`.

#### Java code

```java title="Approach 3: keep the marks for the row and each column"
import java.util.BitSet;
import java.util.Scanner;

public class Main {
    public static void main(String[] args) {
        int n = new Scanner(System.in).nextInt();
        BitSet[] above = new BitSet[n];                     // above[c] = the numbers so far in column c
        for (int c = 0; c < n; c++) above[c] = new BitSet();
        StringBuilder out = new StringBuilder();
        for (int r = 0; r < n; r++) {
            BitSet left = new BitSet();                     // the numbers so far in this row
            for (int c = 0; c < n; c++) {
                int v = left.nextClearBit(0);
                while (above[c].get(v)) v = left.nextClearBit(v + 1);
                left.set(v);
                above[c].set(v);
                out.append(v).append(' ');
            }
            out.append('\n');
        }
        System.out.print(out);
    }
}
```

#### Time complexity

**O(n³)** in the worst case, because a square may try up to r + 1 candidates. For n = 100 I counted 298,572 rejected candidates in all 10,000 squares, so about 30 per square. That is much less than the 1.6 million steps before.

#### Space complexity

**O(n²)** bits for the column sets. The grid itself isn't stored any more.

#### The bridge to the next approach

> "This is faster than needed. But look at the grid for n = 8."

```text
         0  1  2  3 | 4  5  6  7
         1  0  3  2 | 5  4  7  6
         2  3  0  1 | 6  7  4  5
         3  2  1  0 | 7  6  5  4
         -----------+-----------
         4  5  6  7 | 0  1  2  3
         5  4  7  6 | 1  0  3  2
         6  7  4  5 | 2  3  0  1
         7  6  5  4 | 3  2  1  0
```

> "The top left block appears again at the bottom right. The two other blocks are the same block plus 4. And inside the block, the same thing happens with 2 instead of 4. Each step looks at one binary digit of the row and the column. If the digits are equal, nothing is added, and if they differ, the power of two is added. That's XOR."

### Approach 4: XOR of row and column (recommended)

#### What I say out loud

> "With rows and columns from 0, the square holds r XOR c. I have to prove that this is the mex. So I show that this number doesn't appear to the left or above, and that every smaller number does."

#### Intuition

**XOR** compares two numbers in binary, digit by digit. The result has a 1 where the digits differ. In Java it's written `r ^ c`. The lesson [[a13-and-or-xor|AND, OR, XOR]] introduces it.

```text
row r = 2        0 1 0
column c = 4     1 0 0
r ^ c            1 1 0   = 6
```

XOR can be undone: if v = r ^ c, then r = v ^ c and c = v ^ r. So in row r, each number v can stand in only one column, and that is v ^ r. This helps with the proof.

```mermaid title="Where are the numbers below 6 for the square r = 2, c = 4?"
flowchart LR
    S["square (2, 4): 2 ^ 4 = 6"]
    S --> A["on the left, in row 2: 2 3 0 1 in the columns 0 to 3"]
    S --> B["above, in column 4: 4 5 in the rows 0 and 1"]
    A --> C["all numbers 0 to 5 are seen, and 6 is not"]
    B --> C
```

Notice that the numbers without the 4 are on the left, and the numbers with the 4 are above. The proof below shows that this is no accident.

#### Algorithm

1. For each row r from 0 to n − 1 and each column c from 0 to n − 1: print `r ^ c`.

#### Why it is correct

I show by going through the squares in order: if all earlier squares hold their XOR, then the mex of square (r, c) is x = r ^ c.

**x doesn't appear to the left or above.** To the left, the numbers are r ^ j with j < c. If r ^ j = r ^ c, then j = c. So none of them is x. For the column it's the same.

**Every smaller number v < x appears.** Compare the binary digits of v and x from the left. At the first difference, x has a 1 and v has a 0, because v is smaller. Call this digit d. As x = r ^ c, exactly one of r and c has a 1 at digit d.

- Suppose c has the 1. Then look at the column j = v ^ r in the same row. It holds r ^ j = v. How does j compare with c = x ^ r? Before digit d, v and x are equal, so j and c are equal. At digit d they differ, and c has the 1. So j < c, and the square is on the left.
- Suppose r has the 1. In the same way, the row i = v ^ c is smaller than r, and it holds v. So this square is above.

So all numbers below x are seen, and x is not. The mex is x.

**The 30-second version to say to the interviewer:**

> "x = r XOR c can't be repeated in the row or the column, because XOR can be undone. Now take a smaller number v. At the first digit where they differ, x has a 1, so exactly one of r and c has a 1 there. I change that one, so that the XOR becomes v. This turns the 1 into a 0, so the number gets smaller. That's a square on the left or above."

#### Dry run

n = 5, the row r = 2, which is 010 in binary.

| c | c in binary | `r ^ c` in binary | Number |
|---|---|---|---|
| 0 | 000 | 010 | **2** |
| 1 | 001 | 011 | **3** |
| 2 | 010 | 000 | **0** |
| 3 | 011 | 001 | **1** |
| 4 | 100 | 110 | **6** |

#### Java code

```java title="Approach 4: XOR of row and column (recommended)"
import java.util.Scanner;

public class Main {
    public static void main(String[] args) {
        int n = new Scanner(System.in).nextInt();
        StringBuilder out = new StringBuilder();
        for (int r = 0; r < n; r++) {                       // rows and columns count from 0
            for (int c = 0; c < n; c++) out.append(r ^ c).append(' ');
            out.append('\n');
        }
        System.out.print(out);
    }
}
```

#### Time complexity

**O(n²)**: one operation per square, 10,000 for n = 100. The output has n² numbers, so no program can do better in general.

#### Space complexity

**O(1)** besides the output.

## 5. Comparison table

n = number of rows and columns. No approach depends on chance.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Test each candidate | O(n⁴) | O(n⁴) | O(n²) |
| 2. Mark the numbers | O(n³) | O(n³) | O(n²) |
| 3. Marks per row and column | O(n³) | O(n³) | O(n²) bits |
| 4. XOR | O(n²) | O(n²) | O(1) |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Test each candidate | It is the definition | 32 million comparisons | To get a correct grid quickly |
| 2. Mark the numbers | Short, no trick needed | Collects the marks again for each square | A safe answer if you don't see the pattern |
| 3. Marks per row and column | Works for any similar rule | More to keep in order | If the rule has no formula |
| 4. XOR | One operation per square | Needs a proof | The answer in an interview |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** describe Approach 2 in two sentences, since it follows from the definition. Then show the blocks for n = 8, and give Approach 4 with the proof.

**Is it optimal?** Yes. The program does one step for each number that it must print.

**When another one is better:** if the grid had blocked squares, or if some numbers were given, the pattern would break. Then Approach 3 is the right one.

**Where to stop:** here. For n = 100, even Approach 1 passes. So correctness and the proof matter more than speed.

## 7. Interview script: code it and test it

### What I say while coding

> "Rows and columns must count from 0. With 1, the formula gives a different grid."

> "I append `r ^ c` and the blank separately. In `r ^ c + ' '`, Java would do the plus first."

> "Everything goes into one `StringBuilder`, one line per row."

### Testing out loud

**A normal case, n = 5:** row 1 gives 1, 0, 3, 2, 5, as in the example. Row 4 gives 4, 5, 6, 7, 0. Correct.

**n = 1:** 0 ^ 0 = 0. It prints `0`. Correct.

**n = 2:** the rows `0 1` and `1 0`. The second 0 is right, because this square sees 1 and 1. Correct.

**Numbers above n, n = 5:** the largest number is 7 = 3 ^ 4. Correct, it's in the example.

**A power of two, n = 8:** the grid from above. All numbers are from 0 to 7. Correct.

**n = 100:** the largest number is 127, for example 63 ^ 64. That's below the bound of 198. Correct.

**More tests:** all programs on this page pass the two official CSES tests stored with this site (n = 1 and n = 10). I also compared them with a separate program for every n from 1 to 100.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 3 min | 0 is allowed, left and above, largest number |
| Direct solution | 6 min | Candidates, then marks |
| Sets | 4 min | One set per row and column |
| Pattern | 8 min | n = 8, blocks, binary digits |
| Proof | 8 min | Not repeated, all smaller ones appear |
| Code and test | 5 min | Two loops |
| Challenges and follow-ups | 9 min | Games, other grids |
| Reserve | 2 min | |

**Where the time should go:** into the proof. The formula is one line, and an interviewer will ask why it's true.

**If you get stuck:**

1. If you don't see the pattern, finish Approach 2. It's correct and fast enough.
2. To find the pattern, print n = 2, 4 and 8, and compare the four blocks.
3. If the proof is hard, take the square (2, 4) and find each smaller number by hand. See which ones are on the left, and which ones are above.

## 9. Interviewer challenges

### About the formula

#### You found the formula by looking at a grid. Why should I believe it for n = 100?

**What they are testing:** whether you know the difference between a pattern and a proof.

**How to reason:** the mex has two parts. The number itself is missing, and all smaller numbers are there.

**What I say:** "The number r XOR c appears once in each row and column, because XOR can be undone. For a smaller v, I look at the first digit where it differs from r XOR c. One of r and c has a 1 there. Changing that one to v XOR the other makes it smaller. So v is on the left or above."

**Nuance:** a comparison with the direct program for all n up to 100 would also settle it for this problem, because n isn't larger. The proof settles it for every n.

#### Where does this grid appear outside of this puzzle?

**What they are testing:** whether you can connect ideas.

**How to reason:** think of a game with two heaps, where you take from one heap.

**What I say:** "Take a game with two heaps of r and c stones. In a move, you make one heap smaller. That's a step to the left or up in the grid. The mex of all positions that can be reached is the Grundy number of the position. So this grid is the proof that the Grundy number of two Nim heaps is their XOR."

**Nuance:** [[cses-nim-game-i|Nim Game I]] uses this rule for any number of heaps.

### About the direct solution

#### Your marks have r + c + 1 places. Why is that enough?

**What they are testing:** whether you can bound a value.

**How to reason:** count what one square can see.

**What I say:** "A square sees r + c numbers. They can't cover all of the r + c + 1 numbers from 0 to r + c. So the mex is at most r + c. The numbers that I mark come from squares with a smaller sum of row and column, so they fit as well."

**Nuance:** the exact maximum is smaller. All numbers have at most as many binary digits as n − 1, so for n = 100 they stay below 128.

## 10. Follow-up questions the interviewer might ask

**"Give me the number in row 10^9 and column 10^9 − 1 of a huge grid."**
Compute it directly, with rows and columns from 0: `r ^ c`. O(1) time and space.

**"In which column of row r is the number v?"**
XOR can be undone, so it's column `r ^ v`. O(1) time and space. It lies inside the grid if it is below n.

**"What if a square also sees the diagonal to the upper left?"**
Then the formula no longer holds, but the direct way does. Keep one more set for each diagonal, as in Approach 3. O(n³) time in the worst case, O(n²) bits of space.

**"What is the sum of the whole grid for a very large n?"**
Go through the binary digits. For digit d, let k be the number of indices below n with a 1 there. It adds 2^d · 2 · k · (n − k). O(log n) time and O(1) space. For n = 100 this gives 597,144.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Taking the largest number plus 1.** "One more than everything I see" isn't the mex. For n = 5, the second row becomes `1 2 3 4 5` (verified).
- **Believing that the numbers stay below n.** For n = 5 there are 5, 6 and 7. An array `seen` with n places ends in an `ArrayIndexOutOfBoundsException` with the index 5 (verified).
- **Filling with (r + c) mod n.** That also has no repetition in rows and columns, but it isn't the smallest number. The second row becomes `1 2 3 4 0` (verified).

### Implementation mistakes

> [!MISTAKE] Counting rows and columns from 1
> With `(r + 1) ^ (c + 1)`, the first row for n = 5 is `0 3 2 5 4` (verified). The formula needs indices from 0.

- **Writing `r ^ c + ' '`.** The plus comes before the XOR, and `' '` counts as the number 32. For n = 5 the first line is `3233343536` (verified).
- **Forgetting the column.** With the marks from the left only, every row is `0 1 2 3 4` (verified).
- **Keeping the row set for the next row.** `left` must be new for each row. Only the column sets live on.

## 12. Pattern recognition

**The pattern:** simulate a rule for small sizes, find a formula in the output, and prove it. For the mex over rows and columns, the formula is XOR.

**Signals in the problem statement:**

- The words "smallest nonnegative integer that does not appear".
- Each value depends on earlier values in one dimension at a time.
- Blocks whose size is a power of two repeat in the output.

**Related problems in this list:**

- [[cses-nim-game-i|Nim Game I]]: the game behind this grid.
- [[cses-stick-game|Stick Game]]: positions that are computed from smaller ones.
- [[cses-gray-code|Gray Code]]: another construction by doubling blocks.
- [[cses-grid-coloring-i|Grid Coloring I]]: a grid where each square must differ from its neighbours.
- [[nc-first-missing-positive|First Missing Positive]]: the smallest missing number of one array.

**Takeaway:** write the slow program first and print a grid whose size is a power of two. The program shows you the formula, and binary digits give you the proof.

## 13. 60-second revision card

**Key insight:** the mex of everything to the left and above is r XOR c, with indices from 0.

**Invariant:** each number appears at most once per row and column, and all numbers below r ^ c are on the left or above.

**Complexity:** O(n²) time, O(1) extra space.

**Code skeleton:**

```java title="Mex Grid Construction with XOR"
import java.util.Scanner;

public class Main {
    public static void main(String[] args) {
        int n = new Scanner(System.in).nextInt();
        for (int r = 0; r < n; r++) {
            StringBuilder row = new StringBuilder();
            for (int c = 0; c < n; c++) row.append(r ^ c).append(' ');
            System.out.println(row);
        }
    }
}
```

**Main traps:**

- Indices from 0.
- Numbers can be larger than n.
- Put the XOR into parentheses if a plus follows.

**What to say in one breath:** "The direct way marks all numbers on the left and above. The grid shows a pattern: the square (r, c) holds r XOR c. It can't repeat in a row or column, because XOR can be undone. And for each smaller number, one of r and c gets smaller when I change it, so that number is on the left or above."
