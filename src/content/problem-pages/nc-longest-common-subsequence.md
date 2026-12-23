---
problemId: nc-longest-common-subsequence
title: Longest Common Subsequence
source: neetcode
sourceUrl: https://leetcode.com/problems/longest-common-subsequence/
difficulty: medium
patterns: [2d-dp, dynamic-programming, strings, space-optimization]
relatedLessons: [a11-lcs, a11-2d-dp, a11-subsequences, a11-memoization, a13-and-or-xor]
companies: []
timeToSolve: 30
---

## 1. Problem restatement

You get two texts. A subsequence of a text is what remains if you delete some letters, or none, and keep the order of the others. Return the length of the longest text that is a subsequence of both. If the two texts have no letter in common, return 0.

**Example 1** (a LeetCode example)

- Input: `text1 = "abcde"`, `text2 = "ace"`
- Output: `3`
- Why: delete b and d from the first text, and "ace" remains.

**Example 2** (a LeetCode example)

- Input: `text1 = "abc"`, `text2 = "def"`
- Output: `0`
- Why: there is no common letter, so only the empty text is a subsequence of both.

**What the problem statement guarantees**

- Both texts have between 1 and 1000 letters.
- All letters are lowercase English letters.

## 2. Practice first: try it before reading on

If you have not solved this yet, stop here and try. Finding a right solution is the first goal. The second one is to notice how much of its memory you never look at again.

**How to practise**

1. Set a timer for 30 minutes and talk out loud.
2. Find the answer for "abcab" and "acb" by hand. Which decisions did you make?
3. Write a method that is right for short texts. Look at its arguments.
4. Improve it until 1000 letters in each text are no problem.
5. Mark in your solution which stored numbers are still needed at a given moment. Then throw the others away.

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> Compare the last letters of both texts. If they are equal, they can be a pair. If not, at least one of them is of no use.

> [!HINT] Hint 2: the kind of tool you need
> A smaller question consists of the beginning of the first text and the beginning of the second. Store the answer for each pair of lengths in a table, row by row.

> [!HINT] Hint 3: almost the whole plan
> Equal letters: the entry diagonally above plus one. Different letters: the larger one of the entry above and the entry on the left. One array can hold the current row, if you save one old value in a variable before you write over it. Let the shorter text define the length of this array.

**Check yourself before revealing the walkthrough**

- [ ] "abcde" and "ace" give 3
- [ ] "ab" and "aa" give 1, not 2
- [ ] "abc" and "def" give 0
- [ ] The order of the two arguments doesn't change the result
- [ ] I can name the one old value that a single row would lose

## 3. Interview script: understand the problem (≈3 min)

**Me:** I look for the longest text that I get from both texts by deleting letters. The letters keep their order, but they don't have to be neighbours. Is that right?

**Interviewer:** Yes.

**Me:** And you want the length. Do you need the text itself?

**Interviewer:** No, only the length.

**Me:** Good, I'll remember that. It may save memory. Now an example by hand, "abcab" and "acb".

```text
text1:   a  b  c  a  b
         |     |     |
text2:   a     c     b          all 3 letters can be paired
```

**Me:** The lines must not cross. I also want an example with repeated letters: "ab" and "aa". The first text has one a, so only one a of the second can be paired. The answer is 1.

**Interviewer:** Correct.

**Me:** Is the order of the two arguments important?

**Interviewer:** What do you think?

**Me:** No. "Subsequence of both" is the same in both directions. So I may swap them, if it helps.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| 1 to 1000 letters in each text | At most 10^6 pairs of positions. One small step for each pair is fine. Trying all subsequences is not. |
| Only lowercase English letters | 26 different letters. One of the solutions below uses that. |
| No text is empty | An empty text only appears as a smaller question. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| Only the length is wanted | I don't have to keep the information for rebuilding the text. |
| Letters don't have to be neighbours | Different letters don't end the search. |
| Repeated letters are possible | I pair positions, and each position only once. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| I may swap the two texts | The result is the same, and the shorter one can define the memory. |
| Nothing is known about how similar the texts are | I plan for the worst case: 10^6 pairs. |

### Edge cases I will keep in mind

- One letter each: "a" and "a" give 1, "a" and "b" give 0.
- No common letter: "abc" and "def", answer 0.
- Equal texts: "abc" and "abc", answer 3.
- Repeated letters: "ab" and "aa", answer 1.
- The first text is the shorter one: "a" and "aaaa", answer 1.
- The largest input: 1000 letters in each text.

## 4. Think out loud: from first idea to best solution

> "The rule comes from the two last letters. With this rule I write a recursion, then I store its answers, then I fill a table. That's the standard way. The interesting part starts afterwards. You only want one number. The table has a million entries, but each row is needed only for the next one. So I go down to two rows, and then to a single one. For that I have to find out which old value gets lost."

