---
problemId: cses-system-of-linear-equations
title: System of Linear Equations
source: cses
sourceUrl: https://cses.fi/problemset/task/3154
difficulty: hard
patterns: [mathematics, gaussian-elimination, modular-arithmetic, matrix]
relatedLessons: [a2-matrix, a1-time-complexity, a1-recursion, a14-manual-testing]
companies: []
timeToSolve: 45
---

## 1. Problem restatement

You get n linear equations with m unknowns x₁ to x_m. In each equation, every unknown is multiplied by a given coefficient, and the sum has to equal a given right side. All calculations are done modulo the prime 10^9 + 7. So two numbers count as equal if they have the same remainder. Print any values for the unknowns that satisfy all equations. Each value must be from 0 to 10^9 + 6. If there is no solution, print only -1.

**Example 1** (the CSES example)

```text
Input            Meaning                       Output
3 3
2 0 1 7          2·x₁        +   x₃ = 7        2 1000000006 3
1 2 0 0            x₁ + 2·x₂        = 0
1 3 1 2            x₁ + 3·x₂ +   x₃ = 2
```

Why: 2·2 + 3 = 7. The number 1000000006 behaves like −1, because adding 1 gives 10^9 + 7, which has the remainder 0. So 2 − 2 = 0 and 2 − 3 + 3 = 2.

**Example 2** (an extra example)

```text
Input            Meaning                       Output
2 3
0 2 4 6                2·x₂ + 4·x₃ = 6         3 3 0
1 1 1 6            x₁ +  x₂ +   x₃ = 6
```

There are three unknowns and only two equations. Many answers are right, for example also `4 1 1`: 2 + 4 = 6 and 4 + 1 + 1 = 6.

**Example 3** (an extra example)

- Input: `2 2`, then `1 2 2` and `1 2 3`
- Output: `-1`
- Why: both left sides are x₁ + 2·x₂. It can't be 2 and 3 at the same time.

**What the problem statement guarantees**

- 1 ≤ n, m ≤ 500.
- All coefficients and right sides are from 0 to 10^9 + 6.
- Any valid solution is accepted.
- Time limit: 1 second (memory limit 512 MB).

## 2. Practice first: try it before reading on

If you have not solved this yet, stop here and try. You know the method from school, for two or three unknowns. The work is to turn it into steps that never fail.

**How to practise**

1. Set a timer for 45 minutes and talk out loud.
2. Solve Example 1 on paper, with fractions if you need them. Write down what you do in each step.
3. Ask what can go wrong: a coefficient that is 0, an equation that says nothing new, two equations that disagree, an unknown that nobody determines.
4. Think about how to divide when only remainders are known.
5. Write the program and put its output into the equations.

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> If you add a multiple of one equation to another one, the set of solutions stays the same. How can you use this to make an unknown disappear from all equations but one?

> [!HINT] Hint 2: the kind of tool you need
> This is Gaussian elimination. Go through the unknowns from left to right. For each one, find a row that contains it, and use that row to remove it from the others. Dividing by a modulo a prime p means multiplying by a^(p − 2).

> [!HINT] Hint 3: almost the whole plan
> Keep a counter `rank` for the finished rows. For column c, look for a row from `rank` on with a coefficient other than 0. If there is none, the unknown is free, and you go to the next column with the same `rank`. Otherwise swap that row to the place `rank`, divide it by its coefficient, and subtract multiples of it from all other rows, so that column c becomes 0 there. In the end, a row after `rank` with a right side other than 0 means -1. If there is none, set the free unknowns to 0 and read off the others from the right sides.

**Check yourself before revealing the walkthrough**

- [ ] Example 2 works, although its first coefficient is 0
- [ ] Example 3 gives -1
- [ ] `2 3`, `1 2 1 4`, `2 4 3 9` works, although x₂ is not determined
- [ ] No output is negative
- [ ] I can say how many multiplications there are for n = m = 500

## 3. Interview script: understand the problem (≈4 min)

**Me:** All sums are taken modulo 10^9 + 7. So a solution consists of remainders, and there are no fractions in the output?

**Interviewer:** Right. Whole numbers from 0 to 10^9 + 6.

**Me:** Let me solve a small one to see the steps. Say x + y = 10 and x − y = 4.

```text
x + y = 10
x - y =  4        subtract the first one:   -2y = -6
                  divide by -2:               y = 3
                  put it into the first one:  x = 7
```

**Me:** I used three kinds of steps: subtract one equation from another, divide an equation by a number, and put a known value in. The division is the problem. What is 1/2 modulo a prime?

**Interviewer:** What property should it have?

**Me:** Times 2 it must give 1. 500,000,004 · 2 = 1,000,000,008, and that has the remainder 1. So 500,000,004 plays the role of 1/2. As the modulus is a prime, every number except 0 has such a partner. It's called the **inverse**.

**Interviewer:** Good. Can n be different from m?

**Me:** The limits allow it. With fewer equations than unknowns, some unknowns may stay undetermined. With more, some equations may be useless or contradict others. And even with n = m, both can happen, for example if one equation is the double of another one.

**Interviewer:** What do you print if there are many solutions?

**Me:** Any one of them. I'd choose 0 for everything that isn't determined.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| n, m ≤ 500 | An algorithm with n · n · m = 1.25 · 10^8 steps is possible, but not more. |
| Values from 0 to 10^9 + 6 | A product is below about 10^18. That fits into a `long`, so I reduce after each product. |
| The modulus 10^9 + 7 is a prime | Every number except 0 can be divided by. |
| Time limit 1 s | Up to 250,500 numbers are read, so `Scanner` is a bad idea. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| Any valid solution is accepted | Undetermined unknowns get 0. The tests must check the equations. |
| -1 only if there is no solution at all | Few equations are no reason for -1. Only a contradiction is. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| A row can consist of zeros only | The limits allow it. `0 = 0` says nothing, and `0 = 5` is a contradiction. |
| The calculations are exact | With remainders there are no rounding errors, unlike with `double`. |

