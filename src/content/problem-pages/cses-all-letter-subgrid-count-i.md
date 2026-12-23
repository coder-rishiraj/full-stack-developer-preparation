---
problemId: cses-all-letter-subgrid-count-i
title: All Letter Subgrid Count I
source: cses
sourceUrl: https://cses.fi/problemset/task/3415
difficulty: hard
patterns: [counting, grid-dp, two-pointers]
relatedLessons: [a11-grid-dp, a2-sliding-window, a2-two-pointers, a2-matrix, a13-bitmasking, a14-deriving-optimization]
companies: []
timeToSolve: 40
---

## 1. Problem restatement

You get a square grid with n rows and n columns. Each cell holds one of the first k uppercase letters. Look at all square parts of the grid: some neighbouring rows and equally many neighbouring columns. Call a square **complete** if each of the k letters occurs in it at least once. Print the number of complete squares.

**Example 1** (the CSES example)

- Input: `5 3`, then the rows `ABBBC`, `BBBBC`, `BCAAA`, `AAAAA`, `AAAAA`
- Output: `15`
- Why: the smallest complete squares have size 2, for example rows 1 to 2 and columns 1 to 2 with `BB` above `CA`, counted from 0. The whole grid is complete too.

**Example 2** (an extra example)

- Input: `3 2`, then the rows `AAB`, `AAA`, `AAA`
- Output: `2`
- Why: the only B is in the top right corner. The square of size 2 in this corner is complete, and so is the whole grid. The single cell with B has no A.

**What the problem statement guarantees**

- 1 ≤ n ≤ 3000 and 1 ≤ k ≤ 26.
- The letters are the first k uppercase letters.
- Time limit: 1 second (memory limit 512 MB).

## 2. Practice first: try it before reading on

If you have not solved this yet, stop here and try. The final program is short, but it needs two observations, one after the other.

**How to practise**

1. Set a timer for 40 minutes and talk out loud.
2. Choose a cell in the last row of Example 1. Which squares with this bottom right corner are complete, and which are not?
3. Do the same for only one letter: how large must the square be to contain a B?
4. Say a first solution, and estimate its steps for n = 3000. What happens if one letter is missing?
5. Write a solution for n = 3000 and k = 26, and test it with both examples.

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> If a square is complete, what about a larger square that contains it? For a fixed bottom right corner, which single number do you need to know?

> [!HINT] Hint 2: the kind of tool you need
> Treat each letter alone. For one letter and one cell, ask for the smallest square that ends there and contains the letter. Find this number from the numbers of the neighbouring cells, going row by row.

> [!HINT] Hint 3: almost the whole plan
> If the cell holds the letter, the number is 1. Otherwise it is 1 plus the smallest number of the cell above, the cell to the left and the diagonal cell. Outside the grid, use a number that is too large. A complete square must be large enough for every letter, so take the largest of the k numbers. All sizes from there up to the edge of the grid are complete.

**Check yourself before revealing the walkthrough**

- [ ] Example 1 gives 15, and Example 2 gives 2
- [ ] If a letter of the first k is missing in the grid, the answer is 0
- [ ] With k = 1, every square counts
- [ ] The rows `AB`, `BB` with k = 2 give 1
- [ ] The number of steps does not depend on how the letters are placed

## 3. Interview script: understand the problem (≈4 min)

**Me:** I count the squares that contain all k letters. May a letter occur several times?

**Interviewer:** Yes. At least once is enough.

**Me:** What if one of the first k letters isn't in the grid at all?

**Interviewer:** What would you answer then?

**Me:** No square can be complete, so 0. The statement doesn't exclude it. And with k = 1, every square is complete, even a single cell. For n = 3000 that's 9,004,500,500 squares, so I need `long`.

**Interviewer:** Fine. How do you go about it?

**Me:** I sort the squares by their bottom right corner, and try all sizes for one corner. Let me take the last cell of Example 1.

```text
        c=0  1  2  3  4
r=0       A  B  B  B  C
r=1       B  B  B  B  C
r=2       B  C  A  A  A
r=3       A  A  A  A  A
r=4       A  A  A  A [A]   <- bottom right corner (4, 4)

size    letters in the square     complete?
1       A                         no
2       A                         no
3       A                         no
4       A, B, C                   yes
5       A, B, C                   yes      -> 2 squares
```

**Me:** First "no", then "yes", and it can't change back. A larger square with the same corner contains the smaller one, so it has all its letters. So one number is enough for each corner: the smallest complete size.

**Interviewer:** Is that like the problem where all letters are equal?

