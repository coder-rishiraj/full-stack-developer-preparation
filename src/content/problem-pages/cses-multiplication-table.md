---
problemId: cses-multiplication-table
title: Multiplication Table
source: cses
sourceUrl: https://cses.fi/problemset/task/2422
difficulty: medium
patterns: [additional, binary-search, math, heap-priority-queue]
relatedLessons: [a3-binary-search-on-answer, a3-binary-search, a3-lower-upper-bounds, a7-min-heap, a7-priority-queues, a1-java-syntax-competitive, a14-brute-force-first, a14-deriving-optimization]
companies: []
timeToSolve: 25
---

## 1. Problem restatement

Take the n × n multiplication table: the cell in row i and column j holds i · j, for i and j from 1 to n. Write all n² numbers in increasing order, keeping repeated values. The number n is odd, so n² is odd too and there is one number exactly in the middle. Print it. This is a whole program: it reads standard input and writes standard output.

**Example 1** (the CSES example)

- Input: `3`
- Output: `3`
- Why: the table holds 1, 2, 3, 2, 4, 6, 3, 6, 9. In order: 1, 2, 2, 3, **3**, 4, 6, 6, 9. The fifth of nine numbers is 3.

**Example 2** (an extra example: the CSES statement has only one)

- Input: `5`
- Output: `8`
- Why: there are 25 numbers, so the middle one is the 13th. The first twelve are 1, 2, 2, 3, 3, 4, 4, 4, 5, 5, 6, 6, and then 8 comes twice. The 7 is missing, because no product in this table equals 7.

**What the problem statement guarantees**

- 1 ≤ n < 10^6.
- n is odd.
- Time limit: 1 second (memory limit 512 MB).

## 2. Practice first: try it before reading on

If you have not solved this yourself yet, stop here. Everything below this section stays hidden until you ask for it.

**How to practise**

1. Set a timer for 25 minutes and talk out loud.
2. Write down the 5 × 5 table and find its middle number by hand.
3. Work out how many numbers the table has for n = 999,999, and how much memory they would need.
4. Say your slowest correct method and its number of steps for that n, then look for work it does not need to do.

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> You never need the sorted list itself. For a given number X, how many entries of row 4 are at most X? You can tell without looking at the row.

> [!HINT] Hint 2: the kind of tool you need
> The middle number is the smallest X that has at least (n² + 1) / 2 entries at or below it. When X grows, that count never goes down. How do you find the first X where a never-decreasing count reaches a given value?

> [!HINT] Hint 3: almost the whole plan
> Row i holds i, 2i, …, n · i, so it has min(n, ⌊X / i⌋) entries that are at most X. Add this up over the rows: n divisions. Halve the range from 1 to n² until one value is left. Then explain why that value really occurs in the table.

**Check yourself before revealing the walkthrough**

- [ ] My program prints 3 for n = 3, 8 for n = 5 and 1 for n = 1
- [ ] I can argue that my program always prints a number that really occurs in the table
- [ ] I know which position the middle number has, counted from 1
- [ ] My program prints 186682420008 for n = 999999

## 3. Interview script: understand the problem (≈2 min)

**Me:** I take all n² products i · j with i and j from 1 to n, sort them, and print the one in the middle. Repeated values stay repeated? In the 3 × 3 table, 2 appears twice.

**Interviewer:** Yes, every cell counts.

**Me:** n is odd, so n² is odd, and the middle is position (n² + 1) / 2 counted from 1. For n = 3 that is position 5.

**Interviewer:** Right.

**Me:** Let me list it: 1, 2, 2, 3, 3, 4, 6, 6, 9. The fifth is 3, which matches. How large is n?

**Interviewer:** Below a million.

**Me:** Then the table has almost 10^12 entries. At 8 bytes each, that's 8 terabytes, so I can't build it. Even visiting every cell once is about 10^12 steps, far more than a second allows. I need to use the structure of the table: each row is a list of multiples. And the values go up to 10^12, so I need `long`.

### Given constraints

| Constraint | How it shapes the solution |
|---|---|
| 1 ≤ n < 10^6 | n² can be almost 10^12: no storing, sorting or visiting of all cells. Some dozens of passes over the n rows are possible. |
| n is odd | n² is odd, so there is a single middle element at position (n² + 1) / 2. |
| Memory limit 512 MB | At most about 6.7 · 10^7 `long` values, which is a table with n ≈ 8000. |
| Time limit 1 s | Roughly 10^8 simple operations, as a rough guide. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| Repeated values count once per cell | I count cells, not different values. |
| Positions counted from 1, middle = (n² + 1) / 2 | The search asks for at least that many entries. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| The input is one valid odd number | The statement promises it, so I do not check it. |

### Edge cases I will keep in mind

- n = 1: a single cell, the answer is 1.
- Repeated values around the middle: for n = 3 the 3 is at positions 4 and 5.
- Numbers that are not in the table, such as 7 for n = 5: they must never be printed.
- n ≥ 46,341: n² no longer fits in an `int`.
- The largest input, n = 999,999.

## 4. Think out loud: from first idea to best solution

