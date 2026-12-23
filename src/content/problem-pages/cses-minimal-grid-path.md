---
problemId: cses-minimal-grid-path
title: Minimal Grid Path
source: cses
sourceUrl: https://cses.fi/problemset/task/3359
difficulty: medium
patterns: [dp, grid-dp, bfs, greedy, strings]
relatedLessons: [a11-grid-dp, a11-2d-dp, a6-bfs, a10-local-vs-global, a1-strings-stringbuilder, a14-deriving-optimization]
companies: []
timeToSolve: 40
---

## 1. Problem restatement

You get an n × n grid with one capital letter in each square. You start in the upper-left square and move to the lower-right square. Each move goes one square to the right or one square down. If you write down the letters of all squares you visit, including the first and the last one, you get a string. Print the lexicographically smallest string that is possible.

Lexicographically smallest means: first in the order of a dictionary. To compare two strings of the same length, look at the first position where they differ. The string with the smaller letter there is smaller.

**Example 1** (the CSES example)

- Input: `4`, then the rows `AACA`, `BABC`, `ABDA`, `AACA`
- Output: `AAABACA`
- Why: no path begins with four letters A. Of the paths that begin with `AAAB`, only one can go on with an A.

**Example 2** (an extra example)

- Input: `4`, then the rows `AAAA`, `ABAB`, `BAAA`, `AAAA`
- Output: `AAAAAAA`
- Why: going right, right, down, down, right, down visits only squares with an A. Most other paths meet a B.

**What the problem statement guarantees**

- 1 ≤ n ≤ 3000.
- Each of the n rows has n letters between A and Z.
- Time limit: 1 second (memory limit 512 MB).

## 2. Practice first: try it before reading on

If you have not solved this yet, stop here and try. A correct solution for small grids is not hard. The large limit is what makes the problem interesting.

**How to practise**

1. Set a timer for 40 minutes and talk out loud.
2. Solve Example 1 by hand. Write down which squares you can be in after one move, after two moves, and so on.
3. Say a first solution. How many strings does it build, and how long are they?
4. Work out how many bytes your solution needs for n = 3000. Then work out how many letters it copies or compares.
5. Write a solution for n = 3000. Test it with a grid that contains only the letter A.

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> All paths have the same length. After three moves, one path has written AAAB and another one AAAC. Can the second one still win?

> [!HINT] Hint 2: the kind of tool you need
> After d moves you are on one diagonal of the grid. Handle all paths at the same time, one diagonal after the other. You do not need to know how a path came to its square, if you only keep the paths that are equally good so far.

> [!HINT] Hint 3: almost the whole plan
> Keep the set of squares on the current diagonal that can be reached with the smallest string so far. For the next diagonal, collect all squares to the right of them or below them. Find the smallest letter among these squares and add it to the answer. Keep only the squares with this letter. Each square is looked at a fixed number of times.

**Check yourself before revealing the walkthrough**

- [ ] Example 1 gives `AAABACA`, and Example 2 gives `AAAAAAA`
- [ ] n = 1 prints the one letter of the grid
- [ ] A 3000 × 3000 grid of only A finishes within a second
- [ ] I can say why a square with a larger letter can be dropped for good
- [ ] I can say why it is not enough to follow one single path

## 3. Interview script: understand the problem (≈4 min)

**Me:** I walk from the upper-left to the lower-right square, only right or down, and collect the letters. Do the first and the last square count?

**Interviewer:** Yes. The output of the example has seven letters for a 4 × 4 grid.

**Me:** Right: every path makes 3 moves to the right and 3 moves down, so it visits 7 squares. In general that's 2n − 1. So all strings have the same length. That makes the comparison easier, because no string is the beginning of another one.

**Interviewer:** Good. Why does that matter to you?

**Me:** With equal lengths, the first difference decides. Nothing that comes later can repair an earlier larger letter. Let me go through the example and mark the diagonals. After d moves I'm in a square with row + column = d.

```text
grid              number of moves to each square
A A C A           0 1 2 3
B A B C           1 2 3 4
A B D A           2 3 4 5
A A C A           3 4 5 6
```

**Me:** The first letter is A. After one move I'm on the A to the right or on the B below. I take the A. After two moves, I can be on C or on A. I take the A again. Now it gets interesting: the next two squares are both a B. I can't decide yet.

**Interviewer:** So what do you do?

**Me:** I keep both. From the upper B, I'd reach C or D. From the lower B, I'd reach D or A. So the lower one was the right one, but I only see that one move later. From the A there's only one way: C, then A. The string is AAABACA.

**Interviewer:** Is the path itself needed?

