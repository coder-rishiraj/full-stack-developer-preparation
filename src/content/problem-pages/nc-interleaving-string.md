---
problemId: nc-interleaving-string
title: Interleaving String
source: neetcode
sourceUrl: https://leetcode.com/problems/interleaving-string/
difficulty: medium
patterns: [2d-dp, dp, memoization, space-optimization]
relatedLessons: [a11-2d-dp, a11-lcs, a11-memoization, a11-grid-dp, a1-recursion]
companies: []
timeToSolve: 30
---

## 1. Problem restatement

You get three strings `s1`, `s2` and `s3`. Mix the letters of `s1` and `s2` into one string. The letters of `s1` must keep their order, and so must the letters of `s2`. Every letter is used exactly once. Return `true` if `s3` can be the result, otherwise `false`.

The statement describes this with pieces: cut both strings into pieces, and take a piece from one, then a piece from the other, and so on.

**Example 1** (a LeetCode example)

- Input: `s1 = "aabcc"`, `s2 = "dbbca"`, `s3 = "aadbbcbcac"`
- Output: `true`
- Why: `aa` from `s1`, `dbbc` from `s2`, `bc` from `s1`, `a` from `s2`, `c` from `s1`.

**Example 2** (a LeetCode example)

- Input: `s1 = "aabcc"`, `s2 = "dbbca"`, `s3 = "aadbbbaccc"`
- Output: `false`
- Why: `s3` contains exactly the letters of `s1` and `s2`. But no way of taking them keeps both orders.

**What the problem statement guarantees**

- `s1` and `s2` have 0 to 100 letters each, and `s3` has 0 to 200.
- All letters are lowercase English letters.
- Follow-up in the statement: can you do it with only O(length of `s2`) additional memory?

## 2. Practice first: try it before reading on

If you have not solved this yet, stop here and try. The first idea that comes to mind looks right and passes many tests. Finding out why it fails is half of the problem.

**How to practise**

1. Set a timer for 30 minutes and talk out loud.
2. Decide by hand whether `aba` and `aab` can be mixed to `abaaba`. Read `s3` from the left and note where each letter comes from.
3. Was there a moment when both strings offered the right letter? What did you do then?
4. Write a solution that is right for short strings. Think about how long it takes for 100 letters `a` in both strings.
5. Make it fast. At the end, think about the memory.

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> Suppose you have already built the beginning of `s3`. You used i letters of `s1` and j letters of `s2`. How many letters of `s3` are done? Does it matter in which order you took them?

> [!HINT] Hint 2: the kind of tool you need
> There are only 101 · 101 different pairs (i, j), but a huge number of ways to get to them. Answer the question for each pair once, and store the answer.

> [!HINT] Hint 3: almost the whole plan
> First compare the lengths. Then make a table: entry (i, j) is true if the first i letters of `s1` and the first j letters of `s2` can form the first i + j letters of `s3`. The last of these letters came from `s1`, so look at entry (i − 1, j), or from `s2`, so look at entry (i, j − 1). In both cases the letter must be the right one. Entry (0, 0) is true.

**Check yourself before revealing the walkthrough**

- [ ] `a`, `ab`, `aba` gives `true`
- [ ] `aba`, `aab`, `abaaba` gives `true`
- [ ] Three empty strings give `true`
- [ ] `a`, `b`, `abc` gives `false`, and nothing crashes
- [ ] I can say why two numbers are enough to describe where I am

## 3. Interview script: understand the problem (≈4 min)

**Me:** I mix two strings and keep the order inside each of them. The statement also says that the numbers of pieces may differ by at most 1. Do I have to check this?

**Interviewer:** What do you think?

**Me:** I take any mix that keeps both orders. I put neighbouring letters from the same string together into one piece. Then the pieces alternate: one from `s1`, one from `s2`, and so on. If two kinds of pieces alternate, their numbers differ by at most 1. So the condition is always true. I only have to keep the two orders.

**Interviewer:** Right.

**Me:** Then my first idea is to read `s3` from the left with one finger on `s1` and one on `s2`. If the next letter fits only one of them, I have no choice. If it fits both, I have to decide. Let me try the rule "then take it from `s1`" with a tiny example.

```text
s1 = "a"      s2 = "ab"      s3 = "aba"

take a from s1    now b is needed    s1 is used up, s2 offers a      stuck
take a from s2    now b is needed    s2 offers b, then s1 offers a   done
```

**Me:** So the rule fails, although the answer is `true`. The opposite rule fails if I swap `s1` and `s2`. And I can break both rules at once: `aba`, `aab` and `abaaba`. The first letter must come from `s1`, and later, with `a` on both sides, it must come from `s2`.

**Interviewer:** So what does that tell you?

**Me:** One finger position is not enough to decide. If both letters fit, I have to keep both possibilities.

**Interviewer:** How long are the strings?

