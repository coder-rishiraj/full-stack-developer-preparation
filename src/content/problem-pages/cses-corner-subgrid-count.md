---
problemId: cses-corner-subgrid-count
title: Corner Subgrid Count
source: cses
sourceUrl: https://cses.fi/problemset/task/2137
difficulty: medium
patterns: [advanced, bit-manipulation, counting, matrix]
relatedLessons: [a13-bitmasking, a13-set-bit, a13-and-or-xor, a2-matrix, a1-time-complexity, a14-deriving-optimization]
companies: []
timeToSolve: 30
---

## 1. Problem restatement

You get a grid with n rows and n columns. Each square is black (`1`) or white (`0`). A subgrid is a rectangle of squares, at least two rows high and two columns wide. It is beautiful if its four corner squares are black. The other squares don't matter. Count the beautiful subgrids.

**Example 1** (the CSES example)

```text
Input            Output
5                4
00010
11111
00110
11001
00010
```

Take the rows 2 and 3: both are black in the columns 3 and 4. That is one beautiful subgrid. The rows 2 and 4 are both black in the columns 1, 2 and 5. Two of these three columns can be chosen in three ways, which gives three more. No other two rows have two black columns in common.

**Example 2** (an extra example)

- Input: `3`, then three rows `111`
- Output: `9`
- Why: there are 3 ways to choose two rows and 3 ways to choose two columns. All squares are black, so all 3 · 3 = 9 subgrids count.

**What the problem statement guarantees**

- 1 ≤ n ≤ 3000.
- Time limit: 1 second (memory limit 512 MB).

## 2. Practice first: try it before reading on

If you have not solved this yet, stop here and try. A correct program is short. The work is to make it fast enough for 3,000 rows, and for that you must count your steps honestly.

**How to practise**

1. Set a timer for 30 minutes and talk out loud.
2. Solve Example 1 by hand. Try to do it without drawing every rectangle.
3. How many subgrids are there in a grid with 3,000 rows and columns?
4. Say a solution with three nested loops and count its steps.
5. Find a way to make the innermost loop much shorter, and test your program with both examples.

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> Choose the top row and the bottom row first. Which columns can still be used as a left or right side? If there are 5 such columns, how many subgrids do you get, without listing them?

> [!HINT] Hint 2: the kind of tool you need
> For two rows you need one number only: in how many columns are both black? A row consists of zeros and ones. The processor can compare 64 zeros and ones in one step, if they are stored in the right way.

> [!HINT] Hint 3: almost the whole plan
> Store each row as a list of `long` numbers, with one bit for each square. For two rows, combine the numbers at the same place with a bitwise AND, and count the 1 bits with `Long.bitCount`. The sum c is the number of common black columns. Add c · (c − 1) / 2 to the answer, for each pair of rows. Use a `long` for the answer.

**Check yourself before revealing the walkthrough**

- [ ] Example 1 gives 4, and Example 2 gives 9
- [ ] n = 1 gives 0
- [ ] A grid with 65 black columns is counted correctly
- [ ] I know the largest possible answer and its type
- [ ] I can say how many steps my innermost loop makes in total for n = 3000

## 3. Interview script: understand the problem (≈3 min)

**Me:** A subgrid is given by two different rows and two different columns. Only the four crossing points must be black?

**Interviewer:** Yes. The squares between them may have any colour.

**Me:** And the subgrids may overlap, or lie inside each other?

**Interviewer:** Sure. Count each of them.

**Me:** Then a subgrid is a choice: a pair of rows and a pair of columns. For n = 3000 there are 4,498,500 pairs of rows, and as many pairs of columns. If everything is black, the answer is the product, about 2 · 10^13. So the answer needs a `long`, and I can't count one by one.

**Interviewer:** Right. How would you do Example 1 by hand?

**Me:** I'd take two rows, write them below each other, and mark the columns where both have a 1.

```text
column     1 2 3 4 5
row 2      1 1 1 1 1
row 4      1 1 0 0 1
both       x x . . x        3 common columns: 1, 2, 5

pairs of common columns:    1-2   1-5   2-5       3 subgrids
```