### Edge cases I will keep in mind

- The first coefficient is 0, so rows must be swapped (Example 2).
- Two equations that contradict each other (Example 3).
- An undetermined unknown in the middle: `1 2 1 4` and `2 4 3 9`.
- Equations that repeat each other: `1 2 3`, `2 4 6`, `3 6 9`.
- One equation and one unknown: `3 1`, `0 0` and `0 5`.
- n = m = 500 with random numbers.

## 4. Think out loud: from first idea to best solution

> "Could I try all values? Each unknown has 10^9 + 7 of them. With only two unknowns that's 10^18 combinations, so this isn't even useful for tiny inputs. I need the method from school: remove one unknown after the other. First I do it exactly as on paper, with a new system for each step. Then I look at what is wasted."

### Approach 1: Remove one unknown, write down a smaller system (much copying)

#### What I say out loud

> "I pick an equation that contains the last unknown, and solve it for this unknown. I put that into all other equations. Now I have one equation and one unknown less. I solve the smaller system in the same way. When I have its solution, I compute the unknown that I removed."

#### Intuition

A problem is reduced to a smaller problem of the same kind. That's a [[a1-recursion|recursion]]. For Example 1:

```mermaid title="Example 1: three systems, each one smaller (1000000006 is written as -1)"
flowchart TD
    A["2x1 + x3 = 7, x1 + 2x2 = 0, x1 + 3x2 + x3 = 2"] -->|"remove x3 with the third equation"| B["x1 - 3x2 = 5, x1 + 2x2 = 0"]
    B -->|"remove x2 with the second equation"| C["5/2 x1 = 5"]
    C -->|"remove x1"| D["nothing left: solvable"]
    D -->|"x1 = 2"| E["x2 = (0 - 2) / 2 = -1"]
    E --> F["x3 = 2 - 2 + 3 = 3"]
```

Notice the two directions: on the way down, unknowns disappear. On the way back, their values are computed from the values that are already known.

**Dividing modulo a prime.** The program needs 1/a. By Fermat's little theorem, a^(P − 1) has the remainder 1 for every a that isn't a multiple of the prime P. So a · a^(P − 2) has the remainder 1, and a^(P − 2) is the inverse of a. The power is computed by squaring again and again, in about 30 rounds. [[cses-exponentiation|Exponentiation]] is about that.

#### Algorithm

`substitute(equations, m)`:

1. If m is 0, all equations say `0 = right side`. If one of them has a right side other than 0, there is no solution. Otherwise the empty solution is right.
2. Look for an equation that contains the last unknown.
3. If there is none, drop this unknown and solve the rest. Set the unknown to 0.
4. Otherwise subtract the right multiple of the chosen equation from every other equation, so that the last unknown disappears. Solve the smaller system.
5. Put its solution into the chosen equation, and compute the last unknown.

#### Why it is correct

Adding a multiple of one equation to another one doesn't change the set of solutions, because the step can be undone by subtracting it again. So the system has the same solutions as "the smaller system and the chosen equation". Every solution of the smaller system can be extended: the chosen equation has a coefficient other than 0 at the last unknown, so there is exactly one fitting value. And if the smaller system has no solution, the larger one has none.

If no equation contains the last unknown, its value plays no role, and 0 is as good as any other value.

#### Dry run

Example 1. Large numbers are shown as −1 or −3, which have the same remainder.

| m | Equations (right side last) | What happens |
|---|---|---|
| 3 | `2 0 1 7`, `1 2 0 0`, `1 3 1 2` | choose the third one for x₃, subtract it from the first |
| 2 | `1 -3 5`, `1 2 0` | choose the second one for x₂, add 3/2 of it to the first |
| 1 | `500000006 5` | 500000006 is 5/2; choose it for x₁ |
| 0 | none | solvable |
| 1 | | x₁ = 5 / (5/2) = 2 |
| 2 | | x₂ = (0 − 2) / 2 = −1, so 1000000006 |
| 3 | | x₃ = 2 − 2 − 3 · (−1) = 3 |

The output is `2 1000000006 3`.

#### Java code