The twin of this problem, [[cses-longest-common-subsequence|the CSES version]], introduces the table from the beginning, proves the rule in detail and prints the common sequence. Here I recap the rule and then concentrate on memory.

### Approach 1: Recursion over the last letters (too slow)

#### What I say out loud

> "search(i, j) is the length for the first i letters of text1 and the first j letters of text2. If the last letters are equal, it's one plus search(i − 1, j − 1). If they are different, they can't both be the last letter of the common text. So I drop one of them, try both possibilities, and take the larger result."

#### Intuition

The first i letters of a text are called its **prefix** of length i. Two prefixes, two last letters, and two cases: pair them, or drop one.

This picture shows the calls for Example 1. Calls with an empty prefix return 0 and are left out.

```mermaid title="abcde and ace: calls (letters of text1, letters of text2)"
flowchart TD
    A["(5, 3) = 3"] -->|pair e and e| B["(4, 2) = 2"]
    B -->|drop d| C["(3, 2) = 2"]
    B -->|drop c of text2| D["(4, 1) = 1"]
    C -->|pair c and c| E["(2, 1) = 1"]
    E -->|drop b| F["(1, 1) = 1"]
    D -->|drop d| G["(3, 1) = 1"]
    G -->|drop c of text1| H["(2, 1) = 1, again"]
    H -->|drop b| I["(1, 1) = 1, again"]
```

Notice that the whole part below `(2, 1)` appears twice.

#### Algorithm

1. If i or j is 0, return 0.
2. If the last letters are equal, return 1 + `search(i - 1, j - 1)`.
3. Otherwise return the larger one of `search(i - 1, j)` and `search(i, j - 1)`.

#### Why it is correct

- **Different last letters:** a common text ends with one letter. It can't be both. So at least one of the two last letters is not used, and dropping it loses nothing. Trying both covers all cases.
- **Equal last letters:** a longest common text of these prefixes ends with this letter, because otherwise I could add it. And its last letter can always be moved to the last position in both texts, since nothing comes behind it. So pairing them is safe.
- **An empty prefix** has only the empty subsequence.

#### Dry run

"abcde" and "ace". The table shows the finished calls with two non-empty prefixes, in the order in which they finish.

| Finished call | Last letters | Calculation | Returns |
|---|---|---|---|
| `search(1, 1)` | a and a | 1 + 0 | 1 |
| `search(2, 1)` | b and a | larger one of 1 and 0 | 1 |
| `search(3, 2)` | c and c | 1 + 1 | 2 |
| `search(1, 1)`, second time | a and a | 1 + 0 | 1 |
| `search(2, 1)`, second time | b and a | larger one of 1 and 0 | 1 |
| `search(3, 1)` | c and a | larger one of 1 and 0 | 1 |
| `search(4, 1)` | d and a | larger one of 1 and 0 | 1 |
| `search(4, 2)` | d and c | larger one of 2 and 1 | 2 |
| `search(5, 3)` | e and e | 1 + 2 | 3 |

With the 6 calls for an empty prefix there are 15 calls. It returns 3.

#### Java code

```java title="Approach 1: recursion over the last letters (only for small inputs)"
class Solution {
    public int longestCommonSubsequence(String text1, String text2) {
        return search(text1, text2, text1.length(), text2.length());
    }

    /** The length for the first i letters of text1 and the first j letters of text2. */
    private int search(String text1, String text2, int i, int j) {
        if (i == 0 || j == 0) return 0;                     // nothing left on one side
        if (text1.charAt(i - 1) == text2.charAt(j - 1)) {
            return 1 + search(text1, text2, i - 1, j - 1);
        }
        return Math.max(search(text1, text2, i - 1, j), search(text1, text2, i, j - 1));
    }
}
```

#### Time complexity

**Exponential**, at most O(2^(n + m)), with n and m as the lengths of the texts. The worst case is two texts without a common letter, because every call then makes two more. For 10 letters each I counted 369,511 calls, and for 14 letters each 80,233,199.

#### Space complexity

**O(n + m)** for the call stack. Every call makes at least one prefix shorter.

#### The bridge to the next approach

> "`(2, 1)` was worked out twice, with everything below it. The arguments are two numbers between 0 and 1000. So there are about a million different calls. I'll keep their results."

### Approach 2: Store every result

#### What I say out loud

> "I add a table `known`. One detail: 0 is a possible result, so an entry 0 can't mean both 'the length is 0' and 'not known yet'. I store the length plus one. Then 0 means 'not known', and I don't have to fill the table first."

#### Intuition

This is called [[a11-memoization|memoization]]: the same recursion with a memory. The detail with the 0 is not only cosmetic. Take 10 letters a and 10 letters b. All lengths are 0. If 0 means "not known", nothing is ever found in the table. I counted 369,511 calls for that version, exactly as many as without a table. With the plus one there are 201.

#### Algorithm

