---
problemId: nc-word-search
title: Word Search
source: neetcode
sourceUrl: https://leetcode.com/problems/word-search/
difficulty: medium
patterns: [backtracking, dfs, pruning]
relatedLessons: [a9-grid-search, a9-pruning, a1-recursion, a2-matrix, a8-dfs]
companies: []
timeToSolve: 25
---

## 1. Problem restatement

You get a grid of letters and a word. Decide whether the word can be read in the grid. The first letter may be in any cell. Each following letter must be in a cell directly above, below, left or right of the one before. No cell may be used twice for the same word.

**Example 1**

- Input: `board = [["A","B","C","E"], ["S","F","C","S"], ["A","D","E","E"]]`, `word = "ABCCED"`
- Output: `true`
- Why: start at the A in the top left corner, go right to B and C, down to the second C, down to E, and left to D.

**Example 2**

- Input: the same board, `word = "SEE"`
- Output: `true`
- Why: the S at the right edge, the E below it, and the E to the left of that.

**Example 3**

- Input: the same board, `word = "ABCB"`
- Output: `false`
- Why: after A, B, C there is no second B next to the C. Going back to the first B would use that cell twice.

**What the problem statement guarantees**

- The grid has m rows and n columns, with 1 ≤ m, n ≤ 6.
- The word has between 1 and 15 letters.
- The board and the word contain only lowercase and uppercase English letters.

The statement adds a question: can you make the solution faster for a larger board?

## 2. Practice first: try it before reading on

If you have not solved this problem yet, stop here and try it. Everything below this section stays hidden until you ask for it.

**How to practise**

1. Set a timer for 25 minutes and talk out loud.
2. Draw a 3 × 3 grid with the rows `AAB`, `CAA`, `BCA`, and look for `AACA` with a pencil. Mark the cells you use.
3. Watch what you do with a mark when you have to go back.
4. Write the code. Test it with a word of one letter, too.

> [!HINT] Hint 1: a small nudge
> Suppose you stand on a cell that fits the first letter. What exactly is the question that is left? It has the same form as the question you started with.

> [!HINT] Hint 2: the kind of tool you need
> Write a method that answers: "Can the word from letter i on be read, starting at this cell?" It checks the cell and asks the same question for the four neighbours. It also has to know which cells are already in use.

> [!HINT] Hint 3: almost the whole plan
> While a cell is part of the current path, overwrite it with a character that is not a letter. Then the check for the letter rejects it by itself. When you leave the cell, write the letter back, so that other paths can use it. Start this search from every cell.

**Check yourself before revealing the walkthrough**

- [ ] My code finds `AACA` in the 3 × 3 grid
- [ ] It says `false` for `ABA` in the grid `AB`
- [ ] It says `true` for the word `A` in a grid with the one cell `A`
- [ ] The board looks the same after the call as before
- [ ] I have an idea what input makes my code slow

## 3. Interview script: understand the problem (≈2 min)

**Me:** I look for a path in the grid whose letters spell the word. A step goes up, down, left or right. No diagonal steps?

**Interviewer:** No diagonal steps.

**Me:** May the path change its direction? In a printed puzzle, the words are in a straight line.

**Interviewer:** It may turn after every letter.

**Me:** And a cell can be used once per path. So for `ABA` I need two different As?

**Interviewer:** Yes.

**Me:** Are uppercase and lowercase letters different?

**Interviewer:** Yes, `a` and `A` are different characters.

**Me:** May I change the board while I search, if I put everything back?

**Interviewer:** If it's back at the end, that's fine.

**Me:** Good. Let me try a small one by hand. I look for `AACA`:

> `A A B`
>
> `C A A`
>
> `B C A`

**Me:** I start in the top left corner. The next A is to the right. Then I need a C, but its neighbours are B, A, and the cell I came from. Dead end. So I go back and start at the A in the middle of the top row instead. A below it, C below that, A to the right of it. `true`.

**Interviewer:** What did you do with the cells of the first attempt?

**Me:** I released them. The second path starts on a cell that the first one had used. If I had left it marked, I would have missed the answer.

### Given constraints

| Constraint | How it shapes the solution |
|---|---|
| m, n ≤ 6 | At most 36 cells, so at most 36 starting points. |
| Word length ≤ 15 | A path has at most 15 cells. The recursion is at most 15 calls deep. |
| Letters only | A character such as `#` never occurs, so I can use it as a mark. |
| Follow-up: larger boards | Trying to end hopeless searches early is part of the task. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| The path may turn at every letter | After each letter, all four directions are open again. |
| Uppercase and lowercase are different | I compare characters as they are. |
| The board may be changed during the search | I need no second grid for the marks. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| Nobody else reads the board while I search | Marking in place would disturb another thread. If that can happen, I use a separate array of marks. |