**Me:** You said up to 100 letters, and they may be empty. If all three are empty, the answer is `true`: nothing mixed with nothing is nothing.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| `s1` and `s2` have at most 100 letters | There are at most 101 · 101 = 10,201 pairs of finger positions. That is very little. |
| `s1` and `s2` can be empty | Position 0 needs its own row and column in a table. |
| `s3` has at most 200 letters, and any length is allowed | The length may not fit. I compare lengths first. |
| Lowercase letters only | Comparing `char` values is enough. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| The rule about the number of pieces is always fulfilled | I can forget the pieces and take letter by letter. |
| Every letter is used exactly once | The lengths must add up: `s1` + `s2` = `s3`. |
| Three empty strings give `true` | The empty beginning is my base case. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| Only yes or no is wanted, not the mix itself | This allows the version with little memory. |
| The strings are never `null` | The statement speaks of strings with length 0 or more. |

### Edge cases I will keep in mind

- All three strings are empty: `true`.
- One string is empty: `""`, `"abc"` with `"abc"` is `true`, with `"acb"` it is `false`.
- The lengths do not fit: `"a"`, `"b"`, `"abc"`.
- The letters fit, but the order does not: Example 2.
- Both strings offer the right letter: `"aba"`, `"aab"`, `"abaaba"`.
- The largest input with many equal letters: 100 and 100 letters.

## 4. Think out loud: from first idea to best solution

> "If both strings offer the right letter, I try both. That's a recursion, and it's correct. But it can double at every letter. Then I look at what a call needs to know: how many letters of s1 are used, and how many of s2. That's all, because the position in s3 is the sum of the two. So there are at most 10,201 questions. I store the answers, then turn it into a table, and at the end one row of the table is enough."

### Approach 1: Try both strings (too slow)

#### What I say out loud

> "`weave(i, j)` answers: I've used i letters of s1 and j letters of s2, can the rest work out? The next letter of s3 is at position i + j. If s1 offers it, I go on with i + 1. If that fails, and s2 offers it too, I go on with j + 1. If s3 is finished, the answer is yes."

#### Intuition

The recursion does what I did by hand, but it can go back. Here are all calls for `s1 = "aba"`, `s2 = "aab"`, `s3 = "abaaba"`. A label is (letters used of `s1`, letters used of `s2`). An arrow says where the letter came from.

```mermaid title="All calls for aba, aab and abaaba"
flowchart TD
    A["(0, 0)"] -->|a from s1| B["(1, 0)"]
    B -->|b from s1| C["(2, 0)"]
    C -->|a from s1| D["(3, 0)"]
    D -->|a from s2| E["(3, 1): stuck, b is needed"]
    C -->|a from s2| F["(2, 1)"]
    F -->|a from s1| G["(3, 1): stuck, again"]
    F -->|a from s2| H["(2, 2)"]
    H -->|b from s2| I["(2, 3)"]
    I -->|a from s1| J["(3, 3): done"]
```

Notice the box (2, 0). Here both strings offer an `a`. The first try, from `s1`, ends at a dead end. The second try finds the answer. Notice also that (3, 1) comes up twice, on two different routes.

#### Algorithm

1. If the lengths of `s1` and `s2` do not add up to the length of `s3`, return `false`.
2. `weave(i, j)`: if i + j is the length of `s3`, return `true`.
3. Let c be the letter of `s3` at position i + j.
4. If the letter of `s1` at i is c, and `weave(i + 1, j)` is true, return `true`.
5. If the letter of `s2` at j is c, return `weave(i, j + 1)`. Otherwise return `false`.
6. The answer is `weave(0, 0)`.

#### Why it is correct

- **A `true` is right:** every step takes the next unused letter of one string, and it is the next letter of `s3`. So both orders are kept. At the end i + j is the total length, so all letters are used.
- **Nothing is missing:** the next letter of `s3` must come from `s1` or from `s2`. Both cases are tried if the letter fits.
- **The length check is needed.** Without it, reaching the end of `s3` would not mean that `s1` and `s2` are used up.
- **It ends**, because i + j grows with each call.

#### Dry run

`s1 = "aba"`, `s2 = "aab"`, `s3 = "abaaba"`. One row per call, in the order of the calls.

| Call | Needed letter | `s1` offers | `s2` offers | Decision |
|---|---|---|---|---|
| (0, 0) | a | a | a | both fit, try `s1` first |
| (1, 0) | b | b | a | only `s1` fits |
| (2, 0) | a | a | a | both fit, try `s1` first |
| (3, 0) | a | nothing | a | only `s2` fits |
| (3, 1) | b | nothing | a | dead end, back to (2, 0) |
| (2, 1) | a | a | a | second choice of (2, 0); both fit, `s1` first |
| (3, 1) | b | nothing | a | dead end again, back to (2, 1) |
| (2, 2) | b | a | b | second choice of (2, 1); only `s2` fits |
| (2, 3) | a | a | nothing | only `s1` fits |
| (3, 3) | none | | | `s3` is finished: `true` |