The ladder: sort everything; take the products in order without storing them; stop producing products and count them instead, inside a binary search; count faster by symmetry; and, beyond interview level, count without visiting every row.

### Approach 1: Write out the table and sort it (too slow)

It needs n² memory, so it fails long before the largest n.

#### What I say out loud

> "The definition as a program: compute all n² products, sort them, read the middle one. Correct, but for n near a million that's 10^12 numbers."

#### Intuition

The task describes a sorted list, so build the list. This version is useful as a checker for the faster ones.

#### Algorithm

1. Fill an array with all products i · j.
2. Sort it.
3. Print the element at index ⌊n² / 2⌋, counted from 0. For odd n² this is position (n² + 1) / 2 counted from 1.

#### Why it is correct

It follows the definition: every cell contributes one number, and the sorted array is the list from the statement.

#### Dry run

n = 5, 25 products. After sorting:

| Positions | Values |
|---|---|
| 1–12 | 1, 2, 2, 3, 3, 4, 4, 4, 5, 5, 6, 6 |
| 13 | **8** |
| 14–25 | 8, 9, 10, 10, 12, 12, 15, 15, 16, 20, 20, 25 |

Print 8.

#### Java code

```java title="Approach 1: sort the whole table (needs n² memory)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.Arrays;

public class Main {
    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        long n = Long.parseLong(in.readLine().trim());
        System.out.println(sortWholeTable(n));
    }

    /** Writes out all n * n products, sorts them and reads the middle one. */
    static long sortWholeTable(long n) {
        int size = Math.toIntExact(n * n);                       // throws when n * n exceeds an int
        long[] products = new long[size];
        int next = 0;
        for (long i = 1; i <= n; i++) {
            for (long j = 1; j <= n; j++) {
                products[next++] = i * j;
            }
        }
        Arrays.sort(products);
        return products[size / 2];                               // n is odd: position (n * n + 1) / 2, 1-based
    }
}
```

#### Time complexity

**O(n² log n) in the worst case**, n being the size of the table: n² products to compute, and a sort of n² numbers at O(n² log(n²)) = O(n² log n). A variant that tallies how often each value from 1 to n² occurs would save the logarithm but needs the same amount of memory.

#### Space complexity

**O(n²)**: 8 bytes per product. For n = 5001 that is 200 MB, and the program took about 0.8 s (JDK 26, one Apple M2 Pro laptop). For n = 999,999 the array length does not even fit in an `int`, and this program stops with an `ArithmeticException`.

#### The bridge to the next approach

> "Memory breaks first. But the table isn't a random pile of numbers. Every row is already sorted: 4, 8, 12, 16, … So I have n sorted lists, and I want their numbers in order, one at a time. That's a merge, and I only need to remember the front of each list."

### Approach 2: Merge the rows with a heap (too slow)

This fixes the memory. It still produces half of all n² products one by one, so it is too slow for the largest n.

#### What I say out loud

> "I keep the next unused product of every row in a min-heap. I take the smallest one, and its row moves on to its next multiple. After (n² + 1) / 2 takes I'm holding the middle number."

#### Intuition

The smallest number not yet taken must be at the front of some row, because each row is increasing. A **min-heap** returns the smallest of these n fronts in O(log n) steps. In Java it is a `PriorityQueue`; see [[a7-min-heap|Min Heap]].

#### Algorithm

1. Put (value = i, row = i) in the heap for each row i.
2. Repeat (n² + 1) / 2 times: take the smallest entry. If its value is less than row · n, add `row` to the value and put it back.
3. Print the last value taken.

#### Why it is correct

- **Invariant:** the heap holds, for each unfinished row, its smallest product not yet taken.
- All other products that are not taken yet lie behind these fronts and are at least as large. So each take returns the smallest remaining product, and the values come out in sorted order.
- The take number (n² + 1) / 2 is therefore the middle number.

#### Dry run

n = 3, five takes. When two fronts are equal, their order does not matter.

| Take | Value | From row | Fronts afterwards (value, row) |
|---|---|---|---|
| 1 | 1 | 1 | (2, row 1), (2, row 2), (3, row 3) |
| 2 | 2 | 2 | (2, row 1), (3, row 3), (4, row 2) |
| 3 | 2 | 1 | (3, row 1), (3, row 3), (4, row 2) |
| 4 | 3 | 3 | (3, row 1), (4, row 2), (6, row 3) |
| 5 | 3 | 1 | (4, row 2), (6, row 3) |

The fifth value is 3. (The "after" columns show the state once the row has moved on; row 1 is finished after take 5.)

#### Java code

```java title="Approach 2: merge the rows with a heap (too slow for large n)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.PriorityQueue;

public class Main {
    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        long n = Long.parseLong(in.readLine().trim());
        System.out.println(mergeRows(n));
    }

    /** Takes products in increasing order from n sorted rows until the middle one comes out. */
    static long mergeRows(long n) {
        long middle = (n * n + 1) / 2;
        // {next product of the row, row number}
        PriorityQueue<long[]> fronts = new PriorityQueue<>((a, b) -> Long.compare(a[0], b[0]));
        for (long row = 1; row <= n; row++) {
            fronts.add(new long[] {row, row});
        }
        long value = 0;
        for (long taken = 0; taken < middle; taken++) {
            long[] front = fronts.poll();
            value = front[0];
            if (value < front[1] * n) {                          // the row ends at row * n
                front[0] += front[1];
                fronts.add(front);
            }
        }
        return value;
    }
}
```

