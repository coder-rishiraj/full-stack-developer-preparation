---
problemId: cses-edit-distance
title: Edit Distance
source: cses
sourceUrl: https://cses.fi/problemset/task/1639
difficulty: medium
patterns: [dp, 2d-dp, strings, memoization, space-optimization]
relatedLessons: [a11-2d-dp, a11-lcs, a11-memoization, a11-tabulation, a1-recursion, a1-time-complexity]
companies: []
timeToSolve: 35
---

## 1. Problem restatement

You get two words. You may change the first word with three operations: add one letter anywhere, remove one letter, or replace one letter by another one. Print the smallest number of operations that turns the first word into the second. This number is called the edit distance of the two words.

**Example 1** (the CSES example)

- Input, two lines: `LOVE`, then `MOVIE`
- Output: `2`
- Why: replace L by M, which gives MOVE. Then add an I, which gives MOVIE. One operation is not enough.

**Example 2** (an extra example)

- Input: `ABCD`, then `BCDA`
- Output: `2`
- Why: remove the A at the front and add an A at the end. The words differ in all four places, but the part BCD can stay as it is.

**What the problem statement guarantees**

- The words have n and m letters, with 1 ≤ n, m ≤ 5000.
- All letters are between A and Z.
- Time limit: 1 second (memory limit 512 MB).

## 2. Practice first: try it before reading on

If you have not solved this yet, stop here and try. The words can be long, so a right idea is only the first half of the work.

**How to practise**

1. Set a timer for 35 minutes and talk out loud.
2. Solve Example 2 by hand. Why does it fail to compare the words place by place?
3. Look at the last letter of each word. List everything that can happen to these two letters.
4. Write a solution that is right for short words. Count how often it asks the same question.
5. Make it fast enough for 5000 letters in each word. Then work out how many bytes it needs.

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> The order of the operations doesn't matter. So look at the end of both words first. Either the last letter of the first word is removed, or the last letter of the second word is added, or these two letters belong together.

> [!HINT] Hint 2: the kind of tool you need
> Each of these cases leaves the same task for shorter words. Two lengths describe it: how many letters of each word are still open. Keep one number for each pair of lengths in a table.

> [!HINT] Hint 3: almost the whole plan
> Let `cost[i][j]` be the answer for the first i letters of the first word and the first j of the second. Equal last letters: `cost[i-1][j-1]`. Otherwise: 1 plus the smallest of the three neighbours (diagonal, left, above). Turning a word into nothing, or nothing into a word, costs its length. Then ask how many rows you really have to keep.

**Check yourself before revealing the walkthrough**

- [ ] LOVE and MOVIE give 2
- [ ] ABCD and BCDA give 2, not 4
- [ ] L and LLLLLLL give 6
- [ ] LOL and L give 2, so the first row and the first column are right
- [ ] I know how many megabytes the full table needs, and how to avoid it

## 3. Interview script: understand the problem (≈4 min)

**Me:** I can add, remove and replace letters, and each operation costs 1. May I add a letter at any place, also at the front?

**Interviewer:** Yes, anywhere.

**Me:** Is a swap of two neighbours one operation?

**Interviewer:** No. There are only these three.

**Me:** So turning AB into BA costs 2, for example with two replacements. Let me check if I can compare the words place by place. ABCD and BCDA differ in every place, so that would be 4.

```text
place by place:        letters that may move:

A B C D                A B C D _
B C D A                _ B C D A

4 replacements         remove A, keep B C D, add A:  2 operations
```

**Me:** So one operation at the front can bring all other letters into the right place. Comparing equal positions is not the answer. I have to decide which letters belong together.

**Interviewer:** Good. What are the sizes?

**Me:** Up to 5000 letters in each word, you say. So 25 million pairs of positions. One small step per pair is possible in a second. But I have to watch the memory, if I store something for every pair.

**Interviewer:** Yes, keep that in mind.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| 1 ≤ n, m ≤ 5000 | n · m is at most 25 million. One small step for each pair is possible, much more is not. |
| Letters A to Z | One `char` for each letter. No letter needs special treatment. |
| Both words have at least one letter | Empty words only appear as smaller questions. |
| Time limit 1 s, memory limit 512 MB | A table of `int` for all pairs has about 100 MB. It fits, but it's the largest cost of the solution. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| Each operation costs 1 | The cost is a count. The answer is at most the length of the longer word. |
| No swap of neighbours | Three cases are enough. |
| Letters can be added anywhere | Positions shift, so I can't compare equal positions. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| Each word is on its own line without spaces | I read two lines. |
| Only the number is wanted, not the operations | This allows a version with little memory. |

### Edge cases I will keep in mind

- Equal words: `A` and `A`, answer 0.
- One letter each, different: `A` and `B`, answer 1.
- Only additions: `L` and `LLLLLLL`, answer 6.
- Only removals: `LOL` and `L`, answer 2.
- No letter in common: `AAAAA` and `BBBBB`, answer 5.
- The largest input: 5000 letters in each word.