### Edge cases I will keep in mind

- A word of one letter: `A` in the grid `A`, and `B` in the same grid.
- The word needs a cell twice: `ABA` in `AB`.
- The word is longer than the number of cells: `AAAA` in `AAA`.
- Two letters touch only at a corner: `AD` in the grid `AB`, `CD`.
- Different case: `ab` in `AB`.
- A grid with one row or one column.
- Many equal letters: a 6 × 6 board of As with the word of 14 As and one B.

## 4. Think out loud: from first idea to best solution

> "I start with the most literal version: walk every path of the right length and compare. Then I compare each letter on the way, which ends most paths at once. Then I look at the marks: a copied set for each path is a waste, one mark in the grid is enough if I remove it again. For the follow-up, I look at the letters before I search at all."

### Approach 1: Walk every path, then compare (too slow for long words)

#### What I say out loud

> "The word has L letters. So I walk along every path with L cells, collect the letters, and compare at the end. From each cell there are four directions at first, and then three, because the cell I came from is taken. That grows with 3 to the power of L. It's correct, and I'd only run it on tiny inputs."

#### Intuition

A path can be described by its start and its steps. The set `onPath` holds the cells that the path has used, so that no cell is taken twice. Each cell gets one number, `r · n + c`:

```text
A A B        0 1 2
C A A        3 4 5
B C A        6 7 8
```

The method gives every longer path its own copy of the set. Then nothing has to be cleaned up when it goes back.

Going as deep as possible along one path before trying the next one is called **[[a8-dfs|depth-first search]]**.

#### Algorithm

1. For each cell: walk from there with an empty text and an empty set.
2. If the cell is outside the grid or in the set, stop.
3. Add its letter to the text. If the text is as long as the word, return whether they are equal.
4. Otherwise copy the set, add the cell, and walk on to the four neighbours.

#### Why it is correct

Every allowed path with L cells is built, and it is compared with the word. So the answer is `true` exactly if one of them spells the word.

#### Dry run

`AACA` in the grid above. These are the complete paths, in the order in which the method builds them:

| No. | Cells | Letters | Equal? |
|---|---|---|---|
| 1 | 0, 3, 6, 7 | ACBC | no |
| 2 | 0, 3, 4, 1 | ACAA | no |
| 3 | 0, 3, 4, 7 | ACAC | no |
| 4 | 0, 3, 4, 5 | ACAA | no |
| 5 | 0, 1, 4, 7 | AAAC | no |
| 6 | 0, 1, 4, 3 | AAAC | no |
| 7 | 0, 1, 4, 5 | AAAA | no |
| 8 | 0, 1, 2, 5 | AABA | no |
| 9 | 1, 4, 7, 6 | AACB | no |
| 10 | 1, 4, 7, 8 | AACA | yes, return `true` |

38 calls. Look at the first four paths. They all begin with A, C. The word begins with A, A. So they were lost after the second letter.

#### Java code

```java title="Approach 1: walk every path, then compare (only for small boards)"
import java.util.HashSet;
import java.util.Set;

class Solution {
    private static final int[][] STEPS = {{-1, 0}, {1, 0}, {0, -1}, {0, 1}};   // up, down, left, right

    public boolean exist(char[][] board, String word) {
        for (int r = 0; r < board.length; r++) {
            for (int c = 0; c < board[0].length; c++) {
                if (walk(board, r, c, "", new HashSet<>(), word)) {
                    return true;
                }
            }
        }
        return false;
    }

    /** Extends the path to (r, c). Compares with the word only when the path is long enough. */
    private static boolean walk(char[][] board, int r, int c, String letters, Set<Integer> onPath, String word) {
        if (r < 0 || r == board.length || c < 0 || c == board[0].length) {
            return false;
        }
        int cell = r * board[0].length + c;      // one number per cell
        if (onPath.contains(cell)) {
            return false;
        }
        String longer = letters + board[r][c];
        if (longer.length() == word.length()) {
            return longer.equals(word);
        }
        Set<Integer> copy = new HashSet<>(onPath);
        copy.add(cell);
        for (int[] step : STEPS) {
            if (walk(board, r + step[0], c + step[1], longer, copy, word)) {
                return true;
            }
        }
        return false;
    }
}
```

#### Time complexity

There are at most m · n · 4 · 3^(L−2) paths with L cells, for L ≥ 2. Each step copies a set and a text with up to L entries. So the time is **O(m · n · 3^L · L)**, with hash operations taken as constant on average. The letters on the board make no difference: for a 6 × 6 grid and 15 letters, there are 4,120,732 paths with 15 cells or fewer, for every word that is not found.

#### Space complexity

**O(L²)**: up to L calls wait at the same time, and each holds its own set and text with up to L entries.

