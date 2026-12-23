---
problemId: cses-corner-subgrid-check
title: Corner Subgrid Check
source: cses
sourceUrl: https://cses.fi/problemset/task/3360
difficulty: hard
patterns: [advanced, pigeonhole, matrix, bit-manipulation]
relatedLessons: [a13-bitmasking, a13-set-bit, a2-matrix, a2-hashing, a1-time-complexity, a14-deriving-optimization]
companies: []
timeToSolve: 35
---

## 1. Problem restatement

You get a grid with n rows and n columns. Each square holds one of the first k uppercase letters. A subgrid is a rectangle of squares, at least two rows high and two columns wide. It is valid for a letter if all four corner squares have this letter. The other squares don't matter.

For each of the k letters, print `YES` if there is at least one valid subgrid, and `NO` otherwise.

**Example 1** (the CSES example)

```text
Input          Output
4 5
AAAA           YES     (A)
CBBC           YES     (B)
CBBE           NO      (C)
AAAA           NO      (D)
               NO      (E)
```

The letter A is in all four corners of the whole grid. The four B in the middle form a subgrid of their own. C appears three times, and a subgrid needs four corners. D doesn't appear at all, and E only once.

**Example 2** (an extra example)

- Input: `3 2`, then the rows `ABA`, `BAB`, `ABA`
- Output: `YES`, `NO`
- Why: the corners of the whole grid are A. For B, only row 2 has two of them, and a subgrid needs two such rows.

**What the problem statement guarantees**

- 1 ≤ n ≤ 3000 and 1 ≤ k ≤ 26.
- Each line has n letters, and only the first k uppercase letters occur.
- Time limit: 1 second (memory limit 512 MB).

## 2. Practice first: try it before reading on

If you have not solved this yet, stop here and try. The final program is short and has no difficult operation. What you have to find is a reason why it can't take long.

**How to practise**

1. Set a timer for 35 minutes and talk out loud.
2. Draw a grid with 4 rows and 4 columns. Put as many A into it as you can without a valid subgrid for A.
3. Say a solution with three nested loops, and count its steps for n = 3000.
4. Ask which letters are cheap: those with `YES` or those with `NO`?
5. Write a faster solution, and test it with both examples.

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> Look at one letter and one row. The row has the letter in the columns 2, 5 and 9. Which facts about this row must a later row know to complete a subgrid?

> [!HINT] Hint 2: the kind of tool you need
> A row offers pairs of columns: 2–5, 2–9 and 5–9. If a later row offers one of these pairs again, for the same letter, you are done with this letter. How many different pairs of columns are there? How long can it go on without a repetition?

> [!HINT] Hint 3: almost the whole plan
> Keep a table with a mark for each pair of columns and each letter. Go through the rows. For each letter without a `YES`, go through all pairs of its columns in this row. If a pair is marked already, the letter gets `YES`, and you never look at it again. Otherwise mark the pair. Each step without a `YES` marks a new pair, so a letter needs at most n(n − 1)/2 + 1 steps in total.

**Check yourself before revealing the walkthrough**

- [ ] Example 1 gives YES, YES, NO, NO, NO
- [ ] In Example 2, B gives NO
- [ ] n = 1 gives NO for every letter
- [ ] A letter that never appears gets NO
- [ ] I can say how many steps one letter can cost, and why

## 3. Interview script: understand the problem (≈4 min)

**Me:** Four corners with the same letter, two different rows and two different columns. I only need to know whether one exists, for each letter?

**Interviewer:** Yes. No counting, and you don't have to print it.

**Me:** And the inside may hold anything?

**Interviewer:** Anything.

**Me:** So the words "at least one" are my chance: I may stop with a letter as soon as I've found something. The trouble is a letter with the answer `NO`, since there I have to be sure. Let me see how such a letter can look. I'll place as many A as possible in a 4 × 4 grid.

```text
A A A .        row 1 uses the column pairs 1-2, 1-3, 2-3
A . . A        row 2 uses 1-4
. A . A        row 3 uses 2-4
. . A A        row 4 uses 3-4
```

**Me:** That's nine A. Every row uses up some pairs of columns, and no later row may use them again. Now all six pairs are used. If I add one more A in row 2, at column 2, this row would have the pair 1–2, and row 1 has it already. That's a valid subgrid.

**Interviewer:** What do you conclude from that?

