---
problemId: cses-grid-paths-ii
title: Grid Paths II
source: cses
sourceUrl: https://cses.fi/problemset/task/1078
difficulty: hard
patterns: [counting, combinatorics, inclusion-exclusion, dp, sorting]
relatedLessons: [a11-grid-dp, a11-2d-dp, a2-sorting-based, a1-comparable-comparator, a1-time-complexity]
companies: []
timeToSolve: 40
---

## 1. Problem restatement

You have a square grid with n rows and n columns. You start in the top-left square (1, 1) and want to reach the bottom-right square (n, n). Each step goes one square to the right or one square down. Some squares contain a trap, and you may not enter them. Count the different paths and print the count modulo 10^9 + 7, that is, its remainder when divided by 10^9 + 7.

**Example 1** (the CSES example)

```text
Input        Output
3 1          2
2 2
```

The only trap is in the middle of a 3 × 3 grid. You can go around it along the top and right border, or along the left and bottom border.

**Example 2** (an extra example)

```text
Input        Output
4 3          2
3 3
2 2
2 4
```

The traps are in the squares (3, 3), (2, 2) and (2, 4), each given as row and column. Without traps there would be 20 paths. Only 2 of them avoid all three traps.

**What the problem statement guarantees**

- 1 ≤ n ≤ 10^6 and 1 ≤ m ≤ 1000, where m is the number of traps.
- 1 ≤ y, x ≤ n for a trap in row y and column x.
- There is no trap in the top-left or bottom-right square, and at most one trap in each square.
- Time limit: 1 second (memory limit 512 MB).

## 2. Practice first: try it before reading on

If you have not solved this yet, stop here and try. Look at the two limits before you start. One of them is large, the other one is small.

**How to practise**

1. Set a timer for 40 minutes and talk out loud.
2. How many squares does the largest grid have? What does this say about filling it square by square?
3. Count the paths in a 4 × 4 grid without traps. Then add one trap, then two.
4. With two traps, find a path that hits both, and see what it does to your calculation.
5. Test with both examples, and with traps in (1, 2) and (2, 1), which close the way.

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> How many paths are there between two squares if there are no traps at all? You don't need a grid for that. Then think about one trap: how many paths go through it?

> [!HINT] Hint 2: the kind of tool you need
> A path with d steps down and r steps right is a choice of d places among d + r steps, which is a binomial coefficient. Tables of factorials answer that at once. Paths that hit several traps would be subtracted several times. Give each bad path one fixed trap at which you count it.

> [!HINT] Hint 3: almost the whole plan
> Sort the traps by row, then by column, and put the target at the end. For each stop i, compute `first[i]`, the number of ways to reach it without touching any earlier trap. Start with all paths to i. For each earlier trap j that is not to the right of i, subtract `first[j]` times all paths from j to i. These are the paths whose first trap is j. The value of the target is the answer.

**Check yourself before revealing the walkthrough**

- [ ] Example 1 gives 2, Example 2 gives 2
- [ ] n = 2 with traps (1, 2) and (2, 1) gives 0
- [ ] n = 4 with traps (2, 3) and (2, 2), in this order, gives 5
- [ ] I can say why no path is subtracted twice
- [ ] I can say how large my tables of factorials must be

## 3. Interview script: understand the problem (≈3 min)

**Me:** I move only right and down, so a path never comes back. The traps are given as row first, then column?

**Interviewer:** Yes, y and then x. The square (1, 1) is top-left.

**Me:** Each path has n − 1 steps down and n − 1 steps right. Let me fill Example 2 by hand. Each square gets the number of ways to reach it: the ways of the square above plus the ways of the square on the left.

```text
         col 1  col 2  col 3  col 4
row 1      1      1      1      1
row 2      1      X      1      X          X = trap, 0 ways
row 3      1      1      X      0
row 4      1      2      2      2
```

**Me:** The answer is 2. The square (3, 4) has no trap, but it can't be reached.

**Interviewer:** Good. Would you do that for the real input?

**Me:** For n = 10^6 the grid has 10^12 squares. That's too much. But there are at most 1000 traps, so nearly all of the grid is empty. I should work with the traps, not with the squares.

**Interviewer:** Go on in this direction.

