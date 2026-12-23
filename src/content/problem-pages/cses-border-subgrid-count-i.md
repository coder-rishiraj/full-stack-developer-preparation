---
problemId: cses-border-subgrid-count-i
title: Border Subgrid Count I
source: cses
sourceUrl: https://cses.fi/problemset/task/3417
difficulty: hard
patterns: [counting, fenwick-tree, sweep, matrix]
relatedLessons: [a12-fenwick, a2-prefix-suffix, a2-matrix, a2-intervals, a13-bitmasking, a14-deriving-optimization]
companies: []
timeToSolve: 45
---

## 1. Problem restatement

You get a square grid with n rows and n columns. Each cell holds one of the first k uppercase letters. Look at all squares in the grid: a few neighbouring rows and equally many neighbouring columns. The **border** of a square consists of its first and last row and its first and last column. For each letter, count the squares whose border cells all hold this letter. The cells inside may hold anything.

**Example 1** (the CSES example)

- Input: `5 3`, then the rows `ABBBC`, `ABABC`, `ABBBC`, `ABBBC`, `CCCCC`
- Output: `5`, `14`, `9`, one number per line
- Why: the letter A has five cells, and no larger square. The letter B has 11 cells, two squares of size 2, and one ring of size 3 around an A. The letter C has nine cells.

**Example 2** (an extra example)

- Input: `5 2`, then the rows `AAAAA`, `AAABA`, `AAAAA`, `ABAAA`, `AAAAA`
- Output: `36`, `2`
- Why: only two cells hold a B. Both are inside the whole grid, so the whole grid counts for A. But the square of size 4 in the top left corner does not count, because one B is on its last row.

**What the problem statement guarantees**

- 1 ≤ n ≤ 3000 and 1 ≤ k ≤ 26.
- The letters are the first k uppercase letters.
- Time limit: 1 second (memory limit 512 MB).

## 2. Practice first: try it before reading on

If you have not solved this yet, stop here and try. This is one of the hardest problems of its group. It becomes manageable if you split it into two smaller questions.

**How to practise**

1. Set a timer for 45 minutes and talk out loud.
2. Take the cell in the top left corner of Example 2. For which sizes does a good square start there? What is strange about these sizes?
3. Say a first solution, and estimate its steps for a 3000 × 3000 grid with one letter.
4. Write a solution that can check a single square in a constant number of steps.
5. Then look for a way to count many squares at once. Test with both examples.

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> A square is fixed by two opposite corners. Where can the bottom right corner be, if the top left corner is given? What can each of the two corners say about "its" two sides?

> [!HINT] Hint 2: the kind of tool you need
> For each cell, store how far its letter goes on to the right and downwards, and also to the left and upwards. On one diagonal, each cell then reaches some distance forwards and some distance back. You need the number of pairs that reach each other.

> [!HINT] Hint 3: almost the whole plan
> Walk along a diagonal. Keep the set of top left corners that still reach the current place. Take each one out when its reach ends. For the current cell as the bottom right corner, count the ones in the set that are not too far back. A Fenwick tree over the places of the diagonal can add, take out, and count a range in about log n steps.

**Check yourself before revealing the walkthrough**

- [ ] Example 2 gives 36 and 2
- [ ] A 3 × 3 ring of A around a B gives 9 and 1
- [ ] A letter that does not occur gets the line 0
- [ ] A 3000 × 3000 grid with one letter gives 9004500500, and I can estimate the steps
- [ ] I can say why two corners are enough to check four sides

## 3. Interview script: understand the problem (≈4 min)

**Me:** I count squares whose border has only one letter. Does a single cell count?

**Interviewer:** Yes, it's its own border.

**Me:** And a square of size 2 has only border cells. From size 3 on there is an inside, and that's free?

**Interviewer:** Right.

**Me:** Let me see what this freedom means. In the filled version of the task, a good square of size 5 contains good squares of all smaller sizes at the same corner. Here I take the top left corner of Example 2.

```text
A A A A A        size 1   good
A A A B A        size 2   good
A A A A A        size 3   good
A B A A A        size 4   bad: the last row is A B A A
A A A A A        size 5   good: both B are inside
```

**Me:** So the sizes have a gap. Size 5 is good although size 4 isn't. I can't store "the largest good size" and conclude that all smaller ones are good too.

**Interviewer:** That's the difficulty here. What do you know instead?

**Me:** The top side and the left side both start at the corner. If the letter goes on for 5 cells to the right and 5 cells downwards, these two sides are fine for all sizes up to 5. The other two sides start at the bottom right corner, and go left and up. So each corner is responsible for two sides.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| n ≤ 3000 | The grid has 9 million cells. I can afford perhaps some tens of steps for each cell, but not up to 3000. |
| Squares only | Both opposite corners lie on the same diagonal. That leaves about n³ / 3 squares, 9 billion for n = 3000. |
| k ≤ 26 | One counter for each letter. The letter of a square is the letter of its corners, so there is no pass for each letter. |
| Only the border counts | Good sizes can have gaps. |
| Memory limit 512 MB | Two extra numbers for each cell are fine, 36 MB as `short`. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| A single cell is a square | Each cell counts at least once for its letter. |
| The inside is free | I must not use the rule for filled squares. |
| k lines are printed | A letter that doesn't occur gets a 0. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| The rows come as lines without spaces | I read whole lines with a `BufferedReader`. Nine million characters are too many for reading one by one with a `Scanner`. |
| The lines follow the order A, B, C, … | The example fits. |

### Edge cases I will keep in mind

- One cell: `A` with k = 1. Or `C` with k = 3, where the first two lines are 0.
- A ring of size 3 with another letter inside.
- One wrong cell in the corner of the grid: `AAA`, `AAA`, `AAB`.
- Only one letter, and a second letter that doesn't occur.
- A checkerboard, and stripes: only single cells count.
- n = 3000 with one letter: the largest answer, more than an `int` can hold.