**Me:** A letter without a subgrid can't appear too often. There is a limited supply of column pairs, and it runs out. I think I can use this to limit the work.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| n ≤ 3000 | 4,498,500 pairs of rows and as many pairs of columns. A table with one entry per pair of columns is possible. |
| k ≤ 26 | One bit per letter fits into an `int`. Work per letter is multiplied by up to 26. |
| Height and width at least two | Two different rows and two different columns. |
| Time limit 1 s | n² = 9 million is fine, n³ = 27 billion is not. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| Only YES or NO is needed | I can stop working on a letter after its first subgrid. |
| The inside doesn't matter | Only the columns of a letter in each row are important. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| The rows are text without spaces | The example shows it, so I read whole lines. |
| A letter among the first k may be missing from the grid | D in the example is missing, and the answer is NO. |

### Edge cases I will keep in mind

- n = 1: NO for every letter.
- n = 2 with four equal letters: the smallest YES.
- n = 2 with `AB`, `BA`: the letters lie diagonally, so NO twice.
- Letters that never appear.
- k = 26, where only the letter Z has a subgrid.
- A letter that has several pairs in different rows, but no pair twice.
- n = 3000 with 25 letters that are frequent and still have no subgrid: the most work.

## 4. Think out loud: from first idea to best solution

> "I can test all subgrids. Better: compare all pairs of rows, and look for a letter with two common columns. Bit sets make this faster, but the letters with NO still cost all pairs of rows. Then I turn it round. I remember pairs of columns. There are only about n²/2 of them, and each step either uses up a new one or finishes the letter. So a letter can't cost more than n²/2 steps."

### Approach 1: Check the corners of every subgrid (too slow)

#### What I say out loud

> "Four loops for the two rows and the two columns. If all four corners have the same letter, I note YES for this letter."

#### Intuition

It is the definition as a program. One pass is enough for all letters, because the letter at the top left corner tells me which one to test.

#### Algorithm

1. Go through all pairs of rows `top < bottom` and all pairs of columns `left < right`.
2. Let x be the letter at the top left corner. If the other three corners are x too, set `found[x]`.
3. Print `YES` or `NO` for each letter.

#### Why it is correct

Every subgrid is tested exactly once. `found[x]` becomes true only if a valid subgrid for x was seen, and it does become true if there is one.

#### Dry run

Example 1, only the rows 2 (`CBBC`) and 3 (`CBBE`).

| `left`, `right` | Corners in row 2 | Corners in row 3 | Result |
|---|---|---|---|
| 1, 2 | C, B | C, B | different |
| 1, 3 | C, B | C, B | different |
| 1, 4 | C, C | C, E | E is different |
| 2, 3 | B, B | B, B | YES for B |
| 2, 4 | B, C | B, E | different |
| 3, 4 | B, C | B, E | different |

There are 6 pairs of rows and 6 pairs of columns, so 36 subgrids are tested. All six of the rows 1 and 4 are valid for A. It prints `YES`, `YES`, `NO`, `NO`, `NO`.

#### Java code

```java title="Approach 1: check the corners of every subgrid (only for small n)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.StringTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        StringTokenizer st = new StringTokenizer(in.readLine());
        int n = Integer.parseInt(st.nextToken()), k = Integer.parseInt(st.nextToken());
        String[] grid = new String[n];
        for (int r = 0; r < n; r++) grid[r] = in.readLine().trim();

        boolean[] found = allCorners(grid, n, k);
        StringBuilder out = new StringBuilder();
        for (boolean f : found) out.append(f ? "YES\n" : "NO\n");
        System.out.print(out);
    }

    /** Compares the four corners of every subgrid. found[x]: letter number x has a valid one. */
    static boolean[] allCorners(String[] grid, int n, int k) {
        boolean[] found = new boolean[k];
        for (int top = 0; top < n; top++) {
            for (int bottom = top + 1; bottom < n; bottom++) {
                for (int left = 0; left < n; left++) {
                    for (int right = left + 1; right < n; right++) {
                        char x = grid[top].charAt(left);
                        if (grid[top].charAt(right) == x && grid[bottom].charAt(left) == x
                                && grid[bottom].charAt(right) == x) {
                            found[x - 'A'] = true;
                        }
                    }
                }
            }
        }
        return found;
    }
}
```

#### Time complexity

**O(n⁴).** For n = 3000 there are 4,498,500² ≈ 2 · 10^13 subgrids. At a rough 10^8 simple steps per second, that is more than two days.

#### Space complexity

**O(n²)** for the grid, and O(k) for the answers.

#### The bridge to the next approach

> "For the rows 2 and 3, I looked at six pairs of columns. But only the columns in which both rows have the same letter can be used: here 1, 2 and 3. If two of these hold the same letter, I have a subgrid. I can see that in one pass over the columns."

