---
problemId: cses-counting-towers
title: Counting Towers
source: cses
sourceUrl: https://cses.fi/problemset/task/2413
difficulty: medium
patterns: [dp, state-machine-dp, counting, matrix-exponentiation]
relatedLessons: [a11-state-machine-dp, a11-1d-dp, a11-memoization, a11-tabulation, a1-time-complexity, a14-deriving-optimization]
companies: []
timeToSolve: 35
---

## 1. Problem restatement

You build a tower that is 2 wide and n high. You have as many rectangular blocks as you want. The width and the height of each block are whole numbers. The blocks must fill the tower completely, without gaps and without overlaps. Count the different towers. Two towers that are mirrored or turned versions of each other count as two, if they look different. Print each count modulo 10^9 + 7. There are t heights to answer.

**Example 1** (the CSES example)

- Input: `3`, then the heights `2`, `6` and `1337`
- Output: `8`, `2864`, `640403945`
- Why: for height 2, there are eight ways to divide the 2 × 2 square into blocks. The third count is so large that only its remainder is printed.

**Example 2** (an extra example)

- Input: `2`, then the heights `1` and `3`
- Output: `2`, `34`
- Why: a tower of height 1 is one block of width 2, or two blocks of width 1 next to each other.

**What the problem statement guarantees**

- 1 ≤ t ≤ 100.
- 1 ≤ n ≤ 10^6.
- Time limit: 1 second (memory limit 512 MB).

## 2. Practice first: try it before reading on

If you have not solved this yet, stop here and try. Paper and pencil help more than the keyboard here. The program has only a few lines once you know what to count.

**How to practise**

1. Set a timer for 35 minutes and talk out loud.
2. Draw all eight towers of height 2. Make sure that you have an order in your list, so that you don't miss any.
3. How would you get the towers of height 3 from the towers of height 2? What do you have to know about the smaller tower?
4. Check your rule with height 3 (34 towers).
5. Write a program for 100 questions with heights up to 1,000,000.

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> Do not add whole blocks. Add one row of height 1 to a finished tower. Which things can happen to the blocks at the top?

> [!HINT] Hint 2: the kind of tool you need
> The number of ways to add a row depends on how the top row looks. It has only two forms: one block of width 2, or two blocks of width 1. Count the towers of each form separately, and compute both numbers from the two numbers of the height before.

> [!HINT] Hint 3: almost the whole plan
> If the top is one wide block, the new row can be wide in two ways (the block grows, or a new one starts) and split in one way. If the top is split, the new row can be split in four ways (each side grows or starts a new block) and wide in one way. Start with one tower of each form for height 1. Compute all heights up to one million once, then answer each question from the table.

**Check yourself before revealing the walkthrough**

- [ ] n = 1 gives 2, n = 2 gives 8, n = 3 gives 34
- [ ] n = 6 gives 2864
- [ ] n = 17 gives 474325165
- [ ] n = 1,000,000 gives 211059306
- [ ] 100 questions with n = 1,000,000 finish within a second

## 3. Interview script: understand the problem (≈4 min)

**Me:** I fill a strip of width 2 and height n with rectangles. The blocks have whole side lengths, so each one has the width 1 or 2. The height of a block can be anything up to n?

**Interviewer:** Yes, any whole number.

**Me:** When are two towers different? Say I have a column of height 2 on the left, made of one block. And another tower where it's made of two blocks of height 1.

**Interviewer:** Those are different. You can see the line between the blocks.

**Me:** So what counts is the drawing with all lines. And mirrored towers count twice, unless they are the same drawing.

**Interviewer:** Exactly.

**Me:** Let me draw height 2 completely. I sort by the lower row: is it one wide block or two narrow ones?

```text
lower row is one wide block:

+-----+     +-----+     +--+--+
|     |     |     |     |  |  |
|     |     +-----+     +--+--+
|     |     |     |     |     |
+-----+     +-----+     +-----+

lower row is split:

+--+--+     +--+--+     +--+--+     +--+--+     +-----+
|  |  |     |  |  |     |  |  |     |  |  |     |     |
|  |  |     |  +--+     +--+  |     +--+--+     +--+--+
|  |  |     |  |  |     |  |  |     |  |  |     |  |  |
+--+--+     +--+--+     +--+--+     +--+--+     +--+--+
```

**Me:** 3 + 5 = 8, which is the expected answer. While drawing, I always asked the same thing: does a block from below continue, or does a new one start? That might be the way to do it for larger n.

**Interviewer:** How large can it get?