#### The bridge to the next approach

> "The first four paths were wrong at the second letter, and I went on anyway. The word tells me which letter must come next. So I don't collect letters. I compare each cell with the letter that is needed there, and stop at the first difference."

### Approach 2: Compare each letter on the way

#### What I say out loud

> "My method gets a cell and a position i in the word. It answers: can the word from letter i on be read, starting here? If the cell doesn't hold letter i, the answer is no at once. If it was the last letter, the answer is yes. Otherwise one of the four neighbours must be able to continue with i + 1."

#### Intuition

The question for the rest of the word has the same form as the whole question. That is **[[a1-recursion|recursion]]**. A path now goes on only as long as it spells the beginning of the word. On most boards, this ends almost all paths after one or two letters.

The search for `AACA`. Boxes at the ends say why a path stopped.

```mermaid title="Search tree for AACA. The label shows cell and letter position"
flowchart TD
    S["start"] --> A["(0,0) A, i = 0"]
    A -->|"down"| A1["(1,0) is C, needs A"]
    A -->|"right"| B["(0,1) A, i = 1"]
    B -->|"down"| B1["(1,1) is A, needs C"]
    B -->|"right"| B2["(0,2) is B, needs C"]
    S --> C["(0,1) A, i = 0"]
    C -->|"down"| D["(1,1) A, i = 1"]
    D -->|"down"| E["(2,1) C, i = 2"]
    E -->|"left"| E1["(2,0) is B, needs A"]
    E -->|"right"| F["(2,2) A, i = 3: true"]
```

Steps out of the grid and steps back are left out of the picture. Notice that cell (0, 1) appears twice: first as the second letter, later as the first one.

#### Algorithm

1. For each cell: `search(r, c, 0, empty set)`.
2. Outside the grid: `false`. Wrong letter, or cell in the set: `false`.
3. Last letter: `true`.
4. Copy the set, add the cell, and search from the four neighbours with i + 1.

#### Why it is correct

- **`true` means a real path:** every cell on it had the right letter, was next to the one before, and was not in the set.
- **No path is missed:** a path that spells the word passes every check. Each of its steps is among the four that are tried.

#### Dry run

`AACA`, directions in the order up, down, left, right.

| Call | Cell | i | Needs | Result |
|---|---|---|---|---|
| 1 | (0, 0) | 0 | A | fits, set = {0} |
| 2 | (−1, 0) | 1 | A | outside |
| 3 | (1, 0) | 1 | A | C: wrong letter |
| 4 | (0, −1) | 1 | A | outside |
| 5 | (0, 1) | 1 | A | fits, set = {0, 1} |
| 6 | (−1, 1) | 2 | C | outside |
| 7 | (1, 1) | 2 | C | A: wrong letter |
| 8 | (0, 0) | 2 | C | A: wrong letter |
| 9 | (0, 2) | 2 | C | B: wrong letter. Both waiting calls return `false` |
| 10 | (0, 1) | 0 | A | new start, fits, set = {1} |
| 11 | (−1, 1) | 1 | A | outside |
| 12 | (1, 1) | 1 | A | fits, set = {1, 4} |
| 13 | (0, 1) | 2 | C | A: wrong letter |
| 14 | (2, 1) | 2 | C | fits, set = {1, 4, 7} |
| 15 | (1, 1) | 3 | A | right letter, but 4 is in the set |
| 16 | (3, 1) | 3 | A | outside |
| 17 | (2, 0) | 3 | A | B: wrong letter |
| 18 | (2, 2) | 3 | A | fits, last letter: `true` |

18 calls instead of 38. Call 15 shows what the set is for: the A in the middle has the right letter, but the path has used it.

#### Java code

```java title="Approach 2: compare each letter, with a copied set"
import java.util.HashSet;
import java.util.Set;

class Solution {
    private static final int[][] STEPS = {{-1, 0}, {1, 0}, {0, -1}, {0, 1}};   // up, down, left, right

    public boolean exist(char[][] board, String word) {
        for (int r = 0; r < board.length; r++) {
            for (int c = 0; c < board[0].length; c++) {
                if (search(board, r, c, word, 0, new HashSet<>())) {
                    return true;
                }
            }
        }
        return false;
    }

    /** Can word[i], word[i + 1], … be read from (r, c) on, without the cells in onPath? */
    private static boolean search(char[][] board, int r, int c, String word, int i, Set<Integer> onPath) {
        if (r < 0 || r == board.length || c < 0 || c == board[0].length) {
            return false;
        }
        int cell = r * board[0].length + c;
        if (board[r][c] != word.charAt(i) || onPath.contains(cell)) {
            return false;
        }
        if (i == word.length() - 1) {
            return true;
        }
        Set<Integer> copy = new HashSet<>(onPath);   // the next cells get their own set
        copy.add(cell);
        for (int[] step : STEPS) {
            if (search(board, r + step[0], c + step[1], word, i + 1, copy)) {
                return true;
            }
        }
        return false;
    }
}
```