## 4. Think out loud: from first idea to best solution

> "I look at the ends of the two words. The last letter of the first word is removed, or the last letter of the second one is added, or the two belong together. That's a recursion with three branches, and it's far too slow. But its questions are pairs of lengths, so I store the answers. As a table that's 25 million entries, about 100 MB. Then I see that a row needs only the row above, and two rows with 40 KB are enough."

The state here is a pair of prefixes, as in [[cses-longest-common-subsequence|Longest Common Subsequence]]. That page introduces such tables from the beginning. A **prefix** is the beginning of a word, and the prefix of length i has its first i letters. What is new here is that each step has a price.

### Approach 1: Try all three operations at the end (too slow)

#### What I say out loud

> "edits(i, j) is the fewest operations that turn the first i letters of s into the first j letters of t. If the last letters are equal, they cost nothing, and I go on with both words one letter shorter. If not, I try to replace, to add and to remove, and take the cheapest."

#### Intuition

Think of the finished work. Every letter of s was kept, replaced or removed. Every letter of t was kept, came from a replacement, or was added. The letters that belong together never cross. So for the two last letters there are only these cases:

```text
s = . . . . x      the first i letters
t = . . . y        the first j letters

pair x and y:   free if x = y, otherwise 1 (replace)   rest: (i-1, j-1)
add y:          costs 1, the letter y is done          rest: (i,   j-1)
remove x:       costs 1, the letter x is done          rest: (i-1, j)
```

The picture shows the calls for the short words AB and BC. The label is (i, j) = operations.

```mermaid title="AB to BC: calls (letters of s, letters of t)"
flowchart TD
    A["(2, 2) = 2"] -->|replace B by C| B["(1, 1) = 1"]
    A -->|add C| C["(2, 1) = 1"]
    A -->|remove B| D["(1, 2) = 2"]
    B -->|replace| E["(0, 0) = 0"]
    B -->|add| F["(1, 0) = 1"]
    B -->|remove| G["(0, 1) = 1"]
    C -->|B stays| H["(1, 0) = 1, again"]
    D -->|replace| I["(0, 1) = 1, again"]
    D -->|add| J["(1, 1) = 1, again"]
    D -->|remove| K["(0, 2) = 2"]
```

Notice `(1, 1)`: it comes up twice, and the second time it makes its three calls again (not drawn). Notice also that two ways cost 2 here. Two replacements, or "remove A, keep B, add C".

#### Algorithm

1. `edits(i, j)`: if i is 0, return j. If j is 0, return i.
2. If the letters number i of s and number j of t are equal, return `edits(i - 1, j - 1)`.
3. Otherwise work out `replace` = `edits(i - 1, j - 1)`, `add` = `edits(i, j - 1)` and `remove` = `edits(i - 1, j)`.
4. Return 1 plus the smallest of the three.

#### Why it is correct

- **An empty first word** needs j additions. An empty second word needs i removals. Nothing cheaper is possible, because one operation changes the length by at most one.
- **All cases are covered:** either the last letter of s is removed, or the last letter of t is added, or both remain. If both remain, they are each the last one of the kept letters, so they belong together.
- **The rest is a task of the same kind**, and it should be as cheap as possible. That's what the smaller call returns.
- **Equal letters are always paired.** Why don't I have to try "add" and "remove" there? Because they can't be cheaper. From the question (i, j − 1) I can get an answer for (i − 1, j − 1) with one more operation: first add the missing letter of s, then do the same as before. So `edits(i - 1, j - 1)` is at most 1 + `edits(i, j - 1)`. In the same way it is at most 1 + `edits(i - 1, j)`.

#### Dry run

AB and BC. Each line is a finished call in which both prefixes have letters, in the order in which they finish.

| Finished call | Last letters | replace / add / remove | Returns |
|---|---|---|---|
| `edits(1, 1)` | A and B | 0 / 1 / 1 | 1 |
| `edits(2, 1)` | B and B | equal, free | 1 |
| `edits(1, 1)`, second time | A and B | 0 / 1 / 1 | 1 |
| `edits(1, 2)` | A and C | 1 / 1 / 2 | 2 |
| `edits(2, 2)` | B and C | 1 / 1 / 2 | 2 |

With the 9 calls for an empty prefix there are 14 calls. The program prints `2`.

#### Java code

```java title="Approach 1: try all three operations (only for small inputs)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;

public class Main {
    static String s, t;

    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        s = in.readLine().trim();
        t = in.readLine().trim();
        System.out.println(edits(s.length(), t.length()));
    }

    /** The fewest operations that turn the first i letters of s into the first j letters of t. */
    static int edits(int i, int j) {
        if (i == 0) return j;                               // add the j letters
        if (j == 0) return i;                               // remove the i letters
        if (s.charAt(i - 1) == t.charAt(j - 1)) return edits(i - 1, j - 1);
        int replace = edits(i - 1, j - 1);
        int add = edits(i, j - 1);
        int remove = edits(i - 1, j);
        return 1 + Math.min(replace, Math.min(add, remove));
    }
}
```