### Approach 2: Compare each pair of rows (too slow)

#### What I say out loud

> "For two rows I go through the columns. If both rows have the same letter there, I note that I've met this letter once. When I meet it for the second time, the letter gets YES."

#### Intuition

Two rows and two common columns with the same letter: that is a valid subgrid. So for each letter I only need "none yet", "one common column", or "two". A single `int` can remember for all 26 letters whether there was one: bit 0 for A, bit 1 for B, and so on.

```text
column     1  2  3  4
row 2      C  B  B  C
row 3      C  B  B  E
           =  =  =  .
once       C  CB CB        at column 3, B is there already: YES for B
```

#### Algorithm

1. For each pair of rows, start with `once = 0`.
2. For each column with the same letter x in both rows: if bit x of `once` is 1, set `found[x]`. Then set bit x.
3. Print the answers.

The expression `once >> x & 1` moves bit x to the right end and cuts off all others. `1 << x` is the number with only bit x set.

#### Why it is correct

Fix two rows. A valid subgrid for x with these rows exists exactly if there are two columns in which both rows have x. The loop notices this at the second such column. All pairs of rows are compared.

#### Dry run

Example 1.

| Rows | Columns with equal letters | YES for |
|---|---|---|
| 1, 2 | none | |
| 1, 3 | none | |
| 1, 4 | 1: A, 2: A, 3: A, 4: A | A |
| 2, 3 | 1: C, 2: B, 3: B | B |
| 2, 4 | none | |
| 3, 4 | none | |

For the rows 2 and 3, C has only one common column. That is not enough. The program compares 6 · 4 = 24 pairs of squares.

#### Java code

```java title="Approach 2: compare each pair of rows (only for small n)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.StringTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        StringTokenizer st = new StringTokenizer(in.readLine());
        int n = Integer.parseInt(st.nextToken()), k = Integer.parseInt(st.nextToken());
        char[][] grid = new char[n][];
        for (int r = 0; r < n; r++) grid[r] = in.readLine().trim().toCharArray();

        boolean[] found = new boolean[k];
        for (int top = 0; top < n; top++) {
            for (int bottom = top + 1; bottom < n; bottom++) {
                compareRows(grid[top], grid[bottom], found);
            }
        }
        StringBuilder out = new StringBuilder();
        for (boolean f : found) out.append(f ? "YES\n" : "NO\n");
        System.out.print(out);
    }

    /** Marks each letter that stands in both rows in two or more common columns. */
    static void compareRows(char[] a, char[] b, boolean[] found) {
        int once = 0;                                       // bit x is 1: letter x had one common column
        for (int i = 0; i < a.length; i++) {
            if (a[i] != b[i]) continue;
            int x = a[i] - 'A';
            if ((once >> x & 1) == 1) found[x] = true;      // the second common column
            once |= 1 << x;
        }
    }
}
```

#### Time complexity

**O(n³)**, independent of k: 4,498,500 pairs of rows with 3,000 columns each are about 1.35 · 10^10 steps. By the rough rule, this is more than two minutes.

#### Space complexity

**O(n²)** for the grid, O(k) for the rest.

#### The bridge to the next approach

> "Comparing two rows square by square is a yes/no question for each column. In [[cses-corner-subgrid-count|Corner Subgrid Count]] I packed 64 columns into one number. I can do this here too, with one set of rows for each letter. And I can stop as soon as a letter has its YES."

### Approach 3: Bit rows for each letter (too slow for many NO letters)

#### What I say out loud

> "For each letter I store each row as bits: 1 where the letter is. For two rows, I AND the bits and count the ones. If there are at least two, the letter is done."

#### Intuition

For one letter, the grid has only two kinds of squares, "this letter" and "not this letter". That is the black and white grid of the other problem. The AND of two rows leaves the common columns.

```text
letter B                 bits (column 4 on the left)
row 2    C B B C         0 1 1 0
row 3    C B B E         0 1 1 0
                         -------  AND
common                   0 1 1 0      two 1 bits: YES
```

The number of 1 bits is given by `Long.bitCount`.

#### Algorithm

1. For each letter and each row, make ⌈n / 64⌉ `long` numbers. While reading, set the bit of each square in the rows of its own letter.
2. For each letter, go through the pairs of rows, and add up the bit counts of the ANDs.
3. If a pair has at least two common columns, the letter gets YES and its loops end. If no pair has, it gets NO.

#### Why it is correct

