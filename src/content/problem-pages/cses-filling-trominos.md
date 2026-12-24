---
problemId: cses-filling-trominos
title: Filling Trominos
source: cses
sourceUrl: https://cses.fi/problemset/task/2423
difficulty: hard
patterns: [construction, tiling, case-analysis, backtracking]
relatedLessons: [a2-matrix, a9-constraint-backtracking, a8-graph-coloring, a14-edge-cases]
companies: []
timeToSolve: 45
---

## 1. Problem restatement

You have a grid with n rows and m columns, and pieces with the shape of an L. A piece covers three squares: a corner square, one neighbour beside it, and one neighbour above or below it. You may turn the pieces. Cover the whole grid, without gaps and without overlaps.

Print `YES` and the filled grid, or `NO` if it can't be done. In the grid, each piece is shown by one letter from A to Z. Two squares that share a side must have the same letter exactly when they belong to the same piece. So you may use a letter again, but not for two pieces that touch along a side. One input has t tests.

**Example 1** (the CSES example)

```text
Input    Output
2        YES
4 6      AADDBB
4 7      ACCDEB
         BCAEEC
         BBAACC
         NO
```

The first grid has 24 squares and 8 pieces. The second one has 28 squares, and 28 isn't divisible by 3.

**Example 2** (an extra example)

```text
Input    Output
3        YES
3 4      AABB
3 5      ACBA
5 9      CCAA
         NO
         YES
         AABBAABBA
         ACCBDABAA
         BBCDDCCBB
         BABBACDBA
         AABAADDAA
```

The second grid has 15 squares, but there is still no filling.

**What the problem statement guarantees**

- 1 ≤ t ≤ 100.
- 1 ≤ n, m ≤ 100.
- Any valid filling is accepted.
- Time limit: 1 second (memory limit 512 MB).

## 2. Practice first: try it before reading on

If you have not solved this yet, stop here and try. Take squared paper. You will find most of the cases by drawing.

**How to practise**

1. Set a timer for 45 minutes and talk out loud.
2. Put two pieces together so that they form a rectangle.
3. Which grids can you fill with this rectangle and its turned version? Try 6 × 6, 6 × 7 and 4 × 9.
4. Try 3 × 5. Start in the left column, and see what is forced.
5. Find a filling for 5 × 9. This is the hard one.
6. Think about the letters separately. How many letters do you need at most?

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> Two pieces form a rectangle with 2 × 3 squares. So don't think in single pieces, but in such blocks. Which side of the grid must be divisible by 3, and what does the other side need?

> [!HINT] Hint 2: the kind of tool you need
> Let the number of rows be divisible by 3 (otherwise turn the grid). If the number of columns is even, blocks with 3 rows and 2 columns fill everything. If it is odd and the number of rows is even, use the first three columns for blocks with 2 rows and 3 columns. What is left if both numbers are odd?

> [!HINT] Hint 3: almost the whole plan
> If both are odd, blocks alone can't work, because their area is even. Find one filling of 9 × 5 by a small search or by hand, and put it into a corner. To its right, the number of columns is even. Below it, the number of rows is even. The answer is NO if the area isn't divisible by 3, if a side is 1, or if one side is 3 and the other one is odd. For the letters, go through the pieces and give each one the first letter that no touching piece has.

**Check yourself before revealing the walkthrough**

- [ ] 2 × 3 and 3 × 2 give YES
- [ ] 1 × 3, 3 × 3 and 3 × 5 give NO
- [ ] 5 × 9 and 9 × 5 give YES
- [ ] 6 × 7 works, where blocks in both directions are needed
- [ ] No two different pieces with the same letter touch along a side

## 3. Interview script: understand the problem (≈4 min)

**Me:** Every piece covers three squares in an L, never three in a row?

**Interviewer:** Right, only L-shapes, in all four directions.

**Me:** And the letters are only a way to show the pieces. I could use a letter many times?

**Interviewer:** Yes, but pieces that touch along a side need different letters.

**Me:** What if they touch only at a corner?

**Interviewer:** Then they may be equal. Only squares with a common side count.

**Me:** So there are two problems: place the pieces, and choose the letters. The first thing I see is that the area must be divisible by 3. Is that enough? Let me try 3 × 5 from the left.

```text
. . . . .       The left column has 3 squares.
. . . . .       A piece covers 1 or 2 of them.
. . . . .

A A . . .       2 squares by one piece, 1 by another one:
A B . . .       together they fill the first two columns.
B B . . .       Then 3 x 3 is left, then 3 x 1. Stuck.
```

**Me:** So 3 × 5 seems impossible, although 15 is divisible by 3. I have to find out exactly which sizes fail.

**Interviewer:** Good. How large is the largest grid?

**Me:** 100 × 99, that's 3300 pieces, and 100 tests. So no search over the whole grid.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| n, m ≤ 100 | Up to 10,000 squares. A search over all placements is hopeless, but a rule per block is easy. |
| t ≤ 100 | At most 10^6 squares in total. A fixed number of steps per square is fine. |
| Only letters A to Z | At most 26 letters, so I must use them again. I need a rule that never runs out of letters. |
| Any valid filling | I may choose the most regular one. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| Straight pieces don't exist | A side of length 1 is always impossible. |
| Touching along a side matters, corners don't | The rule for the letters looks at four neighbours per square. |
| Letters can be used again | The letters can be chosen after all pieces are placed. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| The letters may start again in each test | The grids are independent. |
| After NO, no grid is printed | The example shows it. |

### Edge cases I will keep in mind