#### Time complexity

**O(m · n · 3^L · L)** in the worst case, assuming that hash operations are constant on average. The bound is the same as before, because on a board of equal letters the comparison ends nothing early. On ordinary boards, the work is close to one look at each cell.

#### Space complexity

**O(L²)**: up to L waiting calls, each with its own set.

#### The bridge to the next approach

> "Each step copies a set with up to 14 entries, to add one more. But the sets of the waiting calls are almost the same. At any time there is only one current path. So one set of marks is enough. I add the cell when I step on it, and I remove it when I step back. And if the mark is a character that is not a letter, I can put it into the board itself. Then the comparison of letters checks both things at once."

### Approach 3: Mark in the board, and restore (recommended)

#### What I say out loud

> "When I step on a cell, I overwrite it with a hash sign. Then no path can use it again, because a hash sign is never the letter I need. I try the four neighbours. Before I return, I write the letter back. So at any moment, the marks in the board are exactly the cells of the current path."

#### Intuition

This is **[[a9-grid-search|backtracking on a grid]]**: choose a cell, go on, undo the choice. Here is the board at the important moments of the search for `AACA`:

```text
start at (0,0)    second A        no C next to it     back at the start
                                  restore (0,1)       restore (0,0)

# A B             # # B           # A B               A A B
C A A             C A A           C A A               C A A
B C A             B C A           B C A               B C A

start at (0,1)    second A        C                   (2,2) is an A: true

A # B             A # B           A # B
C A A             C # A           C # A
B C A             B C A           B # A
```

Look at the last board of the first row. It is the original board again. Only because of that can the second attempt start at (0, 1).

#### Algorithm

1. For each cell: `search(r, c, 0)`. Return `true` at the first success.
2. Outside the grid, or not letter i: `false`.
3. Last letter: `true`.
4. Write `#` into the cell. Search from up, down, left and right with i + 1, and stop at the first success.
5. Write letter i back. Return the result.

#### Why it is correct

**Invariant:** when `search` is called, the cells with `#` are exactly the cells of the current path. When it returns, the board is as it was at the call.

- A cell with `#` is rejected by the letter check, because the word contains only letters. So no cell is used twice.
- Writing the letter back is exact: the cell held `word.charAt(i)`, otherwise the method would have returned earlier.
- All cells and all four directions are tried. So a path that exists is found.

**The 20-second version to say to the interviewer:**

> "From every cell I follow the word letter by letter. A cell on the current path holds a hash sign, so it can't match again. If a direction fails, the letters are written back, and the next direction starts with a clean board. Every possible path is tried this way, and a path that returns true has matched every letter with different neighbouring cells."

#### Dry run

`AACA`. The calls are the same 18 as in Approach 2. This table shows only the steps that change the board:

| Step | Call | What happens | Row 0 | Row 1 | Row 2 |
|---|---|---|---|---|---|
| 1 | 1 | (0, 0) fits A: mark | `#AB` | `CAA` | `BCA` |
| 2 | 5 | (0, 1) fits A: mark | `##B` | `CAA` | `BCA` |
| 3 | after 9 | no C next to (0, 1): **restore** it | `#AB` | `CAA` | `BCA` |
| 4 | after 9 | no other A next to (0, 0): **restore** it | `AAB` | `CAA` | `BCA` |
| 5 | 10 | (0, 1) fits A: mark | `A#B` | `CAA` | `BCA` |
| 6 | 12 | (1, 1) fits A: mark | `A#B` | `C#A` | `BCA` |
| 7 | 14 | (2, 1) fits C: mark | `A#B` | `C#A` | `B#A` |
| 8 | 18 | (2, 2) fits A, the last letter: `true` | `A#B` | `C#A` | `B#A` |
| 9 | after 18 | restore (2, 1), (1, 1), (0, 1) | `AAB` | `CAA` | `BCA` |

In call 15, the cell (1, 1) holds `#`, so it is not the A that is needed. No separate check is necessary.

#### Java code

```java title="Approach 3: mark in the board, and restore (recommended)"
class Solution {
    public boolean exist(char[][] board, String word) {
        for (int r = 0; r < board.length; r++) {
            for (int c = 0; c < board[0].length; c++) {
                if (search(board, r, c, word, 0)) {
                    return true;
                }
            }
        }
        return false;
    }

    /** Can word[i], word[i + 1], … be read from (r, c) on? Cells of the current path hold '#'. */
    private static boolean search(char[][] board, int r, int c, String word, int i) {
        if (r < 0 || r == board.length || c < 0 || c == board[0].length) {
            return false;
        }
        if (board[r][c] != word.charAt(i)) {
            return false;                        // wrong letter, or '#'
        }
        if (i == word.length() - 1) {
            return true;
        }
        board[r][c] = '#';                       // this cell is on the path now
        boolean found = search(board, r - 1, c, word, i + 1)
                || search(board, r + 1, c, word, i + 1)
                || search(board, r, c - 1, word, i + 1)
                || search(board, r, c + 1, word, i + 1);
        board[r][c] = word.charAt(i);            // undo, also after a success
        return found;
    }
}
```