**Me:** You said up to one million, and up to 100 heights per input. So I also have to watch out that I don't do the same work for each question.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| The width of the tower is 2 | A row has only two forms: one block across, or two blocks. |
| 1 ≤ n ≤ 10^6 | One loop over the height is fine. Two nested ones are not. |
| 1 ≤ t ≤ 100 | 100 separate loops would be 10^8 rounds. It is better to compute all heights once. |
| Print modulo 10^9 + 7 | The real count for n = 10^6 has more than 600,000 digits. I reduce at each step. |
| Time limit 1 s | A few million steps are fine. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| Towers are different if their drawings differ | One block of height 2 and two blocks of height 1 are two different cases. |
| Mirrored towers count separately | I count the left and the right side as different places, and never divide by 2. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| Each height is on its own line, and heights may repeat | The input format says one integer per line. A table of answers handles repeated heights for free. |
| Blocks of the same size look the same | Exchanging two equal blocks does not give a new tower. Only the drawing counts. |

### Edge cases I will keep in mind

- The smallest height: n = 1, answer 2.
- The first height with a choice above another row: n = 2, answer 8.
- The first height where the count is larger than the modulus: n = 15.
- The first height where 32-bit numbers fail: n = 17.
- 100 times the largest height, n = 1,000,000.

## 4. Think out loud: from first idea to best solution

> "I could place block after block and count all complete towers. That's right, but the count itself grows by a factor of about 4.4 per row. Two unfinished towers with the same two column heights can be finished in the same ways, so I could store one number per pair of heights. That's n² pairs, and still too many. The way out is to change what I add in one step: not a block, but a row. Then both columns always have the same height, and I need to know only whether the top row is one block or two. That's two numbers per height."

If the idea of storing the answer for a smaller question is new to you, read [[cses-dice-combinations|Dice Combinations]] first. It explains the words state, recursion with memory, and table.

### Approach 1: Place block after block (too slow)

#### What I say out loud

> "I build the tower from the bottom. I always put the next block on the lower column. If both columns have the same height, I put a block on the left one, or a block across both. The rule 'always the lower column, and the left one on a tie' gives me each tower in only one order."

#### Intuition

The situation is described by two numbers: how high the left and the right column are filled. These are the first calls for n = 2. L1 means a narrow block of height 1 on the left, W2 a wide block of height 2.

```mermaid title="build(left, right) for n = 2, without the last steps"
flowchart TD
    A["build(0,0) = 8"] -->|L1| B["build(1,0) = 3"]
    A -->|L2| C["build(2,0) = 2"]
    A -->|W1| D["build(1,1) = 2"]
    A -->|W2| E["build(2,2) = 1"]
    B -->|R1| F["build(1,1) = 2, again"]
    B -->|R2| G["build(1,2) = 1"]
    C -->|R1| H["build(2,1) = 1"]
    C -->|R2| I["build(2,2) = 1"]
```

Notice `build(1,1)`. It is reached with one wide block, and with two narrow blocks side by side. What is above does not depend on that.

#### Algorithm

1. `build(left, right)`: if both columns are full, return 1.
2. If left ≤ right, put a narrow block of each possible height on the left column. Otherwise do it on the right column.
3. If both are equal, also put a wide block of each possible height.
4. Add up the results. The answer is `build(0, 0)`.

#### Why it is correct

- **Every tower is built:** take any finished tower and take its blocks away in your mind, down to the heights left and right. On top of the lower column, some block of this tower must begin. The loops try every possible block for this place, so also this one.
- **No tower is built twice:** which column gets the next block depends only on the two heights. So the order of the blocks is fixed for each tower. Different choices give different drawings.
- **A wide block** can start only where both columns have the same height. Otherwise there would be a gap or an overlap.

#### Dry run

n = 2. The table shows the loops of the first call.

| Block | Call | Returns | Calls made for it | `ways` after |
|---|---|---|---|---|
| L1 | `build(1,0)` | 3 | 7 | 3 |
| L2 | `build(2,0)` | 2 | 4 | 5 |
| W1 | `build(1,1)` | 2 | 4 | 7 |
| W2 | `build(2,2)` | 1 | 1 | 8 |

With the first call there are 17 calls. The program prints `8`.

#### Java code

```java title="Approach 1: place block after block (only for small n)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;

public class Main {
    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        int t = Integer.parseInt(in.readLine().trim());
        StringBuilder out = new StringBuilder();
        while (t-- > 0) {
            int n = Integer.parseInt(in.readLine().trim());
            out.append(build(0, 0, n) % 1_000_000_007).append('\n');
        }
        System.out.print(out);
    }

    /** Ways to finish the tower when the left column is filled up to left, the right one up to right. */
    static long build(int left, int right, int n) {
        if (left == n && right == n) return 1;              // one finished tower
        long ways = 0;
        if (left <= right) {                                // a narrow block of height h on the left
            for (int h = 1; left + h <= n; h++) ways += build(left + h, right, n);
        } else {                                            // or on the right, if that is lower
            for (int h = 1; right + h <= n; h++) ways += build(left, right + h, n);
        }
        if (left == right) {                                // a wide block needs a flat top
            for (int h = 1; left + h <= n; h++) ways += build(left + h, right + h, n);
        }
        return ways;
    }
}
```