- A side of length 1: 1 × 3.
- The smallest grids: 2 × 3 and 3 × 2.
- 3 × odd, in both directions: 3 × 5 and 9 × 3.
- Both sides odd: 5 × 9, 9 × 5, 9 × 9 and 15 × 7.
- Even and odd: 6 × 7.
- The area is not divisible by 3: 4 × 7.
- 100 × 99, a hundred times.

## 4. Think out loud: from first idea to best solution

> "I can search for a filling, square by square. That works for small grids and shows me which sizes fail. For large grids, I cut off blocks of two pieces, so that only a narrow grid is left. And in the end I need only one special picture, for 9 × 5, and blocks for the rest."

### Approach 1: Cover the first empty square (too slow)

#### What I say out loud

> "I look for the first empty square, row by row. Some piece must cover it. There are only four ways. I try them one after the other, and go back when an empty square can't be covered."

#### Intuition

Everything above the first empty square, and to the left in its row, is full. So the piece can only go to the right and down. These are the four ways, with `*` for the first empty square:

```text
* o      * o      *        *
o          o      o o    o o
```

Because one of them must be in the filling, trying only these four loses nothing. This is **backtracking** in a fixed order.

#### Algorithm

1. If the area isn't divisible by 3, the answer is `NO`.
2. Find the first empty square. If there is none, the grid is full.
3. For each of the four ways: if all squares are inside the grid and empty, write the number of the piece into them and go on with step 2. If that fails, empty the squares again.
4. When the grid is full, choose the letters: go through the pieces. Give each one the first letter that no touching piece has.

#### Why it is correct

The first empty square must be covered in any filling, and the four ways are all the ways. So the search finds a filling if there is one.

**The letters never run out:** around an L there are only seven squares that share a side with it.

```text
      1
    2 L 3
    4 L L 5
      6 7
```

The square 3 touches two squares of the L, so it counts once. So at most seven pieces touch it. They have at most seven different letters, and one of the eight letters A to H is always free.

#### Dry run

A grid with 3 rows and 4 columns. Squares are written as (row, column).

| Piece | First empty square | Way | Squares | What happens next |
|---|---|---|---|---|
| 1 | (1,1) | 1st | (1,1) (1,2) (2,1) | |
| 2 | (1,3) | 1st | (1,3) (1,4) (2,3) | |
| 3 | (2,2) | 3rd | (2,2) (3,2) (3,3) | (2,4) is next, but no way fits: go back |
| 3 | (2,2) | 4th | (2,2) (3,2) (3,1) | |
| 4 | (2,4) | 4th | (2,4) (3,4) (3,3) | full |

The letters: piece 1 gets A, piece 2 gets B. Piece 3 touches both, so it gets C. Piece 4 touches B and C, so it gets A again. The grid is `AABB`, `ACBA`, `CCAA`.

#### Java code

```java title="Approach 1: cover the first empty square (only for small grids)"
import java.util.Scanner;

public class Main {
    /** The four ways to cover the first empty square: rows and columns of the two other squares, seen from it. */
    static final int[][] SHAPES = {{0, 1, 1, 0}, {0, 1, 1, 1}, {1, 0, 1, 1}, {1, 0, 1, -1}};

    public static void main(String[] args) {
        Scanner in = new Scanner(System.in);
        int t = in.nextInt();
        StringBuilder out = new StringBuilder();
        while (t-- > 0) {
            int n = in.nextInt(), m = in.nextInt();
            int[][] id = new int[n][m];                     // id[r][c] = number of the tromino, 0 = empty
            if (n * m % 3 == 0 && search(id, m, 0, 1)) {
                out.append("YES\n");
                print(id, out);
            } else {
                out.append("NO\n");
            }
        }
        System.out.print(out);
    }

    /** Covers the first width columns, square by square. next = number of the next tromino. */
    static boolean search(int[][] id, int width, int k, int next) {
        while (k < id.length * width && id[k / width][k % width] != 0) k++;
        if (k == id.length * width) return true;
        int r = k / width, c = k % width;
        for (int[] s : SHAPES) {
            int r1 = r + s[0], c1 = c + s[1], r2 = r + s[2], c2 = c + s[3];
            if (r2 >= id.length || c1 >= width || c2 < 0 || c2 >= width || id[r1][c1] != 0 || id[r2][c2] != 0) continue;
            id[r][c] = id[r1][c1] = id[r2][c2] = next;
            if (search(id, width, k + 1, next + 1)) return true;
            id[r][c] = id[r1][c1] = id[r2][c2] = 0;
        }
        return false;
    }

    /** Gives each tromino the first letter that no neighbour has. */
    static void print(int[][] id, StringBuilder out) {
        int n = id.length, m = id[0].length;
        char[][] letter = new char[n][m];
        for (int r = 0; r < n; r++) {
            for (int c = 0; c < m; c++) {
                if (letter[r][c] != 0) continue;
                int used = 0;                               // bit k is set if a neighbour has the letter k
                for (int y = r; y <= Math.min(n - 1, r + 1); y++) {
                    for (int x = Math.max(0, c - 1); x <= Math.min(m - 1, c + 1); x++) {
                        if (id[y][x] != id[r][c]) continue;
                        if (y > 0 && letter[y - 1][x] != 0) used |= 1 << letter[y - 1][x] - 'A';
                        if (x > 0 && letter[y][x - 1] != 0) used |= 1 << letter[y][x - 1] - 'A';
                        if (y < n - 1 && letter[y + 1][x] != 0) used |= 1 << letter[y + 1][x] - 'A';
                        if (x < m - 1 && letter[y][x + 1] != 0) used |= 1 << letter[y][x + 1] - 'A';
                    }
                }
                char free = (char) ('A' + Integer.numberOfTrailingZeros(~used));
                for (int y = r; y <= Math.min(n - 1, r + 1); y++) {
                    for (int x = Math.max(0, c - 1); x <= Math.min(m - 1, c + 1); x++) {
                        if (id[y][x] == id[r][c]) letter[y][x] = free;
                    }
                }
            }
        }
        for (char[] row : letter) out.append(row).append('\n');
    }
}
```

