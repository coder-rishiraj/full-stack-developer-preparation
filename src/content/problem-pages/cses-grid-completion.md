---
problemId: cses-grid-completion
title: Grid Completion
source: cses
sourceUrl: https://cses.fi/problemset/task/2429
difficulty: hard
patterns: [counting, inclusion-exclusion, combinatorics, permutations]
relatedLessons: [a9-permutations, a9-constraint-backtracking, a9-subsets, a2-matrix, a1-time-complexity]
companies: []
timeToSolve: 50
---

## 1. Problem restatement

You get a grid with n rows and n columns. Some squares already contain a letter A or a letter B, the others are empty. You may write more letters into empty squares. At the end, every row and every column must contain exactly one A and exactly one B. A square holds at most one letter, and the letters that are already there stay.

In how many ways can you do it? Print the number modulo 10^9 + 7, that is, its remainder when divided by 10^9 + 7.

**Example 1** (the CSES example)

```text
Input      Output
5          16
.....
..AB.
.....
B....
...A.
```

Three letters A and three letters B are missing. There are 16 ways to place all six.

**Example 2** (an extra example)

```text
Input      Output     the only way
3          1          A.B
A..                   BA.
...                   .BA
.B.
```

Column 1 needs a B. Row 1 has an A there and row 3 already has its B, so the B goes into row 2. Then the last B must be in row 1, column 3. The two missing letters A go into the rows 2 and 3 and the columns 2 and 3. Row 3 can't use column 2, since a B is there. So everything is forced.

**What the problem statement guarantees**

- 2 ≤ n ≤ 500.
- At the start, every row and every column has at most one A and at most one B.
- Time limit: 1 second (memory limit 512 MB).

## 2. Practice first: try it before reading on

If you have not solved this yet, stop here and try. The counting itself is short. The hard part is to say exactly what can go wrong between the letters.

**How to practise**

1. Set a timer for 50 minutes and talk out loud.
2. Solve the empty 2 × 2 grid and the empty 3 × 3 grid by hand (2 and 12 ways).
3. Forget the letters B for a moment. In how many ways can the missing letters A be placed?
4. List every kind of collision between two letters.
5. Test with both examples, with a full grid, and with a grid that can't be completed.

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> Place the letters A alone, and the letters B alone. Each of these two tasks is easy to count. The only problem is that two letters may want the same square. In which squares can that happen at all?

> [!HINT] Hint 2: the kind of tool you need
> Use inclusion–exclusion: allow collisions, force some of them to happen, and add up with alternating signs. There are three kinds: a new A on a given B, a new B on a given A, and a new A and a new B on the same empty square.

> [!HINT] Hint 3: almost the whole plan
> Count x, the given Bs whose row and column both miss an A. Count y, the given As whose row and column both miss a B. Count the r rows and c columns without any letter. If a letters A and b letters B are missing, force i, j and t collisions of the three kinds. This leaves C(x, i) · C(y, j) · C(r, t) · C(c, t) · t! · (a − i − t)! · (b − j − t)! ways, with sign (−1)^(i + j + t). Sum up over i, j and t. For a fixed t, the sums over i and j are independent.

**Check yourself before revealing the walkthrough**

- [ ] Example 1 gives 16, example 2 gives 1
- [ ] The empty grids for n = 2, 3, 4 give 2, 12, 216
- [ ] A full grid gives 1
- [ ] The grid `A.` / `.B` gives 0
- [ ] I can say why two forced collisions never need the same row

## 3. Interview script: understand the problem (≈5 min)

**Me:** Every row and column needs exactly one A and one B. So for n larger than 2, some squares stay empty?

**Interviewer:** Yes, n − 2 in each row.

**Me:** I start with the letters A alone. In the example, the rows 1, 3 and 4 miss an A, and so do the columns 1, 2 and 5. Any way to pair these rows with these columns is one placement: 3! = 6.

```text
         1 2 3 4 5     row misses
row 1    . . . . .     A and B        <- no letter at all
row 2    . . A B .     nothing
row 3    . . . . .     A and B        <- no letter at all
row 4    B . . . .     A
row 5    . . . A .     B

column     1     2       3    4         5
misses     A     A, B    B    nothing   A, B
```

**Interviewer:** And the letters B?

**Me:** Rows 1, 3, 5 and columns 2, 3, 5. Again 3! = 6. If the two kinds didn't disturb each other, there would be 36 ways. But they do.

**Interviewer:** How exactly?

**Me:** Let me list it. First: a new A could land in row 4, column 1, where a B stands. Second: a new B could land on a given A. Here that can't happen: the A in row 2 has a B in its row, and the A in row 5 has a B in its column. Third: a new A and a new B could want the same empty square. For that, the row must miss both letters and the column too. So only the four squares in the rows 1, 3 and the columns 2, 5.

