---
problemId: cses-filled-subgrid-count-ii
title: Filled Subgrid Count II
source: cses
sourceUrl: https://cses.fi/problemset/task/3414
difficulty: hard
patterns: [counting, monotonic-stack, histogram]
relatedLessons: [a5-monotonic-stack, a5-next-greater-smaller, a5-stack, a2-matrix, a14-deriving-optimization]
companies: []
timeToSolve: 40
---

## 1. Problem restatement

You get a square grid with n rows and n columns. Each cell holds one of the first k uppercase letters. Look at all rectangular parts of the grid: some neighbouring rows and some neighbouring columns. Call a rectangle **filled** if all its cells hold the same letter. For each of the k letters, print how many filled rectangles it has.

**Example 1** (the CSES example)

- Input: `5 3`, then the rows `ABBBC`, `BBBBC`, `BCAAA`, `AAAAA`, `AAAAA`
- Output: `64`, `24`, `4`, one number per line
- Why: the letter C has three single cells. The two C at the end of the first two rows also form a rectangle with 2 rows and 1 column. That makes 4.

**Example 2** (an extra example)

- Input: `4 2`, then the rows `BBAB`, `ABAA`, `ABAA`, `AAAA`
- Output: `34`, `9`
- Why: the letter B has five cells. Two of them are side by side in the first row, and three stand on top of each other in the second column. This gives 5 single cells, 1 pair in the row, 2 pairs in the column, and the column of three: 9.

**What the problem statement guarantees**

- 1 ≤ n ≤ 3000 and 1 ≤ k ≤ 26.
- The letters are the first k uppercase letters.
- Time limit: 1 second (memory limit 512 MB).

## 2. Practice first: try it before reading on

If you have not solved this yet, stop here and try. This is a hard problem with a short solution. A slow solution is easy to find, and each improvement on the way is useful.

**How to practise**

1. Set a timer for 40 minutes and talk out loud.
2. Take the last row of Example 2. For each of its four cells, count the filled rectangles with this cell as the bottom right corner.
3. Look at one of these cells again. If you fix the number of columns, how many rows can the rectangle have?
4. Say a first solution, and estimate its steps for a grid of 3000 × 3000 equal letters.
5. Write a solution for n = 3000, and test it with both examples.

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> For a fixed bottom row, write under each column how many equal letters stand on top of each other there. What does this tell you about a rectangle that covers several columns?

> [!HINT] Hint 2: the kind of tool you need
> You now have a row of bars with different heights. For a fixed right column, add up the lowest bar for each possible left column. The value changes only at bars that are lower than everything to their right. A stack can keep these bars.

> [!HINT] Hint 3: almost the whole plan
> Let `ending[c]` be the number of rectangles whose bottom right corner is in column c of this row. Find the nearest lower bar to the left, in column p. For all left columns after p, the bar in column c is the lowest. For p and everything before it, the sum is the same as for column p. So `ending[c]` is `ending[p]` plus the height of c times (c − p). Start again whenever the letter changes.

**Check yourself before revealing the walkthrough**

- [ ] Example 1 gives 64, 24 and 4
- [ ] Example 2 gives 34 and 9
- [ ] A checkerboard with n = 4 gives 8 and 8
- [ ] A full grid of one letter with n = 3000 gives 20263502250000
- [ ] I can say why the program is fast although it has a loop inside a loop inside a loop

## 3. Interview script: understand the problem (≈4 min)

**Me:** I count rectangles in which all letters are equal, one total per letter. Is a single cell a rectangle, and is a single row?

**Interviewer:** Yes to both. Squares count as well.

**Me:** And overlapping rectangles all count?

**Interviewer:** Yes.

**Me:** Then I estimate the largest answer. A rectangle is a choice of rows from–to and columns from–to. With n = 3000 there are 3000 · 3001 / 2 = 4,501,500 ways to choose the rows, and as many for the columns. The product is about 2 · 10^13. So I need `long`, and I can't count the rectangles one by one.

**Interviewer:** Good. How do you organise the counting?

**Me:** I count each rectangle at its bottom right corner. Let me do the last cell of Example 2 by hand.

```text
        c=0  1  2  3
r=0       B  B  A  B
r=1       A  B  A  A
r=2       A  B  A  A
r=3       A  A  A [A]   <- bottom right corner (3, 3)

columns used      possible numbers of rows     rectangles
3                 1, 2, 3                      3
2 to 3            1, 2, 3                      3
1 to 3            1                            1
0 to 3            1                            1
                                              --
                                               8
```

**Me:** Each set of columns has its own limit for the number of rows. It is the column in which the letter A ends first, seen from the bottom. Column 1 has only one A at the bottom, so everything that uses column 1 has only one row.

**Interviewer:** How is this different from counting squares?