```java title="Approach 1: remove one unknown, write down a smaller system"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    static final long P = 1_000_000_007;

    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in), m = read(in);
        long[][] rows = new long[n][m + 1];                 // coefficients, and the right side at place m
        for (long[] row : rows) for (int j = 0; j <= m; j++) row[j] = read(in);

        long[] x = substitute(rows, m);
        StringBuilder out = new StringBuilder();
        if (x == null) out.append(-1);
        else for (long value : x) out.append(value).append(' ');
        System.out.println(out);
    }

    /** Solves equations with m unknowns, or returns null. Place m of each equation is its right side. */
    static long[] substitute(long[][] equations, int m) {
        if (m == 0) {                                       // only "0 = right side" is left
            for (long[] e : equations) if (e[0] != 0) return null;
            return new long[0];
        }
        int last = m - 1, chosen = -1;                      // the unknown that disappears now
        for (int i = 0; i < equations.length; i++) if (equations[i][last] != 0) chosen = i;

        long[][] smaller = new long[chosen < 0 ? equations.length : equations.length - 1][m];
        long divide = chosen < 0 ? 0 : inverse(equations[chosen][last]);
        int size = 0;
        for (int i = 0; i < equations.length; i++) {
            if (i == chosen) continue;
            long[] from = equations[i], to = smaller[size++];
            long factor = chosen < 0 ? 0 : (P - from[last] * divide % P) % P;
            for (int j = 0; j < last; j++) to[j] = chosen < 0 ? from[j] : (from[j] + factor * equations[chosen][j]) % P;
            to[last] = chosen < 0 ? from[m] : (from[m] + factor * equations[chosen][m]) % P;
        }

        long[] rest = substitute(smaller, last);
        if (rest == null) return null;
        long[] x = new long[m];                             // x[last] stays 0 if no equation contains it
        System.arraycopy(rest, 0, x, 0, last);
        if (chosen >= 0) {
            long right = equations[chosen][m];
            for (int j = 0; j < last; j++) right = (right + (P - x[j]) * equations[chosen][j]) % P;
            x[last] = right * divide % P;
        }
        return x;
    }

    /** 1 / a modulo P, computed as a^(P - 2). */
    static long inverse(long a) {
        long result = 1;
        for (long e = P - 2; e > 0; e /= 2) {
            if (e % 2 == 1) result = result * a % P;
            a = a * a % P;
        }
        return result;
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

#### Time complexity

**O(n · m · min(n, m)).** Each level goes through the whole system, which has at most n rows with m + 1 numbers. A level that chooses an equation also makes the system one row smaller. After at most min(n, m) such levels no rows are left. The other levels only copy, and there are at most m of them, so the bound is O(n · m · m) if nearly all unknowns are missing. For n = m = 500 with random numbers, the levels write about 42 million numbers.

#### Space complexity

**O(n · m · m)** in the worst case, because the copies of all levels exist at the same time. For n = m = 500 these are 500 · 501 · 502 / 3, about 41.9 million `long` values, or 335 MB. With a limit of 300 MB for Java's memory, my run ended with an `OutOfMemoryError`. With 400 MB it finished. The recursion is at most 501 calls deep, which is harmless.

#### The bridge to the next approach

> "The time is good. The problem is the memory: each level writes a new system, although the old one is needed only for the chosen equation. If I work in one array, I can keep the chosen equations at the top and go on with the rows below. Nothing is copied. And instead of a recursion I use two loops: one down, one back."

### Approach 2: Steps in one array, then back from the last unknown

#### What I say out loud

> "I go through the columns from left to right. For each column I pick a row that has something other than 0 there, called the pivot row. I swap it to the top of the unfinished rows and clear the column below it. In the end the system looks like a staircase. Then I compute the unknowns from the last one to the first one."

#### Intuition

This is **[[a2-matrix|matrix]]** work called **Gaussian elimination**. The leading coefficient of a finished row is the **pivot**, and the number of finished rows is the **rank**.

```text
 before                after the staircase        P = pivot, not 0
 * * * * | *           P * * * | *                * = any number
 * * * * | *           0 P * * | *
 * * * * | *           0 0 0 P | *                third unknown: no pivot
 * * * * | *           0 0 0 0 | r                0 = r