**Interviewer:** Is that all?

**Me:** A new A can't hit a given A, because it goes into a row without an A. So yes, three kinds of collisions. I have to count the pairs of placements without any collision.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| 2 ≤ n ≤ 500 | Reading the grid costs n² = 250,000 steps. A formula with some million steps fits. |
| At most one A and one B per row and column at the start | The given As are in different rows and different columns, and so are the given Bs. I use this in the proof. |
| Answer modulo 10^9 + 7 | Sums, products and differences are reduced at each step. |
| Time limit 1 s | Trying placements is impossible: the empty grid with n = 6 already has 190,800 completions. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| A square holds at most one letter | This is the only link between the As and the Bs. |
| The answer can be 0 | For example for `A.` / `.B`: the missing A would have to go onto the B. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| A full grid counts as one way: write nothing | The formula should give 1 without a special case. |
| The input is legal as promised | I don't check for two As in one row. |

### Edge cases I will keep in mind

- The empty grid: only collisions between new letters.
- A full grid: the answer is 1.
- A grid without a solution: 0.
- All letters A given and no B: only collisions of new Bs with given As.
- A collision that isn't possible, because the row or the column of the given letter is already complete.
- The largest grid.

## 4. Think out loud: from first idea to best solution

> "First I'd fill the grid row by row and take back wrong choices. Then I'd use what I found by hand: two independent placements and three kinds of collisions. That gives a sum with three nested loops. At the end I look whether the sum can be split."

### Approach 1: Fill the grid row by row (too slow)

#### What I say out loud

> "In each row I choose a column for the A and a column for the B. If a letter is given, there's no choice. I remember which columns already have an A or a B, also from the given letters below."

#### Intuition

This is **backtracking**: make a choice, go on to the next row, take the choice back, and try the next one. The rows are complete by construction. The two lists of used columns take care of the columns.

#### Algorithm

1. Read the grid. Mark every column that has a given A in `hasA`, and the same for B.
2. For row r, go through all columns a for the A: the given one, or, if none is given, each empty square in a column without an A.
3. For each of them, go through all columns b for the B in the same way, with b ≠ a.
4. Go on with the next row. After the last row, count 1.

#### Why it is correct

Each row gets exactly one A and one B. No column gets two equal letters, since the lists include the given letters. There are n rows and n columns, so if n letters A are in n different columns, every column has one. Each completed grid is found once, because it determines the choice in every row.

#### Dry run

Example 2. A star marks a letter that the program places.

| Row | Choice | What happens next |
|---|---|---|
| 1 | A in 1 (given), B in 3\* | column 2 has a B already, so 3 is the only choice |
| 2 | A in 2\*, B in 1\* | go on |
| 3 | A in 3\*, B in 2 (given) | all rows are complete: **1 way** |
| 2 | A in 3\*, B in 1\* | go on |
| 3 | no choice for A | column 2 is missing its A, but the B stands there: dead end |

There are 5 calls. For example 1, there are 69 calls and 16 ways.

#### Java code

```java title="Approach 1: fill the grid row by row (only for small inputs)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;

public class Main {
    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        int n = Integer.parseInt(in.readLine().trim());
        char[][] grid = new char[n][];
        boolean[] hasA = new boolean[n], hasB = new boolean[n];         // columns
        for (int r = 0; r < n; r++) {
            grid[r] = in.readLine().trim().toCharArray();
            for (int c = 0; c < n; c++) {
                if (grid[r][c] == 'A') hasA[c] = true;
                if (grid[r][c] == 'B') hasB[c] = true;
            }
        }
        System.out.println(fill(grid, 0, hasA, hasB) % 1_000_000_007);
    }

    /** Ways to complete the rows from r on. */
    static long fill(char[][] grid, int r, boolean[] hasA, boolean[] hasB) {
        int n = grid.length;
        if (r == n) return 1;
        int givenA = find(grid[r], 'A'), givenB = find(grid[r], 'B');
        long ways = 0;
        for (int a = 0; a < n; a++) {
            boolean placeA = givenA < 0 && grid[r][a] == '.' && !hasA[a];
            if (a != givenA && !placeA) continue;
            if (placeA) hasA[a] = true;
            for (int b = 0; b < n; b++) {
                boolean placeB = givenB < 0 && grid[r][b] == '.' && !hasB[b] && b != a;
                if (b != givenB && !placeB) continue;
                if (placeB) hasB[b] = true;
                ways += fill(grid, r + 1, hasA, hasB);
                if (placeB) hasB[b] = false;                            // undo
            }
            if (placeA) hasA[a] = false;                                // undo
        }
        return ways;
    }

    static int find(char[] row, char letter) {
        for (int c = 0; c < row.length; c++) if (row[c] == letter) return c;
        return -1;
    }
}
```