#### Time complexity

**Exponential.** Each call with different last letters makes three more calls. Every call shortens the words by at least one letter in total, so there are at most 3^(n + m) calls at the bottom. That's an upper limit. For words without a common letter I counted 2,524 calls for n = m = 5, 12,146,179 for n = m = 10, and 377,393,953 for n = m = 12. Two more letters make it about 30 times slower.

#### Space complexity

**O(n + m)** for the call stack, because at most n + m calls are open at the same time.

#### The bridge to the next approach

> "LOVE and MOVIE take 78 calls, but there are only 5 times 6 pairs of lengths. For 5000 letters each, there are 25 million pairs. That's a number I can handle. So each pair should be worked out once."

### Approach 2: Store the answer for each pair of lengths

#### What I say out loud

> "The cost for the rest depends only on how many letters are left in each word. What I did at the ends doesn't matter any more. So I store the result for each pair (i, j), and I look there first."

#### Intuition

This is the recursion with a memory, called [[a11-memoization|memoization]]. The state is the pair (i, j).

The number of questions is now small. The number of nested calls is a new problem: the recursion goes from the end of the words to their beginning. With 5000 letters, thousands of calls are open at the same moment.

#### Algorithm

1. Make a table with n + 1 rows and m + 1 columns, filled with −1 for "not known yet".
2. `remember(i, j)`: answer the cases i = 0 and j = 0 directly. Return `memo[i][j]` if it is known.
3. Otherwise compute it as in Approach 1, store it and return it.

#### Why it is correct

It does the calculation of Approach 1. A stored number belongs to the same two prefixes, so it is what a new calculation would give. A real cost is never −1.

#### Dry run

AB and BC.

| Moment | Last letters | Effect |
|---|---|---|
| (1, 1) | A and B | store 1 |
| (2, 1) | B and B | store 1, from (1, 0) |
| (1, 1) again | | **read 1** |
| (1, 2) | A and C | store 2 |
| (2, 2) | B and C | store 2 |

That's 11 calls instead of 14. For LOVE and MOVIE it's 25 calls instead of 78, and only 10 of the 20 pairs with letters on both sides are needed. For two words with 12 letters and nothing in common, it's 433 calls instead of 377,393,953.

#### Java code

```java title="Approach 2: store the answer for each pair (only for small inputs in the browser)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.Arrays;

public class Main {
    static final int UNKNOWN = -1;
    static String s, t;
    static int[][] memo;                                    // memo[i][j]

    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        s = in.readLine().trim();
        t = in.readLine().trim();
        memo = new int[s.length() + 1][t.length() + 1];
        for (int[] row : memo) Arrays.fill(row, UNKNOWN);
        System.out.println(remember(s.length(), t.length()));
    }

    /** The fewest operations from the first i letters of s to the first j of t. Works out each pair once. */
    static int remember(int i, int j) {
        if (i == 0) return j;
        if (j == 0) return i;
        if (memo[i][j] != UNKNOWN) return memo[i][j];       // asked before
        if (s.charAt(i - 1) == t.charAt(j - 1)) {
            memo[i][j] = remember(i - 1, j - 1);
        } else {
            int replace = remember(i - 1, j - 1);
            int add = remember(i, j - 1);
            int remove = remember(i - 1, j);
            memo[i][j] = 1 + Math.min(replace, Math.min(add, remove));
        }
        return memo[i][j];
    }
}
```

#### Time complexity

**O(n · m).** Each pair is worked out at most once and makes at most three calls. For n = m = 5000 without a common letter, I counted 75,000,001 calls and 25,000,000 stored pairs. For two random words of this length, there were 70,193,636 calls and 24,013,017 stored pairs.

#### Space complexity

**O(n · m).** The table has 5001 · 5001 = 25,010,001 `int` values, about 100 MB. In both tests, 5,001 calls were open at the same time. In general it can't be more than n + m = 10,000. My JVM managed the largest official tests with its normal stack size, but the Java language promises no particular size.

#### The bridge to the next approach

> "The answer is right and fast enough, but I don't like thousands of nested calls. An entry needs its three neighbours: diagonal, left and above. If I fill the table row by row, they are always ready. So two loops do the same work without recursion."

### Approach 3: Fill the table row by row

#### What I say out loud

> "cost[i][j] is the fewest operations from the first i letters of s to the first j of t. Row 0 is 0, 1, 2 and so on, because I add letters. Column 0 as well, because I remove letters. Then each entry takes the diagonal value if the letters are equal. Otherwise it's one plus the smallest of the three neighbours."

#### Intuition

Each of the three operations is one neighbour in the table:

```text
              j - 1          j
          +-----------+-----------+
  i - 1   |  replace  |  remove   |     equal letters:
          | (or keep) |           |       copy the diagonal
          +-----------+-----------+     different letters:
  i       |    add    |     ?     |       1 + the smallest of the three
          +-----------+-----------+
```