#### Time complexity

**Exponential in n.** Each tower has its own last call, so there are more calls than towers. I counted 6,317 calls for n = 6 (2,864 towers) and 543,148 for n = 9 (246,098 towers). Each further row multiplies the work by about 4.4. For n = 30 that would be about 1.9 · 10^19 calls.

#### Space complexity

**O(n)** for the call stack: with blocks of height 1, there are up to 2n + 1 open calls.

#### The bridge to the next approach

> "`build(1,1)` was asked twice, and for larger n such pairs come up thousands of times. The result depends only on the two heights. So I can store one number for each pair."

### Approach 2: One number for each pair of heights (too slow for large n)

#### What I say out loud

> "`ways[left][right]` is the number of ways to finish the tower when the columns are filled up to these heights. The full tower has 1 way. Each new block makes one of the heights larger. So I fill the table from high to low, and the answer is `ways[0][0]`."

#### Intuition

This is the finished table for n = 2.

```text
ways[left][right]     right = 0    1    2
          left = 0         [8]    3    2
          left = 1          3     2    1
          left = 2          2     1    1    <- full tower: 1 way

[8]  =   3 + 2     narrow block on the left: ways[1][0], ways[2][0]
       + 2 + 1     wide block:               ways[1][1], ways[2][2]
```

Notice where the values come from. A narrow block moves down in the table by its height. A wide block moves along the diagonal, because it lifts both columns.

#### Algorithm

1. Set `ways[n][n] = 1`.
2. For left from n down to 0, and right from n down to 0: add up the entries for all blocks that may come next, by the rule of Approach 1.
3. Print `ways[0][0]`.

#### Why it is correct

The rule is the one of Approach 1. Only the order is new. When an entry is worked out, all entries with a larger left height are ready, and also those with the same left height and a larger right height. Every block leads to one of these.

#### Dry run

n = 2, in the order in which the entries are filled.

| left, right | Next block and entry | Sum |
|---|---|---|
| 2, 1 | R1: 1 | 1 |
| 2, 0 | R1: 1, R2: 1 | 2 |
| 1, 2 | L1: 1 | 1 |
| 1, 1 | L1: 1, W1: 1 | 2 |
| 1, 0 | R1: 2, R2: 1 | 3 |
| 0, 2 | L1: 1, L2: 1 | 2 |
| 0, 1 | L1: 2, L2: 1 | 3 |
| 0, 0 | L1: 3, L2: 2, W1: 2, W2: 1 | 8 |

It prints `8`.

#### Java code

```java title="Approach 2: one number for each pair of heights (only for small n)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;

public class Main {
    static final int MOD = 1_000_000_007;

    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        int t = Integer.parseInt(in.readLine().trim());
        StringBuilder out = new StringBuilder();
        while (t-- > 0) {
            int n = Integer.parseInt(in.readLine().trim());
            out.append(count(n)).append('\n');
        }
        System.out.print(out);
    }

    static long count(int n) {
        long[][] ways = new long[n + 1][n + 1];             // [left][right]: ways to finish from here
        ways[n][n] = 1;
        for (int left = n; left >= 0; left--) {
            for (int right = n; right >= 0; right--) {
                if (left == n && right == n) continue;
                long sum = 0;
                if (left <= right) {
                    for (int h = 1; left + h <= n; h++) sum += ways[left + h][right];
                } else {
                    for (int h = 1; right + h <= n; h++) sum += ways[left][right + h];
                }
                if (left == right) {
                    for (int h = 1; left + h <= n; h++) sum += ways[left + h][right + h];
                }
                ways[left][right] = sum % MOD;
            }
        }
        return ways[0][0];
    }
}
```

#### Time complexity

**O(n³)** for one height: about n² pairs with a loop of up to n steps. I counted 686,800 additions for n = 100 and 1.6 · 10^9 for n = 1337. For n = 10^6 this is out of the question.

#### Space complexity

**O(n²)**. For n = 1337 that is about 14 MB. For n = 10^6 it would be 8 · 10^12 bytes, or 8 TB.

#### The bridge to the next approach

> "Why do I need two heights? Because one column can stick out above the other, by any amount. That happens because I place a whole block at once. What if I let the tower grow row by row? A tall block is then not placed at once. It starts in one row and continues in the next. Then both columns are always equally high. What do I have to remember? Only what can continue: is the top row one wide block, or are there two narrow ones?"

### Approach 3: Two numbers per height, computed for each question (risky for 100 questions)

#### What I say out loud

> "I cut the tower into rows of height 1. For each height I keep two numbers. `wide` counts the towers whose top row belongs to one block of width 2. `split` counts those whose top row belongs to two blocks of width 1. Then I ask what the next row can look like, in each of the two cases."

#### Intuition

What I must know about a partly built tower is called its **state**. Here there are two states, and each new row leads from one state to another. This is called a [[a11-state-machine-dp|state machine]]. In the pictures below, the lower row is the old top, and the upper row is new.

