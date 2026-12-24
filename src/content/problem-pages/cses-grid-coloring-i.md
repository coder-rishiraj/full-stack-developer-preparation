---
problemId: cses-grid-coloring-i
title: Grid Coloring I
source: cses
sourceUrl: https://cses.fi/problemset/task/3311
difficulty: easy
patterns: [introductory, constructive-algorithms, greedy, grid, graph-coloring]
relatedLessons: [a2-matrix, a8-graph-coloring, a8-bipartite, a10-local-vs-global, a14-brute-force-first]
companies: []
timeToSolve: 25
---

## 1. Problem restatement

You get a grid with n rows and m columns. Each square holds one of the letters A, B, C, D. Replace every letter by a different one of these four letters. In the new grid, two squares that share a side must not hold the same letter. Print the new grid. If it can't be done, print `IMPOSSIBLE`.

**Example 1** (the CSES example)

```text
Input     Output of my program
3 4
AAAA      BCBC
BBBB      CACA
CCDD      ADAC
```

Each letter has changed, and no letter has an equal neighbour above, below, left or right. The CSES page prints a different grid for this input. Both are right.

**Example 2** (an extra example)

- Input: `2 2`, then the rows `BB` and `AA`
- Output: the rows `AC` and `CB`
- Why: A and C replace the two B, C and B replace the two A, and no two neighbours are equal.

**What the problem statement guarantees**

- 1 ≤ n, m ≤ 500.
- Each letter of the input is A, B, C or D.
- Any valid grid is accepted.
- Time limit: 1 second (memory limit 512 MB).

## 2. Practice first: try it before reading on

If you have not solved this yet, stop here and try. The program is short. The interesting part is to be sure that it never fails.

**How to practise**

1. Set a timer for 25 minutes and talk out loud.
2. Solve Example 1 on paper, square by square. Write down which letters are forbidden for each square.
3. Try to build a grid in which you get stuck.
4. Write the program and test it with both examples.
5. Look for a second method, in which no square needs to know its neighbours.

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> Suppose you fill the grid row by row, from left to right. How many neighbours of a square are filled when you come to it?

> [!HINT] Hint 2: the kind of tool you need
> Count the forbidden letters: the old one, and those of the filled neighbours. Compare this number with four. For a second method, think of the colors of a chessboard: neighbours always have different colors.

> [!HINT] Hint 3: almost the whole plan
> Method one: for each square, take the first letter that is not the old one, not the left one and not the one above. At most three letters are forbidden, so one is always free. Method two: white squares may only get A or B, black squares only C or D. One of the two letters is not the old one. Neighbours have different colors, so their letters always differ.

**Check yourself before revealing the walkthrough**

- [ ] The output for Example 1 has no equal neighbours, and each letter has changed
- [ ] A grid with one square works
- [ ] A grid with one row or one column works
- [ ] I can say whether IMPOSSIBLE is ever printed
- [ ] I can say how many steps I need for 500 × 500

## 3. Interview script: understand the problem (≈3 min)

**Me:** Neighbours are the squares that share a side, so up to four, and no diagonals?

**Interviewer:** Yes.

**Me:** Must every square change, even if the old grid is fine already?

**Interviewer:** Every square.

**Me:** So there are two rules. The new letter differs from the old one at the same place. And it differs from the new letters around it. The old letters of the neighbours don't matter at all.

**Interviewer:** Correct.

**Me:** Let me try the 2 × 2 example by hand, always with the first letter that is allowed.

```text
old     square      forbidden                     new letter
B B     (1,1)       old B                         A
A A     (1,2)       old B, left A                 C
        (2,1)       old A, above A                B
        (2,2)       old A, left B, above C        D
```

**Me:** In the last square, three letters were forbidden, and D was the only one left. So it was close. Could it happen that all four are forbidden?

**Interviewer:** What do you think?

