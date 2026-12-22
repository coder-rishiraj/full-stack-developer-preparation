---
problemId: cses-coin-arrangement
title: Coin Arrangement
source: cses
sourceUrl: https://cses.fi/problemset/task/2180
difficulty: hard
patterns: [additional, greedy, prefix-suffix, dynamic-programming]
relatedLessons: [a10-local-vs-global, a2-prefix-suffix, a11-1d-dp, a9-permutations, a10-sorting-greedy]
companies: []
timeToSolve: 45
---

## 1. Problem restatement

A grid has two rows and n columns. Each cell holds some coins, maybe none. Altogether there are 2n coins, as many as there are cells. In one move you take one coin and put it into the cell to the left, to the right, above or below. Find the smallest number of moves after which every cell holds exactly one coin.

**Example 1** (the CSES example)

- Input: n = 4, top row `0 1 0 1`, bottom row `2 0 1 3`.
- Output: `5`
- Why: the spare coin at the bottom of column 1 goes up (1 move). The bottom cell of column 4 has two spare coins. One goes to the bottom cell of column 2 (2 moves), the other one to the top cell of column 3 (2 moves).

**Example 2** (an extra example)

- Input: n = 4, top row `3 1 0 1`, bottom row `1 0 2 0`.
- Output: `5`
- Why: one spare coin of the top left cell goes to the bottom cell of column 2 (2 moves), the other one to the top cell of column 3 (2 moves). The spare coin at the bottom of column 3 goes one step to the right (1 move).

**What the problem statement guarantees**

- 1 ≤ n ≤ 10^5.
- The total number of coins is 2n.
- Input: n, then the two rows with n numbers each. Output: one integer, the minimum number of moves.
- Time limit: 1 second (memory limit 512 MB).

## 2. Practice first: try it before reading on

If you have not solved this yet, stop here and try. The code will be very short. The difficulty is to be sure that it is right.

**How to practise**

1. Set a timer for 45 minutes and talk out loud.
2. Solve the version with only one row first. When is the number of moves forced?
3. Do Example 2 by hand. In column 3, the bottom cell has a spare coin and the top cell is empty. Is it a good idea to move that coin up?
4. Write a very slow program that is surely right, for n up to 3.
5. Compare your fast rule with it on all small grids, not only on the examples.

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> Do not follow single coins. Look at the border between two columns. How many coins are too many on the left side of it, in both rows together? Can you avoid moving them across?

> [!HINT] Hint 2: the kind of tool you need
> Go through the columns from left to right and keep one number per row: the surplus so far. It is negative if coins are missing. At each border you pay for both numbers. What happens if one is positive and the other negative?

> [!HINT] Hint 3: almost the whole plan
> Add the coins of the column minus 1 to each surplus. If the two have opposite signs, cancel them against each other at once, as far as possible, and pay 1 for each unit. Then add the absolute values of both numbers to the cost, and go to the next column.

**Check yourself before revealing the walkthrough**

- [ ] Example 2 gives 5, not 7
- [ ] A grid with all 2n coins in one corner gives n²
- [ ] I can explain why cancelling early is never worse than cancelling later
- [ ] I can say what a negative surplus means for the direction of the moves
- [ ] My total is a `long`

## 3. Interview script: understand the problem (≈4 min)

**Me:** Two rows, n columns, 2n coins. I want one coin in each cell, with as few moves as possible. A move takes one coin one step in one of four directions. May a cell hold many coins in between?

**Interviewer:** Yes. There is no limit.

**Me:** Then the coins don't disturb each other. Each coin can walk its own way, and the number of moves is the sum of the distances. My first idea: go through the empty cells from left to right, and fetch the nearest spare coin for each.

**Interviewer:** Try it on the second example.

**Me:**

```text
column        1   2   3   4
top           3   1   0   1
bottom        1   0   2   0

nearest coin first                  better
bottom 2 <- bottom 3   1 move       bottom 2 <- top 1      2 moves
top 3    <- top 1      2 moves      top 3    <- top 1      2 moves
bottom 4 <- top 1      4 moves      bottom 4 <- bottom 3   1 move
                       7 moves                             5 moves
```

**Me:** The first empty cell took the coin of the bottom row in column 3, because it was near. But the last cell needed that coin more. So "nearest first" is wrong.

**Interviewer:** What else can you look at?

**Me:** With a single row, I would count what crosses each border between two columns. If the first j cells have 5 coins too many, 5 coins must cross to the right. There is no choice. With two rows, the sum of both rows is forced in the same way. But how it's split between the rows is my decision, and a vertical move changes the split.

**Interviewer:** Do it for Example 1.