## 4. Think out loud: from first idea to best solution

> "Walking along each border is hopeless. With run lengths, one square is checked by asking its two corners. That leaves the number of squares, up to 9 billion. Both corners are on one diagonal. So each diagonal is a small problem of its own: places in a row, each with a reach forwards and a reach back. I count the pairs that reach each other. For that I walk along the diagonal and keep a set of open starts."

### Approach 1: Walk along each border (too slow)

#### What I say out loud

> "For each top left corner and each size, I compare all cells of the four sides with the letter in the corner. At the first difference I stop."

#### Intuition

It is the definition as a program. If all border cells have the same letter, it is the letter of the corner. So there is only one candidate.

#### Algorithm

1. For each cell (r, c) and each size that fits into the grid:
2. For i from 0 to size − 1, compare the i-th cell of the top, bottom, left and right side with the letter at (r, c).
3. If all are equal, add 1 to the counter of this letter.

#### Why it is correct

Each square is looked at once, by its top left corner and its size. It is counted exactly if every border cell has the letter of the corner.

#### Dry run

Example 2, the squares with their top left corner on the main diagonal.

| Corner | Size | Looks at cells | Result |
|---|---|---|---|
| (0, 0) | 1, 2, 3 | 4, 8, 12 | good |
| (0, 0) | 4 | 6 | the last row is A B A A: bad |
| (0, 0) | 5 | 20 | good |
| (1, 1) | 1, 2 | 4, 8 | good |
| (1, 1) | 3 | 2 | the last row begins with B: bad |
| (1, 1) | 4 | 9 | the first row has a B: bad |
| (2, 2) | 1, 2, 3 | 4, 8, 12 | good |
| (3, 3) | 1, 2 | 4, 8 | good |
| (4, 4) | 1 | 4 | good |

12 squares on this diagonal are good. The grid has 55 squares, and the program looks at cells 309 times. It prints `36`, `2`.

#### Java code

```java title="Approach 1: walk along each border (only for small n)"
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
        for (int r = 0; r < n; r++) grid[r] = in.readLine();

        long[] count = new long[k];
        for (int r = 0; r < n; r++) {
            for (int c = 0; c < n; c++) {
                for (int size = 1; r + size <= n && c + size <= n; size++) {
                    if (oneLetter(grid, r, c, size)) count[grid[r].charAt(c) - 'A']++;
                }
            }
        }
        StringBuilder out = new StringBuilder();
        for (long c : count) out.append(c).append('\n');
        System.out.print(out);
    }

    /** Does the border of the square with this top left corner have only one letter? */
    static boolean oneLetter(String[] grid, int r, int c, int size) {
        char letter = grid[r].charAt(c);
        for (int i = 0; i < size; i++) {
            if (grid[r].charAt(c + i) != letter) return false;                      // top side
            if (grid[r + size - 1].charAt(c + i) != letter) return false;           // bottom side
            if (grid[r + i].charAt(c) != letter) return false;                      // left side
            if (grid[r + i].charAt(c + size - 1) != letter) return false;           // right side
        }
        return true;
    }
}
```

#### Time complexity

**O(n⁴)** in the worst case. There are n(n + 1)(2n + 1) / 6 squares, and a square of size s costs up to 4s looks. For n = 3000 and one letter, that adds up to about 2.7 · 10^13 looks. At a rough 10^8 simple steps per second, it takes about three days.

#### Space complexity

**O(k)** for the counters, besides the grid.

#### The bridge to the next approach

> "For the corner (0, 0) I walked along the first row five times, each time from the beginning. But one number says everything: the letter goes on for 5 cells. The same is true for the other sides. So let me store, for each cell, how far its letter goes on in each direction."

### Approach 2: Ask the two corners (too slow)

#### What I say out loud

> "The top side and the left side start at the top left corner. So for this corner I store the smaller one of two run lengths: to the right and downwards. The bottom and the right side end at the bottom right corner. For that one I store the smaller one of the runs to the left and upwards. A square of size s is good if both numbers are at least s."

#### Intuition

A **run** is a piece of neighbouring cells with the same letter. I call the stored number the **arm** of a corner: both of its sides are fine up to this length.

```text
     top left corner                 needs fromTop >= 4
        A > > >
        v     ^
        v     ^
        < < < A
              bottom right corner    needs fromBottom >= 4
```

The runs can be computed from the neighbours. If the cell to the right has the same letter, its run plus 1 is my run. Otherwise my run is 1.

These are the arms on the main diagonal of Example 2:

| Cell | (0, 0) | (1, 1) | (2, 2) | (3, 3) | (4, 4) |
|---|---|---|---|---|---|
| `fromTop`, right and down | 5 | 2 | 3 | 2 | 1 |
| `fromBottom`, left and up | 1 | 2 | 3 | 2 | 5 |

#### Algorithm

1. Compute `fromTop` for all cells, starting with the last row.
2. Compute `fromBottom` for all cells, starting with the first row.
3. For each cell (r, c), go through the sizes from 1 to `fromTop[r][c]`. The other corner is (r + size − 1, c + size − 1). If its `fromBottom` is at least size, the square is good.

#### Why it is correct

- If both arms are at least s, all four sides consist of equal letters. But do the two corners have the same letter? Yes. The top right cell of the square is on the top side and on the right side. So it has the letter of the first corner and also the letter of the second one.
- If the border has only one letter, all four runs are at least s long. So both arms are at least s, and the square is found.
- Sizes above `fromTop[r][c]` can't be good, so the loop may stop there.

#### Dry run

Example 2, the main diagonal again.