"Remove" uses up a letter of s, so it comes from the row above. "Add" produces a letter of t, so it comes from the column on the left. "Replace" does both.

Here is the full table for LOVE and MOVIE. The brackets show a cheapest way.

```text
                 M    O    V    I    E
          j  0   1    2    3    4    5
i = 0       [0]  1    2    3    4    5
i = 1  L     1  [1]   2    3    4    5
i = 2  O     2   2   [1]   2    3    4
i = 3  V     3   3    2   [1]  [2]   3
i = 4  E     4   4    3    2    2   [2]
```

Follow the brackets from the top left. The step to 1 replaces L by M. The two diagonal steps for O and V are free. The step to the right adds an I, and the diagonal step for E is free again. Together that's 2.

#### Algorithm

1. Make a table `cost` with n + 1 rows and m + 1 columns.
2. Set `cost[i][0] = i` and `cost[0][j] = j`.
3. For i from 1 to n, for j from 1 to m: with equal letters copy `cost[i - 1][j - 1]`. Otherwise store 1 plus the smallest of `cost[i - 1][j - 1]`, `cost[i][j - 1]` and `cost[i - 1][j]`.
4. Print `cost[n][m]`.

#### Why it is correct

**Invariant:** when the entry (i, j) is finished, it is the edit distance of the first i letters of s and the first j letters of t.

Row 0 and column 0 are right, as in Approach 1. For any other entry, the three neighbours lie in the row above or to the left in the same row. They are finished, and they are right. The rule is the one from Approach 1, so the entry is right, too. The last entry talks about both whole words.

#### Dry run

LOVE and MOVIE, some decisions of each row.

| Entry | Letters | replace / add / remove | Result |
|---|---|---|---|
| (1, 1) | L, M | 0 / 1 / 1 | 1 |
| (1, 2) | L, O | 1 / 1 / 2 | 2 |
| (2, 1) | O, M | 1 / 2 / 1 | 2 |
| (2, 2) | O, O | equal | copy 1 |
| (3, 3) | V, V | equal | copy 1 |
| (3, 4) | V, I | 2 / 1 / 3 | 2, by adding the I |
| (4, 4) | E, I | 1 / 2 / 2 | 2 |
| (4, 5) | E, E | equal | copy 2 |

The program prints `cost[4][5]` = `2`.

#### Java code

```java title="Approach 3: fill the table row by row (only for small tables)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;

public class Main {
    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        String s = in.readLine().trim(), t = in.readLine().trim();
        int n = s.length(), m = t.length();

        int[][] cost = new int[n + 1][m + 1];               // cost[i][j]: first i of s to first j of t
        for (int i = 0; i <= n; i++) cost[i][0] = i;        // remove everything
        for (int j = 0; j <= m; j++) cost[0][j] = j;        // add everything
        for (int i = 1; i <= n; i++) {
            for (int j = 1; j <= m; j++) {
                if (s.charAt(i - 1) == t.charAt(j - 1)) {
                    cost[i][j] = cost[i - 1][j - 1];        // equal letters are free
                } else {
                    int replace = cost[i - 1][j - 1], add = cost[i][j - 1], remove = cost[i - 1][j];
                    cost[i][j] = 1 + Math.min(replace, Math.min(add, remove));
                }
            }
        }
        System.out.println(cost[n][m]);
    }
}
```

#### Time complexity

**O(n · m).** The two loops make 25 million steps for the largest input. Each step compares two letters and takes at most two minimums. By the rough rule of 10^8 simple steps per second, that's about a quarter of a second.

#### Space complexity

**O(n · m)**, again 25,010,001 `int` values, about 100 MB. The limit of 512 MB allows it. With `short` values it would be 50 MB, since no entry is larger than 5000.

#### The bridge to the next approach

> "Every entry reads the row above and its own row. All older rows are never read again, because only the number is wanted. So why should I keep 5,001 rows? Two are enough: the finished one and the one I'm writing."

### Approach 4: Keep two rows (recommended)

#### What I say out loud

> "I keep the row above and the current row. The rule stays the same: `above[j - 1]` is replace, `row[j - 1]` is add, `above[j]` is remove. After each letter of s I swap the two arrays. I must not forget to set the first entry of the new row to i."

#### Intuition

It is the same table, seen through a window with a height of two rows:

```text
              M  O  V  I  E
          0   1  2  3  4  5
i = 2     2   2  1  2  3  4      above:  finished, only read
i = 3     3   3  2  1  .  .      row:    written from left to right

the entry for I needs   2 (diagonal), 1 (left), 3 (above)
so it becomes           1 + 1 = 2
```

When the row for i = 3 is finished, the array with the row for i = 2 is no longer needed. It gets the values for i = 4. So the two arrays change their roles, and nothing is copied.

#### Algorithm

1. Make two arrays with m + 1 places. Fill `above` with 0, 1, 2, …, m.
2. For i from 1 to n:
   - set `row[0] = i`;
   - for j from 1 to m, use the rule of Approach 3, with `above` for i − 1 and `row` for i;
   - swap `above` and `row`.