```text
the old top is wide

+-----+     +-----+     +--+--+
| new |     | new |     |  |  |  <- new row
|     |     +-----+     +--+--+
| old |     | old |     | old |
+-----+     +-----+     +-----+
 grows       new wide    two new
 -> wide     -> wide     -> split

the old top is split

+--+--+     +--+--+     +--+--+     +--+--+     +-----+
|  |  |     |  |  |     |  |  |     |  |  |     | new |
|  |  |     |  +--+     +--+  |     +--+--+     +--+--+
|  |  |     |  |  |     |  |  |     |  |  |     |  |  |
+--+--+     +--+--+     +--+--+     +--+--+     +--+--+
 both        left        right       both        new
 grow        grows       grows       new         wide
 -> split    -> split    -> split    -> split    -> wide
```

Notice the one-sided cases in the lower part. The two narrow blocks are independent, so there are 2 · 2 = 4 split results. A wide block cannot grow on one side only.

The same information as a graph:

```mermaid title="Ways to add one row"
flowchart LR
    W["top row: one wide block"] -->|"2 ways: grow, or start a new one"| W
    W -->|"1 way: two new narrow blocks"| S["top row: two narrow blocks"]
    S -->|"4 ways: each side grows or starts new"| S
    S -->|"1 way: a new wide block"| W
```

To get the new numbers, collect the arrows that arrive at a state:

- `nextWide = 2 * wide + 1 * split`
- `nextSplit = 1 * wide + 4 * split`

#### Algorithm

1. For height 1: `wide = 1` and `split = 1`.
2. For each height from 2 to n, compute both new numbers from both old ones, modulo 10^9 + 7. Replace the old ones only after both are computed.
3. Print `wide + split`, modulo 10^9 + 7.

#### Why it is correct

- **Every tower is counted once:** read a tower row by row from the bottom. The first row is wide or split. At each line between two rows, exactly one of the pictures above applies: a block crosses the line or it ends there. So a tower is the same thing as a start and one choice for each of the n − 1 lines.
- **Different choices give different towers,** because each choice draws different lines.
- **The two numbers are enough:** the choices for the next row depend only on the top row, and not on how old or how tall its blocks are.

#### Dry run

n = 6.

| Height | `wide` | `split` | Sum |
|---|---|---|---|
| 1 | 1 | 1 | 2 |
| 2 | 2 · 1 + 1 = 3 | 1 + 4 · 1 = 5 | 8 |
| 3 | 2 · 3 + 5 = 11 | 3 + 4 · 5 = 23 | 34 |
| 4 | 2 · 11 + 23 = 45 | 11 + 4 · 23 = 103 | 148 |
| 5 | 2 · 45 + 103 = 193 | 45 + 4 · 103 = 457 | 650 |
| 6 | 2 · 193 + 457 = 843 | 193 + 4 · 457 = 2021 | 2864 |

It prints `2864`. The 3 and the 5 for height 2 also came up in my first drawing. There I sorted by the lower row, and here I sort by the upper one. The numbers agree because turning every tower upside down exchanges the two rows.

#### Java code

```java title="Approach 3: two numbers per height, computed for each question"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;

public class Main {
    static final int MOD = 1_000_000_007;

    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        int t = Integer.parseInt(in.readLine().trim());
        StringBuilder out = new StringBuilder();
        while (t-- > 0) {
            int n = Integer.parseInt(in.readLine().trim());
            out.append(towers(n)).append('\n');
        }
        System.out.print(out);
    }

    static long towers(int n) {
        long wide = 1, split = 1;                           // height 1: one wide block, or two narrow ones
        for (int h = 2; h <= n; h++) {
            long nextWide = (2 * wide + split) % MOD;
            long nextSplit = (wide + 4 * split) % MOD;
            wide = nextWide;
            split = nextSplit;
        }
        return (wide + split) % MOD;
    }
}
```

#### Time complexity

**O(t · n)**: one round per row, for each question. With t = 100 and n = 10^6 that is 10^8 rounds, each with several operations and two remainders. By the rough rule of 10^8 simple steps per second this is over the limit. On my laptop, one run with this input took about 0.4 seconds, including the start of the JVM. So it may pass, but I would not rely on it.

#### Space complexity

**O(1)**: two numbers, besides the text of the output.

#### The bridge to the next approach

> "One question for n = 10^6 is cheap. The waste is between the questions. To answer n = 10^6 I pass through all smaller heights, and I forget their answers. For the next question I start again at height 1. So I run the loop only once, up to the largest possible height, and write down the sum at each height."

### Approach 4: Compute all heights once (recommended)

#### What I say out loud

> "The limit is one million, so I compute the answers for all heights from 1 to 10^6 before I read the questions. Then each question is one look into an array."

#### Intuition

This is **precomputation**: do the work once that all questions share.