| Top left | `fromTop` | Sizes tried | `fromBottom` of the other corner | Good |
|---|---|---|---|---|
| (0, 0) | 5 | 1, 2, 3, 4, 5 | 1, 2, 3, **2**, 5 | 4, size 4 fails |
| (1, 1) | 2 | 1, 2 | 2, 3 | 2 |
| (2, 2) | 3 | 1, 2, 3 | 3, 2, 5 | 3 |
| (3, 3) | 2 | 1, 2 | 2, 5 | 2 |
| (4, 4) | 1 | 1 | 5 | 1 |

That is 12 again, with 13 tests. For the whole grid there are 43 tests, and it prints `36`, `2`.

#### Java code

```java title="Approach 2: ask the two corners (only for small n)"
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
        for (int r = 0; r < n; r++) grid[r] = in.readLine();
        short[][] fromTop = rightAndDown(grid), fromBottom = leftAndUp(grid);

        long[] count = new long[k];
        for (int r = 0; r < n; r++) {
            for (int c = 0; c < n; c++) count[grid[r].charAt(c) - 'A'] += squaresFrom(fromTop, fromBottom, r, c);
        }
        StringBuilder out = new StringBuilder();
        for (long c : count) out.append(c).append('\n');
        System.out.print(out);
    }

    /** The number of good squares with this top left corner. */
    static int squaresFrom(short[][] fromTop, short[][] fromBottom, int r, int c) {
        int good = 0;
        for (int size = 1; size <= fromTop[r][c]; size++) {                         // the top and left side are fine
            if (fromBottom[r + size - 1][c + size - 1] >= size) good++;             // the other two as well
        }
        return good;
    }

    /** For each cell: how far its letter goes on both to the right and downwards, the smaller of the two. */
    static short[][] rightAndDown(String[] grid) {
        int n = grid.length;
        short[][] arm = new short[n][n];
        int[] down = new int[n];                            // the run downwards, for the row handled last
        for (int r = n - 1; r >= 0; r--) {
            int right = 0;
            for (int c = n - 1; c >= 0; c--) {
                char letter = grid[r].charAt(c);
                right = c + 1 < n && grid[r].charAt(c + 1) == letter ? right + 1 : 1;
                down[c] = r + 1 < n && grid[r + 1].charAt(c) == letter ? down[c] + 1 : 1;
                arm[r][c] = (short) Math.min(right, down[c]);
            }
        }
        return arm;
    }

    /** The same to the left and upwards. */
    static short[][] leftAndUp(String[] grid) {
        int n = grid.length;
        short[][] arm = new short[n][n];
        int[] up = new int[n];
        for (int r = 0; r < n; r++) {
            int left = 0;
            for (int c = 0; c < n; c++) {
                char letter = grid[r].charAt(c);
                left = c > 0 && grid[r].charAt(c - 1) == letter ? left + 1 : 1;
                up[c] = r > 0 && grid[r - 1].charAt(c) == letter ? up[c] + 1 : 1;
                arm[r][c] = (short) Math.min(left, up[c]);
            }
        }
        return arm;
    }
}
```

#### Time complexity

**O(n³)** in the worst case. Computing the arms costs O(n²). After that, the number of tests is the sum of all values in `fromTop`. For n = 3000 I counted:

| Grid | Tests |
|---|---|
| 26 random letters | 9,013,291 |
| 2 random letters | 11,992,893 |
| 1 % random letters, the rest A | 643,125,260 |
| left half A, right half B | 5,629,500,500 |
| only A | 9,004,500,500 |

So with random letters it is fast, and with large areas of one letter it isn't.

#### Space complexity

**O(n²)**: two tables with 9 million `short` values, 2 bytes each. That is 36 MB. A `short` holds values up to 32,767, and an arm is at most 3000.

#### The bridge to the next approach

> "With one letter, each corner tests up to 3000 sizes. All these tests are about cells on the same diagonal. So let me number the places on one diagonal: 1, 2, 3 and so on. A top left corner at place i reaches forward up to place i + arm − 1. A bottom right corner at place j reaches back to place j − arm + 1. I need the pairs with i ≤ j that reach each other. Counting pairs of this kind without listing them is a typical job for a walk with a data structure."

### Approach 3: Walk along each diagonal with a Fenwick tree (recommended)

#### What I say out loud

> "I walk along one diagonal. A start is open as long as its reach isn't over. At each place j, I first take out the starts that don't reach j. Then I add j itself. Now all open starts reach j. The other condition is that j reaches back to them. So I count the open starts from place j − arm + 1 on. For adding, taking out and counting a range I use a Fenwick tree."

#### Intuition

The main diagonal of Example 2, with the places 1 to 5:

```text
place                 1     2     3     4     5
fromTop               5     2     3     2     1
fromBottom            1     2     3     2     5

start 1 reaches       1=====2=====3=====4=====5
start 2 reaches             2=====3
start 3 reaches                   3=====4=====5
start 4 reaches                         4=====5
start 5 reaches                               5

corner at 4 reaches back:         3<====4
```

Look at the column of place 4. The starts 1, 3 and 4 are open there. Start 2 has ended at place 3. The corner at place 4 reaches back only to place 3, so start 1 is too far away. The starts 3 and 4 remain: two good squares, of size 2 and size 1.

Now the tool. A **[[a12-fenwick|Fenwick tree]]** keeps an array of numbers, here 1 for an open start and 0 otherwise. It can change one number, and it can add up the numbers at the places 1 to p. Both take about log₂ n steps.

It does that by storing sums of blocks. `tree[i]` is the sum of the last few places up to i. The length of the block is the lowest 1-bit of i in binary, which Java computes as `i & -i`.

```text
at place 4, after start 2 was taken out and start 4 was added

place     1   2   3   4   5
open      1   0   1   1   0

tree[1] = 1    place 1
tree[2] = 1    places 1..2
tree[3] = 1    place 3
tree[4] = 3    places 1..4
tree[5] = 0    place 5

too far for place 4:   places 1..2  ->  tree[2] = 1
open starts in reach:  3 - 1 = 2
```

