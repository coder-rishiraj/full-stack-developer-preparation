---
problemId: nc-edit-distance
title: Edit Distance
source: neetcode
sourceUrl: https://leetcode.com/problems/edit-distance/
difficulty: medium
patterns: [2d-dp, dynamic-programming, strings, reconstruction]
relatedLessons: [a11-2d-dp, a11-lcs, a11-memoization, a11-tabulation, a1-recursion]
companies: []
timeToSolve: 35
---

## 1. Problem restatement

You get two words, `word1` and `word2`. You want to change `word1` into `word2`. In one operation, you can insert one letter, delete one letter, or replace one letter by another. Return the smallest number of operations.

**Example 1** (a LeetCode example)

- Input: `word1 = "horse"`, `word2 = "ros"`
- Output: `3`
- Why: replace h by r, which gives "rorse". Delete the second r: "rose". Delete the e: "ros".

**Example 2** (an extra example)

- Input: `word1 = ""`, `word2 = "abc"`
- Output: `3`
- Why: the first word is empty, so all three letters must be inserted.

**What the problem statement guarantees**

- Each word has between 0 and 500 letters. So a word can be empty.
- All letters are lowercase English letters.

## 2. Practice first: try it before reading on

If you have not solved this yet, stop here and try. When your number is right, go one step further: make your program tell you *which* operations to do.

**How to practise**

1. Set a timer for 35 minutes and talk out loud.
2. Change "horse" into "ros" by hand. Go from left to right, and write down the word after each operation.
3. At the first letters, what are your options? What is left to do after each of them?
4. Write a solution that is right for short words. Test it with empty words.
5. Make it fast enough for 500 letters. Then add a method that lists the operations.

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> Look at the first letter of each word. If they are equal, leave them alone. If not, there are three possible operations. After each one, some first letters are finished for good.

> [!HINT] Hint 2: the kind of tool you need
> What remains is always the end of word1 and the end of word2. Two positions describe it. Store the number of operations for each pair of positions.

> [!HINT] Hint 3: almost the whole plan
> Let `left[i][j]` be the operations still needed when i letters of word1 and j letters of word2 are finished. Equal letters: `left[i+1][j+1]`. Otherwise 1 plus the smallest of `left[i+1][j+1]` (replace), `left[i+1][j]` (delete) and `left[i][j+1]` (insert). If one word is finished, the rest of the other one is the cost. Fill the table from the end, and read off the operations from the start.

**Check yourself before revealing the walkthrough**

- [ ] "horse" and "ros" give 3
- [ ] "" and "abc" give 3, "a" and "" give 1, "" and "" give 0
- [ ] "or" and "ro" give 2
- [ ] I can say which position moves for insert, and which one for delete
- [ ] I can list the operations, not only count them

## 3. Interview script: understand the problem (≈4 min)

**Me:** I change word1 into word2 with inserts, deletes and replacements. Only word1 is changed, right?

**Interviewer:** Yes, word2 is the goal.

**Me:** Can the words be empty?

**Interviewer:** Yes, both can have the length 0.

**Me:** So "" to "abc" is three inserts, "abc" to "" is three deletes, and "" to "" is 0. Let me do "horse" to "ros" from left to right. I mark with a bar what is already finished.

```text
word            next letters     operation
| h o r s e     h and r          replace h by r
r | o r s e     o and o          equal, go on
r o | r s e     r and s          delete r
r o | s e       s and s          equal, go on
r o s | e       e and nothing    delete e
r o s |                          done: 3 operations
```

**Me:** Left of the bar, the word is already the beginning of "ros". Right of the bar, it's an untouched end of "horse". So the situation is described by two positions.

**Interviewer:** That's a good way to see it. Would it cost the same in the other direction, from "ros" to "horse"?

**Me:** Yes. Every operation can be undone by one operation. An insert is undone by a delete, a delete by an insert, and a replacement by a replacement. So I can play the whole list backwards with the same number of steps.

**Interviewer:** Should you return the operations?

**Me:** I understood that you want the number. But I'd like to show at the end how to get the list.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| 0 to 500 letters in each word | 501 · 501, about 250,000 pairs of positions. A full table is small. |
| A word can be empty | The simplest questions can be the whole input. My code must not touch letter 0 without a check. |
| Lowercase English letters | One `char` each, no special cases. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| Both words can be empty | The answer is then the length of the other word. |
| Three operations, each counts as one | At most max(n, m) operations are needed: replace what is there, then insert or delete the rest. |
| The number is wanted, the list is a welcome extra | I keep the table, because it contains the list. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| Any shortest list of operations is fine | There can be several with the same number. |
| Neither word is `null` | The statement speaks of words only. |

### Edge cases I will keep in mind

- Both words are empty: 0.
- One is empty: "" and "abc" give 3, "a" and "" give 1.
- Equal words: "same" and "same", answer 0.
- One different letter: "a" and "b", answer 1.
- One letter more: "abc" and "abcd", answer 1.
- The largest input: 500 letters in each word, nothing in common, answer 500.

