---
problemId: nc-distinct-subsequences
title: Distinct Subsequences
source: neetcode
sourceUrl: https://leetcode.com/problems/distinct-subsequences/
difficulty: hard
patterns: [2d-dp, dp, counting, memoization, space-optimization]
relatedLessons: [a11-subsequences, a11-lcs, a11-2d-dp, a11-memoization, a9-subsets]
companies: []
timeToSolve: 35
---

## 1. Problem restatement

You get two strings, `s` and `t`. Cross out some letters of `s` (or none), so that the letters that stay, in their old order, spell exactly `t`. Return the number of different ways to do this. Two ways are different if they keep different positions of `s`, even though the result always looks the same.

**Example 1** (a LeetCode example)

- Input: `s = "rabbbit"`, `t = "rabbit"`
- Output: `3`
- Why: one of the three letters `b` has to go. There are three possibilities for which one.

**Example 2** (a LeetCode example)

- Input: `s = "babgbag"`, `t = "bag"`
- Output: `5`
- Why: with positions counted from 0, the letters can be kept at 0 1 3, at 0 1 6, at 0 5 6, at 2 5 6, or at 4 5 6.

**What the problem statement guarantees**

- `s` and `t` have 1 to 1000 letters each.
- Both consist of English letters.
- The answer fits into a 32-bit signed integer.

## 2. Practice first: try it before reading on

If you have not solved this yet, stop here and try. The final program has only a few lines, but every one of them needs a reason.

**How to practise**

1. Set a timer for 35 minutes and talk out loud.
2. List the ways for `s = "abab"` and `t = "ab"` as pairs of positions. There are 3.
3. Look at the last letter of `s`. Which of your ways use it, and which don't? What remains in each group if you cover this letter?
4. Write a solution that is right for short strings. Then think about `s` with 1000 equal letters.
5. Make it fast, and ask at the end how much memory it needs.

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> The last letter of `s` is either crossed out or kept. If it is kept, which letter of `t` must it be?

> [!HINT] Hint 2: the kind of tool you need
> In both cases a smaller question of the same kind is left: a shorter beginning of `s` and a beginning of `t`. There are about a million such pairs. Count each pair once, and store the count.

> [!HINT] Hint 3: almost the whole plan
> Let `ways[i][j]` be the number of ways to get the first j letters of `t` from the first i letters of `s`. It is `ways[i-1][j]`, and if the two last letters are equal, plus `ways[i-1][j-1]`. For j = 0 there is one way: cross out everything. One row is enough if you fill it from the right to the left.

**Check yourself before revealing the walkthrough**

- [ ] `rabbbit` and `rabbit` give 3, not 1 and not 6
- [ ] `b` and `bb` give 0
- [ ] A `t` that is longer than `s` gives 0
- [ ] I can say why the empty string can be formed in one way, not in zero ways
- [ ] I can say what happens if a number in the middle of the calculation is too large for an `int`

## 3. Interview script: understand the problem (≈4 min)

**Me:** The title says "distinct subsequences". A subsequence is what remains after crossing out letters, with the order unchanged. But all the results are equal to `t`. So what is distinct?

**Interviewer:** Look at the first example.

**Me:** `rabbbit` has three letters `b`, and `rabbit` needs two of them. The answer is 3. So the *positions* are distinct, not the strings. I count the ways to choose positions.

**Interviewer:** Yes.

**Me:** Let me list a small case by hand: `s = "abab"` and `t = "ab"`.

```text
position    0  1  2  3
s           a  b  a  b

            a  b  .  .     positions 0 and 1
            a  .  .  b     positions 0 and 3
            .  .  a  b     positions 2 and 3
```

**Me:** Two of the three ways use the last `b`. If I cover it, an `a` remains, at 0 or at 2. These are the ways to get `a` from `aba`. The other way doesn't use the last `b`. It is a way to get `ab` from `aba`. So 3 = 2 + 1, and both numbers are answers to smaller questions.

**Interviewer:** Good. Keep that.

**Me:** Are large and small letters different?

**Interviewer:** Yes. `a` and `A` are different letters.

**Me:** And the count can explode. If `s` has 1000 letters `a` and `t` has 500, the number has 300 digits.

**Interviewer:** Such a test isn't used. The answer always fits into an `int`.

**Me:** The *answer* does. I'll keep in mind that this says nothing about the numbers in the middle.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| `s` and `t` have at most 1000 letters | There are about 10^6 pairs of beginnings. One small step for each pair is fast. |
| Both have at least 1 letter | The empty string is never an input, but I use it inside the table. |
| English letters | Comparing `char` values is enough. |
| The answer fits into 32 bits | I return an `int`. Other table entries may be larger, and I have to say why that is harmless. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| Different positions count as different ways | I add up all possibilities and never remove duplicates. |
| `a` and `A` are different | No conversion of the letters. |
| `t` may be longer than `s` | Then the answer is 0. My rules must give this without an error. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| Only the number is wanted | Listing the ways could mean two billion lines. |
| The strings may be read as often as I like | A streaming version would be possible too, see the follow-ups. |