**Me:** It's the opposite direction. There, a good square contains only good squares. Here, a good square makes all larger ones good.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| n ≤ 3000 | 9 million cells. A loop over the size at each cell is too much. |
| k ≤ 26 | Small. About k steps per cell are 2.3 · 10^8 simple steps, which is possible if the steps are cheap. 26 letters also fit into the bits of an `int`. |
| The letters are the first k uppercase letters | `letter - 'A'` is a number from 0 to k − 1. |
| Time limit 1 s | The input has 9 MB, so I read whole lines. |
| Memory limit 512 MB | A table with k numbers per cell would need 26 · 36 MB = 936 MB. So I can't store everything. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| A letter may occur several times | I only ask whether it occurs, not how often. |
| A missing letter means the answer 0 | My "not found" value must be larger than any size. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| Overlapping squares all count | The statement asks for the number of subgrids, and the example fits. |
| The lines contain only the n letters | I still call `trim()`, in case a line ends with a space or a carriage return. |

### Edge cases I will keep in mind

- n = 1 with k = 1 gives 1, and n = 1 with k = 2 gives 0.
- k = 1: every square is complete.
- A letter is missing in the whole grid.
- The missing letter is only at the diagonal neighbour: `AB`, `BB`.
- Two letters in opposite corners: `ABA`, `AAA`, `AAC`. Only the whole grid is complete.
- The largest answer: n = 3000 with k = 1.

## 4. Think out loud: from first idea to best solution

> "One number per corner decides everything: the smallest complete size. I can find it by growing a square, which is slow if a letter is far away. I can slide a square along a diagonal, so that I don't start again for each corner. Or I ask the question for each letter alone. Then neighbouring cells can help each other, and I need only the largest of the k answers."

Rows and columns are counted from 0. The bottom right corner (r, c) allows the sizes 1 to min(r, c) + 1.

### Approach 1: Check every square from scratch (too slow)

#### What I say out loud

> "For each corner and each size, I go through all cells of the square and mark the letters I see. If I've marked k different letters, the square is complete."

#### Intuition

It is the definition as a program. The marks are an array of k `boolean` values, and a counter tells me how many different letters there are.

#### Algorithm

1. Read the grid.
2. For each cell (r, c) and each size from 1 to min(r, c) + 1: read all cells of the square. When a letter is seen for the first time, add one to `different`.
3. If `different` is k, count the square.
4. Print the count.

#### Why it is correct

Each square has one bottom right corner and one size, so it is checked once. All letters in the grid are among the first k, so k different letters means all of them.

#### Dry run

Example 1, corner (4, 4).

| Size | Rows and columns | Cells read | Different letters | Complete squares so far |
|---|---|---|---|---|
| 1 | 4 to 4 | 1 | 1 | 0 |
| 2 | 3 to 4 | 4 | 1 | 0 |
| 3 | 2 to 4 | 9 | 1 | 0 |
| 4 | 1 to 4 | 16 | 3 | 1 |
| 5 | 0 to 4 | 25 | 3 | 2 |

These are 55 cells for one corner. The whole grid needs 259, and the program prints `15`.

#### Java code

```java title="Approach 1: check every square from scratch (only for small n)"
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

        long good = 0;
        for (int r = 0; r < n; r++) {
            for (int c = 0; c < n; c++) {                   // (r, c) = the bottom right corner
                for (int size = 1; size <= Math.min(r, c) + 1; size++) {
                    if (allLetters(grid, r, c, size, k)) good++;
                }
            }
        }
        System.out.println(good);
    }

    /** Does the square with this bottom right corner and size contain all k letters? */
    static boolean allLetters(String[] grid, int r, int c, int size, int k) {
        boolean[] seen = new boolean[k];
        int different = 0;
        for (int i = r - size + 1; i <= r; i++) {
            for (int j = c - size + 1; j <= c; j++) {
                int letter = grid[i].charAt(j) - 'A';
                if (!seen[letter]) different++;
                seen[letter] = true;
            }
        }
        return different == k;
    }
}
```

#### Time complexity

**O(n⁵ + n³ · k).** There are about n³/3 squares, and each one is read completely, whatever the letters are. For each one, an array with k places is made as well. I counted 350,336,680 cells for n = 100. For n = 3000 the same sum gives about 8 · 10^15, which is more than two years at a rough 10^8 simple steps per second.

#### Space complexity

**O(k)** besides the stored grid.

#### The bridge to the next approach

> "Two things are wasted. After size 4 was complete, I still read all 25 cells for size 5, although I know the answer. And size 4 reads the nine cells of size 3 again. So the square should grow, keep its letters, and stop as soon as it's complete. The larger sizes are then counted with one subtraction."

### Approach 2: Let the square grow until it is complete (too slow)

#### What I say out loud

> "I start with the corner cell and add one row on top and one column on the left at a time. I collect the letters in a bit mask. When all k bits are set, I have the smallest complete size s. The largest size that fits is min(r, c) + 1. So this corner has largest − s + 1 complete squares."

#### Intuition

A **bit mask** is a number whose binary digits are used as yes-or-no marks. Digit 0 stands for A, digit 1 for B, digit 2 for C. `1 << x` is the number with only digit x set, and `|=` adds this mark and keeps the others. All k letters together are `(1 << k) - 1`, for k = 3 the binary number 111.

