---
problemId: cses-all-letter-subgrid-count-ii
title: All Letter Subgrid Count II
source: cses
sourceUrl: https://cses.fi/problemset/task/3416
difficulty: hard
patterns: [counting, sliding-window, two-pointers, bitmask]
relatedLessons: [a2-sliding-window, a2-two-pointers, a13-and-or-xor, a5-queue, a2-matrix, a14-deriving-optimization]
companies: []
timeToSolve: 40
---

## 1. Problem restatement

You get a square grid with n rows and n columns. Each cell holds one of the first k uppercase letters. A **subgrid** is a rectangle inside the grid: some neighbouring rows and some neighbouring columns. Count the rectangles in which each of the k letters occurs at least once.

**Example 1** (the CSES example)

- Input: `5 3`, then the rows `ABBBC`, `BBBBC`, `BCAAA`, `AAAAA`, `AAAAA`
- Output: `70`
- Why: the grid has 225 rectangles. 70 of them contain an A, a B and a C. One of them is the whole first row. The rows 4 and 5 alone never work, because they only have the letter A.

**Example 2** (an extra example)

- Input: `3 2`, then the rows `AAB`, `AAA`, `AAA`
- Output: `8`
- Why: the only B is in the top right corner. A rectangle with this cell can have 1 to 3 rows and 1 to 3 columns, so there are 9. The one that is only this cell has no A.

**What the problem statement guarantees**

- 1 ≤ n ≤ 500 and 1 ≤ k ≤ 26.
- The letters are the first k uppercase letters.
- Time limit: 1 second (memory limit 512 MB).

## 2. Practice first: try it before reading on

If you have not solved this yet, stop here and try. A first solution is short. The hard part is that the number of letters wants to sneak into the running time.

**How to practise**

1. Set a timer for 40 minutes and talk out loud.
2. Take the first three rows of Example 1. Count by hand which column ranges work for these three rows together.
3. Say a first solution. How many rectangles does a 500 × 500 grid have?
4. Write a solution whose steps you can bound for every grid, not only for friendly ones.
5. Test it with both examples, with a letter that never occurs, and with k = 1.

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> Fix the top row and the bottom row of the rectangle. What do you need to know about each column between them? Does the order of the letters inside a column matter?

> [!HINT] Hint 2: the kind of tool you need
> A column becomes a set of letters. Now you have a row of n sets, and you look for ranges whose sets together are complete. If a range is complete, a larger one is too. So two edges can move from left to right and never go back.

> [!HINT] Hint 3: almost the whole plan
> Store each set as the bits of one number, so that joining two sets is one step. Adding a column on the right is then cheap, but removing one on the left is not. Cut the range into two parts. For the left part, prepare the joined set from each column up to the cut. For the right part, keep one joined set. When the left part is used up, the right part becomes the new left part.

**Check yourself before revealing the walkthrough**

- [ ] Example 2 gives 8, not 9
- [ ] A letter that never occurs makes the answer 0
- [ ] k = 1 on a 3 × 3 grid gives 36, all rectangles
- [ ] My answer for a 500 × 500 grid does not overflow
- [ ] I can say how many steps a grid with 26 random letters needs, and a grid with only one letter

## 3. Interview script: understand the problem (≈4 min)

**Me:** I count rectangles that contain each of the k letters at least once. Is a single cell a rectangle?

**Interviewer:** Yes. It can only count if k is 1.

**Me:** What if one of the k letters isn't in the grid at all?

**Interviewer:** Then no rectangle is complete. Print 0.

**Me:** Two rectangles at different places with the same letters count twice?

**Interviewer:** Yes, you count places, not contents.

**Me:** Let me take the first three rows of the example and look at the rectangles that use exactly these rows. For a column only one thing is important: which letters are in it.

```text
row 0        A   B   B   B   C
row 1        B   B   B   B   C
row 2        B   C   A   A   A
             --------------------
in column    AB  BC  AB  AB  AC
column       0   1   2   3   4
```

**Me:** The columns 0 and 1 together have A, B and C. So all ranges that start at 0 and end at 1 or later work: four ranges. From column 1 it needs column 2: three ranges. From column 2 I have to go to column 4 to find a C, and from column 3 as well: one range each. That's 4 + 3 + 1 + 1 = 9.

**Interviewer:** And from column 4?

**Me:** There I only have A and C, so nothing. For these two border rows the answer is 9. The grid has 15 pairs of border rows, and I'd add up all of them.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| n ≤ 500 | There are 125,250 pairs of top and bottom rows. With 500 columns each, one pass over the columns per pair is about 63 million steps. That fits. A second loop over the columns does not. |
| k ≤ 26 | A set of letters fits into the bits of one `int`. But a loop over all letters inside the 63 million steps makes 1.6 billion. |
| Rectangles, not squares | Both sides are free, so there are up to about 1.57 · 10^10 rectangles. I can't look at each one, and the answer needs `long`. |
| Time limit 1 s | I count simple steps carefully. A hidden factor of 26 matters here. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| A single cell is a rectangle | Width 1 and height 1 are allowed. With k = 1 all rectangles count. |
| A letter may be missing in the grid | The answer is 0. It needs no special case if I compare with the full set. |
| Places are counted | Each rectangle is identified by its four borders. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| The n rows come as n lines without spaces | It is so in the example. I read whole lines. |
| The grid is always square | The input has only one size. My method doesn't need it. |

### Edge cases I will keep in mind

- One cell with k = 1: the answer is 1. With k = 2 it is 0.
- A letter that never occurs: 0.
- k = 1: every rectangle counts.
- Each letter occurs exactly once: `AB`, `CD` with k = 4. Only the whole grid works.
- The letters are spread over the columns: three rows `ABC`. Or over the rows: `AAA`, `BBB`, `CCC`.
- n = 500, where the answer is far above the limit of an `int`.

## 4. Think out loud: from first idea to best solution