The bits of the AND mark exactly the columns in which both rows have the letter. Two of them are a valid subgrid. The loops only end early after a YES. For a NO, all pairs of rows were looked at.

#### Dry run

Example 1. The table shows the number of common columns for each pair of rows, in the order of the program.

| Letter | 1, 2 | 1, 3 | 1, 4 | 2, 3 | 2, 4 | 3, 4 | Answer |
|---|---|---|---|---|---|---|---|
| A | 0 | 0 | 4, stop | | | | YES |
| B | 0 | 0 | 0 | 2, stop | | | YES |
| C | 0 | 0 | 0 | 1 | 0 | 0 | NO |
| D | 0 | 0 | 0 | 0 | 0 | 0 | NO |
| E | 0 | 0 | 0 | 0 | 0 | 0 | NO |

Notice where the work is: the letters with YES stop early, and each letter with NO goes through all six pairs. The letter D doesn't even appear in the grid.

#### Java code

```java title="Approach 3: bit rows for each letter (only for small grids with many NO letters)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.StringTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        StringTokenizer st = new StringTokenizer(in.readLine());
        int n = Integer.parseInt(st.nextToken()), k = Integer.parseInt(st.nextToken());
        long[][][] row = new long[k][n][(n + 63) / 64];     // row[x][r]: the columns of letter x in row r
        for (int r = 0; r < n; r++) {
            String line = in.readLine().trim();
            for (int i = 0; i < n; i++) row[line.charAt(i) - 'A'][r][i / 64] |= 1L << (i % 64);
        }

        StringBuilder out = new StringBuilder();
        for (int x = 0; x < k; x++) out.append(hasSubgrid(row[x]) ? "YES\n" : "NO\n");
        System.out.print(out);
    }

    /** Are there two rows with at least two common columns? */
    static boolean hasSubgrid(long[][] row) {
        for (int top = 0; top < row.length; top++) {
            for (int bottom = top + 1; bottom < row.length; bottom++) {
                int c = 0;
                for (int w = 0; w < row[top].length; w++) c += Long.bitCount(row[top][w] & row[bottom][w]);
                if (c >= 2) return true;
            }
        }
        return false;
    }
}
```

#### Time complexity

**O(n² + k · n³ / 64)** in the worst case. A letter with NO needs all 4,498,500 pairs of rows, with 47 words each. For 26 letters that is about 5.5 · 10^9 steps, nearly a minute by the rough rule.

If the letters are placed at random, each letter soon finds two rows with two common columns, and the program is fast. But the input can be built against it. On such a grid with 25 NO letters, the program took about 11 seconds on my laptop. More about this grid follows below.

#### Space complexity

**O(k · n² / 64)** numbers: 26 · 3,000 · 47 `long` values are about 29 MB.

#### The bridge to the next approach

> "The NO letters are the problem. For these I compare all pairs of rows, and nearly all have nothing in common. I need a way to use that 'nothing' for something. In my 4 × 4 picture, each row used up some pairs of columns. A pair that is used once may not come again, or the letter is finished. So instead of comparing rows with rows, I write down the pairs of columns that were used. Then a row asks one question for each of its pairs: were you here before?"

### Approach 4: Remember the pairs of columns (recommended)

#### What I say out loud

> "I go through the rows. For each letter I list its columns in this row, and go through all pairs of them. In a table I look whether an earlier row had this pair with the same letter. If yes, that's a valid subgrid: YES, and I ignore this letter from now on. If not, I mark the pair. There are only n(n − 1)/2 pairs of columns, so for each letter I can mark at most that many. After that, the next pair must be a repetition."

#### Intuition

This is the **pigeonhole principle**: if there are more pigeons than holes, two pigeons share a hole. Here the holes are the pairs of columns. Each step puts one pigeon into a hole. The first hole with two pigeons is a subgrid.

```mermaid title="One step for a letter and one pair of its columns in the current row"
flowchart TD
    A["letter x, columns i and j"] --> B{"marked for x by an earlier row?"}
    B -->|yes| C["YES for x: stop with this letter for good"]
    B -->|no| D["mark the pair for x"]
    D --> E["one free pair less for x"]
    E --> F["at most n(n − 1)/2 times for each letter"]
```

Notice that both branches limit the work. The left one ends it. The right one uses up something that never comes back.

The marks for all letters fit into one table. `seen[i][j]` is an `int`, and its bit x says whether the letter number x had this pair.

#### Algorithm

1. For each row, sort the columns by letter: `columns[x]` gets the columns with the letter x, from left to right.
2. For each letter x without a YES, go through all pairs i < j in `columns[x]`:
   - If bit x of `seen[i][j]` is 1, set `found[x]` and stop with this letter.
   - Otherwise set this bit.