**Me:** That's my question too. The statement asks for the string only. Different paths can give the same string, and it doesn't matter which one I take.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| 1 ≤ n ≤ 3000 | There are up to 9 · 10^6 squares. A fixed amount of work per square is fine. A string per square is not. |
| Letters between A and Z | A letter fits in one byte. Comparing two letters is one step. |
| Moves only right or down | After d moves I'm on the diagonal row + column = d. All strings have 2n − 1 letters. |
| Time limit 1 s | Reading 9 · 10^6 letters must be fast. I read whole lines. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| The first and the last letter belong to the string | The answer starts with the letter of the upper-left square. |
| Only the string is printed, not the path | I don't have to store where I came from. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| The letters of a row are not separated by spaces | It is so in the example. I read a row as one line. |
| All letters are capital letters | The statement says A to Z, so `'Z'` is a safe start value for a minimum. |

### Edge cases I will keep in mind

- The smallest grid: n = 1. There is no move at all.
- n = 2: exactly two paths.
- All letters are equal: no square is ever dropped.
- The smaller letter leads into a bad region, and the choice is made much later: Example 1.
- Several squares are kept, and only one in the middle survives: Example 2.
- The largest grid: n = 3000.

## 4. Think out loud: from first idea to best solution

> "Trying all paths is right and hopeless. Two paths that meet in the same square continue in the same way, so I need only the best string for each square. That is the usual grid table. But here the value in a cell is a string with up to 5999 letters, and that's too much copying. Then I notice that I never need these strings. On one diagonal all strings have the same length, and only the ones that are equal to the smallest can still win. So one common string and a set of squares is enough."

If you have not seen a table with one value per square before, read [[cses-grid-paths-i|Grid Paths I]] first. In short: the value of a square is built from the values of the square above it and the square to its left, because every path comes from one of these two. That is called **grid dynamic programming**, or grid DP.

### Approach 1: Try every path (too slow)

#### What I say out loud

> "Let best(r, c) be the smallest string I can write from the square (r, c) to the end. I write the letter of this square first. Then I go right or down, and I take the smaller one of the two results. In the last row I can only go right, in the last column only down."

#### Intuition

Rows and columns are numbered from 0. This is the beginning of all calls for a 3 × 3 grid.

```mermaid title="The first calls for n = 3"
flowchart TD
    A["best(0,0): 19 calls in total"] -->|right| B["best(0,1)"]
    A -->|down| C["best(1,0)"]
    B -->|right| D["best(0,2): 3 calls"]
    B -->|down| E["best(1,1): 5 calls"]
    C -->|right| F["best(1,1): 5 calls, again"]
    C -->|down| G["best(2,0): 3 calls"]
```

Notice the two boxes `best(1,1)`. "Right, then down" and "down, then right" meet in the same square. From there the same work is done twice. In a large grid, almost every square is reached in very many ways.

#### Algorithm

1. If (r, c) is the last square, return its letter.
2. In the last row, return the letter plus `best(r, c + 1)`. In the last column, return the letter plus `best(r + 1, c)`.
3. Otherwise compute both strings, and return the letter plus the smaller one.
4. Print `best(0, 0)`.

#### Why it is correct

Every path from (r, c) goes on to the right or down, so all paths are covered. All of them start with the same letter. So the smaller whole string is the one with the smaller rest. The rests have the same length, so comparing them is well defined. Each move gets closer to the last square, so the recursion ends.

#### Dry run

Example 1. The table shows the results of the calls in the lower right 3 × 3 part of the grid, starting from the end. A row of the table is one result.

| Call | Letter | Right gives | Down gives | Returns |
|---|---|---|---|---|
| `best(3,3)` | A | | | `A` |
| `best(3,2)` | C | `A` | last row | `CA` |
| `best(3,1)` | A | `CA` | last row | `ACA` |
| `best(2,3)` | A | last column | `A` | `AA` |
| `best(2,2)` | D | `AA` | `CA` | `DAA` |
| `best(2,1)` | B | `DAA` | `ACA` | `BACA`, down is smaller |
| `best(1,3)` | C | last column | `AA` | `CAA` |
| `best(1,2)` | B | `CAA` | `DAA` | `BCAA`, right is smaller |
| `best(1,1)` | A | `BCAA` | `BACA` | `ABACA`, down is smaller |

The first call then adds the two letters A in front. In total there are 69 calls, and the program prints `AAABACA`.

#### Java code

```java title="Approach 1: try every path (only for small grids)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;

public class Main {
    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        int n = Integer.parseInt(in.readLine().trim());
        String[] grid = new String[n];
        for (int r = 0; r < n; r++) grid[r] = in.readLine().trim();
        System.out.println(best(grid, 0, 0));
    }

    /** The smallest string of all paths from (r, c) to the lower-right square. */
    static String best(String[] grid, int r, int c) {
        int n = grid.length;
        char letter = grid[r].charAt(c);
        if (r == n - 1 && c == n - 1) return "" + letter;
        if (r == n - 1) return letter + best(grid, r, c + 1);     // last row: only right
        if (c == n - 1) return letter + best(grid, r + 1, c);     // last column: only down
        String right = best(grid, r, c + 1), down = best(grid, r + 1, c);
        return letter + (right.compareTo(down) <= 0 ? right : down);
    }
}
```

#### Time complexity