**Me:** With squares, one number per cell was enough: the largest size. Here the possible rectangles at a corner form a staircase, wide and low or narrow and high. So I have to add up over the widths.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| n ≤ 3000 | 9 million cells. I need about a constant number of steps per cell. |
| k ≤ 26 | One counter per letter. |
| The letters are the first k uppercase letters | `letter - 'A'` is the index of the counter. |
| Time limit 1 s | The input has 9 MB, so I read whole lines. |
| Memory limit 512 MB | A few numbers per cell would fit, but I'll see that one row is enough. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| Single cells, single rows and single columns count | Every cell gives at least one rectangle. |
| Overlapping rectangles all count | I count pairs of corners, and don't have to divide the grid. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| A letter among the first k may be missing | The statement doesn't exclude it. Its counter stays 0. |
| The lines contain only the n letters | I still call `trim()`, in case a line ends with a space or a carriage return. |

### Edge cases I will keep in mind

- The smallest grid: n = 1, also with the letter C for k = 3.
- A letter that does not occur: three rows `AAA` with k = 2.
- No two equal neighbours: a checkerboard.
- The letter changes inside a row, and the bars on both sides must not mix: `BA`, `AA`, and the last column of Example 1.
- A high bar after a low one, and a lower one after a high one: the last row of Example 2.
- The largest answer: n = 3000 with one letter.

## 4. Think out loud: from first idea to best solution

> "A rectangle is a pair of corners, so checking all of them from scratch is far too slow. If I fix the bottom right corner, I can count the rectangles one after another. Better: a whole set of columns gives as many rectangles as its lowest bar has cells. And at last I notice that the sum for a column is mostly the sum that an earlier column already has."

Rows and columns are counted from 0. In all approaches, a rectangle is counted at its bottom right corner (r, c).

### Approach 1: Check every rectangle from scratch (too slow)

#### What I say out loud

> "For each bottom right corner, I try all top rows and all left columns. I look at all cells of the rectangle. If they all have the letter of the corner, I count it."

#### Intuition

Four loops choose the rectangle, and two more read its cells. It is the definition as a program.

#### Algorithm

1. Read the grid.
2. For each corner (r, c), each `top` from r up to 0, and each `left` from c down to 0: compare all cells of the rectangle with the letter at (r, c). Stop at the first difference.
3. If there was none, add one to the counter of the letter.
4. Print the k counters.

#### Why it is correct

Each rectangle has one bottom right corner, one top row and one left column. So it is checked exactly once, against the definition.

#### Dry run

Example 2, corner (3, 3), letter A. There are 16 rectangles to check. Each row of the table holds the four left columns 3, 2, 1, 0.

| `top` | Filled? | Cells compared | Counted so far |
|---|---|---|---|
| 3 | yes, yes, yes, yes | 1, 2, 3, 4 | 4 |
| 2 | yes, yes, no, no | 2, 4, 1, 2 | 6 |
| 1 | yes, yes, no, no | 3, 6, 1, 2 | 8 |
| 0 | no, no, no, no | 1, 2, 1, 1 | 8 |

That makes 36 comparisons for one corner. The whole grid needs 168, and the program prints `34`, `9`.

#### Java code

```java title="Approach 1: check every rectangle from scratch (only for small n)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.StringTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        StringTokenizer first = new StringTokenizer(in.readLine());
        int n = Integer.parseInt(first.nextToken()), k = Integer.parseInt(first.nextToken());
        String[] grid = new String[n];
        for (int r = 0; r < n; r++) grid[r] = in.readLine().trim();

        long[] count = new long[k];                         // count[x] = rectangles filled with letter x
        for (int r = 0; r < n; r++) {
            for (int c = 0; c < n; c++) {                   // (r, c) = the bottom right corner
                for (int top = r; top >= 0; top--) {
                    for (int left = c; left >= 0; left--) {
                        if (oneLetter(grid, top, left, r, c)) count[grid[r].charAt(c) - 'A']++;
                    }
                }
            }
        }
        StringBuilder out = new StringBuilder();
        for (long rectangles : count) out.append(rectangles).append('\n');
        System.out.print(out);
    }

    /** Has the rectangle between these rows and columns only one letter? */
    static boolean oneLetter(String[] grid, int top, int left, int bottom, int right) {
        char letter = grid[bottom].charAt(right);
        for (int r = top; r <= bottom; r++) {
            for (int c = left; c <= right; c++) {
                if (grid[r].charAt(c) != letter) return false;
            }
        }
        return true;
    }
}
```

#### Time complexity

**O(n⁶)** in the worst case. There are about n⁴/4 rectangles, and with one letter everywhere each one is read completely. I counted 2,371,600 comparisons for n = 20. The same sum gives about 2 · 10^19 for n = 3000. At a rough 10^8 simple steps per second, that is more than 6000 years.

#### Space complexity

**O(1)** besides the stored grid and the k counters.

#### The bridge to the next approach

> "The rows of the table show the waste. For the top row 2, the third column was already wrong. For the top row 1, I found that out again. A rectangle can never get wider when I add a row. So I climb up row by row, and remember how wide I may still be. Then I read only cells that belong to a rectangle I count."