## 4. Think out loud: from first idea to best solution

> "I go through both words from the left. Equal letters cost nothing. If they are different, I try the three operations, and each one leaves an end of word1 and an end of word2. As a recursion, that's too slow, but there are only 250,000 pairs of ends. So I store the results, then I fill a table. The table has one more use: from its first corner, I can follow the cheapest steps and read off the operations in their natural order."

The twin of this problem, [[cses-edit-distance|the CSES version]], has words with 5000 letters, and is about time and memory. It works with the *beginnings* of the words. Here I work with the *ends*. Both are right, and the ideas are the same. The ends have an advantage: the list of operations comes out from left to right.

### Approach 1: Try all three operations (too slow)

#### What I say out loud

> "convert(i, j) is the number of operations I still need when the first i letters of word1 and the first j letters of word2 are finished. Equal letters: go on with both. Different ones: replace moves both positions. Delete moves only i. Insert moves only j, because the inserted letter is the one that word2 wants here, and the letter of word1 is still waiting."

#### Intuition

The question is which positions move:

| Operation | What happens to the word | i | j |
|---|---|---|---|
| letters are equal | nothing | + 1 | + 1 |
| replace | the letter of word1 becomes the letter of word2 | + 1 | + 1 |
| delete | the letter of word1 disappears | + 1 | stays |
| insert | the letter of word2 is put in front | stays | + 1 |

The picture shows all calls for the short words "or" and "ro". The label is (i, j) = operations still needed.

```mermaid title="or to ro: calls (finished in word1, finished in word2)"
flowchart TD
    A["(0, 0) = 2"] -->|replace o by r| B["(1, 1) = 1"]
    A -->|delete o| C["(1, 0) = 1"]
    A -->|insert r| D["(0, 1) = 1"]
    B -->|replace r by o| E["(2, 2) = 0"]
    B -->|delete r| F["(2, 1) = 1"]
    B -->|insert o| G["(1, 2) = 1"]
    C -->|r stays| H["(2, 1) = 1, again"]
    D -->|o stays| I["(1, 2) = 1, again"]
```

Notice that all three first steps lead to 2. Two replacements work. So do "delete the o, insert it at the end" and "insert an r, delete the other one". A swap of two letters always costs two operations here.

#### Algorithm

1. If i is at the end of word1, return the number of letters that are left in word2. All of them must be inserted.
2. If j is at the end of word2, return the number of letters that are left in word1. All of them must be deleted.
3. If the letters at i and j are equal, return `convert(i + 1, j + 1)`.
4. Otherwise return 1 plus the smallest result of the three operations.

#### Why it is correct

- **The order of the operations is free.** They change different places of the word, so I can do them from left to right.
- **Something must happen at the front.** In the finished work, the first open letter of word1 is deleted, or it is kept or replaced, or something is inserted before it. These are the three branches.
- **Equal letters may always be kept.** Suppose there is a cheapest list that does something else at the front. If it deletes the letter of word1, then the first letter of word2 must come from somewhere, from a later letter or an insert. I can use the first letter of word1 for it instead, and delete that later letter, or save the insert. This doesn't cost more. If it inserts, the same argument works with the two words exchanged.
- **The end:** when one word is finished, only one kind of operation is useful, once for each letter that is left.

#### Dry run

"or" and "ro". These are all calls, in the order in which they finish.

| Finished call | Letters | replace / delete / insert | Returns |
|---|---|---|---|
| `convert(2, 2)` | both finished | | 0 |
| `convert(2, 1)` | word1 finished, o left | | 1 |
| `convert(1, 2)` | word2 finished, r left | | 1 |
| `convert(1, 1)` | r and o | 0 / 1 / 1 | 1 |
| `convert(2, 1)`, second time | word1 finished | | 1 |
| `convert(1, 0)` | r and r | equal | 1 |
| `convert(1, 2)`, second time | word2 finished | | 1 |
| `convert(0, 1)` | o and o | equal | 1 |
| `convert(0, 0)` | o and r | 1 / 1 / 1 | 2 |

It returns 2 after 9 calls.

#### Java code

```java title="Approach 1: try all three operations (only for small inputs)"
class Solution {
    public int minDistance(String word1, String word2) {
        return convert(word1, word2, 0, 0);
    }

    /** The fewest operations from word1 without its first i letters to word2 without its first j. */
    private int convert(String word1, String word2, int i, int j) {
        if (i == word1.length()) return word2.length() - j; // insert the rest of word2
        if (j == word2.length()) return word1.length() - i; // delete the rest of word1
        if (word1.charAt(i) == word2.charAt(j)) return convert(word1, word2, i + 1, j + 1);
        int replace = convert(word1, word2, i + 1, j + 1);
        int delete = convert(word1, word2, i + 1, j);
        int insert = convert(word1, word2, i, j + 1);
        return 1 + Math.min(replace, Math.min(delete, insert));
    }
}
```