1. Make a table with n + 1 rows and m + 1 columns.
2. `remember(i, j)`: return 0 for an empty prefix. If the entry is above 0, return the entry minus 1.
3. Otherwise work out the length as before, store it plus 1, and return it.

#### Why it is correct

The result for (i, j) depends only on these two prefixes, so a stored result is right whenever the same pair comes again. Stored values are at least 1, so they can't be confused with an empty place.

#### Dry run

"abcde" and "ace".

| Moment | Last letters | Effect |
|---|---|---|
| (1, 1) | a and a | length 1, store 2 |
| (2, 1) | b and a | length 1, store 2 |
| (3, 2) | c and c | length 2, store 3 |
| (2, 1) again | | **read 2**, so the length is 1 |
| (3, 1) | c and a | length 1, store 2 |
| (4, 1) | d and a | length 1, store 2 |
| (4, 2) | d and c | length 2, store 3 |
| (5, 3) | e and e | length 3, store 4 |

There are 12 calls instead of 15, and 7 of the 15 pairs with two non-empty prefixes are stored.

#### Java code

```java title="Approach 2: store every result (only for small inputs in the browser)"
class Solution {
    private int[][] known;                                  // known[i][j] = length + 1, or 0 for "not known"

    public int longestCommonSubsequence(String text1, String text2) {
        known = new int[text1.length() + 1][text2.length() + 1];
        return remember(text1, text2, text1.length(), text2.length());
    }

    /** The length for the first i letters of text1 and the first j letters of text2. */
    private int remember(String text1, String text2, int i, int j) {
        if (i == 0 || j == 0) return 0;
        if (known[i][j] > 0) return known[i][j] - 1;        // worked out before
        int length;
        if (text1.charAt(i - 1) == text2.charAt(j - 1)) {
            length = 1 + remember(text1, text2, i - 1, j - 1);
        } else {
            length = Math.max(remember(text1, text2, i - 1, j), remember(text1, text2, i, j - 1));
        }
        known[i][j] = length + 1;
        return length;
    }
}
```

#### Time complexity

**O(n · m).** Every pair is worked out at most once, with at most two calls. For 1000 letters each and nothing in common, I counted 2,000,001 calls.

#### Space complexity

**O(n · m)** for 1001 · 1001 `int` values, about 4 MB. In the same test, 2,000 calls were open at the same time.

#### The bridge to the next approach

> "The recursion jumps through the table in an order that's hard to see. But an entry only needs neighbours above and to the left. If I fill the table row by row, I can see exactly how long each entry is needed. And that's the key to using less memory."

### Approach 3: Fill the whole table

#### What I say out loud

> "best[i][j] is the length for the first i letters of text1 and the first j of text2. Equal letters: diagonal plus one. Different letters: the larger one of above and left. Row 0 and column 0 are 0. The answer is in the last corner."

#### Intuition

Here is the table for Example 1.

```text
               a    c    e
          j  0    1    2    3
i = 0        0    0    0    0
i = 1  a     0   (1)   1    1
i = 2  b     0    1    1    1
i = 3  c     0    1   (2)   2
i = 4  d     0    1    2    2
i = 5  e     0    1    2   (3)
```

The entries in brackets are the pairs a, c and e. Each one is the diagonal neighbour plus one. All other entries copy the larger neighbour.

Now look at the rows as a whole. To write row 4, I read only row 3. Rows 0, 1 and 2 are finished business. At the end I return one entry of the last row.

#### Algorithm

1. Make a table with n + 1 rows and m + 1 columns, all 0.
2. Go through the rows from 1 to n, and through each row from left to right. Apply the rule.
3. Return `best[n][m]`.

#### Why it is correct

**Invariant:** a finished entry (i, j) is the right length for its two prefixes. Row 0 and column 0 are right. The rule reads only the row above and the entry to the left, which are finished. It is the rule from Approach 1, so the new entry is right as well.

#### Dry run

"abcde" and "ace", some entries.

| Entry | Letters | Read | Result |
|---|---|---|---|
| (1, 1) | a = a | diagonal 0 | 1 |
| (1, 2) | a ≠ c | above 0, left 1 | 1 |
| (2, 1) | b ≠ a | above 1, left 0 | 1 |
| (3, 2) | c = c | diagonal 1 | 2 |
| (3, 3) | c ≠ e | above 1, left 2 | 2 |
| (4, 2) | d ≠ c | above 2, left 1 | 2 |
| (5, 3) | e = e | diagonal 2 | 3 |

It returns 3.

#### Java code

```java title="Approach 3: fill the whole table"
class Solution {
    public int longestCommonSubsequence(String text1, String text2) {
        int n = text1.length(), m = text2.length();
        int[][] best = new int[n + 1][m + 1];               // row 0 and column 0 stay 0
        for (int i = 1; i <= n; i++) {
            for (int j = 1; j <= m; j++) {
                if (text1.charAt(i - 1) == text2.charAt(j - 1)) {
                    best[i][j] = best[i - 1][j - 1] + 1;
                } else {
                    best[i][j] = Math.max(best[i - 1][j], best[i][j - 1]);
                }
            }
        }
        return best[n][m];
    }
}
```