### Edge cases I will keep in mind

- `t` is longer than `s`: `"ab"`, `"abc"`, answer 0.
- Both strings are equal: `"abc"`, `"abc"`, answer 1.
- `t` is one letter: `"aaa"`, `"a"`, answer 3.
- A letter of `t` does not occur in `s`: `"abc"`, `"d"`, answer 0.
- Equal neighbours in `t`: `"b"`, `"bb"`, answer 0.
- A small answer with a huge number on the way: 20 letters `a`, a `b`, 20 letters `a`, and `t` = 20 letters `a` and a `b`. The answer is 1.
- The largest input: 1000 letters in both.

## 4. Think out loud: from first idea to best solution

> "I decide about the last letter of s: cross it out, or use it as the last letter of t. That's a recursion with two branches, and it doubles again and again for equal letters. But a call only knows two numbers, how much of s and how much of t is left. So I can store the counts, then fill a table, and then keep one row. The interesting questions are the direction of the loop and the size of the numbers."

### Approach 1: Cross out or use, for every letter (too slow)

#### What I say out loud

> "`count(i, j)` is the number of ways to get the first j letters of t from the first i letters of s. I look at letter i of s. I can always cross it out: `count(i - 1, j)`. If it's equal to letter j of t, I can also use it: `count(i - 1, j - 1)`. The two groups are different ways, so I add."

#### Intuition

Here are all calls for `s = "abab"`, `t = "ab"`. A label is (letters left of `s`, letters left of `t`).

```mermaid title="All calls for abab and ab"
flowchart TD
    A["(4, 2) = 3"] -->|cross out b| B["(3, 2) = 1"]
    A -->|use b| C["(3, 1) = 2"]
    B -->|cross out a| D["(2, 2) = 1"]
    D -->|cross out b| E["(1, 2): too short, 0"]
    D -->|use b| F["(1, 1) = 1"]
    F -->|cross out a| G["(0, 1): too short, 0"]
    F -->|use a| H["(0, 0): done, 1"]
    C -->|cross out a| I["(2, 1) = 1"]
    C -->|use a| J["(2, 0): done, 1"]
    I -->|cross out b| K["(1, 1) = 1, again"]
    K -->|cross out a| L["(0, 1): 0"]
    K -->|use a| M["(0, 0): done, 1"]
```

Notice the three boxes with "done". These are the three ways. The arrows with "use" on the route to such a box say which letters are kept. Notice also that (1, 1) appears twice, with the same small tree below it.

#### Algorithm

1. `count(i, j)`: if j is 0, return 1.
2. If i < j, return 0. There are too few letters left.
3. `result` = `count(i - 1, j)`.
4. If letter i of `s` is equal to letter j of `t`, add `count(i - 1, j - 1)`.
5. Return `result`. The answer is `count(m, n)`, with m and n for the lengths of `s` and `t`.

#### Why it is correct

- **Nothing is missing:** in every way, the last letter of `s` is crossed out or kept. If it is kept, it is the last kept letter, so it must be the last letter of `t`.
- **Nothing is counted twice:** no way belongs to both groups, because the last position is kept in one group and not in the other. So adding is right.
- **j = 0 gives 1:** nothing of `t` is left, so all remaining letters of `s` are crossed out. That is exactly one way. With 0 here, every sum would be 0.
- **i < j gives 0:** each kept letter needs its own position.
- **It ends**, because i gets smaller with each call.

#### Dry run

`s = "abab"`, `t = "ab"`. One row for each finished call that compares two letters, in the order in which they finish.

| Finished call | Letters compared | Cross out | Use | Returns |
|---|---|---|---|---|
| (1, 1) | a, a: equal | 0 | 1 | 1 |
| (2, 2) | b, b: equal | 0 | 1 | 1 |
| (3, 2) | a, b: different | 1 | not possible | 1 |
| (1, 1), second time | a, a: equal | 0 | 1 | 1 |
| (2, 1) | b, a: different | 1 | not possible | 1 |
| (3, 1) | a, a: equal | 1 | 1 | 2 |
| (4, 2) | b, b: equal | 1 | 2 | 3 |

With the 6 calls that end at once there are 13 calls. The method returns 3.

#### Java code

```java title="Approach 1: cross out or use, for every letter (only for small inputs)"
class Solution {
    public int numDistinct(String s, String t) {
        return count(s, s.length(), t, t.length());
    }

    /** The number of ways to get the first j letters of t from the first i letters of s. */
    private static int count(String s, int i, String t, int j) {
        if (j == 0) return 1;                               // cross out all the rest: one way
        if (i < j) return 0;                                // too few letters left
        int result = count(s, i - 1, t, j);                 // cross out letter i of s
        if (s.charAt(i - 1) == t.charAt(j - 1)) {
            result += count(s, i - 1, t, j - 1);            // use it as letter j of t
        }
        return result;
    }
}
```