**Me:** So for two rows, only the number of common black columns matters. With c common columns, I choose two of them. The first can be chosen in c ways, the second in c − 1 ways, and each pair comes up twice. That's c · (c − 1) / 2.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| n ≤ 3000 | There are about 4.5 million pairs of rows. For each pair I can afford perhaps 50 steps, but not 3,000. |
| Height and width at least two | Two different rows and two different columns. One common column is not enough. |
| Squares are 0 or 1 | One bit per square is enough. |
| Time limit 1 s | About 10^8 simple steps by the rough rule, a few times more if they are very simple. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| Only the corners count | The rows and columns between them can be ignored completely. |
| Overlapping subgrids are all counted | It is a plain count of pairs of pairs. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| The rows are given as text without spaces | The example shows it. I read whole lines and not numbers: a line with 3,000 digits is not an `int`. |
| 1 means black | The statement says so. With swapped colours, the count would be different. |

### Edge cases I will keep in mind

- n = 1: there are no two rows.
- n = 2, all black: exactly one subgrid.
- No black square at all.
- Rows with only one common column: 0.
- Only the four corners of the whole grid are black: 1.
- n = 65: one column more than a `long` has bits.
- n = 3000, all black: the largest answer.

## 4. Think out loud: from first idea to best solution

> "Checking the corners of all subgrids is far too much. If I fix two rows, I only need the number of common black columns, and a formula gives the number of subgrids. Counting the common columns costs n steps, and that's still too slow for 4.5 million pairs of rows. But it is a very simple comparison of zeros and ones. So I pack 64 columns into one number and compare them all in one step."

### Approach 1: Check the corners of every subgrid (too slow)

#### What I say out loud

> "Four loops: the top row, the bottom row, the left column and the right column. If all four corners are black, I add one."

#### Intuition

It is the definition of the problem as a program. Two rows and two columns meet in four squares:

```text
              left      right
top             1 ....... 1
                .         .
bottom          1 ....... 1        the dots may be anything
```

#### Algorithm

1. Go through all pairs of rows with `top < bottom`.
2. For each, go through all pairs of columns with `left < right`.
3. Count the case if the four corners are all `1`.

#### Why it is correct

Each subgrid has exactly one top row, one bottom row, one left column and one right column. Because of `top < bottom` and `left < right`, it comes up once. The test is the definition of "beautiful".

#### Dry run

Example 1, only the rows 2 (`11111`) and 4 (`11001`). The table lists the pairs of columns in the order of the program.

| `left`, `right` | Row 2 | Row 4 | Counted? |
|---|---|---|---|
| 1, 2 | 1, 1 | 1, 1 | yes |
| 1, 3 | 1, 1 | 1, 0 | no |
| 1, 4 | 1, 1 | 1, 0 | no |
| 1, 5 | 1, 1 | 1, 1 | yes |
| 2, 3 | 1, 1 | 1, 0 | no |
| 2, 4 | 1, 1 | 1, 0 | no |
| 2, 5 | 1, 1 | 1, 1 | yes |
| 3, 4 | 1, 1 | 0, 0 | no |
| 3, 5 | 1, 1 | 0, 1 | no |
| 4, 5 | 1, 1 | 0, 1 | no |

That is 3 of 10 for this pair of rows. There are 10 pairs of rows, so the program looks at 100 subgrids. One more counts, in the rows 2 and 3. It prints `4`.

#### Java code

```java title="Approach 1: check the corners of every subgrid (only for small n)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;

public class Main {
    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        int n = Integer.parseInt(in.readLine().trim());
        String[] grid = new String[n];
        for (int r = 0; r < n; r++) grid[r] = in.readLine().trim();
        System.out.println(allCorners(grid, n));
    }

    /** Looks at the four corners of every subgrid. */
    static long allCorners(String[] grid, int n) {
        long total = 0;
        for (int top = 0; top < n; top++) {
            for (int bottom = top + 1; bottom < n; bottom++) {
                for (int left = 0; left < n; left++) {
                    for (int right = left + 1; right < n; right++) {
                        if (grid[top].charAt(left) == '1' && grid[top].charAt(right) == '1'
                                && grid[bottom].charAt(left) == '1' && grid[bottom].charAt(right) == '1') {
                            total++;
                        }
                    }
                }
            }
        }
        return total;
    }
}
```

#### Time complexity

**O(n⁴).** There are n(n − 1)/2 pairs of rows and as many pairs of columns. For n = 3000 that is 4,498,500² ≈ 2 · 10^13 subgrids. At a rough 10^8 simple steps per second, it takes more than two days.