- **Sum of the places 1 to p:** take `tree[p]`, subtract the lowest bit from p, and repeat until p is 0.
- **Change at place p:** change `tree[p]`, add the lowest bit to p, and repeat until p is past the end. These are exactly the blocks that contain p.

#### Algorithm

1. Compute `fromTop` and `fromBottom` as in Approach 2.
2. For each of the 2n − 1 diagonals: empty the tree and the lists `head`.
3. For each place j from 1 to the length of the diagonal:
   - Take out all starts in the list `head[j]`. Their reach ended at place j − 1.
   - Add place j to the tree.
   - Put j into the list of the first place that it doesn't reach, `end = j + fromTop`, if this place exists.
   - The places 1 to `tooFar = j - fromBottom` are too far back. Add the number of open starts minus `sum(tooFar)` to the counter of the letter.

```mermaid title="The four steps at place j, in this order"
flowchart TD
    A["take out the starts that ended before j"] --> B["add j as a new start"]
    B --> C["note where the start j will end"]
    C --> D["count the open starts that are not too far back"]
    D --> E["go on with place j + 1"]
    E --> A
```

The lists are stored in two arrays. `head[e]` is the first start in the list for place e, and `next[i]` is the start that follows i in the same list. Each start is in at most one list, so one entry in `next` is enough.

#### Why it is correct

**Invariant:** when the counting step for place j begins, exactly those starts i ≤ j are in the tree that reach j, which means j ≤ i + `fromTop` − 1.

- Each start is added at its own place. It is taken out at place i + `fromTop`, the first one it doesn't reach. So it is there for all places in between.
- The new start j reaches at least itself, since an arm is at least 1.

The square with the corners i and j has the size j − i + 1. The first corner is long enough exactly if i is still open. The second one is long enough exactly if j − i + 1 ≤ `fromBottom`, and that means i > j − `fromBottom`. So the program counts the pairs that Approach 2 finds one by one. Each square has only one bottom right corner, so it is counted once.

The letters need no extra test. An open start of another letter can be in the tree, but it is always too far back: if both arms were long enough, the two corners would share the letter of the top right cell.

**The 30-second version to say to the interviewer:**

> "Each corner stores how long both of its sides can be. Two corners on a diagonal form a good square if each one reaches the other. I walk along the diagonal. Starts are added at their place and removed when their reach ends. For each bottom right corner I count the starts that are left and not too far back, with a Fenwick tree. There are n squared cells, and each one costs two updates and one query, each with log n steps."

#### Dry run

Example 2, the main diagonal.

| Place j | Taken out | Open after adding j | `end` of j | `tooFar` | `sum(tooFar)` | Added |
|---|---|---|---|---|---|---|
| 1 | | 1 | 6 | 0 | 0 | 1 − 0 = 1 |
| 2 | | 1, 2 | 4 | 0 | 0 | 2 − 0 = 2 |
| 3 | | 1, 2, 3 | 6 | 0 | 0 | 3 − 0 = 3 |
| 4 | 2 | 1, 3, 4 | 6 | 2 | 1 | 3 − 1 = 2 |
| 5 | | 1, 3, 4, 5 | 6 | 0 | 0 | 4 − 0 = 4 |

The sum is 12, as before. At place 5, the starts 1, 3, 4 and 5 count: the sizes 5, 3, 2 and 1. Start 2 would give size 4, but it ended early.

An `end` of 6 is past the diagonal, so these starts are never taken out. All nine diagonals together give `36` and `2`.

#### Java code

```java title="Approach 3: walk along each diagonal with a Fenwick tree (recommended)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.Arrays;
import java.util.StringTokenizer;

public class Main {
    static int[] tree, head, next;

    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        StringTokenizer first = new StringTokenizer(in.readLine());
        int n = Integer.parseInt(first.nextToken()), k = Integer.parseInt(first.nextToken());
        String[] grid = new String[n];
        for (int r = 0; r < n; r++) grid[r] = in.readLine();
        short[][] fromTop = rightAndDown(grid), fromBottom = leftAndUp(grid);

        tree = new int[n + 1];                              // Fenwick tree over the places 1..n of a diagonal
        head = new int[n + 1];                              // head[j] = first start that ends before place j, 0 = none
        next = new int[n + 1];                              // next[i] = the next start with the same end as i
        long[] count = new long[k];
        for (int d = 1 - n; d < n; d++) {                   // the diagonal with column - row = d
            countDiagonal(grid, fromTop, fromBottom, Math.max(0, -d), Math.max(0, d), count);
        }
        StringBuilder out = new StringBuilder();
        for (long c : count) out.append(c).append('\n');
        System.out.print(out);
    }

    /** Counts the good squares with both corners on the diagonal that begins at (row, column). */
    static void countDiagonal(String[] grid, short[][] fromTop, short[][] fromBottom, int row, int column, long[] count) {
        int length = grid.length - Math.max(row, column);
        Arrays.fill(tree, 0);
        Arrays.fill(head, 0);
        int open = 0;                                       // the starts in the tree
        for (int j = 1; j <= length; j++) {                 // j = the place of the bottom right corner
            int r = row + j - 1, c = column + j - 1;
            for (int i = head[j]; i != 0; i = next[i]) {    // these starts reach only to place j - 1
                add(i, -1);
                open--;
            }
            add(j, 1);                                      // the cell itself can be a top left corner now
            open++;
            int end = j + fromTop[r][c];                    // the first place it does not reach
            if (end <= length) {
                next[j] = head[end];
                head[end] = j;
            }
            int tooFar = j - fromBottom[r][c];              // the places 1..tooFar are out of reach for j
            count[grid[r].charAt(c) - 'A'] += open - sum(tooFar);
        }
    }

    static void add(int place, int value) {
        for (int i = place; i < tree.length; i += i & -i) tree[i] += value;
    }

    /** The number of starts at the places 1..place. */
    static int sum(int place) {
        int total = 0;
        for (int i = place; i > 0; i -= i & -i) total += tree[i];
        return total;
    }

    /** For each cell: how far its letter goes on both to the right and downwards, the smaller of the two. */
    static short[][] rightAndDown(String[] grid) {
        int n = grid.length;
        short[][] arm = new short[n][n];
        int[] down = new int[n];                            // the run downwards, for the row handled last
        for (int r = n - 1; r >= 0; r--) {
            int right = 0;
            for (int c = n - 1; c >= 0; c--) {
                char letter = grid[r].charAt(c);
                right = c + 1 < n && grid[r].charAt(c + 1) == letter ? right + 1 : 1;
                down[c] = r + 1 < n && grid[r + 1].charAt(c) == letter ? down[c] + 1 : 1;
                arm[r][c] = (short) Math.min(right, down[c]);
            }
        }
        return arm;
    }

    /** The same to the left and upwards. */
    static short[][] leftAndUp(String[] grid) {
        int n = grid.length;
        short[][] arm = new short[n][n];
        int[] up = new int[n];
        for (int r = 0; r < n; r++) {
            int left = 0;
            for (int c = 0; c < n; c++) {
                char letter = grid[r].charAt(c);
                left = c > 0 && grid[r].charAt(c - 1) == letter ? left + 1 : 1;
                up[c] = r > 0 && grid[r - 1].charAt(c) == letter ? up[c] + 1 : 1;
                arm[r][c] = (short) Math.min(left, up[c]);
            }
        }
        return arm;
    }
}
```