#### Time complexity

**O(n · m)**: two loops, one comparison and at most one maximum in each step. That's at most 10^6 steps, which is very little for a rough 10^8 steps per second.

#### Space complexity

**O(n · m)**, about 4 MB for 1,002,001 `int` values.

#### The bridge to the next approach

> "At any moment I read the row above and the current row. That's 2,002 numbers out of a million. The other rows are kept for nothing, because nobody asked for the text itself. So I keep two rows."

### Approach 4: Keep two rows

#### What I say out loud

> "`above` is the finished row, `row` is the one I'm writing. After each letter of text1 the two arrays change their roles. I don't create a new array for every row, and I don't copy anything."

#### Intuition

```text
i = 3, letter c           a    c    e
above  (row 2)       0    1    1    1
row    (row 3)       0    1    2    ?      e is not c: max(1, 2) = 2

after the swap
above  (row 3)       0    1    2    2
row    (old row 2)   0    1    1    1      written over in the next round
```

The array `row` starts each round with old numbers. That's harmless: each place is written before it is read, because the loop runs from left to right. Place 0 is 0 in both arrays, and it never changes.

#### Algorithm

1. Make two arrays with m + 1 zeros.
2. For each letter of text1: fill `row` from left to right by the rule, then swap the two arrays.
3. Return the last entry of `above`, which is the last finished row.

#### Why it is correct

At the start of round i, `above` is the row i − 1 of the big table. For i = 1, that's the zero row. The round computes the row i with the same rule and the same numbers. The swap makes it the new `above`. After n rounds, `above` is the row n.

#### Dry run

"abcde" and "ace". Each line is a finished row.

| i | Letter | `row[0..3]` | What happened |
|---|---|---|---|
| start | | `0 0 0 0` | the empty prefix |
| 1 | a | `0 1 1 1` | a is paired |
| 2 | b | `0 1 1 1` | b is not in "ace" |
| 3 | c | `0 1 2 2` | c is paired: diagonal 1 plus 1 |
| 4 | d | `0 1 2 2` | d is not in "ace" |
| 5 | e | `0 1 2 3` | e is paired: diagonal 2 plus 1 |

It returns 3.

#### Java code

```java title="Approach 4: keep two rows"
class Solution {
    public int longestCommonSubsequence(String text1, String text2) {
        int n = text1.length(), m = text2.length();
        int[] above = new int[m + 1];                       // the row for i - 1
        int[] row = new int[m + 1];                         // the row for i
        for (int i = 1; i <= n; i++) {
            for (int j = 1; j <= m; j++) {                  // row[0] is 0 in both arrays
                if (text1.charAt(i - 1) == text2.charAt(j - 1)) {
                    row[j] = above[j - 1] + 1;
                } else {
                    row[j] = Math.max(above[j], row[j - 1]);
                }
            }
            int[] old = above;                              // swap the two arrays
            above = row;
            row = old;
        }
        return above[m];
    }
}
```

#### Time complexity

**O(n · m)**, the same steps as before. The swap costs a constant number of steps for each row.

#### Space complexity

**O(m)**: two arrays with m + 1 values, about 8 KB for 1000 letters.

#### The bridge to the next approach

> "Two arrays contain almost the same numbers. Can one array be both rows? When I write the entry j, everything to the right is still old, and everything to the left is new. 'Above' is the old value in place j: still there. 'Left' is the new value in place j − 1: also there. 'Diagonal' is the *old* value in place j − 1. That one is gone. It's a single number, so I'll save it in a variable."

### Approach 5: One row and one saved value (recommended)

#### What I say out loud

> "I keep one array. Before I write over best[j], I save the old value in `above`. After the step, this saved value is the diagonal for the next j. At the start of each row, the diagonal is 0, because column 0 is 0. And I let the shorter text define the array, since the order of the two texts doesn't matter."

#### Intuition

This is the array in the middle of round i = 3 (letter c), before the step for j = 2:

```text
                         a      c      e
place                0      1      2      3
array                0      1      1      1
                    new    new    old    old

needed for j = 2:
  above     old place 2    = 1    still in the array
  left      new place 1    = 1    already in the array
  diagonal  old place 1    = 1    written over, but saved in a variable
```

What happens without the variable? Then the program uses the new value in place j − 1. For "ab" and "aa", the first letter a is paired with both letters of "aa":

```text
letter a             a    a
right           0    1    1       the second a uses the OLD place 1: 0
wrong           0    1    2       it uses the NEW place 1: a counts twice
```

The wrong version returns 2 for "ab" and "aa". For Example 1 it returns the right answer 3, so that example doesn't show the mistake.

#### Algorithm