#### Space complexity

**O(n²)** for the grid, and nothing else.

#### The bridge to the next approach

> "For the rows 2 and 4 I tested ten pairs of columns. But I already knew the result when I saw that three columns are black in both rows. The two inner loops do nothing but count pairs of common columns. One loop can count the common columns, and the formula does the rest."

### Approach 2: Count the common columns of two rows (too slow)

#### What I say out loud

> "For each pair of rows, I go through the columns once and count those where both rows are black. If the number is c, I add c times c minus 1, divided by 2."

#### Intuition

A column can be a side of the subgrid if it is black in the top row **and** in the bottom row. All such columns are equally good, and any two of them form a subgrid. So I don't have to know which columns they are. I only need how many.

| Common columns c | 0 | 1 | 2 | 3 | 4 | 5 |
|---|---|---|---|---|---|---|
| Subgrids c(c − 1)/2 | 0 | 0 | 1 | 3 | 6 | 10 |

#### Algorithm

1. For each pair of rows, set c = 0. For each column in which both rows have a `1`, add 1 to c.
2. Add c · (c − 1) / 2 to `total`.

#### Why it is correct

Fix two rows. A beautiful subgrid with these rows is a choice of two different common columns. The number of such choices is c(c − 1)/2. Each subgrid belongs to exactly one pair of rows, so the sum over all pairs counts each one once.

#### Dry run

Example 1. The rows are `00010`, `11111`, `00110`, `11001`, `00010`.

| Rows | Common columns | c | Added | `total` |
|---|---|---|---|---|
| 1, 2 | 4 | 1 | 0 | 0 |
| 1, 3 | 4 | 1 | 0 | 0 |
| 1, 4 | none | 0 | 0 | 0 |
| 1, 5 | 4 | 1 | 0 | 0 |
| 2, 3 | 3, 4 | 2 | 1 | 1 |
| 2, 4 | 1, 2, 5 | 3 | 3 | 4 |
| 2, 5 | 4 | 1 | 0 | 4 |
| 3, 4 | none | 0 | 0 | 4 |
| 3, 5 | 4 | 1 | 0 | 4 |
| 4, 5 | none | 0 | 0 | 4 |

It prints `4`, after 10 · 5 = 50 comparisons of two squares.

#### Java code

```java title="Approach 2: count the common columns of two rows (only for small n)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;

public class Main {
    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        int n = Integer.parseInt(in.readLine().trim());
        char[][] grid = new char[n][];
        for (int r = 0; r < n; r++) grid[r] = in.readLine().trim().toCharArray();

        long total = 0;
        for (int top = 0; top < n; top++) {
            for (int bottom = top + 1; bottom < n; bottom++) {
                int c = commonColumns(grid[top], grid[bottom]);
                total += c * (c - 1) / 2;                   // choose two of the c columns
            }
        }
        System.out.println(total);
    }

    /** The number of columns in which both rows are black. */
    static int commonColumns(char[] a, char[] b) {
        int c = 0;
        for (int i = 0; i < a.length; i++) {
            if (a[i] == '1' && b[i] == '1') c++;
        }
        return c;
    }
}
```

#### Time complexity

**O(n³).** There are 4,498,500 pairs of rows, and each needs 3,000 steps. That is about 1.35 · 10^10 steps. By the rough rule, this is more than two minutes. One second is allowed.

#### Space complexity

**O(n²)** for the grid. The count itself needs O(1).

#### The bridge to the next approach

> "I'm missing a factor of about 100. The number of row pairs stays. So the comparison of two rows must get cheaper. What does it do? For each column it asks: is there a 1 here **and** a 1 there? That's the bitwise AND. And a `long` holds 64 bits. So if I store 64 columns in one `long`, a single AND answers 64 of these questions."

### Approach 3: Pack 64 columns into one number (recommended)

#### What I say out loud

> "I store each row as 47 `long` numbers, one bit per square. To compare two rows, I AND the numbers at the same place, and count the 1 bits with `Long.bitCount`. That's 47 steps instead of 3,000. In total I get about 210 million very simple steps."

#### Intuition

A list of yes/no values that is packed into the bits of numbers is called a **bit set**. The [[a13-and-or-xor|bitwise AND]] of two numbers has a 1 exactly at the places where both have a 1. So it is the row of the common columns.