### Approach 2: Count one by one, never wider than the row below (too slow)

#### What I say out loud

> "I fix the corner and go up. In each row I walk to the left while the letter is right, but not further than in the row below. Each step gives one more filled rectangle, with this top row and this left column. If a row gives nothing, I stop."

#### Intuition

```text
corner (3, 3) in Example 2          each o is one rectangle:
                                    its top left corner
r=0    B B A B      width 0         . . . .     stop
r=1    A B A A      width 2         . . o o
r=2    A B A A      width 2         . . o o
r=3    A A A A      width 4         o o o o
```

Notice the staircase. It can only get narrower towards the top. Counting the filled rectangles at this corner means counting the o: there are 8.

#### Algorithm

1. Read the grid.
2. For each corner (r, c), set `limit` to c + 1, the number of columns up to c.
3. For each top row from r upwards: walk to the left from column c, while the letter is the one of the corner and fewer than `limit` cells are done. Count one rectangle per step.
4. Set `limit` to the width that was reached. If it is 0, stop.
5. Add the number of steps to the counter of the letter.

#### Why it is correct

**Invariant:** after the row `top`, `limit` is the largest width w such that the rows `top` to r all have the right letter in the last w columns up to c.

A rectangle from row `top` to row r with width w is filled exactly if w is at most this limit. So the row `top` gives as many rectangles as `limit` says, and the walk counts them one after another. If the limit is 0, no higher rectangle exists.

#### Dry run

Example 2, corner (3, 3).

| `top` | `limit` before | Letters read to the left | Width | Counted so far |
|---|---|---|---|---|
| 3 | 4 | A, A, A, A | 4 | 4 |
| 2 | 4 | A, A, B | 2 | 6 |
| 1 | 2 | A, A | 2 | 8 |
| 0 | 2 | B | 0: stop | 8 |

That is 10 letters read instead of 36.

#### Java code

```java title="Approach 2: count one by one (only for small n)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.StringTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        StringTokenizer first = new StringTokenizer(in.readLine());
        int n = Integer.parseInt(first.nextToken()), k = Integer.parseInt(first.nextToken());
        String[] grid = new String[n];
        for (int r = 0; r < n; r++) grid[r] = in.readLine().trim();

        long[] count = new long[k];                         // count[x] = rectangles filled with letter x
        for (int r = 0; r < n; r++) {
            for (int c = 0; c < n; c++) count[grid[r].charAt(c) - 'A'] += oneByOne(grid, r, c);
        }
        StringBuilder out = new StringBuilder();
        for (long rectangles : count) out.append(rectangles).append('\n');
        System.out.print(out);
    }

    /** Counts the one-letter rectangles whose bottom right corner is (r, c), one after another. */
    static long oneByOne(String[] grid, int r, int c) {
        char letter = grid[r].charAt(c);
        long found = 0;
        int limit = c + 1;                                  // no row above can use more columns than this
        for (int top = r; top >= 0 && limit > 0; top--) {
            int width = 0;
            while (width < limit && grid[top].charAt(c - width) == letter) {
                width++;                                    // the rectangle from row top to r, this wide
                found++;
            }
            limit = width;
        }
        return found;
    }
}
```

#### Time complexity

**O(n⁴)** in the worst case. Each step of the inner loop counts one rectangle, so the work is about as large as the sum of all answers. For n = 3000 and one letter that is 2 · 10^13 steps, or more than two days at a rough 10^8 steps per second.

For a grid with random letters the answers are small, and this is fast. The worst case is the grid with large areas.

#### Space complexity

**O(1)** besides the grid and the counters.

#### The bridge to the next approach

> "I count up to 2 · 10^13 rectangles one by one. I must add larger portions. Let me turn the staircase by 90 degrees and read it column by column. For a fixed left column, how many top rows work? That depends on the column with the fewest equal letters, seen from the bottom. If I know these heights, each left column costs one step."

### Approach 3: Bars, and a walk to the left (too slow)

#### What I say out loud

> "For the current row, `height[c]` is the number of equal letters that stand on top of each other and end in this row. From the corner I walk to the left through the cells with the same letter, and remember the lowest bar so far. This lowest bar is the number of rectangles over exactly these columns. I add it in each step."

#### Intuition

Here are the bars for the last row of Example 2. Such a picture is called a **histogram**.

```text
row 3 of Example 2, all letters are A

height
  4              #
  3     #        #  #
  2     #        #  #
  1     #  #     #  #
        ------------
  c     0  1     2  3

corner in column 3:
left = 3    bars 3            lowest 3     + 3
left = 2    bars 4 3          lowest 3     + 3
left = 1    bars 1 4 3        lowest 1     + 1
left = 0    bars 3 1 4 3      lowest 1     + 1    together 8
```