**Me:** When I fill the squares in reading order, only the left and the upper neighbour are filled. With the old letter, that's at most three. So one letter is always left. That looks good.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| n, m ≤ 500 | Up to 250,000 squares. I need a small fixed number of steps per square. |
| Four letters | One more than the three that can be forbidden. This is what makes the task easy. |
| Any valid grid is accepted | I can fix a rule and never have to go back. |
| `IMPOSSIBLE` if no solution exists | I must find out whether this can happen. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| Only squares with a common side are neighbours | In reading order, a square has at most two earlier neighbours. |
| Every square must change | The old letter of the square is always forbidden. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| The rows contain only the four letters, without blanks | The statement describes it that way. I read a row as one word. |

### Edge cases I will keep in mind

- A single square.
- A single row, and a single column.
- An old grid that has no equal neighbours already.
- A square with three different forbidden letters.
- 500 × 500 squares.

## 4. Think out loud: from first idea to best solution

> "Trying all grids is hopeless, but it tells me what a right answer is. Then I fill the squares one by one and count the forbidden letters. And finally I ask whether a square needs to look at its neighbours at all."

### Approach 1: Try all fillings (too slow)

#### What I say out loud

> "Each square gets one of four letters. I go through all 4^(n·m) fillings and check the two rules for each complete grid."

#### Intuition

This is [[a14-brute-force-first|brute force]]. It shows the rules in code, and I can use it to test better programs.

#### Algorithm

1. `fill(k)` tries the letters A to D in square number k, in reading order. For each letter it calls `fill(k + 1)`.
2. If all squares are filled, `isValid` compares each square with its old letter, the square above and the square to the left.
3. Stop at the first valid grid. If there is none, print `IMPOSSIBLE`.

#### Why it is correct

Every possible grid is tried, until one passes all rules. It's enough to compare with the square above and to the left. In this way, each pair of neighbours is checked once.

#### Dry run

Example 2 with the old rows `BB` and `AA`.

| Filling | New grid | First broken rule |
|---|---|---|
| 1 | `AA` / `AA` | the squares 1 and 2 are equal |
| 2 | `AA` / `AB` | the squares 1 and 2 are equal |
| … | … | … |
| 39 | `AC` / `BC` | the last square is equal to the one above |
| 40 | `AC` / `BD` | none: **print it** |

The first 16 fillings all begin with `AA` and all fail for the same reason.

#### Java code

```java title="Approach 1: try all fillings (only for small grids)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.StringTokenizer;

public class Main {
    static int n, m;
    static char[][] old, grid;

    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        StringTokenizer st = new StringTokenizer(in.readLine());
        n = Integer.parseInt(st.nextToken());
        m = Integer.parseInt(st.nextToken());
        old = new char[n][];
        for (int r = 0; r < n; r++) old[r] = in.readLine().trim().toCharArray();
        grid = new char[n][m];
        if (!fill(0)) {
            System.out.println("IMPOSSIBLE");
            return;
        }
        StringBuilder out = new StringBuilder();
        for (char[] row : grid) out.append(row).append('\n');
        System.out.print(out);
    }

    /** Tries all four letters in square number k and in all squares after it. */
    static boolean fill(int k) {
        if (k == n * m) return isValid();
        for (char x = 'A'; x <= 'D'; x++) {
            grid[k / m][k % m] = x;
            if (fill(k + 1)) return true;
        }
        return false;
    }

    static boolean isValid() {
        for (int r = 0; r < n; r++) {
            for (int c = 0; c < m; c++) {
                char x = grid[r][c];
                if (x == old[r][c]) return false;
                if (r > 0 && grid[r - 1][c] == x) return false;
                if (c > 0 && grid[r][c - 1] == x) return false;
            }
        }
        return true;
    }
}
```

#### Time complexity

**O(4^(n·m) · n·m)** in the worst case. The search stops at the first valid grid, but that can be late. For Example 1 with 12 squares, I counted 6,697,797 fillings out of 16,777,216. Each further square multiplies the number by 4. A grid of 5 × 5 is out of reach.

#### Space complexity

**O(n · m)** for the grids and the recursion.

#### The bridge to the next approach

> "The program fills the whole grid before it looks for mistakes. The mistake `AA` at the start was visible after two squares. So I should check each letter when I place it. Then the question is whether I can get stuck later. In that case I'd have to go back."