> "A rectangle has four borders. If I try all four, that's too many. So I fix two of them, top and bottom, and ask what I still need. Each column shrinks to a set of letters. Then the question has only one dimension: which column ranges are complete? There, a longer range is never worse, and that lets two pointers do the work of two loops. The last problem is a small one: how do I take a column out of a set?"

### Approach 1: Look at every rectangle (too slow)

#### What I say out loud

> "Four loops choose the borders. For each rectangle I go through its cells and tick off the letters. I can stop as soon as all k letters have been seen."

#### Intuition

The definition as a program. I keep a list of k places, `seen`, and a counter `different`. A cell with a new letter raises the counter. If it reaches k, the rectangle is good.

#### Algorithm

1. For each top row, bottom row, left column and right column with top ≤ bottom and left ≤ right:
2. Go through the cells of this rectangle. If a letter is new, mark it and raise `different`.
3. If `different` is k, count the rectangle and stop looking at its cells.
4. Print the counter.

#### Why it is correct

The four loops produce each rectangle once. A rectangle is counted exactly if k different letters were found in it. Only k different letters exist, so then all of them are there.

#### Dry run

Example 1. These are the rectangles with the rows 0 to 2, the ones I counted by hand.

| Columns | Cells looked at | Result |
|---|---|---|
| 0..0 | 3 of 3 | no C |
| 0..1 | 6 of 6 | good, the C is the last cell |
| 0..2 | 8 of 9 | good |
| 0..3 | 10 of 12 | good |
| 0..4 | 5 of 15 | good, the first row is enough |
| 1..1 | 3 of 3 | no A |
| 1..2 | 6 of 6 | good |
| 1..3 | 8 of 9 | good |
| 1..4 | 10 of 12 | good |
| 2..2 | 3 of 3 | no C |
| 2..3 | 6 of 6 | no C |
| 2..4 | 7 of 9 | good |
| 3..3 | 3 of 3 | no C |
| 3..4 | 5 of 6 | good |
| 4..4 | 3 of 3 | no B |

9 of the 15 are good. For the whole grid the program looks at 919 cells in 225 rectangles, and prints `70`.

#### Java code

```java title="Approach 1: look at every rectangle (only for small n)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.StringTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        StringTokenizer first = new StringTokenizer(in.readLine());
        int n = Integer.parseInt(first.nextToken()), k = Integer.parseInt(first.nextToken());
        char[][] grid = new char[n][];
        for (int r = 0; r < n; r++) grid[r] = in.readLine().trim().toCharArray();

        long good = 0;
        for (int top = 0; top < n; top++) {
            for (int bottom = top; bottom < n; bottom++) {
                for (int left = 0; left < n; left++) {
                    for (int right = left; right < n; right++) {
                        if (hasAll(grid, k, top, bottom, left, right)) good++;
                    }
                }
            }
        }
        System.out.println(good);
    }

    /** Looks at the cells of one rectangle until each of the k letters was seen. */
    static boolean hasAll(char[][] grid, int k, int top, int bottom, int left, int right) {
        boolean[] seen = new boolean[k];
        int different = 0;
        for (int r = top; r <= bottom; r++) {
            for (int c = left; c <= right; c++) {
                int letter = grid[r][c] - 'A';
                if (seen[letter]) continue;
                seen[letter] = true;
                if (++different == k) return true;
            }
        }
        return false;
    }
}
```

#### Time complexity

**O(n⁶)** in the worst case. There are (n(n + 1) / 2)² rectangles, and each has up to n² cells. The worst case is a grid in which a letter is missing, because then the search never stops early. For n = 500 the areas of all rectangles add up to about 4.4 · 10^14 cells. At a rough 10^8 simple steps per second, that is about 50 days.

#### Space complexity

**O(k)** for the list `seen`, besides the grid.

#### The bridge to the next approach

> "Look at the table. Column 1 belongs to eight of these rectangles, always with the same three cells. And each time they give me the same: a B and a C. So for fixed rows, I should read a column once and remember its set of letters. If the bottom border moves down by one row, each column only gets one more letter."

### Approach 2: Turn each column into a set (too slow)

#### What I say out loud

> "I fix the top row and let the bottom row move down. For each column I keep the set of letters between these two rows. Then I try each left column, and go to the right until the joined set is complete. From there on, every further right column works too, so I add them all at once and stop."

#### Intuition

A set of letters can be written as the bits of one number. This is called a **[[a13-bitmasking|bitmask]]**. Bit 0 stands for A, bit 1 for B, bit 2 for C.

```text
                 C B A
column 0: AB     0 1 1     = 3
column 1: BC     1 1 0     = 6
                 -----
3 | 6            1 1 1     = 7 = all three letters
```

- `1 << x` is the set that contains only letter number x.
- `a | b` (OR) joins two sets: a bit is 1 if it is 1 in a or in b.
- `(1 << k) - 1` is the set of all k letters. For k = 3 it is 8 − 1 = 7.

So joining two sets of up to 26 letters is one step for the processor.

#### Algorithm

1. Store each cell as a set with one letter.
2. For each top row: start with empty column sets. Let the bottom row go from top to n − 1, and add the letters of the new bottom row to the column sets.
3. For each left column: join the sets from left to right until all letters are there. If that happens at column `right`, add n − right to the answer.
4. Print the sum.

#### Why it is correct

- A letter is in the rectangle exactly if it is in one of its columns, between the top and the bottom row. So the joined set of the columns is the set of letters in the rectangle.
- A larger range has all letters of the smaller one. So if `right` is the first column where the set is complete, then `right`, right + 1, …, n − 1 all work, and no earlier one does. That is n − right ranges.

#### Dry run

Example 1, the rows 0 to 2. The column sets are AB, BC, AB, AB, AC.