#### Time complexity

**Exponential**, at most O(3^(n + m)), with n and m as the lengths of the words. "horse" and "ros" need 77 calls. For two words with 10 letters and nothing in common, I counted 12,146,179 calls.

#### Space complexity

**O(n + m)** for the call stack: every call moves at least one position.

#### The bridge to the next approach

> "'horse' and 'ros' need 77 calls, but there are only 6 times 4 pairs of positions. For 500 letters each, there are 251,001 pairs. So I store the result of each pair."

### Approach 2: Store the result for each pair of positions

#### What I say out loud

> "What I have done on the left doesn't change what is left to do on the right. So the pair (i, j) is enough. I use an array of `Integer`, where null means 'not known yet'. A 0 is a real result here, for equal ends, so I can't use 0 as the mark."

#### Intuition

This is [[a11-memoization|memoization]], the recursion with a memory. The table has no row and no column for "word finished". These cases are answered directly, without a look into the table. If a word is empty, the table has no entries at all, and the first line of the method already gives the answer.

#### Algorithm

1. Make a table with n rows and m columns. All entries are `null`.
2. `remember(i, j)`: answer the two "finished" cases. Then look into the table.
3. If nothing is there, work it out as in Approach 1, store it and return it.

#### Why it is correct

The result depends only on the ends of the two words, and they are given by i and j. So a stored number fits every later call with the same pair.

#### Dry run

"horse" and "ros", in the order in which the results are stored.

| Pair | Letters | replace / delete / insert | Stored |
|---|---|---|---|
| (3, 2) | s and s | equal | 1 |
| (2, 2) | r and s | 2 / 1 / 3 | 2 |
| (1, 1) | o and o | equal | 2 |
| (4, 2) | e and s | 0 / 1 / 1 | 1 |
| (4, 1) | e and o | 1 / 2 / 1 | 2 |
| (3, 1) | s and o | 1 / 2 / 1 | 2 |
| (2, 1) | r and o | 1 / 2 / 2 | 2 |
| (2, 0) | r and r | equal | 2 |
| (1, 0) | o and r | 2 / 2 / 2 | 3 |
| (1, 2) | o and s | 3 / 2 / 4 | 3 |
| (0, 2) | h and s | 4 / 3 / 5 | 4 |
| (0, 1) | h and o | 3 / 2 / 4 | 3 |
| (0, 0) | h and r | 2 / 3 / 3 | 3 |

That's 13 of the 15 places, with 34 calls instead of 77. It returns 3.

#### Java code

```java title="Approach 2: store the result for each pair of positions"
class Solution {
    private Integer[][] memo;                               // null = not known yet

    public int minDistance(String word1, String word2) {
        memo = new Integer[word1.length()][word2.length()];
        return remember(word1, word2, 0, 0);
    }

    /** The fewest operations from word1 without its first i letters to word2 without its first j. */
    private int remember(String word1, String word2, int i, int j) {
        if (i == word1.length()) return word2.length() - j;
        if (j == word2.length()) return word1.length() - i;
        if (memo[i][j] != null) return memo[i][j];
        int fewest;
        if (word1.charAt(i) == word2.charAt(j)) {
            fewest = remember(word1, word2, i + 1, j + 1);
        } else {
            int replace = remember(word1, word2, i + 1, j + 1);
            int delete = remember(word1, word2, i + 1, j);
            int insert = remember(word1, word2, i, j + 1);
            fewest = 1 + Math.min(replace, Math.min(delete, insert));
        }
        memo[i][j] = fewest;
        return fewest;
    }
}
```

#### Time complexity

**O(n · m).** Each pair is worked out at most once, with at most three calls. For 500 letters each and nothing in common, I counted 750,001 calls.

#### Space complexity

**O(n · m)** for at most 250,000 places, plus the call stack. In the same test, 501 calls were open at the same time. It can never be more than n + m.

#### The bridge to the next approach

> "Each pair needs pairs with a larger i or a larger j. So I can start at the ends of both words and fill a table backwards. Then I get rid of the recursion. And I'll have the whole table in a regular form, which I want for the list of operations."

### Approach 3: Fill the table from the end (recommended)

#### What I say out loud

> "left[i][j] is the number of operations still needed when i letters of word1 and j letters of word2 are finished. The last row is for a finished word1: I insert what is left of word2. The last column is for a finished word2: I delete what is left of word1. Then I fill the table from the bottom right to the top left. The answer is left[0][0], where nothing is finished yet."

#### Intuition

Every operation is a step to a neighbour. The letters below belong to the place (i, j):

```text
              j            j + 1
          +-----------+------------+
  i       |  (i, j)   |   insert   |     equal letters:
          +-----------+------------+       copy the diagonal
  i + 1   |  delete   |  replace   |     different letters:
          |           |  (or keep) |       1 + the smallest of the three
          +-----------+------------+
```