3. Empty the lists before the next row.
4. Print the answers.

#### Why it is correct

**Invariant:** for a letter without a YES, bit x of `seen[i][j]` is 1 exactly if one of the rows handled so far has x in both columns i and j.

- **Every YES is right.** All pairs within one row are different, so the program meets a marked pair only if an earlier row had it. This earlier row and the current one, with the columns i and j, are a valid subgrid.
- **Every NO is right.** Suppose that there is a valid subgrid for x, with the rows t < b and the columns i < j. If x is still without a YES when row b is handled, then row t has marked the pair, and row b finds the mark. So x gets a YES.

**Why it is fast.** Each step in the inner loop either marks a pair that was not marked for this letter, or it is the last step for this letter. There are n(n − 1)/2 pairs. So one letter needs at most n(n − 1)/2 + 1 steps, over all rows together. It doesn't matter how the letters are spread over the rows.

**The 30-second version to say to the interviewer:**

> "A valid subgrid is a pair of columns that has the letter in two different rows. So I go through the rows and mark each pair of columns with the same letter. If a pair is marked already, I'm done with this letter. Otherwise I've used up one more of the n²/2 pairs. So a letter can't cost more than n²/2 steps, and with 26 letters I have at most 117 million steps."

#### Dry run

Example 1.

| Row | Letter | Columns | Pairs | Result |
|---|---|---|---|---|
| 1 `AAAA` | A | 1, 2, 3, 4 | 1-2, 1-3, 1-4, 2-3, 2-4, 3-4 | all new, marked for A |
| 2 `CBBC` | B | 2, 3 | 2-3 | new for B, although A has it |
| 2 | C | 1, 4 | 1-4 | new for C |
| 3 `CBBE` | B | 2, 3 | 2-3 | marked for B in row 2: **YES for B** |
| 3 | C | 1 | none | one column gives no pair |
| 3 | E | 4 | none | |
| 4 `AAAA` | A | 1, 2, 3, 4 | 1-2 | marked for A in row 1: **YES for A**, stop |

Two things are worth a look. The pair 2–3 is marked for A in row 1 and for B in row 2, and these marks don't disturb each other. And in row 4, the program looks at only one of the six pairs. Together there are 10 steps. The program prints `YES`, `YES`, `NO`, `NO`, `NO`.

#### Java code

```java title="Approach 4: remember the pairs of columns (recommended)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.StringTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        StringTokenizer st = new StringTokenizer(in.readLine());
        int n = Integer.parseInt(st.nextToken()), k = Integer.parseInt(st.nextToken());
        boolean[] found = new boolean[k];
        int[][] seen = new int[n][n];                       // seen[i][j], i < j: bit x is 1 if an earlier
                                                            // row has letter x in both columns i and j
        int[][] columns = new int[k][n];                    // columns[x] = where letter x stands in this row
        int[] size = new int[k];
        for (int r = 0; r < n; r++) {
            String line = in.readLine().trim();
            for (int i = 0; i < n; i++) {
                int x = line.charAt(i) - 'A';
                columns[x][size[x]++] = i;
            }
            for (int x = 0; x < k; x++) {
                if (!found[x]) found[x] = pairSeenBefore(seen, columns[x], size[x], 1 << x);
                size[x] = 0;                                // ready for the next row
            }
        }
        StringBuilder out = new StringBuilder();
        for (boolean f : found) out.append(f ? "YES\n" : "NO\n");
        System.out.print(out);
    }

    /** Marks all pairs of these columns for one letter. Stops at the first pair that is marked already. */
    static boolean pairSeenBefore(int[][] seen, int[] column, int size, int bit) {
        for (int a = 0; a < size; a++) {
            int[] line = seen[column[a]];
            for (int b = a + 1; b < size; b++) {
                if ((line[column[b]] & bit) != 0) return true;
                line[column[b]] |= bit;
            }
        }
        return false;
    }
}
```

`size[x] = 0` empties a list without touching the array. The old columns stay there, but they are overwritten in the next row.

#### Time complexity

**O(n² + k · n²)**, which is O(k · n²). Reading and sorting the squares by letter takes n² = 9 million steps, and the loop over the letters 26 steps per row. The pairs take at most 26 · 4,498,501 = 116,961,026 steps.