#### Time complexity

**O(m · n · 3^L)** in the worst case. There are m · n starts. The first step has 4 directions, and each later one at most 3 that can go on, because the cell before is marked. A call does a constant amount of work besides its inner calls.

For m = n = 6 and L = 15, the number of paths is at most 36 · 4 · 3^13, about 230 million. The real number is much smaller, because paths run into the border and into themselves. I counted 9,030,868 calls for a board of 36 As and the word `AAAAAAAAAAAAAAB`, which is never found. At a rough 10^8 simple steps per second, that is about a tenth of a second.

#### Space complexity

**O(L)**: at most L calls wait at the same time, 15 here. There is no set and no second grid.

#### The bridge to the next approach

> "Nine million calls, and the board has no B at all. I could have known that before the first step. And even if there is a B: the search builds all the paths of 14 As first and asks for the rare letter at the very end. A path can be read in both directions. So I should count the letters, and start at the end that is rarer."

### Approach 4: Look at the letters before searching

#### What I say out loud

> "Two checks before the search. First: does the board have enough of every letter? If the word needs three Es and the board has two, the answer is no. Second: is the last letter rarer on the board than the first one? Then I search for the reversed word. It exists exactly if the word exists. Fewer starting points, and wrong paths end sooner. The search itself stays the same."

#### Intuition

Cutting off work that cannot lead to an answer is called **[[a9-pruning|pruning]]**. It is most useful near the start, because everything behind it disappears.

```text
board            word AACB              reversed BCAA

A A B            5 cells hold A         2 cells hold B
C A A            5 starting points      2 starting points
B C A

letters on the board:   A 5   B 2   C 2
needed for the word:    A 2   B 1   C 1      enough of each
```

The effect grows with the length of the word. If the rare letter comes first, a wrong start ends after one step. If it comes last, the search may build thousands of paths before it notices.

#### Algorithm

1. Count each letter on the board.
2. Count the letters of the word. If one is needed more often than the board has it, return `false`.
3. If the last letter of the word is rarer on the board than the first one, reverse the word.
4. Search as in Approach 3.

#### Why it is correct

- **Counting:** each letter of the word needs its own cell. With too few cells of one letter, there is no path.
- **Reversing:** "next to each other" works in both directions. If the cells c1, c2, …, cL spell the word, the same cells from the end to the start spell the reversed word, and the other way round.

#### Dry run

`AACB` on the same board. A occurs 5 times, B twice, so the search looks for `BCAA`.

| Calls | Start | What happens | Board after it |
|---|---|---|---|
| 1–2 | (0, 0), (0, 1) | A is not B | `AAB` `CAA` `BCA` |
| 3 | (0, 2) | B fits: mark | `AA#` `CAA` `BCA` |
| 4–7 | | its neighbours are outside or A, no C: **restore** | `AAB` `CAA` `BCA` |
| 8–10 | (1, 0), (1, 1), (1, 2) | C, A and A are not B | `AAB` `CAA` `BCA` |
| 11 | (2, 0) | B fits: mark | `AAB` `CAA` `#CA` |
| 12 | | up: (1, 0) is C, mark | `AAB` `#AA` `#CA` |
| 13 | | up: (0, 0) is A, mark | `#AB` `#AA` `#CA` |
| 14–17 | | right: (0, 1) is A, the last letter: `true` | `#AB` `#AA` `#CA` |

17 calls. Searching for `AACB` directly also takes 17. On such a small board there is nothing to gain. The table in the next part shows the large case.

#### Java code