**Exponential in n.** The number of paths is the number of ways to order n − 1 moves to the right and n − 1 moves down, C(2n − 2, n − 1). It grows almost by the factor 4 with each step of n. I counted the calls: 69 for n = 4, 184,755 for n = 10, and 40,116,599 for n = 14. Each call also builds a string of up to 2n − 1 letters. For n = 3000 this is out of reach.

#### Space complexity

**O(n²)** letters. The recursion is 2n − 1 calls deep, and the strings that wait in open calls have up to 2n − 1 letters each.

#### The bridge to the next approach

> "The square (1, 1) was solved twice, with the same result both times. There are only n² different squares. So I want one result per square. I could store the result of best(r, c). But I can also turn the direction round and ask: what's the smallest string from the start to this square? Then I can go through the rows from top to bottom while I read them."

### Approach 2: The smallest string for each square (too slow)

#### What I say out loud

> "For each square I store the smallest string of all paths from the start to it. A path comes from above or from the left. I take the smaller one of the two stored strings and append my letter. I need only the row above and the square to the left, so one row of strings is enough. The question is how long these strings are."

#### Intuition

This is the normal grid DP with a string as the value. The arrows in the next picture show which two squares are read.

```text
smallest strings, row by row

row 0     A        AA       AAC      AACA
row 1     AB       AAA      AAAB     AAABC
row 2     ABA     [AAAB]    AAABD    AAABCA
row 3    [ABAA]->  AAABA    AAABAC   AAABACA
```

The square (3, 1) reads the two marked strings: `AAAB` from above and `ABAA` from the left. `AAAB` is smaller, so the new string is `AAAB` + `A`. Notice that both strings have four letters. They end on the same diagonal, so they always have the same length.

#### Algorithm

1. Keep an array `smallest` with one string per column.
2. For each row and each column: take the smaller one of `smallest[c]` (still the row above) and `smallest[c - 1]` (already this row). On the border there is only one of them.
3. Append the letter and store the result in `smallest[c]`.
4. Print the last entry.

#### Why it is correct

**Claim:** the smallest string to a square begins with the smallest string to the square before it. Take the best path to (r, c), and say that it comes from above. If the string up to the square above were not the smallest one, I could replace it by a smaller string of the same length. The whole string would get smaller too. So only the two stored strings have to be compared.

It is important here that both beginnings have the same length and that the same letter is appended to both.

#### Dry run

Example 1, row 3, which is `AACA`. Before it, the array holds row 2: `ABA`, `AAAB`, `AAABD`, `AAABCA`.

| c | From above | From the left | Smaller one | Letter | `smallest[c]` |
|---|---|---|---|---|---|
| 0 | `ABA` | | `ABA` | A | `ABAA` |
| 1 | `AAAB` | `ABAA` | `AAAB` | A | `AAABA` |
| 2 | `AAABD` | `AAABA` | `AAABA` | C | `AAABAC` |
| 3 | `AAABCA` | `AAABAC` | `AAABAC` | A | `AAABACA` |

It prints `AAABACA`.

#### Java code

```java title="Approach 2: the smallest string for each square (only for small grids)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;

public class Main {
    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        int n = Integer.parseInt(in.readLine().trim());
        String[] smallest = new String[n];                  // smallest[c]: best string to (this row, c)
        for (int r = 0; r < n; r++) {
            String row = in.readLine().trim();
            for (int c = 0; c < n; c++) {
                String before;                              // the best string without this letter
                if (r == 0 && c == 0) before = "";
                else if (r == 0) before = smallest[c - 1];
                else if (c == 0) before = smallest[c];
                else before = smaller(smallest[c], smallest[c - 1]);
                smallest[c] = before + row.charAt(c);       // copies the whole string
            }
        }
        System.out.println(smallest[n - 1]);
    }

    static String smaller(String above, String left) {
        return above.compareTo(left) <= 0 ? above : left;
    }
}
```

#### Time complexity

**O(n³).** The string for (r, c) has r + c + 1 letters, and it is copied when the letter is appended. The sum over all squares is exactly n³. For n = 3000 this is 2.7 · 10^10 copied letters. Copying whole blocks of memory is fast, but at a rough 10^10 bytes per second this alone takes several seconds. The comparisons come on top, and they are slow when the strings begin alike, as in a grid of only A.

#### Space complexity

**O(n²)** with one row: n strings of up to 2n − 1 letters. For n = 3000 that is about 13.5 million letters, so about 13.5 MB if a letter takes one byte. That would be fine. If I kept the strings of all squares, it would be O(n³): 2.7 · 10^10 bytes, or 27 GB.

#### The bridge to the next approach

> "Most of these strings are useless. In row 1, `AB` was written, although `AA` with the same length was already known. Every path through `AB` has lost: whatever comes later, the second letter is larger. So on each diagonal, only squares whose string equals the smallest one matter. And if they all have the same string, I need to store it only once."

### Approach 3: Keep only the best squares of each diagonal

#### What I say out loud

> "I walk diagonal by diagonal. I keep a list of squares. All of them can be reached with the same string, the smallest one of that length. For the next diagonal I look at the squares to the right and below. I take the smallest letter I see there, append it to the answer, and keep only the squares with this letter."