#### Time complexity

**O(n² log n) in the worst case**: (n² + 1) / 2 takes, each with one `poll` and at most one `add` on a heap of at most n entries. For n = 5001 that is 1.25 · 10^7 takes and took 1.15 s on the same laptop. For n = 999,999 it would be 5 · 10^11 takes.

#### Space complexity

**O(n) auxiliary space**: one heap entry per row.

#### The bridge to the next approach

> "I still produce products one at a time, half a trillion of them. What do I use them for? Only to know how many I have passed. Can I get that number without producing anything? For a value X, row 4 has the entries 4, 8, 12, …, and those up to X are X / 4 of them, rounded down, but never more than n. One division per row. So I can count all entries up to X in n steps."

> "Now the middle number is the smallest X with enough entries at or below it. The count never decreases as X grows, so I can binary search X between 1 and n²."

### Approach 3: Binary search on the value, one division per row (recommended)

#### What I say out loud

> "I search the value. For a candidate X, I count the products that are at most X: the sum over the rows of min(n, X / i). If the count reaches (n² + 1) / 2, the middle number is X or smaller. If not, it's larger. The range is at most 10^12, so about 40 rounds of up to 10^6 divisions: 4 · 10^7."

#### Intuition

Here are the products up to X = 8 in the 5 × 5 table:

```text
          1    2    3    4    5     entries ≤ 8
row 1  |  1    2    3    4    5 |   min(5, 8/1) = 5
row 2  |  2    4    6    8 | 10     min(5, 8/2) = 4
row 3  |  3    6 |  9   12   15     min(5, 8/3) = 2
row 4  |  4    8 | 12   16   20     min(5, 8/4) = 2
row 5  |  5 | 10   15   20   25     min(5, 8/5) = 1
                                    total        14
```

There are 14 entries up to 8 but only 12 up to 7. So positions 13 and 14 of the sorted list both hold 8. The middle position is 13, so the answer is 8. Finding the first X whose count reaches 13 is a [[a3-lower-upper-bounds|lower bound]] search over values. No list is stored; the count is computed when it is needed. This is [[a3-binary-search-on-answer|binary search on the answer]].

#### Algorithm

1. `middle = (n² + 1) / 2`, `lo = 1`, `hi = n²`.
2. While `lo < hi`:
   1. `mid = lo + (hi − lo) / 2`.
   2. `count` = the sum of min(n, `mid / i`) for i = 1 … n.
   3. If `count ≥ middle`, set `hi = mid`. Otherwise set `lo = mid + 1`.
3. Print `lo`.

#### Why it is correct

- **The count is exact.** Row i holds i, 2i, …, n · i. The multiple c · i is at most X exactly when c ≤ ⌊X / i⌋, and c cannot exceed n.
- **The count is monotonic,** meaning it never decreases as X grows: every entry that is at most X is also at most X + 1.
- **The first X that reaches `middle` is the middle number.** Let V be the number at the middle position of the sorted list. At least `middle` entries are ≤ V: those at positions 1 to `middle`. And fewer than `middle` entries are ≤ V − 1, because the entry at position `middle` is not among them. So V is the first value whose count reaches `middle`.
- **The search finds it.** Invariant: the count at `hi` reaches `middle`, and the count of every value below `lo` does not. It holds at the start, since all n² entries are ≤ n² and no entry is ≤ 0. Both updates keep it and shrink the range, because `mid < hi`.

**The 25-second version to say to the interviewer:**

> "Row i consists of the multiples of i, so it has min of n and X over i entries up to X. Summing gives the number of entries up to X, and that never decreases with X. The middle number is the first X where the count reaches n squared plus one over two. It must be in the table: the count goes up at that X, and it can only go up if some entry equals X."

#### Dry run

n = 5, `middle = 13`, `hi = 25`.

| lo | hi | mid | Entries ≤ mid in rows 1–5 | count | Action |
|---|---|---|---|---|---|
| 1 | 25 | 13 | 5, 5, 4, 3, 2 | 19 | ≥ 13: `hi = 13` |
| 1 | 13 | 7 | 5, 3, 2, 1, 1 | 12 | < 13: `lo = 8` |
| 8 | 13 | 10 | 5, 5, 3, 2, 2 | 17 | ≥ 13: `hi = 10` |
| 8 | 10 | 9 | 5, 4, 3, 2, 1 | 15 | ≥ 13: `hi = 9` |
| 8 | 9 | 8 | 5, 4, 2, 2, 1 | 14 | ≥ 13: `hi = 8` |
| 8 | 8 | | | | print 8 |

The search tested 13 and 7, which are not in the table. It cannot end on such a number.

#### Java code