```text
corner (4, 4)       size 4 needs the cells marked n

B B B C             n n n n        row 1: B B B C    adds B and C
C A A A             n o o o        column 1, below: C A A
A A A A             n o o o
A A A A             n o o o        letters: 001 -> 111, complete
```

#### Algorithm

1. Read the grid.
2. For each corner (r, c): start with no letters and size 0.
3. While letters are missing and a larger square fits: add the letters of the new row and the new column, and increase the size.
4. If all letters are there, this size is the smallest complete one. Add `largest - size + 1` to the answer.
5. If not, nothing is added. The method returns `largest + 1` in this case, so the same formula gives 0.

#### Why it is correct

- **Growing:** the square of the next size consists of the old square and the new cells. So the mask always holds exactly the letters of the current square.
- **Larger squares:** each larger square with this corner contains the smallest complete one, so it has all letters. Each smaller one was not complete, or the loop would have stopped earlier.

#### Dry run

Example 1, corner (4, 4). The largest size is 5.

| New row and column | Cells read | Letters, as C B A | Size after |
|---|---|---|---|
| 4 and 4 | 1 | 001 | 1 |
| 3 and 3 | 3 | 001 | 2 |
| 2 and 2 | 5 | 001 | 3 |
| 1 and 1 | 7 | 111: stop | 4 |

The corner adds 5 − 4 + 1 = 2 squares, after reading 16 cells instead of 55. The whole grid needs 122 instead of 259.

#### Java code

```java title="Approach 2: let the square grow (only for small n)"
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

        long good = 0;
        for (int r = 0; r < n; r++) {
            for (int c = 0; c < n; c++) {
                int largest = Math.min(r, c) + 1;           // a larger square leaves the grid
                good += largest - smallest(grid, r, c, k) + 1;
            }
        }
        System.out.println(good);
    }

    /** The size of the smallest square ending at (r, c) with all k letters, or one more than fits. */
    static int smallest(String[] grid, int r, int c, int k) {
        int all = (1 << k) - 1, seen = 0;                   // bit x of seen is 1: letter x was found
        int size = 0;
        while (seen != all && size <= Math.min(r, c)) {
            int top = r - size, left = c - size;            // the row and the column that are new
            for (int j = left; j <= c; j++) seen |= 1 << (grid[top].charAt(j) - 'A');
            for (int i = top + 1; i <= r; i++) seen |= 1 << (grid[i].charAt(left) - 'A');
            size++;
        }
        return seen == all ? size : size + 1;
    }
}
```

#### Time complexity

**O(n⁴)** in the worst case. If a letter is missing or far away, every square grows to the edge of the grid. For n = 200 with a missing letter I counted 269,346,700 cells, about n⁴/6. For n = 3000 that would be about 1.35 · 10^13, more than a day at a rough 10^8 steps per second.

With random letters, a small square is complete already, and then this is fast. But one rare letter is enough to make it slow.

#### Space complexity

**O(1)** besides the grid.

#### The bridge to the next approach

> "The corner (4, 4) read the cells of rows 1 to 4. The corner (3, 3) had read most of them before. If I go along a diagonal from one corner to the next, the square overlaps the previous one almost completely. So I shouldn't start again. I should add the new border and remove the old one."

### Approach 3: Slide a square along each diagonal (too slow)

#### What I say out loud

> "I take the squares whose top left and bottom right corners are both on one diagonal. On this line, a square is a range from–to. When `to` moves on, I add a row and a column. While the square is complete, I remove the first row and the first column. All starts that I've passed give complete squares for this `to`."

#### Intuition

Along a diagonal, the problem looks like a problem on a line: count the ranges that contain all letters. For that there is a known tool, a **[[a2-sliding-window|sliding window]]** with two ends that only move forward. The only difference is that adding or removing one position means adding or removing an L-shaped border.

```text
to moves from 2 to 3           from moves from 0 to 1

o o o +                        - - - o
o o o +                        - o o o
o o o +                        - o o o
+ + + +                        - o o o

+ = cells to add               - = cells to remove
```

For removing, a mask is not enough. If I remove one B, there may be another B left. So I count how often each letter occurs, and keep the number of letters that occur at all.

#### Algorithm

1. Read the grid. Handle each of the 2n − 1 diagonals alone, with empty counts and `from = 0`.
2. For each position `to` on the diagonal: add the new last row and last column of the square `from..to`.
3. While the square is complete: remove its first row and first column, and increase `from` by 1.
4. Now the starts 0 to `from - 1` are complete together with `to`. Add `from` to the answer.

#### Why it is correct

**Invariant:** after step 3, the square `from..to` is not complete, and every square with a smaller start and the same end is complete.

- The loop ends only when the square is not complete. For `from = to + 1` the square is empty, so the loop stops there at the latest, because k is at least 1.
- Each start that was passed made a complete square with this end or an earlier one. A later end only makes the square larger, so it stays complete. So `from` never has to go back.
- Every start from `from` on gives a smaller square inside one that isn't complete.