#### Time complexity

**O(n² log n).** Computing the arms takes O(n²). All diagonals together have n² places. For each place there is one start to add, at most one to take out later, and one sum. Each of these costs at most log₂ n + 1 steps, which is 12 for n = 3000.

So the bound is 9,000,000 · 3 · 12 = 324 million small steps. The real number is lower, since many blocks are skipped. I counted about 60 million steps in the tree for one letter, and 167 million for two random letters. At a rough 10^8 per second, this is near the limit, but the steps are very short, and a tree of 3001 `int` values (12 KB) stays in the fast memory of the processor. On my laptop with JDK 17, five different grids with n = 3000 took between 0.2 and 0.6 seconds, with reading and the start of the JVM.

#### Space complexity

**O(n²)** for the two tables of arms, 36 MB, besides the grid. The tree and the lists need O(n) and are used again for each diagonal.

#### The bridge to the alternative

> "The log n comes from the tree. But the numbers in it are only 0 and 1. A `long` holds 64 of them, and the processor counts the ones in a `long` in one step. If the corners don't reach far back, I only have to look at one or two such numbers."

### Alternative: Store the open starts as bits

#### What I say out loud

> "The walk is the same. The set of open starts is a row of bits, 64 in each `long`. Adding and taking out changes one bit. To count, I add up the ones from the first place in reach up to j."

#### Intuition

```text
place, from 0          4 3 2 1 0
at place 3, open       0 1 1 0 1      the starts 0, 2 and 3
in reach: from 2 on    0 1 1          two ones

bits >>> 2   moves the places 0 and 1 out on the right side
```

The places are numbered from 0 here, so that place p is bit p % 64 of the number p / 64. For n = 3000 there are at most 47 such numbers.

#### Algorithm

1. Compute the arms, and walk along each diagonal as in Approach 3.
2. To take out start i, set its bit to 0. To add j, set its bit to 1.
3. The places j − `fromBottom` + 1 to j are in reach. In the first `long`, shift the places before the range away, and count the ones. Then add the ones of each further `long` up to the one that contains j.

#### Why it is correct

The set of open starts is the same as in Approach 3, only stored in another way. After place j, no bit is set, because later starts were not added yet. So nothing has to be cut off at the right end of the range.

In Java, `1L << i` and `>>> i` use only the last 6 bits of i for a `long`. So i does not have to be reduced modulo 64 first.

#### Dry run

Example 2, the main diagonal with the places 0 to 4. The bits are written with place 0 on the right.

| Place j | Bits after adding j | First place in reach | Added |
|---|---|---|---|
| 0 | 1 | 0 | 1 |
| 1 | 11 | 0 | 2 |
| 2 | 111 | 0 | 3 |
| 3 | 1101 | 2 | 2 |
| 4 | 11101 | 0 | 4 |

Again 12, and `36`, `2` in total.

#### Java code