**Me:** One question about the limits. There is at least one trap, and it may not be on the start or the target. So n = 1 can't really occur?

**Interviewer:** Right, the smallest real input is n = 2.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| n ≤ 10^6 | Up to 10^12 squares. No step per square, but one step per row is fine. |
| m ≤ 1000 | All pairs of traps are about 500,000. That is cheap. |
| No trap on the start or the target | No special case for them. |
| At most one trap per square | No trap is counted twice. |
| Modulo 10^9 + 7 | A prime, so dividing is possible by using an inverse. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| The input gives row, then column | I read y before x. |
| The answer can be 0 | The traps may close every way. Then I print 0. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| The traps come in any order | Example 2 is unsorted. If my method needs an order, I sort. |
| n = 1 would give 1 | One square, one path without steps. The limits exclude it, but the code should not crash. |

### Edge cases I will keep in mind

- The smallest grid, n = 2 with one trap.
- Traps that close the way completely.
- Two traps in the same row, given from right to left.
- A trap on the border.
- n = 10^6 with 1000 traps, where each trap can be reached from all earlier ones.

## 4. Think out loud: from first idea to best solution

> "Walking all paths is the definition, and filling the grid is the standard improvement. Both look at squares. The grid is almost empty, though. Between two traps, I can compute the number of paths with one formula. The difficulty is a path that hits several traps. I'll assign it to its first trap."

### Approach 1: Walk every path (too slow)

#### What I say out loud

> "From each square I go down and I go right, and add up both results. Outside the grid or on a trap there are 0 ways. On the target there is 1."

#### Intuition

These are all calls for Example 1, except the four that leave the grid:

```mermaid title="Example 1: walk(row, column) and what each call returns"
flowchart TD
    A["1,1 returns 2"] --> B["2,1 returns 1"]
    A --> C["1,2 returns 1"]
    B --> D["3,1 returns 1"]
    B --> E["2,2 trap: 0"]
    D --> F["3,2 returns 1"]
    F --> G["3,3 target: 1"]
    C --> H["2,2 trap: 0"]
    C --> I["1,3 returns 1"]
    I --> J["2,3 returns 1"]
    J --> K["3,3 target: 1"]
```

Notice that the square 2,2 is asked twice. In a larger grid, each square is asked once for every path that leads to it.

#### Algorithm

1. Mark the traps in a table.
2. `walk(y, x)`: return 0 outside the grid or on a trap, and 1 on the target.
3. Otherwise return `walk(y + 1, x) + walk(y, x + 1)`.

#### Why it is correct

Each path begins with a step down or a step right. These two groups have no path in common, and together they are all paths. So the sum is right for each square, if it is right for the two next squares.

#### Dry run

Example 1, in the order of the calls. The program makes 15 calls.

| Call | What happens | Returns |
|---|---|---|
| (4, 1), (4, 2), (2, 4), (1, 4), each at its moment | outside the grid | 0 |
| (3, 3), from (3, 2) | target | 1 |
| (3, 2) | down is outside, right is the target | 1 |
| (3, 1) | down is outside, right gives 1 | 1 |
| (2, 2), from (2, 1) | trap | 0 |
| (2, 1) | 1 + 0 | 1 |
| (2, 2), from (1, 2) | trap | 0 |
| (3, 3), from (2, 3) | target | 1 |
| (2, 3) | 1 + 0 | 1 |
| (1, 3) | 1 + 0 | 1 |
| (1, 2) | 0 + 1 | 1 |
| (1, 1) | 1 + 1 | **2** |

#### Java code