These are 10 calls. The method returns `true`.

#### Java code

```java title="Approach 1: try both strings (only for small inputs)"
class Solution {
    public boolean isInterleave(String s1, String s2, String s3) {
        if (s1.length() + s2.length() != s3.length()) return false;
        return weave(0, 0, s1, s2, s3);
    }

    /** Can s1 from i on and s2 from j on be mixed to s3 from i + j on? */
    private static boolean weave(int i, int j, String s1, String s2, String s3) {
        if (i + j == s3.length()) return true;              // all letters are placed
        char c = s3.charAt(i + j);
        if (i < s1.length() && s1.charAt(i) == c && weave(i + 1, j, s1, s2, s3)) return true;
        return j < s2.length() && s2.charAt(j) == c && weave(i, j + 1, s1, s2, s3);
    }
}
```

#### Time complexity

**Exponential.** With m and n for the lengths of `s1` and `s2`, there can be as many calls as there are routes to the pairs (i, j).

The bad inputs have many equal letters and the problem at the end. I counted the calls for `s1` = `s2` = some letters `a` followed by `bc`, and `s3` = all the `a`s followed by `bccb`. The answer is `false`. For 10 letters in each string there are 100,099 calls, for 12 letters 1,444,455, and for 14 letters 21,217,223. Two letters more cost about 15 times as much. For 100 letters, the 98 letters `a` on each side alone can be mixed in about 5.7 · 10^57 orders. No computer finishes that.

#### Space complexity

**O(m + n)** for the call stack. Each call places one letter, so at most 201 calls are open at the same time.

#### The bridge to the next approach

> "The dead end (3, 1) was visited twice. The second time I already knew that it doesn't work. How I came there made no difference: the unused letters are the same. With more equal letters, whole big trees are repeated like this. There are only (m + 1) · (n + 1) different pairs. So I write down which pairs are dead ends."

### Approach 2: Remember the dead ends

#### What I say out loud

> "I add a table `dead`. When both possibilities at (i, j) have failed, I mark the pair. If I come there again, I stop at once. I don't have to store successes, because the first success ends the whole search."

#### Intuition

This is **[[a11-memoization|memoization]]**: a recursion that remembers results. The pair (i, j) is the **state**, which means everything I must know to answer the rest. If this is new to you, [[cses-dice-combinations|Dice Combinations]] starts from the beginning.

Why is the position in `s3` not part of the state? Because it is always i + j. A third number that can be computed from the other two gives no new states. It would only make the table larger.

#### Algorithm

1. Compare the lengths as before.
2. Make a table `dead` with m + 1 rows and n + 1 columns, all `false`.
3. `search(i, j)`: return `true` at the end of `s3`, and `false` if `dead[i][j]` is set.
4. Try both strings as before. If both fail, set `dead[i][j]` and return `false`.

#### Why it is correct

The result of `search(i, j)` depends only on the unused letters: `s1` from i, `s2` from j, and `s3` from i + j. These are the same for every visit. So if the first visit failed, every later visit would fail too. A pair is marked only after both possibilities have been tried completely.

#### Dry run

The input from Approach 1 has a short search. To see the effect, I take one where the answer is `false`: `s1 = "aab"`, `s2 = "aac"`, `s3 = "aaaabb"`. Approach 1 needs 25 calls for it.

| Moment | What happens | Effect |
|---|---|---|
| down (0, 0) → (1, 0) → (2, 0) → (2, 1) → (2, 2) → (3, 2) | four times `a`, then a `b` from `s1` | at (3, 2) another `b` is needed, only `c` is left |
| back from (3, 2) to (2, 0) | no other letter fits on the way | mark (3, 2), (2, 2), (2, 1), (2, 0) |
| (1, 0), second choice: (1, 1) | `s1` leads to (2, 1) | **stop at the mark** |
| (1, 1), second choice: (1, 2) | `s1` leads to (2, 2) | **stop at the mark** |
| back to (0, 0) | nothing else fits | mark (1, 2), (1, 1), (1, 0) |
| (0, 0), second choice: (0, 1) | `s1` leads to (1, 1) | **stop at the mark** |
| (0, 1), second choice: (0, 2) | `s1` leads to (1, 2) | **stop at the mark** |
| back to the start | nothing is left to try | mark (0, 2), (0, 1), (0, 0), return `false` |

There are 14 calls instead of 25: ten pairs are worked out, and four calls stop at a mark.

#### Java code