### Approach 2: Take the first letter that is allowed

#### What I say out loud

> "I fill the grid in reading order. For each square, I skip the old letter, the letter on the left and the letter above. At most three letters are forbidden, so I always find one. I never have to go back."

#### Intuition

A method that takes the first good choice and never takes it back is called **greedy**. Often this fails, because an early choice can spoil a later one (see [[a10-local-vs-global|Local vs global optimum]]). Here it can't, and the reason is a count:

```text
               above                 forbidden letters:
                 |                     the old letter     1
        left --- X --- not filled      the left one       1
                 |                     the one above      1
             not filled              ----------------------
                                     at most 3 of the 4 letters
```

Notice that the two open neighbours don't restrict X. They come later, and then *they* must avoid the letter of X.

#### Algorithm

1. Keep the new row above in an array `above`. At the start, it holds no letters.
2. For each square: start with A. While the letter is the old one, the left one or the one above, take the next letter.
3. Store it in `above[c]` and in `left`, and go on. After each row, print it.

#### Why it is correct

**It never gets stuck.** At most three different letters are forbidden, so the loop stops at D at the latest.

**The grid is valid.** Each letter differs from the old one. Take two neighbours. One of them is filled later, and it was compared with the other one at that moment.

So a solution exists for every grid, and `IMPOSSIBLE` is never printed.

#### Dry run

Example 2.

| Square | Old | Left | Above | Skipped | New letter |
|---|---|---|---|---|---|
| (1,1) | B | – | – | | **A** |
| (1,2) | B | A | – | A, B | **C** |
| (2,1) | A | – | A | A | **B** |
| (2,2) | A | B | C | A, B, C | **D** |

It prints `AC` and `BD`. This is the same grid that Approach 1 found, but with 4 steps instead of 40 fillings.

#### Java code

```java title="Approach 2: take the first letter that is allowed"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.StringTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        StringTokenizer st = new StringTokenizer(in.readLine());
        int n = Integer.parseInt(st.nextToken()), m = Integer.parseInt(st.nextToken());
        char[] above = new char[m];                         // the new row above; no letters yet
        StringBuilder out = new StringBuilder();
        for (int r = 0; r < n; r++) {
            String old = in.readLine().trim();
            char left = 0;                                  // no letter to the left of the first square
            for (int c = 0; c < m; c++) {
                char x = 'A';
                while (x == old.charAt(c) || x == left || x == above[c]) x++;
                above[c] = x;                               // from now on this is the row above
                left = x;
            }
            out.append(above).append('\n');
        }
        System.out.print(out);
    }
}
```

The value 0 of a `char` stands for "no letter". It's never equal to a real letter.

#### Time complexity

**O(n · m).** Each square tries at most four letters with three comparisons each. For 250,000 squares that are at most 3 · 10^6 comparisons, far below a rough 10^8 per second.

#### Space complexity

**O(m)** for the row above, besides the input line and the output.

#### The bridge to the next approach

> "This is already as fast as it can be. What still bothers me is that each square depends on all squares before it. If you change one letter at the top left, everything after it may change. Do I need this? What I need is that neighbours never have the same letter. If they chose from different sets of letters, that would always be true."

### Approach 3: Two letters per chessboard color (recommended)

#### What I say out loud

> "I color the grid like a chessboard. White squares get A or B, and black squares get C or D. Neighbours have different colors, so they can't be equal. And of two letters, at least one is not the old letter."

#### Intuition

On a chessboard, each step to a neighbour changes the color. The color follows from r + c: if it's even, the square is white, and if it's odd, it's black. A step changes r or c by one, so it switches between even and odd.

```text
colors (w = white, b = black)     allowed letters

        w b w b                   AB  CD  AB  CD
        b w b w                   CD  AB  CD  AB
        w b w b                   AB  CD  AB  CD
```

Notice that the sets of two neighbours have no letter in common. So the choice in one square can never disturb another square.