```java title="Approach 1: walk every path (only for small n)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    static int n;
    static boolean[][] trap;

    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        n = read(in);
        int m = read(in);
        trap = new boolean[n + 1][n + 1];                       // rows and columns 1..n
        for (int i = 0; i < m; i++) trap[read(in)][read(in)] = true;
        System.out.println(walk(1, 1) % 1_000_000_007);
    }

    /** The number of ways from the square (y, x) to the target. */
    static long walk(int y, int x) {
        if (y > n || x > n || trap[y][x]) return 0;
        if (y == n && x == n) return 1;
        return walk(y + 1, x) + walk(y, x + 1);
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

#### Time complexity

**O(C(2n, n))** in the worst case: every path is walked separately. An empty 17 × 17 grid already has 601,080,390 paths.

#### Space complexity

**O(n²)** for the table of traps, and up to 2n − 1 nested calls, or 2n with a call outside the grid.

#### The bridge to the next approach

> "The result for a square is always the same, but it's computed again for each path that arrives there. So I compute it once per square and store it. The order is easy: row by row, from left to right."

### Approach 2: Fill the grid row by row (too slow)

#### What I say out loud

> "For each square I count the ways to reach it: ways from above plus ways from the left. A trap gets 0. I need only one row in memory. Before I overwrite a square, it still holds the value of the row above."

#### Intuition

This is the method of [[cses-grid-paths-i|Grid Paths I]], where it's explained in detail. The last step to a square comes from above or from the left, so the two counts are added. That is what I did by hand in section 3.

#### Algorithm

1. Sort the traps in reading order: by row, then by column.
2. Start with `ways[1] = 1` and 0 everywhere else, as if this were a row above the grid.
3. For each row, go from left to right. On a trap, write 0 and go to the next trap in the list. Otherwise write `ways[x] + ways[x - 1]`.
4. The answer is `ways[n]` after the last row.

#### Why it is correct

When square (y, x) is computed, `ways[x]` still belongs to row y − 1, and `ways[x - 1]` already belongs to row y. So the sum contains the paths whose last step goes down and the paths whose last step goes right. The place `ways[0]` always stays 0.

#### Dry run

Example 2, the row after each line of the grid.

| Row | Traps | ways[1] to ways[4] |
|---|---|---|
| 1 | none | 1, 1, 1, 1 |
| 2 | columns 2 and 4 | 1, 0, 1, 0 |
| 3 | column 3 | 1, 1, 0, 0 |
| 4 | none | 1, 2, 2, **2** |

#### Java code

```java title="Approach 2: fill the grid row by row (only for small n)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;
import java.util.Arrays;