```java title="Approach 2: remember the dead ends"
class Solution {
    public boolean isInterleave(String s1, String s2, String s3) {
        if (s1.length() + s2.length() != s3.length()) return false;
        boolean[][] dead = new boolean[s1.length() + 1][s2.length() + 1];
        return search(0, 0, s1, s2, s3, dead);
    }

    /** Like the plain recursion, but a pair (i, j) that failed once is never tried again. */
    private static boolean search(int i, int j, String s1, String s2, String s3, boolean[][] dead) {
        if (i + j == s3.length()) return true;
        if (dead[i][j]) return false;                       // was tried before, without success
        char c = s3.charAt(i + j);
        if (i < s1.length() && s1.charAt(i) == c && search(i + 1, j, s1, s2, s3, dead)) return true;
        if (j < s2.length() && s2.charAt(j) == c && search(i, j + 1, s1, s2, s3, dead)) return true;
        dead[i][j] = true;
        return false;
    }
}
```

#### Time complexity

**O(m · n).** Each pair is worked out at most once and makes at most two calls. For the bad input from above with 14 letters I counted 317 calls instead of 21,217,223. With 100 letters in each string it is 19,409 calls.

#### Space complexity

**O(m · n)** for the table, at most 101 · 101 = 10,201 entries. The call stack is at most 201 calls deep.

#### The bridge to the next approach

> "This is fast enough. But I can get rid of the recursion. A pair (i, j) is connected only with pairs that have one letter less or one letter more. So if I go through the pairs in a fixed order, everything I need is there already. And a table can be drawn on the whiteboard."

### Approach 3: Fill a table of beginnings

#### What I say out loud

> "Now I look from the other side, at beginnings. `can[i][j]` is true if the first i letters of s1 and the first j letters of s2 can be mixed to the first i + j letters of s3. The last of these letters came from s1 or from s2. If it came from s1, then `can[i - 1][j]` must be true and the letter must match. The same for s2 with `can[i][j - 1]`."

#### Intuition

A table over two beginnings is the standard tool for two strings. [[cses-longest-common-subsequence|Longest Common Subsequence]] introduces it step by step. The special thing here is the third string. It needs no dimension of its own, because the cell (i, j) always belongs to the letter i + j of `s3`.

You can see the table as a grid of streets. A step down uses a letter of `s1`. A step to the right uses a letter of `s2`. You may only take a step if its letter is the next letter of `s3`. The question is whether you can walk from the top left corner to the bottom right corner. Here is Example 1, with `T` for reachable.

```text
s3 = a a d b b c b c a c

               s2:   d   b   b   c   a
          j =    0   1   2   3   4   5
  s1  i = 0     [T]  .   .   .   .   .
   a      1     [T]  .   .   .   .   .
   a      2     [T] [T] [T] [T] [T]  .
   b      3      .   T   T   .  [T]  .
   c      4      .   .   T   T  [T] [T]
   c      5      .   .   .   T   .  [T]
```

Notice the path in brackets: two steps down (`aa`), four to the right (`dbbc`), two down (`bc`), one to the right (`a`), one down (`c`). These are the pieces from the explanation of Example 1. The other `T` cells are reachable too, but here they lead to nothing.

This is the same picture as in [[cses-grid-paths-i|Grid Paths I]]. There, some cells are blocked. Here, some *steps* are blocked.

#### Algorithm

1. If m + n is not the length of `s3`, return `false`.
2. Make a table `can` with m + 1 rows and n + 1 columns. Set `can[0][0] = true`.
3. Go through the rows from top to bottom, and through each row from left to right. For each cell except (0, 0):
   - c is the letter of `s3` at index i + j − 1;
   - `fromS1`: i > 0, `can[i - 1][j]` is true, and the letter i − 1 of `s1` is c;
   - `fromS2`: j > 0, `can[i][j - 1]` is true, and the letter j − 1 of `s2` is c;
   - the cell is `fromS1 || fromS2`.
4. Return `can[m][n]`.

#### Why it is correct

**Invariant:** when a cell is filled, it says correctly whether the two beginnings can be mixed to the beginning of `s3` with i + j letters.

- `can[0][0]` is true: two empty beginnings give the empty beginning.
- If i + j > 0, a mix has a last letter. It is the last letter of the beginning of `s1`, or that of the beginning of `s2`, since the orders are kept. If I take it away, I have a mix for a smaller pair. So if a mix exists, one of the two conditions is true.
- The other way round: if one condition is true, I put the letter at the end of the smaller mix and get a mix for (i, j).
- The cells above and to the left are filled earlier. So the values I read are final.

#### Dry run

`s1 = "aba"`, `s2 = "aab"`, `s3 = "abaaba"` again.

```text
              s2:  a  a  b
         j =    0  1  2  3
 s1  i = 0      T  T  .  .
  a      1      T  .  .  .
  b      2      T  T  T  T
  a      3      T  T  .  T
```