Here is the table for "horse" and "ros". The brackets show a cheapest way.

```text
                 r     o     s    end
          j      0     1     2     3
i = 0  h        [3]    3     4     5
i = 1  o         3    [2]    3     4
i = 2  r         2     2    [2]    3
i = 3  s         3     2    [1]    2
i = 4  e         3     2     1    [1]
i = 5  end       3     2     1    [0]
```

Read it from the top left, as you read the word. From 3 to 2: replace h by r. The next step is free, because o is o. From 2 to 1, straight down: delete r. Then s is s. From 1 to 0, straight down: delete e. The number in each place tells how much work is left, and it goes down by one with every operation.

#### Algorithm

1. Make a table with n + 1 rows and m + 1 columns.
2. Fill the last column with n − i, and the last row with m − j.
3. For i from n − 1 down to 0, for j from m − 1 down to 0: equal letters copy `left[i + 1][j + 1]`. Otherwise store 1 plus the smallest of the three neighbours.
4. Return `left[0][0]`.

#### Why it is correct

**Invariant:** a finished entry (i, j) is the smallest number of operations from the end of word1 that starts at i to the end of word2 that starts at j.

- The last row and column are right: with one word finished, each letter that is left needs one operation, and one operation can't handle two letters.
- Any other entry reads the row below, or the place on the right in the same row. Both are finished before, because the loops run backwards. The rule is the one from Approach 1. So the entry is right.

For empty words, one of the loops in step 3 doesn't run, and `left[0][0]` was already set in step 2.

**The 25-second version to say to the interviewer:**

> "Two positions say how much of each word is finished. If the next letters are equal, both positions move for free. If not, I pay one operation: replace moves both, delete moves the position in word1, insert moves the position in word2. If one word is finished, the rest of the other one is the cost. I fill the table from the end. The answer is in the first corner. And if you want the operations, I walk from that corner along the cheapest steps."

#### Dry run

"horse" and "ros", some entries in the order in which they are filled.

| Entry | Letters | replace / delete / insert | Result |
|---|---|---|---|
| last row | word1 finished | | `3 2 1 0` |
| last column | word2 finished | | `5 4 3 2 1 0` from top to bottom |
| (4, 2) | e and s | 0 / 1 / 1 | 1 |
| (3, 2) | s and s | equal | copy 1 |
| (2, 2) | r and s | 2 / 1 / 3 | 2, by deleting r |
| (2, 0) | r and r | equal | copy 2 |
| (1, 1) | o and o | equal | copy 2 |
| (0, 0) | h and r | 2 / 3 / 3 | 3, by replacing h |

It returns 3.

#### Java code

```java title="Approach 3: fill the table from the end (recommended)"
class Solution {
    public int minDistance(String word1, String word2) {
        int n = word1.length(), m = word2.length();
        int[][] left = new int[n + 1][m + 1];               // left[i][j]: operations still needed
        for (int i = 0; i <= n; i++) left[i][m] = n - i;    // delete the rest of word1
        for (int j = 0; j <= m; j++) left[n][j] = m - j;    // insert the rest of word2
        for (int i = n - 1; i >= 0; i--) {
            for (int j = m - 1; j >= 0; j--) {
                if (word1.charAt(i) == word2.charAt(j)) {
                    left[i][j] = left[i + 1][j + 1];
                } else {
                    int replace = left[i + 1][j + 1], delete = left[i + 1][j], insert = left[i][j + 1];
                    left[i][j] = 1 + Math.min(replace, Math.min(delete, insert));
                }
            }
        }
        return left[0][0];
    }
}
```

#### Time complexity

**O(n · m).** The two loops make at most 250,000 steps with a few comparisons each. That's far below the rough 10^8 simple steps per second.

#### Space complexity

**O(n · m)**: at most 501 · 501 = 251,001 `int` values, about 1 MB.

#### The bridge to the next approach

> "If only the number is wanted, most of the table is a waste. A row needs only the row below it. I can write each new row over the old one, if I save the one old value that I still need."

### Approach 4: Keep one row

#### What I say out loud

> "I use one array for the row. When I write the place j, the old value there is 'below', the place j + 1 is already new, and the diagonal is the old value of the place j + 1. That one is written over, so I keep it in a variable. And I take the shorter word for the array. I may swap the words, because the number is the same in both directions."

#### Intuition

The row for i = 2 of "horse" and "ros" is written over the row for i = 3, from right to left:

```text
                  r     o     s    end
old (i = 3)       3     2     1     2
place 3 done      3     2     1     3      n - i = 3 deletions
place 2 done      3     2     2     3      r and s: 1 + min(2, 1, 3)
place 1 done      3     2     2     3      r and o: 1 + min(1, 2, 2)
place 0 done      2     2     2     3      r and r: the old 2 from place 1
```