```java title="Approach 3: binary search on the value (recommended)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;

public class Main {
    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        long n = Long.parseLong(in.readLine().trim());
        System.out.println(middleProduct(n));
    }

    static long middleProduct(long n) {
        long middle = (n * n + 1) / 2;                           // the 1-based position of the median
        long lo = 1;
        long hi = n * n;                                         // all n * n products are <= n * n
        while (lo < hi) {
            long mid = lo + (hi - lo) / 2;
            if (countAtMost(n, mid) >= middle) {
                hi = mid;                                        // the median is mid or smaller
            } else {
                lo = mid + 1;                                    // fewer than `middle` products are <= mid
            }
        }
        return lo;
    }

    /** How many of the n * n products i * j are at most x. */
    static long countAtMost(long n, long x) {
        long count = 0;
        for (long i = 1; i <= n; i++) {
            count += Math.min(n, x / i);                         // row i is i, 2i, ..., n * i
        }
        return count;
    }
}
```

#### Time complexity

**O(n log n) in the worst case.** The range starts with n² values, so there are at most ⌈log₂(n²)⌉ = ⌈2 log₂ n⌉ rounds, and each does n divisions. For n = 999,999 that is 40 rounds (counted) and 4 · 10^7 divisions of `long` values. A division is slower than an addition, but this still fits: the whole program took about 0.05 s on one laptop (JDK 26, Apple M2 Pro). An older judge machine may need several times that.

#### Space complexity

**O(1) auxiliary space.** Nothing is stored except a few `long` variables.

#### The bridge to the next approach

> "This fits, and I'd submit it. Is any work repeated? The table is symmetric: i · j equals j · i. So entries to the right of the diagonal are counted once more to the left of it. And the first rows are entirely below X, so dividing there only tells me 'n' again and again. Both can be skipped."

### Approach 4: Count with symmetry

#### What I say out loud

> "Let s be the square root of X, rounded down. If a product is at most X, its two factors can't both be larger than s. So every counted entry is in the first s rows or in the first s columns. By symmetry both groups have the same size, and they overlap in the s by s square. So the count is twice the first s rows minus s squared. And the rows up to X / n are full, so I don't divide for them."

#### Intuition

For X = 8 in the 5 × 5 table, s = 2:

```text
        1  2  3  4  5
row 1   B  B  R  R  R        B: in the first 2 rows and the first 2 columns
row 2   B  B  R  R  .        R: only in the first 2 rows
row 3   C  C  .  .  .        C: only in the first 2 columns
row 4   C  C  .  .  .        . : larger than 8
row 5   C  .  .  .  .

first 2 rows: 5 + 4 = 9      first 2 columns: 9      square: 4
count = 9 + 9 − 4 = 14
```

#### Algorithm

`countBySymmetry(n, x)`:

1. `s = ⌊√x⌋`. Compute it with `Math.sqrt` and correct it by whole-number tests, because the result of `Math.sqrt` is rounded.
2. `full = x / n`: rows 1 … `full` have all n entries at or below x. Start with `top = full · n`.
3. For i = `full + 1` … s, add `x / i` to `top`.
4. Return `2 · top − s²`.

The binary search around it does not change.

#### Why it is correct

- **Nothing is missed.** If i > s and j > s, then i · j ≥ (s + 1)² > x. So every counted cell has i ≤ s or j ≤ s.
- **Nothing is counted wrongly.** Cells with i ≤ s and cells with j ≤ s are mirror images, so both groups have `top` cells. The cells in both groups form the s × s square, and all of them count, since s · s ≤ x. They were added twice, so s² is subtracted once.
- **The full rows are right.** For i ≤ x / n we have n · i ≤ x, so the whole row counts. For larger i, x / i is less than n, so no `min` is needed.
- **The ranges fit.** Since x ≤ n², we have x / n ≤ √x, so `full ≤ s`, and s ≤ n.

#### Dry run

n = 5, the same five values of `mid` as before.

| x | s | full | top (rows 1 … s) | 2 · top − s² |
|---|---|---|---|---|
| 13 | 3 | 2 | 5 + 5 + 4 = 14 | 28 − 9 = 19 |
| 7 | 2 | 1 | 5 + 3 = 8 | 16 − 4 = 12 |
| 10 | 3 | 2 | 5 + 5 + 3 = 13 | 26 − 9 = 17 |
| 9 | 3 | 1 | 5 + 4 + 3 = 12 | 24 − 9 = 15 |
| 8 | 2 | 1 | 5 + 4 = 9 | 18 − 4 = 14 |

The counts equal those of Approach 3, so the search makes the same decisions and prints 8.

#### Java code