| Cell | Letter c | From above (`s1`) | From the left (`s2`) | Result |
|---|---|---|---|---|
| (0, 1) | a | | (0, 0) is T, a fits | T |
| (0, 2) | b | | (0, 1) is T, but a ≠ b | . |
| (1, 0) | a | (0, 0) is T, a fits | | T |
| (1, 1) | b | (0, 1) is T, but a ≠ b | (1, 0) is T, but a ≠ b | . |
| (2, 0) | b | (1, 0) is T, b fits | | T |
| (2, 1) | a | (1, 1) is false | (2, 0) is T, a fits | T |
| (2, 2) | a | (1, 2) is false | (2, 1) is T, a fits | T |
| (2, 3) | b | (1, 3) is false | (2, 2) is T, b fits | T |
| (3, 1) | a | (2, 1) is T, a fits | (3, 0) is T, a fits | T, both ways |
| (3, 2) | b | (2, 2) is T, but a ≠ b | (3, 1) is T, but a ≠ b | . |
| (3, 3) | a | (2, 3) is T, a fits | (3, 2) is false | T |

The table leaves out (0, 3), (1, 2), (1, 3), which are false, and (3, 0), which is true. The method returns `can[3][3]` = `true`.

#### Java code

```java title="Approach 3: fill a table of beginnings"
class Solution {
    public boolean isInterleave(String s1, String s2, String s3) {
        int m = s1.length(), n = s2.length();
        if (m + n != s3.length()) return false;

        boolean[][] can = new boolean[m + 1][n + 1];        // can[i][j]: i letters of s1, j letters of s2
        can[0][0] = true;
        for (int i = 0; i <= m; i++) {
            for (int j = 0; j <= n; j++) {
                if (i + j == 0) continue;                   // the start is already set
                char c = s3.charAt(i + j - 1);              // the last letter of this beginning
                boolean fromS1 = i > 0 && can[i - 1][j] && s1.charAt(i - 1) == c;
                boolean fromS2 = j > 0 && can[i][j - 1] && s2.charAt(j - 1) == c;
                can[i][j] = fromS1 || fromS2;
            }
        }
        return can[m][n];
    }
}
```

#### Time complexity

**O(m · n).** Two loops, and a fixed amount of work for each cell. At most 101 · 101 = 10,201 cells. At a rough 10^8 simple steps per second, that is about a tenth of a millisecond.

#### Space complexity

**O(m · n)**: 10,201 `boolean` values. In common JVMs a `boolean` in an array takes one byte, so that is about 10 KB.

#### The bridge to the next approach

> "Memory isn't a problem here, but you mentioned the follow-up: only O(length of s2). A cell reads the cell above and the cell to the left. Older rows are never read again. So I can keep one row and write the new values over the old ones."

### Approach 4: One row (recommended)

#### What I say out loud

> "I keep one array `can` for the current row. I go from left to right. When I get to j, `can[j]` still has the value of the row above, and `can[j - 1]` already has the new value. That's exactly the cell above and the cell to the left. I need no helper variable."

#### Intuition

Here is the moment in which cell (3, 1) of the last example is computed.

```text
index j              0      1      2      3
can before           T      T      T      T      row 2
j = 0 is done       [T]     T      T      T
                 new, left  old, above
j = 1 is done        T     [T]     T      T      row 3 starts to cover row 2
```

Notice that the array is a mix of two rows while the loop is running: new values to the left of j, old values from j on.

In [[cses-book-shop|Book Shop]] the loop has to run in the other direction. There, the value on the left must be the *old* one. Here the rule needs the new one. So always ask which row the value on the left has to belong to. The direction follows from that.

The array has one place more than `s2` has letters. If `s1` is the shorter string, I swap them. Mixing is symmetric, so the answer stays the same.

#### Algorithm

1. If the lengths do not add up, return `false`.
2. If `s2` is longer than `s1`, swap the two.
3. Make an array `can` with n + 1 places. Set `can[0] = true`.
4. For i from 0 to m, and j from 0 to n, except (0, 0): compute `fromS1` with `can[j]` and `fromS2` with `can[j - 1]`, and **write** `can[j] = fromS1 || fromS2`, also if it is `false`.
5. Return `can[n]`.

#### Why it is correct

**Invariant:** before the step for (i, j), the places 0 to j − 1 hold row i of the big table, and the places j to n hold row i − 1.

- The step reads `can[j]`, which is the cell (i − 1, j), and `can[j - 1]`, which is the cell (i, j − 1). These are the two cells of Approach 3.
- Then it writes the value of (i, j). So the invariant is true for the next step.
- In row 0 there is no row above. The condition i > 0 makes sure that the old content is not used.

After the last step the array is the last row, and its last place is the answer.

**The 25-second version to say to the interviewer:**