```text
bit number (= column, from 0)     4 3 2 1 0

row 2    11111                    1 1 1 1 1
row 4    11001                    1 0 0 1 1
                                  ---------  AND
common                            1 0 0 1 1     three 1 bits: c = 3
```

Notice that the picture is mirrored. The first column of the text is bit 0, and in a number, bit 0 stands at the right end. This doesn't matter, because I only count. It must only be the same for all rows.

A row with 3,000 columns needs more than one `long`. Column i goes into the number i / 64, at the bit i % 64.

```mermaid title="Where the columns of one row are stored for n = 150"
flowchart LR
    R["row r, 150 columns"] --> A["row[r][0]: columns 0 to 63"]
    R --> B["row[r][1]: columns 64 to 127"]
    R --> C["row[r][2]: columns 128 to 149, 42 bits stay 0"]
```

The unused bits at the end stay 0 in every row, so they never count as common.

`Long.bitCount` returns the number of 1 bits. On common processors, the JVM replaces this call by one or a few machine instructions. That's an implementation detail, but it is the reason why this is so fast.

#### Algorithm

1. Compute `words`, the number of `long` values per row: n / 64, rounded up.
2. Read each row. For each `1` in column i, set the bit i % 64 in `row[r][i / 64]`. The expression `1L << (i % 64)` is a number with only this bit set, and `|=` adds it to the others.
3. For each pair of rows, AND all words in pairs and add up their bit counts. The sum is c.
4. Add c · (c − 1) / 2 to `total`.

#### Why it is correct

Column i has one fixed bit, the same in all rows. After the AND, this bit is 1 exactly if both rows are black in column i. So the bit counts of all words add up to the number of common black columns. It is the same c as in Approach 2, and the rest of the argument stays the same: each beautiful subgrid is one pair of rows together with two of their common columns.

**The 20-second version to say to the interviewer:**

> "A subgrid is a pair of rows plus two columns that are black in both. So for each pair of rows I need the number c of common black columns, and I add c choose 2. I store the rows as bits. The AND of two rows has a 1 for each common column. With 64 columns per step, that's 4.5 million pairs times 47 words, about 210 million steps."

#### Dry run

Example 1. Each row fits into one `long`. The bits are written with column 5 on the left and column 1 on the right.

| Rows | First row | Second row | AND | c | `total` |
|---|---|---|---|---|---|
| 1, 2 | 01000 | 11111 | 01000 | 1 | 0 |
| 1, 3 | 01000 | 01100 | 01000 | 1 | 0 |
| 1, 4 | 01000 | 10011 | 00000 | 0 | 0 |
| 1, 5 | 01000 | 01000 | 01000 | 1 | 0 |
| 2, 3 | 11111 | 01100 | 01100 | 2 | 1 |
| 2, 4 | 11111 | 10011 | 10011 | 3 | 4 |
| 2, 5 | 11111 | 01000 | 01000 | 1 | 4 |
| 3, 4 | 01100 | 10011 | 00000 | 0 | 4 |
| 3, 5 | 01100 | 01000 | 01000 | 1 | 4 |
| 4, 5 | 10011 | 01000 | 00000 | 0 | 4 |

The values of c are the same as in Approach 2. But there are 10 AND operations now instead of 50 comparisons.

#### Java code

```java title="Approach 3: pack 64 columns into one number (recommended)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;

public class Main {
    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        int n = Integer.parseInt(in.readLine().trim());
        int words = (n + 63) / 64;                          // 64 columns fit into one long
        long[][] row = new long[n][words];
        for (int r = 0; r < n; r++) {
            String line = in.readLine().trim();
            for (int i = 0; i < n; i++) {
                if (line.charAt(i) == '1') row[r][i / 64] |= 1L << (i % 64);
            }
        }

        long total = 0;
        for (int top = 0; top < n; top++) {
            for (int bottom = top + 1; bottom < n; bottom++) {
                int c = commonColumns(row[top], row[bottom]);
                total += c * (c - 1) / 2;                   // choose two of the c columns
            }
        }
        System.out.println(total);
    }

    /** The number of columns in which both rows are black, 64 columns per step. */
    static int commonColumns(long[] a, long[] b) {
        int c = 0;
        for (int w = 0; w < a.length; w++) c += Long.bitCount(a[w] & b[w]);
        return c;
    }
}
```