**Me:** Surplus of the top row and the bottom row, column by column. Column 1: top −1, bottom +1. I move one coin up, for 1 move, and both are 0. Column 2: top 0, bottom −1. One coin will have to come from the right: 1 move over the border. Column 3: top −1, bottom −1: 2 moves over the border. Column 4: top 1 − 1 − 1 = −1, bottom 3 − 1 − 1 = +1. One coin goes up. Total 1 + 1 + 2 + 1 = 5.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| 1 ≤ n ≤ 10^5 | Comparing all pairs of coins and cells is 4 · 10^10. One pass over the columns is ideal. |
| Exactly 2n coins | After the last column, the surplus of both rows together is 0. A solution always exists. |
| Only two rows | Two numbers describe the state at a border. |
| One coin, one step per move | A coin's cost is its distance: columns plus rows. |
| Time limit 1 s | 200,000 numbers: buffered input. |

The statement gives no upper limit for a single cell. It follows from the total: at most 2n = 200,000.

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| A cell may hold any number of coins during the process | Coins never block each other. The moves can be counted coin by coin. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| All numbers are 0 or more | They count coins. The statement does not say it separately. |

### Edge cases I will keep in mind

- Nothing to do: n = 1 with `1` and `1`.
- One column, one vertical move: `0` and `2`.
- Both rows have a surplus: `2 0` and `2 0`.
- Only vertical moves: `0 0 0` and `2 2 2`.
- All coins in one corner: `6 0 0` and `0 0 0`.
- All coins at the other end: `0 0` and `0 4`.

## 4. Think out loud: from first idea to best solution

> "I start with the direct version: give each coin a cell, in all possible ways. That shows what is counted. Then I go from coins to borders: for each border between columns, how many coins cross in the top row, and how many in the bottom row? That gives a table over one number per column. Finally I ask which entry of the table is worth keeping, and it's always a single one."

### Approach 1: Try all assignments of coins to cells (too slow)

#### What I say out loud

> "In the end each coin sits in its own cell. A coin that starts in one cell and ends in another needs at least the distance between them. And it can walk exactly that, because coins don't block each other. So I try all ways to give the 2n coins to the 2n cells, and take the smallest total distance."

#### Intuition

The distance on a grid without diagonal steps is the number of columns plus the number of rows between two cells. (This is called the **Manhattan distance**.)

The program takes the coins one after the other. Each one tries every free cell, and then the next coin does the same. At the end, the cell is freed again for the next try. This is a search through all **permutations**, see [[a9-permutations|Permutations]].

A smaller grid shows the tree: top `2 0`, bottom `1 1`. Two coins start at the top left (T1), one at the bottom left (B1), one at the bottom right (B2).

```mermaid title="Some of the 24 assignments for top 2 0, bottom 1 1"
flowchart TD
    S["no coin placed, 0 moves"] --> A["coin 1 (T1) to T1: 0"]
    S --> B["coin 1 (T1) to T2: 1"]
    A --> C["coin 2 (T1) to T2: 1"]
    A --> D["coin 2 (T1) to B1: 1"]
    C --> E["coin 3 to B1, coin 4 to B2: total 1"]
    C --> F["coin 3 to B2, coin 4 to B1: total 3"]
    D --> G["coin 3 to T2, coin 4 to B2: total 3"]
    D --> H["coin 3 to B2, coin 4 to T2: total 3"]
```

The best total is 1. Notice that one bad choice for coin 2 cannot be repaired later: both ways below it cost 3.

#### Algorithm

1. List the start cell of each coin.
2. `assign(coin)`: for each free cell, mark it as taken, add the distance, and call `assign(coin + 1)`. Then free the cell again.
3. When all coins have a cell, compare the total with the best one.

#### Why it is correct

- **No plan is cheaper.** At the end of any plan, each coin is in a different cell. So the plan is one of the assignments, and each coin has made at least as many moves as its distance.
- **Each assignment can be done** with exactly this number of moves. The coins walk one after the other, each on a shortest way. A cell may hold several coins in between.

#### Dry run

Example 2. The program finds these improvements, in this order. T3 means the top cell of column 3.

| Total | Coins from T1, T1, T1 | Coin from T2 | Coin from T4 | Coin from B1 | Coins from B3, B3 |
|---|---|---|---|---|---|
| 11 | T1, T2, T3 | T4 | B1 | B2 | B3, B4 |
| 9 | T1, T2, T3 | T4 | B2 | B1 | B3, B4 |
| 7 | T1, T2, T3 | T4 | B4 | B1 | B2, B3 |
| 5 | T1, T2, T3 | B2 | T4 | B1 | B3, B4 |