```java title="Approach 4: count with symmetry"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;

public class Main {
    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        long n = Long.parseLong(in.readLine().trim());
        System.out.println(middleProduct(n));
    }

    static long middleProduct(long n) {
        long middle = (n * n + 1) / 2;                           // the 1-based position of the median
        long lo = 1;
        long hi = n * n;                                         // all n * n products are <= n * n
        while (lo < hi) {
            long mid = lo + (hi - lo) / 2;
            if (countBySymmetry(n, mid) >= middle) {
                hi = mid;                                        // the median is mid or smaller
            } else {
                lo = mid + 1;                                    // fewer than `middle` products are <= mid
            }
        }
        return lo;
    }

    /** How many of the n * n products are at most x, for 1 <= x <= n * n. */
    static long countBySymmetry(long n, long x) {
        long s = (long) Math.sqrt((double) x);                   // the side of the square block
        while (s * s > x) s--;                                   // correct any rounding, both ways
        while ((s + 1) * (s + 1) <= x) s++;
        long full = x / n;                                       // rows 1..full lie entirely below x
        long top = full * n;                                     // full = x / n <= sqrt(x), since x <= n * n
        for (long i = full + 1; i <= s; i++) {
            top += x / i;                                        // less than n here, so no min is needed
        }
        return 2 * top - s * s;                                  // rows 1..s + columns 1..s - the shared square
    }
}
```

#### Time complexity

**O(n log n) in the worst case**, as before: one count needs at most s − x / n divisions, and s ≤ n. The gain is a constant factor. For n = 999,999 the whole search made 9,754,183 divisions (counted) instead of 4 · 10^7, about four times fewer. The program took about 0.03 s instead of 0.05 s, with the JVM start included in both.

#### Space complexity

**O(1) auxiliary space.**

#### The bridge to the next approach

> "Every version so far looks at each row on its own. But neighbouring rows have similar counts: the border between 'at most X' and 'larger than X' is a smooth curve, i · j = X. If I follow that border with long straight steps, I can count many rows at once."

### Alternative: walk along the border curve

This is the asymptotically fastest count on this page. I would not offer it as the main answer in an interview: it is easy to get wrong, and the limits do not need it. It wins when n is far larger than here.

#### What I say out loud

> "By symmetry I only need the columns to the right of s. There the border falls slowly. I stand on the lowest grid point above the curve and take the steepest straight step that stays above the curve. No grid point lies between such a step and the curve, so I can count all points below the step with a formula, many columns at a time."

#### Intuition

Draw the cell (x, y) as a point, and draw the curve x · y = v. The cells to count are the points on or under the curve. For n = 5, v = 8 and s = 2, the columns 3, 4 and 5 remain. `A` marks the points above the curve that the walk visits, `o` the points on or under it in these columns:

```text
y
5      A  .  .  .          start at column 2: (2, 5)
4      .  .  .  .
3      .  A  .  .          step (1 right, 2 down) to (3, 3)
2      .  o  o  A          step (2 right, 1 down) to (5, 2)
1      .  o  o  o
x      2  3  4  5
```

The step from (3, 3) to (5, 2) passes column 4 at height 2.5. Every point of column 4 below that height is under the curve: 2 points. A single step handled two columns.

The formula for a step of dx to the right and dy down, ending at height y, where dx and dy have no common divisor:

- The dx columns after the start each have y points at heights 1 … y. In the last column the point at height y is the end point itself, which lies above the curve, so subtract 1. That gives y · dx − 1.
- Above height y and below the slanted line there are (dx − 1)(dy − 1) / 2 more points. They are the inside points of a dx × dy rectangle, cut in half by its diagonal, and no inside point is on the diagonal.

To find the steepest valid step, start with two directions: (1, 0), which stays above the curve, and (0, 1), which does not. Add them component by component to get the simplest direction in between, test it, and replace one of the two. This is a binary-search-like walk through all fractions, known as the Stern–Brocot tree.

#### Algorithm

`countAlongHull(n, v)`:

1. `s = ⌊√v⌋`. Start at x = s, y = ⌊v / s⌋ + 1, the lowest point above the curve in column s. Set `right = 0`.
2. While x < n:
   1. Set the best step to (1, 0) and the failing step to (0, 1).
   2. Test their sum. If it ends right of column n, stop searching. If it ends above the curve, it becomes the best step. Otherwise it becomes the failing step, unless the curve at that place is already no steeper than the best step; then stop searching.
   3. Take the best step as often as it stays above the curve and within column n. Each time, add y · dx − 1 + (dx − 1)(dy − 1) / 2 to `right`.
3. Return s² + 2 · `right`.

#### Why it is correct

- **The split.** The s × s square is counted completely, and the rest is two mirror images: the columns right of s and the rows below s. That is the argument of Approach 4, arranged differently.
- **No point is missed under a step.** Suppose a grid point lay below the step but above the curve. The direction from the current point to it would be steeper and still valid. But we took the steepest valid direction. So all points below the step are on or under the curve.
- **No point is counted wrongly.** The region above the curve is convex: a straight line between two of its points stays inside. Both ends of the step are above the curve, so the whole step is, and so is every point above it. Such points are not counted.
- **Throwing away failing directions is safe.** Let m be the tested sum, and suppose it ends under the curve. Every whole-number step w that is at least as steep and lies between the two directions reaches at least as far right as m (a property of the Stern–Brocot tree: m is the simplest direction in between). If w stayed above the curve, the straight line to w would too, and m's end point is on or above that line. So m would be above the curve as well, a contradiction.
- **The stop rule is safe.** Once the tested point is under the curve and the curve there is no steeper than the best step, moving further along the best step never brings us back above the curve, because the curve only gets flatter. A valid steeper step that the previous point has not excluded would have to cross that line, beyond the tested point, above the curve. So there is none. If the tested point is right of column n, all steps in between are longer still.