`c * (c - 1) / 2` is computed in `int`. The largest c is 3,000, so the product is at most 8,997,000. Only the sum needs a `long`.

#### Time complexity

**O(n³ / 64).** There are n(n − 1)/2 pairs of rows, and ⌈n / 64⌉ words per pair. For n = 3000 that is 4,498,500 · 47 = 211,429,500 steps. Reading the grid costs n² = 9 million steps.

By the rough rule of 10^8 simple steps per second, that would be about two seconds. But one step here is only an AND, a bit count and an addition on neighbouring numbers. I measured the whole program on my laptop with JDK 17, from start to end, with a random grid of the largest size. It took about 0.56 seconds in each of three runs. So it fits, but not with a huge reserve.

In theory, 64 is a constant, and this is still O(n³). In practice, this constant is the difference between two minutes and one second.

#### Space complexity

**O(n² / 64)** `long` values: 3,000 · 47 = 141,000 numbers, about 1.1 MB. The text of the grid is not kept.

#### The bridge to the next approach

> "This is the solution I'd give. It always takes the same time, no matter how the grid looks. If there are only a few black squares, that's wasteful: I compare thousands of empty rows. Then it can be better to look only at the black squares."

### Alternative: Remember pairs of columns, for grids with few black squares

#### What I say out loud

> "I turn the view round. For each row, I list all pairs of its black columns. For each pair I count how many rows had it before. Each earlier row with the same pair gives one subgrid, with the current row at the bottom."

#### Intuition

Approach 3 fixes two rows and counts columns. Here I fix two columns and count rows. I keep a table with one counter for each pair of columns.

```text
row 2: 11111  ->  pairs 1-2 1-3 1-4 1-5 2-3 2-4 2-5 3-4 3-5 4-5
row 3: 00110  ->  pair  3-4     seen once before:   1 subgrid
row 4: 11001  ->  pairs 1-2 1-5 2-5   each once:    3 subgrids
```

A row with few black squares has few pairs. A row with 50 black squares has 1,225 of them, but a row with 3,000 has about 4.5 million.

#### Algorithm

1. Make a table `rowsWith` with n · n counters, all 0.
2. For each row, collect its black columns from left to right.
3. For each pair i < j of them: add `rowsWith[i][j]` to the answer, then increase this counter by 1.

#### Why it is correct

**Invariant:** before a row is handled, `rowsWith[i][j]` is the number of rows above it that are black in both columns i and j.

A beautiful subgrid has one bottom row and one pair of columns. When the program handles this bottom row and this pair, the counter contains the top row of the subgrid. So each subgrid is counted exactly once, together with its bottom row. The counter is read before it is increased. So a row is never paired with itself.

#### Dry run

Example 1.

| Row | Black columns | Pairs, and how often they were seen before | Added | `total` |
|---|---|---|---|---|
| 1 | 4 | none | 0 | 0 |
| 2 | 1, 2, 3, 4, 5 | ten pairs, all 0 | 0 | 0 |
| 3 | 3, 4 | 3-4: 1 | 1 | 1 |
| 4 | 1, 2, 5 | 1-2: 1, 1-5: 1, 2-5: 1 | 3 | 4 |
| 5 | 4 | none | 0 | 4 |

It prints `4` after 14 steps in the inner loop.

#### Java code

```java title="Alternative: remember pairs of columns (only for small or nearly white grids)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;

public class Main {
    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        int n = Integer.parseInt(in.readLine().trim());
        int[][] rowsWith = new int[n][n];                   // rowsWith[i][j] = rows so far with both i and j black
        int[] black = new int[n];                           // the black columns of the current row
        long total = 0;
        for (int r = 0; r < n; r++) {
            String line = in.readLine().trim();
            int size = 0;
            for (int i = 0; i < n; i++) {
                if (line.charAt(i) == '1') black[size++] = i;
            }
            total += addPairs(rowsWith, black, size);
        }
        System.out.println(total);
    }

    /** Uses this row as the bottom row: counts the matching rows above, then adds the row itself. */
    static long addPairs(int[][] rowsWith, int[] black, int size) {
        long found = 0;
        for (int a = 0; a < size; a++) {
            int[] count = rowsWith[black[a]];
            for (int b = a + 1; b < size; b++) found += count[black[b]]++;
        }
        return found;
    }
}
```

#### Time complexity