#### Time complexity

**At least as many calls as there are completions.** For empty grids I counted 577 calls for n = 4, 13,841 for n = 5, and 487,621 for n = 6. The number of completions of the empty grid is n! times about 0.37 · n!, so this ends at about n = 7.

#### Space complexity

**O(n²)** for the grid. The recursion is n calls deep and uses O(n) for the marked columns.

#### The bridge to the next approach

> "The program builds the A and the B of a row together, only to avoid collisions. Without collisions, the two placements would be independent, and each would be a factorial. So I want to count with collisions allowed, and then correct the number."

### Approach 2: Three kinds of collisions, three loops

#### What I say out loud

> "I look at all pairs: a placement of the missing As and a placement of the missing Bs. Some pairs have collisions. I sum over all sets of forced collisions, with a minus sign for each one. A pair without collisions counts once. A pair with collisions cancels itself. And forced collisions are easy to count: they only fix some letters, and the others stay free."

#### Intuition

What can happen to a new A in row R and column C?

```mermaid title="A new A in row R, column C"
flowchart TD
    S["what is in the square?"] -->|"a given B"| X["collision of kind 1"]
    S -->|"it is empty"| Q["do R and C both miss a B as well?"]
    S -->|"a given A"| N["impossible: R misses its A"]
    Q -->|"yes"| Z["kind 3 is possible: a new B may come here too"]
    Q -->|"no"| O["no collision possible here"]
```

For a new B it's the same with the letters exchanged, and "on a given A" is kind 2.

**Why the signs work.** Take a pair of placements with exactly m collisions, m ≥ 1. It's counted once for every subset of these collisions, with a plus for even subsets and a minus for odd ones. There are equally many of both: pick one fixed collision, and match each subset without it to the same subset with it. So the sum is 0. For m = 0, there is only the empty subset, and the sum is 1. This is **inclusion–exclusion**, as on [[cses-prime-multiples|Prime Multiples]].

#### Algorithm

Count these numbers from the grid:

| Name in the code | Meaning | Example 1 |
|---|---|---|
| `needA`, `needB` | missing letters | 3, 3 |
| `onB` | given Bs whose row and column both miss an A | 1 (row 4, column 1) |
| `onA` | given As whose row and column both miss a B | 0 |
| `freeRows`, `freeCols` | rows and columns without any letter | 2, 2 |

Now force i collisions of kind 1, j of kind 2, and `both` of kind 3:

1. Choose them: C(`onB`, i) · C(`onA`, j) ways. For kind 3, choose the rows, choose the columns, and pair them: C(`freeRows`, both) · C(`freeCols`, both) · both! ways.
2. The A placement now has i + both fixed letters. The others are free: (`needA` − i − both)! ways.
3. In the same way (`needB` − j − both)! ways for B.
4. Multiply everything, with the sign (−1)^(i + j + both), and add up.

#### Why it is correct

**The pairs without collisions are the completions.** The missing As go into rows and columns that miss an A, so each row and column gets exactly one. The same holds for B. Without collisions, no square has two letters.

**The forced collisions never disturb each other.** I need this so that the counts multiply. Look at the letters A that are fixed:

- The collisions of kind 1 are on given Bs. These are in different rows and different columns, by the guarantee.
- A collision of kind 3 is in a row and a column without any letter. A collision of kind 1 is in a row and a column with a B. So they never share a row or a column.
- Collisions of kind 3 are chosen in different rows and different columns.

So any choice fixes i + both letters A at squares that fit together, and the rest can be placed freely. For B the argument is the same.

#### Dry run

Example 1: `needA` = 3, `needB` = 3, `onB` = 1, `onA` = 0, `freeRows` = 2, `freeCols` = 2. So j is always 0.

| both | i | Ways to choose kind 3 | A: C(1, i) · (3 − i − both)! | B: (3 − both)! | Term | Sign | Sum |
|---|---|---|---|---|---|---|---|
| 0 | 0 | 1 | 6 | 6 | 36 | + | 36 |
| 0 | 1 | 1 | 2 | 6 | 12 | − | 24 |
| 1 | 0 | 2 · 2 · 1 = 4 | 2 | 2 | 16 | − | 8 |
| 1 | 1 | 4 | 1 | 2 | 8 | + | 16 |
| 2 | 0 | 1 · 1 · 2 = 2 | 1 | 1 | 2 | + | 18 |
| 2 | 1 | 2 | 1 | 1 | 2 | − | 16 |

The result is 16.