#### Dry run

n = 5, v = 8: s = 2, start at (2, 5).

| At | Best | Failing | Tested end point | x · y against 8 | Result |
|---|---|---|---|---|---|
| (2, 5) | (1, 0) | (0, 1) | (3, 4) | 12, above | best = (1, 1) |
| (2, 5) | (1, 1) | (0, 1) | (3, 3) | 9, above | best = (1, 2) |
| (2, 5) | (1, 2) | (0, 1) | (3, 2) | 6, under | the curve is flatter there: stop |
| (3, 3) | (1, 0) | (0, 1) | (4, 2) | 8, under | failing = (1, 1) |
| (3, 3) | (1, 0) | (1, 1) | (5, 2) | 10, above | best = (2, 1) |
| (3, 3) | (2, 1) | (1, 1) | (6, 1) | right of column 5 | stop |

| Step taken | New point | Points added |
|---|---|---|
| (1, 2) | (3, 3) | 3 · 1 − 1 + 0 = 2 |
| (2, 1) | (5, 2) | 2 · 2 − 1 + 0 = 3 |

`right = 5`, and the count is 4 + 2 · 5 = 14, as before. For the other values of the search (13, 7, 10, 9) the program found `right` = 5, 4, 4 and 3, and the counts 19, 12, 17 and 15.

#### Java code

```java title="Alternative: walk along the border curve"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;

public class Main {
    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        long n = Long.parseLong(in.readLine().trim());
        System.out.println(middleProduct(n));
    }

    static long middleProduct(long n) {
        long middle = (n * n + 1) / 2;                           // the 1-based position of the median
        long lo = 1;
        long hi = n * n;                                         // all n * n products are <= n * n
        while (lo < hi) {
            long mid = lo + (hi - lo) / 2;
            if (countAlongHull(n, mid) >= middle) {
                hi = mid;                                        // the median is mid or smaller
            } else {
                lo = mid + 1;                                    // fewer than `middle` products are <= mid
            }
        }
        return lo;
    }

    /** How many of the n * n products are at most v, for 1 <= v <= n * n. */
    static long countAlongHull(long n, long v) {
        long s = (long) Math.sqrt((double) v);
        while (s * s > v) s--;
        while ((s + 1) * (s + 1) <= v) s++;

        long x = s;                                              // columns 1..x are dealt with
        long y = v / s + 1;                                      // (x, y) is the lowest point above the curve
        long right = 0;                                          // points under the curve in columns s+1..n
        while (x < n) {
            // Find the steepest step (dx, down dy) from (x, y) that stays above the curve.
            long dx = 1, dy = 0;                                 // the best step so far
            long badX = 0, badY = 1;                             // the shallowest step known to fail
            while (true) {
                long midX = dx + badX, midY = dy + badY;         // the simplest step between the two
                long px = x + midX, py = y - midY;
                if (px > n) break;                               // every step in between is longer still
                if (px * py > v) {
                    dx = midX;
                    dy = midY;
                } else if (v * dx <= px * px * dy) {
                    break;                                       // the curve is now flatter than the best step
                } else {
                    badX = midX;
                    badY = midY;
                }
            }
            do {                                                 // use the step while it stays above the curve
                x += dx;
                y -= dy;
                right += y * dx - 1 + (dx - 1) * (dy - 1) / 2;   // points under this edge
            } while (x + dx <= n && (x + dx) * (y - dy) > v);
        }
        return s * s + 2 * right;                                // the square, and two equal wings
    }
}
```

#### Time complexity

**One count uses O(n^(2/3)) different step directions.** The curve flattens to the right, so each direction is used during one stretch only. Directions with dx ≤ n^(1/3) number at most about n^(1/3) · n^(1/3), up to a constant, because the slope starts near 1 and falls. Steps with a larger dx number at most n / n^(1/3), because together they cover at most n columns.

I did not prove a bound for the search between directions or for repeated short steps; I counted them. For n = 999,999, all 40 counts together used 131,601 directions, 520,971 steps and 2,677,698 search tests. That is about 67,000 tests per count, compared with 10^6 divisions per count in Approach 3. In running time it was no faster than Approach 4 at this size: both took about 0.03 s including the JVM start.

#### Space complexity

**O(1) auxiliary space.**

## 5. Comparison table

n = size of the table. Nothing is hashed or randomized, so expected and worst case agree.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Sort the whole table | O(n² log n) | O(n² log n) | O(n²), 8 TB at the limit |
| 2. Merge the rows with a heap | O(n² log n) | O(n² log n), 5 · 10^11 takes at the limit | O(n) |
| 3. Binary search, one division per row | O(n log n) | O(n log n), 4 · 10^7 divisions | O(1) |
| 4. Binary search, count with symmetry | O(n log n) | O(n log n), about 10^7 divisions | O(1) |
| Alt. Walk along the border | O(n^(2/3)) directions per count, about 2 log₂ n counts | The same; the search tests were counted, not bounded | O(1) |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Sort the whole table | The definition as code | Memory grows with n² | As a checker, n up to a few thousand |
| 2. Merge the rows with a heap | Little memory; works for any sorted rows | One step per product | Finding one of the first few products |
| 3. Binary search, one division per row | Very short, easy to prove | About 40 passes over the rows | The default answer |
| 4. Binary search, count with symmetry | Four times fewer divisions | A square root to correct, an overlap to subtract | When Approach 3 is close to the time limit |
| Alt. Walk along the border | Far fewer steps per count | Long derivation, easy to get wrong | n far beyond 10^6, with wider arithmetic |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 3. The counting method is one line, and the argument takes half a minute.