```java title="Approach 4: look at the letters before searching"
class Solution {
    public boolean exist(char[][] board, String word) {
        int[] onBoard = new int[128];            // how often each letter occurs on the board
        for (char[] row : board) {
            for (char letter : row) {
                onBoard[letter]++;
            }
        }
        int[] needed = new int[128];
        for (char letter : word.toCharArray()) {
            if (++needed[letter] > onBoard[letter]) {
                return false;                    // the board has too few of this letter
            }
        }
        char first = word.charAt(0);
        char last = word.charAt(word.length() - 1);
        if (onBoard[last] < onBoard[first]) {
            word = new StringBuilder(word).reverse().toString();   // start at the rarer end
        }
        for (int r = 0; r < board.length; r++) {
            for (int c = 0; c < board[0].length; c++) {
                if (search(board, r, c, word, 0)) {
                    return true;
                }
            }
        }
        return false;
    }

    private static boolean search(char[][] board, int r, int c, String word, int i) {
        if (r < 0 || r == board.length || c < 0 || c == board[0].length
                || board[r][c] != word.charAt(i)) {
            return false;
        }
        if (i == word.length() - 1) {
            return true;
        }
        board[r][c] = '#';
        boolean found = search(board, r - 1, c, word, i + 1)
                || search(board, r + 1, c, word, i + 1)
                || search(board, r, c - 1, word, i + 1)
                || search(board, r, c + 1, word, i + 1);
        board[r][c] = word.charAt(i);
        return found;
    }
}
```

#### Time complexity

The bound is still **O(m · n · 3^L)**. The counting adds O(m · n + L). How much the checks help depends on the input. These are the calls of `search` on 6 × 6 boards. "Closed corner" is a board of As with a B in the top left corner and a C on each side of it, so that the B cannot be reached from any A.

| Board | Word | Approach 3 | Approach 4 | Which check helps |
|---|---|---|---|---|
| 36 As | 14 As, then B | 9,030,868 | 0 | counting: there is no B |
| Closed corner | 14 As, then B | 5,761,512 | 40 | reversing: the only B has no A next to it |
| Closed corner | 7 As, B, 7 As | 52,312 | 52,312 | none: both ends are A |
| 36 As | 15 As | 28 | 28 | none needed: the first path fits |

The third line shows the limit. The rare letter is in the middle, so neither end is a good start.

#### Space complexity

**O(L)**: the waiting calls and the reversed word. The two counters have a fixed size of 128.

## 5. Comparison table

m · n is the number of cells, L the length of the word. For Approaches 1 and 2, "expected" assumes that hash codes spread well.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Walk every path (too slow for long words) | O(m · n · 3^L · L) | O(m · n · 3^L · L²) if all set entries collide | O(L²) |
| 2. Compare each letter, copied set | O(m · n · 3^L · L) | O(m · n · 3^L · L²) if all set entries collide | O(L²) |
| 3. Mark in the board, and restore | O(m · n · 3^L) | O(m · n · 3^L) | O(L) |
| 4. Look at the letters first | O(m · n · 3^L), often far less | O(m · n · 3^L) | O(L) |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Walk every path | Follows the question literally | Ignores the word until the end | As the first sentence, and to test the others on tiny boards |
| 2. Compare each letter, copied set | Nothing to undo; leaves the board alone | Copies a set for each step | When the board must not be changed and speed is not important |
| 3. Mark in the board, and restore | Short, little memory | The board is changed for a moment; the restore is easy to forget | The answer |
| 4. Look at the letters first | Answers some very slow cases at once | About 15 more lines; no better bound | For the follow-up question, and for larger boards |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 3. It is the solution that interviewers expect, and it fits on one screen. Then offer the two checks of Approach 4 for the follow-up. Add them in front of the search, without changing it.

**Is it optimal?** No algorithm with a polynomial bound is known for the general problem. On a board of equal letters, a word that covers all cells asks for a path through the whole grid. So some kind of search remains. The two checks improve many inputs, not the bound.

**When another version is better:** if several threads read the board, use a separate `boolean` array for the marks. That costs O(m · n) memory and works the same way.

**When to stop:** after the two checks. More rules, such as starting from the rarest letter in the middle of the word, make the code much longer.

## 7. Interview script: code it and test it

### What I say while coding

> "The outer method tries every cell as the start. It returns at the first success."

> "The helper gets row, column and the position in the word. First the bounds, then the letter. The order matters, because reading outside the array throws an exception."

> "I check the bounds at the beginning of the call. Then I can call it for all four neighbours without four conditions."

> "If this was the last letter, I'm done. I check that before I go to the neighbours, so a word with one letter works on a board with one cell."

> "Now the mark. Then the four directions, joined with `||`, so it stops at the first one that works."

> "I keep the result in a variable, write the letter back, and then return. If I returned directly, the board would keep the hash signs after a success."

### Testing out loud

**Normal case:** `AACA` on the 3 × 3 board. The dry run above: one failed start, two restores, then the path. `true` after 18 calls.

**Example 1:** `ABCCED`. The path goes (0, 0), (0, 1), (0, 2), (1, 2), (2, 2), (2, 1). `true` after 16 calls.

**Example 3:** `ABCB`. After A, B, C at (0, 2), the cell (0, 1) holds `#`, and the other neighbours are C and E. All other starts fail: the A at (2, 0) has no B next to it. `false` after 28 calls.