The bars for the next row are easy to get. If the letter below is the same, the bar grows by 1. Otherwise a new bar of height 1 starts. So one array is enough, and the rows can be read one by one.

#### Algorithm

1. For each row, read the line and update `height[c]`: the old value plus 1 if the letter above is the same, otherwise 1.
2. For each column c, walk to the left while the letter in this row is the same as in column c.
3. At each step, update the lowest bar and add it to the counter of the letter.

#### Why it is correct

Take the corner (r, c) and a left column. If the letters in row r between them aren't all equal, there's no filled rectangle over these columns, and there is none for columns further to the left. The walk stops there.

If they are equal, a rectangle with h rows is filled exactly if each of its columns has at least h equal letters up to row r. This holds for h = 1, 2, …, up to the lowest bar. So the number of rectangles is the lowest bar.

#### Dry run

Example 2, row 3, with the bars 3, 1, 4, 3.

| c | Lowest bar for `left` = c, c − 1, … | Rectangles that end in c |
|---|---|---|
| 0 | 3 | 3 |
| 1 | 1, 1 | 2 |
| 2 | 4, 1, 1 | 6 |
| 3 | 3, 3, 1, 1 | 8 |

The row adds 19 to the counter of A. Before it, the counter was 15, so the final value is 34.

#### Java code

```java title="Approach 3: bars and a walk to the left"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.StringTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        StringTokenizer first = new StringTokenizer(in.readLine());
        int n = Integer.parseInt(first.nextToken()), k = Integer.parseInt(first.nextToken());

        long[] count = new long[k];                         // count[x] = rectangles filled with letter x
        int[] height = new int[n];                          // equal letters in column c that end in this row
        String above = null;                                // the row before this one
        for (int r = 0; r < n; r++) {
            String row = in.readLine().trim();
            for (int c = 0; c < n; c++) {
                char letter = row.charAt(c);
                height[c] = r > 0 && above.charAt(c) == letter ? height[c] + 1 : 1;
            }
            for (int c = 0; c < n; c++) count[row.charAt(c) - 'A'] += walkLeft(row, height, c);
            above = row;
        }
        StringBuilder out = new StringBuilder();
        for (long rectangles : count) out.append(rectangles).append('\n');
        System.out.print(out);
    }

    /** The number of one-letter rectangles whose bottom right corner is in this row and column c. */
    static long walkLeft(String row, int[] height, int c) {
        long found = 0;
        int low = height[c];
        for (int left = c; left >= 0 && row.charAt(left) == row.charAt(c); left--) {
            low = Math.min(low, height[left]);              // the lowest bar from left to c
            found += low;                                   // rectangles over exactly these columns
        }
        return found;
    }
}
```

#### Time complexity

**O(n³)** in the worst case. For each of the n² corners, the walk takes up to c + 1 steps. With one letter everywhere I counted 4,020,000 steps for n = 200, which is n² · (n + 1) / 2. For n = 3000 that is about 1.35 · 10^10, or more than two minutes at a rough 10^8 steps per second.

#### Space complexity

**O(n + k):** one array of heights, two lines of the input, and the counters.

#### The bridge to the next approach

> "Look at column 3 in the dry run: 3, 3, 1, 1. The last two numbers, 1 and 1, are exactly the row for column 1. From column 1 on, everything to the left looks the same to column 3, because column 1 is lower than all bars after it. So I don't have to walk there again. I need two things: the nearest lower bar to the left, and the sum that was stored for it."

### Approach 4: Jump to the nearest lower bar (recommended)

#### What I say out loud

> "`ending[c]` is the number of rectangles that end in column c of this row. Let p be the nearest column to the left with a lower bar. For the left columns after p, my own bar is the lowest one. That gives height times c minus p. For all left columns up to p, the lowest bar is the same as for column p, so I add `ending[p]`. I find p with a stack of rising bars. When the letter changes, I empty the stack."

#### Intuition

Each column points to its nearest lower bar. The number on the arrow is what the column adds itself: its height times the number of columns up to there.

```mermaid title="Row 3 of Example 2: heights 3, 1, 4, 3"
flowchart RL
    C3["column 3: height 3, ending 8"] -->|"3 · 2 = 6"| C1["column 1: height 1, ending 2"]
    C2["column 2: height 4, ending 6"] -->|"4 · 1 = 4"| C1
    C0["column 0: height 3, ending 3"] -->|"3 · 1 = 3"| W["start of the block: 0"]
    C1 -->|"1 · 2 = 2"| W
```

Following the arrows and adding up gives `ending`. For column 3 that is 6 + 2 = 8. Column 0 is not on the way of columns 2 and 3: the bar in column 1 is lower and nearer, so it hides column 0.

How do I find the nearest lower bar without a walk? I keep the columns that can still be an answer for somebody, in a **stack**: a pile where I add and remove only at the top. When column c arrives, every bar at the top that is at least as high as c can go. For all later columns, c is nearer and not higher, so c is always the better candidate.