> "I ask for every pair (i, j) whether the first i letters of s1 and the first j letters of s2 can form the first i + j letters of s3. The last letter came from s1 or from s2, so I look at the cell above and the cell to the left, and check the letter. One row is enough, because going from left to right I still have the old value above and already the new value on the left. That's m times n steps and memory for the shorter string."

#### Dry run

`s1 = "aba"`, `s2 = "aab"`, `s3 = "abaaba"`. Both have three letters, so nothing is swapped.

| Row i | Letter of `s1` | `can[0..3]` before | `can[0..3]` after | What happened |
|---|---|---|---|---|
| 0 | | `T . . .` | `T T . .` | the `a` of `s2` fits, then `b` is needed |
| 1 | a | `T T . .` | `T . . .` | `can[1]` is **erased**: no letter `b` is offered |
| 2 | b | `T . . .` | `T T T T` | after `ab`, all of `s2` fits |
| 3 | a | `T T T T` | `T T . T` | `can[2]` is erased; `can[3]` comes from above |

It returns `can[3]` = `true`.

#### Java code

```java title="Approach 4: one row (recommended)"
class Solution {
    public boolean isInterleave(String s1, String s2, String s3) {
        int m = s1.length(), n = s2.length();
        if (m + n != s3.length()) return false;
        if (n > m) return isInterleave(s2, s1, s3);         // the row belongs to the shorter string

        boolean[] can = new boolean[n + 1];
        can[0] = true;
        for (int i = 0; i <= m; i++) {
            for (int j = 0; j <= n; j++) {
                if (i + j == 0) continue;
                char c = s3.charAt(i + j - 1);
                boolean fromS1 = i > 0 && can[j] && s1.charAt(i - 1) == c;      // old value: row above
                boolean fromS2 = j > 0 && can[j - 1] && s2.charAt(j - 1) == c;  // new value: same row
                can[j] = fromS1 || fromS2;                  // also writes false
            }
        }
        return can[n];
    }
}
```

#### Time complexity

**O(m · n)**, the same 10,201 cells at most as before.

#### Space complexity

**O(min(m, n))**: one array with at most 101 values. This is within the O(length of `s2`) that the statement asks for. The method calls itself at most once, for the swap.

## 5. Comparison table

m and n are the lengths of `s1` and `s2`. No approach depends on chance.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Try both strings | exponential for many equal letters | exponential in m + n | O(m + n) call stack |
| 2. Remember the dead ends | O(m · n) | O(m · n) | O(m · n) |
| 3. Fill a table of beginnings | O(m · n) | O(m · n) | O(m · n) |
| 4. One row | O(m · n) | O(m · n) | O(min(m, n)) |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Try both strings | Very short, repairs the wrong greedy idea | Hopeless for long runs of equal letters | To explain the choice, and as a reference for tests |
| 2. Remember the dead ends | Two more lines; visits only pairs that can be reached | Recursion and a full table | If the recursion is on the board already |
| 3. Table | Easy to draw; the mix can be read from it | A little more memory | If the mix itself is wanted |
| 4. One row | Little memory, no recursion | The old and the new values must be kept apart in your head | The answer here, with the follow-up |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 4. Explain it with the grid of Approach 3, and say why one row is enough. If you are nervous, write Approach 3 first. Going from there to Approach 4 means deleting one index.

**Is it optimal?** For 10,201 cells the question is only theoretical. I don't know a method that is much faster than m · n for all inputs, and I would say this honestly.

**When another one is better in practice:** Approach 2 looks only at pairs that can be reached. If the strings have few letters in common, these are close to one single path. For Example 1, it makes 12 calls, while the table has 36 cells.

**Where to stop:** after the one-row version and its tests. Packing the row into bits would save nothing that matters at 101 places.

## 7. Interview script: code it and test it

### What I say while coding

> "First the lengths. If they don't add up, the answer is `false`. This check also protects `s3.charAt` from an index that's too large."

> "`can` has n + 1 places, because j letters of s2 can be 0 to n letters."

> "`can[0] = true` is the empty beginning. Both loops start at 0, since one string alone may supply the first letters."

> "The letter index is i + j − 1. After i + j letters, the last one has this index."

> "I assign the result, I don't only set it to `true`. An old `true` from the row above has to disappear."

> "For the swap I call the method again with the strings exchanged. The condition is `n > m`, not `n >= m`. Otherwise two strings of the same length would be swapped for ever."

### Testing out loud

**A normal case, Example 1:** the rows of `can` are `T.....`, `T.....`, `TTTTT.`, `.TT.T.`, `..TTTT`, `...T.T`. The last place is true, so it returns `true`. Correct.

**All three empty:** the lengths fit, 0 + 0 = 0. The only cell is (0, 0), which is skipped. It returns `can[0]` = `true`. Correct.

**One string is empty, `""`, `"abc"`, `"abc"`:** the strings are swapped, and the row has one place. It stays true for a, b, and c. It returns `true`. With `s3 = "acb"`, the place becomes false at the second letter and never gets true again. It returns `false`. Correct.