```text
height         1    2    3     4     5      6     ...   1000000
answer[h]      2    8   34   148   650   2864     ...   211059306
                    ^                       ^
questions:       n = 2                   n = 6
```

Notice that the numbers `wide` and `split` don't have to be stored. Only their sum is asked for.

#### Algorithm

1. Start with `wide = 1` and `split = 1`.
2. For each height h from 1 to 10^6: store `(wide + split) % MOD` in `answer[h]`. Then compute both numbers for h + 1.
3. Read the questions, and print `answer[n]` for each of them.

#### Why it is correct

**Invariant:** when the round for h begins, `wide` and `split` are the numbers of towers of height h with a wide or a split top row, modulo 10^9 + 7. This is true for h = 1. The transitions of Approach 3 carry it from h to h + 1. So `answer[h]` is the number of all towers of height h.

The remainders are harmless: only sums and products with small numbers are used, and for these one may take the remainder at any time.

**The 25-second version to say to the interviewer:**

> "I let the tower grow row by row. I need to know only whether the top row is one wide block or two narrow ones. A wide top can grow or get a new wide block: two ways to stay wide, and one way to become split. A split top stays split in four ways, because each side grows or starts a new block, and it becomes wide in one way. I compute that for all heights up to one million once, and answer each question from the array."

#### Dry run

The questions 2 and 6. These are the first rounds of the loop.

| h | `wide` | `split` | `answer[h]` | `nextWide` | `nextSplit` |
|---|---|---|---|---|---|
| 1 | 1 | 1 | 2 | 3 | 5 |
| 2 | 3 | 5 | **8** | 11 | 23 |
| 3 | 11 | 23 | 34 | 45 | 103 |
| 4 | 45 | 103 | 148 | 193 | 457 |
| 5 | 193 | 457 | 650 | 843 | 2021 |
| 6 | 843 | 2021 | **2864** | 3707 | 8927 |

The loop goes on to 10^6. Then the program reads the two answers `8` and `2864` from the array.

#### Java code

```java title="Approach 4: compute all heights once (recommended)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;

public class Main {
    static final int MOD = 1_000_000_007;
    static final int MAX = 1_000_000;

    public static void main(String[] args) throws IOException {
        int[] answer = new int[MAX + 1];                    // answer[h] = number of towers of height h
        long wide = 1, split = 1;                           // towers of height 1 by their top row
        for (int h = 1; h <= MAX; h++) {
            answer[h] = (int) ((wide + split) % MOD);
            long nextWide = (2 * wide + split) % MOD;       // the top rows for height h + 1
            long nextSplit = (wide + 4 * split) % MOD;
            wide = nextWide;
            split = nextSplit;
        }

        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        int t = Integer.parseInt(in.readLine().trim());
        StringBuilder out = new StringBuilder();
        while (t-- > 0) out.append(answer[Integer.parseInt(in.readLine().trim())]).append('\n');
        System.out.print(out);
    }
}
```

#### Time complexity

**O(M + t)**, where M = 10^6 is the largest possible height. That is one million rounds with a few operations each, and 100 reads. It does not matter which heights are asked. For a single small question this does more work than needed, but not much: on my laptop, the whole program took about 0.03 seconds for the largest input, including the start of the JVM (one run).

#### Space complexity

**O(M)**: 10^6 + 1 `int` values, about 4 MB. The remainders are below 10^9 + 7, so they fit in an `int`.

#### The bridge to the alternative

> "This is enough for the given limits. But the loop depends on the height. If n could be 10^18, no array and no loop would help. The step from one height to the next is always the same calculation. Such a step can be doubled: from one row to two rows, then four, then eight."

### Alternative: Powers of a 2 × 2 matrix (for very large n)

#### What I say out loud

> "The two formulas are a multiplication of the pair (wide, split) by a fixed 2 × 2 matrix. For n rows I apply it n − 1 times. So I need the matrix to the power n − 1. With repeated squaring that takes about log₂ n multiplications."

#### Intuition

A **matrix** is a table of numbers that describes such a step. Here the first row says how `nextWide` is made, the second row how `nextSplit` is made.

```text
| nextWide  |     | 2  1 |   | wide  |
| nextSplit |  =  | 1  4 | * | split |

one row    M      = | 2  1 |      two rows   M * M = |  5   6 |
                    | 1  4 |                         |  6  17 |
```

Read the 17 in the right matrix like this: there are 17 ways to add two rows to a split top so that the top is split again. Via split in between there are 4 · 4 = 16 ways, and via wide 1 · 1 = 1 way. The idea is explained in detail on the page [[nc-n-th-tribonacci-number|N-th Tribonacci Number]].

#### Algorithm

1. Set `steps = n - 1`, `total` to the identity matrix (it changes nothing), and `power` to the matrix M.
2. While steps is not 0: if its last bit is 1, multiply `total` by `power`. Then square `power` and remove the last bit.
3. Height 1 has the pair (1, 1). So `wide + split` is the sum of all four numbers in `total`.