#### Time complexity

**Exponential.** Each call makes up to two more calls. For equal letters, both calls are always made.

I counted the calls for 2k letters `a` in `s` and k in `t`: 705,431 for k = 10, and 155,117,519 for k = 14. A small answer does not help. With an extra `b` at the front of `t`, the answer is 0. It still takes 117,675,359 calls for k = 14. And `s` can have 1000 letters.

#### Space complexity

**O(m)** for the call stack. Each call makes i smaller by one. At most m + 1 calls are open at the same time, which is 1001.

#### The bridge to the next approach

> "(1, 1) was computed twice. Once I came from 'cross out b, use b', once from 'use b, cross out b'. The rest of the question is the same. There are at most 1001 times 1001 different pairs, so I store the count for each pair."

### Approach 2: Store the count for each pair

#### What I say out loud

> "The count depends on i and j only. It doesn't matter which letters behind them I crossed out. So (i, j) is my state. I add a table memo, filled with −1 for 'not known yet'. A count is never negative."

#### Intuition

This is **[[a11-memoization|memoization]]**, a recursion that remembers its results. [[cses-dice-combinations|Dice Combinations]] explains it from the start. What is new here is that a zero is a real result too. Many pairs have the count 0. So 0 must not be the mark for "unknown", or these pairs would be worked out again and again.

Can a stored count be too large for an `int`? Here is a nice argument that it can't, in this approach. The recursion starts at (m, n) and comes to a pair (i, j) only by real decisions about the letters behind i. These decisions are one valid way to form the rest of `t`. Together with every way for (i, j) they give a full way. So the count of a visited pair is never larger than the final answer, and that fits.

#### Algorithm

1. Make a table with m + 1 rows and n + 1 columns, filled with −1.
2. `remember(i, j)`: return 1 for j = 0, and 0 for i < j.
3. If `memo[i][j]` is known, return it.
4. Otherwise compute it as in Approach 1, store it, and return it.

#### Why it is correct

It is the calculation of Approach 1. A stored count belongs to the same two beginnings, so it is the number that a new calculation would give. It is stored after both smaller calls have returned, so it is complete.

#### Dry run

`s = "abab"`, `t = "ab"` again.

| Moment | Cross out | Use | Effect |
|---|---|---|---|
| (1, 1) | 0 | 1 | store 1 |
| (2, 2) | 0 | 1 | store 1 |
| (3, 2) | 1 | not possible | store 1 |
| (1, 1) again | | | **read 1** |
| (2, 1) | 1 | not possible | store 1 |
| (3, 1) | 1 | 1 | store 2 |
| (4, 2) | 1 | 2 | store 3 |

There are 11 calls instead of 13. For the input with 28 letters `a` in `s`, and `b` with 14 letters `a` in `t`, it is 407 calls instead of 117,675,359.

#### Java code

```java title="Approach 2: store the count for each pair (only for small inputs in the browser)"
import java.util.Arrays;

class Solution {
    private static final int UNKNOWN = -1;

    public int numDistinct(String s, String t) {
        int[][] memo = new int[s.length() + 1][t.length() + 1];
        for (int[] row : memo) Arrays.fill(row, UNKNOWN);
        return remember(s, s.length(), t, t.length(), memo);
    }

    private static int remember(String s, int i, String t, int j, int[][] memo) {
        if (j == 0) return 1;
        if (i < j) return 0;
        if (memo[i][j] != UNKNOWN) return memo[i][j];       // asked before
        int result = remember(s, i - 1, t, j, memo);
        if (s.charAt(i - 1) == t.charAt(j - 1)) {
            result += remember(s, i - 1, t, j - 1, memo);
        }
        memo[i][j] = result;
        return result;
    }
}
```

#### Time complexity

**O(m · n).** Each pair is worked out at most once, with at most two calls. Filling the table touches (m + 1) · (n + 1) places, about 10^6. For 1000 letters `a` in `s`, and `b` with 499 letters `a` in `t`, I counted 500,500 calls.

#### Space complexity

**O(m · n)** for the table: 1001 · 1001 `int` values of 4 bytes, about 4 MB. The call stack gets up to 1001 calls deep, which I tested with JDK 17. A browser may allow less. That is why the panel on this page skips the largest inputs for this approach.

#### The bridge to the next approach

> "Row i of memo depends only on row i − 1. So I can fill the rows in order with two loops. Then there's no recursion, and I can check the numbers on paper."

### Approach 3: Fill the table, letter by letter of s

#### What I say out loud

> "`ways[i][j]` is the number of ways to get the first j letters of t from the first i letters of s. Column 0 is all ones: cross out everything. In row 0, the rest is zero: from nothing I can't get a letter. For each other cell I copy the value from above. If the letters are equal, I add the value from above on the left."