**The lengths do not fit, `"a"`, `"b"`, `"abc"`:** 1 + 1 is not 3, so it returns `false` at once. Correct.

**The letters fit, the order does not, Example 2:** the rows are `T.....`, `T.....`, `TTTT..`, `.TTT..`, `......`, `......`. After 4 letters of `s1` no cell is reachable. It returns `false`. Correct.

**Both strings offer the right letter, `"aba"`, `"aab"`, `"abaaba"`:** this is the dry run above. It returns `true`. Correct, and both greedy rules fail here.

**The largest input:** `s1` = `s2` = 98 letters `a` and `bc`, `s3` = 196 letters `a` and `bccb`. It returns `false` after 10,201 cells. With 100, 100, and 200 letters `a`, it returns `true`. Correct.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 4 min | The pieces rule is no restriction, empty strings, lengths |
| Greedy and why it fails | 4 min | `a`, `ab`, `aba` |
| Recursion and its cost | 6 min | Meaning of (i, j), equal letters |
| Table | 8 min | Draw the grid, the two directions |
| One row | 3 min | Old value above, new value on the left |
| Code | 6 min | Length check, two loops |
| Test | 5 min | Empty strings, one `true`, one `false` |
| Challenges and follow-ups | 9 min | State, letter counts, the mix itself |

**Where the time should go:** into the meaning of (i, j). As soon as it is clear that the position in `s3` is i + j, the rest is short.

**If you get stuck:**

1. If you are still repairing a two-finger solution, stop. Write down one input where both fingers fit, and say that you need both possibilities.
2. If your table has three dimensions, ask whether one index follows from the others.
3. If the indices confuse you, draw the grid with the letters at the side. The letter of a step stands beside the row or above the column you enter.

## 9. Interviewer challenges

### About the idea

#### Why are two numbers enough? You have three strings.

**What they are testing:** whether you can justify the state.

**How to reason:** which information decides about the rest? Which of it can be computed?

**What I say:** "The rest depends on three positions. But every letter that I take from s1 or s2 is one letter of s3. So the position in s3 is i + j. And it doesn't matter in which order I took the letters, because the unused parts are the same. So there are at most 101 times 101 states, not 101 times 101 times 201."

**Nuance:** a table with three indices would be correct too. But only the entries with k = i + j would ever be used, less than one percent of them for the largest input.

#### Isn't it enough to compare the letters? Sort `s1 + s2` and `s3`.

**What they are testing:** whether you can tell a necessary condition from a sufficient one.

**How to reason:** look for an example with the same letters and a wrong order.

**What I say:** "Same letters are necessary, but not enough. In Example 2, `aadbbbaccc` has exactly the letters of `aabcc` and `dbbca`, and the answer is still `false`. I could use the count as a quick first test. It takes O(m + n) and finds some `false` cases early. But I still need the table for the others."

**Nuance:** the length check is a weak form of the same idea. It is the part that I can't leave out, because the index i + j − 1 depends on it.

### About the code

#### In the one-row version, how do you know that you read the right row?

**What they are testing:** whether you understand the compression, or remember it.

**How to reason:** say which cell was written last at each of the two places.

**What I say:** "I go from left to right. The place j − 1 was written one step ago, so it's the current row. The place j was written one round ago, so it's the row above. The rule needs exactly those two. If I went from right to left, `can[j - 1]` would be the row above, and that's the diagonal cell, which means nothing here."

**Nuance:** for the longest common subsequence, the diagonal is needed as well. Then one array needs an extra variable for it. See [[nc-longest-common-subsequence|the LeetCode version]] of that problem.

#### Could you stop earlier?

**What they are testing:** whether you see structure in the table.

**How to reason:** what does a row without any `true` mean for the rows below?

**What I say:** "Yes. If a complete row is false, no later row can become true. Every path goes down through all rows. In Example 2 that happens after the fourth letter of s1. I could keep a flag per row and return `false`. The worst case stays the same, so I'd only mention it."

**Nuance:** the recursion with marks has this effect for free, because it never visits unreachable pairs.

## 10. Follow-up questions the interviewer might ask

**"Return the mix: for each letter of `s3`, say where it came from."**
Keep the full table and walk back from (m, n). If the cell above is true and the letter of `s1` fits, note "s1" and go up. Otherwise note "s2" and go left. Turn the notes round at the end. O(m · n) time and space, and only m + n steps for the walk.

**"In how many ways can the letters be assigned?"**
Replace "or" by "plus": each cell adds the numbers from above and from the left where the letter fits. O(m · n) time and O(min(m, n)) space. For equal letters, the number grows to "200 choose 100", which has 59 digits. So ask for a modulus or use `BigInteger`.