**O(n² + P)**, where P is the number of pairs of black squares in the same row, added up over all rows. If each row has b black squares, P is n · b(b − 1)/2.

- b = 60 of 3,000: about 5.3 million steps. That is 40 times fewer than in Approach 3.
- All black: 3,000 · 4,498,500 ≈ 1.35 · 10^10 steps, as slow as Approach 2.

Half black is already too much: on the random grid from above, this program made about 3.4 billion steps and took 2.5 seconds on my laptop.

#### Space complexity

**O(n²)**: 9 million `int` counters, or 36 MB. Half of the table is never used, because i < j.

## 5. Comparison table

n = number of rows and columns, P = number of pairs of black squares that lie in the same row. No approach depends on chance.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Check the corners of every subgrid | O(n⁴) | O(n⁴) | O(1) besides the grid |
| 2. Count the common columns of two rows | O(n³) | O(n³) | O(1) besides the grid |
| 3. Pack 64 columns into one number | O(n³ / 64) | O(n³ / 64) | O(n² / 64) numbers |
| Alternative: remember pairs of columns | O(n² + P) | O(n³), if nearly all squares are black | O(n²) |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Check the corners of every subgrid | The definition as a program | 2 · 10^13 checks | As a reference for tests |
| 2. Count the common columns | Contains the main idea, very easy to write | 100 times too slow | For n up to a few hundred |
| 3. Pack 64 columns | Same idea, about 64 times fewer steps, little memory | Bit operations must be explained; still cubic | The answer in an interview |
| Alternative: pairs of columns | Very fast if few squares are black; reads the grid row by row | Slow and with a large table if many are black | If each row has far fewer than n / 8 black squares |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 3. Present Approach 2 first in two sentences, because it contains the counting idea. Then say that only the innermost loop has to get cheaper.

**Is it optimal?** Not in theory. With fast matrix multiplication, one can get below n³: the numbers of common columns for all pairs of rows are the entries of the grid multiplied by its own mirrored version. Such methods are not practical for n = 3000 in an interview. For this limit, the bit set is what the task aims at.

**When another one is better in practice:** the alternative, for grids with few black squares. The two inner loops have equal numbers of steps at about b²/2 = n²/128, which means b = n/8 black squares per row. A step in the large table is more expensive, so the real border is lower.

**Where to stop:** after Approach 3. Tricks such as handling several rows together or using threads can save a constant factor, but not the idea.

## 7. Interview script: code it and test it

### What I say while coding

> "`(n + 63) / 64` is n divided by 64, rounded up. For n = 5 it gives 1, for n = 65 it gives 2."

> "Column i is in the word i / 64, at the bit i % 64."

> "`1L`, not `1`. With a plain `1`, the shift works on 32 bits only, and the columns from 32 on would end up at wrong places."

> "I start `bottom` at `top + 1`, so that no row is compared with itself and no pair comes twice."

> "c is at most 3,000, so c times c minus 1 fits in an `int`. The total can be 2 · 10^13, so that one is a `long`."

> "I read each row as one line of text. `readLine` on a `BufferedReader` is fast enough for 9 million characters."

### Testing out loud

**A normal case, Example 1:** the ten values of c are 1, 1, 0, 1, 2, 3, 1, 0, 1, 0. Only 2 and 3 add something: 1 + 3. It prints `4`. Correct.

**n = 1:** the loop over `bottom` never runs. It prints `0`. Correct.

**n = 2, all black:** one pair of rows with c = 2. It prints `1`. Correct.

**No black square, n = 3:** all words are 0. It prints `0`. Correct.

**Only one common column, `111`, `100`, `100`:** each pair of rows has c = 1, and 1 · 0 / 2 = 0. It prints `0`. Correct.

**Only the four corners, n = 4, `1001`, `0000`, `0000`, `1001`:** the rows 1 and 4 have c = 2. It prints `1`. Correct.

**n = 65, all black:** two words per row, with 64 bits and 1 bit. c = 65 for each pair, so the answer is (65 · 64 / 2)² = 2,080². It prints `4326400`. Correct.

**n = 3000, all black:** the answer is 4,498,500², and the program prints `20236502250000`. Correct.