Can this really happen? Nearly. I built a grid with n = 3000 in which 25 letters have no subgrid but use almost all pairs. I counted 98,173,700 steps. The whole program took about 0.2 seconds for it on my laptop with JDK 17. On a random grid with 26 letters there are only 222,087 steps, because each letter finds a repetition soon.

#### Space complexity

**O(n²)**: the table `seen` has 9 million `int` places, or 36 MB. Half of it is never used, because i < j. The lists need k · n places. The grid itself is not stored: one row at a time is enough.

## 5. Comparison table

n = number of rows and columns, k = number of letters. No approach depends on chance, but the early stop makes the approaches 3 and 4 faster on many inputs.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Check the corners of every subgrid | O(n⁴) | O(n⁴) | O(k) besides the grid |
| 2. Compare each pair of rows | O(n³) | O(n³) | O(k) besides the grid |
| 3. Bit rows for each letter | much less than the worst case on random letters | O(n² + k · n³ / 64) | O(k · n² / 64) numbers |
| 4. Remember the pairs of columns | close to O(n²) on random letters | O(k · n²) | O(n²) |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Check the corners of every subgrid | The definition as a program | 2 · 10^13 checks | As a reference for tests |
| 2. Compare each pair of rows | One pass for all letters, no extra table | 13.5 billion steps, always | For n up to a few hundred |
| 3. Bit rows for each letter | Can also count the subgrids | Every NO letter costs all pairs of rows | If the number of subgrids is needed too |
| 4. Remember the pairs of columns | Short, guaranteed limit for each letter, reads row by row | Needs the counting argument to explain why it is fast | The answer in an interview |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 4. Name Approach 2 first, since it shows that two common columns are what matters. Then change from pairs of rows to pairs of columns.

**Is it optimal?** All n² squares must be read in the worst case, so Ω(n²) is a lower bound. Approach 4 needs at most k times as much, and k is at most 26. In practice it is far less, unless the grid is built to make it slow.

**When another one is better in practice:** Approach 3, if you need the number of subgrids too. The marks can't count, because Approach 4 stops at the first repetition.

**Where to stop:** after Approach 4. You could save half of the table by storing only the pairs i < j. That is a detail for a remark.

## 7. Interview script: code it and test it

### What I say while coding

> "`seen[i][j]` belongs to the columns i and j, with i smaller than j. It has one bit for each letter. 26 letters fit into an `int`."

> "`columns[x]` is a list with a fixed array and a size. I fill it from left to right, so the columns are in increasing order, and i < j comes for free."

> "The helper returns as soon as it finds a marked pair. That `return` is not a small optimization. The whole limit for the running time depends on it."

> "I check `found[x]` before I call the helper. A finished letter must not cost anything any more."

> "The size is set back to 0 for every letter, also for the finished ones. Otherwise the list would grow over its end."

> "I handle each row when I read it. I don't need to keep the grid."

### Testing out loud

**A normal case, Example 1:** the trace is in the dry run. It prints `YES`, `YES`, `NO`, `NO`, `NO`. Correct.

**Example 2:** row 1 marks 1–3 for A, row 2 marks 1–3 for B. Row 3 has 1–3 for A again: YES for A. B has only one column in row 1 and in row 3. It prints `YES`, `NO`. Correct.

**n = 1, `1 3` with `C`:** one square gives no pair. It prints `NO` three times. Correct.

**n = 2, four A:** row 1 marks 1–2, row 2 finds it. It prints `YES`. Correct.

**n = 2, `AB`, `BA`:** no letter has two columns in one row. It prints `NO`, `NO`. Correct.

**Letters that never appear, k = 26 with the grid `ZAZ`, `AAA`, `ZAZ`:** Z has the pair 1–3 twice. A has one column in row 1, three in row 2 and one in row 3. So only the last line is `YES`, and all others are `NO`. Correct.

**Several pairs, but none twice, `AAB`, `BAA`, `ABA`:** the rows mark 1–2, 2–3 and 1–3 for A. All three are different, so A has no subgrid, although it appears six times. It prints `NO`, `NO`. Correct.

**The most work, n = 3000 with 25 NO letters:** it prints 25 times `NO` and `YES` for the last letter. This answer is known from the way the grid is built.

**Official tests:** all programs on this page pass the 2 CSES tests stored with this site. They have n = 10 and n = 4, so they say nothing about speed. My own tests add random grids, the hard grids described in section 9, and grids with n = 3000. In these tests, the approaches 1, 2 and 3 only get small and medium grids.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 4 min | Only corners, YES or NO for each letter |
| Pairs of rows | 5 min | Two common columns, 13.5 billion steps |
| Where is the work? | 5 min | YES stops early, NO is expensive |
| Pairs of columns | 9 min | Marks, limited supply, the proof |
| Code | 8 min | Lists for each letter, the table with bits |
| Test | 4 min | Both examples, n = 1 |
| Challenges and follow-ups | 8 min | Worst case, memory, more letters |
| Reserve | 2 min | |