`print` goes through the rows, and at the first square of each piece it looks at all neighbours of the piece. All squares of the piece lie in the same row or the next one, at most one column away.

#### Time complexity

**Exponential:** at most 4^(nm/3) ways, since each piece has four ways. In counted runs, 9 × 9 needed 691 placements and 5 × 15 needed 7,077. 5 × 99 was not finished after 50 million. The impossible sizes are bad too: 3 × 21 needed about 4.6 million steps to say NO.

Choosing the letters takes O(n · m): a fixed number of looks per piece.

#### Space complexity

**O(n · m)** for the grid. The recursion is nm/3 calls deep.

#### The bridge to the next approach

> "Most of a large grid is boring. Two pieces make a block with 3 rows and 2 columns, and I can put such blocks next to each other without any search. So I cut off blocks until only a narrow grid is left, and I search only there. But first I need the exact rule for NO, because the search is terrible at proving it."

### Approach 2: Cut off blocks and search only the rest

#### What I say out loud

> "One side must be divisible by 3. I turn the grid so that this is the number of rows. Then I can remove two columns at once, by filling them with 3 × 2 blocks. I do this as long as the smaller grid still has a filling. What's left has 2, 3 or 5 columns, and there the search is quick."

#### Intuition

**The block:**

```text
A A        3 rows, 2 columns          A A B        turned:
A B                                   A B B        2 rows, 3 columns
B B
```

**When is it impossible?** Three rules, and I can prove each one.

1. The area isn't divisible by 3. Each piece covers three squares.
2. A side is 1. An L needs two rows and two columns.
3. One side is 3 and the other one is odd. Look at the first column of a grid with 3 rows. If three pieces cover its three squares, each of them needs two squares in the second column. That's six, but there are only three. So one piece covers two squares of the column, and another one covers the third square. They use 1 + 2 = 3 squares of the second column. So the first two columns are filled exactly, and the same is true for the next two. In the end, one column is left over if their number is odd.

**Everything else is possible.** Approach 3 proves that. Here the code only relies on it.

**What is left after cutting?** For 6 × 7, two pairs of columns are cut off, and 6 × 3 remains:

```text
           columns 1-3        4-5      6-7
rows 1-3     search         block    block
rows 4-6     search         block    block
```

Notice that the cut goes on only while `possible(h, w - 2)` is true. With 6 rows, 3 columns are fine, but 1 column isn't, so the cutting stops. With an odd number of rows, 3 columns are impossible, so it stops at 5.

#### Algorithm

1. If one of the three rules says impossible, print `NO`.
2. If n is divisible by 3, use h = n rows and w = m columns. Otherwise swap the two, and turn the result back in the end.
3. While h × (w − 2) is possible: fill the last two columns with 3 × 2 blocks, and set w = w − 2.
4. Fill the remaining w columns with the search of Approach 1.
5. Choose the letters.

#### Why it is correct

If the area is divisible by 3, then n or m is divisible by 3, because 3 is a prime number. The blocks fit because h is divisible by 3. The remaining grid has a filling by the rule, and the search finds it.

The rule itself: the NO part is proved above, the YES part in Approach 3.

What is left has w = 2 if the number of columns is even. It has w = 3 if w is odd and h is even, and w = 5 if both are odd.

#### Dry run

6 × 7: h = 6, w = 7.

| Step | w before | What happens | w after |
|---|---|---|---|
| Cut | 7 | 6 × 5 is possible: two blocks, pieces 1 to 4, in columns 6 and 7 | 5 |
| Cut | 5 | 6 × 3 is possible: pieces 5 to 8 in columns 4 and 5 | 3 |
| Stop | 3 | 6 × 1 is impossible | 3 |
| Search | 3 | piece 9: (1,1) (1,2) (2,1), piece 10: (1,3) (2,3) (2,2) | |
| Search | 3 | piece 11: (3,1) (3,2) (4,1), piece 12: (3,3) (4,3) (4,2) | |
| Search | 3 | piece 13: (5,1) (5,2) (6,1), piece 14: (5,3) (6,3) (6,2) | full |

The search never had to go back here.

#### Java code