| Left | Joined set, step by step | Complete at | Added |
|---|---|---|---|
| 0 | AB, ABC | 1 | 5 − 1 = 4 |
| 1 | BC, ABC | 2 | 5 − 2 = 3 |
| 2 | AB, AB, ABC | 4 | 5 − 4 = 1 |
| 3 | AB, ABC | 4 | 5 − 4 = 1 |
| 4 | AC | never | 0 |

The sum is 9, as before. Over all pairs of rows, there are 184 joining steps. It prints `70`.

#### Java code

```java title="Approach 2: turn each column into a set (only for small n)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.StringTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        StringTokenizer first = new StringTokenizer(in.readLine());
        int n = Integer.parseInt(first.nextToken()), k = Integer.parseInt(first.nextToken());
        int[][] bit = new int[n][n];                        // the letter of each cell as a set with one element
        for (int r = 0; r < n; r++) {
            String line = in.readLine();
            for (int c = 0; c < n; c++) bit[r][c] = 1 << (line.charAt(c) - 'A');
        }

        int all = (1 << k) - 1;                             // the set with all k letters
        long good = 0;
        for (int top = 0; top < n; top++) {
            int[] column = new int[n];                      // column[c] = the letters in column c, rows top..bottom
            for (int bottom = top; bottom < n; bottom++) {
                for (int c = 0; c < n; c++) column[c] |= bit[bottom][c];
                good += grow(column, all);
            }
        }
        System.out.println(good);
    }

    /** For two fixed rows: the number of column ranges whose sets together contain all letters. */
    static long grow(int[] column, int all) {
        int n = column.length;
        long good = 0;
        for (int left = 0; left < n; left++) {
            int seen = 0;
            for (int right = left; right < n; right++) {
                seen |= column[right];
                if (seen == all) {
                    good += n - right;                      // this right edge and all further ones
                    break;
                }
            }
        }
        return good;
    }
}
```

#### Time complexity

**O(n⁴)** in the worst case: n(n + 1) / 2 pairs of rows, and for each pair up to n(n + 1) / 2 joining steps.

This approach is much better on friendly grids than its bound. I counted the joining steps for n = 500:

| Grid | Joining steps |
|---|---|
| 3 random letters | 65,015,027 |
| 26 random letters | 173,391,265 |
| left half A, right half B | 7,890,750,000 |
| only A, but k = 2 | 15,687,562,500 |

With random letters, a few columns are enough. In the last two grids the search has to go far each time. I could stop as soon as one left column fails, because then all later ones fail as well. That repairs the last row of the table, but not the one before it.

#### Space complexity

**O(n²)** for the grid of single-letter sets, about 1 MB for n = 500. The column sets need O(n).

#### The bridge to the next approach

> "In the half-and-half grid, each left column starts from an empty set and joins the same columns up to the middle again. But I know something about the next left column. If the range from 2 to `right` isn't complete, the range from 3 to `right` isn't either. So the place where the set becomes complete never moves to the left. Then I don't need to start again. I can move two edges, each only to the right."

### Approach 3: A sliding window with letter counters (too slow for many letters)

#### What I say out loud

> "I move the right edge one column at a time. The left edge follows as far as it can. A set isn't enough now, because I also have to take columns out. So for each letter I count how many columns of the window contain it. If a count drops to 0, the letter is gone."

#### Intuition

A range with two edges that only move forward is called a **[[a2-sliding-window|sliding window]]**.

For each right edge, let `left` be the number of left edges that work. They are always the first ones: 0, 1, …, left − 1. For if a range from 5 to `right` is complete, then the longer one from 4 to `right` is too. And if `right` moves on, all of these stay good, so `left` never goes down.

So the window from `left` to `right` is the first one that is **not** complete. I add `left`, not 1.

```text
column       0    1    2    3    4
set          AB   BC   AB   AB   AC

right = 2    x    x   [AB]                 left = 2: 0 and 1 work
right = 3    x    x   [AB   AB]            no C inside: still 2
right = 4    x    x    x    x   [AC]       left = 4: 0, 1, 2, 3 work
```

Notice the jump in the last line. Column 4 brings a C, and then two left edges start to work at once.

#### Algorithm

1. Build the column sets as in Approach 2.
2. For each pair of rows, start with an empty window and `left = 0`.
3. For each `right`: raise the counter of each letter in this column. If a counter was 0 before, one more different letter is in the window.
4. While all k letters are in the window: take out column `left`, lower the counters of its letters, and move `left` on by one.
5. Add `left` to the answer.

To go through the letters of a set, I use two tricks. `Integer.numberOfTrailingZeros(set)` gives the number of the lowest letter in the set. `set & (set - 1)` removes this letter.

#### Why it is correct

**Invariant:** after step 4, exactly the left edges 0 to left − 1 give a complete range that ends at `right`.

- Each edge that was passed worked when it was passed, for this `right` or an earlier one. A longer range keeps all letters, so it still works.
- The loop stops when the window from `left` on is not complete. All shorter ranges, which start later, have no more letters. So they are not complete either.

The loop always stops: an empty window has 0 different letters, and k is at least 1.

#### Dry run

Example 1, the rows 0 to 2. The counters are for A, B, C.

| `right` | Set | Counters after adding | Taken out | Counters after | `left` = added |
|---|---|---|---|---|---|
| 0 | AB | 1 1 0 | nothing, no C | 1 1 0 | 0 |
| 1 | BC | 1 2 1 | column 0 | 0 1 1 | 1 |
| 2 | AB | 1 2 1 | column 1 | 1 1 0 | 2 |
| 3 | AB | 2 2 0 | nothing, no C | 2 2 0 | 2 |
| 4 | AC | 3 2 1 | columns 2 and 3 | 1 0 1 | 4 |

0 + 1 + 2 + 2 + 4 = 9. Over all pairs of rows, the counters change 172 times. It prints `70`.

#### Java code