**Where the time should go:** into the sentence "each step uses up a new pair, or it is the last one". Without it, the solution looks like O(n³), and the interviewer will ask.

**If you get stuck:**

1. Solve it for one letter only. The other letters are the same thing again.
2. Fill a small grid with one letter without making a subgrid. You will notice that something runs out.
3. If you only have the solution with pairs of rows, write it with bits. It is correct, and its weak spot leads to the next idea.

## 9. Interviewer challenges

### About the running time

#### A row can have 3,000 equal letters, so 4.5 million pairs. With 3,000 rows, isn't that O(n³)?

**What they are testing:** whether you can defend a limit that holds for the sum, not for each row.

**How to reason:** what happens in the second row, if the first one has marked all pairs?

**What I say:** "For one row it can be 4.5 million steps. But then all pairs are marked. In the next row that has the letter twice, the first pair is a repetition, and the letter is finished. For a grid full of A, I counted 4,498,501 steps: all pairs in row 1, and one step in row 2. In general, each step marks a new pair or ends the letter. So the sum over all rows is at most n(n − 1)/2 + 1."

**Nuance:** this way of counting is called **amortized**: single rows can be expensive, but they pay with something that can't be used up twice.

#### How would you build an input that makes your program slow?

**What they are testing:** whether your worst case is real or only a formula.

**How to reason:** many letters must use up nearly all pairs of columns without a repetition. So any two rows may share at most one column for the same letter.

**What I say:** "I need rows that behave like straight lines, because two different lines meet in at most one point. I take the prime 53 and number the columns as points (u, v), with u and v from 0 to 52. A row is a line v = m · u + b, and all calculations are modulo 53. The letter A stands on the points of the line, B on the line shifted by 1, and so on. That gives 25 letters without a subgrid. The rest is filled with Z. My program needs about 98 million steps for it."

**Nuance:** 53 · 53 = 2,809 columns and rows are used in this way, and the rest is filled up. In an interview, the sentence about the lines is enough. You don't have to write this generator.

### About the implementation

#### Why do you need one bit per letter? Is one mark per pair not enough?

**What they are testing:** whether you see that the letters must not disturb each other.

**How to reason:** find two rows with the same pair of columns but different letters.

**What I say:** "In Example 2, row 1 has A in the columns 1 and 3, and row 2 has B in the same columns. With one common mark, row 2 would find it and report YES for B. I tried it: the program prints YES twice instead of YES and NO. With a bit for each letter, the marks are separate, and the table doesn't get larger."

**Nuance:** another way is to handle one letter after the other. Then a table with the number of the last letter that marked the pair is enough. But then the grid must be stored, or read 26 times.

## 10. Follow-up questions the interviewer might ask

**"Print one valid subgrid for each letter with YES."**
When a marked pair i, j is found in row b, look through the rows above b for one that has the letter in both columns. One must exist. This needs the stored grid and O(n) steps per letter. In total it stays O(k · n²) time and O(n²) space.

**"Count the valid subgrids for each letter."**
Then I can't stop early. Use bit rows as in Approach 3 and add c(c − 1)/2 for each pair of rows. O(k · n³ / 64) time, or for one letter exactly the task of [[cses-corner-subgrid-count|Corner Subgrid Count]].

**"The grid has R rows and C columns."**
Take the pairs from the shorter side. If there are fewer rows than columns, swap rows and columns first. A letter then needs at most min(R, C)²/2 steps. O(R · C + k · min(R, C)²) time, and O(min(R, C)²) space for the table, besides the grid.

**"There are 1,000 different symbols."**
An `int` has too few bits. Handle one symbol after the other, and store in `seen[i][j]` the number of the last symbol that marked the pair. To do that, first sort the squares by symbol, which takes O(n² + k) time. The limit is now O(k · n²), and it is also at most O(n³), since a row has at most n²/2 pairs. O(n²) space.