**One letter:** `A` in the grid `A`: the first call finds the last letter, `true`. `B` in the same grid: wrong letter, `false`.

**A cell would be needed twice:** `ABA` in `AB`. A is marked, B fits, and to the left there is `#`. `false`. Afterwards the board is `AB` again.

**Longer than the board:** `AAAA` in `AAA`. After three cells, everything is marked or outside. `false`. No special check is needed.

**Only a corner in common:** `AD` in `AB`, `CD`. The neighbours of A are B and C. `false`.

**Different case:** `ab` in `AB`: no start fits. `false`.

**One column:** `ABC` in a grid with three rows of one cell. Down, down. `true` after 5 calls.

**Equal letters:** 36 As and 14 As with a B: `false`, after 9,030,868 calls in Approach 3 and none in Approach 4.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 2–3 min | Directions, turning, no cell twice, may the board be changed |
| Example by hand | 3 min | One with a dead end, saying what happens to the marks |
| Plan in words | 4 min | The question of the helper, marks, restore |
| Code | 7 min | Outer loops, checks, mark, four directions, restore |
| Trace | 5 min | The dead end, and one letter |
| Complexity | 4 min | 4, then 3 directions; depth L |
| Pruning for larger boards | 7 min | Counting letters, rarer end |
| Other follow-ups | the rest, about 12 min | Many words, returning the path |

**Where the time should go:** the mark and the restore. Most wrong solutions fail there, and the official examples do not always show it.

**If you get stuck:**

1. Say the question of the helper as one sentence: "Can the word from letter i on be read, starting at this cell?" Then write down when the answer is known at once.
2. If the marks confuse you, start with a `boolean` array. Set it before the four calls and clear it after them.
3. If a test fails, print the board after the call. If there is a `#` left, the restore is missing somewhere.
4. If the complexity is unclear, count the directions for the first, the second and the third letter.

## 9. Interviewer challenges

### About correctness

#### What happens if you leave out the restore?

**What they are testing:** whether you know why the line is there.

**How to reason:** find two paths that share a cell, where the first one fails.

**What I say:** "Then the cells of failed attempts stay blocked. On my 3 × 3 board, the first attempt uses the first two cells of the top row and fails. The right path starts at the second of them. Without the restore it's still a hash sign, and the answer is `false` instead of `true`."

**Nuance:** I ran this version. All three official examples still give the right answer. So passing them does not show that the restore works. In a search that asks only "which cells can I reach?", such as [[nc-number-of-islands|Number of Islands]], the marks may stay. There, a cell needs to be visited only once.

#### Can you remember that a cell failed for letter i, so you never try it again?

**What they are testing:** whether you know when remembering results is allowed.

**How to reason:** does the result depend only on the cell and i? No, it also depends on which cells are blocked by the path so far.

**What I say:** "No. The cell may have failed only because the path to it had used up a cell that it needed. Another path may leave that cell free. Take the rows `BB`, `BA`, `AA` and the word `ABAB`. The right answer is `true`. With such a memory, my test version returned `false`."

**Nuance:** if cells may be used more than once, the result depends only on the cell and i. Then the memory is correct, and the problem becomes easy: O(m · n · L).

### About complexity

#### Why 3 to the power of L and not 4?

**What they are testing:** care with the bound.

**How to reason:** look at the cell where the path came from.

**What I say:** "Only the first cell has four open directions. Every later cell has one neighbour that is already on the path, the previous cell. That call is made, but it ends at once. So at most three directions go on. For a word of L letters that's at most 4 · 3^(L−2) paths for each start."

**Nuance:** 4^L is also a correct upper bound, only a weaker one. For L = 15 it is about 1.1 billion per start, while 4 · 3^13 is about 6.4 million. The measured 9 million calls for all 36 starts together show how much the border and the path itself cut away.

#### Do your two checks improve the worst case?

**What they are testing:** whether you claim more than you have.

**How to reason:** look for an input that passes both checks and is still slow.

**What I say:** "Not the bound. If the board has all the letters and the rare one is in the middle of the word, both checks pass and the search is the same as before. But they remove the two typical slow cases: a letter that is missing, and a rare letter at the end."

**Nuance:** they also cost almost nothing, one pass over the board and one over the word. That is why they are worth having, even without a better bound.

## 10. Follow-up questions the interviewer might ask

**"The board is much larger. How do you prune?"**
With Approach 4: count the letters first, and start from the rarer end. The depth of the recursion stays at L, so the size of the board does not matter for the call stack. The time stays O(m · n · 3^L) in the worst case, with O(L) memory.

**"You get a list of words."**
Searching for each word separately repeats the common beginnings. Put all words into a trie, a tree of letters in which words share their beginnings. Then walk through board and trie together, and stop where the trie has no child. O(m · n · 3^L) time for the longest length L, for all words together, plus the size of the trie. That is [[nc-word-search-ii|Word Search II]].