```text
bars:   3  1  4  3            stack after the column, top on the right

c = 0   height 3              0(3)
c = 1   height 1, remove 0    1(1)
c = 2   height 4              1(1) 2(4)
c = 3   height 3, remove 2    1(1) 3(3)
```

The heights in the stack always rise from the bottom to the top. That's why it is called a **[[a5-monotonic-stack|monotonic stack]]**. [[cses-nearest-smaller-values|Nearest Smaller Values]] teaches it from the start.

**When the letter changes** between two columns, no rectangle can cross this place. So the stack is emptied, and `start` remembers the first column of the new block.

#### Algorithm

1. For each row, read the line. Set the stack to empty and `start` to 0.
2. For each column c: update `height[c]` as before.
3. If the letter to the left is different, empty the stack and set `start` to c.
4. Remove columns from the top of the stack while their bars are at least as high as `height[c]`.
5. If the stack is empty, set `ending[c]` to `height[c] * (c - start + 1)`. Otherwise let `lower` be the top, and set `ending[c]` to `ending[lower] + height[c] * (c - lower)`.
6. Put c on the stack, and add `ending[c]` to the counter of the letter.
7. Print the k counters.

#### Why it is correct

**Invariant of the stack:** before column c is handled, the stack holds those columns of the current block whose bars are lower than all bars after them, up to column c − 1. A column that was removed had a bar at least as high as a later one, so it isn't one of these.

**The top after step 4 is the nearest lower bar.** All columns that were removed are not lower than c. A column that is not in the stack, but lies between the top and c, was removed by a later column with a bar that is not higher. Following this chain leads to a column that was removed in this step, or before it by another one, and all of these are at least as high as c. So between the top and c there's no lower bar.

**The formula.** Let p be this nearest lower bar.

- For a left column after p, all bars from there to c are at least as high as `height[c]`. So the lowest one is `height[c]`. There are c − p such columns.
- For a left column at p or before it, the bars after p are all higher than the bar at p. So they don't change the minimum, and the lowest bar is the same as for a rectangle that ends in p. The sum over these left columns is `ending[p]`.
- If there is no lower bar in the block, the first case holds for all c − start + 1 columns.

By Approach 3, the sum of the lowest bars is the number of filled rectangles with this bottom right corner.

**The 30-second version to say to the interviewer:**

> "I go row by row and keep for each column the height of equal letters. A filled rectangle with its bottom right corner in column c is a left column and a number of rows up to the lowest bar between them. If p is the nearest lower bar, then my bar is the lowest for the c minus p columns after it, and for the rest the sum is the one of p. So `ending[c]` is `ending[p]` plus height times distance. A monotonic stack gives me p. Each column is pushed once and removed at most once per row, so it's O(n²) in total."

#### Dry run

Example 2, row 3, all letters A. The counter of A is 15 before this row.

| c | Height | Removed | `lower` | `ending[c]` | Stack after | Counter of A |
|---|---|---|---|---|---|---|
| 0 | 3 | | none | 3 · 1 = 3 | 0 | 18 |
| 1 | 1 | 0 | none | 1 · 2 = 2 | 1 | 20 |
| 2 | 4 | | 1 | 2 + 4 · 1 = 6 | 1, 2 | 26 |
| 3 | 3 | 2 | 1 | 2 + 3 · 2 = 8 | 1, 3 | 34 |

And row 2, `ABAA`, where the letter changes. The heights are 2, 3, 3, 2.

| c | Letter | Height | What happens | `ending[c]` | Stack after |
|---|---|---|---|---|---|
| 0 | A | 2 | first column | 2 · 1 = 2 | 0 |
| 1 | B | 3 | new letter: empty the stack, `start = 1` | 3 · 1 = 3 | 1 |
| 2 | A | 3 | new letter: empty the stack, `start = 2` | 3 · 1 = 3 | 2 |
| 3 | A | 2 | remove 2, the stack is empty | 2 · 2 = 4 | 3 |

This row adds 2 + 3 + 4 = 9 to A and 3 to B.

#### Java code

```java title="Approach 4: jump to the nearest lower bar (recommended)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.StringTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        StringTokenizer first = new StringTokenizer(in.readLine());
        int n = Integer.parseInt(first.nextToken()), k = Integer.parseInt(first.nextToken());

        long[] count = new long[k];                         // count[x] = rectangles filled with letter x
        int[] height = new int[n];                          // equal letters in column c that end in this row
        int[] ending = new int[n];                          // rectangles with the bottom right corner in column c
        int[] stack = new int[n];                           // columns whose bars get higher and higher
        String above = null;                                // the row before this one
        for (int r = 0; r < n; r++) {
            String row = in.readLine().trim();
            int size = 0, start = 0;                        // start = first column of this block of letters
            for (int c = 0; c < n; c++) {
                char letter = row.charAt(c);
                height[c] = r > 0 && above.charAt(c) == letter ? height[c] + 1 : 1;
                if (c > 0 && row.charAt(c - 1) != letter) {
                    size = 0;                               // no rectangle crosses a change of letter
                    start = c;
                }
                while (size > 0 && height[stack[size - 1]] >= height[c]) size--;
                if (size == 0) {
                    ending[c] = height[c] * (c - start + 1);
                } else {
                    int lower = stack[size - 1];            // the nearest lower bar to the left
                    ending[c] = ending[lower] + height[c] * (c - lower);
                }
                stack[size++] = c;
                count[letter - 'A'] += ending[c];
            }
            above = row;
        }
        StringBuilder out = new StringBuilder();
        for (long rectangles : count) out.append(rectangles).append('\n');
        System.out.print(out);
    }
}
```