#### Java code

```java title="Approach 2: three kinds of collisions, three loops"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;

public class Main {
    static final long MOD = 1_000_000_007;

    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        int n = Integer.parseInt(in.readLine().trim());
        String[] grid = new String[n];
        boolean[] rowA = new boolean[n], rowB = new boolean[n], colA = new boolean[n], colB = new boolean[n];
        for (int r = 0; r < n; r++) {
            grid[r] = in.readLine().trim();
            for (int c = 0; c < n; c++) {
                if (grid[r].charAt(c) == 'A') rowA[r] = colA[c] = true;
                if (grid[r].charAt(c) == 'B') rowB[r] = colB[c] = true;
            }
        }

        int needA = 0, needB = 0;                   // letters that are still missing
        int freeRows = 0, freeCols = 0;             // rows and columns without any letter
        int onB = 0, onA = 0;                       // given Bs that a new A could hit, and the other way round
        for (int i = 0; i < n; i++) {
            if (!rowA[i]) needA++;
            if (!rowB[i]) needB++;
            if (!rowA[i] && !rowB[i]) freeRows++;
            if (!colA[i] && !colB[i]) freeCols++;
            for (int c = 0; c < n; c++) {
                char letter = grid[i].charAt(c);
                if (letter == 'B' && !rowA[i] && !colA[c]) onB++;
                if (letter == 'A' && !rowB[i] && !colB[c]) onA++;
            }
        }

        long[] fact = new long[n + 1];
        fact[0] = 1;
        for (int i = 1; i <= n; i++) fact[i] = fact[i - 1] * i % MOD;
        long[][] choose = new long[n + 1][n + 1];
        for (int a = 0; a <= n; a++) {
            choose[a][0] = 1;
            for (int b = 1; b <= a; b++) choose[a][b] = (choose[a - 1][b - 1] + choose[a - 1][b]) % MOD;
        }

        long answer = 0;
        for (int both = 0; both <= Math.min(freeRows, freeCols); both++) {
            long pairs = choose[freeRows][both] * choose[freeCols][both] % MOD * fact[both] % MOD;
            for (int i = 0; i <= onB; i++) {
                long waysA = choose[onB][i] * fact[needA - i - both] % MOD;
                for (int j = 0; j <= onA; j++) {
                    long waysB = choose[onA][j] * fact[needB - j - both] % MOD;
                    long term = pairs * waysA % MOD * waysB % MOD;
                    if ((both + i + j) % 2 == 0) answer = (answer + term) % MOD;
                    else answer = (answer + MOD - term) % MOD;
                }
            }
        }
        System.out.println(answer);
    }
}
```

#### Time complexity

**O(n² + r · x · y)**, where r is the smaller number of free rows and columns, x = `onB` and y = `onA`. The rows of the three kinds are different, so r + x + y ≤ n, and the product is at most about (n/3)³. For n = 500 with 166 given Bs and 166 given As, I counted 4,713,241 inner steps. So even the three loops fit. The part n² is for reading the grid and for the binomial coefficients.

#### Space complexity

**O(n²)** for the grid and the table of binomial coefficients, 501 · 501 numbers of 8 bytes, about 2 MB.

#### The bridge to the next approach

> "In the inner loop, one factor depends on i, another one on j, and the sign is a product too. For a fixed `both`, I multiply every number of A with every number of B, and add. That's the same as adding up both lists first and multiplying once."

### Approach 3: Two separate sums (recommended)

#### What I say out loud

> "I fix the number of collisions between new letters. Then the As only have to avoid the given Bs, and the Bs only have to avoid the given As. These are two independent small counts. So I write one helper for 'place some letters and avoid some given squares', and call it twice."

#### Intuition

```text
three loops, both = 1 in example 1       two sums, both = 1

  i = 0, j = 0:   4 * 2 * 2              A:  2 - 1 = 1
  i = 1, j = 0:  -4 * 1 * 2              B:  2
                  = 8                    4 * 1 * 2 = 8
```

Notice that the helper has a meaning of its own: 2 − 1 = 1 is the number of ways to place the two As that are left without hitting the given B. The mathematical rule behind it is the distributive law: the sum of all products uᵢ · vⱼ is (sum of uᵢ) · (sum of vⱼ).

#### Algorithm

1. Count the six numbers as in Approach 2.
2. `avoid(letters, given)` = sum over i of (−1)^i · C(given, i) · (letters − i)!.
3. For each number `both`: multiply the choices for kind 3 by `avoid(needA - both, onB)` and `avoid(needB - both, onA)`. Add it with the sign (−1)^both.

#### Why it is correct

It's the same sum as in Approach 2, with the terms in another order. Each term is a product of a part with only `both`, a part with i, and a part with j.