Prints 5, after 109,601 calls. The last row is the plan from Section 1 with the coins renamed: the coin from T2 moves down, and one from T1 takes its place. The number of moves is the same.

#### Java code

```java title="Approach 1: all assignments of coins to cells (only for small n)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.StringTokenizer;

public class Main {
    static BufferedReader in;
    static StringTokenizer st;
    static long best;

    public static void main(String[] args) throws IOException {
        in = new BufferedReader(new InputStreamReader(System.in));
        st = new StringTokenizer("");
        int n = nextInt();
        int[][] coins = new int[2][n];
        for (int[] row : coins) {
            for (int j = 0; j < n; j++) row[j] = nextInt();
        }
        int[][] from = new int[2 * n][];             // the start {row, column} of each coin
        int count = 0;
        for (int row = 0; row < 2; row++) {
            for (int j = 0; j < n; j++) {
                for (int c = 0; c < coins[row][j]; c++) from[count++] = new int[] {row, j};
            }
        }
        best = Long.MAX_VALUE;
        assign(from, 0, new boolean[2][n], 0);
        System.out.println(best);
    }

    /** Tries every free cell for the given coin and for all coins after it. */
    static void assign(int[][] from, int coin, boolean[][] taken, long moves) {
        if (coin == from.length) {
            best = Math.min(best, moves);
            return;
        }
        for (int row = 0; row < 2; row++) {
            for (int j = 0; j < taken[row].length; j++) {
                if (taken[row][j]) continue;
                taken[row][j] = true;
                int distance = Math.abs(from[coin][0] - row) + Math.abs(from[coin][1] - j);
                assign(from, coin + 1, taken, moves + distance);
                taken[row][j] = false;               // free the cell for the next try
            }
        }
    }

    static int nextInt() throws IOException {
        while (!st.hasMoreTokens()) st = new StringTokenizer(in.readLine());
        return Integer.parseInt(st.nextToken());
    }
}
```

#### Time complexity

**O((2n)!)** assignments. The number of calls is at most three times that. For n = 4 these are 40,320 assignments. For n = 10 it would be about 2.4 · 10^18.

#### Space complexity

**O(n)**: the list of coins, the marks for the cells, and a recursion that is 2n + 1 calls deep.

#### The bridge to the next approach

> "The dry run shows a lot of wasted work. Whether the coin from T1 goes to B2 itself, or pushes another coin down, is the same thing. Coins have no names. What matters is how many of them cross each border. For a border between two columns, the total of both rows is forced: it's the surplus on the left side. The only free number is how many of them cross in the top row. So I go column by column and store the best cost for each value of this one number."

### Approach 2: A table over the surplus of the top row (too slow)

#### What I say out loud

> "Let t be the surplus that the top row carries over the border behind column j. The bottom row then carries D − t, where D is the surplus of both rows together. D is fixed by the input. `best[t]` is the lowest cost so far with this t. In each column, new coins arrive, then vertical moves change t by 1 each, and then I pay for the border."

#### Intuition

A positive surplus means that coins move to the right over the border. A negative surplus means that coins are missing on the left, and that they will come from the right. In both cases, each unit costs one move at this border.

```text
              column j      | border |     column j + 1
top row     surplus t       |  |t|   |     t + (coins on top) - 1
              ^             |        |
              | v moves up  |        |
bottom row  surplus D - t   | |D-t|  |     D - t + (coins below) - 1
```

A coin that moves up in column j raises t by 1 and lowers the bottom surplus by 1. The sum D does not change.

This is **dynamic programming** along the columns: everything about the past that matters for the future is the number t. (See [[a11-1d-dp|1D DP]].)

#### Algorithm

1. Before column 1, only t = 0 is possible, with cost 0.
2. For each column:
   - **Coins arrive:** t grows by the top cell minus 1. The entries move, their costs stay.
   - **Vertical moves:** an entry can improve its neighbours at cost 1. One pass to the right and one to the left are enough.
   - **Border:** add |t| + |D − t| to each entry.
3. After the last column D is 0. Print `best[0]`: no row may have a surplus or a gap.

After the last column, the border costs |0| + |0| = 0, so it does no harm to add it there too.

#### Why it is correct

- **No plan is cheaper.** Take any plan. In each column, let v be the coins moved up minus those moved down. At each border, let t be the number of coins that cross to the right in the top row minus those that cross to the left. Each cell must end with one coin, so t is forced by the values v: it is the surplus of the top row so far, including the vertical moves. The same holds for the bottom row. The plan needs at least |v| moves in each column and |t| + |D − t| moves at each border. The table contains this sequence of values, so its result is not larger.
- **The table's value can be reached.** Such numbers describe a transport of coins from cells with too many to cells with none. It can be split into single ways, one for each coin that has to leave. Coins never block each other, so each one can walk its way. (Going in a circle would only be a waste, and a cheapest choice has none.)