#### Why it is correct

Applying two steps one after the other is the same as applying the product of their matrices once. `power` stands for 1, 2, 4, 8, … steps. The binary digits of n − 1 say which of them are needed. All matrices here are powers of the same M, so their order does not matter.

#### Dry run

n = 6, so 5 steps. In binary, 5 is 101.

| steps | Last bit | `power` stands for | `power` | `total` after |
|---|---|---|---|---|
| 5 | 1 | 1 row | 2 1 / 1 4 | 2 1 / 1 4 |
| 2 | 0 | 2 rows | 5 6 / 6 17 | 2 1 / 1 4 |
| 1 | 1 | 4 rows | 61 132 / 132 325 | 254 589 / 589 1432 |

The sum is 254 + 589 + 589 + 1432 = `2864`.

#### Java code

```java title="Alternative: powers of a 2 x 2 matrix"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;

public class Main {
    static final int MOD = 1_000_000_007;

    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        int t = Integer.parseInt(in.readLine().trim());
        StringBuilder out = new StringBuilder();
        while (t-- > 0) {
            long steps = Long.parseLong(in.readLine().trim()) - 1;
            long[][] total = {{1, 0}, {0, 1}}, power = {{2, 1}, {1, 4}};
            for (; steps > 0; steps >>= 1) {
                if ((steps & 1) == 1) total = multiply(total, power);
                power = multiply(power, power);
            }
            // height 1 has one tower of each kind, so the answer is the sum of all four numbers
            long sum = total[0][0] + total[0][1] + total[1][0] + total[1][1];
            out.append(sum % MOD).append('\n');
        }
        System.out.print(out);
    }

    static long[][] multiply(long[][] x, long[][] y) {
        long[][] z = new long[2][2];
        for (int i = 0; i < 2; i++) {
            for (int j = 0; j < 2; j++) z[i][j] = (x[i][0] * y[0][j] + x[i][1] * y[1][j]) % MOD;
        }
        return z;
    }
}
```

#### Time complexity

**O(t · log n)**. For n = 10^6 there are 20 rounds with at most two matrix products each, and a product has 8 multiplications. That is about 320 multiplications per question, so 32,000 for 100 questions.

#### Space complexity

**O(1)**: a few 2 × 2 matrices.

## 5. Comparison table

n = the height, t = the number of questions, M = 10^6 = the largest possible height. No approach depends on chance.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Place block after block | exponential in n, about 4.4^n | exponential in n, about 4.4^n | O(n) call stack |
| 2. One number per pair of heights | O(t · n³) | O(t · n³) | O(n²) |
| 3. Two numbers, per question | O(t · n) | O(t · n) | O(1) |
| 4. All heights once | O(M + t) | O(M + t) | O(M) |
| Alternative: matrix powers | O(t · log n) | O(t · log n) | O(1) |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Place block after block | Builds real towers; good for checking small counts | Hopeless from about n = 15 | As a reference for tests |
| 2. One number per pair of heights | Needs no idea about rows | Cubic time, quadratic memory | As a step on the way |
| 3. Two numbers, per question | Very short; no memory | Repeats the same loop for each question | If there is only one question |
| 4. All heights once | Fast for any questions; easy to check by printing the start of the array | Needs a known, moderate limit for n | The answer for these limits |
| Alternative: matrix powers | Works for n up to 10^18 | More code; easy to make an index mistake | If n is huge and t is small |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 4. Derive the two formulas with drawings, write the loop, and mention that it runs only once for all questions.

**Is it optimal?** For these limits there is nothing to gain. In theory the matrix version does less work, about 32,000 multiplications instead of a few million. The difference cannot be felt here, because starting the JVM takes longer than either of them.

**When another one is better in practice:** the matrix version, if n can be larger than a few hundred million. Approach 3, if there is one question and the largest height is not known in advance.

**Where to stop:** after Approach 4 is tested with n = 1, 2, 3 and 6. Name the matrix power as an outlook, and write it only if the interviewer changes the limits.

## 7. Interview script: code it and test it

### What I say while coding

> "`wide` and `split` count towers of the current height by their top row. I write this down as a comment."

> "Both start with 1: height 1 is one wide block or two narrow ones."

> "I store the answer for h before I move on to h + 1. So `answer[1]` is 2."

> "I need helper variables for the new values. If I overwrite `wide` first, the second formula reads the wrong number."

> "The variables are `long`. The largest value before the remainder is 5 times 10^9 + 6, about 5 billion. An `int` ends at 2.1 billion."

> "The sum needs a remainder too. Both numbers are below the modulus, but their sum may not be."

### Testing out loud

**A normal case, n = 6:** the table above, 843 + 2021. It prints `2864`. Correct.

**The smallest height, n = 1:** `answer[1]` is stored in the first round, 1 + 1. It prints `2`. Correct.