3. Print `above[m]`, because the last finished row is called `above` after the swap.

#### Why it is correct

**Invariant:** at the start of the round for i, `above` contains the row i − 1 of the big table.

For i = 1 it is row 0. In the round, `row[0] = i` is column 0. Then every entry reads `above[j - 1]`, `row[j - 1]` and `above[j]`. These are the entries (i − 1, j − 1), (i, j − 1) and (i − 1, j) of the big table. So `row` becomes the row i. The old values in `row` are written over before they are read, because the loop goes from left to right. After the swap, the invariant holds for the next round.

**The 25-second version to say to the interviewer:**

> "I look at the last letters of two prefixes. Equal letters are free. Otherwise I pay one operation and take the cheapest of three smaller questions: replace shortens both words, add shortens the target, remove shortens the source. That's a table with 25 million entries. Each row needs only the row above, so I keep two rows. The time is n times m, and the memory is 40 kilobytes instead of 100 megabytes."

#### Dry run

LOVE and MOVIE. Each line shows the finished row.

| i | Letter | `row[0..5]` | Where the value comes from |
|---|---|---|---|
| start | | `0 1 2 3 4 5` | only additions |
| 1 | L | `1 1 2 3 4 5` | no letter is equal, L is replaced by M |
| 2 | O | `2 2 1 2 3 4` | `row[2]` copies the diagonal 1 |
| 3 | V | `3 3 2 1 2 3` | `row[3]` copies the diagonal 1 |
| 4 | E | `4 4 3 2 2 2` | `row[5]` copies the diagonal 2 |

After the last swap, the program prints `above[5]` = `2`.

#### Java code

```java title="Approach 4: keep two rows (recommended)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;

public class Main {
    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        char[] s = in.readLine().trim().toCharArray(), t = in.readLine().trim().toCharArray();
        int n = s.length, m = t.length;

        int[] above = new int[m + 1];                       // the row for i - 1
        int[] row = new int[m + 1];                         // the row for i
        for (int j = 0; j <= m; j++) above[j] = j;          // row 0: add everything
        for (int i = 1; i <= n; i++) {
            row[0] = i;                                     // column 0: remove everything
            for (int j = 1; j <= m; j++) {
                if (s[i - 1] == t[j - 1]) {
                    row[j] = above[j - 1];
                } else {
                    row[j] = 1 + Math.min(above[j - 1], Math.min(row[j - 1], above[j]));
                }
            }
            int[] old = above;                              // the finished row becomes the row above,
            above = row;                                    // the old one is written over next
            row = old;
        }
        System.out.println(above[m]);
    }
}
```

#### Time complexity

**O(n · m)**, the same 25 million steps as before. The inner loop walks through two short arrays from neighbour to neighbour, which is a pleasant pattern for the processor.

#### Space complexity

**O(m)**: two arrays with at most 5,001 `int` values, together about 40 KB. Turning s into t costs the same as turning t into s, so the shorter word could be used for the rows. Then it is O(min(n, m)). At this size it makes no real difference. The words themselves are the input.

#### The bridge to the next approach

> "This is enough here. But think of a spell checker, where the two words are almost equal. Then most entries describe silly ways: remove many letters, and add them again later. Far away from the diagonal the cost is large. Can I skip these entries, if I know that the answer is small?"

### Alternative: Only the entries near the diagonal

#### What I say out loud

> "If a way uses at most L operations, then i and j never differ by more than L, because only adding and removing change the difference. So I compute only a band around the diagonal. If the result is at most L, it's right. If not, I double L and try again."

#### Intuition

At the entry (i, j), at least |i − j| letters were added or removed. So every way through this entry costs at least |i − j|. For LOVE and MOVIE, the length differs by 1, so I start with the limit 1:

```text
limit 1                          limit 2

        M  O  V  I  E                    M  O  V  I  E
     0  1  .  .  .  .                 0  1  2  .  .  .
L    1  1  2  .  .  .            L    1  1  2  3  .  .
O    .  2  1  2  .  .            O    2  2  1  2  3  .
V    .  .  2  1  2  .            V    .  3  2  1  2  3
E    .  .  .  2  2  2            E    .  .  3  2  2  2

result 2 is more than 1:         result 2 is at most 2:
not proven, try again            proven
```

The dots are never computed. They count as "very far away". The first band already contains the right number, but the program can't know that yet.

#### Algorithm

1. Start with `limit` = the difference of the lengths, but at least 1.
2. Fill the table only where |i − j| ≤ `limit`, with two rows. Treat entries outside as very expensive.
3. If the result is at most `limit`, print it. Otherwise double `limit` and go to step 2.

#### Why it is correct

- The result of a band is the cost of a real way, so it is never too small.
- Suppose the result is at most `limit`. Then the true answer d is at most `limit`, too. A cheapest way with d operations never leaves the band, because |i − j| ≤ d ≤ `limit` on all its entries. So the band contains it, and the result is d.
- The loop ends: at the latest when the band covers the whole table.