#### Dry run

Example 2. The table shows the costs after each border, for t from −2 to 3. The lowest cost of each row is in bold.

| Column | D | t = −2 | −1 | 0 | 1 | 2 | 3 |
|---|---|---|---|---|---|---|---|
| 1: `3`, `1` | 2 | 10 | 7 | 4 | 3 | **2** | 5 |
| 2: `1`, `0` | 1 | 11 | 8 | 5 | **4** | 5 | 8 |
| 3: `0`, `2` | 1 | 11 | 8 | **5** | 6 | 9 | 12 |
| 4: `1`, `0` | 0 | 11 | 8 | **5** | 8 | 11 | 14 |

Prints 5, the entry for t = 0 in the last row.

Follow one number: `4` for t = 1 in column 2. It comes from t = 2 with cost 2. The cell `1` changes nothing, one coin moves down for 1, and the border costs |1| + |1 − 1| = 1.

#### Java code

```java title="Approach 2: table over the surplus of the top row (only for small n)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.Arrays;
import java.util.StringTokenizer;

public class Main {
    static BufferedReader in;
    static StringTokenizer st;
    static final long FAR = Long.MAX_VALUE / 2;

    public static void main(String[] args) throws IOException {
        in = new BufferedReader(new InputStreamReader(System.in));
        st = new StringTokenizer("");
        int n = nextInt();
        int[][] coins = new int[2][n];
        for (int[] row : coins) {
            for (int j = 0; j < n; j++) row[j] = nextInt();
        }
        System.out.println(byTable(coins, n));
    }

    static long byTable(int[][] coins, int n) {
        int zero = 2 * n, size = 4 * n + 1;          // best[zero + t]: the top row carries t coins
        long[] best = new long[size];
        Arrays.fill(best, FAR);
        best[zero] = 0;
        int both = 0;                                // surplus of both rows together
        for (int j = 0; j < n; j++) {
            long[] next = new long[size];
            Arrays.fill(next, FAR);
            int change = coins[0][j] - 1;
            both += change + coins[1][j] - 1;
            for (int i = 0; i < size; i++) {         // the coins of this column arrive
                if (best[i] < FAR && i + change >= 0 && i + change < size) next[i + change] = best[i];
            }
            for (int i = 1; i < size; i++) next[i] = Math.min(next[i], next[i - 1] + 1);        // move up
            for (int i = size - 2; i >= 0; i--) next[i] = Math.min(next[i], next[i + 1] + 1);   // move down
            for (int i = 0; i < size; i++) {         // carry both surpluses to the next column
                next[i] += Math.abs(i - zero) + Math.abs(both - (i - zero));
            }
            best = next;
        }
        return best[zero];
    }

    static int nextInt() throws IOException {
        while (!st.hasMoreTokens()) st = new StringTokenizer(in.readLine());
        return Integer.parseInt(st.nextToken());
    }
}
```

#### Time complexity

**O(n²)**: t is between −2n and 2n, so each column has 4n + 1 entries and a few passes over them. For n = 100,000 that is 4 · 10^10 entries per kind of pass, far too many.

#### Space complexity

**O(n)**: two rows of the table with 4n + 1 numbers each.

#### The bridge to the next approach

> "Look at the bold entries: 2 at t = 2, then 4 at t = 1, then 5 at t = 0. One entry is the lowest in each row, and the others are higher by at least their distance to it. For example in row 2: t = 2 costs 1 more, and I could also get there from t = 1 with one vertical move. So all other entries give me nothing that I couldn't reach later from the best one. If that's always true, I can forget the table and keep a single t. Which one? The border costs |t| + |D − t|. That's lowest when t is between 0 and D, so when the two rows don't have opposite signs."

### Approach 3: One sweep, and cancel opposite signs at once (recommended)

#### What I say out loud

> "I keep the surplus of both rows. After adding a column, I look at the signs. If one row has too many coins and the other one too few, I move coins vertically right here, until one of the two is 0. Each move costs 1. Then I pay the absolute values of both numbers for the border. If the signs are equal, I don't move anything vertically."

#### Intuition

Suppose the top row has a coin too many and the bottom row has one too few. What does it cost to wait?