In the line for place 2, the diagonal is the old 2 of place 3. The array shows a 3 there. So the variable is needed. In the last line, the 2 is the saved old value of place 1.

Why may I swap the words? Play a list of operations backwards: each insert becomes a delete, each delete an insert, and each replacement is turned round. That gives a list of the same length from word2 to word1. So neither direction can be cheaper.

#### Algorithm

1. If word1 is shorter than word2, swap them.
2. Fill the array with m − j: the last row.
3. For i from n − 1 down to 0: save `left[m]` in `diagonal`, and set `left[m] = n - i`. Then for j from m − 1 down to 0: save `below = left[j]`, write the new value by the rule, and set `diagonal = below`.
4. Return `left[0]`.

#### Why it is correct

**Invariant:** before the step for j in the round for i, the places from j + 1 on contain row i, the places up to j contain row i + 1, and `diagonal` is the entry (i + 1, j + 1).

So the step reads the same three numbers as the big table, and writes the entry (i, j). The saved `below` was the entry (i + 1, j), which is the diagonal for the next step on the left. After the round for i = 0, `left[0]` is the entry (0, 0).

#### Dry run

"horse" and "ros". Each line is a finished row.

| i | Letter | `left[0..3]` | What happened |
|---|---|---|---|
| 5 | end | `3 2 1 0` | only inserts |
| 4 | e | `3 2 1 1` | e has no partner |
| 3 | s | `3 2 1 2` | place 2 copies the diagonal 1 |
| 2 | r | `2 2 2 3` | place 0 copies the diagonal 2 |
| 1 | o | `3 2 3 4` | place 1 copies the diagonal 2 |
| 0 | h | `3 3 4 5` | place 0: 1 + 2, a replacement |

It returns `left[0]` = 3.

#### Java code

```java title="Approach 4: keep one row"
class Solution {
    public int minDistance(String word1, String word2) {
        if (word1.length() < word2.length()) return minDistance(word2, word1);  // same number backwards
        int n = word1.length(), m = word2.length();
        int[] left = new int[m + 1];
        for (int j = 0; j <= m; j++) left[j] = m - j;       // the row for i = n
        for (int i = n - 1; i >= 0; i--) {
            int diagonal = left[m];                         // the old value one place to the right
            left[m] = n - i;
            for (int j = m - 1; j >= 0; j--) {
                int below = left[j];                        // save it before it is written over
                if (word1.charAt(i) == word2.charAt(j)) {
                    left[j] = diagonal;
                } else {
                    left[j] = 1 + Math.min(diagonal, Math.min(below, left[j + 1]));
                }
                diagonal = below;
            }
        }
        return left[0];
    }
}
```

#### Time complexity

**O(n · m)**, the same steps as in Approach 3.

#### Space complexity

**O(min(n, m))**: one array with at most 501 values, about 2 KB.

#### The bridge to the next approach

> "Now I have the number with very little memory. But a user of a text editor doesn't want a number. They want to see the changes. For that I go back to the full table and follow the way from the first corner."

### Alternative: List the operations

#### What I say out loud

> "I fill the table of Approach 3. Then I start at (0, 0). Equal letters: go on. Otherwise I look for a neighbour that explains the current number, which is one more than the neighbour's. That's the operation to do. I also change a copy of the word, so the list shows every version of it."

#### Intuition

The table is like a map with the distance to the goal in each place. On every step I go to a place that is closer. While I walk, the word always has this form:

```text
   first j letters of word2   |   word1 from letter i on
   (finished)                 |   (untouched)
```

So the next operation always happens at the index j of the current word. That makes the code short: replace the letter at j, delete the letter at j, or insert a letter at j.

#### Algorithm

1. Fill the table `left` as in Approach 3.
2. Start with i = 0, j = 0 and a copy of word1. Repeat until both words are finished:
   - equal letters: raise i and j;
   - if `left[i][j]` is 1 + `left[i + 1][j + 1]`: replace, raise both;
   - otherwise, if it is 1 + `left[i + 1][j]`: delete, raise i;
   - otherwise insert, raise j.
3. The number of listed operations is the answer.

#### Why it is correct

An entry for two different letters was made from its smallest neighbour plus one. So at least one of the three tests is true. If the first two are not, it must be the insert. At the end of a word, only one operation is possible, and the checks for i and j make sure that no letter behind the end is read. Each operation lowers the number of the current place by one, and equal letters keep it. The walk ends at the place with 0. So the list has exactly `left[0][0]` entries, and it is a shortest one.

#### Dry run

"horse" and "ros".

| (i, j) | Letters | Number here | Decision | Word |
|---|---|---|---|---|
| (0, 0) | h and r | 3 | 1 + `left[1][1]` = 3: replace | rorse |
| (1, 1) | o and o | 2 | equal | rorse |
| (2, 2) | r and s | 2 | replace would be 3, 1 + `left[3][2]` = 2: delete | rose |
| (3, 2) | s and s | 1 | equal | rose |
| (4, 3) | e and end | 1 | only delete is possible | ros |
| (5, 3) | both finished | 0 | stop | ros |