**"The subgrid must be at least h rows high."**
Store the first row with this pair for each letter and each pair of columns. A repetition counts only if the current row is at least h − 1 rows below it. But now a repetition that is too close doesn't end the letter. A pair can come up to h − 1 times before it succeeds. So the limit grows to O(k · n² · h) time, with O(k · n²) space for the row numbers.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Calling the solution O(n³) because of three nested loops.** The loops over pairs are limited over all rows together. Count what is used up, not how the loops are nested.
- **Trusting tests with random letters.** With random letters, Approach 3 looks fast as well. The hard inputs have many letters with the answer NO.
- **Thinking that a frequent letter must have a subgrid.** In the grid `AAB`, `BAA`, `ABA`, six of nine squares are A, and the answer is NO.
- **Comparing only neighbouring rows.** The two rows can be far apart, like the rows 1 and 4 in Example 1.

### Implementation mistakes

> [!MISTAKE] One mark for all letters
> If `seen[i][j]` only says "some letter had this pair", Example 2 gives `YES`, `YES` instead of `YES`, `NO`. In Example 1, C gets a wrong `YES` too (both verified).

- **Not emptying the lists.** Without `size[x] = 0`, the columns of all rows pile up. Example 2 ends with an `ArrayIndexOutOfBoundsException` for index 3 (verified).
- **Not stopping at the first repetition.** The answers stay right, but a grid full of A then needs 1.35 · 10^10 steps.
- **In Approach 2: one common column of any letter.** If `once` is only a yes/no value, two rows `AB` and `AB` give YES for B, although each letter has only one common column (verified).
- **Printing only the letters that appear.** There must be exactly k lines.

## 12. Pattern recognition

**The pattern:** look for a repetition among a limited number of possibilities. Each step uses up one of them, so the search must end soon. This is the pigeonhole principle as a limit for the running time.

**Signals in the problem statement:**

- "Is there at least one?" instead of "how many?".
- Two things must agree in two places: two rows with the same pair of columns.
- The number of possible pairs is small enough for a table, about n²/2.
- The direct solution is slow only when the answer is NO.

**Related problems in this list:**

- [[cses-corner-subgrid-count|Corner Subgrid Count]]: the same figure, but all of them must be counted. There the early stop is not possible.
- [[cses-same-sum-subsets|Same Sum Subsets]]: also uses the pigeonhole principle, to show that a repetition must exist.
- [[nc-detect-squares|Detect Squares]]: finds the missing corners of a square from stored points.
- [[cses-hamming-distance|Hamming Distance]]: compares all pairs of rows with bits, as in Approach 3.
- [[cses-all-letter-subgrid-count-i|All Letter Subgrid Count I]]: another grid of letters, with a condition on the inside.

**Takeaway:** if you search for the first repetition, count the possible values. This number limits the steps, however long the input is.

## 13. 60-second revision card

**Key insight:** a valid subgrid is a pair of columns that has the same letter in two rows. There are only n(n − 1)/2 pairs, so a letter either finds a repetition or runs out of new pairs.

**Invariant:** for a letter without YES, bit x of `seen[i][j]` tells whether an earlier row has the letter x in both columns.

**Complexity:** O(k · n²) time, at most 117 million steps for the pairs. O(n²) space, 36 MB.

**Code skeleton:**

```java title="Corner Subgrid Check with marked pairs of columns"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.StringTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        StringTokenizer st = new StringTokenizer(in.readLine());
        int n = Integer.parseInt(st.nextToken()), k = Integer.parseInt(st.nextToken());
        boolean[] found = new boolean[k];
        int[][] seen = new int[n][n], columns = new int[k][n];
        for (int r = 0; r < n; r++) {
            String line = in.readLine().trim();
            int[] size = new int[k];
            for (int i = 0; i < n; i++) {
                int x = line.charAt(i) - 'A';
                columns[x][size[x]++] = i;
            }
            for (int x = 0; x < k; x++) {
                for (int a = 0; a < size[x] && !found[x]; a++) {
                    for (int b = a + 1; b < size[x] && !found[x]; b++) {
                        int i = columns[x][a], j = columns[x][b];
                        found[x] = (seen[i][j] >> x & 1) == 1;
                        seen[i][j] |= 1 << x;
                    }
                }
            }
        }
        StringBuilder out = new StringBuilder();
        for (boolean f : found) out.append(f ? "YES\n" : "NO\n");
        System.out.print(out);
    }
}
```

**Main traps:**

- One bit per letter in the marks.
- Stop at the first repetition, and skip finished letters.
- Empty the lists for each row.
- Print k lines, also for letters that don't appear.

**What to say in one breath:** "I go through the rows. For each letter I take all pairs of its columns in this row, and look whether an earlier row had the same pair. If yes, this letter is done with YES. If no, I mark the pair. There are only n²/2 pairs, so each letter needs at most that many steps, and 26 letters need at most 117 million."