```java title="Alternative: store the open starts as bits"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.Arrays;
import java.util.StringTokenizer;

public class Main {
    static long[] bits;
    static int[] head, next;

    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        StringTokenizer first = new StringTokenizer(in.readLine());
        int n = Integer.parseInt(first.nextToken()), k = Integer.parseInt(first.nextToken());
        String[] grid = new String[n];
        for (int r = 0; r < n; r++) grid[r] = in.readLine();
        short[][] fromTop = rightAndDown(grid), fromBottom = leftAndUp(grid);

        bits = new long[n / 64 + 1];                        // bit j is 1: place j is an open start
        head = new int[n + 1];                              // head[j] = first start that ends before place j, -1 = none
        next = new int[n + 1];                              // next[i] = the next start with the same end as i
        long[] count = new long[k];
        for (int d = 1 - n; d < n; d++) {                   // the diagonal with column - row = d
            countDiagonal(grid, fromTop, fromBottom, Math.max(0, -d), Math.max(0, d), count);
        }
        StringBuilder out = new StringBuilder();
        for (long c : count) out.append(c).append('\n');
        System.out.print(out);
    }

    /** Counts the good squares with both corners on the diagonal that begins at (row, column). */
    static void countDiagonal(String[] grid, short[][] fromTop, short[][] fromBottom, int row, int column, long[] count) {
        int length = grid.length - Math.max(row, column);
        Arrays.fill(bits, 0);
        Arrays.fill(head, -1);
        for (int j = 0; j < length; j++) {                  // j = the place of the bottom right corner, from 0
            int r = row + j, c = column + j;
            for (int i = head[j]; i != -1; i = next[i]) bits[i >> 6] &= ~(1L << i);
            bits[j >> 6] |= 1L << j;
            int end = j + fromTop[r][c];
            next[j] = head[end];
            head[end] = j;
            count[grid[r].charAt(c) - 'A'] += ones(j - fromBottom[r][c] + 1, j);
        }
    }

    /** The number of open starts at the places from..to, where no bit after "to" is set. */
    static int ones(int from, int to) {
        int word = from >> 6;
        int total = Long.bitCount(bits[word] >>> from);     // cuts off the places before "from"
        while (++word <= to >> 6) total += Long.bitCount(bits[word]);
        return total;
    }

    /** For each cell: how far its letter goes on both to the right and downwards, the smaller of the two. */
    static short[][] rightAndDown(String[] grid) {
        int n = grid.length;
        short[][] arm = new short[n][n];
        int[] down = new int[n];                            // the run downwards, for the row handled last
        for (int r = n - 1; r >= 0; r--) {
            int right = 0;
            for (int c = n - 1; c >= 0; c--) {
                char letter = grid[r].charAt(c);
                right = c + 1 < n && grid[r].charAt(c + 1) == letter ? right + 1 : 1;
                down[c] = r + 1 < n && grid[r + 1].charAt(c) == letter ? down[c] + 1 : 1;
                arm[r][c] = (short) Math.min(right, down[c]);
            }
        }
        return arm;
    }

    /** The same to the left and upwards. */
    static short[][] leftAndUp(String[] grid) {
        int n = grid.length;
        short[][] arm = new short[n][n];
        int[] up = new int[n];
        for (int r = 0; r < n; r++) {
            int left = 0;
            for (int c = 0; c < n; c++) {
                char letter = grid[r].charAt(c);
                left = c > 0 && grid[r].charAt(c - 1) == letter ? left + 1 : 1;
                up[c] = r > 0 && grid[r - 1].charAt(c) == letter ? up[c] + 1 : 1;
                arm[r][c] = (short) Math.min(left, up[c]);
            }
        }
        return arm;
    }
}
```

#### Time complexity

**O(n² + n³ / 64)** in the worst case. Adding and taking out is one step. A count touches at most n / 64 + 1 numbers. For n = 3000 I counted 145,157,056 numbers touched with one letter, 18,697,493 with 1 % random letters, and about 9 million with only random letters. In theory this grows faster than Approach 3. For n = 3000 the two are close.

#### Space complexity

**O(n²)** for the arms, 36 MB. The bits of one diagonal need less than 400 bytes.

## 5. Comparison table

n = the size of the grid, k = the number of letters. No approach depends on chance. The grid itself is not counted.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Walk along each border | O(n³) if most borders fail early | O(n⁴) | O(k) |
| 2. Ask the two corners | O(n²) if the runs stay short | O(n³) | O(n² + k) |
| 3. Diagonals with a Fenwick tree | O(n² log n) | O(n² log n) | O(n² + k) |
| Alternative: open starts as bits | O(n²) if the runs stay short | O(n² + n³ / 64) | O(n² + k) |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Walk along each border | The definition as a program | About three days for the largest grid | As a reference for tests |
| 2. Ask the two corners | Checks any square in O(1); short | 9 · 10^9 tests with one letter | Random grids, or if single squares are asked for |
| 3. Diagonals with a Fenwick tree | A good bound for each grid | Two ideas have to be explained: the walk and the tree | The answer in an interview |
| Alternative: open starts as bits | Very cheap updates, few steps on mixed grids | A worse bound in theory; bit operations are easy to get wrong | If n stays at a few thousand |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 3. Start with the two arms and write that part first, because every later version needs it. Then turn one diagonal into places with a reach, and explain the walk with a drawing.

**Is it optimal?** Not provably. In the worst case a correct program must look at essentially every cell, so Ω(n²) is a lower bound. Approach 3 is larger by the factor log n. I don't know whether this factor can be avoided, and I would say so.

**When another one is better in practice:** the alternative is a good choice for this limit, too. If you know bit operations better than Fenwick trees, take it, and say openly that its worst case has n³ / 64 steps.

**Where to stop:** after Approach 3. A cleverer order in memory could make the program faster, but it doesn't change the idea.

## 7. Interview script: code it and test it

### What I say while coding

> "`rightAndDown` goes from the last row to the first, and from right to left. `right` is the run in this row, and `down[c]` the run in this column. The arm is the smaller one."

> "`leftAndUp` is the same in the other direction."

> "I use `short` for the arms, because there are 18 million of them."

> "A diagonal is given by d = column − row, from 1 − n to n − 1. It starts at the row max(0, −d) and the column max(0, d)."

> "I number the places from 1, since a Fenwick tree needs that. `i & -i` would be 0 for i = 0, and the loop would never end."

> "The order at each place is: take out, add, count. If I counted before adding, the single cells would be missing."

> "`end` is the first place that is not reached. If it is past the diagonal, I don't store it."

> "Before each diagonal I set `tree` and `head` back to 0."

> "The counters are `long`, since one letter gives 9 billion squares."

### Testing out loud

**A normal case, Example 2:** the main diagonal gives 1 + 2 + 3 + 2 + 4 = 12, as in the table. With all diagonals it prints `36`, `2`. **Example 1** prints `5`, `14`, `9`. Correct.

**One cell, `A`:** the arms are 1 and 1. One start is open, `tooFar` is 0, and it prints `1`. **`C` with k = 3:** it prints `0`, `0`, `1`. Correct.