1. If text1 is shorter than text2, swap them.
2. Make an array `best` with (length of text2) + 1 zeros.
3. For each letter of text1: set `diagonal` = 0. For j from 1 to the length of text2:
   - save `above = best[j]`;
   - equal letters: `best[j] = diagonal + 1`. Otherwise: `best[j]` = the larger one of `above` and `best[j - 1]`;
   - set `diagonal = above`.
4. Return the last entry.

#### Why it is correct

**Invariant:** before the step for j in round i, the places 0 to j − 1 contain row i, the places from j on contain row i − 1, and `diagonal` is the entry (i − 1, j − 1).

- At the start of a round, only place 0 counts as new. It is 0 in every row, so it is right in both roles, and `diagonal` = 0 is right.
- In the step, all three numbers of the rule are available, as shown above. So place j gets the value of row i. `above` was the entry (i − 1, j), and that is the diagonal of the next step.

After the last round, the array is the last row of the big table.

**The swap is allowed**, because "a common subsequence of text1 and text2" doesn't mention an order.

**The 25-second version to say to the interviewer:**

> "Look at the last letters of two prefixes. If they are equal, I pair them: diagonal plus one. If not, I drop one of them: the larger one of above and left. Only the length is wanted, so I keep a single row. The entry above is still in the array, the left one is already new, and the diagonal one is saved in a variable before it's written over. That's n times m steps, and an array as long as the shorter text."

#### Dry run

"abcde" and "ace". The rounds for a and c, step by step:

| i, letter | j, letter | `above` | `diagonal` | Decision | `best` after |
|---|---|---|---|---|---|
| 1, a | 1, a | 0 | 0 | equal: 0 + 1 | `0 1 0 0` |
| 1, a | 2, c | 0 | 0 | larger one of 0 and 1 | `0 1 1 0` |
| 1, a | 3, e | 0 | 0 | larger one of 0 and 1 | `0 1 1 1` |
| 3, c | 1, a | 1 | 0 | larger one of 1 and 0 | `0 1 1 1` |
| 3, c | 2, c | 1 | 1 | equal: 1 + 1 | `0 1 2 1` |
| 3, c | 3, e | 1 | 1 | larger one of 1 and 2 | `0 1 2 2` |

The rounds for b and d change nothing. In the round for e, the last step finds two equal letters with `diagonal` = 2, and the array becomes `0 1 2 3`. It returns 3.

#### Java code

```java title="Approach 5: one row and one saved value (recommended)"
class Solution {
    public int longestCommonSubsequence(String text1, String text2) {
        if (text1.length() < text2.length()) {              // the row belongs to the shorter text
            return longestCommonSubsequence(text2, text1);
        }
        int[] best = new int[text2.length() + 1];
        for (int i = 1; i <= text1.length(); i++) {
            int diagonal = 0;                               // old best[j - 1]; column 0 is always 0
            for (int j = 1; j <= text2.length(); j++) {
                int above = best[j];                        // save it before it is written over
                if (text1.charAt(i - 1) == text2.charAt(j - 1)) {
                    best[j] = diagonal + 1;
                } else {
                    best[j] = Math.max(above, best[j - 1]);
                }
                diagonal = above;                           // the old value here is the next diagonal
            }
        }
        return best[text2.length()];
    }
}
```

#### Time complexity

**O(n · m)**, at most 10^6 steps.

#### Space complexity

**O(min(n, m))**: one array of at most 1,001 `int` values, about 4 KB. That's a thousandth of the full table.

#### The bridge to the next approach

> "Memory is as good as I need it. What about time? Look at a row: it goes up by 0 or 1 from one place to the next. So a row is really a list of yes-or-no facts: does it go up here? A computer can work on many such bits in one operation."

### Alternative: A row as bits

#### What I say out loud

> "From one place to the next, a row stays the same or goes up by one. So I store one bit for each place of text2. Then one addition of large numbers does the work for a whole row."

#### Intuition

Take text2 = "abcbc" and the row for the prefix "cba" of another text. The row is 0 1 1 1 2 2. It goes up at the indices 0 and 3 of text2. I cut text2 behind each step up. Now the letter c arrives. It is at the indices 2 and 4.

```text
text2              a    b  c  b    c
index              0    1  2  3    4
steps up before    ^          ^          row 0 1 1 1 2 2
groups           [ a ][ b  c  b ][ c ]
steps up after     ^       ^       ^     row 0 1 1 2 2 3
```

The rule: **in each group, the step moves to the first c, if there is one.** In the last group there was no step, so a new one appears, and the length grows by one.

Why is that right? The k-th step up marks the shortest beginning of text2 that has a common subsequence of length k. With the new letter c, I can also build one of length k from a common one of length k − 1 followed by a c. The best place for this is the first c behind the step number k − 1. That's the first c of the group.