#### Dry run

LOVE and MOVIE, the two rounds from the picture.

| Round | `limit` | Entries in the last row | Result | Decision |
|---|---|---|---|---|
| 1 | 1 | j = 3, 4, 5: `2 2 2` | 2 | 2 > 1, double the limit |
| 2 | 2 | j = 2, 3, 4, 5: `3 2 2 2` | 2 | 2 ≤ 2, print `2` |

#### Java code

```java title="Alternative: only the entries near the diagonal"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.Arrays;

public class Main {
    static final int FAR = 1_000_000;                       // larger than any answer

    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        char[] s = in.readLine().trim().toCharArray(), t = in.readLine().trim().toCharArray();
        int limit = Math.max(1, Math.abs(s.length - t.length));
        int result = withinBand(s, t, limit);
        while (result > limit) {                            // not proven yet: allow twice the distance
            limit *= 2;
            result = withinBand(s, t, limit);
        }
        System.out.println(result);
    }

    /** The cheapest way that only uses entries with |i - j| <= limit. */
    static int withinBand(char[] s, char[] t, int limit) {
        int n = s.length, m = t.length;
        int[] above = new int[m + 1], row = new int[m + 1];
        Arrays.fill(above, FAR);
        Arrays.fill(row, FAR);
        for (int j = 0; j <= Math.min(m, limit); j++) above[j] = j;
        for (int i = 1; i <= n; i++) {
            int from = Math.max(1, i - limit), to = Math.min(m, i + limit);
            row[from - 1] = from == 1 && i <= limit ? i : FAR;          // column 0, or outside the band
            for (int j = from; j <= to; j++) {
                if (s[i - 1] == t[j - 1]) {
                    row[j] = above[j - 1];
                } else {
                    row[j] = 1 + Math.min(above[j - 1], Math.min(row[j - 1], above[j]));
                }
            }
            if (to < m) row[to + 1] = FAR;                  // the next row may read this place
            int[] old = above;
            above = row;
            row = old;
        }
        return above[m];
    }
}
```

#### Time complexity

**O(n · (d + 1))**, where d is the answer. A band with the limit L has at most 2L + 1 entries in each row. The last limit is less than 2d (or the first limit), and the earlier rounds together cost no more than about the last one. I ran it with a random word of 5000 letters and a copy with 10 replaced letters: 334,628 entries instead of 25 million. For two unrelated random words with the distance 4,410 it needed 84,597,188 entries, more than three times the full table.

#### Space complexity

**O(m)** for two rows.

## 5. Comparison table

n and m = the lengths of the words, d = the answer. No approach depends on chance.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Try all three operations | exponential | O(3^(n + m)) | O(n + m) call stack |
| 2. Store the answer for each pair | O(n · m) | O(n · m) | O(n · m), about 100 MB, and thousands of nested calls |
| 3. Fill the table row by row | O(n · m) | O(n · m) | O(n · m), about 100 MB |
| 4. Keep two rows | O(n · m) | O(n · m) | O(m), about 40 KB |
| Alternative: near the diagonal | O(n · (d + 1)) | O(n · (d + 1)) | O(m) |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Three operations | Shows the three cases | Hopeless from about 12 letters | As a first idea, and to test other versions |
| 2. Store each pair | Small change to the recursion | Deep recursion, large table | For short words |
| 3. Full table | Can show the operations | 100 MB | If the operations themselves are wanted |
| 4. Two rows | Fast, 40 KB, short | Only the number | The answer here |
| Alternative: near the diagonal | Very fast for similar words | More work than the full table for very different words | Spell checkers, comparing two versions of a text |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 4. Draw the table of Approach 3 to explain it, and say the two memory numbers: 100 MB and 40 KB.

**Is it optimal?** In the worst case, no method is known that is faster than n · m by a real power, such as n^1.9 for n = m. There are tricks that handle many entries at once with the bits of a `long`, up to 64 in one step. They need far fewer steps, but nobody expects them in an interview, and 25 million steps are enough here.

**When another one is better in practice:** Approach 3 if you have to print the operations. The alternative if the two words are known to be similar.

**Where to stop:** after two rows. One single array is possible as well, but it saves only 20 KB. The page [[nc-longest-common-subsequence|Longest Common Subsequence (LeetCode)]] shows this step in detail.

## 7. Interview script: code it and test it

### What I say while coding

> "I read two lines and turn them into `char` arrays, because I read single letters very often."

> "`above` starts as 0 to m: from the empty word, I need j additions."

> "In every round, `row[0]` is i. I write this line first, because it's easy to forget."

> "Equal letters: copy the diagonal. No plus one."

> "Otherwise one plus the smallest of three: diagonal for replace, left for add, above for remove."

> "Then I swap the arrays. I need both assignments. If I only write `above = row`, both names mean the same array."

> "After the loop, the last row is in `above`."

### Testing out loud