**Official tests:** all programs on this page pass the 2 CSES tests stored with this site. They have n = 5 and n = 10, so they say nothing about speed. My own tests compare with a count over pairs of columns, for random grids up to n = 1000, and for a nearly white grid with n = 3000.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 3 min | Only corners count, size of the answer |
| By hand | 4 min | Two rows, common columns, c(c − 1)/2 |
| Cubic solution | 5 min | Loops, number of steps, why it's too slow |
| Bits | 8 min | One bit per square, AND, bit count, several words |
| Code | 8 min | Reading into bits, two loops, one helper |
| Test | 5 min | Example 1, n = 1, n = 65 |
| Challenges and follow-ups | 10 min | Overflow, few black squares, rectangles |
| Reserve | 2 min | |

**Where the time should go:** into the step from "count subgrids" to "count common columns". The bits come after that and are a technical detail.

**If you get stuck:**

1. Write two rows below each other and count by hand. Notice what you count.
2. If you have the cubic solution and no idea how to go on, compute the missing factor. A factor between 10 and 100 often points to bits.
3. If the bit operations confuse you, write the code for n ≤ 64 with one `long` per row first. Then add the loop over the words.

## 9. Interviewer challenges

### About the running time

#### Your solution is still cubic. Why do you call it fast enough?

**What they are testing:** whether you can judge constant factors with numbers and not only with O-notation.

**How to reason:** compute the number of steps for the largest input, and say what one step does.

**What I say:** "It's 4.5 million pairs of rows times 47 words, about 211 million steps. A step is one AND, one bit count and one addition, and the numbers lie next to each other in memory. On my machine, the whole program took a bit more than half a second. Without the bits, it would be 13.5 billion steps. O-notation hides this factor of 64, but the clock doesn't."

**Nuance:** if n were 30,000, the bit set would need about 2 · 10^11 steps, and it would be too slow again. A constant factor moves the limit, but it doesn't remove it.

#### Could you compare columns instead of rows? Would it be faster?

**What they are testing:** whether you see the symmetry of the problem.

**How to reason:** what happens to a subgrid if you mirror the grid along its diagonal?

**What I say:** "A subgrid stays a subgrid if I swap rows and columns, so the answer is the same. For a square grid, the work is the same too. For a grid with R rows and C columns, the work is about R²/2 · C/64. So the pairs should come from the shorter side, and the longer side should be packed into bits."

**Nuance:** for 100 rows and 100,000 columns that's about 4,950 · 1,563 ≈ 7.7 million steps. The other way round it would be 5 · 10^9 pairs of columns.

### About the numbers

#### Where can an overflow happen?

**What they are testing:** whether you check the types with the largest input.

**How to reason:** look at c, at the product, at the sum, and at the shift.

**What I say:** "c is at most 3,000, and the product is below 9 million. Both fit in an `int`. The sum doesn't: for an all-black grid, an `int` breaks from n = 305 on. I tried it: the program prints −2145717696 there. And the shift must use `1L`. With `1 << (i % 64)`, a grid of 32 black rows and columns gives 999936 instead of 246016."

**Nuance:** the reason for the second number: `1 << 31` is a negative `int`. When it's changed to a `long`, all upper 32 bits become 1 too. So each row seems to have 64 black columns, and 496 pairs of rows times 64 · 63 / 2 is 999,936.

## 10. Follow-up questions the interviewer might ask

**"I only want to know whether there is at least one beautiful subgrid."**
Then stop at the first pair of rows with c ≥ 2. Even better is the alternative with a yes/no mark per pair of columns: as soon as a pair comes up for the second time, the answer is yes. There are only n(n − 1)/2 pairs of columns, so this must end after O(n²) steps. [[cses-corner-subgrid-check|Corner Subgrid Check]] asks this for each letter. O(n²) time and space.

**"Each square has one of k colours, and all four corners must have the same colour."**
Make one bit set per colour, and add up the counts of all colours. O(k · n³ / 64) time and O(k · n² / 64) space.

**"The grid is not a square."**
With R rows and C columns, swap them if R > C. O(R² · C / 64) time and O(R · C / 64) space.

**"One square changes its colour, and I want the new answer."**
Only subgrids with a corner in this square change. Let the square be in row r. For each other row that is black in the same column, count the common columns with row r without the changed one. Add or subtract these numbers. O(n · n / 64) time per change.