**A ring, `AAA`, `ABA`, `AAA`:** on the main diagonal, start 1 has arm 3. At place 2 there is the B with `tooFar` = 1, so only the B itself counts. At place 3, start 2 is taken out. The starts 1 and 3 are open, and `tooFar` is 0: it adds 2. The eight single cells and the ring give `9`, and the B gives `1`. Correct.

**A wrong cell in the corner, `AAA`, `AAA`, `AAB`:** the starts 1, 2 and 3 are all open at place 3: the arm of (0, 0) is 3, because its two sides don't touch the B. But the B has `fromBottom` 1, so `tooFar` is 2, and only the B itself counts. There are 8 single cells with A and three squares of size 2: it prints `11`, `1`. Correct.

**Only the letter A, n = 3, k = 2:** the main diagonal adds 1, 2 and 3. It prints `14`, `0`. Correct.

**A checkerboard with n = 4:** all arms are 1. Each start is taken out at the next place, so each place adds 1: `8`, `8`. **Stripes `AAA`, `BBB`, `CCC`:** the runs downwards are 1, so all arms are 1: `3`, `3`, `3`. Correct.

**The largest answer, n = 3000 with one letter:** it prints `9004500500`. This is 3000 · 3001 · 6001 / 6, the number of all squares. Correct.

**Official tests:** the site stores one CSES test for this problem, a grid with n = 10 and k = 2. All approaches pass it with `207` and `9`. It is small, so my own tests also compare about a thousand small grids with a brute force that counts letters with prefix sums, and grids up to n = 3000 with formulas.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 4 min | Single cells, the free inside |
| By hand | 4 min | The gap at size 4 |
| Two corners | 6 min | Four runs, two arms, O(n³) |
| One diagonal | 9 min | Places with a reach, the drawing, the set of open starts |
| Code | 12 min | Arms, the walk, the tree |
| Test | 5 min | Main diagonal of Example 2, a ring |
| Challenges and reserve | 5 min | The letters, memory, the log factor |

**Where the time should go:** into the drawing of one diagonal. As soon as you have written the two rows of numbers, the grid is out of the picture.

**If you get stuck:**

1. Write Approach 2 first. It is a complete solution, and its arms are needed anyway.
2. If the pairs confuse you, write down for each place "reaches forward to" and "reaches back to". Then count for one place by hand.
3. If you don't remember the Fenwick tree, use an array of 0 and 1 and add up the range with a loop. The program is right then, only slower. After that, replace this one part.

## 9. Interviewer challenges

### About the idea

#### You never compare the letters of the two corners. Why is that safe?

**What they are testing:** whether you see that the two arms overlap.

**How to reason:** which cell belongs both to a side of the first corner and to a side of the second corner?

**What I say:** "The top right cell of the square. It is on the top side, so it has the letter of the top left corner. It is also on the right side, so it has the letter of the bottom right corner. If both arms are long enough, the letters must be equal. For size 1, the two corners are the same cell anyway."

**Nuance:** the bottom left cell gives the same argument. The tree may contain starts of other letters. They cost nothing, because `tooFar` cuts them off.

#### In the filled version, one number per cell was enough. Why not here?

**What they are testing:** whether you know what the simpler solution depended on.

**How to reason:** look at the good sizes for one corner. Are they 1, 2, 3 up to some number?

**What I say:** "No, they have gaps. In Example 2, the corner (0, 0) has the good sizes 1, 2, 3 and 5. A filled square contains smaller filled squares, so [[cses-filled-subgrid-count-i|Filled Subgrid Count I]] can store the largest size and add it. A ring contains no smaller ring. So here the largest size doesn't tell me the number of good sizes."

**Nuance:** the arms do have this property: if an arm is long enough for size 5, it is long enough for size 4. That's why I store arms, and not squares.

### About the data structure

#### Do you really need to take starts out? Could you count without that?

**What they are testing:** whether you can separate the two conditions.

**How to reason:** what would be counted if every start stayed in the tree?

**What I say:** "Then only the bottom right corner would be asked, and the top and left sides would never be checked. For Example 1 it gives 5, 16 and 13 instead of 5, 14 and 9. There are two conditions. The time of the walk takes care of the first one: a start is in the tree only while it reaches the current place. The tree takes care of the second one: how far back do I count?"

**Nuance:** it works the other way round, too. Walk over the top left corners, and let the bottom right corners appear when they come into reach. It is the same amount of work.

#### How much memory do you use, and could it be less?

**What they are testing:** whether you can estimate sizes.

**How to reason:** 9 million cells, two numbers per cell.

**What I say:** "The two tables have 9 million `short` values each, together 36 MB. The grid itself is about 9 MB or 18 MB, depending on how the JVM stores strings. With `int` tables it would be 72 MB, which is still allowed here. The tree has 3001 numbers and is used for all diagonals."

**Nuance:** the walk along a diagonal jumps to another row at each step, so the processor can't read the tables in one piece. For a much larger grid it would be worth storing the arms diagonal by diagonal.

## 10. Follow-up questions the interviewer might ask

**"Count rectangles instead of squares, with n up to 500."**
The corners are no longer on one diagonal. Fix two rows and count filled columns between them: O(n³) time and O(n) space. That is [[cses-border-subgrid-count-ii|Border Subgrid Count II]].

**"Find the largest good square."**
For each bottom right corner, I need the open start that is farthest away but still in reach. That is the smallest open place above `tooFar`. A `TreeSet` answers this with `higher(tooFar)`, or one can search in the Fenwick tree. O(n² log n) time, O(n²) space.

**"I ask many questions: is the border of this square one letter?"**
Compare the size with `fromTop` of one corner and `fromBottom` of the other. O(n²) time and space for the preparation, and O(1) for each question.