The factorial never gets a negative argument. The rows of the given Bs counted in `onB` miss an A, and the free rows miss an A, and these rows are different. So `onB + freeRows ≤ needA`. The same holds for `onA + freeRows ≤ needB`.

**Invariant:** after the round for `both`, `answer` is the signed sum over all choices with at most `both` forced collisions between new letters.

**The 25-second version:** "Place the missing As and Bs independently. A new A can hit a given B, a new B can hit a given A, or two new letters can meet in a square whose row and column are both empty. I use inclusion–exclusion over these collisions. If I force some of them, the letters left can be placed in a factorial number of ways. For a fixed number of meetings of new letters, the sums for A and B are independent, so I multiply two short sums."

#### Dry run

Example 1 again.

| both | Choices for kind 3 | `avoid` for A | `avoid` for B | Term | Sign | Answer |
|---|---|---|---|---|---|---|
| 0 | 1 | 3! − 2! = 4 | 3! = 6 | 24 | + | 24 |
| 1 | 4 | 2! − 1! = 1 | 2! = 2 | 8 | − | 16 |
| 2 | 2 | 1! − 0! = 0 | 1! = 1 | 0 | + | 16 |

The first line can be checked by hand: 4 of the 6 placements of A don't use row 4, column 1.

#### Java code

```java title="Approach 3: two separate sums (recommended)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;

public class Main {
    static final long MOD = 1_000_000_007;

    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        int n = Integer.parseInt(in.readLine().trim());
        String[] grid = new String[n];
        boolean[] rowA = new boolean[n], rowB = new boolean[n], colA = new boolean[n], colB = new boolean[n];
        for (int r = 0; r < n; r++) {
            grid[r] = in.readLine().trim();
            for (int c = 0; c < n; c++) {
                if (grid[r].charAt(c) == 'A') rowA[r] = colA[c] = true;
                if (grid[r].charAt(c) == 'B') rowB[r] = colB[c] = true;
            }
        }

        int needA = 0, needB = 0;                   // letters that are still missing
        int freeRows = 0, freeCols = 0;             // rows and columns without any letter
        int onB = 0, onA = 0;                       // given Bs that a new A could hit, and the other way round
        for (int i = 0; i < n; i++) {
            if (!rowA[i]) needA++;
            if (!rowB[i]) needB++;
            if (!rowA[i] && !rowB[i]) freeRows++;
            if (!colA[i] && !colB[i]) freeCols++;
            for (int c = 0; c < n; c++) {
                char letter = grid[i].charAt(c);
                if (letter == 'B' && !rowA[i] && !colA[c]) onB++;
                if (letter == 'A' && !rowB[i] && !colB[c]) onA++;
            }
        }

        long[] fact = new long[n + 1];
        fact[0] = 1;
        for (int i = 1; i <= n; i++) fact[i] = fact[i - 1] * i % MOD;
        long[][] choose = new long[n + 1][n + 1];
        for (int a = 0; a <= n; a++) {
            choose[a][0] = 1;
            for (int b = 1; b <= a; b++) choose[a][b] = (choose[a - 1][b - 1] + choose[a - 1][b]) % MOD;
        }

        long answer = 0;
        for (int both = 0; both <= Math.min(freeRows, freeCols); both++) {
            long pairs = choose[freeRows][both] * choose[freeCols][both] % MOD * fact[both] % MOD;
            long waysA = avoid(needA - both, onB, choose, fact);
            long waysB = avoid(needB - both, onA, choose, fact);
            long term = pairs * waysA % MOD * waysB % MOD;
            if (both % 2 == 0) answer = (answer + term) % MOD;
            else answer = (answer + MOD - term) % MOD;
        }
        System.out.println(answer);
    }

    /** Orders of "letters" new letters in which none of them is on one of the "given" occupied cells. */
    static long avoid(int letters, int given, long[][] choose, long[] fact) {
        long ways = 0;
        for (int i = 0; i <= given; i++) {
            long term = choose[given][i] * fact[letters - i] % MOD;
            if (i % 2 == 0) ways = (ways + term) % MOD;
            else ways = (ways + MOD - term) % MOD;
        }
        return ways;
    }
}
```

#### Time complexity

**O(n²).** Reading the grid, counting, and the table of binomial coefficients cost O(n²) each. The final loop makes at most n + 1 rounds with two sums of at most n + 1 terms.

#### Space complexity

**O(n²)** for the grid and the binomial coefficients. With factorials and inverse factorials, the second table would shrink to O(n).

## 5. Comparison table