```mermaid title="The decision for one square"
flowchart TD
    S["square (r, c)"] -->|"r + c is even"| W["white"]
    S -->|"r + c is odd"| B["black"]
    W -->|"old letter is A"| WB["B"]
    W -->|"any other letter"| WA["A"]
    B -->|"old letter is C"| BD["D"]
    B -->|"any other letter"| BC["C"]
```

#### Algorithm

1. For each square (r, c), look at r + c. If it's even, the first choice is A and the other is B. If it's odd, the first choice is C and the other is D.
2. If the old letter is the first choice, print the other one. If not, print the first choice.

#### Why it is correct

- **Every letter changes.** If the old letter is the first choice, I print a different one. Otherwise I print the first choice, which is not the old letter.
- **Neighbours differ.** For two neighbours, r + c differs by exactly 1. So one of them has a letter from {A, B} and the other one from {C, D}.
- **It works for every grid.** No step can fail, so there is always a solution.

**The 30-second version to say to the interviewer:**

> "I split the letters into two pairs, and the squares into two colors like a chessboard. Neighbours always have different colors, so they take letters from different pairs and can't be equal. Inside a pair, at most one letter is the old one, so the other one is free. Each square is decided alone."

#### Dry run

Example 2.

| Square, from 0 | r + c | Pair | Old | New letter |
|---|---|---|---|---|
| (0,0) | 0, white | A, B | B | **A** |
| (0,1) | 1, black | C, D | B | **C** |
| (1,0) | 1, black | C, D | A | **C** |
| (1,1) | 2, white | A, B | A | **B** |

It prints `AC` and `CB`. Approach 2 printed `AC` and `BD`. Both are valid.

#### Java code

```java title="Approach 3: two letters per chessboard color (recommended)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.StringTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        StringTokenizer st = new StringTokenizer(in.readLine());
        int n = Integer.parseInt(st.nextToken()), m = Integer.parseInt(st.nextToken());
        StringBuilder out = new StringBuilder();
        for (int r = 0; r < n; r++) {
            String old = in.readLine().trim();
            for (int c = 0; c < m; c++) {
                boolean white = (r + c) % 2 == 0;
                char first = white ? 'A' : 'C', other = white ? 'B' : 'D';
                out.append(old.charAt(c) == first ? other : first);
            }
            out.append('\n');
        }
        System.out.print(out);
    }
}
```

#### Time complexity

**O(n · m)**: one comparison per square, 250,000 at most. Every letter must be read and printed, so no program can be faster in general.

#### Space complexity

**O(m)** for the input line, besides the output. No earlier row is needed.

## 5. Comparison table

n = rows, m = columns. No approach depends on chance.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Try all fillings | up to O(4^(n·m) · n·m) | O(4^(n·m) · n·m) | O(n · m) |
| 2. First letter that is allowed | O(n · m) | O(n · m) | O(m) |
| 3. Two letters per color | O(n · m) | O(n · m) | O(m) for the input line |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Try all fillings | Shows the rules, needs no proof | Out of reach from about 5 × 5 | To test other programs on tiny grids |
| 2. First letter that is allowed | Works for other shapes too, if few neighbours come earlier | Each square depends on the ones before | A fully valid answer; also if you want the smallest grid in alphabetical order |
| 3. Two letters per color | Each square is independent, shortest proof | Needs a board with two colors | The answer in an interview |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 3. If Approach 2 comes to your mind first, give it. It has the same running time, and its proof is only one sentence longer.

**Is it optimal?** Yes. Both read and write each square once.

**When another one is better in practice:** Approach 2 also works on graphs that are no chessboard, as long as each node has few earlier neighbours. Approach 3 is better if the squares are computed in parallel, because no square waits for another one.

**Where to stop:** after the sentence that `IMPOSSIBLE` never happens. Many candidates forget to say it.

## 7. Interview script: code it and test it

### What I say while coding

> "I read row by row and print at once. I don't need a grid in memory."

> "The color is `(r + c) % 2`. With only `c % 2`, the squares in one column would all have the same color."

> "Inside a pair there is a first choice and another choice. I compare the old letter only with the first choice."

> "I don't write a branch for `IMPOSSIBLE`, and I say why: the construction never fails."

### Testing out loud