Each square has its two corners on exactly one diagonal, so it is counted once.

#### Dry run

Example 1, the main diagonal with the cells (0, 0) to (4, 4). The counts are given as A, B, C.

| `to` | Counts after adding | Removed starts | Counts after removing | `from` | Added to the answer | Sum |
|---|---|---|---|---|---|---|
| 0 | 1, 0, 0 | | | 0 | 0 | 0 |
| 1 | 1, 3, 0 | | | 0 | 0 | 0 |
| 2 | 2, 6, 1: complete | 0 | 1, 2, 1: still complete | 1 | | |
| | | 1 | 1, 0, 0 | 2 | 2 | 2 |
| 3 | 4, 0, 0 | | | 2 | 2 | 4 |
| 4 | 9, 0, 0 | | | 2 | 2 | 6 |

For `to` = 4, the starts 0 and 1 are the squares of size 5 and 4. That is the result from before. The other diagonals give 3, 2, 0, 0 to the right and 2, 2, 0, 0 below. Together 15.

The whole grid needs 105 steps of adding or removing a cell.

#### Java code

```java title="Approach 3: slide a square along each diagonal"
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

        long good = 0;
        for (int c = 0; c < n; c++) good += slide(grid, 0, c, k);   // diagonals that start in the first row
        for (int r = 1; r < n; r++) good += slide(grid, r, 0, k);   // and those that start in the first column
        System.out.println(good);
    }

    /** Counts the good squares whose corners are on the diagonal that starts at (r0, c0). */
    static long slide(String[] grid, int r0, int c0, int k) {
        int length = grid.length - Math.max(r0, c0);
        int[] times = new int[k];                           // times[x] = letter x in the square from..to
        int different = 0, from = 0;
        long good = 0;
        for (int to = 0; to < length; to++) {
            for (int i = from; i <= to; i++) {              // add the new last row and last column
                if (times[grid[r0 + to].charAt(c0 + i) - 'A']++ == 0) different++;
                if (i < to && times[grid[r0 + i].charAt(c0 + to) - 'A']++ == 0) different++;
            }
            while (different == k) {                        // good: remove the first row and first column
                for (int i = from; i <= to; i++) {
                    if (--times[grid[r0 + from].charAt(c0 + i) - 'A'] == 0) different--;
                    if (i > from && --times[grid[r0 + i].charAt(c0 + from) - 'A'] == 0) different--;
                }
                from++;
            }
            good += from;                                   // the starts 0 to from - 1 are good for this end
        }
        return good;
    }
}
```

#### Time complexity

**O(n³ + n · k).** On a diagonal of length L, each cell of its L × L square is added at most once and removed at most once. So there are at most 2L² steps. Over all diagonals the sum of L² is about 2n³/3. With a missing letter nothing is removed, and I counted 5,333,400 steps for n = 200. For n = 3000 this case needs about 1.8 · 10^10 steps, and the upper limit is twice that. This is several minutes at a rough 10^8 steps per second.

The worst case no longer depends on k, apart from the counts that are set up for each diagonal.

#### Space complexity

**O(k)** for the counts, besides the grid.

#### The bridge to the next approach

> "Each move costs a whole border, up to 6000 cells. The trouble is that I ask for all letters at the same time. For the set of letters, a cell can't tell its neighbour much with one number. But for one single letter it can: how large must a square be to reach this letter? If the neighbour needs size 5, I need at most size 6. So let me solve it per letter, and put the k answers together at the end."

### Approach 4: One small table per letter (recommended)

#### What I say out loud

> "For each cell and each letter x, `need` is the size of the smallest square that ends in the cell and contains x. If the cell itself is x, that's 1. Otherwise it's one plus the minimum of the three neighbours above, left and diagonal. For all letters together, I need the largest of the k values. From this size up to the edge of the grid, everything is complete."

#### Intuition

Take the letter B in Example 1. This is the table for B. A dot means that no square with this corner reaches a B, wherever it is in the part above and to the left.

```text
grid                need for B

A B B B C           . 1 1 1 2
B B B B C           1 1 1 1 2
B C A A A           1 2 2 2 2
A A A A A           2 2 3 3 3
A A A A A           3 3 3 4 4
```

Look at the last cell, with the value 4. Its neighbours have 3 above, 4 to the left and 3 diagonally. The minimum is 3, so size 4 is enough here. Why? A square of size 4 is made of three squares of size 3 and the corner cell:

```text
diagonal       above          left           with the corner

D D D .        . U U U        . . . .        * * * *
D D D .        . U U U        L L L .        * * * *
D D D .        . U U U        L L L .        * * * *
. . . .        . . . .        L L L .        * * * X
```

If the letter is anywhere in the large square, it is in X or in one of the three smaller squares. So one of them must contain it. This is the same picture as in [[cses-filled-subgrid-count-i|Filled Subgrid Count I]], with one difference. There, **all three** squares had to be good. Here **one** of them is enough. Both times this leads to the minimum.

Now I put the letters together. For Example 1:

```text
need for A        need for C        largest of the three
1 2 3 4 5         . . . . 1         . . . . 5
2 2 3 4 5         . . . . 1         . . . . 5
3 3 1 1 1         . 1 2 3 2         . 3 2 3 2
1 1 1 1 1         . 2 2 3 3         . 2 3 3 3
1 1 1 1 1         . 3 3 3 4         . 3 3 4 4

sizes that fit    complete squares
1 1 1 1 1         0 0 0 0 0
1 2 2 2 2         0 0 0 0 0
1 2 3 3 3         0 0 2 1 2
1 2 3 4 4         0 1 1 2 2
1 2 3 4 5         0 0 1 1 2         together 15
```

Notice the value 5 in the top right corner, for a cell where only size 1 fits. The A is in the same row, four cells to the left. A square of size 5 would leave the grid at the top. So the value isn't wrong, but it is larger than the size that fits, and nothing is counted.

**Memory.** A full table has n² · k numbers, which is 936 MB for the largest input. But a cell reads only from its own row and the row above. So I keep k numbers per column, and overwrite them from left to right. The old value is saved as the diagonal value for the next column.

#### Algorithm

1. Make an array `need` with k places for each column, filled with n. This stands for the row above the grid.
2. For each row, read the line. Fill `diagonal` and `left` with n, because there is nothing to the left of the grid.
3. For each column and each letter x: the old `need` is the value `up`. The new value is 1 if the cell holds x, otherwise 1 + min(`diagonal[x]`, `up`, `left[x]`). Store it, and move `up` to `diagonal[x]` and the new value to `left[x]`.
4. Let `size` be the largest of the k new values. If it is at most `largest = min(r, c) + 1`, add `largest - size + 1` to the answer.
5. Print the answer.

#### Why it is correct

**One letter.** For a cell and a size s, look at the square of size s that ends there. If it leaves the grid, take only the part inside the grid. Let `need` be the smallest s for which this part contains x.

- If the cell holds x, size 1 is enough.
- Otherwise s is at least 2. The square of size s consists of the cell and the three squares of size s − 1 that end above, left and diagonally. The cell doesn't hold x. So the large square contains x exactly if one of the three does. The smallest s is therefore 1 plus the smallest of the three values.

**Outside the grid.** There are no letters, so no size is enough. The value n stands for that. A value that comes from it is at least n + 1, and no square is that large. A letter that is really there never needs more than n. So the two cases can't be mixed up.

**All letters.** A square contains letter x exactly if its size is at least the `need` of x. It must be large enough for every letter, so it must reach the largest of the k values. If this size fits, the square doesn't leave the grid, and neither do the larger ones up to `largest`. So `largest - size + 1` squares are complete at this corner.

**The 30-second version to say to the interviewer:**

> "If a square contains all letters, every larger one with the same corner does too. So I need the smallest complete size for each corner. I compute it letter by letter: if the cell isn't the letter, the smallest square that reaches it is one larger than the best of the three neighbours, because these three squares cover the larger one. The largest value over all letters is the smallest complete size. With 26 letters that's about 230 million small steps, and I keep only one row."

#### Dry run

Example 1, row 2, `BCAAA`. The columns show the new value for each letter. "none" stands for a number of at least n + 1 = 6.

| c | Letter | A | B | C | `size` | `largest` | Added | Sum |
|---|---|---|---|---|---|---|---|---|
| 0 | B | 3 | 1 | none | none | 1 | 0 | 0 |
| 1 | C | 3 | 2 | 1 | 3 | 2 | 0 | 0 |
| 2 | A | 1 | 2 | 2 | 2 | 3 | 2 | 2 |
| 3 | A | 1 | 2 | 3 | 3 | 3 | 1 | 3 |
| 4 | A | 1 | 2 | 2 | 2 | 3 | 2 | 5 |

At c = 2, the C is the left neighbour, so C needs 1 + 1 = 2. B is directly above, so it needs 2 as well. The complete squares have the sizes 2 and 3.

At c = 4, the C comes from above, from the cell (1, 4).

#### Java code

```java title="Approach 4: one small table per letter (recommended)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.Arrays;
import java.util.StringTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        StringTokenizer first = new StringTokenizer(in.readLine());
        int n = Integer.parseInt(first.nextToken()), k = Integer.parseInt(first.nextToken());

        int[] need = new int[n * k];                        // need[c * k + x]: smallest square ending in
        Arrays.fill(need, n);                               // column c with letter x; n = "not found yet"
        int[] diagonal = new int[k], left = new int[k];
        long good = 0;
        for (int r = 0; r < n; r++) {
            String row = in.readLine().trim();
            Arrays.fill(diagonal, n);                       // outside of the grid there are no letters
            Arrays.fill(left, n);
            for (int c = 0; c < n; c++) {
                int here = row.charAt(c) - 'A', base = c * k, size = 1;
                for (int x = 0; x < k; x++) {
                    int up = need[base + x];                // still the value of the row above
                    int now = x == here ? 1 : 1 + Math.min(diagonal[x], Math.min(up, left[x]));
                    diagonal[x] = up;
                    left[x] = now;
                    need[base + x] = now;
                    size = Math.max(size, now);             // all letters: the largest of the k sizes
                }
                int largest = Math.min(r, c) + 1;           // a larger square leaves the grid
                if (size <= largest) good += largest - size + 1;
            }
        }
        System.out.println(good);
    }
}
```