#### Time complexity

**O(n² + k).** The `while` loop looks dangerous, but in each row every column is put on the stack once. So at most n columns can be removed in a row, over all steps of the loop together. That makes at most 2n stack operations per row, or 18 million for n = 3000. Together with the comparisons, this is about 10^8 simple steps or less, which is within a second at the usual rough estimate.

#### Space complexity

**O(n + k):** three arrays with n places, two lines of the input, and the counters. The grid is not stored.

## 5. Comparison table

n = the size of the grid, k = the number of letters. No approach depends on chance. The space for the grid is not counted.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Every rectangle from scratch | O(n⁴) if almost all checks stop early | O(n⁶) | O(k) |
| 2. Count one by one | O(n² + number of filled rectangles) | O(n⁴) | O(k) |
| 3. Bars and a walk to the left | O(n²) if equal letters in a row are few | O(n³) | O(n + k) |
| 4. Jump to the nearest lower bar | O(n² + k) | O(n² + k) | O(n + k) |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Every rectangle from scratch | The definition as a program | Thousands of years for the largest grid | As a reference for tests |
| 2. Count one by one | Could print every rectangle on the way | The work grows with the answer, up to 2 · 10^13 | If the rectangles themselves are wanted, not their number |
| 3. Bars and a walk to the left | Short, no stack, one row of memory | 1.35 · 10^10 steps for one letter | For n up to a few hundred, or as a safe first version |
| 4. Jump to the nearest lower bar | A constant number of steps per cell on average | The stack and the change of letter need care | The answer in an interview |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 4, but build it from Approach 3. The interviewer should first hear why the lowest bar is the number of rectangles. The stack is then only a faster way to add up the same numbers.

**Is it optimal?** Yes, in the order of growth. In the worst case a correct program must look at essentially every cell, because changing one letter changes the counts. So Ω(n²) is a lower bound for the time.

**When another one is better in practice:** Approach 3, if the areas of equal letters are known to be small. It is easier to get right.

**Where to stop:** after Approach 4. Storing the height together with the column in the stack saves a few reads, but nobody needs it. Use the time to test a change of letter.

## 7. Interview script: code it and test it

### What I say while coding

> "`count` is `long`, since the answer can be 2 · 10^13. `ending[c]` fits in an `int`: at most 3000 rows times 3000 columns, that's 9 million."

> "I keep the previous line only for the comparison of letters. The bars carry all other information about the rows above."

> "`height[c]` is updated in the same loop. The stack only looks at columns to the left, and those are already up to date."

> "If the letter to the left differs, I set the size of the stack to 0. The old entries stay in the array, but they don't count any more."

> "I also need `start`. With an empty stack, my bar is the lowest one back to the start of the block, not back to column 0."

> "I remove bars that are higher or equal. Then the stack is strictly rising."

> "After the loop, the top is the nearest lower bar. I read it before I push my own column."

### Testing out loud

**A normal case, Example 2:** the rows add 1, 5, 9 and 19 to A, which is 34. B gets 3 + 1 from the first row, 2 from the second and 3 from the third, which is 9. Correct.

**n = 1, letter A, k = 1:** one bar of height 1, no lower one. `ending` is 1. It prints `1`. With the letter C and k = 3 it prints `0`, `0`, `1`. Correct.

**A missing letter, three rows `AAA` with k = 2:** the bars are 1, then 2, then 3 everywhere. Equal bars remove each other, so `ending` is height times 1, 2, 3. The rows add 6, 12 and 18. It prints `36`, `0`. By formula, 6 · 6 = 36. Correct.

**A checkerboard with n = 4:** the letter changes at every step, so the stack is emptied each time, and all bars have height 1. It prints `8`, `8`. Correct.

**A change of letter, `BA`, `AA`:** the first row gives 1 for B and 1 for A. In the second row the bars are 1 and 2, both A. Column 1 has the lower bar in column 0: 1 + 2 · 1 = 3. A has 1 + 1 + 3 = 5. It prints `5`, `1`. Correct.

**The change of letter in Example 1, last column:** in row 1, column 4 holds a C with height 2, after four B. The stack is emptied and `start` is 4, so `ending` is 2 · 1 = 2. C gets 1, 2 and 1 from the first three rows, which is 4. Correct.