**A normal case, `LOVE` and `MOVIE`:** the last row is `4 4 3 2 2 2`. It prints `2`. Correct.

**Equal words, `A` and `A`:** the row is `1 0`. It prints `0`. Correct.

**One different letter, `A` and `B`:** the row is `1 1`. It prints `1`. Correct.

**Only additions, `L` and `LLLLLLL`:** the row is `1 0 1 2 3 4 5 6`. It prints `6`. Correct.

**Only removals, `LOL` and `L`:** the rows are `1 0`, `2 1` and `3 2`. It prints `2`. Correct. In the third row the letters are equal, and the value 2 comes from the diagonal, which is column 0. So this test also checks `row[0] = i`.

**No common letter, `AAAAA` and `BBBBB`:** the last row is `5 5 5 5 5 5`. It prints `5`. Correct.

**The largest input:** 5000 times A and 5000 times B. It prints `5000`. Correct, and that's the largest possible answer.

**Official tests:** the site stores 12 CSES tests, and two of them have thousands of letters. Approaches 2, 3 and 4 and the alternative pass all of them. Approach 1 was only run on the eight with at most 13 letters in each word, and passes them.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 3 min | Three operations, no swap, sizes |
| Why place by place fails | 2 min | ABCD and BCDA |
| The cases at the end | 7 min | Replace, add, remove, and the empty words |
| Table | 8 min | Draw LOVE and MOVIE, name the neighbours |
| Memory | 3 min | 100 MB, then two rows |
| Code | 6 min | First entry of each row, the swap |
| Test | 5 min | Equal words, only additions, only removals |
| Challenges and follow-ups | 9 min | Equal letters, printing the operations, similar words |
| Reserve | 2 min | |

**Where the time should go:** into the three neighbours. If you can say which operation belongs to which direction, the code is short.

**If you get stuck:**

1. Take two words with one or two letters and list all ways. Then ask what happened to the last letters.
2. If you mix up "add" and "remove", ask which word gets shorter in the remaining question.
3. If the program prints too small numbers, print the first column. It must be 0, 1, 2, and so on.
4. If two rows confuse you, write the full table first. It is correct for these limits.

## 9. Interviewer challenges

### About the rule

#### If the last letters are equal, why don't you try to add or remove as well?

**What they are testing:** whether the short rule is an accident or an argument.

**How to reason:** compare the neighbours. How far can two neighbouring entries be apart?

**What I say:** "Neighbours differ by at most one, because one additional operation makes up for one letter. So the diagonal entry is at most one plus the left entry, and at most one plus the entry above. Adding and removing would cost exactly these numbers. So the free step is never worse."

**Nuance:** this depends on the prices. If adding and removing were cheaper than keeping, or if keeping had a price, I would take the minimum of all cases. Taking the minimum of all three, with 0 instead of 1 for an equal pair, is always right.

#### Can you compute it from the longest common subsequence?

**What they are testing:** whether you see the difference between two similar problems.

**How to reason:** which operation has no counterpart there?

**What I say:** "Only if replacing is not allowed. Then I keep a longest common subsequence, remove everything else and add everything else. That's n + m minus twice the length. For LOVE and MOVIE, the common part is O, V, E. The formula gives 4 + 5 − 6 = 3. With replacements the answer is 2, because one replacement does the work of a removal and an addition."

**Nuance:** the two answers never contradict each other: the distance without replacements is at least the distance with them, and at most twice as large.

### About the memory

#### How much memory does your table need, and would it work without the two rows?

**What they are testing:** whether you can count bytes.

**How to reason:** entries times 4 bytes, then compare with the limit.

**What I say:** "5001 times 5001 is about 25 million entries. An `int` has 4 bytes, so that's 100 MB. The limit is 512 MB, so it would pass. With two rows I need 40 KB. For words with 100,000 letters the table would need 40 GB, and then two rows are the only possibility of the two. But the time would be 10^10 steps, so I'd need another idea there anyway."

**Nuance:** the values are at most 5000, so `short` with 2 bytes would halve the table.

#### Could you do the loop with only one array?

**What they are testing:** whether you know which old values are needed.

**How to reason:** which of the three neighbours is lost when I write into the same array?

**What I say:** "Yes. `row[j]` still contains the entry above until I write it, and `row[j - 1]` is already the left entry. Only the diagonal is lost, because it was written over one step before. So I keep it in one variable. It saves 20 KB, but the code gets easier to break. I'd write two rows first."

**Nuance:** this is the same question as for the longest common subsequence, where I need the same old value.

## 10. Follow-up questions the interviewer might ask

**"Print the operations."**
Keep the full table and walk back from the last corner. An equal pair or a replacement goes diagonally, an addition goes left, a removal goes up. O(n · m) time and space, and at most n + m steps for the walk. The page [[nc-edit-distance|Edit Distance (LeetCode)]] has the complete code.