```java title="Approach 3: a sliding window with letter counters (only for small n or k)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.StringTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        StringTokenizer first = new StringTokenizer(in.readLine());
        int n = Integer.parseInt(first.nextToken()), k = Integer.parseInt(first.nextToken());
        int[][] bit = new int[n][n];                        // the letter of each cell as a set with one element
        for (int r = 0; r < n; r++) {
            String line = in.readLine();
            for (int c = 0; c < n; c++) bit[r][c] = 1 << (line.charAt(c) - 'A');
        }

        long good = 0;
        for (int top = 0; top < n; top++) {
            int[] column = new int[n];                      // column[c] = the letters in column c, rows top..bottom
            for (int bottom = top; bottom < n; bottom++) {
                for (int c = 0; c < n; c++) column[c] |= bit[bottom][c];
                good += countLetters(column, k);
            }
        }
        System.out.println(good);
    }

    /** For two fixed rows: the number of column ranges whose sets together contain all letters. */
    static long countLetters(int[] column, int k) {
        int[] columnsWith = new int[k];                     // columnsWith[x] = window columns that contain letter x
        int different = 0, left = 0;                        // different = letters with a count above 0
        long good = 0;
        for (int right = 0; right < column.length; right++) {
            for (int set = column[right]; set != 0; set &= set - 1) {
                if (columnsWith[Integer.numberOfTrailingZeros(set)]++ == 0) different++;
            }
            while (different == k) {                        // left works for this right edge, so move on
                for (int set = column[left++]; set != 0; set &= set - 1) {
                    if (--columnsWith[Integer.numberOfTrailingZeros(set)] == 0) different--;
                }
            }
            good += left;                                   // the left edges 0..left - 1 work
        }
        return good;
    }
}
```

#### Time complexity

**O(n³ · k)** in the worst case. For each pair of rows, each column enters the window once and leaves it at most once. That is at most 2n moves, although there is a loop inside a loop. But one move touches each letter of the column set, and that can be k letters.

For n = 500 and k = 26 the bound is about 3.3 · 10^9 counter changes. And random grids come close, because a column with many rows contains nearly all letters. For 26 random letters I counted 2,946,264,484 changes. This is seventeen times the number of joining steps that Approach 2 needs on the same grid. A better bound does not mean that it is better on each input.

#### Space complexity

**O(n²)** for the grid as sets, O(n) for the column sets, O(k) for the counters.

#### The bridge to the next approach

> "The window is right: 63 million moves of the right edge, and at most as many of the left one. The counters are what costs too much. Joining sets was one step for all letters together. I only gave it up because I can't take a set out of a joined one: if I remove AB from ABC, I don't know whether another column has a B. So I need the joined set of a window without ever removing something. What if I prepare the sets for all positions of the left edge in advance?"

### Approach 4: A sliding window in two parts (recommended)

#### What I say out loud

> "I cut the window at a place `middle`. For the columns up to `middle`, I store for each start the joined set from there to `middle`. For the columns after it, I keep one joined set. The set of the whole window is one OR of two numbers. If the left edge moves on, I read the next stored set. If it passes the cut, I make a new cut at the right edge, and prepare the stored sets for the columns that are in the window now."

#### Intuition

This is the trick for building a queue from two stacks, as in [[nc-implement-queue-using-stacks|Implement Queue using Stacks]]. New elements go to the new part. Old ones are taken from the old part. Only when the old part is empty, everything is moved over at once.

```text
              old part                 new part
        left ........ middle | middle + 1 ........ right
        suffix[left]         |            fresh
        joined, one number   |            joined, one number
        for each start       |

        letters in the window = suffix[left] | fresh
```

- Right edge moves on: `fresh` gets one more column. One step.
- Left edge moves on: read `suffix[left + 1]` instead of `suffix[left]`. Nothing is removed from any set.
- The old part is used up: walk once from `right` back to `left` and join on the way. This gives all stored sets for the new old part, and `fresh` starts empty.

```mermaid title="What happens for each new right column"
flowchart TD
    A["add column right to fresh"] --> B{"suffix[left] | fresh has all letters?"}
    B -->|no| C["add left to the answer"]
    B -->|yes| D["move left on by one"]
    D --> E{"is left still at most middle + 1?"}
    E -->|yes| B
    E -->|no| F["new cut: middle = right, fill suffix, empty fresh"]
    F --> B
```

Notice the position middle + 1. There the old part is empty, and `suffix[middle + 1]` is 0, the empty set. The window is then exactly the new part, and `fresh` describes it. Only the step after that takes a column out of the new part, and needs a new cut.

#### Algorithm

1. Build the column sets as before.
2. For each pair of rows: `left = 0`, `middle = -1`, `fresh = 0`, `suffix[0] = 0`. Both parts are empty.
3. For each `right`: join the column into `fresh`.
4. While `suffix[left] | fresh` is the full set: move `left` on by one. If `left` is now larger than middle + 1, set `middle = right`, fill `suffix` from `right` back to `left`, and empty `fresh`.
5. Add `left` to the answer.

#### Why it is correct

**Invariant 1:** `suffix[left]` is the joined set of the columns left..middle, and `fresh` that of the columns middle + 1..right. Together they are the window.

- A new right column belongs to the new part, and it is joined into `fresh`.
- While left ≤ middle + 1, a step of `left` only shortens the old part. The stored value for the new start is ready, and `fresh` does not change.
- If `left` passes middle + 1, a column of the new part leaves. The new cut computes everything from the columns left..right, so the column that left is not included any more.

**Invariant 2:** after the inner loop, exactly the left edges 0 to left − 1 work for this `right`. The reason is the same as in Approach 3. Only the way of asking "is the window complete?" has changed.

The loop ends: when the window is empty, both sets are empty, and that is not the full set.

**The 30-second version to say to the interviewer:**