**A high bar after a low one, and a lower one after a high one:** that's row 3 of Example 2, with the bars 3, 1, 4, 3. The trace is in Approach 4: 3, 2, 6, 8. Correct.

**The largest answer, n = 3000 with one letter:** it prints `20263502250000`, which is 4,501,500 squared. Correct.

**Official tests:** the site stores one of the four CSES tests, a grid with n = 10. All approaches pass it. My own tests compare small random grids with a brute force that works differently. Large grids with stripes, stairs and one letter are checked with formulas.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 4 min | Single cells, overlaps, size of the answer |
| By hand | 5 min | All rectangles at one corner, sorted by their columns |
| Bars | 7 min | Heights from row to row, the lowest bar is the number of rectangles |
| The jump | 8 min | Nearest lower bar, reuse of its sum |
| Code | 8 min | Heights, change of letter, stack |
| Test | 5 min | Row 3 of Example 2, a change of letter |
| Challenges and follow-ups | 6 min | Equal bars, why it is linear per row |
| Reserve | 2 min | |

**Where the time should go:** into the sentence "from the lower bar on, everything to the left looks the same". The formula follows from it.

**If you get stuck:**

1. Write Approach 3 down first. It is correct and short, and it gives you numbers to compare with.
2. For one row of bars, write the list of lowest bars for each column, as in its dry run. Look for a piece of a list that is equal to an earlier list.
3. If the letters disturb you, solve the row for one letter first. Then add the rule for a change.

## 9. Interviewer challenges

### About the stack

#### You remove columns from the stack for good. Why can't a later column need them?

**What they are testing:** whether you understand the stack, or only remember its shape.

**How to reason:** compare the removed column with the one that removed it, from the view of any later column.

**What I say:** "Say column 2 with height 4 is removed by column 3 with height 3. A later column looks for its nearest lower bar. If column 2 is lower than it, column 3 is lower too, and it's nearer. So column 3 always wins. Column 2 can never be the answer again."

**Nuance:** this argument needs both parts, nearer and not higher. A column that is higher than the new one is hidden. A lower one must stay, because a later bar between the two heights needs it.

#### What do you do with bars of equal height?

**What they are testing:** care at the boundary between `>` and `>=`.

**How to reason:** with `>`, the top can be a bar of the same height. Does the formula still hold?

**What I say:** "I remove them, and then the top is strictly lower. If I kept them, the result would be the same. For a left column up to an equal bar p, the lowest bar is the same for p and for c, so `ending[p]` is still the right part of the sum. I tried `>` on both examples and on a grid with one letter, and the outputs didn't change."

**Nuance:** in other problems it matters. If I counted for each bar how far it is the lowest one, to the left and to the right, then two equal bars could claim the same rectangle. One side must be strict there.

#### There is a loop in a loop in a loop. Why is it not O(n³)?

**What they are testing:** whether you can count work over a whole row instead of one step.

**How to reason:** how often can the inner loop run in one row, over all columns together?

**What I say:** "Each run of the `while` loop removes one column from the stack. In one row, each column is put on it only once. So there are at most n removals per row, no matter how they are spread. One column may remove hundreds of others, but then these are gone. That gives O(n) per row and O(n²) for the grid."

**Nuance:** this is called an amortized argument: a single step can be expensive, but the total is bounded. For rows 0 to 3 of Example 2 I counted 5 removals by this loop, for 16 columns.

### About the letters

#### Why is it not enough that the bars know their letter?

**What they are testing:** whether you treat the change of letter along the row.

**How to reason:** the heights look up. What do they say about the neighbour to the left?

**What I say:** "A bar says that the letters in one column are equal. Two neighbouring bars can have different letters. So I compare the letters in the current row, and start again when they change. If I forget to empty the stack, the last column of Example 1 continues the sum of the B columns. The program then prints 11 for C instead of 4."

**Nuance:** comparing only the current row is enough. If the letters in row r are equal over some columns, and each column is equal up to the height h, then all h rows have this letter.

## 10. Follow-up questions the interviewer might ask

**"Count only squares."**
Then the sizes at a corner have no gaps, and one number per cell is enough: the smallest of three neighbours plus 1. O(n²) time, O(n) space, no stack. That is [[cses-filled-subgrid-count-i|Filled Subgrid Count I]].

**"Print the area of the largest filled rectangle."**
Keep the bars and the change of letter. For each row, solve the problem of the largest rectangle under the bars, as in [[cses-advertisement|Advertisement]]. Each bar needs the nearest lower bar on both sides. O(n²) time, O(n) space.

**"Count the filled rectangles with exactly h rows and w columns."**
In each row, go from left to right and count how many columns in a row have the same letter and a height of at least h. Whenever this number is at least w, one rectangle ends in this column. O(n²) time, O(n) space, and no stack.