The program stores a 1 where the row stays flat and a 0 where it goes up. In a group, the flat places are ones, and the step at the end is a zero. If I add a 1 at the first c, a carry runs up to the zero and turns it into a one. The first c itself becomes 0. That's the move of the step. Places in between may be changed by the carry, and the part `flat.andNot(match)` turns them back into ones.

#### Algorithm

1. For each letter, make a number `places[letter]` with a 1 bit for each index where text2 has this letter.
2. Start with `flat` = all ones: no step yet.
3. For each letter of text1: `match` = its places, `hits` = `flat` and `match`. Set `flat` = (`flat` + `hits`) or (`flat` without `match`), cut to m bits.
4. Return the number of zeros among the m bits.

#### Why it is correct

The zeros mark the steps up of the current row. The rule for one letter was explained above. A second c in the same group gets a carry *and* its own added 1, so it stays 1. A group without the letter gets no addition and stays as it is. The same is true if the only c of a group is at the step itself: that place is a 0 in `flat`, so it isn't in `hits`. The carry of the last group runs out of the m bits and is cut off. The value at the end of a row is its number of steps up.

#### Dry run

"abcde" and "ace". Index 0 of text2 is the bit on the right.

| Letter | `match` | `hits` | `flat` + `hits` | `flat` without `match` | New `flat` |
|---|---|---|---|---|---|
| start | | | | | `111` |
| a | `001` | `001` | `1000` | `110` | `110` |
| b | `000` | `000` | `110` | `110` | `110` |
| c | `010` | `010` | `1000` | `100` | `100` |
| d | `000` | `000` | `100` | `100` | `100` |
| e | `100` | `100` | `1000` | `000` | `000` |

Three zeros, so it returns 3.

#### Java code

```java title="Alternative: a row as bits"
import java.math.BigInteger;

class Solution {
    public int longestCommonSubsequence(String text1, String text2) {
        int m = text2.length();
        BigInteger[] places = new BigInteger[26];           // bit j of places[c]: letter c at index j of text2
        for (int c = 0; c < 26; c++) places[c] = BigInteger.ZERO;
        for (int j = 0; j < m; j++) {
            int c = text2.charAt(j) - 'a';
            places[c] = places[c].setBit(j);
        }

        BigInteger all = BigInteger.ONE.shiftLeft(m).subtract(BigInteger.ONE);
        BigInteger flat = all;                              // bit j = 0: the row goes up at index j
        for (int i = 0; i < text1.length(); i++) {
            BigInteger match = places[text1.charAt(i) - 'a'];
            BigInteger hits = flat.and(match);
            flat = flat.add(hits).or(flat.andNot(match)).and(all);
        }
        return m - flat.bitCount();                         // the number of steps up
    }
}
```

#### Time complexity

**O(n · m / w)**, where w is the number of bits that the computer handles at once, plus O(n + m). `BigInteger` works with 32 bits at a time in the current implementation. So a row with 1000 places takes a few passes over about 32 numbers, instead of 1000 comparisons. It also creates new objects for each letter, which costs part of the gain.

#### Space complexity

**O(m)** bits for the row and for each of the 26 letters. For 1000 letters that's 27 numbers of 125 bytes, plus the overhead of the objects.

## 5. Comparison table

n and m = the lengths of the two texts, w = the bits in one machine step. No approach depends on chance.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Recursion | exponential | O(2^(n + m)) | O(n + m) call stack |
| 2. Store every result | O(n · m) | O(n · m) | O(n · m), and calls up to n + m deep |
| 3. Whole table | O(n · m) | O(n · m) | O(n · m), 4 MB |
| 4. Two rows | O(n · m) | O(n · m) | O(m), 8 KB |
| 5. One row and one saved value | O(n · m) | O(n · m) | O(min(n, m)), 4 KB |
| Alternative: a row as bits | O(n · m / w + n + m) | O(n · m / w + n + m) | O(m) bits for each letter |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Recursion | Shows the rule | Only for very short texts | As the first step |
| 2. Store every result | Close to the recursion | Deep recursion | If you think in recursions |
| 3. Whole table | Easy to check, can rebuild the text | 4 MB | If the text itself is wanted |
| 4. Two rows | Hard to get wrong | One array more than needed | A safe answer to "use less memory" |
| 5. One row | Least memory of the simple versions | The saved value needs care | The final answer |
| Alternative: bits | Far fewer steps for long texts | Hard to explain and to check | Comparing many long texts |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** write Approach 3 or 4 first, if you are not sure. Then change it into Approach 5 when the interviewer asks about memory. Going there in steps shows more understanding than a finished trick.

**Is it optimal?** In the worst case, no method is known that beats n · m by a real power. The bits save a constant factor, not a power. In memory, one row of the shorter text is what the usual method needs.

**When another one is better in practice:** Approach 3 when the common text itself is needed. The bits when many long texts are compared.

**Where to stop:** after one row, with the test "ab" and "aa". The difference between 8 KB and 4 KB has no practical meaning. It's a test of whether you can say which old values are needed.