**A normal case, Example 1:** the first row is `AAAA`. White squares can't take A, so they get B, and black squares get C: `BCBC`. In the second row, no old letter is A or C, so all squares take their first choice. In the third row, the second square is black with the old letter C, so it takes D.

```text
r = 0    A A A A    w b w b    ->   B C B C
r = 1    B B B B    b w b w    ->   C A C A
r = 2    C C D D    w b w b    ->   A D A C
```

Every letter changed, and no neighbours are equal. Correct.

**A single square, `D`:** it's white, so it gets A. Correct.

**A single row, `ABCDA`:** the colors are w b w b w. It prints `BCACB`. Correct.

**A single column with `C`, `C`, `A`, `B`:** the colors are white, black, white, black. The second square can't keep C, so it takes D. The third can't keep A, so it takes B. It prints `A`, `D`, `B`, `C`. Correct.

**An old grid without equal neighbours, `ACA`, `CAC`, `ACA`:** white squares had A and get B, black squares had C and get D. It prints `BDB`, `DBD`, `BDB`. Correct.

**Three different forbidden letters:** this case only matters for Approach 2. In Example 2, its last square skips A, B and C and takes D. Correct.

**500 × 500:** 250,000 steps. My tests include random grids of this size, grids with one letter only, and chessboards.

**Official tests:** Approaches 2 and 3 give valid grids for the four CSES tests stored with this site. Approach 1 can only do the small ones.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 3 min | Neighbours, every square changes, any answer |
| By hand | 5 min | 2 × 2, count the forbidden letters |
| Greedy | 6 min | At most three of four |
| Chessboard | 7 min | Two pairs, independent squares |
| Code | 6 min | One loop |
| Test | 4 min | One square, one row, Example 1 |
| Challenges and follow-ups | 12 min | Three letters, other neighbours |
| Reserve | 2 min | |

**Where the time should go:** into the reason why it never fails, and then into the follow-up with three letters. That one is much harder.

**If you get stuck:**

1. Solve a single row first. Each square has one earlier neighbour, so at most two letters are forbidden.
2. Try to build a grid where the row-by-row method fails. The attempt shows you why it can't.
3. If you want no dependence between squares, ask what makes neighbours differ by themselves.

## 9. Interviewer challenges

### About the proof

#### Greedy methods often fail. Why not here?

**What they are testing:** whether you can tell a lucky greedy from a proved one.

**How to reason:** find the largest number of forbidden letters at any moment.

**What I say:** "A square has at most two filled neighbours when I come to it, and one old letter. That's three forbidden letters at most, whatever I chose before. There are four letters. So an early choice can make a later square less free, but never block it."

**Nuance:** the order matters. If I filled the squares in a random order, a square could have four filled neighbours, and all four letters could be forbidden.

#### Can you do it with three letters if you use the chessboard?

**What they are testing:** whether you know what the construction needs.

**How to reason:** each color needs a set with two letters, and the two sets must not overlap.

**What I say:** "No. Two sets of two different letters need four letters. With three letters, the sets overlap, and neighbours can clash. Then some grids have no solution at all. For example, `ABC` above `CBA` has none if only A, B and C are allowed."

**Nuance:** this is [[cses-grid-coloring-ii|Grid Coloring II]], and it needs a different tool.

### About the choice

#### Both methods have the same running time. Why do you prefer the chessboard?

**What they are testing:** whether you can compare solutions beyond the O notation.

**How to reason:** look at the dependence between squares, the memory and the proof.

**What I say:** "In the chessboard version, a square needs only its own position and its old letter. I can compute the squares in any order, or in parallel, and one changed input letter changes one output letter. The proof is also shorter."

**Nuance:** the greedy method has an advantage too. It gives the first valid grid in alphabetical order, because it always takes the smallest letter and never has to take it back.

## 10. Follow-up questions the interviewer might ask

**"Now only the letters A, B and C are allowed."**
Then each square has exactly two choices, and a solution may not exist. Model it as 2-SAT, which takes O(n · m) time and space. See [[cses-grid-coloring-ii|Grid Coloring II]].