#### Time complexity

**O(n² · k).** For each cell, the inner loop runs k times with a comparison, two minima, a maximum and a few copies. For n = 3000 and k = 26 that is 234 million rounds. By the rough estimate of 10^8 simple steps per second this looks too slow, so I measured it. On my laptop with JDK 17, the whole program took about half a second for n = 3000 and k = 26, including the start of Java and reading the input. The reason is that the loop is very regular: it goes through four short arrays in order. The time was nearly the same for random letters, stripes and a single letter. On a slower judge there is less room.

#### Space complexity

**O(n · k):** 78,000 `int` values for the largest input, or about 312 KB, plus the current line. The grid is not stored.

## 5. Comparison table

n = the size of the grid, k = the number of letters. No approach depends on chance. The space for the grid is not counted.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Every square from scratch | O(n⁵ + n³ · k) | O(n⁵ + n³ · k) | O(k) |
| 2. Let the square grow | O(n² · s²) if s is the usual smallest complete size | O(n⁴) | O(1) |
| 3. Slide along each diagonal | O(n² · s + n · k), with the same s | O(n³ + n · k) | O(k) |
| 4. One small table per letter | O(n² · k) | O(n² · k) | O(n · k) |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Every square from scratch | The definition as a program | More than two years for the largest grid | As a reference for tests |
| 2. Let the square grow | Short, stops early | One missing letter makes it as slow as possible | Small grids, or many letters that are well mixed |
| 3. Slide along each diagonal | The time hardly depends on k | Up to 3.6 · 10^10 steps; a border has to be added and removed exactly | Many different letters and a small n |
| 4. One small table per letter | Always the same time, reads the grid once, little memory | The time grows with k | The answer in an interview |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 4. Start with the sentence "a larger square stays complete", and say Approach 2 to show what is missing: the worst case. Then split the question by letters.

**Is it optimal?** Not provably. In the worst case a correct program must look at essentially every cell, so Ω(n²) is a lower bound. Approach 4 is a factor k above it. For k ≤ 26 that is good enough for the limit.

**When another one is better in practice:** Approach 3, if k is larger than n, for example with numbers instead of letters. Then a factor k per cell is worse than a border.

**Where to stop:** after the version with one row. The full table for all letters would break the memory limit, so this step is not optional here. Smaller improvements of the inner loop aren't worth the time in an interview.

## 7. Interview script: code it and test it

### What I say while coding

> "`need` has k numbers for each column, one after another. `base` is where the numbers of this column start."

> "I fill everything with n. A square of size n + 1 doesn't exist, so n outside of the grid means 'never'. I don't take `Integer.MAX_VALUE`, because I add 1 to it."

> "`diagonal` and `left` are filled again at the start of each row. Otherwise the last column of the row above would count as my left neighbour."

> "`up` is read before I overwrite the place. Afterwards it becomes the diagonal value for the next column."

> "`size` is the maximum over the letters, since every single letter must be inside."

> "I add only if the size fits. Without this check I'd add negative numbers."

> "The answer is `long`: for k = 1 it goes up to about nine billion."

### Testing out loud

**A normal case, Example 1:** row 2 is traced in Approach 4 and adds 5. The rows 0 and 1 add nothing, row 3 adds 6 and row 4 adds 4. Together `15`. Correct.

**Example 2:** the B is at (0, 2). At (1, 2), B needs 2 and A needs 1, and size 2 fits: 1 square. At (2, 2), B needs 3, and size 3 fits: 1 square. In column 1 the B is never reached, since it is further to the right. It prints `2`. Correct.

**n = 1:** with k = 1 the size is 1 and fits: `1`. With k = 2 and the grid `A`, B gets 1 + min(1, 1, 1) with n = 1, which is 2. That is larger than 1, so it prints `0`. Correct.

**k = 1, three rows `AAA`:** every need is 1. The corners add min(r, c) + 1. It prints `14`, which is 9 + 4 + 1. Correct.

**A missing letter, three rows `AAA` with k = 2:** every value for B is at least 4, and no size above 3 fits. It prints `0`. Correct.

**The letter only at the diagonal, `AB`, `BB`:** at (1, 1), B needs 1. For A, the neighbours have 2 above, 2 to the left and 1 on the diagonal. So A needs 2, and size 2 fits. It prints `1`. Correct.

**Opposite corners, `ABA`, `AAA`, `AAC` with k = 3:** the C is at (2, 2), so only this corner can work. B is two rows above and one column to the left, so it needs 3. It prints `1`. Correct.