**"Return the path."**
Add the cell to a list when you mark it, and remove it when you restore it after a failure. On success, leave the list as it is. Same time, O(L) memory.

**"How many different paths spell the word?"**
Do not stop at the first success. Add up the results of the four directions. The bound is the same, but now it is reached for `true` answers, too: for a board of 36 As and a word of 15 As, there are 1,863,024 paths.

**"A cell may be used several times."**
Then you need no marks. For i from the last letter to the first, store for each cell whether the word from i on can be read there. It depends only on the four neighbours for i + 1. O(m · n · L) time and O(m · n) memory.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Treating the marks like in a flood fill.** There, a visited cell is finished. Here it is only taken while the current path uses it.
- **Trying only the first cell that fits the first letter.** `SEE` in the official board starts at the second S. With only the first one, the result is `false`.
- **Remembering failures per cell and letter.** The result also depends on the path. See the challenge above.

### Implementation mistakes

Every result below comes from running the mistake.

> [!MISTAKE] Not restoring the cell
> `AACA` on the 3 × 3 board gives `false`. All three official examples still pass.

> [!MISTAKE] Returning `true` before the restore
> The answer is right, but the board keeps the marks. After `AACA`, the rows are `A#B`, `C#A`, `B#A`. A second search on the same board object would go wrong.

- **Checking the end of the word too late.** If the check is `i == word.length()` and comes after the letter check, `ABCCED` ends with a `StringIndexOutOfBoundsException`. And for the word `A` in a grid of one cell, the result is `false`: all neighbours are outside, and nobody notices that the word is complete.
- **Reading the letter before checking the bounds:** an `ArrayIndexOutOfBoundsException` with index −1 at the first step up.
- **No mark at all:** `ABCB` gives `true`, because the path goes back to the B.
- **Passing the same set along in Approach 2 instead of a copy:** cells of failed attempts stay in it. `BAAAA` in the rows `ABA`, `AAA` gives `false` instead of `true`.

## 12. Pattern recognition

**The pattern:** backtracking on a grid. Follow a path cell by cell, mark what the path uses, and release it on the way back.

**Signals in the problem statement:**

- A small grid, and steps to neighbouring cells.
- "The same cell may not be used more than once", said about one path.
- The answer depends on the order of the cells, not only on which cells can be reached.

**Related problems in this list:**

- [[nc-word-search-ii|Word Search II]]: many words at once, with a trie.
- [[cses-grid-path-description|Grid Path Description]]: paths through a whole grid, where pruning decides everything.
- [[nc-number-of-islands|Number of Islands]]: also a search in a grid, but the marks stay.
- [[nc-n-queens|N-Queens]]: choose and undo on a board, with other rules.
- [[nc-longest-increasing-path-in-a-matrix|Longest Increasing Path in a Matrix]]: there the result depends only on the cell, so it can be remembered.

**Takeaway:** ask whether a mark belongs to the cell or to the path. If it belongs to the path, it must go away together with the path.

## 13. 60-second revision card

**Key insight:** "Can the word from letter i on be read from this cell?" is answered by one letter check and the same question for four neighbours.

**Invariant:** the cells marked with `#` are exactly the cells of the current path. After each call, the board is as it was before.

**Complexity:** O(m · n · 3^L) time, O(L) call stack.

**Code skeleton:**

```java title="Word Search: mark, try four directions, restore"
class Solution {
    public boolean exist(char[][] board, String word) {
        for (int r = 0; r < board.length; r++) {
            for (int c = 0; c < board[0].length; c++) {
                if (search(board, r, c, word, 0)) return true;
            }
        }
        return false;
    }

    static boolean search(char[][] b, int r, int c, String w, int i) {
        if (r < 0 || r == b.length || c < 0 || c == b[0].length) return false;
        if (b[r][c] != w.charAt(i)) return false;           // also rejects '#'
        if (i == w.length() - 1) return true;
        b[r][c] = '#';                                      // mark
        boolean found = search(b, r - 1, c, w, i + 1) || search(b, r + 1, c, w, i + 1)
                || search(b, r, c - 1, w, i + 1) || search(b, r, c + 1, w, i + 1);
        b[r][c] = w.charAt(i);                              // restore
        return found;
    }
}
```

**Main traps:**

- Restore the letter, also after a success.
- Bounds first, then the letter.
- Check for the last letter before going to the neighbours.
- Try every cell as a start.

**What to say in one breath:** "I try every cell as the start and follow the word letter by letter. While a cell is on the path, it holds a hash sign, and I write the letter back when I leave it. There are at most three ways to go on from each cell, so it's m times n times 3 to the L, with a recursion depth of L. For larger boards I count the letters first and start at the rarer end."