n = side of the grid, r = the smaller number of free rows and free columns, x and y = given letters that a new letter could hit. Nothing here depends on chance.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Fill the grid row by row (too slow) | O((n!)² · n²) | O((n!)² · n²) | O(n²) |
| 2. Three kinds of collisions, three loops | O(n² + r · x · y) | O(n³) | O(n²) |
| 3. Two separate sums (recommended) | O(n²) | O(n²) | O(n²) |

The first line is a rough upper bound.

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Fill the grid row by row (too slow) | Can print the grids, needs no theory | Ends at about n = 7 | To test the formula |
| 2. Three kinds of collisions, three loops | One formula, written down directly | One long line with many factors | A correct answer for this limit, and the first version in an interview |
| 3. Two separate sums (recommended) | Shorter, and each part has a meaning | One more step of reasoning | The answer |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 3. If you have written Approach 2 first, that's fine too: its time is good enough for n = 500. Mention that the sums can be split.

**Is it optimal?** For this input, yes up to a constant factor: in the worst case, a correct program must look at essentially every square, since a letter could be anywhere. That's n² squares. So O(n²) can't be beaten.

**When another one is better in practice:** Approach 1 if somebody wants to see the grids themselves and n is tiny.

**Where to stop:** after Approach 3. Reading the input now costs as much as everything else.

## 7. Interview script: code it and test it

### What I say while coding

> "I read the grid and note for each row and column whether it has an A and a B. I need all four arrays complete before I can classify a letter, so I count in a second pass."

> "`freeRows` are rows with neither letter. `needA` counts the rows without an A."

> "For a given B, I check two things: its row misses an A, and its column misses an A. If one of them already has its A, no new A comes here."

> "Pascal's triangle is enough, since n is 500."

> "`avoid` subtracts and adds in turn. I add MOD before the remainder, to stay positive."

> "The loop for `both` ends at the smaller of `freeRows` and `freeCols`."

### Testing out loud

**A normal case, example 1:** 24 − 8 + 0 = 16. Correct.

**Example 2:** the numbers are `needA` = 2, `needB` = 2, one free row (2), one free column (3), `onB` = 1, `onA` = 1. For `both` = 0: (2! − 1!) · (2! − 1!) = 1. For `both` = 1: (1! − 0!)² = 0. The answer is 1. Correct.

**The empty grid, n = 2:** 1 · 2 · 2 = 4, minus 4 · 1 · 1 = 4, plus 2 · 1 · 1 = 2. The answer is 2. Correct: `AB` / `BA` and `BA` / `AB`.

**A full grid, `AB` / `BA`:** everything is 0. One round: 1 · 0! · 0! = 1. Correct.

**No solution, `A.` / `.B`:** `needA` = 1 and `onB` = 1, so `avoid` is 1! − 0! = 0. The answer is 0. Correct.

**All As given on the diagonal, n = 3, no B:** `needA` = 0, `needB` = 3, `onA` = 3. `avoid(3, 3)` = 6 − 6 + 3 − 1 = 2. The answer is 2. These are the derangements of three things, see [[cses-christmas-party|Christmas Party]]. Correct.

**A given letter that can't be hit:** the stored official test has 9 given letters. Only row 5 misses an A. It has a B in column 5, but this column already has its A, so no new A can come there. The program finds `needA` = 1, `needB` = 0, `onB` = `onA` = 0 and prints 1. Correct.

**The largest grid, n = 500, empty:** it prints 198353194. My tests check it with a formula: n! times the number of derangements of n things.

**Official tests:** the site stores only 1 of the 6 CSES tests, the one with n = 5 above. All three approaches pass it. So for this page, my own tests carry the weight: they compare all legal starting grids up to n = 4 with a full list.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 4 min | One letter per square, empty squares remain, answer 0 |
| Only the As | 4 min | needA! placements, the same for B |
| Kinds of collisions | 8 min | Three kinds, and in which squares they are possible |
| The formula | 9 min | Signs, forced letters, why they fit together |
| Code | 9 min | Two passes over the grid, helper, one loop |
| Test | 5 min | Example 1, empty 2 × 2, a grid with answer 0 |
| Follow-ups | 6 min | Third letter, empty grid |

**Where the time should go:** into the kinds of collisions. A forgotten kind or a wrong condition ruins everything after it.

**If you get stuck:**

1. Solve the empty grid first. There is only one kind of collision.
2. Then give all letters A and no B. There is again only one kind.
3. Then mix. Ask for each kind which rows and columns it can use, and whether two kinds can share one.

## 9. Interviewer challenges

### About the collisions

#### Why must both the row and the column of a given B miss an A?

**What they are testing:** the exact condition for kind 1.

**How to reason:** ask what the new A in this square would mean.