#### Intuition

This works like breadth-first search, or [[a6-bfs|BFS]]: a search that handles all squares at distance 1, then all at distance 2, and so on. The difference is a filter after each round. Here is the whole search for Example 1. A dotted arrow leads to a square that is dropped.

```mermaid title="The squares that are kept for Example 1"
flowchart LR
    S["(0,0) A"] --> A1["(0,1) A"]
    S -.-> A2["(1,0) B: dropped"]
    A1 -.-> B1["(0,2) C: dropped"]
    A1 --> B2["(1,1) A"]
    B2 --> C1["(1,2) B"]
    B2 --> C2["(2,1) B"]
    C1 -.-> D1["(1,3) C: dropped"]
    C1 -.-> D2["(2,2) D: dropped"]
    C2 -.-> D2
    C2 --> D3["(3,1) A"]
    D3 --> E1["(3,2) C"]
    E1 --> F1["(3,3) A"]
```

Notice two things. On the third diagonal two squares are kept, because both are a B. The square (1, 2) turns out to be a dead end one move later: its neighbours are C and D, and the other B leads to an A. And the square (2, 2) has two arrows, but it must be put into the list only once.

#### Algorithm

1. Start with the list that contains only (0, 0). The answer is its letter.
2. Do 2n − 2 times: for each kept square, look at the square to the right and the square below, if they exist and were not seen before. Mark them as seen.
3. While looking, remember the smallest letter so far. A larger letter is skipped. A smaller letter empties the new list, because everything in it has lost. An equal letter is added.
4. Append the smallest letter to the answer. The new list becomes the current list.
5. Print the answer.

#### Why it is correct

**Invariant:** after d moves, `answer` is the smallest string of d + 1 letters that any path can write, and the list contains exactly the squares where a path with this string can end.

- **At the start** there is one square and one string.
- **Why a dropped square can never win:** its string differs from `answer` for the first time at some position, and it has the larger letter there. Later letters are appended behind this position. All full strings have the same length, so the first difference decides. The path stays behind for good. And a better path always exists, because from every kept square one can go on to the end.
- **Why all kept squares are equal:** they have the same string so far. What comes next depends only on the square, not on the way to it.
- **The next letter:** the smallest string with d + 2 letters must begin with the smallest string with d + 1 letters. So it comes from a kept square, and its last letter is the smallest letter next to the list.

#### Dry run

Example 1. "Reset" means that a smaller letter was found and the new list was emptied.

| Move | Kept before | Squares looked at, in this order | Smallest | Kept after | `answer` |
|---|---|---|---|---|---|
| 1 | (0,0) | (0,1) A: reset, add; (1,0) B: skip | A | (0,1) | `AA` |
| 2 | (0,1) | (0,2) C: reset, add; (1,1) A: reset, add | A | (1,1) | `AAA` |
| 3 | (1,1) | (1,2) B: reset, add; (2,1) B: add | B | (1,2), (2,1) | `AAAB` |
| 4 | (1,2), (2,1) | (1,3) C: reset, add; (2,2) D: skip; (2,2) seen; (3,1) A: reset, add | A | (3,1) | `AAABA` |
| 5 | (3,1) | (3,2) C: reset, add | C | (3,2) | `AAABAC` |
| 6 | (3,2) | (3,3) A: reset, add | A | (3,3) | `AAABACA` |

It prints `AAABACA`.

#### Java code

```java title="Approach 3: keep only the best squares of each diagonal"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;

public class Main {
    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        int n = Integer.parseInt(in.readLine().trim());
        String[] grid = new String[n];
        for (int r = 0; r < n; r++) grid[r] = in.readLine().trim();

        boolean[][] seen = new boolean[n][n];
        int[] kept = new int[n], next = new int[n];         // a square (r, c) is stored as r * n + c
        int keptCount = 1;                                  // at the start: only square 0 = (0, 0)
        StringBuilder answer = new StringBuilder(2 * n - 1).append(grid[0].charAt(0));

        for (int step = 1; step <= 2 * n - 2; step++) {
            char smallest = 'Z';
            int nextCount = 0;
            for (int i = 0; i < keptCount; i++) {
                int r = kept[i] / n, c = kept[i] % n;
                for (int k = 0; k < 2; k++) {
                    int nr = r + k, nc = c + 1 - k;         // k = 0: right, k = 1: down
                    if (nr == n || nc == n || seen[nr][nc]) continue;
                    seen[nr][nc] = true;
                    char letter = grid[nr].charAt(nc);
                    if (letter > smallest) continue;        // loses against a square found before
                    if (letter < smallest) {
                        smallest = letter;                  // all squares found before lose
                        nextCount = 0;
                    }
                    next[nextCount++] = nr * n + nc;
                }
            }
            answer.append(smallest);
            int[] swap = kept;
            kept = next;
            next = swap;
            keptCount = nextCount;
        }
        System.out.println(answer);
    }
}
```

#### Time complexity