> "I fix the top and the bottom row, and each column becomes a bitmask of its letters. For each right edge, the left edges that work are the first ones, and their number never goes down, so it's a sliding window. An OR can't be undone. So I split the window: stored suffix ORs for the old part, one OR for the new part. A column is moved from new to old at most once, so all steps are constant on average. In total it's n cubed, with no factor for the letters."

#### Dry run

Example 1, the rows 0 to 2. The sets are AB, BC, AB, AB, AC, and "–" is the empty set.

| `right` | `fresh` | Old part | `suffix[left]` | What happens | Added |
|---|---|---|---|---|---|
| 0 | AB | empty | – | no C, not complete | 0 |
| 1 | ABC | empty | – | complete: `left` = 1, past middle + 1 = 0. New cut at 1: suffix[1] = BC, `fresh` = –. Not complete | 1 |
| 2 | AB | 1..1 | BC | BC and AB are complete: `left` = 2 = middle + 1, the old part is empty. AB alone is not complete | 2 |
| 3 | AB | empty | – | not complete | 2 |
| 4 | ABC | empty | – | complete: `left` = 3, past 2. New cut at 4: suffix[4] = AC, suffix[3] = ABC. Complete: `left` = 4. AC is not complete | 4 |

The sum is 9. Notice the row for `right` = 2. Column 1 leaves the window by reading another stored value. Nobody had to find out whether its B is still in another column.

Over all pairs of rows: 75 steps of the right edge, 29 of the left edge, and 30 stored sets. It prints `70`.

#### Java code

```java title="Approach 4: a sliding window in two parts (recommended)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.StringTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        StringTokenizer first = new StringTokenizer(in.readLine());
        int n = Integer.parseInt(first.nextToken()), k = Integer.parseInt(first.nextToken());
        int[][] bit = new int[n][n];                        // the letter of each cell as a set with one element
        for (int r = 0; r < n; r++) {
            String line = in.readLine();
            for (int c = 0; c < n; c++) bit[r][c] = 1 << (line.charAt(c) - 'A');
        }

        int all = (1 << k) - 1;                             // the set with all k letters
        int[] suffix = new int[n + 1];                      // scratch space for count
        long good = 0;
        for (int top = 0; top < n; top++) {
            int[] column = new int[n];                      // column[c] = the letters in column c, rows top..bottom
            for (int bottom = top; bottom < n; bottom++) {
                for (int c = 0; c < n; c++) column[c] |= bit[bottom][c];
                good += count(column, suffix, all);
            }
        }
        System.out.println(good);
    }

    /** For two fixed rows: the number of column ranges whose sets together contain all letters. */
    static long count(int[] column, int[] suffix, int all) {
        int left = 0, middle = -1;                          // the old part is left..middle, the new part the rest
        int fresh = 0;                                      // the letters in the new part, middle + 1..right
        long good = 0;
        suffix[0] = 0;                                      // suffix[c] = the letters in columns c..middle
        for (int right = 0; right < column.length; right++) {
            fresh |= column[right];
            while ((suffix[left] | fresh) == all) {         // left works for this right edge, so move on
                left++;
                if (left <= middle + 1) continue;
                middle = right;                             // the old part was empty: the new one takes its place
                suffix[right + 1] = 0;
                for (int c = right; c >= left; c--) suffix[c] = suffix[c + 1] | column[c];
                fresh = 0;
            }
            good += left;                                   // the left edges 0..left - 1 work
        }
        return good;
    }
}
```

#### Time complexity

**O(n³).** There are n(n + 1) / 2 pairs of rows. For each pair:

- n steps to add the new bottom row to the column sets;
- n steps of the right edge;
- at most n steps of the left edge;
- at most n stored sets. A column is stored only when a cut is made at or after it, and then it is in the old part. It never comes back to the new part, so it is stored at most once.

So it is at most 4n steps for each pair. For n = 500 that is at most 2.5 · 10^8 very simple steps, on each grid and for each k. This is about as much as fits into a second with a rough 10^8 per second, and here the steps are only ORs on short arrays. On my laptop with JDK 17, the grid with 26 random letters took about 0.2 seconds including the start of the JVM. Approach 3 took about 3 seconds on the same grid.

#### Space complexity

**O(n²)** for the grid as sets, about 1 MB. Besides that, two arrays with about n numbers each. The grid could also stay as text.

#### The bridge to the alternative

> "This works for all 26 letters at the same cost. But if there are only two or three letters, I can turn the question round: how many rectangles do NOT have an A? Those consist only of other letters, and such filled rectangles can be counted without looking at pairs of rows."

### Alternative: Count the rectangles with missing letters

#### What I say out loud

> "All rectangles, minus those without an A, minus those without a B. But a rectangle with neither A nor B was subtracted twice, so I add it back. For each set of missing letters I count the rectangles that avoid it. That takes one pass over the grid."

#### Intuition

This rule is called **inclusion–exclusion**: subtract the groups, add the overlaps of two groups back, subtract the overlaps of three, and so on.

```text
Example 1, how many rectangles avoid all letters of a set:

set         {}    A    B    C    AB   AC   BC   ABC
rectangles  225   42   85   120  4    24   64   0
sign        +     -    -    -    +    +    +    -

225 - 42 - 85 - 120 + 4 + 24 + 64 - 0 = 70
```

For one set: a cell is allowed if its letter is not in the set. Count the rectangles made of allowed cells by their bottom right corner. For each column I know how many allowed cells there are in a row upwards, its height. A rectangle that ends in a cell and starts at an earlier column can be as high as the lowest column between them. [[cses-filled-subgrid-count-ii|Filled Subgrid Count II]] explains this part in detail.

#### Algorithm

1. For each set `missing` of the k letters, also the empty one:
2. Go through the grid. Keep the height of allowed cells for each column.
3. For each cell, find the nearest column p to the left with a smaller height. All starts after p can use the full height of this column: `(c - p) * height[c]` rectangles. For starts up to p, the lowest column is at p or before it, so the count is the same as for the cell in column p.
4. Add the sum with a plus sign if the set has an even number of letters, and with a minus sign otherwise.