```text
cancel now                         wait one column

top     +1  |  0                   top     +1 --->  +1
         |  |                                        |
         v  |                                        v
bottom  -1  |  0                   bottom  -1 <---  -1

1 vertical move                    2 moves at the border
                                   + 1 vertical move later
```

The spare coin moves right in the top row, and later a coin moves left in the bottom row to fill the gap. Both cross the same border in opposite directions. That is a detour of 2 for each column. Waiting could only pay off if the opposite signs vanished by themselves later. They may. Then I save the vertical move now, and perhaps a second one that would undo it later. That is a gain of at most 2, and waiting for one column has already cost 2. So cancelling at once is never worse.

Example 2 shows the other half of the rule. In column 3, the bottom cell has a spare coin and the top cell is empty. Still nothing moves vertically there, because the surplus **so far** is 0 on top and +1 at the bottom: the gap on top is filled by the coin that arrives from the left.

#### Algorithm

1. `top = bottom = 0`, `moves = 0`.
2. For each column:
   - Add the coins of each cell minus 1 to the surplus of its row.
   - If one surplus is positive and the other negative, let c be the smaller absolute value. Bring both numbers c closer to 0, and add c to `moves`.
   - Add |top| + |bottom| to `moves`.
3. Print `moves`.

#### Why it is correct

Approach 2 has shown what a plan is: a sequence of values t, one for each border, with a cost for each vertical change and for each border. I compare the sweep with any other plan P. Let t be the value of the sweep and p the value of P at the same border.

**Claim (staying ahead):** at every border,

**cost of the sweep so far + |t − p| ≤ cost of P so far.**

In words: the sweep has saved enough to move over to the other plan's value at any time, by paying one vertical move per unit. So the sweep is never behind.

At the start, both costs are 0 and t = p = 0. Now look at one more column.

1. **The coins arrive.** They change t and p by the same amount. The distance |t − p| stays the same, and nothing is paid.
2. **Vertical moves and the border.** Call a value *good* if it lies between 0 and D. Then the rows do not have opposite signs, and the border costs exactly |D|. For any other value the border costs |D| + 2e, where e is the distance to the nearest good value.

   The sweep goes to the nearest good value q. P goes to some p′, for a price of |p − p′|. Let e be the distance from p′ to the good values.

   - *P ends at a good value (e = 0).* The sweep walks from t to q and could then go on to p′. Since q is the good value nearest to t, it lies on the way from t to p′. So walking to q and then to p′ is no detour: |t − q| + |q − p′| = |t − p′|. And |t − p′| is at most |t − p| + |p − p′|, the old distance plus what P has paid.
   - *P ends at a value that is not good (e > 0).* Let g be the good value nearest to p′. The way from t over q to g and then to p′ is at most |t − p′| + 2e long: going directly to p′, then e to g, and e back. But P pays 2e more at the border than the sweep. So this extra is covered.

   In both cases, the sweep's payment plus the new distance is at most the old distance plus P's payment. So the claim holds again.

After the last column, the claim says: cost of the sweep ≤ cost of P. This holds for every plan P, so the sweep is optimal. The sweep itself is a legal plan: after the last column D = 0, the only good value is 0, and so both rows end with 0.

**The 30-second version to say to the interviewer:**

> "At each border, the surplus of both rows together is fixed. If the rows have the same sign, the border costs exactly this number, which is the minimum. If they have opposite signs, each pair costs 2 extra: one coin goes right, and another one comes back left. A vertical move costs 1 and removes the pair. Waiting costs 2 per column. It can save at most two vertical moves: this one, and one that undoes it later. So I cancel at once, and otherwise I never move vertically. Formally, my cost plus the distance to any other plan's state never exceeds that plan's cost."

#### Dry run

Example 2.

| Column | Cells top, bottom | Surplus top, bottom | Vertical moves | After cancelling | Border cost | `moves` |
|---|---|---|---|---|---|---|
| 1 | 3, 1 | 2, 0 | 0, no opposite signs | 2, 0 | 2 | 2 |
| 2 | 1, 0 | 2, −1 | 1, a coin moves down | 1, 0 | 1 | 4 |
| 3 | 0, 2 | 0, 1 | 0, no opposite signs | 0, 1 | 1 | 5 |
| 4 | 1, 0 | 0, 0 | 0 | 0, 0 | 0 | 5 |

Prints 5. The values of the top row, 2, 1, 0, 0, are the bold entries of the table in Approach 2, and `moves` shows their costs.

#### Java code