**Is it optimal?** No, and that is fine. The input is a single number, so there is no "must read everything" lower bound, and the border walk shows that far fewer steps per count are enough. I do not know a tight lower bound and would say so.

**When another one is better:** Approach 4 if the judge is slow or the limit is tight. The border walk if n were around 10^8 or 10^9, where even one pass over the rows per count is expensive. The products `v * dx` would then need more than 64 bits.

**Where to stop:** after Approach 3. Offer the symmetry as a possible improvement by a constant factor, and code it only if asked.

## 7. Interview script: code it and test it

### What I say while coding

> "`n` is a `long` from the start, so that n · n is computed in `long`. n² is almost 10^12."

> "`middle = (n · n + 1) / 2`, the position counted from 1. The search asks for 'at least middle entries'."

> "In the count, `min(n, x / i)`. Without the `min` I'd count multiples beyond the last column."

> "`count ≥ middle` keeps mid; otherwise mid + 1. I print `lo`."

### Testing out loud

**Example 1, n = 3:** `middle = 5`, `hi = 9`. mid 5: 3 + 2 + 1 = 6, `hi = 5`. mid 3: 3 + 1 + 1 = 5, `hi = 3`. mid 2: 2 + 1 + 0 = 3, `lo = 3`. Prints 3. The 3 is at positions 4 and 5, and the search returns the value whichever of them is the middle.

**Example 2, n = 5:** traced in section 4, prints 8 and not 7, although 7 was tested.

**n = 1:** `lo = hi = 1`. Prints 1.

**n = 7:** `middle = 25`, `hi = 49`. The counts are 39 at 25, 25 at 13, 16 at 7, 21 at 10, 25 at 12 and 21 at 11. Prints 12. At 13 the count is also 25, because 13 is not in the table, and the search correctly moved on to the smaller 12.

**n² beyond `int`:** n = 46,341 is part of the tests of this page.

**Largest input, n = 999,999:** prints 186682420008, the official answer.

**Official tests:** Approaches 3 and 4, the border walk and the skeleton pass all 8 official CSES tests stored with this site. The two slow rungs pass those with small n.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 3 min | Repeated values count, position (n² + 1) / 2, up to 10^12 cells |
| Slow rungs | 5 min | Sort; merge with a heap; why n² steps are too many |
| Count instead of list | 5 min | min(n, X / i) per row, on a small table |
| Correctness | 4 min | Never decreasing; the first X that reaches the middle is in the table |
| Code | 5 min | Search and count, all in `long` |
| Test | 5 min | n = 3, n = 5 (the missing 7), n = 1 |
| Improvements and follow-ups | the rest | Symmetry; k-th smallest; rectangular tables |

**Where the time should go:** the step from listing to counting, and the reason the result is a real table entry.

**If stuck:** draw the 5 × 5 table and mark all entries up to 8. The marked part of each row is a block at the left, and its length is a division.

## 9. Interviewer challenges

### About correctness

#### You test numbers that aren't in the table. How do you know you never print one?

**What they are testing:** the main subtlety of searching over values.

**How to reason:** compare the count at the printed value with the count one below it.

**What I say:** "I print the first X whose count reaches the middle position. So the count at X − 1 is smaller than the count at X. The difference is the number of entries equal to X, so there is at least one."

**Nuance:** this depends on finding the *first* such X. For n = 7, the values 12 and 13 have the same count, 25, and only 12 is in the table. A search that stops at the first value with a matching count could return 13.

#### Why "at least the middle position" and not "exactly"?

**What they are testing:** how you handle repeated values.

**How to reason:** look at how the count behaves around a repeated value.

**What I say:** "The count jumps. For n = 5 it goes from 12 at 7 to 14 at 8, because 8 occurs twice, and the 13 I need is never hit. So I ask for the first X with a count of at least 13."

**Nuance:** a version with `==` in the check printed 9 for n = 3 and 25 for n = 5 (reproduced). Both are the initial upper end of the range: the check never succeeded, so `lo` climbed all the way.

### About cost

#### Forty million divisions in one second. Are you sure?

**What they are testing:** whether you can estimate costs and know what is expensive.

**How to reason:** multiply rounds by rows, then consider how expensive one 64-bit division is.

**What I say:** "40 rounds times 10^6 rows is 4 · 10^7 divisions. A 64-bit division can cost a few dozen cycles on older processors, which would be some tenths of a second. On my laptop the program took 0.05 seconds. If it were too slow, I'd use symmetry, which removes about three quarters of the divisions."