#### Why it is correct

Take a rectangle in which j of the k letters are missing. It is counted for each subset of these j letters. If j is 0, that's only the empty set, so it counts once. If j ≥ 1, there are as many subsets with an even number of elements as with an odd number, because adding or removing one fixed letter pairs them up. So its plus and minus signs cancel, and it counts 0.

The search for p may jump from column to column with `lower`: everything between `lower[p]` and p is at least as high as p, so it is at least as high as the current column too.

#### Dry run

Example 2, k = 2. The sets of missing letters:

| `missing` | Allowed cells | Rectangles | Sign |
|---|---|---|---|
| none | all 9 | 36 | + |
| A | only the B | 1 | − |
| B | all but the top right cell | 27 | − |
| A and B | none | 0 | + |

36 − 1 − 27 + 0 = 8. It prints `8`.

#### Java code

```java title="Alternative: count the rectangles with missing letters (only for small k)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.StringTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        StringTokenizer first = new StringTokenizer(in.readLine());
        int n = Integer.parseInt(first.nextToken()), k = Integer.parseInt(first.nextToken());
        int[][] letter = new int[n][n];
        for (int r = 0; r < n; r++) {
            String line = in.readLine();
            for (int c = 0; c < n; c++) letter[r][c] = line.charAt(c) - 'A';
        }

        long good = 0;
        for (int missing = 0; missing < 1 << k; missing++) {    // each set of letters that must not occur
            long without = avoiding(letter, missing);
            good += Integer.bitCount(missing) % 2 == 0 ? without : -without;
        }
        System.out.println(good);
    }

    /** The number of rectangles without any letter of the set "missing". */
    static long avoiding(int[][] letter, int missing) {
        int n = letter.length;
        int[] height = new int[n];                          // allowed cells in a row, upwards from this cell
        int[] lower = new int[n];                           // the nearest column to the left with a smaller height
        long[] ending = new long[n];                        // allowed rectangles with their last cell here
        long total = 0;
        for (int r = 0; r < n; r++) {
            for (int c = 0; c < n; c++) {
                height[c] = (missing >> letter[r][c] & 1) == 1 ? 0 : height[c] + 1;
                int p = c - 1;
                while (p >= 0 && height[p] >= height[c]) p = lower[p];
                lower[c] = p;
                ending[c] = (long) (c - p) * height[c] + (p >= 0 ? ending[p] : 0);
                total += ending[c];
            }
        }
        return total;
    }
}
```

#### Time complexity

**O(2^k · n²).** There are 2^k sets. One pass costs O(n²): in a row, the jumps of the inner loop pass each column at most once, because a column that was jumped over is hidden behind the current one from then on.

For k = 3 and n = 500 that is 8 passes over 250,000 cells, about 2 million cells. For k = 26 it would be 67 million passes.

#### Space complexity

**O(n²)** for the stored grid, and three arrays with n places.

## 5. Comparison table

n = the size of the grid, k = the number of letters. No approach depends on chance. The space for the grid is included where the program stores it as numbers.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Every rectangle | far less if all letters are near each other | O(n⁶) | O(k) |
| 2. Columns as sets | about O(n³) if a few columns are enough | O(n⁴) | O(n²) |
| 3. Window with counters | O(n³ · k) with random letters | O(n³ · k) | O(n² + k) |
| 4. Window in two parts | O(n³) | O(n³) | O(n²) |
| Alternative: missing letters | O(2^k · n²) | O(2^k · n²) | O(n²) |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Every rectangle | The definition as a program | Weeks for the largest grid | As a reference for tests |
| 2. Columns as sets | Short; fast if the letters are well mixed | 7.9 · 10^9 steps if two letters are far apart | A small grid, or data that is known to be random |
| 3. Window with counters | The usual sliding window; also answers "how many columns have this letter" | Pays for each letter: 2.9 · 10^9 steps with 26 random letters | If k is small, or if counts are needed |
| 4. Window in two parts | The same bound for each grid and each k | The cut needs care at the borders | The answer in an interview |
| Alternative: missing letters | Very fast for a few letters, also with a much larger n | Useless from about k = 10 | k up to about 7, or a grid with thousands of rows |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 4. Say the step from rectangles to column sets first, and then the sliding window. If time is short, write Approach 3 first and name its cost honestly: a factor of up to 26. Then replace the counters by the two parts. The rest of the program stays the same.

**Is it optimal?** I don't know a method that is faster than O(n³) for every k, and I would say it like that. What I can prove is only a lower bound of Ω(n²): in the worst case a correct program must look at essentially every cell, because a single cell can hold the only B.

**When another one is better in practice:** the alternative, if k is very small. For k = 3 it handles 2 million cells instead of up to 250 million steps.

**Where to stop:** after Approach 4. With 63 million positions of the right edge and a small, fixed amount of work for each, the limit is met.

## 7. Interview script: code it and test it

### What I say while coding

> "Each cell becomes a set with one letter, `1 << (letter - 'A')`. With 26 letters the highest bit is 25, so an `int` is enough."

> "`column` starts empty for each new top row. Then each new bottom row adds one letter to each column."

> "`good` is a `long`. For n = 500 there are more than 15 billion rectangles."

> "In `count`, the old part is left..middle. At the start, `middle` is −1 and `left` is 0, so left is middle + 1: the old part is empty."

> "`suffix[0] = 0` is needed, because the array still holds values from the last pair of rows."

> "After `left++` I look whether I'm still at most one behind the cut. If yes, the stored value is right. If no, I cut again at `right`."

> "`suffix` has n + 1 places. After a cut at the last column, `left` can reach n, and `suffix[n]` must be the empty set."

> "I add `left` for each right edge. It's the number of left edges that work."

### Testing out loud