```java title="Approach 2: cut off blocks and search only the rest"
import java.util.Scanner;

public class Main {
    /** The four ways to cover the first empty square: rows and columns of the two other squares, seen from it. */
    static final int[][] SHAPES = {{0, 1, 1, 0}, {0, 1, 1, 1}, {1, 0, 1, 1}, {1, 0, 1, -1}};

    public static void main(String[] args) {
        Scanner in = new Scanner(System.in);
        int t = in.nextInt();
        StringBuilder out = new StringBuilder();
        while (t-- > 0) {
            int n = in.nextInt(), m = in.nextInt();
            if (!possible(n, m)) {
                out.append("NO\n");
                continue;
            }
            out.append("YES\n");
            print(n % 3 == 0 ? cover(n, m) : transpose(cover(m, n)), out);
        }
        System.out.print(out);
    }

    static boolean possible(int n, int m) {
        if (n * m % 3 != 0 || n < 2 || m < 2) return false;
        return !(n == 3 && m % 2 == 1) && !(m == 3 && n % 2 == 1);
    }

    /** Covers h rows and w columns, where h is divisible by 3. */
    static int[][] cover(int h, int w) {
        int[][] id = new int[h][w];
        int next = 1;
        while (possible(h, w - 2)) {                        // cover the last two columns with 3 x 2 blocks
            w -= 2;
            for (int r = 0; r < h; r += 3) {
                id[r][w] = id[r][w + 1] = id[r + 1][w] = next++;
                id[r + 1][w + 1] = id[r + 2][w] = id[r + 2][w + 1] = next++;
            }
        }
        search(id, w, 0, next);                             // 2, 3 or 5 columns are left
        return id;
    }

    static int[][] transpose(int[][] id) {
        int[][] turned = new int[id[0].length][id.length];
        for (int r = 0; r < id.length; r++) {
            for (int c = 0; c < id[0].length; c++) turned[c][r] = id[r][c];
        }
        return turned;
    }

    /** Covers the first width columns, square by square. next = number of the next tromino. */
    static boolean search(int[][] id, int width, int k, int next) {
        while (k < id.length * width && id[k / width][k % width] != 0) k++;
        if (k == id.length * width) return true;
        int r = k / width, c = k % width;
        for (int[] s : SHAPES) {
            int r1 = r + s[0], c1 = c + s[1], r2 = r + s[2], c2 = c + s[3];
            if (r2 >= id.length || c1 >= width || c2 < 0 || c2 >= width || id[r1][c1] != 0 || id[r2][c2] != 0) continue;
            id[r][c] = id[r1][c1] = id[r2][c2] = next;
            if (search(id, width, k + 1, next + 1)) return true;
            id[r][c] = id[r1][c1] = id[r2][c2] = 0;
        }
        return false;
    }

    /** Gives each tromino the first letter that no neighbour has. */
    static void print(int[][] id, StringBuilder out) {
        int n = id.length, m = id[0].length;
        char[][] letter = new char[n][m];
        for (int r = 0; r < n; r++) {
            for (int c = 0; c < m; c++) {
                if (letter[r][c] != 0) continue;
                int used = 0;                               // bit k is set if a neighbour has the letter k
                for (int y = r; y <= Math.min(n - 1, r + 1); y++) {
                    for (int x = Math.max(0, c - 1); x <= Math.min(m - 1, c + 1); x++) {
                        if (id[y][x] != id[r][c]) continue;
                        if (y > 0 && letter[y - 1][x] != 0) used |= 1 << letter[y - 1][x] - 'A';
                        if (x > 0 && letter[y][x - 1] != 0) used |= 1 << letter[y][x - 1] - 'A';
                        if (y < n - 1 && letter[y + 1][x] != 0) used |= 1 << letter[y + 1][x] - 'A';
                        if (x < m - 1 && letter[y][x + 1] != 0) used |= 1 << letter[y][x + 1] - 'A';
                    }
                }
                char free = (char) ('A' + Integer.numberOfTrailingZeros(~used));
                for (int y = r; y <= Math.min(n - 1, r + 1); y++) {
                    for (int x = Math.max(0, c - 1); x <= Math.min(m - 1, c + 1); x++) {
                        if (id[y][x] == id[r][c]) letter[y][x] = free;
                    }
                }
            }
        }
        for (char[] row : letter) out.append(row).append('\n');
    }
}
```

#### Time complexity

**O(n · m)** for the blocks and the letters, plus the search. For the search I have no formula, but there are only a few cases: up to 100 rows and 2, 3 or 5 columns. I ran all sizes up to 100 × 100 and counted. The worst one was 99 rows and 5 columns with 312 placements. So the search costs next to nothing. All 100 tests with the largest grid took about 0.1 seconds on my laptop.

#### Space complexity

**O(n · m)** for the grid. The recursion is at most 165 calls deep, for 99 × 5.

#### The bridge to the next approach

> "The search is now only a detail. With 2 or 3 columns, it finds blocks again. The only real search is for 5 columns and an odd number of rows. If I know one filling for 9 × 5, I can build that too: below it, the number of rows is even. Then nothing is searched, and I have a proof for all sizes."

### Approach 3: Blocks and one 9 × 5 picture (recommended)

#### What I say out loud

> "The number of rows h is divisible by 3. If w is even, I use 3 × 2 blocks. If w is odd and h is even, the first three columns get 2 × 3 blocks, and the rest is even. If both are odd, I put a fixed 9 × 5 filling into the corner. Then the part on the right has an even width, and the part below has an even height."

#### Intuition

Blocks have 6 squares. If both sides are odd, the area is odd, so blocks alone can't fill it. I need one special piece of the puzzle with an odd area, and the smallest one is 9 × 5 with 45 squares. The search of Approach 1 finds it after 27 placements:

```text
A A B B C
A D B C C        15 pieces, A to O.
E D D F F        Here every piece has its own letter.
E E G F H
I G G H H
I I J J K
L L J K K
L M N N O
M M N O O
```

This is 15 × 7, where both sides are odd:

```text
              columns 1-5       6-7
rows 1-9    +-------------+  +-------+
            |  fixed 9x5  |  |  3x2  |
            +-------------+  +-------+
              1-3     4-7
rows 10-15  +-----+ +---------+
            | 2x3 | |   3x2   |
            +-----+ +---------+
```

Notice that below row 9, there are 6 rows, an even number. So this part is the case "h even" again.

The decision is short:

```mermaid title="Which blocks for h rows and w columns, with h divisible by 3"
flowchart TD
    A["w even?"] -->|yes| B["3 x 2 blocks everywhere"]
    A -->|no| C["h even?"]
    C -->|yes| D["columns 1–3: 2 x 3 blocks; rest: 3 x 2 blocks"]
    C -->|no| E["9 x 5 in the corner"]
    E --> F["right of it: w − 5 is even"]
    E --> G["below it: h − 9 is even"]
```

#### Algorithm