The list is `replace h with r: rorse`, `delete r: rose`, `delete e: ros`. For "intention" and "execution", the program lists five replacements: entention, extention, exeention, execntion, execution. LeetCode shows another list with five operations. Both are shortest.

#### Java code

```java title="Alternative: list the operations"
import java.util.ArrayList;
import java.util.List;

class Solution {
    public int minDistance(String word1, String word2) {
        return operations(word1, word2).size();             // print this list to see every step
    }

    /** A shortest list of operations. Each entry ends with the word after that operation. */
    static List<String> operations(String word1, String word2) {
        int n = word1.length(), m = word2.length();
        int[][] left = new int[n + 1][m + 1];               // left[i][j]: operations still needed
        for (int i = 0; i <= n; i++) left[i][m] = n - i;    // delete the rest of word1
        for (int j = 0; j <= m; j++) left[n][j] = m - j;    // insert the rest of word2
        for (int i = n - 1; i >= 0; i--) {
            for (int j = m - 1; j >= 0; j--) {
                if (word1.charAt(i) == word2.charAt(j)) {
                    left[i][j] = left[i + 1][j + 1];
                } else {
                    int replace = left[i + 1][j + 1], delete = left[i + 1][j], insert = left[i][j + 1];
                    left[i][j] = 1 + Math.min(replace, Math.min(delete, insert));
                }
            }
        }

        List<String> steps = new ArrayList<>();
        StringBuilder word = new StringBuilder(word1);
        int i = 0, j = 0;                                   // word = first j of word2 + word1 from i on
        while (i < n || j < m) {
            if (i < n && j < m && word1.charAt(i) == word2.charAt(j)) {
                i++;                                        // keep this letter
                j++;
                continue;
            }
            int now = left[i][j];
            if (i < n && j < m && now == 1 + left[i + 1][j + 1]) {
                word.setCharAt(j, word2.charAt(j));
                steps.add("replace " + word1.charAt(i) + " with " + word2.charAt(j) + ": " + word);
                i++;
                j++;
            } else if (i < n && now == 1 + left[i + 1][j]) {
                word.deleteCharAt(j);
                steps.add("delete " + word1.charAt(i) + ": " + word);
                i++;
            } else {
                word.insert(j, word2.charAt(j));
                steps.add("insert " + word2.charAt(j) + ": " + word);
                j++;
            }
        }
        return steps;
    }
}
```

#### Time complexity

**O(n · m)** for the table. The walk makes at most n + m steps. In this version each listed step also copies the word, up to n + m letters, so the list costs at most O((n + m) · d) for d operations. Without the copies, it would be O(n + m).

#### Space complexity

**O(n · m)** for the table. The list with all versions of the word has O((n + m) · d) letters. It is output, but it is stored completely.

## 5. Comparison table

n and m = the lengths of the words, d = the answer. No approach depends on chance.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Try all three operations | exponential | O(3^(n + m)) | O(n + m) call stack |
| 2. Store each pair | O(n · m) | O(n · m) | O(n · m), and calls up to n + m deep |
| 3. Table from the end | O(n · m) | O(n · m) | O(n · m), 1 MB |
| 4. One row | O(n · m) | O(n · m) | O(min(n, m)), 2 KB |
| Alternative: list the operations | O(n · m + (n + m) · d) | O(n · m + (n + m) · d) | O(n · m), plus the list |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Three operations | Says exactly what an operation does | Only for very short words | To explain the rule |
| 2. Store each pair | Empty words need no extra care | Recursion | If the recursion is already on the board |
| 3. Table from the end | Short, easy to check, contains the operations | 1 MB | The answer here |
| 4. One row | 2 KB | One value to save, operations are lost | If memory is asked for |
| Alternative: list | Shows the changes | More code | Text editors, checking your own table |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 3. With 500 letters, the table has 1 MB. That's a small price for code that is easy to check, and that can tell the operations.

**Is it optimal?** In the worst case, no method is known that is faster than n · m by a real power. In memory, Approach 4 is better.

**When another one is better in practice:** Approach 4 for long words when only the number counts. For very similar long words, it's enough to compute the entries near the diagonal. [[cses-edit-distance|The CSES version]] has the code for that.

**Where to stop:** when the table works for empty words. Offer the single row, and offer the list of operations. Let the interviewer choose.

## 7. Interview script: code it and test it

### What I say while coding

> "`left[i][j]` is the work that is still to do. So the answer is at (0, 0), and the 0 is at the end of both words."

> "n + 1 rows and m + 1 columns. The additional ones mean 'this word is finished'."

> "The last column is n − i, that's deleting. The last row is m − j, that's inserting."

> "Both loops run backwards, because I read the row below and the place on the right."