**A normal case, Example 1:** for the rows 0 to 2, the table in Approach 4 gives 0 + 1 + 2 + 2 + 4 = 9. All 15 pairs of rows together give 70. It prints `70`. Correct.

**Example 2:** with the top row 0 and the bottom row 0, the sets are A, A, B. At `right` = 2, `fresh` is AB, and `left` goes to 2: it adds 2. With the bottom rows 1 and 2, the last set is AB, so `left` goes to 3, and each adds 3. The pairs without row 0 add nothing. 2 + 3 + 3 = 8. Correct.

**One cell, k = 1:** `fresh` is A, which is the full set. `left` becomes 1, the cut is at 0, and `suffix[1]` is empty. The window is empty, so the loop stops. It adds 1 and prints `1`. With k = 2, A is not the full set, and it prints `0`. Correct.

**A letter that never occurs, three rows `AAA`, k = 2:** the full set is never reached, `left` stays 0. It prints `0`. Correct.

**k = 1, three rows `AAA`:** each window is complete until it is empty. So `left` is right + 1, and each pair of rows adds 1 + 2 + 3 = 6. There are 6 pairs: `36`. Correct.

**Each letter once, `AB`, `CD`, k = 4:** only with both rows the sets are AC and BD. At `right` = 1 they are complete, `left` becomes 1, and BD alone is not. It adds 1 and prints `1`. Correct.

**Three rows `ABC`, k = 3:** each of the 6 pairs of rows needs all three columns, and adds 1. It prints `6`. **`AAA`, `BBB`, `CCC`:** only the pair 0 and 2 works, and there each single column is complete. It adds 1 + 2 + 3 and prints `6`. Correct.

**The largest input, n = 500 with 26 letters along the diagonals:** the program prints `15608897550`. A formula in my tests gives the same number: a rectangle with h rows and w columns has all letters exactly if h + w − 1 is at least 26. Correct.

**Official tests:** the site stores one CSES test for this problem, a grid with n = 10 and k = 2. All approaches pass it with `1785`. It is small, so my own tests also compare several hundred small random grids with a brute force that works differently, and grids up to n = 500 with formulas.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 4 min | Single cells, missing letters, places are counted |
| By hand | 4 min | Three rows as five sets |
| Fix two rows | 5 min | Column sets as bitmasks, 125,250 pairs |
| Sliding window | 7 min | Why `left` never goes back, why `left` is added |
| Without counters | 7 min | OR can't be undone, the two parts |
| Code | 9 min | Column sets, the window, the cut |
| Test | 4 min | Example 2, k = 1, a missing letter |
| Challenges and reserve | 5 min | The factor k, few letters |

**Where the time should go:** into the sentence "for a fixed right edge, the first `left` left edges work". Both window versions depend on it.

**If you get stuck:**

1. Forget the grid. Write five sets in a row and look for complete ranges. That's the whole problem for one pair of rows.
2. If the two parts confuse you, write the version with counters. It is correct, and you can replace the counters later.
3. If the counts are wrong, print `left` for each right edge and compare with the table above.

## 9. Interviewer challenges

### About the window

#### Why can't you take a column out with `seen & ~column[left]`?

**What they are testing:** whether you see what information an OR loses.

**How to reason:** two columns contain a B. One of them leaves. Is there still a B?

**What I say:** "Because the letters of the column that leaves can also be in other columns. An OR only says that a letter is there, not how often. In the window with the sets BC and AB, taking out BC would delete the B, although AB still has one. I tried it: Example 1 then gives 58 instead of 70. Either I count the columns for each letter, or I arrange the work so that nothing has to be taken out. The two parts do the second."

**Nuance:** for a sum or an XOR, taking out is possible, because a value can be subtracted or cancelled. OR, AND, minimum and maximum have no such way back. The two parts work for all of them.

#### There is a loop in a loop in a loop, and another one for the cut. Why is it not O(n⁴)?

**What they are testing:** whether you can count work over a whole run instead of the nesting of loops.

**How to reason:** for one pair of rows, how often can `left` move? How often can one column be written into `suffix`?

**What I say:** "`left` starts at 0 and only grows, up to n. So the inner loop has at most n steps for the whole row of columns, not for each right edge. And a cut stores only columns after the old cut. So each column is stored at most once. In total that's at most 4n steps for a pair of rows, together with the update of the column sets."

**Nuance:** a single right edge can still be expensive, for example if a cut stores 400 columns. The bound holds for the sum. This way of counting is called **amortized** analysis.

### About the cost

#### Why don't you say that the version with counters is O(n³)? 26 is a constant.

**What they are testing:** whether you are honest about factors that matter.

**How to reason:** put the numbers in: 63 million times what?

**What I say:** "Formally I could drop it, since the alphabet is limited. But then I'd hide the reason why it's too slow. With 26 random letters I counted 2.9 billion counter changes. With the two parts it's at most 250 million simple steps. I write O(n³ · k) for the first one, so that everybody sees the difference."

**Nuance:** the version with bitmasks also uses the limit of 26: a set fits into one `int`. For thousands of different letters, a set needs several numbers, and the factor comes back, divided by 32 or 64.

#### You could stop Approach 2 when a left edge finds nothing. Isn't that enough?

**What they are testing:** whether you look for a bad input before you trust an improvement.

**How to reason:** find a grid where each left edge finds something, but late.

**What I say:** "It helps if a letter is missing. But take a grid with A everywhere and a B in the middle column. Each left edge in the left half finds the B, after 125 steps on average. That's about 31,600 steps for one pair of rows, and almost 4 billion in total. The window needs about 500 for each edge."

**Nuance:** on random grids, Approach 2 is really fast, 173 million steps with 26 letters. If the interviewer says that the data is random, it is a fair choice.

## 10. Follow-up questions the interviewer might ask

**"Count only squares."**
Then only one size is free for each corner. A table with the nearest square for each letter needs O(n² · k) time, for n up to 3000. That is [[cses-all-letter-subgrid-count-i|All Letter Subgrid Count I]].