**Nuance:** you can also avoid divisions entirely. Walk from the top right corner: go down one row at a time and move left while the entry is too large. The column only moves left, so this takes at most 2n steps per count. The tests of this page use that walk as an independent check.

#### Could you compute the median with a formula?

**What they are testing:** whether you check a guess before trusting it.

**How to reason:** try the natural guess, the square of the middle factor, on small tables.

**What I say:** "The tempting guess is ((n + 1) / 2)², the entry in the centre of the table. For n = 3 that is 4, but the answer is 3. For n = 5 it's 9, and the answer is 8. The products are not spread evenly: small values are much more common. I don't know a closed formula."

**Nuance:** for n = 999,999 the answer is about 0.187 · n², while the centre of the table is about 0.25 · n². The gap grows with n and is not a rounding effect.

## 10. Follow-up questions the interviewer might ask

**"Find the k-th smallest number instead of the middle one."**
Replace `middle` by k. Everything else stays: O(n log n).

**"The table has n rows and m columns."**
The count becomes the sum of min(m, X / i) over the n rows, and `hi = n · m`. Loop over the shorter side: O(min(n, m) · log(n · m)). The symmetry trick no longer works directly.

**"The matrix is arbitrary, but every row and column is sorted."**
There is no formula per row. Use the walk from the top right corner to count: O(n) per count, O(n log R) in total, where R is the difference between the largest and smallest value.

**"n is even. Print the average of the two middle numbers."**
Search twice, for the positions n² / 2 and n² / 2 + 1. The same complexity.

**"How many different numbers does the table contain?"**
That is a different problem. Counting entries does not help, because repeated values must be merged. For small n, mark the values in a bit set of size n²: O(n²).

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Assuming the centre cell is the median.** See section 9: it gives 4 for n = 3.
- **Searching for a count that is exactly equal.** Repeated values make the count jump over the target.
- **Counting different values instead of cells.** The 2 in the 3 × 3 table counts twice.

### Implementation mistakes

> [!MISTAKE] Computing n · n in int
> With `int` arithmetic, n · n overflows from n = 46,341 on. For n = 999999 such a version printed 1 instead of 186682420008 (reproduced). All small tests still pass.

- **Leaving out `min(n, …)`.** Row 1 then counts X entries although it has only n. For n = 5 this prints 6 instead of 8, and for n = 3 it still prints 3, so the official example does not reveal it (reproduced).
- **`middle = n · n / 2`.** One position too low: n = 5 prints 6 instead of 8 (reproduced). Again n = 3 looks right.
- **`count > middle` in the check.** One position too high: n = 3 prints 4 (reproduced).
- **`hi = mid − 1` when the count is large enough.** It discards the answer: n = 7 prints 11, which is not even in the table (reproduced).

## 12. Pattern recognition

**The pattern:** find the k-th smallest element of a large set by binary searching its *value*, with a check that counts how many elements are at most that value.

**Signals in the problem statement:**

- "Middle element", "median" or "k-th smallest" of a set that is far too large to list.
- The set has structure: sorted rows, multiples, sums or products of two choices.
- "How many are at most X?" is easy to answer.

**Related problems in this list:**

- [[cses-factory-machines|Factory Machines]]: the same sum of divisions, but the search variable is the numerator, a time.
- [[cses-array-division|Array Division]]: binary search on the answer with a greedy check.
- [[nc-median-of-two-sorted-arrays|Median of Two Sorted Arrays]]: a median without merging, by searching a cut position.
- [[nc-koko-eating-bananas|Koko Eating Bananas]]: a sum of divisions as the check, with the divisor as the search variable.

**Takeaway:** when you cannot list the elements but can count those up to X, search the value. The first X whose count reaches k is the k-th smallest element, and it is always a real element.

## 13. 60-second revision card

**Key insight:** row i has min(n, ⌊X / i⌋) entries that are at most X. The middle number is the first X where these add up to at least (n² + 1) / 2.

**Invariant:** the count at `hi` reaches the middle position; the count of every value below `lo` does not.

**Complexity:** O(n log n) time, 40 passes over the rows at the limit; O(1) auxiliary space.

**Code skeleton:**

```java title="Multiplication Table, binary search on the value"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;

public class Main {
    public static void main(String[] args) throws IOException {
        long n = Long.parseLong(new BufferedReader(new InputStreamReader(System.in)).readLine().trim());
        long middle = (n * n + 1) / 2, lo = 1, hi = n * n;
        while (lo < hi) {
            long mid = lo + (hi - lo) / 2, count = 0;
            for (long i = 1; i <= n; i++) count += Math.min(n, mid / i);
            if (count >= middle) hi = mid; else lo = mid + 1;
        }
        System.out.println(lo);
    }
}
```

**Main traps:**

- n · n in `long`.
- `min(n, X / i)`: a row has only n entries.
- `count ≥ middle` with `middle = (n² + 1) / 2`, not `==` and not `>`.
- Test with n = 5: several bugs still print the right answer for n = 3.

**What to say in one breath:** "I can't list 10^12 products, but for a value X I can count the entries up to X with one division per row. The count never decreases, so I binary search the first X that has at least half of the entries at or below it. That X is in the table, because the count increases there."