## 7. Interview script: code it and test it

### What I say while coding

> "First I make sure that text2 is the shorter one. I call the method again with the texts swapped. That happens at most once, because then the first text is not shorter any more."

> "`best` has one more place than text2 has letters. Place 0 is the empty prefix, and stays 0."

> "At the start of each row, `diagonal` is 0. This line must be inside the outer loop."

> "I save `best[j]` before I write it. Then I apply the rule. Then the saved value becomes the diagonal for the next place."

> "In the rule, `above` is the old value, and `best[j - 1]` is already the new one."

### Testing out loud

**A normal case, "abcde" and "ace":** the rows are `0 1 1 1`, `0 1 1 1`, `0 1 2 2`, `0 1 2 2`, `0 1 2 3`. It returns 3. Correct.

**One letter each:** "a" and "a" give `0 1`, so 1. "a" and "b" give `0 0`, so 0. Correct.

**No common letter, "abc" and "def":** the row stays `0 0 0 0`. It returns 0. Correct.

**Equal texts, "abc" and "abc":** the rows are `0 1 1 1`, `0 1 2 2`, `0 1 2 3`. It returns 3. Correct.

**Repeated letters, "ab" and "aa":** for the letter a, the second place reads `diagonal` = 0, so the row is `0 1 1`. The letter b changes nothing. It returns 1. Correct.

**The first text is shorter, "a" and "aaaa":** the texts are swapped. The array has two places. All four rounds give `0 1`, because the diagonal is 0 each time. It returns 1. Correct.

**The largest input:** 1000 times a in both texts. It returns 1000. Correct.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 2 min | Gaps allowed, only the length |
| The rule | 6 min | Last letters, why pairing is safe |
| Recursion and its repetitions | 4 min | The state is a pair of lengths |
| Table | 7 min | Draw "abcde" and "ace", write the code |
| Less memory | 8 min | Two rows, then the one lost value |
| Test | 5 min | "ab" and "aa", the shorter text first |
| Challenges and follow-ups | 10 min | Rebuilding the text, which text is the row |
| Reserve | 3 min | |

**Where the time should go:** half into the table, half into the question "which old values do I still need?".

**If you get stuck:**

1. If the rule doesn't come, write two short words below each other, draw lines between equal letters, and look at the last line.
2. If the version with one row gives too large numbers, test "ab" and "aa". If you get 2, you are reading a new value as the diagonal.
3. If the single row confuses you, stay with two rows and say that one is possible with a saved value. A correct solution comes first.

## 9. Interviewer challenges

### About the memory

#### Which old value does the single row lose, and why only that one?

**What they are testing:** whether you understand the trick or have memorised it.

**How to reason:** name the three neighbours, and say for each one if it should be old or new.

**What I say:** "Above is old, and it's in the place that I'm about to write. So I can still read it. Left is new, and it was written one step ago. The diagonal is the old value of the place on the left. It was there until one step ago. So exactly this one is missing, and I save it before I write."

**Nuance:** in [[cses-book-shop|Book Shop]], the loop runs from right to left, and then no variable is needed. That works there because the rule reads only old values. Here "left" must be new, so the direction can't be changed.

#### Why should the shorter text be the row?

**What they are testing:** whether you use the symmetry, and know what it changes.

**How to reason:** which length does the array have, and which one is the number of rounds?

**What I say:** "The array has as many places as text2 has letters, plus one. The number of steps is n times m in both cases. So swapping doesn't change the time, but the memory follows the shorter text. For 1 letter against 1000, it's 2 places instead of 1,001."

**Nuance:** the swap is only allowed because the result is symmetric. In a problem like [[nc-distinct-subsequences|Distinct Subsequences]], the two texts have different roles, and I couldn't swap them.

### About the limits

#### Now I want the common text as well. Can you keep your one row?

**What they are testing:** whether you know what was given up.

**How to reason:** rebuilding means repeating the decisions. Which rows are needed for that?

**What I say:** "Not with the simple way back, which needs the whole table. I'd go back to Approach 3 and walk from the last corner to the start: a pair goes diagonally, otherwise I go to the larger neighbour. For 1000 letters that's 4 MB, no problem. For much longer texts there is a method that splits one text in the middle. It needs about twice the time and only a few rows."

**Nuance:** both ways are written out on the page of [[cses-longest-common-subsequence|the CSES version]].

#### Why not count the letters that both texts share?

**What they are testing:** whether you can kill a wrong idea quickly.

**How to reason:** look for texts with the same letters in another order.

**What I say:** "Counting ignores the order. 'abc' and 'cba' share three letters, but the answer is 1. The count is only an upper limit: the answer can't be larger. It could be used to stop early, for example if the count is 0."

**Nuance:** if one text contains only one kind of letter, the count is the right answer.

## 10. Follow-up questions the interviewer might ask