**O(n²).** Because of `seen`, each square is added to a list at most once. For each square in a list, two neighbours are looked at. With n = 3000 that is at most 1.8 · 10^7 looks. Reading the input takes O(n²) as well.

#### Space complexity

**O(n²)** for the marks: 9 · 10^6 `boolean` values, about 9 MB in common JVMs. The two lists have at most n places each. The grid itself is the input, again about 9 MB if a letter takes one byte.

#### The bridge to the next approach

> "This is fast enough. What's still too much? The marks cover the whole grid, but a square can only be found twice within one round. And a list of squares stores the row and the column, although on one diagonal the column alone is enough: row = d − column. So one yes-or-no value per column can replace the lists and the marks. A square that's found twice then sets the same value twice, which does no harm."

### Approach 4: One yes-or-no value per column (recommended)

#### What I say out loud

> "I keep a boolean array `on`. `on[c]` says that the square in column c of the current diagonal is still in the race. When I go to the next diagonal, the square in column c can be reached from above, which has the same column c, or from the left, which is column c − 1. So the new `on[c]` is `on[c]` or `on[c - 1]`. I go from right to left, because then `on[c - 1]` is still the old value."

#### Intuition

Here are the columns for the moves 2 to 4 of Example 1. "Reached" is the array after the first step, "kept" after the filter.

```text
column              0  1  2  3

d = 2   kept        .  X  .         answer AAA

d = 3   reached     .  X  X  .      column 1 from above,
        letters     A  B  B  A      column 2 from the left
        kept        .  X  X  .      smallest reached letter: B

d = 4   reached        X  X  X      column 0 has left the grid
        letters        A  D  C
        kept           X  .  .      smallest reached letter: A
```

Notice the two letters A in the row for d = 3. They belong to squares that cannot be reached with the best string, so they must not take part in the search for the smallest letter. That's why the code asks `on[c]` first.

From d = n on, the diagonal gets shorter. It then starts at column d − n + 1, because row n does not exist.

#### Algorithm

1. Set `on[0] = true`. The answer is the first letter.
2. For each diagonal d from 1 to 2n − 2, find its first and last column: `from = max(0, d - n + 1)` and `to = min(d, n - 1)`.
3. Go through the columns from `to` down to `from`. Set `on[c]` if `on[c - 1]` is set. If `on[c]` is set now, include its letter in the search for the smallest.
4. Go through the columns again and clear `on[c]` where the letter is not the smallest one.
5. Append the smallest letter. At the end, print the answer.

#### Why it is correct

The invariant is the one of Approach 3, with the list written as an array: before the round for d, `on[c]` is true exactly for the kept squares of diagonal d − 1.

- **The step:** the square (d − c, c) has the neighbours (d − c − 1, c) above and (d − c, c − 1) to the left. Both are on diagonal d − 1, in the columns c and c − 1.
- **The direction of the loop:** from right to left, `on[c - 1]` has not been changed in this round. From left to right, a value would travel through the whole diagonal in one round.
- **New columns:** for d < n the column d is new. Its entry was never set, so it is false, and only the left neighbour counts.
- **Old columns:** a column to the left of `from` may keep an old value. It is read once more, by the column `from`, in the next round. At that time it is the left neighbour, on diagonal d − 1, so the value is right. After that it is never read again.

**The 25-second version to say to the interviewer:**

> "All strings have the same length, so the first difference decides. After d moves I'm on one diagonal. I keep the squares that can be reached with the smallest string so far. The next letter is the smallest letter next to these squares, and only squares with this letter stay. A dropped square has a larger letter at some position and can never catch up. Each square is visited a fixed number of times, so it's O(n²)."

#### Dry run

Example 1. The columns `from` to `to` are shown, `X` for true and `.` for false.

| d | Columns | Reached | Letters there | Smallest | Kept | `answer` |
|---|---|---|---|---|---|---|
| 1 | 0 to 1 | `X X` | B, A | A | `. X` | `AA` |
| 2 | 0 to 2 | `. X X` | A, A, C | A | `. X .` | `AAA` |
| 3 | 0 to 3 | `. X X .` | A, B, B, A | B | `. X X .` | `AAAB` |
| 4 | 1 to 3 | `X X X` | A, D, C | A | `X . .` | `AAABA` |
| 5 | 2 to 3 | `X .` | C, A | C | `X .` | `AAABAC` |
| 6 | 3 to 3 | `X` | A | A | `X` | `AAABACA` |

Look at d = 5. The A in column 3 is the square (2, 3). It would be smaller than the C, but no kept square leads to it. It prints `AAABACA`.

#### Java code