**"The rows arrive one after another, and I want the count after each row."**
Keep the bit rows so far. Compare each new row with all earlier ones and add the results. The skeleton in section 13 works like that. O(r · n / 64) time for row number r, O(n² / 64) space in total.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Counting rectangles directly.** The number of subgrids can be 2 · 10^13. Any method that adds 1 for each of them is too slow.
- **Using c / 2 as the number of pairs.** That is the number of pairs without a shared column. For Example 2, c is 3 for each pair of rows. With c / 2 the program prints `3` instead of `9` (verified).
- **Thinking that the inside matters.** Filled subgrids are a different task, see [[cses-filled-subgrid-count-ii|Filled Subgrid Count II]].
- **Calling O(n³) hopeless without computing.** With a factor of 1/64 and simple steps, 3,000 rows are possible.

### Implementation mistakes

> [!MISTAKE] Writing `1 << (i % 64)`
> The `1` is an `int`. Its shift distance is taken modulo 32, so column 32 lands on the bit of column 0. The program is right for all grids with up to 31 columns, and so for both examples. For 32 black rows and columns it prints `999936` instead of `246016` (verified). Write `1L`.

- **`int total`.** An all-black grid with n = 305 gives −2145717696 (verified). For n = 304 it is still right.
- **Starting `bottom` at `top`.** Then each row is paired with itself. Example 1 gives `18` instead of `4` (verified).
- **`n / 64` words.** For n = 5 that is 0, and the program stops with an `ArrayIndexOutOfBoundsException` (verified). Round up.
- **Reading a row as a number.** `00010` would lose its zeros, and 3,000 digits fit into no number type.

## 12. Pattern recognition

**The pattern:** fix two rows, reduce the question to a count over the columns, and make this count fast with a bit set.

**Signals in the problem statement:**

- A yes/no value per square.
- A figure that is fixed by two rows and two columns.
- n around 2,000 to 5,000 with a cubic solution: n³ / 64 fits, n³ doesn't.
- The inner loop asks "both?", "one of them?" or "different?" for each place. These are AND, OR and XOR.

**Related problems in this list:**

- [[cses-corner-subgrid-check|Corner Subgrid Check]]: the same figure with letters, and only yes or no. That allows an O(n²) idea for each letter.
- [[cses-hamming-distance|Hamming Distance]]: compares all pairs of strings with XOR and a bit count.
- [[cses-reachable-nodes|Reachable Nodes]]: bit sets that are joined with OR along a graph.
- [[cses-filled-subgrid-count-i|Filled Subgrid Count I]]: here the inside of the subgrid matters, and the solution is a completely different one.
- [[cses-border-subgrid-count-ii|Border Subgrid Count II]]: also starts by fixing two rows.

**Takeaway:** if two rows are fixed and the inner loop compares yes/no values, pack them into bits and do 64 comparisons at once.

## 13. 60-second revision card

**Key insight:** two rows with c common black columns contain c(c − 1)/2 beautiful subgrids. The AND of two bit rows gives c, 64 columns at a time.

**Invariant:** bit i % 64 of word i / 64 is 1 in row r exactly if the square (r, i) is black.

**Complexity:** O(n³ / 64) time, about 211 million steps for n = 3000. O(n² / 64) numbers of memory.

**Code skeleton:**

```java title="Corner Subgrid Count with bit rows"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;

public class Main {
    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        int n = Integer.parseInt(in.readLine().trim());
        long[][] row = new long[n][(n + 63) / 64];
        long total = 0;
        for (int r = 0; r < n; r++) {
            String line = in.readLine().trim();
            for (int i = 0; i < n; i++) {
                if (line.charAt(i) == '1') row[r][i / 64] |= 1L << (i % 64);
            }
            for (int above = 0; above < r; above++) {
                int c = 0;
                for (int w = 0; w < row[r].length; w++) c += Long.bitCount(row[r][w] & row[above][w]);
                total += c * (c - 1) / 2;
            }
        }
        System.out.println(total);
    }
}
```

**Main traps:**

- `1L << …`, never `1 << …`.
- `long total`.
- Round the number of words up.
- c(c − 1)/2, not c / 2.

**What to say in one breath:** "A subgrid is two rows and two columns that are black in both rows. So for each pair of rows I count the common black columns c and add c choose 2. I store the rows as bits, so an AND and a bit count handle 64 columns at once. That's 4.5 million pairs times 47 words, about 210 million simple steps. The sum is a `long`."