**"How many deletions make the two texts equal?"**
Keep a longest common subsequence and delete the rest of both texts. That's n + m − 2 times the length. O(n · m) time, O(min(n, m)) space.

**"What is the longest palindrome that is a subsequence of one text?"**
A palindrome reads the same in both directions. The answer is the length of a longest common subsequence of the text and its reversed copy. O(n²) time, O(n) space.

**"The common part must be a block of neighbours."**
Different letters then set the entry to 0 instead of copying a neighbour, and the answer is the largest entry that ever appears. With one row, both `diagonal` and the largest value are needed. O(n · m) time, O(min(n, m)) space.

**"text2 is fixed, and you get a thousand different texts to compare with it."**
Prepare the 26 numbers of the bit version once for text2 and use them for every text. O(m) time for the preparation, and then O(n · m / w) for each text.

**"One text has 10^6 letters, the other one 100."**
Use the short one for the row: 101 numbers in memory. The time is 10^8 steps, about one second by the rough rule. The long text can be read letter by letter and never has to be stored.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Adding one without moving both positions.** If a pair is found, both texts get shorter. Otherwise a letter is used twice.
- **Ending the search at different letters.** That's the rule for a block of neighbours. If different letters give 0, "abcde" and "ace" return 1 (verified).
- **Thinking that the single row makes the program faster.** The number of steps is the same.

### Implementation mistakes

> [!MISTAKE] The new value is used as the diagonal
> With `best[j] = best[j - 1] + 1` for equal letters, "ab" and "aa" return 2 instead of 1 (verified). "abcde" and "ace" still return 3, so the example in the statement doesn't show it. Setting `diagonal = best[j]` after the write is the same mistake in another form, and it also returns 2.

- **`diagonal` is not set back to 0 for each row.** Then it still contains a value from the end of the last row. "abcab" and "acb" return 4 (verified), which is longer than the second text.
- **Two rows without a real swap.** After `above = row`, both names mean the same array. "ba" and "aa" return 2 instead of 1 (verified).
- **Forgetting the left neighbour.** If different letters keep only the entry above, "ab" and "ax" return 0 instead of 1 (verified).
- **0 as the mark for "not known yet"** in the version with stored results. The result is right, but for texts without a common letter nothing is saved.

## 12. Pattern recognition

**The pattern:** dynamic programming over two prefixes, with a table that shrinks to one row. The lessons are [[a11-lcs|Longest Common Subsequence]] and [[a11-2d-dp|2D Dynamic Programming]].

**Signals in the problem statement:**

- Two texts, and the order of the letters matters.
- "Subsequence", or "delete letters".
- Only a number is wanted, so old rows can be thrown away.
- 1000 letters in each text: n · m is a million.

**Related problems in this list:**

- [[cses-longest-common-subsequence|Longest Common Subsequence (CSES)]]: the same rule, but the sequence must be printed.
- [[nc-edit-distance|Edit Distance]]: three neighbours with a price. One row works in the same way.
- [[nc-distinct-subsequences|Distinct Subsequences]]: counting, and one row from right to left.
- [[nc-interleaving-string|Interleaving String]]: two prefixes with true and false.
- [[nc-unique-paths|Unique Paths]]: a grid that needs only "above" and "left", so no saved value.

**Takeaway:** first write the full table. Then ask for every value it reads: is it old or new, and is it still there? What is missing goes into a variable.

## 13. 60-second revision card

**Key insight:** equal last letters are paired: diagonal plus one. Of two different ones, one is dropped: the larger one of above and left.

**Invariant:** in round i, the places left of j are row i, the places from j on are row i − 1, and `diagonal` is the entry (i − 1, j − 1).

**Complexity:** O(n · m) time, at most 10^6 steps. O(min(n, m)) space.

**Code skeleton:**

```java title="One row with a saved diagonal" fragment="public int longestCommonSubsequence(String text1, String text2)"
if (text1.length() < text2.length()) return longestCommonSubsequence(text2, text1);
int[] best = new int[text2.length() + 1];
for (int i = 0; i < text1.length(); i++) {
    int diagonal = 0;
    for (int j = 1; j <= text2.length(); j++) {
        int above = best[j];
        best[j] = text1.charAt(i) == text2.charAt(j - 1) ? diagonal + 1 : Math.max(above, best[j - 1]);
        diagonal = above;
    }
}
return best[text2.length()];
```

**Main traps:**

- Save `best[j]` before writing it.
- `diagonal = 0` at the start of every row.
- Test with repeated letters: "ab" and "aa" give 1.
- Without the table, the text itself can't be rebuilt by a simple walk.

**What to say in one breath:** "Two prefixes, two last letters. Equal: pair them, diagonal plus one. Different: drop one, the larger of above and left. Each row needs only the row before, so one array is enough. Above is still there, left is already new, and the diagonal waits in a variable. The shorter text gives the array."