> "The letters are `word1.charAt(i)` and `word2.charAt(j)`, without a minus one. That's a nice side effect of counting finished letters."

> "Equal letters copy the diagonal. Otherwise I name the three neighbours: replace, delete, insert. The names make mistakes visible."

### Testing out loud

**A normal case, "horse" and "ros":** the first row is `3 3 4 5`. It returns 3. Correct.

**Both words are empty:** the table has one entry, n − i = 0. The loops don't run. It returns 0. Correct.

**One word is empty:** for "" and "abc", the only row is `3 2 1 0`. It returns 3. For "a" and "", the column is 1, 0. It returns 1. Correct.

**Equal words, "same" and "same":** the diagonal is 0 from the end to the start. It returns 0. Correct.

**One different letter, "a" and "b":** the last row is `1 0`, and the last column is 1, 0. The entry (0, 0) is 1 plus the smallest of 0, 1 and 1. It returns 1. Correct.

**One letter more, "abc" and "abcd":** the entry (3, 3) is 1, for inserting d. The diagonal copies it three times. It returns 1. Correct.

**The largest input:** 500 times a and 500 times b. It returns 500, all replacements. Correct.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 3 min | Empty words, three operations, the number or the list |
| By hand | 4 min | "horse" to "ros" with the bar |
| The rule | 7 min | Which position moves for which operation |
| State and table | 7 min | Last row, last column, direction of the loops |
| Code | 6 min | Three named neighbours |
| Test | 5 min | Empty words first |
| Challenges and follow-ups | 11 min | Listing the operations, one row, both directions |
| Reserve | 2 min | |

**Where the time should go:** into the small table "which position moves". Most wrong solutions mix up insert and delete there.

**If you get stuck:**

1. Do one example by hand with a bar between finished and open letters. The two positions are your state.
2. If you are not sure about insert, ask: "After it, is the old letter of word1 finished?" It isn't, so i stays.
3. If the result is too small, check the last row and the last column with an empty word.
4. If you prefer the beginnings of the words, use them. The numbers in the corners are the same, only the table is turned round.

## 9. Interviewer challenges

### About the operations

#### Why does an insert move the position in word2 and not in word1?

**What they are testing:** the most common source of confusion in this problem.

**How to reason:** after the operation, which letters are finished?

**What I say:** "I insert the letter that word2 needs at this place. So this letter of word2 is done, and j moves. The letter of word1 is not finished. It's still waiting behind the inserted letter, so i stays. A delete is the mirror image: a letter of word1 is gone, and word2 still waits for the same letter."

**Nuance:** if someone mixes up the two names, the returned number is still right, because both cost 1. The mistake shows up in the list of operations, or when the two have different prices.

#### Is the distance from word1 to word2 always the same as from word2 to word1?

**What they are testing:** whether you can argue with the operations, not only with the formula.

**How to reason:** can every single step be undone by a single step?

**What I say:** "Yes. An insert is undone by a delete, a delete by an insert, a replacement by a replacement. So a list from word1 to word2, read backwards, is a list from word2 to word1 with the same length. For 'ros' to 'horse' my program gives: replace r with h, insert r, insert e. Three again."

**Nuance:** this needs equal prices for insert and delete. If inserting cost 2 and deleting cost 1, the two directions would differ. Then the swap in the version with one row would be wrong.

#### How do you know that the listed operations are a shortest list?

**What they are testing:** the connection between the numbers and the walk.

**How to reason:** what happens to the number in the current place with each step?

**What I say:** "The number says how many operations are still needed. Each operation I choose goes to a place with a number that is one smaller. Equal letters keep the number. I start at the answer and end at 0. So I use exactly as many operations as the answer says."

**Nuance:** I test this by replaying the list: each entry must be one legal operation on the word before it, and the last word must be word2. That's a stronger test than comparing with a list from a book, because several lists can be right.

### About the method

#### Could you see this as a search in a graph?

**What they are testing:** whether you can connect two topics.

**How to reason:** what are the nodes, what are the edges, and what do they cost?

**What I say:** "Yes. The places (i, j) are nodes. Equal letters give a diagonal edge with the cost 0, the operations are edges with the cost 1. The answer is the cheapest way from (0, 0) to (n, m). All edges go right, down or diagonally, so there is no cycle, and filling the table in order is enough. I don't need a queue."

**Nuance:** a search over the *words themselves*, as in [[nc-word-ladder|Word Ladder]], would be right as well, but hopeless. From one word with 500 letters, there are already about 25,000 neighbours.

## 10. Follow-up questions the interviewer might ask

**"Only insert and delete are allowed."**
Remove the replacement from the minimum. Now the best plan keeps a longest common subsequence, and the answer is n + m minus twice its length. See [[nc-longest-common-subsequence|Longest Common Subsequence]]. O(n · m) time, O(min(n, m)) space.