**"The grid has h rows and w columns, and h is much larger than w."**
Fix two columns instead of two rows, so that the pairs are taken from the short side. O(min(h, w)² · max(h, w)) time, O(h · w) space.

**"Count the rectangles with at least t different letters."**
The window stays the same, because a larger range never has fewer letters. Replace the test by `Integer.bitCount(suffix[left] | fresh) >= t`. For t = 0 every rectangle counts, so answer that case directly. O(n³) time, O(n²) space.

**"Exactly t different letters?"**
Rectangles with at least t letters, minus those with at least t + 1. Two runs, O(n³) time, O(n²) space.

**"Find the smallest rectangle with all letters."**
For each pair of rows and each right edge, the narrowest complete range starts at left − 1, if `left` is at least 1. Compare its area (bottom − top + 1) · (right − left + 2) with the best so far. O(n³) time, O(n²) space.

**"There are thousands of different letters."**
A set then needs k / 64 numbers of type `long`, and each OR costs that many steps. O(n³ · k / 64) time. The space is O(n · k / 64) for the column sets, besides the grid.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Counting 1 for each complete window.** For each right edge, all of the first `left` left edges work. With 1 instead of `left`, Example 1 gives 36 instead of 70 (verified).
- **Taking letters out of an OR.** Example 1 gives 58 (verified).
- **Calling the version with counters fast because each column moves only twice.** One move can touch 26 letters.
- **Using the idea for squares.** With two free sides you can hold the rows and move the columns. For squares, the width is fixed as soon as the rows are.

### Implementation mistakes

> [!MISTAKE] Not emptying the column sets for a new top row
> The sets then still contain letters from rows above the rectangle. Example 1 gives 131 instead of 70 (verified). Make the array inside the loop over `top`.

- **`if` instead of `while` in the window.** One new column can let several left edges work, as at `right` = 4 in the dry run. With `if`, the version with counters gives 59 for Example 1 (verified).
- **Forgetting `suffix[right + 1] = 0` at a cut.** Then an old value from an earlier pair of rows is read. Example 1 gives 126, and other grids end with an `ArrayIndexOutOfBoundsException` (verified).
- **An `int` for the answer.** With one letter and k = 1, everything is right up to n = 303. For n = 304 the program prints −2145717696 instead of 2149249600 (verified).
- **A `suffix` array with only n places.** The empty set after the last column needs its own place.

## 12. Pattern recognition

**The pattern:** fix two borders of a rectangle and shrink the rest to one dimension. Then use a sliding window. If the values in the window can be joined but not taken out, split the window into two parts. The lesson [[a2-sliding-window|Sliding Window]] shows the simpler forms.

**Signals in the problem statement:**

- Rectangles in a grid with n around 500: n³ is allowed, n⁴ is not.
- A property that every larger range inherits, such as "contains all letters".
- "Count all", where whole groups of ranges can be added at once.
- A small alphabet, so that a set fits into one number.

**Related problems in this list:**

- [[cses-all-letter-subgrid-count-i|All Letter Subgrid Count I]]: the same grid with squares, and n up to 3000.
- [[cses-border-subgrid-count-ii|Border Subgrid Count II]]: also fixes two rows, but then looks for full columns.
- [[nc-minimum-window-substring|Minimum Window Substring]]: the window with letter counters in one dimension.
- [[cses-sliding-window-or|Sliding Window Or]]: the OR of a window with a fixed length, where the same split into two parts works.
- [[cses-corner-subgrid-count|Corner Subgrid Count]]: pairs of rows with bit sets.

**Takeaway:** if you can join but not take out, never take out. Prepare all left ends of the old part at once.

## 13. 60-second revision card

**Key insight:** for two fixed rows, each column is a set of letters. For each right edge, the first `left` left edges give complete ranges, and `left` never goes down.

**Invariant:** `suffix[left]` joins the columns left..middle, `fresh` joins middle + 1..right. Together they are the window.

**Complexity:** O(n³) time for every k up to 26, at most 4n steps for each of the n(n + 1) / 2 pairs of rows. O(n) space besides the grid.

**Code skeleton:**

```java title="All Letter Subgrid Count II with a window in two parts"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.StringTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        StringTokenizer first = new StringTokenizer(in.readLine());
        int n = Integer.parseInt(first.nextToken()), all = (1 << Integer.parseInt(first.nextToken())) - 1;
        String[] grid = new String[n];
        for (int r = 0; r < n; r++) grid[r] = in.readLine();
        int[] suffix = new int[n + 1];
        long good = 0;
        for (int top = 0; top < n; top++) {
            int[] column = new int[n];
            for (int bottom = top; bottom < n; bottom++) {
                for (int c = 0; c < n; c++) column[c] |= 1 << (grid[bottom].charAt(c) - 'A');
                int left = 0, middle = -1, fresh = 0;
                suffix[0] = 0;
                for (int right = 0; right < n; right++) {
                    fresh |= column[right];
                    while ((suffix[left] | fresh) == all) {
                        if (++left <= middle + 1) continue;
                        middle = right;
                        suffix[right + 1] = 0;
                        for (int c = right; c >= left; c--) suffix[c] = suffix[c + 1] | column[c];
                        fresh = 0;
                    }
                    good += left;
                }
            }
        }
        System.out.println(good);
    }
}
```

**Main traps:**

- Empty the column sets for each top row.
- Add `left`, not 1.
- `while`, not `if`.
- `suffix[right + 1] = 0` at each cut, and n + 1 places.
- `long` for the answer.

**What to say in one breath:** "I fix the top and bottom row and turn each column into a bitmask. Then I slide a window: for each right edge I count the left edges that still give all letters. Since an OR can't be undone, I keep suffix ORs for the old part of the window and one OR for the new part. That's n cubed, about 63 million positions, without a factor for the letters."