public class Main {
    static final int MOD = 1_000_000_007;

    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in), m = read(in);
        long[] trap = new long[m];                              // sorted by row, then by column
        for (int i = 0; i < m; i++) trap[i] = read(in) * 10_000_000L + read(in);
        Arrays.sort(trap);
        System.out.println(fillRows(n, trap));
    }

    static int fillRows(int n, long[] trap) {
        int[] ways = new int[n + 1];                            // ways[x] = ways to column x of this row
        ways[1] = 1;
        int next = 0;                                           // the next trap in reading order
        for (int y = 1; y <= n; y++) {
            for (int x = 1; x <= n; x++) {
                if (next < trap.length && trap[next] == y * 10_000_000L + x) {
                    ways[x] = 0;
                    next++;
                } else {
                    ways[x] = (ways[x] + ways[x - 1]) % MOD;    // from above and from the left
                }
            }
        }
        return ways[n];
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

A trap is stored as one `long`: the row times 10^7 plus the column. So sorting the numbers sorts by row, then by column. This way I don't need a table with n² marks.

#### Time complexity

**O(n² + m log m)**. For n = 10^6 that is 10^12 squares. At a rough 10^8 steps per second it takes hours.

#### Space complexity

**O(n + m)**: one row and the list of traps.

#### The bridge to the next approach

> "The table does the same addition in 10^12 squares, although at most 1000 of them are special. Between two squares without traps, the number of paths is a binomial coefficient. So I start with all paths and subtract those through a trap. With one trap that works. With two traps, a path through both is subtracted twice.
>
> I could correct that with inclusion-exclusion over groups of traps, but 1000 traps have 2^1000 groups. Instead I look for one fixed place at which each bad path is counted."

### Approach 3: Group the bad paths by their first trap (recommended)

#### What I say out loud

> "Every bad path has a first trap. So I count bad paths by their first trap, and then nothing is counted twice. For each trap I need the number of ways to reach it without hitting another trap before. That's the same question as for the target. So I treat the target as the last stop, sort all stops, and compute them one after the other."

#### Intuition

**All paths between two squares.** To go d squares down and r squares right, I need d + r steps. I choose which d of them go down. So there are

```text
paths(d, r)  =  C(d + r, d)  =  (d + r)! / (d! · r!)
```

For the whole 4 × 4 grid, that's C(6, 3) = 20. [[cses-binomial-coefficients|Binomial Coefficients]] shows how to answer this quickly modulo a prime: store all factorials and the inverses of all factorials. An inverse of x is a number that does the job of dividing by x.

**Subtracting everything goes wrong.** In Example 2, 12 of the 20 paths go through (2, 2), 4 go through (2, 4), and 12 go through (3, 3). If I subtract all of them, I get 20 − 28 = −8. A path through (2, 2) and (3, 3) was subtracted twice.

**The first trap.** Now I sort the 20 paths by the first trap they hit:

```text
first trap (2,2)      2 ways to get there,  then 6 ways on     12 paths
first trap (2,4)      2 ways to get there,  then 1 way  on      2 paths
first trap (3,3)      2 ways to get there,  then 2 ways on      4 paths
no trap at all                                                  2 paths
                                                        sum    20 paths
```

Here "ways to get there" means: without a trap on the way. After the first trap, everything is allowed, also more traps.

For (2, 4) there are 4 paths, but 2 of them hit (2, 2) before. So 2 are left. This is the same calculation, one level smaller. That's why it works step by step:

```mermaid title="Example 2: the number on an arrow is the count of all paths between two stops"
flowchart LR
    S["start (1,1)"] -->|4| B["(2,4): first = 4 − 2·1 = 2"]
    S -->|2| A["(2,2): first = 2"]
    S -->|6| C["(3,3): first = 6 − 2·2 = 2"]
    A -->|1| B
    A -->|2| C
    A -->|6| T["target (4,4): 20 − 2·6 − 2·1 − 2·2 = 2"]
    B -->|1| T
    C -->|2| T
    S -->|20| T
```

Notice that there is no arrow between (2, 4) and (3, 3). From column 4 you can't go back to column 3.

**The order.** To compute `first` for a stop, I need `first` of all traps that a path can visit before it. Such a trap is not further down and not further right. If I sort by row and then by column, it comes earlier in the list.

#### Algorithm

1. Read the traps, add the target (n, n), and sort by row, then by column.
2. Fill the tables `fact` and `inverse` up to 2n.
3. For each stop i in this order: start with `paths(y - 1, x - 1)`, all paths from the start.
4. For each earlier stop j whose column is not larger than x: subtract `first[j] * paths(from j to i)`.
5. Print `first` of the target. It is the last one in the list, because (n, n) has the largest row and the largest column.

#### Why it is correct

**Invariant:** when stop i is finished, `first[i]` is the number of paths from the start to i that touch no trap before i.

Take all paths from the start to i and look at the ones that do touch a trap before i. Each of them has exactly one first trap j.

- *Trap j is subtracted.* A path moves only down and right. So j has a row and a column that are not larger than those of i. In the sorted list j is before i, and the column test lets it pass.
- *The number is right.* A path to i with first trap j consists of two parts: a path to j without an earlier trap, and any path from j to i. The parts can be combined freely. So there are `first[j] · paths(j to i)` such paths. By the invariant, `first[j]` is already right.
- *Nothing is subtracted twice*, because a path has only one first trap.

What is left are the paths to i without a trap. For the target, this is the answer.

**A trap that is skipped.** An earlier stop j has a row that is at most the row of i. If its column is larger, no path leads from j to i. So 0 paths would be subtracted.

**The 30-second version to say to the interviewer:**

> "The number of paths between two squares is a binomial coefficient, and I get it from tables of factorials. From all paths to the target I subtract the bad ones, grouped by their first trap. For a trap j that is the number of ways to reach j without an earlier trap, times all paths from j to the target. The first factor is the same problem for j. So I sort the traps by row and column, add the target at the end, and compute the values in this order. With 1000 traps these are half a million pairs."

#### Dry run

Example 2. After sorting, the stops are (2, 2), (2, 4), (3, 3), (4, 4).

| i | Stop | All paths | j | Stop j | Subtract | first[i] |
|---|---|---|---|---|---|---|
| 0 | (2, 2) | 2 | | | | 2 |
| 1 | (2, 4) | 4 | 0 | (2, 2) | 2 · 1 | 2 |
| 2 | (3, 3) | 6 | 0 | (2, 2) | 2 · 2 | 2 |
| 2 | (3, 3) | | 1 | (2, 4) | column 4 > 3, skipped | 2 |
| 3 | (4, 4) | 20 | 0 | (2, 2) | 2 · 6 | 8 |
| 3 | (4, 4) | | 1 | (2, 4) | 2 · 1 | 6 |
| 3 | (4, 4) | | 2 | (3, 3) | 2 · 2 | **2** |

#### Java code

```java title="Approach 3: group the bad paths by their first trap (recommended)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;
import java.util.Arrays;

public class Main {
    static final long MOD = 1_000_000_007;
    static long[] fact, inverse;                                // i! and its inverse, modulo MOD

    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in), m = read(in);
        int[][] stop = new int[m + 1][2];
        for (int i = 0; i < m; i++) stop[i] = new int[] {read(in), read(in)};
        stop[m] = new int[] {n, n};                             // the target is the last stop
        Arrays.sort(stop, (a, b) -> a[0] != b[0] ? Integer.compare(a[0], b[0]) : Integer.compare(a[1], b[1]));
        prepare(2 * n);

        long[] first = new long[m + 1];                         // first[i] = ways to stop i without an earlier trap
        for (int i = 0; i <= m; i++) {
            int y = stop[i][0], x = stop[i][1];
            first[i] = paths(y - 1, x - 1);
            for (int j = 0; j < i; j++) {
                if (stop[j][1] > x) continue;                   // stop j is to the right of stop i
                first[i] -= first[j] * paths(y - stop[j][0], x - stop[j][1]) % MOD;
                if (first[i] < 0) first[i] += MOD;
            }
        }
        System.out.println(first[m]);
    }

    /** The number of ways to go down squares down and right squares to the right, without any trap. */
    static long paths(int down, int right) {
        return fact[down + right] * inverse[down] % MOD * inverse[right] % MOD;
    }

    static void prepare(int largest) {
        fact = new long[largest + 1];
        inverse = new long[largest + 1];
        fact[0] = 1;
        for (int i = 1; i <= largest; i++) fact[i] = fact[i - 1] * i % MOD;
        inverse[largest] = power(fact[largest], MOD - 2);
        for (int i = largest; i >= 1; i--) inverse[i - 1] = inverse[i] * i % MOD;
    }

    static long power(long base, long e) {
        long result = 1;
        for (long square = base; e > 0; e >>= 1) {
            if ((e & 1) == 1) result = result * square % MOD;
            square = square * square % MOD;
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

**O(n + m²)**. The two tables need about 2 · 2n = 4 · 10^6 multiplications. There are at most 1000 · 1001 / 2 = 500,500 pairs of stops, with three multiplications each. Sorting m + 1 stops is O(m log m), less than the pairs.

On my laptop, the whole program took about 0.1 seconds for n = 10^6 and 1000 traps on one diagonal line, where no pair is skipped (four runs with JDK 17, including the start of the JVM).

#### Space complexity

**O(n + m)**: two tables with 2n + 1 `long` values, 32 MB together, and the stops.

## 5. Comparison table

n = side of the grid, m = number of traps. Nothing here depends on chance.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Walk every path (too slow) | O(C(2n, n)) | O(C(2n, n)) | O(n²) |
| 2. Fill the grid (too slow) | O(n² + m log m) | O(n² + m log m) | O(n + m) |
| 3. First trap | O(n + m²) | O(n + m²) | O(n + m) |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Walk every path (too slow) | Three lines | Exponential | To explain the question |
| 2. Fill the grid (too slow) | No modular division, any number of traps | 10^12 squares | If n is at most some thousands, or if traps fill a large part of the grid |
| 3. First trap | Hardly depends on n | Needs few traps and a prime modulus | The answer here |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 3. Mention Approach 2 first in one sentence, because it shows that you know the standard method and why it fails here.

**Is it optimal?** I don't know a simple method that is faster than m² for general traps. The input has only m lines, so a lower bound from reading it is O(m). With m ≤ 1000, the m² part is smaller than the preparation of the tables. So there is nothing to gain here.

**When another one is better in practice:** for n = 1000 and 100,000 traps, m² would be 10^10, but the grid has only 10^6 squares. Then Approach 2 wins. Compare n² and m² before you choose.

**Where to stop:** after Approach 3. The table `inverse` could be half as long, since no single distance is larger than n − 1. That saves 8 MB of 512, so I'd leave it.

## 7. Interview script: code it and test it

### What I say while coding

> "I store row and column in this order, like the input."

> "The target is one more stop. So the last value in the list is the answer, and I need no second loop."

> "The comparator looks at the row first, and at the column if the rows are equal. The second part matters for two traps in one row."

> "`paths` takes the number of steps down and right, not coordinates. From (1, 1) to (y, x) that's y − 1 and x − 1."

> "The tables go up to 2n, because down + right can be 2n − 2."

> "After subtracting I add the modulus if the value is negative."

### Testing out loud

**The normal case, Example 2:** traced above. It prints `2`. Correct.

**Example 1:** the trap (2, 2) has 2 paths. The target has 6, minus 2 · 2. It prints `2`. Correct.

**The smallest grid, n = 2 with the trap (1, 2):** the trap has 1 path. The target has 2 − 1 · 1 = 1. It prints `1`. Correct.

**The way is closed, n = 2 with (1, 2) and (2, 1):** 2 − 1 · 1 − 1 · 1 = 0. The second trap is not reduced by the first one, because (1, 2) is to the right of (2, 1). It prints `0`. Correct.

**Two traps in one row, n = 4 with (2, 3) and (2, 2) in this order:** after sorting, (2, 2) comes first with 2. Then (2, 3) has 3 − 2 · 1 = 1. The target has 20 − 2 · 6 − 1 · 3 = 5. It prints `5`. Correct.

**A trap on the border, n = 4 with (1, 2):** 20 − 1 · 10 = 10. It prints `10`. Correct: all paths must start with a step down, and by symmetry that's half of them.

**The largest case, n = 10^6 with 1000 traps on a line:** each trap can be reached from all earlier ones. My tests compute the answer a second way, by grouping the paths by their *last* trap, and both agree.

**Official tests:** the site stores all ten CSES tests. Five have n = 100, and five have n = 10^6, each with 1000 traps. Approach 3 passes all ten, and Approach 2 passes the five small ones. I didn't run Approach 2 on the large ones. Approach 1 is hopeless even for n = 100, so I ran it on none of them. My own tests check it for n up to 10.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 3 min | Row and column, limits, answer 0 |
| Grid table | 4 min | The rule, 10^12 squares |
| Paths without traps | 4 min | The binomial coefficient |
| Several traps | 9 min | The double subtraction, the first trap, the order |
| Code | 9 min | Tables, sorting, two loops |
| Test | 5 min | Example 2, a closed grid, one row |
| Challenges and follow-ups | 9 min | The proof, other limits |
| Reserve | 2 min | |

**Where the time should go:** into the sentence "each bad path has exactly one first trap". Everything else is known technique.

**If you get stuck:**

1. Solve it with one trap. Then add a second trap that lies behind the first one, and find the path that is subtracted twice.
2. If you forget how to divide modulo a prime, say so and write `paths` as a function that you fill in later. The idea with the first trap doesn't depend on it.
3. If your result is wrong, compare it with the table of Approach 2 on a 4 × 4 grid.

## 9. Interviewer challenges

### About the counting

#### Why the first trap? Could you use the last one, or any other?

**What they are testing:** whether you understand what makes the groups disjoint.

**How to reason:** what must a rule do so that each path belongs to one group?

**What I say:** "I need a rule that picks exactly one trap for each bad path. The last trap works as well. Then I count all paths to the trap, and multiply by the ways from the trap to the target without another trap. In this case I'd compute from the target backwards. 'Any trap' doesn't work, because then a path with three traps is in three groups."

**Nuance:** my tests use the version with the last trap as the second opinion. It has the same cost.

#### Why may you allow traps after the first one?

**What they are testing:** whether the product is understood or only copied.

**How to reason:** what are we counting at this moment, good paths or bad ones?

**What I say:** "I'm counting bad paths here. A path that hits trap j is already bad, so it doesn't matter what it does later. If I excluded later traps, I'd miss the paths with two traps, and too little would be subtracted."

**Nuance:** the mistake in the other direction is to use all paths to j instead of `first[j]`. For Example 2, this gives 999999999, which stands for −8.

#### Is this inclusion-exclusion?

**What they are testing:** the connection between two views.

**How to reason:** replace `first[j]` by its own formula, again and again.

**What I say:** "Yes, if I unfold it. Each `first[j]` contains subtractions of earlier traps. In the end I get a sum over all chains of traps, with a minus sign for each trap in the chain. That's inclusion-exclusion over groups of traps. Groups that don't form a chain contribute 0, since no path visits them all. There can be up to 2^1000 chains, but the table adds them up in m² steps."

**Nuance:** the version with the first trap needs no signs in the proof. That's why I explain it this way.

### About the code

#### Do I have to sort? What happens if I don't?

**What they are testing:** whether you know which order the computation needs.

**How to reason:** which values must be finished before stop i?

**What I say:** "All traps that a path can visit before i must be finished. They have a row and a column that are at most those of i. Sorting by row and then by column guarantees this. Without sorting, `first[j]` might be missing. In my code it even crashes: for Example 2 the number of steps down becomes −1, and the array access fails."

**Nuance:** sorting by the row alone isn't enough. For the traps (2, 3), (2, 2) in a 4 × 4 grid, the program then prints 1000000006 instead of 5. Sorting by y + x is also correct, because each step increases this sum by one.

#### What if I mix up rows and columns when reading?

**What they are testing:** whether you can judge which mistakes matter.

**How to reason:** mirror the grid at the diagonal from the start to the target.

**What I say:** "Here the answer stays the same. If I swap rows and columns everywhere, the grid is mirrored, and the start and the target stay in place. Each path becomes a mirrored path. I'd still read it correctly, because the program is easier to follow."

**Nuance:** this is only true because the grid is a square and the target is on the diagonal. I ran the swapped version on a random case with n = 10^6 and got the same number.

## 10. Follow-up questions the interviewer might ask

**"Count the paths that visit a certain square and avoid the traps."**
Split the path there. Multiply the answers of two problems: from the start to the square, and from the square to the target. O(n + m²) time, O(n + m) space.

**"You may step on at most one trap."**
Compute `first[i]` as before, and from the target backwards `last[i]`, the ways from trap i to the target without another trap. A path with exactly one trap i is counted by `first[i] · last[i]`. Add up over all traps, and add the paths without any trap. O(n + m²) time, O(n + m) space.

**"What if there are 10^5 traps, but n is 2000?"**
Then use the grid row by row: 4 · 10^6 squares. O(n² + m log m) time, O(n + m) space.

**"What if a diagonal step is allowed too?"**
Then the number of paths between two squares is no longer one binomial coefficient. It becomes a sum over the number of diagonal steps, with up to n terms. The idea with the first trap stays the same. O(m² · n) time if I compute each sum directly, which is too slow for the full limits. O(n + m) space.

**"What if the grid has three dimensions?"**
The paths between two cells are (a + b + c)! / (a! · b! · c!). Sort by all three coordinates, and check both other coordinates before subtracting. O(n + m²) time, O(n + m) space, with tables up to 3n.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Subtracting all paths through each trap.** Example 1 is still right, because it has one trap. Example 2 gives `999999999` instead of 2 (verified).
- **Filling the grid because it is familiar.** Compute n² first. 10^12 squares don't fit into any time limit.
- **Allowing only paths without further traps after trap j.** Then paths with two traps are never subtracted.
- **Thinking that every free square can be reached.** In Example 2, (3, 4) has 0 ways.

### Implementation mistakes

> [!MISTAKE] Sorting by the row only
> Two traps in the same row can then stay in the wrong order. n = 4 with (2, 3) and (2, 2) prints `1000000006` instead of 5 (verified). Example 2 still gives the right answer, so the bug hides.

- **No sorting at all.** Example 2 ends with an `ArrayIndexOutOfBoundsException` (verified).
- **Leaving out the test of the column.** The number of steps to the right becomes negative, and the array access fails (verified with Example 2).
- **Using coordinates instead of steps.** With `paths(y, x)` for the start, Example 1 gives `8` instead of 2 (verified).
- **Tables only up to n.** The access `fact[4]` fails for n = 3 (verified). The sum of both distances is up to 2n − 2.
- **Not repairing negative values.** Small examples stay right. For one random case with n = 10^6, the program printed 223760845 instead of 313775542 (verified).

## 12. Pattern recognition

**The pattern:** count the good things as all minus bad, and give each bad thing one fixed place where it is counted: its first bad event.

**Signals in the problem statement:**

- A huge space, but only a few special places.
- Without the special places, there is a formula.
- m ≤ 1000 next to n ≤ 10^6 suggests work on pairs of the m things.

**Related problems in this list:**

- [[cses-grid-paths-i|Grid Paths I]]: the same question for small grids.
- [[cses-binomial-coefficients|Binomial Coefficients]]: the tables of factorials and inverses.
- [[nc-unique-paths|Unique Paths]]: the formula for an empty grid.
- [[nc-unique-paths-ii|Unique Paths II]]: traps in a small grid.
- [[cses-prime-multiples|Prime Multiples]]: a bad number gets one fixed prime, its largest.
- [[cses-bracket-sequences-ii|Bracket Sequences II]]: all paths minus bad paths, where the bad ones are counted at their first mistake.

**Takeaway:** if you subtract too much, ask for the first moment at which something goes wrong. Each bad object has exactly one.

## 13. 60-second revision card

**Key insight:** each bad path has exactly one first trap. So bad paths to i = the sum over earlier traps j of `first[j]` · all paths from j to i.

**Invariant:** `first[i]` is the number of paths to stop i that touch no trap before it. The target is the last stop.

**Complexity:** O(n + m²) time, O(n + m) space.

**Code skeleton:**

```java title="Grid Paths II, grouped by the first trap"
import java.util.Arrays;
import java.util.Scanner;

public class Main {
    static final long MOD = 1_000_000_007;
    static long[] fact, inverse;

    public static void main(String[] args) {
        Scanner in = new Scanner(System.in);
        int n = in.nextInt(), m = in.nextInt();
        int[][] stop = new int[m + 1][];
        for (int i = 0; i < m; i++) stop[i] = new int[] {in.nextInt(), in.nextInt()};
        stop[m] = new int[] {n, n};
        Arrays.sort(stop, (a, b) -> a[0] != b[0] ? Integer.compare(a[0], b[0]) : Integer.compare(a[1], b[1]));
        prepare(2 * n);

        long[] first = new long[m + 1];
        for (int i = 0; i <= m; i++) {
            first[i] = paths(stop[i][0] - 1, stop[i][1] - 1);
            for (int j = 0; j < i; j++) {
                if (stop[j][1] > stop[i][1]) continue;
                long after = paths(stop[i][0] - stop[j][0], stop[i][1] - stop[j][1]);
                first[i] = (first[i] + (MOD - first[j]) * after) % MOD;
            }
        }
        System.out.println(first[m]);
    }

    static long paths(int down, int right) {
        return fact[down + right] * inverse[down] % MOD * inverse[right] % MOD;
    }

    static void prepare(int largest) {
        fact = new long[largest + 1];
        inverse = new long[largest + 1];
        fact[0] = 1;
        for (int i = 1; i <= largest; i++) fact[i] = fact[i - 1] * i % MOD;
        long power = 1, square = fact[largest];
        for (long e = MOD - 2; e > 0; e >>= 1, square = square * square % MOD) if ((e & 1) == 1) power = power * square % MOD;
        inverse[largest] = power;
        for (int i = largest; i >= 1; i--) inverse[i - 1] = inverse[i] * i % MOD;
    }
}
```

**Main traps:**

- Sort by row *and* column.
- Skip a stop that is further right.
- `first[j]`, not all paths to j.
- Tables up to 2n.
- Repair negative remainders.

**What to say in one breath:** "Between two squares there are C(down + right, down) paths. From all paths to the target I subtract the bad ones, grouped by the first trap they hit: ways to reach it cleanly, times all ways on. The clean ways are the same problem, so I sort the traps by row and column, treat the target as the last stop, and do m squared steps."