```java title="Approach 3: one sweep, cancel opposite signs at once (recommended)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.StringTokenizer;

public class Main {
    static BufferedReader in;
    static StringTokenizer st;

    public static void main(String[] args) throws IOException {
        in = new BufferedReader(new InputStreamReader(System.in));
        st = new StringTokenizer("");
        int n = nextInt();
        int[][] coins = new int[2][n];
        for (int[] row : coins) {
            for (int j = 0; j < n; j++) row[j] = nextInt();
        }
        System.out.println(sweep(coins, n));
    }

    static long sweep(int[][] coins, int n) {
        long moves = 0;
        long top = 0, bottom = 0;                    // surplus so far; negative: coins are missing
        for (int j = 0; j < n; j++) {
            top += coins[0][j] - 1;
            bottom += coins[1][j] - 1;
            if (top > 0 && bottom < 0 || top < 0 && bottom > 0) {
                long cancel = Math.min(Math.abs(top), Math.abs(bottom));
                moves += cancel;                     // vertical moves in this column
                top += top > 0 ? -cancel : cancel;
                bottom += bottom > 0 ? -cancel : cancel;
            }
            moves += Math.abs(top) + Math.abs(bottom);           // over the border to column j + 1
        }
        return moves;
    }

    static int nextInt() throws IOException {
        while (!st.hasMoreTokens()) st = new StringTokenizer(in.readLine());
        return Integer.parseInt(st.nextToken());
    }
}
```

#### Time complexity

**O(n)**: one pass over the columns with a fixed number of steps for each. The size of the numbers plays no role, because all units of a surplus are handled in one calculation. For n = 100,000 reading the input takes longer than the sweep.

#### Space complexity

**O(n)** for the stored grid. The sweep itself needs three numbers. The input gives the whole top row first, so at least this row has to be stored.

## 5. Comparison table

n = number of columns (at most 100,000). Nothing depends on chance.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. All assignments | O((2n)!) | O((2n)!) | O(n) |
| 2. Table over the top surplus | O(n²) | O(n²) | O(n) |
| 3. Sweep with cancelling | O(n) | O(n) | O(1) besides the grid |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. All assignments | Follows the problem; no idea needed | Only up to n = 4 or 5 | As a reference in tests |
| 2. Table over the top surplus | Needs no greedy proof; easy to change if vertical moves have another price | Quadratic | If the prices of the moves differ, or as a step in the interview |
| 3. Sweep with cancelling | A few lines, one pass | Needs a proof, and is easy to get slightly wrong | The answer |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 3. Explain borders and signs first, then write the loop.

**Is it optimal?** Yes. In the worst case a correct program must read essentially all 2n numbers, so Ω(n) is a lower bound.

**When another one is better in practice:** the table of Approach 2 survives changes. If a vertical move costs 5 instead of 1, the greedy rule "cancel at once" is wrong, but the table needs only another number.

**When to stop:** when the loop is traced on an example with opposite signs that do not come from the same column. Example 2 has this in column 2.

## 7. Interview script: code it and test it

### What I say while coding

> "I read both rows, because the bottom row comes after the whole top row."

> "`top` and `bottom` are the surplus so far, after all earlier vertical moves. Negative means that coins are missing."

> "The condition is: one positive, the other negative. If one of them is 0, there is nothing to cancel."

> "`cancel` is the smaller absolute value. After that, at least one of the two is 0."

> "First cancel, then pay for the border. The other order would pay for the detour."

> "`moves` is a `long`. If all coins start in one corner, the answer is n², so 10^10."

### Testing out loud

**Normal case:** Example 1, top `0 1 0 1`, bottom `2 0 1 3`.

| Column | Surplus top, bottom | Vertical | After cancelling | Border | `moves` |
|---|---|---|---|---|---|
| 1 | −1, 1 | 1 | 0, 0 | 0 | 1 |
| 2 | 0, −1 | 0 | 0, −1 | 1 | 2 |
| 3 | −1, −1 | 0 | −1, −1 | 2 | 4 |
| 4 | −1, 1 | 1 | 0, 0 | 0 | 5 |

Prints 5. Correct.

**Nothing to do:** `1` and `1`. Surplus 0, 0. Prints 0. Correct.

**One column:** `0` and `2`. Surplus −1, 1: one vertical move, then 0, 0. Prints 1. Correct.

**Both rows have a surplus:** `2 0` and `2 0`. Column 1: 1, 1, equal signs, border 2. Column 2: 0, 0. Prints 2. Correct.

**Only vertical moves:** `0 0 0` and `2 2 2`. Each column has −1, 1, one vertical move, and nothing is carried. Prints 3. Correct.

**All coins in one corner:** `6 0 0` and `0 0 0`. Column 1: 5, −1, one vertical move, then 4, 0, border 4: 5 moves. Column 2: 3, −1, one vertical move, then 2, 0, border 2: 8 moves. Column 3: 1, −1, one vertical move: 9. Prints 9 = 3². Correct.