**What I say:** "A new A is only placed in a row without an A and in a column without an A. So the square of the B is only a possible target if both conditions hold. If I check only the row, I subtract collisions that can't happen."

**Nuance:** with only the row check, example 1 gives 12 instead of 16 (I ran it). The A in row 5 is then counted as a target, although its column already has a B.

#### Two collisions could want the same row. Isn't your product wrong then?

**What they are testing:** whether you proved that the forced choices are compatible.

**How to reason:** go through the pairs of kinds.

**What I say:** "Two of kind 1 are on two given Bs, and those are in different rows and columns. Kind 3 needs a row without any letter, and kind 1 needs a row with a B, so they can't meet. Kind 1 and kind 2 concern different placements: one fixes an A, the other one fixes a B. So all chosen collisions can happen together."

**Nuance:** this uses the guarantee that the start has at most one B per row and column. Without it, the count of the choices would be wrong.

#### Could a new A and a new B meet in a square that isn't in a free row and a free column?

**What they are testing:** completeness of the third kind.

**How to reason:** collect what both letters need.

**What I say:** "The A needs a row and a column without an A, the B needs a row and a column without a B. So the row has neither letter, and the column has neither letter. And such a square is empty automatically, because a letter in it would be a letter in the row."

**Nuance:** that's why I count free rows and free columns, and multiply. I never have to look at single empty squares.

### About the calculation

#### The two sums are multiplied. Why is that allowed?

**What they are testing:** the step from three loops to two.

**How to reason:** look for a term in which i and j occur together.

**What I say:** "For a fixed number of meetings, the term is a product of something with i and something with j, and the sign splits too: (−1)^(i + j) = (−1)^i · (−1)^j. Adding all products of two lists is the same as multiplying the two sums. In words: after the meetings are fixed, the As and the Bs don't influence each other."

**Nuance:** I can't split off `both` in the same way, because it appears in both factorials.

#### How did you test it, with so few official tests?

**What they are testing:** judgement about evidence.

**How to reason:** find small cases that are complete, and large ones with a known value.

**What I say:** "For n up to 4, I go through all legal starting grids and compare with a list of all complete grids. For large n, there are cases with a known answer. The empty grid gives n! times the number of derangements. With k given Bs and no A, the answer is (n − k)! times the number of derangements, because the first formula treats all placements of B equally."

**Nuance:** small complete tests are especially good here, since all three kinds of collisions already appear for n = 3.

## 10. Follow-up questions the interviewer might ask

**"The grid is empty. Is there a shorter formula?"**
Yes. Place the Bs in n! ways. Then the A of each row must avoid the B of its row, which is a derangement: n! · D(n). O(n) time and O(1) space. For n = 2, 3, 4 this gives 2 · 1, 6 · 2, 24 · 9 = 216.

**"Only the As are missing, and some squares are blocked, at most one in each row and column."**
That's the helper alone: `avoid(needA, blocked)`, where only blocked squares count whose row and column miss an A. O(n) time after reading.

**"Any set of blocked squares, not only one per row."**
Then the forced collisions can share rows, and the product formula fails. Counting such placements for any set of squares is known as a hard problem (the permanent of a 0-1 matrix). For small n, use a table over sets of columns, as on [[cses-hamiltonian-flights|Hamiltonian Flights]]: O(n · 2^n) time, O(2^n) space.

**"Add a third letter C with the same rules."**
Then there are collisions between A and B, A and C, and B and C, and they can share squares and rows. The simple product doesn't work any more. For small n, I'd use backtracking. I don't know a formula as short as this one.

**"What if n is 100,000 and only the given letters are listed?"**
The six numbers can be counted in O(number of letters). The rest is a sum over `both` of products of `avoid` values. All values of `avoid` for one letter together are a convolution of two lists, so a fast polynomial multiplication gives them at once, see [[cses-apples-and-bananas|Apples and Bananas]]. O(n log n) time, O(n) space.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Forgetting the collisions with given letters.** Then example 1 gives `22` and example 2 gives `3` (verified).
- **Forgetting that two new letters can meet.** Then example 1 gives `24`, and the empty 2 × 2 grid gives `4` (verified).
- **Checking only the row of a given letter.** Example 1 gives `12` (verified).
- **Counting free rows, but not choosing columns.** Without C(freeCols, both), example 1 gives `20` (verified).
- **Forgetting to pair rows with columns.** Without `both!`, example 1 still gives 16, by luck: the only term it changes is 0. The empty 3 × 3 grid gives `8` instead of `12` (verified).

### Implementation mistakes

> [!MISTAKE] Not removing the forced letters from the factorial
> A letter that is fixed by a collision can't be placed again. With `needA` and `needB` instead of `needA - both` and `needB - both`, example 1 prints `999999983` (verified). That's −24 as a remainder.