1. Use the three rules. If one of them applies, print `NO`.
2. Turn the grid if n isn't divisible by 3. Now h is divisible by 3.
3. If w is even: `wide`, only 3 × 2 blocks.
4. If w is odd and h is even: `odd`, with 2 × 3 blocks in the first three columns and 3 × 2 blocks in the rest.
5. If both are odd: copy the fixed picture into the corner. Use `wide` for the 9 rows to its right, and `odd` for all rows below it.
6. Choose the letters as before.

#### Why it is correct

I show that every part has a size that fits.

- **w even:** h is divisible by 3 and w by 2, so the 3 × 2 blocks fit exactly.
- **w odd, h even:** w isn't 1, so w ≥ 3. The first three columns have an even number of rows, so 2 × 3 blocks fit. The other w − 3 columns are an even number, and h is divisible by 3.
- **Both odd:** h is odd and divisible by 3, so h is 3, 9, 15, … The case h = 3 with odd w is excluded by the rules. So h ≥ 9. And w is odd, not 1, and not 3 (with h odd, that's excluded too). So w ≥ 5, and the picture fits. The part on the right has 9 rows and w − 5 columns, an even number. The part below has h − 9 rows, which is even and divisible by 3, and an odd number w of columns: the second case.

So for every size that isn't excluded, the program builds a filling. Together with the proof of the three rules, this decides every grid. The turned filling is right too, because a turned L is an L.

The letters are right by the argument with the seven neighbours in Approach 1.

**The 30-second version to say to the interviewer:**

> "The area must be divisible by 3, no side may be 1, and 3 times odd is impossible, because in three rows the pieces always fill two columns at a time. Otherwise, let the number of rows be divisible by 3. Two pieces form a 3 by 2 block. An even width needs only these blocks. An odd width with an even height gets three columns of turned blocks first. If both are odd, a fixed 9 by 5 filling in the corner leaves even parts. For the letters, each piece has at most seven neighbours, so eight letters are enough."

#### Dry run

5 × 9. 5 isn't divisible by 3, so the program covers h = 9, w = 5 and turns the result.

| Step | Part | What is placed |
|---|---|---|
| Rules | 45 squares, no side is 1 or 3 | possible |
| Both odd | rows 1–9, columns 1–5 | the fixed picture, pieces 1 to 15 |
| `wide` | rows 1–9, columns 6 to 5 | nothing |
| `odd` | rows 10 to 9 | nothing |
| Turn | 5 rows, 9 columns | rows become columns |
| Letters | | A, B, C and D are enough |

The output is the last grid of Example 2.

And 15 × 7:

| Step | Part | What is placed |
|---|---|---|
| Both odd | rows 1–9, columns 1–5 | pieces 1 to 15 |
| `wide` | rows 1–9, columns 6–7 | three 3 × 2 blocks |
| `odd` | rows 10–15, columns 1–3 | three 2 × 3 blocks |
| `wide` inside `odd` | rows 10–15, columns 4–7 | four 3 × 2 blocks |

That's 45 + 18 + 18 + 24 = 105 squares, all of them.

#### Java code

```java title="Approach 3: blocks and one 9 x 5 picture (recommended)"
import java.util.Scanner;

public class Main {
    /** A covering of 9 rows and 5 columns: equal letters are one tromino. */
    static final String[] NINE_BY_FIVE = {
        "AABBC", "ADBCC", "EDDFF", "EEGFH", "IGGHH",
        "IIJJK", "LLJKK", "LMNNO", "MMNOO"
    };
    static int[][] id;                                      // id[r][c] = number of the tromino
    static int next;

    public static void main(String[] args) {
        Scanner in = new Scanner(System.in);
        int t = in.nextInt();
        StringBuilder out = new StringBuilder();
        while (t-- > 0) {
            int n = in.nextInt(), m = in.nextInt();
            if (!possible(n, m)) {
                out.append("NO\n");
                continue;
            }
            out.append("YES\n");
            print(n % 3 == 0 ? cover(n, m) : transpose(cover(m, n)), out);
        }
        System.out.print(out);
    }

    static boolean possible(int n, int m) {
        if (n * m % 3 != 0 || n < 2 || m < 2) return false;
        return !(n == 3 && m % 2 == 1) && !(m == 3 && n % 2 == 1);
    }

    /** Covers h rows and w columns, where h is divisible by 3. */
    static int[][] cover(int h, int w) {
        id = new int[h][w];
        next = 1;
        if (w % 2 == 0) {
            wide(0, 0, h, w);
        } else if (h % 2 == 0) {
            odd(0, h, w);
        } else {                                            // h >= 9 and w >= 5
            for (int r = 0; r < 9; r++) {
                for (int c = 0; c < 5; c++) id[r][c] = NINE_BY_FIVE[r].charAt(c) - 'A' + 1;
            }
            next = 16;
            wide(0, 5, 9, w);
            odd(9, h, w);
        }
        return id;
    }

    /** Rows top to bottom - 1, an even number of columns from left on: blocks with 3 rows and 2 columns. */
    static void wide(int top, int left, int bottom, int right) {
        for (int r = top; r < bottom; r += 3) {
            for (int c = left; c < right; c += 2) {
                id[r][c] = id[r][c + 1] = id[r + 1][c] = next++;
                id[r + 1][c + 1] = id[r + 2][c] = id[r + 2][c + 1] = next++;
            }
        }
    }

    /** An even number of rows, divisible by 3, and an odd number of columns: first 2 x 3 blocks, then 3 x 2 blocks. */
    static void odd(int top, int bottom, int right) {
        for (int r = top; r < bottom; r += 2) {
            id[r][0] = id[r][1] = id[r + 1][0] = next++;
            id[r][2] = id[r + 1][1] = id[r + 1][2] = next++;
        }
        wide(top, 3, bottom, right);
    }

    static int[][] transpose(int[][] id) {
        int[][] turned = new int[id[0].length][id.length];
        for (int r = 0; r < id.length; r++) {
            for (int c = 0; c < id[0].length; c++) turned[c][r] = id[r][c];
        }
        return turned;
    }

    /** Gives each tromino the first letter that no neighbour has. */
    static void print(int[][] id, StringBuilder out) {
        int n = id.length, m = id[0].length;
        char[][] letter = new char[n][m];
        for (int r = 0; r < n; r++) {
            for (int c = 0; c < m; c++) {
                if (letter[r][c] != 0) continue;
                int used = 0;                               // bit k is set if a neighbour has the letter k
                for (int y = r; y <= Math.min(n - 1, r + 1); y++) {
                    for (int x = Math.max(0, c - 1); x <= Math.min(m - 1, c + 1); x++) {
                        if (id[y][x] != id[r][c]) continue;
                        if (y > 0 && letter[y - 1][x] != 0) used |= 1 << letter[y - 1][x] - 'A';
                        if (x > 0 && letter[y][x - 1] != 0) used |= 1 << letter[y][x - 1] - 'A';
                        if (y < n - 1 && letter[y + 1][x] != 0) used |= 1 << letter[y + 1][x] - 'A';
                        if (x < m - 1 && letter[y][x + 1] != 0) used |= 1 << letter[y][x + 1] - 'A';
                    }
                }
                char free = (char) ('A' + Integer.numberOfTrailingZeros(~used));
                for (int y = r; y <= Math.min(n - 1, r + 1); y++) {
                    for (int x = Math.max(0, c - 1); x <= Math.min(m - 1, c + 1); x++) {
                        if (id[y][x] == id[r][c]) letter[y][x] = free;
                    }
                }
            }
        }
        for (char[] row : letter) out.append(row).append('\n');
    }
}
```

The pieces get numbers first. `next = 16` after the picture, because it has the numbers 1 to 15.

#### Time complexity

**O(n · m)** per test in the worst case: each square is written once, and choosing the letters takes a fixed number of looks per piece. For 100 tests with 99 × 100 squares, that's about 10^6 squares, and the program took about 0.1 seconds on my laptop. The output has n · m letters, so this is optimal for the YES cases. A NO takes O(1).

#### Space complexity

**O(n · m)** for the numbers and the letters.

## 5. Comparison table

n and m are the sides of the grid.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Search the whole grid | exponential | O(4^(nm/3)) | O(n · m) |
| 2. Blocks, search the rest | O(n · m) for all sizes up to 100 | exponential in theory for 5 columns; at most 312 placements measured | O(n · m) |
| 3. Blocks and one picture | O(n · m) | O(n · m) | O(n · m) |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Search the whole grid | No idea needed, finds the picture and the rule | Slow above about 80 squares, very slow for NO | To explore small sizes |
| 2. Blocks, search the rest | You don't need to know the picture | Speed is measured, not proved | If you can't find 9 × 5 by hand in the interview |
| 3. Blocks and one picture | Full proof, no search | A fixed picture in the code | The final answer |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 3, if you have the picture. In an interview, you won't know it by heart. Then say that a small search finds it, write that search, and you have Approach 2. Both are good answers.

**Is it optimal?** Yes. The output has n · m letters.

**When another one is better in practice:** Approach 2 is easier to trust, because a wrong letter in a fixed picture is hard to see. If you use the picture, test 5 × 9 and 9 × 5.

**Where to stop:** when all cases are covered and the rule for NO is proved. Using fewer letters isn't asked for.

## 7. Interview script: code it and test it

### What I say while coding

> "I write the rule first, as a function: divisible by 3, no side below 2, not 3 times odd in either direction."

> "I separate placing from letters. Placing writes a number for each piece. So I don't have to think about equal letters while I place blocks."

> "`cover` always gets a number of rows that is divisible by 3. If n isn't, I call it with the sides swapped and transpose the result."

> "`wide` fills a rectangle with 3 × 2 blocks. If the rectangle is empty, its loops do nothing. So I need no special cases for w = 5 or h = 9."

> "For the letters, I collect the used ones in the bits of an int. The first zero bit is the first free letter."

### Testing out loud

**A normal case, 6 × 7:** h = 6 is even, w = 7 is odd. Columns 1 to 3 get three 2 × 3 blocks, columns 4 to 7 get four 3 × 2 blocks. The first row is `AABAABB`. 18 + 24 = 42 squares. Correct.

**1 × 3:** the area is divisible by 3, but a side is 1. `NO`. Correct.

**2 × 3 and 3 × 2:** one block each, for 2 × 3 it is turned. Both `YES`. Correct.

**3 × 5 and 9 × 3:** 3 times odd, in both directions. `NO`. Correct.

**4 × 7:** 28 squares. `NO`. Correct.

**5 × 9 and 9 × 5:** the fixed picture, turned for 5 × 9. `YES`. Correct.

**9 × 9:** the picture, and to the right six 3 × 2 blocks in columns 6 to 9. 45 + 36 = 81. Correct.

**15 × 7:** four parts with 45 + 18 + 18 + 24 = 105 squares. Correct.

**Tests by program:** for all grids with at most 36 squares, a separate search confirms the rule. For all 10,000 sizes up to 100 × 100, my tests check that Approaches 2 and 3 print only correct L-shapes. All three pass the one official CSES test stored with this site. It has a single grid, 15 × 5.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 4 min | Only L-shapes, letters can repeat, sides matter |
| Small grids | 7 min | The 2 × 3 block, why 3 × 5 fails |
| Cases | 8 min | Even width, even height, both odd |
| 9 × 5 | 5 min | By hand or with a small search |
| Letters | 4 min | Seven neighbours, eight letters |
| Code | 11 min | Rule, cover, transpose, letters |
| Test | 3 min | 5 × 9, 6 × 7 |
| Challenges and follow-ups | 3 min | Proof for 3 × odd |

**Where the time should go:** into the list of cases. The code for the letters is the longest part, so start it early.

**If you get stuck:**

1. Handle only an even number of columns first. That's one kind of block, and you have a running program.
2. If you don't find 9 × 5 on paper, let the computer search. It needs 27 placements.
3. If the letters confuse you, print numbers first and look at the picture.

## 9. Interviewer challenges

### About impossible grids

#### Prove that 3 × 5 has no filling.

**What they are testing:** whether your NO is a proof or a guess.

**How to reason:** look at the shorter side, and at the first column. Count how many squares the pieces need in the next column.

**What I say:** "The first column has three squares. A piece covers one or two of them. Three pieces with one square each would need six squares in the second column, which has three. So it is one piece with two squares and one piece with one square. The first one uses one square of the second column, the other one uses two. So two columns are filled exactly. The same argument holds for the rest. With five columns, one is left at the end, and nothing fits there."

**Nuance:** the argument works only for three rows. For five rows, pieces can cross the border after every column, and 5 × 9 has a filling.

#### Why is there nothing smaller than 9 × 5 for two odd sides?

**What they are testing:** whether you checked all small cases.

**How to reason:** both sides are odd, one is divisible by 3, none is 1, and 3 × odd is impossible.

**What I say:** "The side that is divisible by 3 must be odd and larger than 3, so it's at least 9. The other side is odd and neither 1 nor 3, so it's at least 5. So 9 × 5 is the smallest candidate, and it works."

**Nuance:** that it works can't be concluded from the counting. It needs the picture.

### About the letters

#### How do you know that 26 letters are enough?

**What they are testing:** whether you can bound the greedy choice.

**How to reason:** count the squares around one piece.

**What I say:** "Seven squares share a side with an L. Even if they all belong to different pieces with different letters, the eighth letter is free. So I never use more than A to H."

**Nuance:** this is greedy coloring: a graph in which everybody has at most d neighbours can be colored with d + 1 colors. The real outputs use fewer letters. I ran all 10,000 sizes up to 100 × 100: Approach 3 used only A to D, and Approach 2 also used E.

## 10. Follow-up questions the interviewer might ask

**"One square of the grid is missing, and the sides are a power of two."**
Then there is always a filling. Cut the grid into four quarters. Put one piece into the center, so that it covers one square of each quarter without the missing square. Now each quarter misses one square: recurse. O(n²) time for a side n, O(log n) recursion depth.

**"How many fillings are there?"**
Count row by row, with a bit mask that says which squares of the next row are already covered. With the shorter side m, there are 2^m masks. O(n · 2^m · c) time, where c is the number of ways to fill one row, and O(2^m) space. This is possible for small m only. [[cses-counting-tilings|Counting Tilings]] does it for dominoes.

**"Use straight pieces with three squares as well."**
Then a grid is possible if and only if its area is divisible by 3: put straight pieces along the side that is divisible by 3. O(n · m) time and space.

**"Use as few letters as possible."**
Greedy gives no promise about the smallest number. Checking whether three letters are enough for a given filling is a coloring problem, which is hard in general. For the regular blocks one could look for a repeating pattern by hand. Greedy stays O(n · m) time and space.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **"The area is divisible by 3, so it works."** 3 × 3, 3 × 5 and 1 × 3 are counterexamples.
- **Forgetting that both sides can be odd.** Blocks have six squares, so they can't fill 5 × 9. But the answer there is YES.
- **Checking 3 × odd in one direction only.** 9 × 3 is the same grid as 3 × 9, turned.

### Implementation mistakes

> [!MISTAKE] Using the same letters for every block
> Two blocks below each other then have pieces with the same letter that touch. If the choice of the letter ignores the squares above, 4 × 3 prints `AAB`, `ABB`, `AAB`, `ABB` (verified). The A pieces in rows 2 and 3 touch in the first column. A checker sees one group of six squares.

- **Not turning the grid.** For 4 × 6 without the swap, blocks with three rows run over the edge, and the program ends with an `ArrayIndexOutOfBoundsException` (verified). For 5 × 9 it's the same (verified). 4 × 3 hides the bug, because there the 2 × 3 blocks fit.
- **Leaving out the rule for 3 × odd.** For 3 × 3, the fixed picture is written over the edge: again an `ArrayIndexOutOfBoundsException` (verified). The same happens for 9 × 3 if the rule is tested in one direction only (verified).
- **Setting `next` wrong after the picture.** If the numbers 1 to 15 are used again, pieces far apart share a number. That does harm if two of them touch.

## 12. Pattern recognition

**The pattern:** a construction with building blocks. Find a small block that fills most of the grid, find out which remainders are left, and solve each remainder once.

**Signals in the problem statement:**

- Fill a grid with copies of one small shape.
- The limits are too large for a search, but the output is regular.
- YES or NO depends on divisibility and on a few small exceptions.

**Related problems in this list:**

- [[cses-counting-tilings|Counting Tilings]]: count the fillings with dominoes instead of building one.
- [[cses-grid-path-construction|Grid Path Construction]]: also cut off strips of width two until a small core is left.
- [[cses-grid-coloring-i|Grid Coloring I]]: letters in a grid that must differ from their neighbours.
- [[cses-distinct-sums-grid|Distinct Sums Grid]]: another grid with a regular construction and a small exception.

**Takeaway:** solve the even cases with blocks. Then one odd picture turns all odd cases into even ones.

## 13. 60-second revision card

**Key insight:** two pieces form a 2 × 3 block. With one fixed 9 × 5 filling for the case that both sides are odd, blocks fill everything that is possible.

**Invariant:** every part that is handed to `wide` has a height divisible by 3 and an even width. Every part for `odd` has a height divisible by 6 and an odd width of at least 3.

**Complexity:** O(n · m) time and space per test.

**Code skeleton:**

```java title="Filling Trominos with blocks"
import java.util.Scanner;

public class Main {
    /** A covering of 9 rows and 5 columns: equal letters are one tromino. */
    static final String[] NINE_BY_FIVE = {
        "AABBC", "ADBCC", "EDDFF", "EEGFH", "IGGHH",
        "IIJJK", "LLJKK", "LMNNO", "MMNOO"
    };
    static int[][] id;                                      // id[r][c] = number of the tromino
    static int next;

    public static void main(String[] args) {
        Scanner in = new Scanner(System.in);
        int t = in.nextInt();
        StringBuilder out = new StringBuilder();
        while (t-- > 0) {
            int n = in.nextInt(), m = in.nextInt();
            if (!possible(n, m)) {
                out.append("NO\n");
                continue;
            }
            out.append("YES\n");
            print(n % 3 == 0 ? cover(n, m) : transpose(cover(m, n)), out);
        }
        System.out.print(out);
    }

    static boolean possible(int n, int m) {
        if (n * m % 3 != 0 || n < 2 || m < 2) return false;
        return !(n == 3 && m % 2 == 1) && !(m == 3 && n % 2 == 1);
    }

    /** Covers h rows and w columns, where h is divisible by 3. */
    static int[][] cover(int h, int w) {
        id = new int[h][w];
        next = 1;
        if (w % 2 == 0) {
            wide(0, 0, h, w);
        } else if (h % 2 == 0) {
            odd(0, h, w);
        } else {                                            // h >= 9 and w >= 5
            for (int r = 0; r < 9; r++) {
                for (int c = 0; c < 5; c++) id[r][c] = NINE_BY_FIVE[r].charAt(c) - 'A' + 1;
            }
            next = 16;
            wide(0, 5, 9, w);
            odd(9, h, w);
        }
        return id;
    }

    /** Rows top to bottom - 1, an even number of columns from left on: blocks with 3 rows and 2 columns. */
    static void wide(int top, int left, int bottom, int right) {
        for (int r = top; r < bottom; r += 3) {
            for (int c = left; c < right; c += 2) {
                id[r][c] = id[r][c + 1] = id[r + 1][c] = next++;
                id[r + 1][c + 1] = id[r + 2][c] = id[r + 2][c + 1] = next++;
            }
        }
    }

    /** An even number of rows, divisible by 3, and an odd number of columns: first 2 x 3 blocks, then 3 x 2 blocks. */
    static void odd(int top, int bottom, int right) {
        for (int r = top; r < bottom; r += 2) {
            id[r][0] = id[r][1] = id[r + 1][0] = next++;
            id[r][2] = id[r + 1][1] = id[r + 1][2] = next++;
        }
        wide(top, 3, bottom, right);
    }

    static int[][] transpose(int[][] id) {
        int[][] turned = new int[id[0].length][id.length];
        for (int r = 0; r < id.length; r++) {
            for (int c = 0; c < id[0].length; c++) turned[c][r] = id[r][c];
        }
        return turned;
    }

    /** Gives each tromino the first letter that no neighbour has. */
    static void print(int[][] id, StringBuilder out) {
        int n = id.length, m = id[0].length;
        char[][] letter = new char[n][m];
        for (int r = 0; r < n; r++) {
            for (int c = 0; c < m; c++) {
                if (letter[r][c] != 0) continue;
                int used = 0;                               // bit k is set if a neighbour has the letter k
                for (int y = r; y <= Math.min(n - 1, r + 1); y++) {
                    for (int x = Math.max(0, c - 1); x <= Math.min(m - 1, c + 1); x++) {
                        if (id[y][x] != id[r][c]) continue;
                        if (y > 0 && letter[y - 1][x] != 0) used |= 1 << letter[y - 1][x] - 'A';
                        if (x > 0 && letter[y][x - 1] != 0) used |= 1 << letter[y][x - 1] - 'A';
                        if (y < n - 1 && letter[y + 1][x] != 0) used |= 1 << letter[y + 1][x] - 'A';
                        if (x < m - 1 && letter[y][x + 1] != 0) used |= 1 << letter[y][x + 1] - 'A';
                    }
                }
                char free = (char) ('A' + Integer.numberOfTrailingZeros(~used));
                for (int y = r; y <= Math.min(n - 1, r + 1); y++) {
                    for (int x = Math.max(0, c - 1); x <= Math.min(m - 1, c + 1); x++) {
                        if (id[y][x] == id[r][c]) letter[y][x] = free;
                    }
                }
            }
        }
        for (char[] row : letter) out.append(row).append('\n');
    }
}
```

**Main traps:**

- NO: area not divisible by 3, a side of 1, or 3 × odd in either direction.
- Turn the grid if the number of rows isn't divisible by 3.
- Choose the letters after placing, and look at all four neighbours.
- Test 5 × 9.

**What to say in one breath:** "The area must be divisible by 3, no side may be 1, and 3 times odd is impossible, because three rows are always filled two columns at a time. I turn the grid so that the height is divisible by 3. Even width: 3 by 2 blocks. Odd width and even height: three columns of turned blocks first. Both odd: a fixed 9 by 5 picture in the corner, and the rest is even. Each piece gets the first letter that its at most seven neighbours don't have."