```java title="Approach 4: one yes-or-no value per column (recommended)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;

public class Main {
    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        int n = Integer.parseInt(in.readLine().trim());
        String[] grid = new String[n];
        for (int r = 0; r < n; r++) grid[r] = in.readLine().trim();

        boolean[] on = new boolean[n];                      // on[c]: the square in column c is kept
        on[0] = true;
        StringBuilder answer = new StringBuilder(2 * n - 1).append(grid[0].charAt(0));
        for (int d = 1; d <= 2 * n - 2; d++) {              // d = r + c, the number of the diagonal
            int from = Math.max(0, d - n + 1), to = Math.min(d, n - 1);
            char smallest = 'Z';
            for (int c = to; c >= from; c--) {              // downwards: on[c - 1] is still the old value
                if (c > 0 && on[c - 1]) on[c] = true;       // from the left; on[c] itself: from above
                if (on[c]) smallest = (char) Math.min(smallest, grid[d - c].charAt(c));
            }
            for (int c = from; c <= to; c++) {
                if (grid[d - c].charAt(c) != smallest) on[c] = false;
            }
            answer.append(smallest);
        }
        System.out.println(answer);
    }
}
```

#### Time complexity

**O(n²).** The diagonals 1 to 2n − 2 together contain all squares except the first. Each square is visited twice, once in each inner loop. For n = 3000 that is about 1.8 · 10^7 steps. At a rough 10^8 simple steps per second, this is well below one second. The amount of work does not depend on the letters.

#### Space complexity

**O(n)** besides the grid: 3000 `boolean` values and the answer with 5999 letters. The grid is the input and needs O(n²). It has to be stored, because the input comes row by row and the program works diagonal by diagonal.

## 5. Comparison table

n = the size of the grid. No approach depends on chance. The space for the input grid is not counted.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Try every path | exponential in n, almost 4^n | exponential in n, almost 4^n | O(n²) letters in open calls |
| 2. The smallest string for each square | O(n³) | O(n³) | O(n²) letters |
| 3. Best squares of each diagonal | O(n²) | O(n²) | O(n²) marks |
| 4. One value per column | O(n²) | O(n²) | O(n) |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Try every path | Follows the statement word by word | Hopeless from about n = 15 | As a reference for tests |
| 2. The smallest string for each square | The usual grid DP; gives the best string for every square; reads the grid row by row | Copies n³ letters | For n up to a few hundred |
| 3. Best squares of each diagonal | Easy to explain as BFS with a filter; touches only squares that are still in the race | Marks for the whole grid; two lists | If many letters differ, or if you think in terms of BFS |
| 4. One value per column | Short; hardly any memory | The loop direction and the column limits need care | The answer in an interview |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 4. Say Approach 2 in two sentences first, together with the number 2.7 · 10^10. This number is the reason for the better idea, and it shows that you check a solution against the limits.

**Is it optimal?** The time is. In the worst case a correct program must look at essentially every square. In a grid of only A, for example, turning a late square into something else can change the answer. So O(n²) cannot be improved in general.

**When another one is better in practice:** Approach 3, if you find the diagonal formula hard to write under pressure. It has the same speed, and 9 MB more do not matter with a limit of 512 MB. Approach 2 is the right one if somebody wants the smallest string for every square of a small grid.

**Where to stop:** after Approach 4. Do not try to stop storing the grid. Spend the time on the tests with n = 1 and with equal letters.

## 7. Interview script: code it and test it

### What I say while coding

> "I read whole lines. There are nine million letters, and reading them one token at a time with a `Scanner` would cost a lot of time."

> "`on[c]` belongs to the square in column c of the current diagonal. The row is d minus c. I write this down as a comment, because the whole program depends on it."

> "The diagonal has the columns `from` to `to`. For c = d − n + 1 the row is n − 1, the last one. For c = d the row is 0."

> "`smallest` starts with 'Z'. No letter is larger. And at least one square is always reached, because from a square on an earlier diagonal there is always a move."

> "The first inner loop runs from right to left. So `on[c - 1]` is still the value of the old diagonal."

> "I need the second loop, because I know the smallest letter only after I've seen all reached squares."

> "The answer goes into a `StringBuilder`, one letter per diagonal."

### Testing out loud

**A normal case, Example 1:** the table above. The dead end in column 2 is dropped on diagonal 4. It prints `AAABACA`. Correct.

**The smallest grid, n = 1 with the letter A:** the loop would run from 1 to 0, so it does not run. The answer has only the first letter. It prints `A`. Correct.

**n = 2 with the rows `AC` and `BA`:** d = 1: both columns are reached, with the letters B and C. The smallest is B, so column 0 stays. d = 2: the columns go from 1 to 1. Column 1 is reached from column 0. The letter is A. It prints `ABA`. Correct.

**All letters equal, 3 × 3 with only A:** every reached square stays. d = 1: `X X`. d = 2: `X X X`. d = 3: the columns 1 to 2, `X X`. d = 4: `X`. It prints `AAAAA`, five letters. Correct.

**Example 2, one square in the middle survives:** d = 1: both letters are A, `X X`. d = 2: all three columns are reached. The letters are B, B and A, so only column 2 stays, `. . X`. d = 3: the columns 2 and 3 are reached, both with an A: `. . X X`. The two letters in the columns 0 and 1 don't matter. d = 4: the columns 1 to 3 have the letters A, A, B. Column 1 isn't reached, column 2 stays. d = 5: the columns 2 and 3 are reached, both A. d = 6: A. It prints `AAAAAAA`. Correct.