**The largest answer, n = 3000 with k = 1:** it prints `9004500500`. Correct, that's the number of all squares.

**Official tests:** the site stores one of the six CSES tests, a grid with n = 10. All approaches pass it. My own tests compare small random grids with a brute force that works differently, and check large grids with known answers for k = 1, 2 and 26.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 4 min | At least once, missing letters, k = 1 |
| By hand | 4 min | One corner, first "no" and then "yes" |
| First ideas | 6 min | Growing, a missing letter as the worst case |
| Per letter | 9 min | The three squares, the largest of the k values |
| Code | 8 min | One row for all letters, values outside the grid |
| Test | 5 min | Example 2, the diagonal case, a missing letter |
| Challenges and follow-ups | 7 min | Other approach on diagonals, larger k |
| Reserve | 2 min | |

**Where the time should go:** into the step from "all letters" to "one letter at a time". After that, the rest is a short table.

**If you get stuck:**

1. Set k = 1 or 2 and draw the table for the rarer letter. The numbers grow by 1 with each ring around the letter, to the right and downwards.
2. If you can't find the rule for the set of all letters, don't try harder. Ask the question for one letter.
3. If you see no way below n³, write Approach 3. It is correct, and it shows that you know the sliding window.

## 9. Interviewer challenges

### About the idea

#### Why do you take the largest value over the letters, but the smallest over the neighbours?

**What they are testing:** whether you can keep "for all" and "at least one" apart.

**How to reason:** say in words what must be true for the letters, and what for the neighbours.

**What I say:** "All letters must be inside, so the square has to be large enough for the most demanding one. That's a maximum. For one letter it's enough that one of the three smaller squares contains it. I may choose the best one, so that's a minimum. If I take the smallest value over the letters, I count squares that contain at least one letter. That's every square: Example 1 gives 55."

**Nuance:** the order matters too. I can't take the maximum first and then the minimum of the neighbours' maxima. One neighbour can be good for A and another one for B. So the k values have to stay apart.

#### Why does a diagonal step cost only 1, and not 2?

**What they are testing:** whether you know what is measured: size of a square, not steps on the grid.

**How to reason:** how large is the square that contains a cell and its diagonal neighbour?

**What I say:** "It has size 2, exactly as for a neighbour above or to the left. A square grows in both directions at once. If I leave out the diagonal neighbour, `AB`, `BB` gives 0 instead of 1, and Example 1 gives 8 instead of 15. I tried it."

**Nuance:** without the diagonal, the table would hold 1 plus the number of steps upwards and to the left. This is also a distance, but the wrong one here. The right one is the larger of the two differences, in rows and in columns, plus 1.

### About the program

#### Why do you use n for the cells outside, and not 0 or the largest `int`?

**What they are testing:** care with special values.

**How to reason:** follow each value through 1 + min(…).

**What I say:** "0 would mean that the letter is right outside of the grid. Then every value near the edge gets too small, and Example 1 gives 30 instead of 15. The largest `int` overflows when I add 1. It becomes negative, and the minimum then picks it. For a grid without the letter B, the program then prints 14 instead of 0. With n, the smallest value that comes from outside is n + 1, which is larger than every square, and it grows only a little with each step."

**Nuance:** the values grow by at most 1 per cell on the way from the edge, so they stay below 2n + 1. Any starting value from n up to about two billion minus 6000 would work.

#### That is 234 million steps for a limit of one second. Why do you trust it?

**What they are testing:** whether you can judge a constant factor honestly.

**How to reason:** what does one step do, and which memory does it touch?

**What I say:** "The rough limit of 10^8 steps per second is for mixed code. Here one step is a few comparisons on numbers that lie next to each other. All arrays for a cell have 26 places, and the whole table has 312 KB. I measured about half a second for the largest input on my laptop. If the limit were tighter, I would look at the letters first: a letter that isn't in the grid means the answer 0."

**Nuance:** it's a measurement on one computer, not a proof. A layout with one large table per letter would do the same number of steps, but it would read from memory that is far apart, and it wouldn't fit into 512 MB.

## 10. Follow-up questions the interviewer might ask

**"Count rectangles instead of squares."**
A corner then has two free lengths, and one number isn't enough. Fix the first and the last row, and slide a window over the columns. That is too slow for n = 3000, and the CSES version has n ≤ 500: [[cses-all-letter-subgrid-count-ii|All Letter Subgrid Count II]].

**"Count squares with at least d different letters."**
Keep the k values per cell. Sort them: the d-th smallest is the size at which the square has d letters. Then count as before. O(n² · k log k) time with sorting, O(n · k) space.

**"Print the smallest complete square."**
Remember the smallest `size` that fits, together with its corner. O(n² · k) time, O(n · k) space.

**"Count squares that miss at least one letter."**
Every square is either complete or not. So subtract the answer from the number of all squares, n(n + 1)(2n + 1) / 6. The time and the space stay the same.