**"The grid has h rows and w columns."**
Nothing changes, because rows and columns are never mixed. O(h · w) time and O(w) space. If the grid is stored, it can be turned so that the shorter side gives the arrays.

**"The rows arrive one by one, and I want the counts after each row."**
The program works that way already. After each row the counters are right for the rows so far. O(w) time per row plus O(k) for the output, and O(w + k) space.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Taking the own bar as the lowest one for the whole block.** With `height[c] * (c - start + 1)` for every column, Example 1 gives 76, 27, 4 (verified). A lower bar in between is ignored.
- **Forgetting the part behind the lower bar.** Without `ending[lower]`, Example 1 gives 46, 21, 4 (verified). Low and wide rectangles are missing.
- **Using the formula for squares.** One number per cell can't describe a staircase of widths and heights.
- **Solving the grid once for each letter.** It is correct, but it multiplies the work by up to 26. The change of letter handles all letters in one pass.

### Implementation mistakes

> [!MISTAKE] Not emptying the stack when the letter changes
> The sum then continues over a border between two letters. Example 1 gives 64, 24 and **11** instead of 4 (verified). Two of three numbers are right, so it's easy to miss.

- **Emptying the stack, but not moving `start`.** The first bar of a new block then counts columns of the old one. Example 1 gives 70, 27, 17 (verified).
- **Growing the bar without comparing the letters.** If `height[c]` always grows, Example 1 gives 154, 29, 6 (verified).
- **Counters of type `int`.** Everything is right up to n = 303 with one letter. For n = 304 the program prints −2145717696 instead of 2149249600 (verified).
- **Keeping the stack from the row before.** It must be empty at the start of each row.

## 12. Pattern recognition

**The pattern:** go through the rows, keep one bar per column, and solve a one-dimensional problem on the bars with a monotonic stack. The stored result of the nearest lower bar is reused.

**Signals in the problem statement:**

- Rectangles in a grid, with a condition that holds for a rectangle exactly if it holds in each column.
- A sum over all left ends, in which only the minimum of a range matters.
- The limit allows about n² steps, and there are n⁴ rectangles.

**Related problems in this list:**

- [[cses-filled-subgrid-count-i|Filled Subgrid Count I]]: the same grid with squares, solved without a stack.
- [[cses-nearest-smaller-values|Nearest Smaller Values]]: the stack alone.
- [[cses-advertisement|Advertisement]]: the largest rectangle under bars.
- [[nc-largest-rectangle-in-histogram|Largest Rectangle in Histogram]]: the same task in LeetCode form.
- [[cses-corner-subgrid-count|Corner Subgrid Count]]: rectangles again, but only the four corners matter, so bars don't help.

**Takeaway:** if a sum depends only on the minimum of a range, look for the nearest smaller value. From there on, the sum has been computed before.

## 13. 60-second revision card

**Key insight:** the filled rectangles over the columns `left` to c, with the bottom in this row, are as many as the lowest bar has cells. And `ending[c] = ending[p] + height[c] * (c - p)`, where p is the nearest lower bar.

**Invariant:** the stack holds the columns of the current block of letters with strictly rising bars. Each of them is lower than all bars after it.

**Complexity:** O(n² + k) time, since each column is pushed once and removed at most once per row. O(n + k) space.

**Code skeleton:**

```java title="Filled Subgrid Count II with bars and a stack"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.StringTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        StringTokenizer first = new StringTokenizer(in.readLine());
        int n = Integer.parseInt(first.nextToken()), k = Integer.parseInt(first.nextToken());
        long[] count = new long[k];
        int[] height = new int[n], ending = new int[n], stack = new int[n];
        String above = null;
        for (int r = 0; r < n; r++) {
            String row = in.readLine().trim();
            for (int c = 0, size = 0, start = 0; c < n; c++) {
                char x = row.charAt(c);
                height[c] = r > 0 && above.charAt(c) == x ? height[c] + 1 : 1;
                if (c > 0 && row.charAt(c - 1) != x) {
                    size = 0;
                    start = c;
                }
                while (size > 0 && height[stack[size - 1]] >= height[c]) size--;
                int lower = size > 0 ? stack[size - 1] : start - 1;
                ending[c] = height[c] * (c - lower) + (size > 0 ? ending[lower] : 0);
                stack[size++] = c;
                count[x - 'A'] += ending[c];
            }
            above = row;
        }
        for (long rectangles : count) System.out.println(rectangles);
    }
}
```

**Main traps:**

- Empty the stack and move `start` when the letter changes.
- Compare the letters before a bar grows.
- Add the sum of the lower bar.
- `long` counters.

**What to say in one breath:** "I go row by row and keep the height of equal letters in each column. For a corner in column c, each left column gives as many rectangles as the lowest bar in between. The nearest lower bar p splits this sum: c minus p times my own height, plus the sum that was stored for p. A stack of rising bars finds p, and it is emptied when the letter changes. That's O(n²) time and one row of memory."