#### Intuition

The table has one row per beginning of `s` and one column per beginning of `t`. [[cses-longest-common-subsequence|Longest Common Subsequence]] introduces such tables. The question here is a different one: there you take the *maximum* of two neighbours, here you *add* them. Counting means adding over groups that don't overlap.

Here is the table for Example 2.

```text
                 t:    b    a    g
            j =   0    1    2    3
 s   i = 0        1    0    0    0
 b       1        1    1    0    0
 a       2        1    1    1    0
 b       3        1    2    1    0
 g       4        1    2    1    1
 b       5        1    3    1    1
 a       6        1    3    4    1
 g       7        1    3    4    5
```

Check it like this: a number may only change in a row whose letter is equal to the letter of the column. Row 6 belongs to `a`, so only column 2 changes. All other numbers are copies from above. Here is the last step in detail.

```text
            j =   0    1    2    3
 a       6        1    3   [4]  [1]
                              \   |
                               \  |
 g       7        1    3    4  [5]      5 = 1 + 4,  g is equal to g
```

Notice the 5. One way was already there without this last `g`. Four new ways use it: they are the four ways to get `ba` from the letters before it.

#### Algorithm

1. Make a table `ways` with m + 1 rows and n + 1 columns, all 0.
2. Set `ways[i][0] = 1` for every i.
3. For i from 1 to m and j from 1 to n: set `ways[i][j] = ways[i - 1][j]`. If letter i of `s` is equal to letter j of `t`, add `ways[i - 1][j - 1]`.
4. Return `ways[m][n]`.

#### Why it is correct

**Invariant:** when row i is finished, `ways[i][j]` is the number of ways to get the first j letters of `t` from the first i letters of `s`. If a number is too large for an `int`, this is true for its last 32 bits.

- Column 0 and row 0 are right, as explained.
- For the other cells, the ways split into "letter i is crossed out" and "letter i is used", as in Approach 1. Both numbers stand in the row above, which is finished.

**About numbers that are too large.** The table fills *all* cells, also those that the recursion never visits. In these, the count can be huge. In Java, an `int` addition that overflows keeps the last 32 bits. This is the same as calculating modulo 2^32. The table uses only additions, and for additions it makes no difference whether you take the remainder at every step or only at the end. So the last cell is the true answer modulo 2^32. The true answer is less than 2^31, so it comes out exactly.

#### Dry run

`s = "abab"`, `t = "ab"`.

| i | Letter of `s` | `ways[i][0..2]` | What happened |
|---|---|---|---|
| 0 | | `1 0 0` | only the empty string can be formed |
| 1 | a | `1 1 0` | j = 1: 0 + 1 |
| 2 | b | `1 1 1` | j = 2: 0 + 1; column 1 is copied |
| 3 | a | `1 2 1` | j = 1: 1 + 1; column 2 is copied |
| 4 | b | `1 2 3` | j = 2: 1 + 2 |

It returns `ways[4][2]` = 3. The 1 and the 2 in the last sum are the two groups that I found by hand.

#### Java code

```java title="Approach 3: fill the table, letter by letter of s"
class Solution {
    public int numDistinct(String s, String t) {
        int m = s.length(), n = t.length();
        int[][] ways = new int[m + 1][n + 1];               // ways[i][j]: i letters of s, j letters of t
        for (int i = 0; i <= m; i++) ways[i][0] = 1;        // cross out everything
        for (int i = 1; i <= m; i++) {
            for (int j = 1; j <= n; j++) {
                ways[i][j] = ways[i - 1][j];                // cross out letter i of s
                if (s.charAt(i - 1) == t.charAt(j - 1)) {
                    ways[i][j] += ways[i - 1][j - 1];       // or use it for letter j of t
                }
            }
        }
        return ways[m][n];
    }
}
```

#### Time complexity

**O(m · n).** The inner step runs m · n times, at most 10^6. By the rough rule of 10^8 simple steps per second, that is about 10 milliseconds.

#### Space complexity

**O(m · n)**, about 4 MB as before. There is no call stack.

#### The bridge to the next approach

> "Row i needs only row i − 1. Most cells are even plain copies. If I keep one row and leave it where it is, the copies cost nothing. I only have to write a cell when the letters are equal. But then I must be careful with the value on the left: it has to be the one from the row above."

### Approach 4: One row, from right to left (recommended)

#### What I say out loud

> "I keep `ways[j]`, the number of ways for the first j letters of t, with the letters of s that I've seen so far. For each letter of s, I go through t from the right to the left. Where the letters are equal, I add `ways[j - 1]` to `ways[j]`. Going to the left, `ways[j - 1]` is still the value without this letter of s. So the letter is used at most once."

#### Intuition

The direction has the same reason as in [[cses-book-shop|Book Shop]]: a thing may be used only once, so its own update must not be visible yet. Here the thing is one letter of `s`.