**"What if k can be 1000?"**
Approach 4 needs 1000 steps per cell, and Approach 3 up to O(n) steps per cell. For n up to a few hundred both are fine: use the one with the smaller product, n² · k or n³. For n = 3000 both are too slow for one second, and it needs another idea.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Counting only the smallest complete square of each corner.** All larger ones count too. Example 1 gives 10 instead of 15 (verified).
- **Testing speed with random letters only.** Then Approach 2 looks fast. A grid with a missing letter shows its worst case.
- **Passing on one number for all letters.** The smallest complete size of a neighbour doesn't say which letters are where.
- **Forgetting the diagonal neighbour.** `AB`, `BB` gives 0 instead of 1 (verified).

### Implementation mistakes

> [!MISTAKE] `Integer.MAX_VALUE` as "not found"
> Adding 1 makes it negative, and the minimum passes the negative number on. For three rows `AAA` with k = 2 the program prints 14 instead of 0 (verified). Use n.

- **Not filling `left` again for each row.** The first column then reads values from the end of the row above. Example 1 gives 17 instead of 15 (verified).
- **Adding without checking that the size fits.** Example 1 gives −34 (verified).
- **Taking max(r, c) instead of min(r, c) for the largest size.** The square would leave the grid. Example 1 gives 31 (verified).
- **A mask for the sliding window.** When a cell is removed, you must know whether the letter occurs a second time. That needs counts.
- **An `int` for the answer.** With k = 1 it is right up to n = 1860. For n = 1861 the program prints −2144821865 instead of 2150145431 (verified).

## 12. Pattern recognition

**The pattern:** a property that stays true when the square grows. Then each corner has a smallest good size, and all larger ones are counted with a subtraction. The size for "all" is the maximum of the sizes for each single part, and each part has its own small table on the grid. The lesson [[a11-grid-dp|Grid DP]] shows more tables of this kind.

**Signals in the problem statement:**

- "Contains all", "contains each of", "at least one of every kind".
- Squares, so one number describes the size.
- A small number of kinds, such as 26 letters.

**Related problems in this list:**

- [[cses-filled-subgrid-count-i|Filled Subgrid Count I]]: the opposite property, which is passed on to smaller squares. The formula has the same three neighbours.
- [[cses-all-letter-subgrid-count-ii|All Letter Subgrid Count II]]: the same question for rectangles.
- [[cses-border-subgrid-count-i|Border Subgrid Count I]]: squares again, but the good sizes have gaps.
- [[nc-minimum-window-substring|Minimum Window Substring]]: all needed letters in a range of a string, the sliding window of Approach 3 on a line.
- [[cses-monsters|Monsters]]: distances to the nearest of several things on a grid, with another kind of distance.

**Takeaway:** if "all of them" is hard to pass on from cell to cell, pass on each one alone and take the maximum at the end.

## 13. 60-second revision card

**Key insight:** the smallest square that ends in a cell and contains letter x has size 1 if the cell is x. Otherwise it is 1 plus the minimum of the three neighbours. The largest of the k values is the smallest complete size, and all larger squares are complete too.

**Invariant:** when letter x is handled in column c, `need[c][x]` is the value from above, `left[x]` the one from the left, and `diagonal[x]` the one from the left above.

**Complexity:** O(n² · k) time, O(n · k) space, the grid is not stored.

**Code skeleton:**

```java title="All Letter Subgrid Count I with one row"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.Arrays;
import java.util.StringTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        StringTokenizer first = new StringTokenizer(in.readLine());
        int n = Integer.parseInt(first.nextToken()), k = Integer.parseInt(first.nextToken());
        int[][] need = new int[n][k];
        for (int[] column : need) Arrays.fill(column, n);
        long good = 0;
        for (int r = 0; r < n; r++) {
            String row = in.readLine().trim();
            int[] diagonal = new int[k], left = new int[k];
            Arrays.fill(diagonal, n);
            Arrays.fill(left, n);
            for (int c = 0; c < n; c++) {
                int size = 1;
                for (int x = 0; x < k; x++) {
                    int up = need[c][x];
                    int now = row.charAt(c) == 'A' + x ? 1 : 1 + Math.min(up, Math.min(diagonal[x], left[x]));
                    diagonal[x] = up;
                    need[c][x] = left[x] = now;
                    size = Math.max(size, now);
                }
                good += Math.max(0, Math.min(r, c) + 2 - size);
            }
        }
        System.out.println(good);
    }
}
```

**Main traps:**

- Outside the grid: n, not 0 and not the largest `int`.
- Fill `left` and `diagonal` again for each row.
- Maximum over the letters, minimum over the neighbours.
- Add nothing if the size doesn't fit, and use `long`.

**What to say in one breath:** "A square with all letters stays good when it grows. So for each bottom right corner I need the smallest good size. For one letter it's 1 if the cell holds it, otherwise one plus the minimum of the neighbours above, left and diagonal. The largest value over the letters is the size I need, and everything from there to the edge counts. That's n² times k steps with one row of memory."