**"Mix three strings into a fourth."**
The state gets one more number: (i, j, k), and the position in the result is i + j + k. The last letter has three possible origins. With lengths m, n and p this takes O(m · n · p) time, about a million cells for 100 letters each. Two of the three dimensions have to be kept: O(n · p) space.

**"`s3` arrives letter by letter."**
Work along the diagonals. After k letters, keep the set of all i for which (i, k − i) is reachable. A new letter turns i into i + 1, or leaves i and moves j. That takes O(m) time for each letter and O(m) space, and you can report at once when the set gets empty.

**"`s3` may contain extra letters that you can skip."**
Now the position in `s3` no longer follows from i and j. Store it as the value: `need[i][j]` is the shortest beginning of `s3` that contains a mix of the two beginnings. A shorter beginning is never worse. To jump to the next `a`, `b`, … in `s3`, prepare a table of next positions. O(m · n + 26 · |s3|) time, O(n + 26 · |s3|) space.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Two fingers with a fixed rule.** "If both fit, take `s1`" returns `false` for `a`, `ab`, `aba` (verified). The right answer is `true`.
- **Comparing only the letters.** Example 2 has the right letters and is still `false`.
- **Checking the condition about the number of pieces.** It is always fulfilled and costs time in the interview.
- **Storing the position in `s3` as a third index.** It is not wrong, but it hides the idea.

### Implementation mistakes

> [!MISTAKE] Setting only `true` in the one-row version
> `if (fromS1 || fromS2) can[j] = true;` never erases an old value. For `s1 = "a"`, `s2 = "b"`, `s3 = "bb"` it returns `true` (verified), because `can[1]` keeps its value from row 0. The right answer is `false`.

- **No length check.** `a`, `b`, `abc` then returns `true`, since the last letter is never looked at. And `a`, `b`, `a` stops with a `StringIndexOutOfBoundsException` (both verified).
- **The letter at `i + j` instead of `i + j - 1`** in the table. Entry (i, j) stands for i + j letters, and the last of them has the index i + j − 1.
- **Starting the loops at 1.** Then row 0 and column 0 are never filled: the cases where one string alone supplies the beginning.
- **Swapping with `n >= m`.** For equal lengths the method calls itself without end, until a `StackOverflowError`.

## 12. Pattern recognition

**The pattern:** dynamic programming over two beginnings. The state is (letters used of the first string, letters used of the second). The lessons are [[a11-2d-dp|2D Dynamic Programming]] and [[a11-lcs|Longest Common Subsequence]].

**Signals in the problem statement:**

- Two sequences are used up from the left, and each keeps its order.
- At some moments there are two possible next steps, and no rule can choose between them.
- The lengths are around 100 to 1000, so their product is small.
- Many routes lead to the same pair of positions.

**Related problems in this list:**

- [[cses-longest-common-subsequence|Longest Common Subsequence]]: the introduction to tables over two sequences.
- [[cses-edit-distance|Edit Distance]]: the same grid with three directions and costs.
- [[cses-grid-paths-i|Grid Paths I]]: walking right and down in a real grid.
- [[nc-distinct-subsequences|Distinct Subsequences]]: counts instead of asking yes or no.
- [[nc-word-break|Word Break]]: a string is built from pieces, and the state is one position.
- [[nc-regular-expression-matching|Regular Expression Matching]]: a text and a pattern as the two sequences.

**Takeaway:** if two choices both look right, don't look for a clever rule. Keep both, and find the smallest description of where you are.

## 13. 60-second revision card

**Key insight:** after i letters of `s1` and j letters of `s2`, the position in `s3` is i + j. So the pair (i, j) is the whole state.

**Invariant:** left of j the array holds the current row, from j on it holds the row above.

**Complexity:** O(m · n) time, at most 10,201 cells. O(min(m, n)) space with the swap.

**Code skeleton:**

```java title="Interleaving String with one row" fragment="public boolean isInterleave(String s1, String s2, String s3)"
int m = s1.length(), n = s2.length();
if (m + n != s3.length()) return false;
boolean[] can = new boolean[n + 1];
for (int i = 0; i <= m; i++) {
    for (int j = 0; j <= n; j++) {
        if (i + j == 0) {
            can[0] = true;
            continue;
        }
        char c = s3.charAt(i + j - 1);
        can[j] = i > 0 && can[j] && s1.charAt(i - 1) == c || j > 0 && can[j - 1] && s2.charAt(j - 1) == c;
    }
}
return can[n];
```

**Main traps:**

- Compare the lengths first.
- Two fingers and a fixed rule are wrong.
- Write `false` too, not only `true`.
- The letter has the index i + j − 1.

**What to say in one breath:** "`can[i][j]` says whether i letters of s1 and j letters of s2 can form the first i + j letters of s3. The last letter came from s1, then I look up, or from s2, then I look left. The letter must fit. One row from left to right is enough, and the lengths have to add up first."