The smallest example is `s = "b"`, `t = "bb"`. One `b` can't be two.

```text
              ways[0]  ways[1]  ways[2]
start            1        0        0

left to right, wrong:
  j = 1          1       [1]       0       1 = 0 + 1
  j = 2          1        1       [1]      1 = 0 + 1, the same b again

right to left, right:
  j = 2          1        0       [0]      0 = 0 + 0
  j = 1          1       [1]       0       1 = 0 + 1
```

The wrong direction gives 1 instead of 0. For Example 1 it gives 6 instead of 3.

The dangerous part: for Example 2, the wrong direction gives the right 5. Why? The mistake shows only if one letter changes `ways[j - 1]` and then also `ways[j]`. For that, it must be equal to two neighbouring letters of `t`. In `bag` no two neighbours are equal. In `rabbit` there is `bb`. So test with a `t` that has a double letter.

#### Algorithm

1. Make an array `ways` with n + 1 places. Set `ways[0] = 1`.
2. For each letter c of `s`, from left to right: for j from n down to 1, if letter j of `t` is c, add `ways[j - 1]` to `ways[j]`.
3. Return `ways[n]`.

#### Why it is correct

**Invariant:** in the round for letter i of `s`, before the step for j, the places 0 to j hold row i − 1 of the big table, and the places after j hold row i.

- The step reads `ways[j]` and `ways[j - 1]`. Both are still row i − 1. This is what the rule needs.
- If the letters differ, row i has the same value as row i − 1. Nothing has to be done.
- `ways[0]` is never changed. It is 1 in all rows.

So after each round the array is the next row. `int` values that overflow are harmless, for the reason given in Approach 3: there are only additions.

**The 25-second version to say to the interviewer:**

> "I go through s letter by letter. `ways[j]` is the number of ways to form the first j letters of t so far. A letter c can finish a beginning of t that ends with c. The number of new ways is the number of ways for the beginning that is one letter shorter. I update from right to left, so one letter of s isn't used twice. That's m times n steps, one million, and one array."

#### Dry run

`s = "abab"`, `t = "ab"`.

| Letter of `s` | j = 2 (`b`) | j = 1 (`a`) | `ways` after |
|---|---|---|---|
| start | | | `1 0 0` |
| a | different, stays 0 | equal: 0 + 1 = 1 | `1 1 0` |
| b | equal: 0 + 1 = 1 | different | `1 1 1` |
| a | different | equal: 1 + 1 = 2 | `1 2 1` |
| b | equal: 1 + 2 = 3 | different | `1 2 3` |

It returns `ways[2]` = 3. The rows are the ones of Approach 3.

#### Java code

```java title="Approach 4: one row, from right to left (recommended)"
class Solution {
    public int numDistinct(String s, String t) {
        int n = t.length();
        int[] ways = new int[n + 1];                        // ways[j]: the first j letters of t
        ways[0] = 1;                                        // the empty beginning
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            for (int j = n; j >= 1; j--) {                  // downwards: ways[j - 1] is still without c
                if (t.charAt(j - 1) == c) ways[j] += ways[j - 1];
            }
        }
        return ways[n];
    }
}
```

#### Time complexity

**O(m · n).** The inner loop always has n steps, so there are m · n comparisons, at most 10^6. An addition happens only for equal letters.

#### Space complexity

**O(n)**: 1001 `int` values, about 4 KB instead of 4 MB.

#### The bridge to the next approach

> "This is the version I'd write. One thing still bothers me a little: the inner loop looks at every letter of t, but does something only where the letter is equal. If the letters are mixed, most steps do nothing. I could prepare a list of the right places."

### Alternative: Visit only the matching places of t

#### What I say out loud

> "For every letter, I link its positions in t from the right to the left. When I read a letter c from s, I start at the last position of c in t and follow the links. So I visit only the places where I really add something, and I still go from right to left."

#### Intuition

For `t = "rabbit"`, the letter `b` occurs at places 3 and 4 (counted from 1).

```text
place j         1   2   3   4   5   6
t               r   a   b   b   i   t

last['b'] = 4,  before[4] = 3,  before[3] = 0    visit 4, 3, stop
last['r'] = 1,  before[1] = 0                    visit 1, stop
last['x'] = 0                                    visit nothing
```

Notice that 0 means "no further place". This works because the places are counted from 1. The two arrays are linked lists without node objects.

#### Algorithm

1. For j from 1 to n: let c be letter j of `t`. Set `before[j] = last[c]`, then `last[c] = j`.
2. Set `ways[0] = 1`.
3. For each letter c of `s`: start with j = `last[c]`. While j > 0, add `ways[j - 1]` to `ways[j]` and go to `before[j]`.
4. Return `ways[n]`.

#### Why it is correct

It does the same additions in the same order as Approach 4. The steps that are left out are those with different letters, and they did nothing. The links go to smaller places, because `last[c]` was set earlier, for a smaller j. So the direction is still from right to left.