```

Notice three things. Each step begins further to the right than the one above. A column without a pivot makes a longer step, and its unknown is free. And the last row has only zeros on the left side. If r isn't 0, there is no solution.

#### Algorithm

1. `rank` = 0. For each column c from left to right, while rows are left:
2. Find the first row r ≥ `rank` with `rows[r][c]` ≠ 0. If there is none, the unknown is free. Go on with the next column and the same `rank`.
3. Swap the rows r and `rank`. For each row i below, add the multiple of the pivot row that makes `rows[i][c]` zero.
4. Remember c as the column of this row, and raise `rank`.
5. If a row from `rank` on has a right side other than 0, there is no solution.
6. Set all unknowns to 0. For the finished rows from the last to the first: move the known part to the right side, and divide by the pivot.

#### Why it is correct

**The solutions stay the same.** Swapping rows and adding multiples of one row to another can both be undone.

**The rows below are empty.** When a column is finished, all rows from `rank` on have a 0 there: either they had one, or they were cleared. Later steps add only multiples of rows that also have 0 there. So in the end the rows from `rank` on have zeros in all columns. If the loop stops early because `rank` is n, there are no such rows.

**Back substitution works.** Row r contains only its own pivot unknown and unknowns further to the right. These are free ones, which are 0, or pivots of later rows, which are already computed. So the pivot unknown is the only one missing, and its coefficient isn't 0.

#### Dry run

Example 1. The first step subtracts 1/2 of the first row. I write the fractions next to the numbers that the program holds.

| Step | Row 1 | Row 2 | Row 3 |
|---|---|---|---|
| Start | `2 0 1 7` | `1 2 0 0` | `1 3 1 2` |
| Column 1, pivot 2 | `2 0 1 7` | `0 2 500000003 500000000`, so 0, 2, −1/2, −7/2 | `0 3 500000004 500000002`, so 0, 3, 1/2, −3/2 |
| Column 2, pivot 2 | `2 0 1 7` | as before | `0 0 250000003 750000009`, so 0, 0, 5/4, 15/4 |
| Column 3 | as before | as before | pivot 5/4, nothing below |

Then backwards:

| Unknown | Right side minus known part | Divided by the pivot |
|---|---|---|
| x₃ | 750000009, so 15/4 | 3 |
| x₂ | −7/2 + 3/2 = −2, stored as 1000000005 | −1, stored as 1000000006 |
| x₁ | 7 − 3 = 4 | 2 |

The output is `2 1000000006 3`.

#### Java code

```java title="Approach 2: steps in one array, then back from the last unknown"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    static final long P = 1_000_000_007;

    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in), m = read(in);
        long[][] rows = new long[n][m + 1];                 // coefficients, and the right side at place m
        for (long[] row : rows) for (int j = 0; j <= m; j++) row[j] = read(in);

        long[] x = solve(rows, m);
        StringBuilder out = new StringBuilder();
        if (x == null) out.append(-1);
        else for (long value : x) out.append(value).append(' ');
        System.out.println(out);
    }

    /** Steps first, then the unknowns from the last one to the first one. Returns null if there is no solution. */
    static long[] solve(long[][] rows, int m) {
        int n = rows.length, rank = 0;                      // rank = number of finished rows
        int[] column = new int[Math.min(n, m)];             // column[r] = the unknown that row r will give
        long[] divide = new long[Math.min(n, m)];
        for (int c = 0; c < m && rank < n; c++) {
            int r = rank;
            while (r < n && rows[r][c] == 0) r++;
            if (r == n) continue;                           // no pivot: this unknown is free
            long[] pivot = rows[r];
            rows[r] = rows[rank];
            rows[rank] = pivot;
            divide[rank] = inverse(pivot[c]);
            for (int i = rank + 1; i < n; i++) {
                if (rows[i][c] != 0) addMultiple(rows[i], pivot, P - rows[i][c] * divide[rank] % P, c);
            }
            column[rank++] = c;
        }
        for (int i = rank; i < n; i++) if (rows[i][m] != 0) return null;    // 0 = something else

        long[] x = new long[m];                             // free unknowns stay 0
        for (int r = rank - 1; r >= 0; r--) {
            long right = rows[r][m];
            for (int j = column[r] + 1; j < m; j++) right = (right + (P - x[j]) * rows[r][j]) % P;
            x[column[r]] = right * divide[r] % P;
        }
        return x;
    }

    /** row += factor * pivot, from place `from` on. */
    static void addMultiple(long[] row, long[] pivot, long factor, int from) {
        for (int j = from; j < row.length; j++) row[j] = (row[j] + factor * pivot[j]) % P;
    }

    /** 1 / a modulo P, computed as a^(P - 2). */
    static long inverse(long a) {
        long result = 1;
        for (long e = P - 2; e > 0; e /= 2) {
            if (e % 2 == 1) result = result * a % P;
            a = a * a % P;
        }
        return result;
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

`P - value` stands for the negative number. In this way nothing ever becomes negative. The largest intermediate value is below 10^9 + 7 + (10^9 + 7)², about 10^18, and a `long` holds up to 9.2 · 10^18.

#### Time complexity

**O(n · m · min(n, m)).** There are at most min(n, m) pivots. Each one changes at most n rows with at most m + 1 places. As the rest gets smaller, about a third of 500³ is left for n = m = 500: I counted 41,916,000 multiplications in the two inner loops, for random numbers.

#### Space complexity

**O(min(n, m))** besides the array with the input, which is overwritten. The array has 500 · 501 `long` values, 2 MB.

#### The bridge to the next approach

> "This is fast and small. But it has two phases with different loops, and the second one is easy to get wrong, with columns, free unknowns and the order. Why do I need it? Because a pivot row still contains later unknowns. If I clear each column above the pivot too, and not only below, then every finished row contains only its own unknown and free ones. Then the answer is on the right side already."

### Approach 3: Clear the column in all rows (recommended)

#### What I say out loud

> "I do the same, with two changes. I divide the pivot row by its pivot, so that the pivot is 1. And I clear the column in all other rows, above and below. In the end, each pivot unknown is equal to the right side of its row, if the free ones are 0. This is called Gauss–Jordan elimination."

#### Intuition

```text
 staircase             after clearing above too
 P * * * | *           1 0 * 0 | b1        x1 = b1   (x3 is free, so 0)
 0 P * * | *           0 1 * 0 | b2        x2 = b2
 0 0 0 P | *           0 0 0 1 | b3        x4 = b3
 0 0 0 0 | r           0 0 0 0 | r         must be 0
```

Notice the third column. It has no pivot, so it can't be cleared. But its unknown is set to 0, so the numbers in that column don't matter.

With Example 2, where a swap is needed:

```text
0 2 4 | 6      swap       1 1 1 | 6     clear      1 1 1 | 6
1 1 1 | 6     ------>     0 2 4 | 6    column 1    0 2 4 | 6

               row 2 : 2  1 1 1 | 6     clear      1 0 -1 | 3    x1 = 3
              ------>     0 1 2 | 3    column 2    0 1  2 | 3    x2 = 3
                                                                 x3 = 0
```

#### Algorithm

1. `rank` = 0. For each column c, while rows are left: find a row r ≥ `rank` with a number other than 0 in column c. If there is none, go to the next column.
2. Swap this row to the place `rank`.
3. Multiply it by the inverse of its pivot, so the pivot becomes 1.
4. For every other row with a value v ≠ 0 in column c: add (P − v) times the pivot row.
5. Store `column[rank] = c` and raise `rank`.
6. If a row from `rank` on has a right side other than 0, print -1.
7. Otherwise set `x[column[r]]` to the right side of row r, and everything else to 0.

#### Why it is correct

**Invariant:** before each column, (a) the system has the same solutions as the input. (b) Every finished row has a 1 at its pivot, and this pivot column is 0 in all other rows. (c) The rows from `rank` on are 0 in all columns seen so far.

- (a) Swapping, multiplying by a number other than 0, and adding a multiple of another row can all be undone.
- (b) The new pivot column is cleared by step 4. The old pivot columns stay as they are, because the new pivot row has zeros there by (c). So adding its multiples changes nothing in them.
- (c) If a pivot was found, the column is cleared in all other rows. If none was found, the rows from `rank` on had only zeros there.

**The output.** At the end, the rows from `rank` on have only zeros on the left side. If one of them has a right side other than 0, it says `0 = r`, and no values can satisfy that. Otherwise set the free unknowns to 0. By (b), row r then says 1 · x[column[r]] = right side. That's the value I assign, so all equations are satisfied.

**The 30-second version to say to the interviewer:**

> "All my steps can be undone, so the solutions never change. For each column I look for a pivot among the unfinished rows. I scale it to 1 and clear the rest of the column. If there's no pivot, the unknown is free. At the end, every finished row contains one pivot unknown and maybe free ones. With the free ones at 0, the right sides are the solution. A row that says 0 = something else means that there is none."

#### Dry run

Example 1:

| Column | Row 1 | Row 2 | Row 3 |
|---|---|---|---|
| Start | `2 0 1 7` | `1 2 0 0` | `1 3 1 2` |
| 1: row 1 divided by 2 | 1, 0, 1/2, 7/2 | 1, 2, 0, 0 | 1, 3, 1, 2 |
| 1: cleared | 1, 0, 1/2, 7/2 | 0, 2, −1/2, −7/2 | 0, 3, 1/2, −3/2 |
| 2: row 2 divided by 2 | 1, 0, 1/2, 7/2 | 0, 1, −1/4, −7/4 | 0, 3, 1/2, −3/2 |
| 2: cleared | 1, 0, 1/2, 7/2 | 0, 1, −1/4, −7/4 | 0, 0, 5/4, 15/4 |
| 3: row 3 divided by 5/4 | 1, 0, 1/2, 7/2 | 0, 1, −1/4, −7/4 | 0, 0, 1, 3 |
| 3: cleared | 1, 0, 0, 2 | 0, 1, 0, −1 | 0, 0, 1, 3 |

The program holds remainders instead of fractions: 1/2 is 500000004, 7/2 is 500000007, −1/4 is 750000005, −7/4 is 250000000, 5/4 is 250000003 and 15/4 is 750000009. The last column gives `2 1000000006 3`.

Example 3, the contradiction:

| Column | Row 1 | Row 2 | What happens |
|---|---|---|---|
| Start | `1 2 2` | `1 2 3` | |
| 1 | `1 2 2` | `0 0 1` | pivot 1 in row 1, row 2 cleared |
| 2 | `1 2 2` | `0 0 1` | row 2 has a 0 here: no pivot |

`rank` is 1, and row 2 says 0 = 1. The output is `-1`.

#### Java code

```java title="Approach 3: clear the column in all rows (recommended)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    static final long P = 1_000_000_007;

    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in), m = read(in);
        long[][] rows = new long[n][m + 1];                 // coefficients, and the right side at place m
        for (long[] row : rows) for (int j = 0; j <= m; j++) row[j] = read(in);

        long[] x = solve(rows, m);
        StringBuilder out = new StringBuilder();
        if (x == null) out.append(-1);
        else for (long value : x) out.append(value).append(' ');
        System.out.println(out);
    }

    /** Returns one solution with 0 for every free unknown, or null if there is none. */
    static long[] solve(long[][] rows, int m) {
        int n = rows.length, rank = 0;                      // rank = number of finished rows
        int[] column = new int[Math.min(n, m)];             // column[r] = the unknown that row r gives
        for (int c = 0; c < m && rank < n; c++) {
            int r = rank;
            while (r < n && rows[r][c] == 0) r++;
            if (r == n) continue;                           // no pivot: this unknown is free
            long[] pivot = rows[r];
            rows[r] = rows[rank];
            rows[rank] = pivot;

            long divide = inverse(pivot[c]);
            for (int j = c; j <= m; j++) pivot[j] = pivot[j] * divide % P;  // now pivot[c] is 1
            for (long[] row : rows) {
                if (row != pivot && row[c] != 0) addMultiple(row, pivot, P - row[c], c);
            }
            column[rank++] = c;
        }
        for (int i = rank; i < n; i++) if (rows[i][m] != 0) return null;    // 0 = something else

        long[] x = new long[m];                             // free unknowns stay 0
        for (int r = 0; r < rank; r++) x[column[r]] = rows[r][m];
        return x;
    }

    /** row += factor * pivot, from place `from` on. */
    static void addMultiple(long[] row, long[] pivot, long factor, int from) {
        for (int j = from; j < row.length; j++) row[j] = (row[j] + factor * pivot[j]) % P;
    }

    /** 1 / a modulo P, computed as a^(P - 2). */
    static long inverse(long a) {
        long result = 1;
        for (long e = P - 2; e > 0; e /= 2) {
            if (e % 2 == 1) result = result * a % P;
            a = a * a % P;
        }
        return result;
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

The line `row != pivot` compares references: it asks whether both are the same row array. The value `P - row[c]` is computed once, before the row changes.

#### Time complexity

**O(n · m · min(n, m)).** For each of at most min(n, m) pivots, up to n rows with up to m + 1 places are changed. The part left of the pivot is skipped, so it's about half of 500³. For n = m = 500 with random numbers I counted 62,875,000 multiplications, each with a remainder. That's one and a half times as many as in Approach 2.

By the rough rule of 10^8 simple steps per second, this fits into one second. On my laptop the whole program took 0.12 seconds for this input, and Approach 2 took 0.11 (three runs each with JDK 17, including the start of the JVM and the reading of 250,500 numbers).

The inverses are cheap: at most 500 of them, with about 30 rounds each.

#### Space complexity

**O(min(n, m))** besides the array with the input, which is overwritten.

#### The bridge to the next approach

> "This is what I'd hand in. It needs all equations at the start, though. If they come one after the other, I can do the same work per equation: reduce the new one by the ones I have, and keep what is left."

### Alternative: Add the equations one at a time

#### What I say out loud

> "For each unknown I keep at most one equation that begins with it. A new equation runs through the stored ones, and each of them removes one leading unknown. If something is left, it begins with a new unknown, and I store it. If only the right side is left, the equation contradicts the earlier ones."

#### Intuition

The stored equations are the steps of the staircase, sorted by their first unknown. No rows are swapped.

```text
stored for x1:   1 0  1/2 | 7/2
stored for x2:   0 1 -1/4 | -7/4
stored for x3:   empty

new equation:    1 3  1   | 2       begins with x1: minus 1 * stored x1
                 0 3  1/2 | -3/2    begins with x2: minus 3 * stored x2
                 0 0  5/4 | 15/4    begins with x3: place is empty
divide by 5/4:   0 0  1   | 3       store it for x3
```

Notice that each subtraction moves the beginning of the new equation to the right. So it takes at most m of them.

#### Algorithm

1. `stored[c]` is empty for every unknown c.
2. For a new equation, go through c from left to right. Skip zeros. If `stored[c]` exists, subtract the right multiple of it. Otherwise divide the equation by its coefficient, store it at c, and stop.
3. If the end is reached, the left side is empty. If the right side isn't 0, print -1.
4. After all equations, compute the unknowns from the last to the first. Unknowns without a stored equation are 0.

#### Why it is correct

The stored equations always have the same solutions as the equations read so far. A new one is changed only by adding multiples of stored ones, which can be undone. If it becomes `0 = 0`, it was a consequence of the others. If it becomes `0 = r`, there is no solution. The computation at the end is the same as in Approach 2: a stored equation contains only its own unknown and later ones.

#### Dry run

Example 1. The third equation is in the picture above.

| Equation | Steps | Stored |
|---|---|---|
| `2 0 1 7` | begins with x₁, place empty, divide by 2 | x₁: 1, 0, 1/2, 7/2 |
| `1 2 0 0` | minus stored x₁: 0, 2, −1/2, −7/2; divide by 2 | x₂: 0, 1, −1/4, −7/4 |
| `1 3 1 2` | minus stored x₁, minus 3 times stored x₂, divide by 5/4 | x₃: 0, 0, 1, 3 |

Backwards: x₃ = 3, x₂ = −7/4 + 3/4 = −1, x₁ = 7/2 − 3/2 = 2.

For Example 3, the second equation `1 2 3` becomes `0 0 1`, and the program prints -1 at once.

#### Java code

```java title="Alternative: add the equations one at a time"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    static final long P = 1_000_000_007;

    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in), m = read(in);
        long[][] stored = new long[m][];                    // stored[c]: zeros before c, a 1 at c, or null
        for (int i = 0; i < n; i++) {
            long[] row = new long[m + 1];
            for (int j = 0; j <= m; j++) row[j] = read(in);
            if (!insert(stored, row)) {
                System.out.println(-1);
                return;
            }
        }

        long[] x = new long[m];                             // free unknowns stay 0
        for (int c = m - 1; c >= 0; c--) {
            if (stored[c] == null) continue;
            long right = stored[c][m];
            for (int j = c + 1; j < m; j++) right = (right + (P - x[j]) * stored[c][j]) % P;
            x[c] = right;
        }
        StringBuilder out = new StringBuilder();
        for (long value : x) out.append(value).append(' ');
        System.out.println(out);
    }

    /** Adds one equation. Returns false if it contradicts the earlier ones. */
    static boolean insert(long[][] stored, long[] row) {
        int m = stored.length;
        for (int c = 0; c < m; c++) {
            if (row[c] == 0) continue;
            if (stored[c] == null) {                        // the first equation that begins with unknown c
                long divide = inverse(row[c]);
                for (int j = c; j <= m; j++) row[j] = row[j] * divide % P;
                stored[c] = row;
                return true;
            }
            long factor = P - row[c];
            for (int j = c; j <= m; j++) row[j] = (row[j] + factor * stored[c][j]) % P;
        }
        return row[m] == 0;                                 // nothing left on the left side: 0 = 0 or a contradiction
    }

    /** 1 / a modulo P, computed as a^(P - 2). */
    static long inverse(long a) {
        long result = 1;
        for (long e = P - 2; e > 0; e /= 2) {
            if (e % 2 == 1) result = result * a % P;
            a = a * a % P;
        }
        return result;
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

#### Time complexity

**O(n · m · min(n, m)).** Each equation meets at most min(n, m) stored ones, and each of them costs up to m + 1 steps. For the same random input with n = m = 500, I counted 41,791,250 multiplications while inserting.

#### Space complexity

**O(m · min(n, m))** for the stored equations. A useless equation is thrown away at once, so with many equations and few unknowns this needs less memory than the whole input.

## 5. Comparison table

n = number of equations, m = number of unknowns, r = min(n, m), the largest possible number of pivots. No approach depends on chance.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Smaller systems | O(n · m · r) for dense input | O(n · m · m) | O(n · m · m) |
| 2. Staircase, then back | O(n · m · r) | O(n · m · r) | O(r) |
| 3. Clear all rows | O(n · m · r) | O(n · m · r) | O(r) |
| Alternative: one at a time | O(n · m · r) | O(n · m · r) | O(m · r) |

Approaches 2 and 3 overwrite the input array, which isn't counted.

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Smaller systems | The same as on paper | 335 MB of copies for the largest input | To explain the idea |
| 2. Staircase, then back | Fewest multiplications of the two array versions | A second phase with its own traps | If the time is very tight |
| 3. Clear all rows | The answer can be read off | 1.5 times the multiplications | The answer in an interview |
| Alternative: one at a time | Works while equations arrive, finds the first contradiction | Needs the way back as well | For a stream of equations |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 3. One loop over the columns does everything, and the solution is on the right side in the end.

**Is it optimal?** Not in theory. Solving such a system can be reduced to multiplying matrices, and there are faster methods for that than n³. For n = 500 they bring nothing in practice. The input alone has n · (m + 1) numbers, and in the worst case all of them must be read.

**When another one is better in practice:** Approach 2 does a third fewer multiplications. If n and m were 1000, I'd prefer it. If equations arrive one by one, take the alternative.

**Where to stop:** after Approach 3. Say in one sentence that clearing only below the pivot and going back saves a third.

## 7. Interview script: code it and test it

### What I say while coding

> "The right side is column m of the same array. Then every row step changes it too, and I can't forget it."

> "`rank` counts the finished rows. The column goes up in every round, but `rank` only if there is a pivot. That's the reason for two different variables."

> "I write `P - row[c]` instead of a minus sign. Java's remainder of a negative number is negative, and I don't want that in the output."

> "I start the inner loop at c, since everything to the left of it in the pivot row is 0."

> "At the end I need `column[r]`, because with free unknowns, row r doesn't belong to unknown r."

### Testing out loud

**A normal case, Example 1:** the table above ends with 2, −1, 3. The output is `2 1000000006 3`. Check: 4 + 3 = 7, 2 − 2 = 0, 2 − 3 + 3 = 2. Correct.

**A swap, Example 2:** row 1 has a 0 in column 1, so row 2 becomes the pivot row. In the end the rows are `1 0 -1 3` and `0 1 2 3`. x₃ is free. It prints `3 3 0`. Check: 6 + 0 = 6 and 3 + 3 + 0 = 6. Correct.

**A contradiction, Example 3:** row 2 becomes `0 0 1`. It prints `-1`. Correct.

**A free unknown in the middle, `1 2 1 4` and `2 4 3 9`:** after column 1, row 2 is `0 0 1 1`. Column 2 has no pivot, and `rank` stays 1. Column 3 has the pivot in row 2. The rows end as `1 2 0 3` and `0 0 1 1`. It prints `3 0 1`. Check: 3 + 0 + 1 = 4 and 6 + 0 + 3 = 9. Correct.

**Repeated equations, `1 2 3`, `2 4 6`, `3 6 9`:** the rows 2 and 3 become `0 0 0`. It prints `3 0`. Correct.

**One equation, one unknown:** `3 1` gives `333333336`, and three times that is 1000000008, with the remainder 1. `0 0` gives `0`. `0 5` gives `-1`. Correct.

**The largest size:** n = m = 500 with random numbers, and also systems of this size where half of the equations follow from the others. My test puts the output into every equation.

**Official tests:** the site stores four small CSES tests for this problem, with at most five unknowns. All programs pass them. As that is little, I also ran 6000 small random systems. For those, an independent program decides with determinants whether there is a solution.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 4 min | Any solution, -1, meaning of the modulus |
| Small example | 4 min | Two unknowns, name the kinds of steps |
| Division | 3 min | The inverse, 1/2 as an example |
| Elimination | 9 min | Pivot, swap, clear, free unknowns |
| Code | 11 min | One loop over the columns, inverse, output |
| Test | 6 min | A swap, a free unknown, a contradiction |
| Challenges and follow-ups | 6 min | Number of solutions, real numbers |
| Reserve | 2 min | |

**Where the time should go:** into the cases without a pivot. The normal case is easy, and most wrong programs fail for a zero.

**If you get stuck:**

1. Solve two equations on paper and write a sentence for each step. These sentences are the program.
2. Forget the modulus at first. Write the code as if division existed, and then replace "divide by a" by "multiply by the inverse of a".
3. If the free unknowns confuse you, draw the staircase with one long step. Ask which row gives which unknown.

## 9. Interviewer challenges

### About the method

#### Why is it allowed to set all free unknowns to 0?

**What they are testing:** whether you understand what "free" means.

**How to reason:** look at a finished row at the end. Which unknowns does it contain?

**What I say:** "Each finished row contains its own pivot unknown and maybe some free ones, and no other pivot unknowns. So for any choice of the free ones, I can compute every pivot unknown from its row. All choices work, and 0 makes the computation disappear."

**Nuance:** the set of pivot columns depends on the order of the columns. With another order, other unknowns would be free. But their number is always the same.

#### How many solutions are there?

**What they are testing:** whether you can use the rank.

**How to reason:** count the independent choices.

**What I say:** "If there is a contradiction, none. Otherwise there are m − rank free unknowns, and each one can have any of the P values. The pivot unknowns are then determined. So there are P^(m − rank) solutions. If the rank is m, there is exactly one."

**Nuance:** over the real numbers there would be infinitely many instead. Here the number is finite, but it can have thousands of digits.

### About the numbers

#### Do you choose the largest pivot? I've heard that this is important.

**What they are testing:** whether you know why a rule exists before you use it.

**How to reason:** the rule is about rounding errors. Are there any here?

**What I say:** "With `double`, dividing by a tiny pivot makes rounding errors grow, so one takes the row with the largest absolute value. Here the calculations are exact, and 'large' has no meaning for remainders. Any pivot other than 0 is fine."

**Nuance:** with `double`, "is it 0?" is also a hard question, as rounding turns zeros into tiny numbers. Then you need a tolerance. Here the test with 0 is exact.

#### What if the modulus weren't a prime?

**What they are testing:** which step needs the prime.

**How to reason:** look for the division. When does a number have no inverse?

**What I say:** "Modulo 6, the number 2 has no inverse, since 2 times something is always even. So a pivot of 2 can't be scaled to 1. My algorithm would fail. I'd have to use steps like in Euclid's algorithm between two rows, or solve the system for each prime factor and put the results together."

**Nuance:** putting results together works directly if the modulus is a product of different primes. Powers of primes need more care.

## 10. Follow-up questions the interviewer might ask

**"There are many right sides for the same coefficients."**
Put all of them behind the coefficients as further columns, and run the elimination once. With k right sides that's O(n · (m + k) · r) time and O(n · (m + k)) space, with r = min(n, m).

**"Describe all solutions, not only one."**
Keep the solution with zeros. For each free unknown f, make a direction: set f to 1, the other free ones to 0, and each pivot unknown to minus the number in its row and column f. Every solution is the first one plus a sum of multiples of the directions. O(n · m · r) time, O(m · (m − rank)) space for the output.

**"The coefficients are only 0 and 1, and we calculate modulo 2."**
Then adding a row is an XOR, and 64 columns fit into one `long`. O(n · m · r / 64) time, O(n · m / 64) space. [[cses-maximum-xor-subset|Maximum Xor Subset]] uses the same idea with one number per row.

**"The numbers are real numbers."**
Use `double`, take the row with the largest absolute value as the pivot row, and compare with a small tolerance. O(n · m · r) time, O(r) extra space. The answer is then only close to the true one, and "no solution" becomes a question of the tolerance.

**"Equations arrive one after the other. After each one, say whether there is still a solution."**
Use the alternative. O(m · r) time per equation and O(m · r) space.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **"n = m, so there is exactly one solution."** Example 3 has two equations and two unknowns, and no solution. If its second equation were `1 2 2`, there would be P solutions.
- **"No pivot means no solution."** A program that prints -1 for a column without a pivot gives `-1` for `1 2 1 4` and `2 4 3 9`, although `3 0 1` is a solution (verified). Only a row `0 = r` is a contradiction.
- **Checking for contradictions not at all.** Then Example 3 gives `2 0` instead of -1 (verified).
- **Comparing the output with the expected text.** If there is more than one solution, only putting it into the equations tells you whether it's right.

### Implementation mistakes

> [!MISTAKE] No search for a row with a pivot other than 0
> If the program always takes the next row, Example 2 starts with the pivot 0. The "inverse" of 0 is computed as 0, and the output is `0 6 0` (verified). The first equation then says 12 = 6.

- **A minus sign without a correction.** With `-row[c]` instead of `P - row[c]`, Example 1 prints `-1000000005 -1 3` (verified). The remainders are right, but negative numbers are not allowed.
- **Assuming that row r gives unknown r.** `x[r] = …` instead of `x[column[r]] = …` prints `3 1 0` instead of `3 0 1` for the example with a free unknown in the middle (verified). Example 1 is still right.
- **Reading `row[c]` inside the inner loop.** The first step of the loop sets it to 0, and the rest of the row is not changed. Example 1 then prints `500000007 0 2` (verified). Compute the factor before the loop.
- **Dividing with `/`.** For `3 1` this gives `0`, because 1 / 3 is 0 for whole numbers (verified). Use the inverse.
- **`int` products.** With `int` in the inner loop, Example 1 prints `241823594 588886536 309593294` (verified).

## 12. Pattern recognition

**The pattern:** Gaussian elimination. Use steps that can be undone to bring a system into a form where the answer can be read off.

**Signals in the problem statement:**

- Unknown numbers that are only multiplied by constants and added.
- "Any solution", or the question whether there is one.
- n and m up to about 500, so cubic time is planned.
- Calculations modulo a prime, or modulo 2.

**Related problems in this list:**

- [[cses-exponentiation|Exponentiation]]: the fast power behind the inverse.
- [[cses-binomial-coefficients|Binomial Coefficients]]: dividing modulo the same prime.
- [[cses-maximum-xor-subset|Maximum Xor Subset]]: elimination with bits instead of coefficients.
- [[cses-fibonacci-numbers|Fibonacci Numbers]]: another task that is solved by calculating with a small matrix.

**Takeaway:** in elimination, the normal case is short. Plan for the three special ones before you write code: a zero where the pivot should be, a column without a pivot, and an empty left side with a right side.

## 13. 60-second revision card

**Key insight:** swapping rows, scaling a row and adding multiples of a row don't change the solutions. So clear one column after the other until each finished row gives one unknown.

**Invariant:** each finished row has a 1 in its pivot column, and all other rows have a 0 there. The unfinished rows are 0 in all columns seen so far.

**Complexity:** O(n · m · min(n, m)) time, about 63 million multiplications for 500 × 500. O(min(n, m)) space besides the input.

**Code skeleton:**

```java title="System of Linear Equations with Gauss–Jordan elimination"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    static final long P = 1_000_000_007;

    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in), m = read(in), rank = 0;
        long[][] a = new long[n][m + 1];
        for (long[] row : a) for (int j = 0; j <= m; j++) row[j] = read(in);
        int[] rowOf = new int[m];                           // 1 + the row that gives unknown c, 0 = free
        for (int c = 0; c < m && rank < n; c++) {
            int r = rank;
            while (r < n && a[r][c] == 0) r++;
            if (r == n) continue;
            long[] pivot = a[r];
            a[r] = a[rank];
            a[rank++] = pivot;
            rowOf[c] = rank;
            long divide = power(pivot[c], P - 2);
            for (int j = c; j <= m; j++) pivot[j] = pivot[j] * divide % P;
            for (long[] row : a) {
                if (row == pivot || row[c] == 0) continue;
                long factor = P - row[c];
                for (int j = c; j <= m; j++) row[j] = (row[j] + factor * pivot[j]) % P;
            }
        }
        StringBuilder out = new StringBuilder();
        for (int c = 0; c < m; c++) out.append(rowOf[c] == 0 ? 0 : a[rowOf[c] - 1][m]).append(' ');
        for (int i = rank; i < n; i++) if (a[i][m] != 0) out = new StringBuilder("-1");
        System.out.println(out);
    }

    static long power(long a, long e) {
        if (e == 0) return 1;
        long half = power(a * a % P, e / 2);
        return e % 2 == 1 ? half * a % P : half;
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

**Main traps:**

- Look for a pivot other than 0, and swap.
- No pivot: next column, same `rank`.
- After the loop, check the rows from `rank` on.
- `P - value` instead of a minus sign, and the inverse instead of `/`.

**What to say in one breath:** "I go through the columns. In each one I look for a row with a number other than 0 among the unfinished rows, swap it up, and scale it to 1 with the inverse modulo the prime. Then I clear this column in all other rows. Without such a row, the unknown is free and becomes 0. At the end, a row that says 0 = something else means -1. Otherwise the right sides are the answer."