**"Are the words at most one operation apart? Don't use a table."**
Go through both words with two pointers to the first difference. With equal lengths, the rest behind it must be equal. If one word is one letter longer, skip that letter and compare the rest. If the lengths differ by more than one, the answer is no. O(n + m) time, O(1) space.

**"Replacing depends on the letters: a typo with a neighbouring key is cheaper."**
Use a price `cost(x, y)` for a pair of letters, with `cost(x, x)` = 0, and take the minimum of all three cases for every pair, also for equal letters. The table and its order don't change. O(n · m) time.

**"How many different shortest lists are there?"**
Add a second table with counts. Each place adds up the counts of all neighbours that explain its number. The end has the count 1. This counts ways through the table. Fix the order of operations first, or the same result is counted more than once. O(n · m) time and space, and the counts can get very large.

**"word2 is a pattern that may appear anywhere in the long text word1."**
Letters of word1 before and behind the place of the match should be free. So with my table of ends, set the last column to 0, and take the smallest number in column 0 as the answer. O(n · m) time, O(m) space with one row.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Moving both positions for an insert.** The letter of word1 would be skipped without paying for it.
- **Forgetting the replacement.** Without it, "a" and "b" give 2 instead of 1, and "horse" and "ros" give 4 (verified with the version with one row).
- **Counting a swap as one operation.** "or" and "ro" need 2.
- **Looking for *the* right list.** There are often several shortest lists. Compare the length, and replay the steps.

### Implementation mistakes

> [!MISTAKE] The last row or the last column is not filled
> If the last column stays 0, "a" and "" give 0 instead of 1, and "horse" and "ros" give 2 instead of 3 (verified). If the last row stays 0, "" and "abc" give 0 instead of 3, but "horse" and "ros" still give 3 (verified). So test both empty cases.

- **Reading a letter before checking for the end.** The recursion then stops with an `ArrayIndexOutOfBoundsException` or a similar error, for "" and "abc" at once (verified for the version with stored results).
- **One row without the saved diagonal.** If `diagonal` gets the new value `left[j]`, "abc" and "abcd" give 3 instead of 1 (verified).
- **Writing `left[m]` before saving it.** Then the first diagonal of each row is wrong, and "a" and "a" give 1 instead of 0 (verified).
- **Loops in the wrong direction.** With the ends of the words, both loops must run backwards. Forwards, they read places that are still 0.

## 12. Pattern recognition

**The pattern:** dynamic programming over two positions, with three possible steps. The lesson [[a11-2d-dp|2D Dynamic Programming]] derives the same rule for the beginnings of the words.

**Signals in the problem statement:**

- Turn one text into another with the fewest small changes.
- Every change finishes a letter of one text, or of both.
- Both lengths are in the hundreds or thousands.

**Related problems in this list:**

- [[cses-edit-distance|Edit Distance (CSES)]]: long words, the memory in bytes, and a band around the diagonal.
- [[nc-longest-common-subsequence|Longest Common Subsequence]]: what can stay, instead of what must change.
- [[nc-regular-expression-matching|Regular Expression Matching]]: a text and a pattern, with special letters.
- [[nc-distinct-subsequences|Distinct Subsequences]]: only deletions, and all ways are counted.
- [[nc-minimum-path-sum|Minimum Path Sum]]: the cheapest way through a grid, where the prices are given.

**Takeaway:** give each operation a direction in the table. Then the number comes from filling it, and the list of operations comes from walking through it.

## 13. 60-second revision card

**Key insight:** equal letters are free and move both positions. Replace moves both, delete moves i, insert moves j, and each costs 1.

**Invariant:** `left[i][j]` is the number of operations from the end of word1 that starts at i to the end of word2 that starts at j.

**Complexity:** O(n · m) time, at most 250,000 steps. O(n · m) space, 1 MB, or O(min(n, m)) with one row.

**Code skeleton:**

```java title="Edit distance from the end" fragment="public int minDistance(String word1, String word2)"
int n = word1.length(), m = word2.length();
int[][] left = new int[n + 1][m + 1];
for (int i = n; i >= 0; i--) {
    for (int j = m; j >= 0; j--) {
        if (i == n) left[i][j] = m - j;
        else if (j == m) left[i][j] = n - i;
        else if (word1.charAt(i) == word2.charAt(j)) left[i][j] = left[i + 1][j + 1];
        else left[i][j] = 1 + Math.min(left[i + 1][j + 1], Math.min(left[i + 1][j], left[i][j + 1]));
    }
}
return left[0][0];
```

**Main traps:**

- Empty words are legal. The last row and the last column answer them.
- Both loops run backwards.
- Insert doesn't move the position in word1.
- The answer is at (0, 0).

**What to say in one breath:** "Two positions, how much of each word is finished. Equal letters: both move for free. Otherwise one operation plus the cheapest of three: replace moves both, delete moves the first, insert moves the second. A finished word leaves the length of the other one. I fill the table from the end, and walk from the start to read off the operations."