**All coins at the other end:** `0 0` and `0 4`. Column 1: −1, −1, border 2. Column 2: −2, 2: two vertical moves. Prints 4. Correct: negative numbers work in the same way.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 3 min | Many coins in a cell are allowed, four directions |
| Break "nearest first" | 5 min | Example 2, 7 moves against 5 |
| One row | 3 min | The surplus on the left must cross the border |
| Two rows | 7 min | The sum is forced, the split is free; signs |
| Table or greedy rule | 7 min | Why cancelling at once is right |
| Code | 5 min | One loop |
| Trace | 5 min | Both examples, one corner |
| Challenges and follow-ups | the rest, about 10 min | Proof, other prices, three rows |

**Where the time should go:** into the reason for cancelling at once. The loop has six lines. An interviewer will ask why it is right.

**If you get stuck:**

1. Solve the problem for one row. The answer is the sum of the absolute surpluses.
2. For two rows, write the surplus of each row under the columns. Mark the borders where the signs differ. You pay twice there, and you can see it.
3. If you don't trust the greedy rule, describe the table of Approach 2. It is a complete solution, and the rule can be read off from it.

## 9. Interviewer challenges

### About correctness

#### What if waiting would have saved the vertical move? Later columns could balance both rows.

**What they are testing:** whether you compared the price of waiting with its possible gain.

**How to reason:** take one pair of opposite units and count both cases.

**What I say:** "That can happen. Take the top row `2 0` and the bottom row `0 2`. If I wait, the spare coin on top moves right, and the spare one at the bottom moves left. No vertical move is needed: 2 moves. If I cancel at once, I move one coin down in column 1 and one up in column 2: 2 moves as well. So here it's a tie. For every further column, waiting costs 2 more. The gain is at most two vertical moves saved: the one now, and one that would undo it later."

**Nuance:** it is tempting to say "waiting costs 2 and saves only 1". This example shows that the second vertical move must be counted as well. Cancelling is never a loss, but it can be a tie. The proof with |t − p| covers this case.

#### Why don't you look at the two cells of a column? A spare coin directly next to an empty cell looks like a cheap move.

**What they are testing:** whether you see the difference between the content of a cell and the surplus so far.

**How to reason:** find a column where both disagree.

**What I say:** "In Example 2, column 3 has 0 on top and 2 at the bottom. Moving the coin up costs only 1. But the top row already brings a spare coin from the left, which fills this cell. If I move the bottom coin up, that coin from the left has to walk on. With this extra rule the total is 7 instead of 5. What counts is the balance of everything on the left side of the border, not the column alone."

**Nuance:** in Example 1 the wrong rule gives 5, the right answer. It is a good habit to test a greedy rule against a slow program on all small grids. For n up to 4 there are only 6,935 grids.

#### Why is the number of moves really the sum of these absolute values? Coins could wait for each other.

**What they are testing:** whether the lower bound is reached by real moves.

**How to reason:** go from numbers at borders to the ways of single coins.

**What I say:** "The numbers at the borders and in the columns say how many coins pass there. I can put them together to a way for each spare coin, from its start to an empty cell. A cell can hold any number of coins, so nobody has to wait. Each coin walks its way, one after the other. The number of moves is the sum of all passes."

**Nuance:** if a cell could hold only one or two coins at a time, the order would matter, and the count could be larger.

### About the implementation

#### Can you write the border cost with one absolute value?

**What they are testing:** whether you know what holds after cancelling.

**How to reason:** look at the possible signs.

**What I say:** "Yes. After cancelling, the two numbers don't have opposite signs. So |top| + |bottom| is equal to |top + bottom|. I tried it, and the examples give the same results. It also shows that the border cost doesn't depend on my decisions at all. It's the forced minimum |D| at every border. All the freedom is in the vertical moves."

**Nuance:** this is only true after cancelling. In a version that forgets to cancel, the single absolute value would hide the mistake, because the price of the detour disappears. I keep both terms.

## 10. Follow-up questions the interviewer might ask

**"A vertical move costs c instead of 1."**
For c = 0 only |D| matters at each border. For c ≤ 1 cancelling at once remains right, because it costs at most 2c and saves at least 2. For larger c it can be better to wait. Then use the table of Approach 2 with c instead of 1 in both passes: O(n²) time, O(n) space. The costs form a valley (a convex function), and there are faster methods that store only the places where the slope changes.