#### Dry run

`s = "abab"`, `t = "ab"`. The lists are: `a` → 1, `b` → 2.

| Letter of `s` | Places visited | Addition | `ways` after |
|---|---|---|---|
| start | | | `1 0 0` |
| a | 1 | 0 + 1 | `1 1 0` |
| b | 2 | 0 + 1 | `1 1 1` |
| a | 1 | 1 + 1 | `1 2 1` |
| b | 2 | 1 + 2 | `1 2 3` |

There are 4 visits instead of 8 comparisons. It returns 3.

#### Java code

```java title="Alternative: visit only the matching places of t"
class Solution {
    public int numDistinct(String s, String t) {
        int n = t.length();
        int[] last = new int[128];                          // last place of each letter, 0 = none
        int[] before = new int[n + 1];                      // the previous place with the same letter
        for (int j = 1; j <= n; j++) {
            char c = t.charAt(j - 1);
            before[j] = last[c];
            last[c] = j;
        }
        int[] ways = new int[n + 1];
        ways[0] = 1;
        for (int i = 0; i < s.length(); i++) {
            for (int j = last[s.charAt(i)]; j > 0; j = before[j]) ways[j] += ways[j - 1];
        }
        return ways[n];
    }
}
```

#### Time complexity

**O(m + n + p)**, where p is the number of pairs of equal letters, one from `s` and one from `t`. In the worst case all letters are equal, and p = m · n. So the worst case is still O(m · n). For two random strings with 1000 small letters each, I counted 38,590 visits instead of 1,000,000 comparisons.

#### Space complexity

**O(n)** for the two arrays of length n + 1, plus 128 places for the letters. All English letters have codes below 128.

## 5. Comparison table

m = length of `s`, n = length of `t`, p = number of pairs of equal letters (at most m · n). "Expected" for the alternative means: letters that are spread evenly over an alphabet of 26.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Cross out or use | exponential for many equal letters | exponential, at most 2^m paths | O(m) call stack |
| 2. Store the count for each pair | O(m · n) | O(m · n) | O(m · n), about 4 MB |
| 3. Fill the table | O(m · n) | O(m · n) | O(m · n), about 4 MB |
| 4. One row, from right to left | O(m · n) | O(m · n) | O(n), about 4 KB |
| Alternative: only the matching places | O(m + n + p), p ≈ m · n / 26 | O(m · n) | O(n) |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Cross out or use | Shows the two groups; easy to trust | Hopeless for 30 equal letters | As a first idea, and as a reference for tests |
| 2. Store each pair | Small change; no visited count is larger than the answer | Up to 1001 calls deep | If you prefer to think from the end |
| 3. Fill the table | Easy to draw and check; the ways can be read from it | 4 MB | If the interviewer wants to see the numbers, or a list of ways |
| 4. One row | Shortest code, little memory | The direction must be right | The answer here |
| Alternative | Skips all useless comparisons | A little more code | Long strings with many different letters |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 4. Derive it from the table of Approach 3, and draw at least one row change. The code alone looks like a trick.

**Is it optimal?** One million steps is little. I don't know a method that is much better than m · n for all inputs. The alternative is much faster for mixed letters, but not for equal ones.

**When another one is better in practice:** the alternative, if `s` is a very long text and `t` has many different letters. Approach 3, if the ways themselves have to be listed.

**Where to stop:** after Approach 4, the reason for the direction, and one sentence about the overflow. Mention the alternative, and write it only if you are asked.

## 7. Interview script: code it and test it

### What I say while coding

> "`ways[j]` is the number of ways to form the first j letters of t with the letters of s so far. I need n + 1 places."

> "`ways[0] = 1`. There's one way to form nothing: use no letter."

> "The outer loop goes over s from left to right. The inner loop goes over t from right to left. I write a comment there, because the direction matters."

> "There's no else branch. If the letters differ, the old value stays."

> "An `int` is enough. The answer fits, and sums that wrap around in the middle don't spoil it, because I only add."

### Testing out loud

**A normal case, Example 2:** the rows after `b a b g b a g` are `1100`, `1110`, `1210`, `1211`, `1311`, `1341`, `1345`. It returns 5. Correct.

**A double letter in `t`, Example 1:** after `rab` the array is `1 1 1 1 0 0 0`. The second `b` makes it `1 1 1 2 1 0 0`, the third `1 1 1 3 3 0 0`. Then `i` and `t` pass the 3 on to the end. It returns 3. Correct.

**`t` is longer, `"ab"`, `"abc"`:** the array ends as `1 1 1 0`. It returns 0, and I needed no special case. Correct.

**Equal strings, `"abc"`, `"abc"`:** one new 1 per letter, at the end `1 1 1 1`. It returns 1. Correct.

**One letter, `"aaa"`, `"a"`:** `ways[1]` becomes 1, 2, 3. It returns 3. Correct.