- **Counting in the first pass.** While reading row r, the rows below aren't known yet. A column may still get its A. Classify the letters after reading everything.
- **All signs positive.** With only plus signs in the final loop, example 1 gives `32` (verified).
- **Counting every given letter.** Without the two conditions, `letters - i` becomes negative, and the program stops with an `ArrayIndexOutOfBoundsException` on example 1 (verified).
- **Undoing a given letter in Approach 1.** Only letters that the program placed may be removed from `hasA` and `hasB`.

## 12. Pattern recognition

**The pattern:** two arrangements that are easy one by one, and that may not collide. Count all pairs, list the kinds of collisions, force some, and use signs.

**Signals in the problem statement:**

- "Exactly one per row and column": a placement is a permutation.
- Two such conditions at the same time, linked by "one letter per square".
- The given letters are few per row, so forced choices can't disturb each other.

**Related problems in this list:**

- [[cses-christmas-party|Christmas Party]]: one permutation that avoids one square per row.
- [[cses-counting-reorders|Counting Reorders]]: signs for glued neighbours.
- [[cses-counting-sequences|Counting Sequences]]: signs for missing values.
- [[cses-prime-multiples|Prime Multiples]]: inclusion–exclusion from the beginning.
- [[cses-counting-bishops|Counting Bishops]]: two independent parts, multiplied at the end.
- [[nc-n-queens-ii|N-Queens II]]: the same backtracking, row by row.

**Takeaway:** before you write a formula, list every kind of collision, and the rows and columns in which it is possible. If the kinds can't share a row or a column, the choices multiply.

## 13. 60-second revision card

**Key insight:** place As and Bs independently and correct for collisions: new A on given B, new B on given A, and new A with new B in a free row and a free column.

**Invariant:** after round `both`, `answer` is the signed sum over all choices with at most `both` forced meetings of new letters.

**Complexity:** O(n²) time, O(n²) space.

**Code skeleton:**

```java title="Grid Completion, compact"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;

public class Main {
    static final long P = 1_000_000_007;

    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        int n = Integer.parseInt(in.readLine().trim()), needA = n, needB = n, rows = 0, cols = 0, onA = 0, onB = 0;
        String[] g = new String[n];
        boolean[] ra = new boolean[n], rb = new boolean[n], ca = new boolean[n], cb = new boolean[n];
        for (int r = 0; r < n; r++) {
            g[r] = in.readLine().trim();
            int a = g[r].indexOf('A'), b = g[r].indexOf('B');
            if (a >= 0) { ra[r] = ca[a] = true; needA--; }
            if (b >= 0) { rb[r] = cb[b] = true; needB--; }
        }
        for (int r = 0; r < n; r++) {
            int a = g[r].indexOf('A'), b = g[r].indexOf('B');
            if (!ra[r] && !rb[r]) rows++;
            if (!ca[r] && !cb[r]) cols++;
            if (b >= 0 && a < 0 && !ca[b]) onB++;       // a new A could hit this B
            if (a >= 0 && b < 0 && !cb[a]) onA++;       // a new B could hit this A
        }
        long[] f = new long[n + 1];
        long[][] c = new long[n + 1][n + 1];
        f[0] = 1;
        for (int i = 0; i <= n; i++) {
            if (i > 0) f[i] = f[i - 1] * i % P;
            c[i][0] = 1;
            for (int j = 1; j <= i; j++) c[i][j] = (c[i - 1][j - 1] + c[i - 1][j]) % P;
        }
        long answer = 0;
        for (int t = 0; t <= Math.min(rows, cols); t++) {
            long term = c[rows][t] * c[cols][t] % P * f[t] % P
                    * avoid(needA - t, onB, c, f) % P * avoid(needB - t, onA, c, f) % P;
            answer = (answer + (t % 2 == 0 ? term : P - term)) % P;
        }
        System.out.println(answer);
    }

    static long avoid(int letters, int given, long[][] c, long[] f) {
        long ways = 0;
        for (int i = 0; i <= given; i++) {
            long term = c[given][i] * f[letters - i] % P;
            ways = (ways + (i % 2 == 0 ? term : P - term)) % P;
        }
        return ways;
    }
}
```

**Main traps:**

- A given letter counts only if its row *and* its column miss the other letter.
- `both!` for pairing rows with columns.
- The forced letters are taken out of both factorials.

**What to say in one breath:** "The missing As can be placed in a factorial number of ways, the Bs too. Collisions are possible on given letters whose row and column miss the other letter, and in squares with a free row and a free column. I use inclusion–exclusion. For a fixed number of meetings of new letters, the sum for A and the sum for B are independent, so I multiply them."