**"The grid has three rows."**
The sum of all rows is still forced, but now two numbers per border are free. The simple sign rule is no longer enough, because a coin may have to pass the middle row. In general this is a minimum-cost flow problem. A table over two numbers works only for small n.

**"Only one row."**
There are no vertical moves. The answer is the sum of the absolute surpluses at all borders. O(n) time, O(1) space, since the numbers can be handled while reading.

**"The cells want different numbers of coins, not always 1."**
Subtract the wanted number instead of 1. The totals must be equal. Everything else stays: O(n) time.

**"Print the moves."**
There can be 10^10 of them, so print groups: "k coins from this cell to that one". For each column and border, the direction and the number are known. To order the groups, a cell must first receive what it passes on. There are at most 3n groups: O(n) time and space.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Fetching the nearest spare coin for each empty cell.** Example 2 then needs 7 moves instead of 5.
- **Treating the rows separately, and fixing the difference at the end.** Both examples then give 7. The rows send coins past each other in opposite directions.
- **Comparing the two cells of a column instead of the surplus so far.** Example 2 then gives 7.

### Implementation mistakes

Each wrong result below comes from running the mistake.

> [!MISTAKE] Paying for the border before cancelling
> Example 1 then gives `9` and Example 2 gives `7`. For the grid `0 0` and `2 2` the result is `6` instead of 2.

> [!MISTAKE] Cancelling without counting the vertical moves
> Example 1 then gives `3` and Example 2 gives `4`. For `0 0` and `2 2` the result is `0`.

- **`int` for the total.** With n = 100,000 and all coins in one corner, the program prints `1410065408` instead of 10000000000.
- **Forgetting to subtract 1 per cell.** Then the surplus counts all coins. Example 1 gives `17`.
- **Reading the grid column by column.** The input has two long lines, first the top row and then the bottom row.

## 12. Pattern recognition

**The pattern:** a sweep that carries a balance. At each border, the balance says how much must cross. With two parallel tracks, opposite signs are a waste that should be removed at the earliest moment.

**Signals in the problem statement:**

- Things are moved between neighbours until every place has the right number.
- The total fits exactly.
- The grid is long and very narrow.
- The cost is the number of single steps.

**Related problems in this list:**

- [[cses-food-division|Food Division]]: also running surpluses, on a circle. There the free number is chosen by a median.
- [[cses-stick-lengths|Stick Lengths]]: the smallest total of distances on a line.
- [[nc-gas-station|Gas Station]]: a running balance that decides where to start.
- [[nc-candy|Candy]]: neighbours influence each other, and two sweeps are needed.
- [[cses-increasing-array-ii|Increasing Array II]]: changes by single steps with minimum total cost, where the best state cannot always be read off at once.

**Takeaway:** count what crosses a border, not where each coin goes. Then ask which part of the crossing is forced and which part is a detour. The greedy rule removes the detour.

## 13. 60-second revision card

**Key insight:** at each border, the surplus of both rows together is forced. Opposite signs cost 2 extra per pair and border. One vertical move per pair removes this, so cancel at once.

**Invariant:** after each column, `top` and `bottom` do not have opposite signs. The cost so far plus the distance to any other plan's state is at most that plan's cost.

**Complexity:** O(n) time, O(1) space besides the grid.

**Code skeleton:**

```java title="Coin Arrangement: the core"
import java.util.Scanner;

public class Main {
    public static void main(String[] args) {
        Scanner in = new Scanner(System.in);         // use fast input when you submit
        int n = in.nextInt();
        int[][] coins = new int[2][n];
        for (int[] row : coins) for (int j = 0; j < n; j++) row[j] = in.nextInt();
        long moves = 0, top = 0, bottom = 0;
        for (int j = 0; j < n; j++) {
            top += coins[0][j] - 1;
            bottom += coins[1][j] - 1;
            long up = 0;                             // coins moved from the bottom row to the top row
            if (top < 0 && bottom > 0) up = Math.min(-top, bottom);
            if (top > 0 && bottom < 0) up = -Math.min(top, -bottom);
            top += up;
            bottom -= up;
            moves += Math.abs(up) + Math.abs(top) + Math.abs(bottom);
        }
        System.out.println(moves);
    }
}
```

**Main traps:**

- Use the surplus so far, not the two cells of the column.
- Cancel first, then pay for the border.
- Count the vertical moves.
- `long`: the answer can be n².

**What to say in one breath:** "I sweep over the columns and carry the surplus of each row. If one is positive and the other negative, I move coins vertically until one of them is 0, for one move each. Then I pay both absolute values for the border. Opposite signs would mean coins that pass each other in both directions, which costs 2 per column, so waiting never pays off. One pass, O(n)."