**A letter that does not occur, `"abc"`, `"d"`:** nothing is ever added. It returns 0. Correct.

**Equal neighbours, `"b"`, `"bb"`:** j = 2 adds 0, then j = 1 adds 1. It returns 0. Correct.

**A huge number on the way, 20 `a`, `b`, 20 `a`, and `t` = 20 `a`, `b`:** when the `b` comes, `ways[20]` is 1, so `ways[21]` becomes 1. Afterwards `ways[20]` grows to "40 choose 20" = 137,846,528,820. The `int` shows 407575348 instead. But no `b` follows, so nobody reads it. It returns 1. Correct.

**The largest input:** 1000 letters `a` in both strings. There is one way, and it returns 1 after 10^6 steps. Correct.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 4 min | Positions are counted, not strings; size of the answer |
| By hand | 3 min | `abab` and `ab`, split by the last letter |
| Recursion | 6 min | The two groups, base cases 1 and 0 |
| Table | 8 min | Draw it for a small example |
| One row | 5 min | Direction, with `b` and `bb` |
| Code | 4 min | Two loops |
| Test | 5 min | Example 1 because of `bb`, `t` longer than `s` |
| Challenges and follow-ups | 10 min | Overflow, direction, listing |

**Where the time should go:** into the split by the last letter. If you can say why the two groups don't overlap and cover everything, the formula is already there.

**If you get stuck:**

1. Write down all ways for a tiny input as positions. Sort them into those that use the last letter of `s`, and those that don't.
2. If you don't know the base cases, ask what the smallest call in your example has to return, so that the sum gets right.
3. If one row gives too large a count, use two rows. With two rows the direction doesn't matter.

## 9. Interviewer challenges

### About the numbers and the loop

#### Some entries of your table overflow. Why is the result still right?

**What they are testing:** whether you noticed it, and whether you can give a reason instead of hoping.

**How to reason:** which operations does the program use? What does Java do when an `int` addition gets too large?

**What I say:** "Java keeps the last 32 bits. That's calculating modulo 2^32. I only add, and additions can be done modulo 2^32 at every step without changing the final remainder. You promise that the true answer is less than 2^31. So its remainder is the number itself."

**Nuance:** there is a second argument. If an entry is larger than the answer, it can't be part of the answer, because all numbers are non-negative and only get added. The argument would break if I compared entries, divided, or took a maximum. `Math.addExact` would even make a right program fail: for the test with 20 `a`, `b`, 20 `a` it throws an `ArithmeticException` (verified). If the final answer could be too large, I would need a modulus, a `long`, or `BigInteger`.

#### Why from right to left? In your example the other direction works too.

**What they are testing:** whether you know when the mistake becomes visible.

**How to reason:** find a letter of `s` that changes two neighbouring entries in one round.

**What I say:** "The new value of `ways[j]` needs the old `ways[j - 1]`. From left to right, `ways[j - 1]` may have been changed by the same letter. Then this letter is counted for two places of t. It only happens if t has two equal neighbours, so `bag` doesn't show it. With `b` and `bb` I get 1 instead of 0, and with `rabbbit` and `rabbit` 6 instead of 3."

**Nuance:** you could keep the other direction and save the old value in a variable, as in the one-row version of [[nc-longest-common-subsequence|Longest Common Subsequence]]. There both the new left value and the old one are needed, so a variable is the only way.

### About the table

#### Why is there one way to form the empty string, and not zero?

**What they are testing:** whether a base case is a fact for you or a trick.

**How to reason:** say what is counted, and count it for the empty string.

**What I say:** "I count choices of positions. For the empty string I choose no position, and there's exactly one way to do that. It's also what the sum needs: if t is one letter `a`, each `a` in s must add 1. This 1 is the value `ways[0]`."

**Nuance:** in the recursion, the order of the two base cases matters. j = 0 has to be checked before "no letters of `s` left". Otherwise the call (0, 0) gives 0, and `abab` with `ab` gives 1 instead of 3 (verified).

#### The table has cells that can't matter. Can you skip them?

**What they are testing:** whether you see which part of the table is used.

**How to reason:** how many letters of `t` can be formed at most after i letters? How many must be formed at least, so that the rest can still fit?

**What I say:** "After i letters of s, at most i letters of t are formed. And at least n − (m − i) must be formed, since only m − i letters are left. So j can run from min(n, i) down to max(1, n − m + i). If t is almost as long as s, only a narrow band remains. For m = 1000 and n = 990, that's about 11 cells per row instead of 990."

**Nuance:** the worst case is n = m / 2, and there it saves only about half. I'd mention it and leave it out, because it adds two more bounds that can be wrong.

## 10. Follow-up questions the interviewer might ask