**The largest grid, n = 3000 with only A:** nothing is ever dropped, so the array is full all the time. The program does the same two loops as for any other grid. It prints 5999 times the letter A. My tests contain this grid.

**Official tests:** Approaches 2, 3 and 4 pass all 4 CSES tests stored with this site. The largest of these has n = 50. Approach 1 passes the three with n ≤ 10.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 4 min | Equal lengths, first difference decides, n up to 3000 |
| By hand | 4 min | Example 1 along the diagonals, two squares kept |
| Slow solutions | 6 min | All paths, one string per square, the number n³ |
| Key idea | 7 min | Why dropped squares never win; one common string |
| Code | 9 min | One value per column, limits of the diagonal |
| Test | 6 min | n = 1, n = 2, only A, Example 2 |
| Challenges and follow-ups | 9 min | Greedy, order of the loop, printing the path |

**Where the time should go:** into the sentence "a path with a larger letter at the first difference can never catch up". The whole solution follows from it.

**If you get stuck:**

1. Write the strings of all squares for Example 1 into a grid, and cross out those that have already lost. Look at what is left on each diagonal.
2. If the diagonal formulas confuse you, take the list of squares from Approach 3. It works with rows and columns only.
3. If the result is too small, check whether you use letters of squares that cannot be reached.

## 9. Interviewer challenges

### About the idea

#### Why not follow the smaller letter at each step, with one single path?

**What they are testing:** whether you see the difference between a local choice and the best whole path.

**How to reason:** what do you do if both neighbours have the same letter?

**What I say:** "If the two letters differ, taking the smaller one is right. The problem is a tie. With one path I have to guess. In Example 1, a program that goes right on a tie prints AAABCAA instead of AAABACA. Going down on a tie works there by luck. In Example 2 both rules fail: going right gives AAAABAA, going down gives AABAAAA, and the right answer is AAAAAAA. So I keep all tied squares, and let the later letters decide."

**Nuance:** the solution is still greedy with respect to the letters: the next letter of the answer is always the smallest possible one. It only refuses to guess the square. The lesson [[a10-local-vs-global|local and global choices]] explains this difference.

#### Couldn't a square that you drop become useful again, if the rest of the grid is much better there?

**What they are testing:** the central argument of the proof.

**How to reason:** at which position do the two strings differ for the first time? Can a later letter change that?

**What I say:** "No. A dropped square has a string that is larger than the best one of the same length. So there's a first position with a larger letter. The rest is appended behind it, and even a rest of only A comes too late. The kept squares can all reach the end, so there's always a full string that is better."

**Nuance:** this is special to the dictionary order. For the smallest sum of numbers, a bad beginning can be repaired by a good rest, as in [[nc-minimum-path-sum|Minimum Path Sum]]. There every square needs its own value.

### About the numbers and the code

#### How bad is the version with one string per square really?

**What they are testing:** whether you can estimate time and memory instead of saying "too slow".

**How to reason:** how long is the string for a square, and how many squares are there?

**What I say:** "The average length is n, since r + c + 1 is on average n. So with n² squares I copy n³ letters, and for n = 3000 that's 27 billion. If I keep all of them at once, that's also 27 GB. With only one row of strings the memory falls to about 13.5 MB, so memory is not the problem any more. The copying remains, and it is too slow for one second."

**Nuance:** one could share the common beginnings and store only a link to the previous square. Then comparing two strings gets hard, because one has to walk back. The better way out is not to compare strings at all.

#### What happens if the first inner loop runs from left to right?

**What they are testing:** whether you understand updating an array in place.

**How to reason:** which diagonal does `on[c - 1]` belong to when you read it?

**What I say:** "Then `on[c - 1]` was already changed in this round. A true value moves one column further with each step of the loop, so one kept square seems to reach everything to its right. I tried it: Example 1 gives AAAACAA, a string that no path can write."

**Nuance:** it is the same trap as in the one-row version of the knapsack table in [[cses-book-shop|Book Shop]]. A second array for the new diagonal avoids it, for 3000 more bytes.

## 10. Follow-up questions the interviewer might ask

**"Print the path too, not only the string."**
Store the kept squares of all diagonals, for example as one bit per square, and walk back from the end. From a square go to any kept neighbour above or to the left. One of them must have been kept, because the square was reached from it. O(n²) time, and O(n²) bits, about 1.1 MB for n = 3000. Don't walk forward: a kept square can be a dead end, as (1, 2) in Example 1.

**"Find the largest string instead."**
Take the largest letter on each diagonal instead of the smallest. The proof is the same, with "smaller" and "larger" exchanged. O(n²) time, O(n) space.

**"Find the smallest string for every square, without storing all strings."**
Give each square a rank among the squares of its diagonal: the place of its string in sorted order, with equal ranks for equal strings. The rank follows from the smaller rank of the two squares before it and the own letter. So one sorts pairs of small numbers instead of strings. With counting sort that is O(n² + 26n) time and O(n²) space for the links back to the previous square.