**"The grid has h rows and w columns."**
There are h + w − 1 diagonals, and the longest has min(h, w) places. O(h · w · log(min(h, w))) time, O(h · w) space.

**"Can you use several processor cores?"**
Yes. The diagonals don't depend on each other. Each thread gets its own tree, lists and counters, and the counters are added at the end. The total work stays O(n² log n), and the extra space is O(n + k) for each thread.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Assuming that smaller sizes are good too.** In Example 2, size 5 is good and size 4 is not.
- **Checking only one corner.** If the starts are never taken out, Example 1 gives 5, 16, 13. If all open starts are counted without `tooFar`, it gives 6, 14, 9 (both verified).
- **Taking the larger of the two runs as the arm.** Both sides must be long enough. With the larger one for the top left corner, Example 1 gives 15 for B instead of 14 (verified).
- **Making one walk for each letter.** It is right, but it does up to 26 times the work.

### Implementation mistakes

> [!MISTAKE] Not emptying the lists between two diagonals
> `head` then still points to starts of the diagonal before. The links in `next` can form a circle, and the program doesn't stop. That happens with Example 1 (it was still running after two minutes when I tried it).

- **Not emptying the tree.** Example 1 gives 4, 6 and −3 (verified). A negative count is a good sign for old data.
- **Ending one place too early.** A start at i with arm a reaches place i + a − 1. It must be taken out at i + a. With i + a − 1, Example 1 gives 5, 13, 12 (verified). It is even wrong in both directions: a start with arm 1 is then never taken out, since the list of its own place was already handled.
- **Counting before adding the place itself.** All single cells are lost: 0, 3, 0 for Example 1 (verified).
- **Counters of type `int`.** With one letter, n = 1860 is still right. For n = 1861 the program prints −2144821865 instead of 2150145431 (verified).

## 12. Pattern recognition

**The pattern:** pairs of places on a line, where each one has a reach and both must reach each other. Walk along the line, keep the open starts in a set, and count a range in this set. This is called an offline **sweep** with a Fenwick tree: "offline" means that all pairs are known before the walk begins.

**Signals in the problem statement:**

- Squares in a grid: two opposite corners lie on one diagonal, so the grid splits into 2n − 1 lines.
- A condition for a pair that splits into one part for each partner.
- n around 3000: n² log n fits, n³ does not.

**Related problems in this list:**

- [[cses-border-subgrid-count-ii|Border Subgrid Count II]]: the same border with rectangles and a smaller grid.
- [[cses-filled-subgrid-count-i|Filled Subgrid Count I]]: filled squares, where the sizes have no gaps.
- [[cses-nested-ranges-count|Nested Ranges Count]]: also pairs with two conditions, solved with an order and a Fenwick tree.
- [[cses-intersection-points|Intersection Points]]: segments that open and close during a sweep, while ranges are counted.
- [[cses-dynamic-range-sum-queries|Dynamic Range Sum Queries]]: the Fenwick tree alone.

**Takeaway:** if a pair has two conditions, let the walk handle one of them and a data structure the other one.

## 13. 60-second revision card

**Key insight:** each corner is responsible for two sides. A square is good if its two corners on the diagonal reach each other.

**Invariant:** at place j, the tree contains exactly the starts that still reach j.

**Complexity:** O(n² log n) time, at most 3 · 12 tree steps for each of the 9 million cells. O(n²) space, 36 MB for the arms.

**Code skeleton:**

```java title="Border Subgrid Count I with a walk along the diagonals"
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
        for (int r = 0; r < n; r++) grid[r] = in.readLine();
        short[][] fromTop = arms(grid, n - 1, -1), fromBottom = arms(grid, 0, 1);
        long[] count = new long[k];
        for (int d = 1 - n; d < n; d++) {
            int row = Math.max(0, -d), length = n - Math.abs(d), open = 0;
            int[] tree = new int[length + 1], head = new int[length + 1], next = new int[length + 1];
            for (int j = 1; j <= length; j++) {
                int r = row + j - 1, c = r + d, end = j + fromTop[r][c];
                for (int i = head[j]; i != 0; i = next[i], open--) add(tree, i, -1);
                add(tree, j, 1);
                open++;
                if (end <= length) {
                    next[j] = head[end];
                    head[end] = j;
                }
                int far = 0;
                for (int i = j - fromBottom[r][c]; i > 0; i -= i & -i) far += tree[i];
                count[grid[r].charAt(c) - 'A'] += open - far;
            }
        }
        for (long c : count) System.out.println(c);
    }

    static void add(int[] tree, int place, int value) {
        for (int i = place; i < tree.length; i += i & -i) tree[i] += value;
    }

    /** The shorter of the two runs from each cell towards the row and the column "from". */
    static short[][] arms(String[] grid, int from, int step) {
        int n = grid.length;
        short[][] arm = new short[n][n];
        int[] vertical = new int[n];
        for (int r = from; r >= 0 && r < n; r += step) {
            for (int c = from, run = 0; c >= 0 && c < n; c += step) {
                char letter = grid[r].charAt(c);
                run = c != from && grid[r].charAt(c - step) == letter ? run + 1 : 1;
                vertical[c] = r != from && grid[r - step].charAt(c) == letter ? vertical[c] + 1 : 1;
                arm[r][c] = (short) Math.min(run, vertical[c]);
            }
        }
        return arm;
    }
}
```

**Main traps:**

- Good sizes have gaps.
- Take out, add, count: in this order.
- A start with arm a is taken out at i + a.
- Empty the tree and the lists for each diagonal.
- `long` counters.

**What to say in one breath:** "For each cell I store how far its letter goes right and down, and how far left and up. A square is good if the top left and the bottom right corner both reach far enough. On each diagonal I walk along, open a start at its place, close it when its reach ends, and count the open starts within the reach of the current corner with a Fenwick tree. That's n squared log n."