**n = 2:** 3 + 5. It prints `8`. Correct: these are my eight drawings.

**The modulus, n = 15:** height 14 has 120,799,227 wide and 291,634,565 split towers. For height 15, the wide ones are 2 · 120,799,227 + 291,634,565 = 533,233,019. The split ones are 120,799,227 + 4 · 291,634,565 = 1,287,337,487, and the remainder is 287,337,480. It prints `820570499`. Correct.

**The first height that needs `long`, n = 17:** height 16 has the remainders 353,803,511 and 682,582,932. The second formula gives 353,803,511 + 2,730,331,728 = 3,084,135,239, which is too large for an `int`. With `long`, it prints `474325165`. Correct.

**100 times n = 1,000,000:** the loop runs once, and then 100 lines are read from the same place. Each line is `211059306`. This is one of the official tests. Correct.

**Official tests:** Approaches 3 and 4 and the matrix version pass all 4 CSES tests stored with this site. Approach 2 passes the two with n ≤ 100. Approach 1 passes the one with n ≤ 10. I did not run the slow ones on the rest.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 4 min | When two towers are different, 100 questions |
| By hand | 6 min | All eight towers of height 2 |
| Slow ideas | 4 min | Block after block, two column heights |
| Rows | 9 min | Two forms of the top row, eight pictures, two formulas |
| Code | 6 min | One loop, one array |
| Test | 5 min | n = 1, 2, 3, 6, then the `int` limit |
| Challenges and follow-ups | 9 min | Why 4, large n, wider towers |
| Reserve | 2 min | |

**Where the time should go:** into the pictures of the transitions. If they are complete, the rest is a few lines. If one is missing, no amount of debugging will find it.

**If you get stuck:**

1. Draw height 2 and count to 8. If you have fewer, look for the towers where only one side has a line in the middle.
2. Ask what a block from below can do: continue or end. Answer it for the wide block and for each narrow block.
3. If your result for n = 3 is not 34, compute the two numbers for n = 2 separately. They must be 3 and 5.

## 9. Interviewer challenges

### About the counting

#### Why are there four ways from split to split, and not two?

**What they are testing:** whether you derived the number or remembered it.

**How to reason:** look at the left and the right side separately.

**What I say:** "The left block can grow by one row, or it ends and a new narrow block starts. The same is true for the right one, and the two decisions are independent. That's 2 times 2. If I count only 'both grow' and 'both new', I get 6 towers for height 2 instead of 8, and 18 for height 3 instead of 34."

**Nuance:** the pair 'left grows, right new' and its mirror image are both counted, because mirrored towers are different here. If mirrored towers were the same, this simple rule would not work any more.

#### Is it enough to know the form of the top row? A block that is already 5 high is different from one that is 1 high.

**What they are testing:** whether you can justify a state.

**How to reason:** does the height of the top block change what is allowed next?

**What I say:** "The blocks can have any height. So a block that is 5 high may grow in the same way as one that is 1 high. The number of possible continuations is the same, and I count continuations. With a limit for the height of a block, that would change, and I'd have to remember how tall the top blocks are."

**Nuance:** this is a good general test for a state: find two situations with the same state, and ask whether something is allowed in only one of them.

### About the numbers

#### Is there a formula with only the totals, without the two numbers?

**What they are testing:** how well you can work with the two formulas.

**How to reason:** the totals start with 2, 8, 34, 148. Try to write one as a combination of the two before it.

**What I say:** "Yes. T(n) = 6 · T(n − 1) − 7 · T(n − 2). For example 6 · 8 − 7 · 2 = 34 and 6 · 34 − 7 · 8 = 148. It follows from the matrix with the rows 2 1 and 1 4: 6 is the sum of the diagonal, 2 + 4, and 7 is 2 · 4 − 1 · 1. A theorem by Cayley and Hamilton says that every 2 × 2 matrix gives such a rule."

**Nuance:** it saves one variable, but there is a subtraction. In Java, `%` can then give a negative result, so I'd have to add the modulus. In an interview I prefer the two numbers, because I can explain each of them with a picture.

#### You compute one million heights even if the only question is n = 1. Isn't that wasteful?

**What they are testing:** whether you can weigh worst case and typical case.

**How to reason:** what does the loop cost, and for which input is the time limit made?

**What I say:** "For that input yes, but it costs only a few million operations. The judge measures each input alone, and the hardest one has 100 large heights. If I want to avoid the waste, I read all questions first and stop the loop at the largest one. That's two more lines."

**Nuance:** in a server that answers questions for a long time, the table is computed once at the start, and its cost is spread over all requests.

## 10. Follow-up questions the interviewer might ask

**"What if n is up to 10^18?"**
Use the matrix powers of the alternative with `long` for the height. About 60 rounds per question: O(log n) time, O(1) space.