**"How many different paths give the smallest string?"**
Keep a number instead of a yes-or-no value: for each kept square the number of paths with the best string. Add the two numbers of the squares before it, and set the number to 0 for a dropped square. O(n²) time, O(n) space. The number gets huge, so it would be printed with a modulus.

**"Some squares are blocked."**
Then a kept square may have no way to the end, and the proof breaks: a path into a dead end could look best. So first go backwards from the last square and mark every square from which the end can be reached. After that, run the same program and treat all unmarked squares as if they didn't exist. O(n²) time and O(n²) marks. If the first square is not marked, there is no path at all.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Following one path and guessing on ties.** Example 1 gives `AAABCAA` with "right on a tie", and Example 2 fails with both rules (verified).
- **Taking the smallest letter of the whole diagonal.** Only squares next to a kept square count. Without the filter, all squares stay in the race and Example 1 gives `AAAAAAA` (verified).
- **Storing a string per square without computing n³.** It passes all small tests. For n = 3000 it copies 27 billion letters.
- **Putting the same square into the list twice.** In Approach 3 without `seen`, a square that is reached from two sides is stored twice, and the copies add up from diagonal to diagonal like the number of paths.

### Implementation mistakes

> [!MISTAKE] Updating the array from left to right
> `on[c] = on[c] || on[c - 1]` with growing c uses values of the new diagonal. For Example 1 the program prints `AAAACAA` instead of `AAABACA` (verified). Go from right to left.

- **Forgetting `seen`.** Example 1 still gives the right answer. A 4 × 4 grid of only A stops with an `ArrayIndexOutOfBoundsException`, because the list has only n places (verified). With a list that can grow, the number of entries would explode instead.
- **Starting every diagonal at column 0.** From d = n on, the row d − c does not exist for small c. The program stops with an exception for Example 1 (verified).
- **One diagonal too few.** There are 2n − 1 diagonals, numbered from 0 to 2n − 2. With `d < 2 * n - 2` the last letter is missing: `AAABAC` (verified).
- **Not emptying the new list when a smaller letter is found.** Then squares with different letters are mixed, and Example 1 gives `AAAACAA` (verified).

## 12. Pattern recognition

**The pattern:** a search in layers with a filter. All partial solutions of the same length are compared at once, and only the ones that are tied for the best stay. It is grid DP in which the value "best string" is the same for all squares that matter, so it is stored only once.

**Signals in the problem statement:**

- "Lexicographically minimal" together with a fixed length of the result.
- Moves only right or down: the number of moves gives the diagonal.
- A value per state that would be long, such as a string or a list, with a limit that allows only O(1) per state.

**Related problems in this list:**

- [[cses-grid-paths-i|Grid Paths I]]: the same moves, with one number per square instead of a string.
- [[nc-minimum-path-sum|Minimum Path Sum]]: the best sum instead of the best string. There a bad beginning can still win.
- [[cses-labyrinth|Labyrinth]]: the search in layers without a filter.
- [[cses-string-reorder|String Reorder]]: building the smallest string letter by letter.

**Takeaway:** when the first difference decides, everything that is behind can be thrown away, and everything that is tied must be kept.

## 13. 60-second revision card

**Key insight:** after d moves, only the squares that can be reached with the smallest string so far can still win. They share one string.

**Invariant:** `on[c]` is true exactly for the squares of the current diagonal where a path with the string `answer` can end.

**Complexity:** O(n²) time, O(n) space besides the grid.

**Code skeleton:**

```java title="Minimal Grid Path with one value per column"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;

public class Main {
    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        int n = Integer.parseInt(in.readLine().trim());
        String[] grid = new String[n];
        for (int r = 0; r < n; r++) grid[r] = in.readLine().trim();
        boolean[] on = new boolean[n];
        on[0] = true;
        StringBuilder answer = new StringBuilder().append(grid[0].charAt(0));
        for (int d = 1; d <= 2 * n - 2; d++) {
            int from = Math.max(0, d - n + 1), to = Math.min(d, n - 1);
            char smallest = 'Z';
            for (int c = to; c >= from; c--) {
                on[c] |= c > 0 && on[c - 1];
                if (on[c] && grid[d - c].charAt(c) < smallest) smallest = grid[d - c].charAt(c);
            }
            for (int c = from; c <= to; c++) on[c] &= grid[d - c].charAt(c) == smallest;
            answer.append(smallest);
        }
        System.out.println(answer);
    }
}
```

**Main traps:**

- Keep all tied squares, not one path.
- Only letters of reached squares count.
- Update from right to left.
- The diagonal starts at column max(0, d − n + 1).
- One string per square costs n³ copied letters.

**What to say in one breath:** "All paths have 2n − 1 letters, so the first difference decides. I go diagonal by diagonal and keep the squares that can be reached with the smallest string so far. The next letter is the smallest letter to the right of them or below them, and only squares with this letter stay. That's two visits per square, 18 million steps for n = 3000, and one boolean per column."