**"The operations have different prices."**
Use the price of the operation instead of 1, and take the minimum of all three cases, also for equal letters. The first row and column become multiples of the prices. For equal letters, the diagonal has the price 0. O(n · m) time, O(m) space.

**"A swap of two neighbours is one operation, too."**
Add a fourth case: if the last two letters of both prefixes are the same in the opposite order, look at (i − 2, j − 2) plus 1. Then you need three rows. This version doesn't allow you to edit a swapped pair again. If that must be possible, the rule is more complicated. O(n · m) time, O(m) space.

**"Is the distance at most 3? The words are long."**
Compute only the band with |i − j| ≤ 3. That's at most 7 entries in each row. O(n) time and O(m) space with the code above, or O(1) if you store only the band.

**"Find the word in a dictionary with the smallest distance."**
Comparing with each word costs the sum of all n · m. If many words begin in the same way, put them into a tree of letters (a [[a12-trie|trie]]) and compute one row for each node, so equal beginnings share their rows. O(nodes · m) time in the worst case, and a branch can be left as soon as its whole row is larger than the best distance so far.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Comparing place by place.** For ABCD and BCDA this gives 4 instead of 2 (verified).
- **Using n + m minus twice the common subsequence.** For LOVE and MOVIE this gives 3 instead of 2. That formula knows no replacement.
- **Paying for equal letters.** With "plus one" in every case, LOVE and MOVIE give `5` (verified).
- **Mixing up the neighbours.** With equal prices the number is still right, but the printed operations would be wrong.

### Implementation mistakes

> [!MISTAKE] The first entry of each row is missing
> Without `row[0] = i`, the program prints `0` for `LOL` and `L` instead of `2` (verified). It still prints `2` for LOVE and MOVIE, so the official example doesn't show the mistake.

- **Forgetting the first row.** If `above` starts with zeros, `L` and `LLLLLLL` give `0` instead of `6` (verified).
- **Writing `above = row` without the swap.** Both names then mean the same array. LOVE and MOVIE give `5` (verified).
- **Printing `row[m]` at the end.** After the swap, `row` is the row before the last one. LOVE and MOVIE give `3` (verified).
- **Recursion with 5000 letters.** Thousands of nested calls can end with a `StackOverflowError`, depending on the stack size.

## 12. Pattern recognition

**The pattern:** dynamic programming over two prefixes, with the smallest cost. Every operation is a step to a neighbour in the table. The lesson is [[a11-2d-dp|2D Dynamic Programming]].

**Signals in the problem statement:**

- Two texts, and a list of allowed small changes.
- "The minimum number of operations to turn one into the other."
- Lengths of a few thousand, so that n · m is in the millions.
- Positions can shift, so equal positions don't belong together.

**Related problems in this list:**

- [[cses-longest-common-subsequence|Longest Common Subsequence]]: the same table with a maximum, and the way back in detail.
- [[nc-edit-distance|Edit Distance (LeetCode)]]: short words, empty words, and how to print the operations.
- [[nc-interleaving-string|Interleaving String]]: two prefixes, with true and false.
- [[nc-distinct-subsequences|Distinct Subsequences]]: two prefixes, counting.
- [[nc-regular-expression-matching|Regular Expression Matching]]: a text and a pattern as the two sequences.
- [[cses-book-shop|Book Shop]]: another table that shrinks to very few rows.

**Takeaway:** ask what can happen to the two last letters. Each possibility is one neighbour in the table. If only the number is wanted, keep only the rows that are read.

## 13. 60-second revision card

**Key insight:** equal last letters are free. Otherwise pay 1 and take the cheapest of replace (diagonal), add (left) and remove (above).

**Invariant:** at the start of round i, `above[j]` is the distance between the first i − 1 letters of s and the first j letters of t.

**Complexity:** O(n · m) time, 25 million steps. O(m) space, 40 KB instead of 100 MB.

**Code skeleton:**

```java title="Edit distance with two rows"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;

public class Main {
    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        String s = in.readLine().trim(), t = in.readLine().trim();
        int m = t.length();
        int[] above = new int[m + 1], row = new int[m + 1];
        for (int j = 0; j <= m; j++) above[j] = j;
        for (int i = 1; i <= s.length(); i++) {
            row[0] = i;
            for (int j = 1; j <= m; j++) {
                row[j] = s.charAt(i - 1) == t.charAt(j - 1) ? above[j - 1]
                        : 1 + Math.min(above[j - 1], Math.min(row[j - 1], above[j]));
            }
            int[] old = above;
            above = row;
            row = old;
        }
        System.out.println(above[m]);
    }
}
```

**Main traps:**

- `row[0] = i` in every round, and `above[j] = j` at the start.
- Swap both arrays, then print `above[m]`.
- No plus one for equal letters.
- 25 million `int` values are 100 MB.

**What to say in one breath:** "I look at the last letters of two prefixes. Equal ones cost nothing. Otherwise it's one operation plus the cheapest of three smaller questions: both shorter, the target shorter, or the source shorter. An empty word costs the length of the other one. I fill the table row by row and keep only two rows."