**"Print the first valid grid in alphabetical order."**
That's Approach 2. Every beginning that it builds can be completed, so taking the smallest allowed letter is always right. O(n · m) time, O(m) space.

**"Diagonal squares are neighbours too."**
In reading order, a square now has up to four earlier neighbours, plus its old letter. So greedy needs six letters to be safe. O(n · m) time, O(m) space.

**"It's not a grid but any graph whose nodes can be split into two sides."**
Find the two sides with a search, as in [[cses-building-teams|Building Teams]]. Give one side the letters A and B, the other C and D. O(V + E) time and O(V) space for V nodes and E edges.

**"The grid arrives square by square, and I want each answer at once."**
The chessboard method answers each square at once in O(1) time, with O(1) space.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Comparing with the old letters of the neighbours.** Only the new ones count. If `left` holds the old letter of the left square, Example 1 gives the first row `BBBB` (verified).
- **Writing a search with going back.** It works, but it never goes back if each letter is checked at once. Say why, and leave it out.
- **Searching for a grid that is impossible.** There is none. The count of three forbidden letters proves it.

### Implementation mistakes

> [!MISTAKE] Using `c % 2` as the color
> Then all squares of a column have the same color. For Example 1, the first two rows become `BCBC` and `ACAC` (verified). The C in the second column stands above another C.

- **Pairs that overlap.** With A and B for white, and B and C for black, Example 1 gives the first row `BBBB` (verified).
- **Forgetting the square above in the greedy method.** Example 1 gives `BCBC`, `ACAC`, `ABAB` (verified). The second column starts with C, C.
- **Turning the comparison around.** With `!=` instead of `==`, a white square with the old letter A gets A again. Example 1 starts with `ADAD` (verified).
- **Swapping n and m.** n is the number of rows. A square example doesn't show this mistake, so test with a grid of 1 × 5.

## 12. Pattern recognition

**The pattern:** count how many choices can be forbidden. If there is always one more, a greedy choice works. If the graph has two sides, give each side its own set of values.

**Signals in the problem statement:**

- Neighbours must be different.
- The number of values is larger than the number of earlier neighbours plus the other restrictions.
- Any valid answer is accepted.
- The word IMPOSSIBLE appears, but you can't find an example for it.

**Related problems in this list:**

- [[cses-grid-coloring-ii|Grid Coloring II]]: the same task with three letters, where the choices depend on each other.
- [[cses-building-teams|Building Teams]]: split a graph into two sides.
- [[cses-graph-coloring|Graph Coloring]]: the fewest colors for a small graph.
- [[cses-filling-trominos|Filling Trominos]]: also needs different letters for neighbouring pieces.
- [[cses-mex-grid-construction|Mex Grid Construction]]: a grid that is filled from the left and from above.

**Takeaway:** before you write a search, count the forbidden values. Three out of four means that you can never get stuck.

## 13. 60-second revision card

**Key insight:** white squares choose from A and B, black squares from C and D. Neighbours can't be equal, and one of two letters is always new.

**Invariant:** the letter of a square depends only on the color of the square and its old letter.

**Complexity:** O(n · m) time, O(m) space for the input line.

**Code skeleton:**

```java title="Grid Coloring I with a chessboard"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;

public class Main {
    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        int n = Integer.parseInt(in.readLine().trim().split(" ")[0]);
        StringBuilder out = new StringBuilder();
        for (int r = 0; r < n; r++) {
            String old = in.readLine().trim();
            for (int c = 0; c < old.length(); c++) {
                String pair = (r + c) % 2 == 0 ? "AB" : "CD";
                out.append(pair.charAt(old.charAt(c) == pair.charAt(0) ? 1 : 0));
            }
            out.append('\n');
        }
        System.out.print(out);
    }
}
```

**Main traps:**

- The color depends on r + c.
- The two pairs must not overlap.
- Compare with new neighbours only, if you use the greedy method.

**What to say in one breath:** "Greedy in reading order never gets stuck, because at most three of the four letters are forbidden. Even simpler is a chessboard: white squares take A or B, black squares C or D, whichever is not the old letter. Neighbours have different colors, so they always differ. There is always a solution."