**"List all the ways."**
Keep the full table and walk back from (m, n) with a recursion. From (i, j) go to (i − 1, j) if this entry is not 0. If the letters are equal and `ways[i - 1][j - 1]` is not 0, note position i and go there. Zeros are never entered, so every path ends at a real way. O(m · n) for the table, plus O(m) for each way. This needs true zeros, not zeros from an overflow, so use a second table of `boolean` values for "possible".

**"How many different strings can be made from `s` by crossing out letters?"**
Now equal strings count once, and there is no `t`. The state is one number, and the last occurrence of each letter is needed to remove duplicates. O(m) time. That is [[cses-distinct-subsequences|the CSES problem with the same name]].

**"Is there at least one way?"**
Then no table is needed. Read `s` once with a finger on `t`, and move the finger whenever the letter fits. Taking the earliest fitting letter is always safe here. O(m) time, O(1) space.

**"`s` is a stream, and I want to know the count at any time."**
Approach 4 reads `s` letter by letter and never looks back. After each letter, `ways[n]` is the current count. O(n) time per letter and O(n) space. The count can grow without limit now, so agree on a modulus.

**"Return the length of the shortest part of `s` that contains `t` as a subsequence."**
Keep the same table shape, but store a position instead of a count: the latest start of a part that ends here and contains the first j letters. Equal letters take over the start from `[j - 1]`, and different letters keep the old one. O(m · n) time, O(n) space.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Reading "distinct" as "different strings".** All results are equal to `t`. The positions are different.
- **Always using a letter if it fits.** Then equal letters have one branch only. For Example 1 and for Example 2 the result is 1 (verified). Crossing out must stay possible, even if the letters are equal.
- **Taking the maximum instead of the sum.** That is the habit from the longest common subsequence. Here groups are counted.
- **Reading the promise about 32 bits as a promise about the whole table.**

### Implementation mistakes

> [!MISTAKE] The inner loop runs from left to right
> For `rabbbit` and `rabbit` it returns 6 instead of 3 (verified). For `babgbag` and `bag` it returns the right 5, so a test without a double letter in `t` does not find it.

- **Forgetting `ways[0] = 1`.** Then every entry stays 0, and so does the answer.
- **0 as the mark for "unknown" in the memo table.** The results are right, but pairs with the count 0 are computed again and again.
- **Checking `i == 0` before `j == 0` in the recursion.** `abab` with `ab` then gives 1 instead of 3.
- **Mixing up place j and index j − 1.** `ways[j]` belongs to j letters, and the last of them is `t.charAt(j - 1)`.

## 12. Pattern recognition

**The pattern:** counting over two beginnings. The last letter splits all ways into groups that don't overlap, and the counts are added. The lessons are [[a11-subsequences|Subsequences]] and [[a11-lcs|Longest Common Subsequence]].

**Signals in the problem statement:**

- "The number of ways" together with "subsequence".
- Two strings with about 1000 letters each, so a million pairs are fine.
- A promise about the size of the answer, or a modulus: the numbers grow exponentially, so nobody can list them.
- Every letter has two options: use it or leave it out.

**Related problems in this list:**

- [[cses-longest-common-subsequence|Longest Common Subsequence]]: the same table with a maximum.
- [[cses-distinct-subsequences|Distinct Subsequences (CSES)]]: counts different strings, not positions.
- [[nc-interleaving-string|Interleaving String]]: two beginnings again, with yes or no.
- [[nc-target-sum|Target Sum]]: counts decisions for numbers, also with one row from right to left.
- [[cses-book-shop|Book Shop]]: why the loop runs downwards if each thing may be used once.
- [[nc-coin-change-ii|Coin Change II]]: the opposite direction, because each coin may be used again.

**Takeaway:** for "how many ways", find a question about the last element that sorts all ways into separate groups. Then add.

## 13. 60-second revision card

**Key insight:** the last letter of `s` is crossed out, or it is the last letter of `t`. The two groups are separate, so add their counts.

**Invariant:** after some letters of `s`, `ways[j]` is the number of ways to form the first j letters of `t` from them.

**Complexity:** O(m · n) time, at most 10^6 steps. O(n) space.

**Code skeleton:**

```java title="Distinct Subsequences with one row" fragment="public int numDistinct(String s, String t)"
int n = t.length();
int[] ways = new int[n + 1];
ways[0] = 1;
for (char c : s.toCharArray()) {
    for (int j = n; j >= 1; j--) {
        if (t.charAt(j - 1) == c) ways[j] += ways[j - 1];
    }
}
return ways[n];
```

**Main traps:**

- From right to left. Test with a double letter in `t`.
- `ways[0] = 1`.
- Equal letters: use it **or** cross it out.
- Entries may overflow. With additions only, that is harmless.

**What to say in one breath:** "`ways[j]` counts how often the first j letters of t can be formed so far. A new letter c finishes every beginning of t that ends with c, so I add the count of the beginning that is one letter shorter. From right to left, because one letter of s may be used only once. The empty beginning has one way."