**"What if the tower is 3 wide?"**
Then the top row can be divided in four ways: at each of the two inner places there is a line or not. For each pair of old and new division, count the ways: a block may continue if it has the same borders in both rows. With width k there are 2^(k − 1) divisions. O(n · 4^(k − 1)) time after the transitions are prepared, and O(2^k) space for one row.

**"Each block may be at most H high."**
Then the state must contain the heights of the top blocks: one number for a wide top, and a pair for a split top. That gives H + H² states. From each state there are at most five ways to go on. O(n · H²) time and O(H²) space.

**"Count the towers with exactly k blocks."**
Add the number of blocks to the state: `wide[k]` and `split[k]`. A new wide block adds 1, two new narrow blocks add 2, and one side new adds 1. O(n · k) time and O(k) space.

**"Print a random tower, each with the same chance."**
Compute exact numbers of ways from the top down, then choose each row with the fitting probability. The remainders modulo 10^9 + 7 cannot be used as weights, so large n needs big integers. The walk itself has n steps.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Forgetting the one-sided cases.** With `2 * split` instead of `4 * split`, the counts are 2, 6, 18 instead of 2, 8, 34 (verified).
- **Forgetting that a wide block can end and be followed by a new wide one.** With `wide` instead of `2 * wide`, height 2 gives `7` and height 3 gives `29` (verified).
- **Counting shapes instead of drawings.** Two blocks of height 1 and one block of height 2 fill the same area, but they are different towers.
- **One total number as the state.** The next total depends on how many towers have a wide top. From the 8 towers of height 2 alone one cannot see that the next number is 34.

### Implementation mistakes

> [!MISTAKE] Calculating with `int`
> `wide + 4 * split` can reach about 5 · 10^9. With `int`, all answers up to n = 16 are right. For n = 17 the program prints `179357897` instead of `474325165` (verified). Small tests don't show this.

- **Overwriting `wide` before `split` is computed.** The heights 1, 2, 3 and 6 then give 2, 10, 54 and 9194 instead of 2, 8, 34 and 2864 (verified).
- **No remainder for the final sum.** For n = 16 the program prints `1036386443` instead of `36386436` (verified). For n = 15 it is still right.
- **Running the loop for each question.** 100 questions with n = 10^6 are 10^8 rounds.
- **An array with 10^6 places.** Then `answer[1000000]` does not exist. It needs 10^6 + 1 places.

## 12. Pattern recognition

**The pattern:** dynamic programming with a small **state machine**. The object grows by one layer in each step. A few states describe the border where it grows, and fixed numbers say how many ways lead from one state to another.

**Signals in the problem statement:**

- One dimension is long (up to 10^6), and the other one is tiny (2).
- "How many different ways", with a modulus.
- What can be added depends only on the border, not on what lies below it.
- Several questions with a common upper limit: compute once, answer from a table.

**Related problems in this list:**

- [[cses-dice-combinations|Dice Combinations]]: one number per state instead of two.
- [[cses-array-description|Array Description]]: the state is the last value of the array.
- [[nc-house-robber|House Robber]]: two situations for each house, robbed or not, with a maximum instead of a count.
- [[cses-counting-tilings|Counting Tilings]]: a wider strip, so the border has many more forms.
- [[nc-n-th-tribonacci-number|N-th Tribonacci Number]]: a fixed step, repeated many times, as a matrix power.

**Takeaway:** if whole pieces are hard to count, grow the object layer by layer and ask what the border looks like.

## 13. 60-second revision card

**Key insight:** add one row at a time. Only the form of the top row matters: one wide block, or two narrow ones.

**Invariant:** `wide` and `split` are the numbers of towers of height h with this top row.

**Complexity:** O(10^6 + t) time and O(10^6) space. O(log n) per question with matrix powers.

**Code skeleton:**

```java title="Counting Towers with one table for all questions"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;

public class Main {
    public static void main(String[] args) throws IOException {
        long mod = 1_000_000_007, wide = 1, split = 1;
        long[] answer = new long[1_000_001];
        for (int h = 1; h <= 1_000_000; h++) {
            answer[h] = (wide + split) % mod;
            long nextWide = (2 * wide + split) % mod;
            split = (wide + 4 * split) % mod;               // still needs the old wide
            wide = nextWide;
        }
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        int t = Integer.parseInt(in.readLine().trim());
        while (t-- > 0) System.out.println(answer[Integer.parseInt(in.readLine().trim())]);
    }
}
```

**Main traps:**

- Four ways from split to split.
- Two ways from wide to wide.
- Both new numbers from the old ones.
- `long` before the remainder, and a remainder for the sum.
- One loop for all questions.

**What to say in one breath:** "I add rows of height 1 and remember whether the top row is one wide block or two narrow ones. Wide becomes wide in two ways and split in one. Split becomes split in four ways, since each side grows or starts new, and wide in one. Both numbers start with 1. I run this once up to one million, store the sums modulo 10^9 + 7, and answer all questions from the array."
