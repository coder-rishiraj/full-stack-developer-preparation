---
problemId: nc-regular-expression-matching
title: Regular Expression Matching
source: neetcode
sourceUrl: https://leetcode.com/problems/regular-expression-matching/
difficulty: hard
patterns: [2d-dp, dp, memoization, recursion, space-optimization]
relatedLessons: [a11-2d-dp, a11-subsequences, a11-memoization, a1-recursion, a14-clarifying-requirements]
companies: []
timeToSolve: 45
---

## 1. Problem restatement

You get a text `s` and a pattern `p`. Decide whether the pattern describes the **whole** text. Most characters of the pattern stand for themselves. Two are special:

- `.` stands for any one letter.
- `*` belongs to the character directly before it. The two together stand for that character any number of times: zero times, once, twice, and so on.

Return `true` if the whole text fits, otherwise `false`.

**Example 1** (a LeetCode example)

- Input: `s = "aa"`, `p = "a"`
- Output: `false`
- Why: the pattern stands for one `a`. The second letter of the text is left over.

**Example 2** (a LeetCode example)

- Input: `s = "aa"`, `p = "a*"`
- Output: `true`
- Why: `a*` stands for any number of letters `a`, here two.

**Example 3** (a LeetCode example)

- Input: `s = "ab"`, `p = ".*"`
- Output: `true`
- Why: `.*` stands for any number of any letters. They do not have to be equal.

**Example 4** (an extra example)

- Input: `s = "aab"`, `p = "c*a*b"`
- Output: `true`
- Why: zero times `c`, two times `a`, then `b`.

**What the problem statement guarantees**

- `s` has 1 to 20 letters, all lowercase English letters.
- `p` has 1 to 20 characters: lowercase English letters, `.` and `*`.
- Before every `*` there is a valid character that it belongs to.

## 2. Practice first: try it before reading on

If you have not solved this yet, stop here and try. Most failed attempts at this problem fail because the meaning of `*` was not clear at the start. So begin with examples, not with code.

**How to practise**

1. Set a timer for 45 minutes and talk out loud.
2. Decide by hand: `a` with `ab*c*`, `aa` with `a*a`, `b` with `a*b`, `ab` with `.*c`.
3. In each case, say how many letters every starred character takes.
4. Write a solution for patterns without `*`. Then ask what you don't know when a `*` comes.
5. Write the full solution, and test it with the examples from step 2.

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> Never look at a `*` alone. Before you handle a character of the pattern, look at the one behind it. How many letters may `a*` take, and do you know the right number at this moment?

> [!HINT] Hint 2: the kind of tool you need
> You don't have to guess the number. Only decide one thing: is `a*` finished, or does it take one more letter? This gives a recursion on two positions, one in the text and one in the pattern. There are only 21 · 21 pairs of positions.

> [!HINT] Hint 3: almost the whole plan
> Let `rest(i, j)` say whether the text from i on fits the pattern from j on. If the pattern is finished, the text must be finished too. If a `*` follows at j + 1: it's `rest(i, j + 2)`, or the letter fits and `rest(i + 1, j)`. Without a `*`: the letter must fit, and then it's `rest(i + 1, j + 1)`. Store the results in a table, from the ends to the beginnings.

**Check yourself before revealing the walkthrough**

- [ ] `a` with `ab*c*` gives `true`
- [ ] `aa` with `a*a` gives `true`
- [ ] `ab` with `a*` gives `false`
- [ ] `ab` with `.*c` gives `false`, and nothing crashes at the end of the text
- [ ] I can say why it is enough to decide "finished" or "one more"

## 3. Interview script: understand the problem (≈6 min)

**Me:** Let me make sure that I understand `*`. On the command line, `a*` means "an a, then anything". Here it's different, right?

**Interviewer:** Yes. What does it mean here?

**Me:** It repeats the character before it, zero or more times. So `a*` fits an empty text, `a`, `aa`, but not `ab`. For "anything" I'd have to write `.*`.

**Interviewer:** Right.

**Me:** So I read the pattern as a list of units. A unit is one character, or one character with a star. For `c*a*b` that's:

```text
pattern   c *   a *   b
units     [c*]  [a*]  [b]
text      ""    "aa"  "b"        aab fits
```

**Me:** With `.*`, do all letters have to be the same? Does `.*` mean "choose a letter and repeat it"?

**Interviewer:** No. Look at Example 3.

**Me:** `ab` fits `.*`. So the dot can be another letter each time. And must the whole text fit, or is a part enough?

**Interviewer:** The whole text.

**Me:** Can there be two stars in a row, or a star at the beginning?

**Interviewer:** No. Every star has a valid character before it.

**Me:** Good. Without stars this is easy: same length, and every letter fits. With a star, I don't know how many letters to take. My first idea is to take as many as possible. Let me test it with `aa` and `a*a`.

```text
text a a      pattern a* a

a* takes all it can:   a* = "aa", then the last a finds nothing     fails
a* takes one letter:   a* = "a",  then the last a fits              true
```

**Me:** So "as many as possible" is wrong. The last `a` needs a letter, and `a*` doesn't know that. I have to try the different numbers.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| `s` and `p` have at most 20 characters | There are at most 21 · 21 = 441 pairs of positions. Even a slow search has a chance. |
| `s` has only lowercase letters | The text never contains `.` or `*`. So these two always have their special meaning. |
| `p` has letters, `.` and `*` | A comparison needs two cases: equal, or the pattern has a dot. |
| Before every `*` there is a valid character | I can always read "character and star" as one unit. No error handling. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| The whole text must fit | At the end of the pattern, the text must be finished too. |
| `*` includes zero times | A unit with a star can be skipped, also when its letter doesn't fit. |
| `.*` can take different letters | I compare each letter with the dot anew. |
| No `**` and no `*` at the start | After a starred unit I may jump two places in the pattern. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| I may not use the regex library | The task is to implement the matching. |
| Only yes or no is wanted | I don't have to say which unit took which letters. |

### Edge cases I will keep in mind

- The pattern is finished too early: `"aa"`, `"a"`, answer `false`.
- The text is finished, but starred units are left: `"a"`, `"ab*c*"`, answer `true`.
- A star that must take nothing: `"b"`, `"a*b"`, answer `true`.
- A star that must not take everything: `"aa"`, `"a*a"`, answer `true`.
- `.*` with different letters: `"ab"`, `".*"`, answer `true`.
- `.*` and then a letter that is missing: `"ab"`, `".*c"`, answer `false`.
- A star is not "anything": `"ab"`, `"a*"`, answer `false`.

## 4. Think out loud: from first idea to best solution

> "I walk through the text and the pattern together. When a starred unit comes, there are exactly two possibilities: I'm finished with this unit, or it takes one more letter. That's a recursion with two positions. For the limits here even the plain version finishes. But it repeats work, so I store results. Then I turn it into a small table, which I can also check on paper."

### Approach 1: Finished, or one more letter (exponential)

#### What I say out loud

> "`rest(i, j)` says whether the text from position i fits the pattern from position j. If the pattern is used up, the text must be used up as well. Otherwise I look one character ahead. If a star follows, I have two options. Either the unit is finished, and I jump over both characters. Or the current letter fits, I take it, and stay at the same unit. If no star follows, the letter must fit, and both positions move on."

#### Intuition

The trick is to not ask "how many letters does `a*` take?". That question has up to 21 answers. I ask only "is it finished?". Taking three letters means: one more, one more, one more, finished.

Here are all calls for `s = "aab"` and `p = "c*a*b"`. A label shows the rest of the text and the rest of the pattern.

```mermaid title="All calls for aab and c*a*b"
flowchart TD
    A["(0,0) aab | c*a*b"] -->|c* finished| B["(0,2) aab | a*b"]
    B -->|a* finished| C["(0,4) aab | b: no fit"]
    B -->|a* takes a| D["(1,2) ab | a*b"]
    D -->|a* finished| E["(1,4) ab | b: no fit"]
    D -->|a* takes a| F["(2,2) b | a*b"]
    F -->|a* finished| G["(2,4) b | b"]
    G -->|b fits b| H["(3,5) both finished: true"]
```

Notice the chain (0,2), (1,2), (2,2): the text gets shorter, and the pattern stays `a*b`. At each of these calls, "finished" is tried first, and "one more" if that fails.

#### Algorithm

1. `rest(i, j)`: if j is the end of the pattern, return whether i is the end of the text.
2. `fits`: the text has a letter at i, and the pattern has the same letter or a dot at j.
3. If the pattern has a star at j + 1: return `rest(i, j + 2)`, or `fits` and `rest(i + 1, j)`.
4. Otherwise: return `fits` and `rest(i + 1, j + 1)`.
5. The answer is `rest(0, 0)`.

#### Why it is correct

- **The end:** an empty pattern fits only an empty text.
- **A plain character** must take exactly one letter. So this letter must fit, and the rests must fit each other.
- **A starred unit** takes k letters, for some k ≥ 0. If k = 0, the rest of the pattern begins at j + 2. If k ≥ 1, the current letter must fit. After it, the same unit takes k − 1 letters, which is the question for (i + 1, j). So the two options together cover every k.
- **The end of the text is not a special end.** If the text is finished and the pattern isn't, the call goes on. Starred units can still be skipped, and a plain character fails because `fits` is false.
- **It ends:** in every call, i or j gets larger, and none gets smaller.

#### Dry run

`s = "aab"`, `p = "c*a*b"`. One row per call, in the order of the calls.

| Call | Text left | Pattern left | Decision |
|---|---|---|---|
| (0, 0) | aab | c\*a\*b | star: first try "c\* is finished" |
| (0, 2) | aab | a\*b | star: first try "a\* is finished" |
| (0, 4) | aab | b | plain, `a` is not `b`: `false`, back to (0, 2) |
| (1, 2) | ab | a\*b | second option of (0, 2): `a` fits, one more. Try "finished" |
| (1, 4) | ab | b | `a` is not `b`: `false`, back to (1, 2) |
| (2, 2) | b | a\*b | second option of (1, 2): `a` fits, one more. Try "finished" |
| (2, 4) | b | b | `b` fits |
| (3, 5) | | | both are finished: `true` |

There are 8 calls. The result `true` goes back through all open calls, and no other option is tried.

#### Java code

```java title="Approach 1: finished, or one more letter"
class Solution {
    public boolean isMatch(String s, String p) {
        return rest(s, 0, p, 0);
    }

    /** Does the text from i on fit the pattern from j on? */
    private static boolean rest(String s, int i, String p, int j) {
        if (j == p.length()) return i == s.length();
        boolean fits = i < s.length() && (p.charAt(j) == '.' || p.charAt(j) == s.charAt(i));
        if (j + 1 < p.length() && p.charAt(j + 1) == '*') {
            return rest(s, i, p, j + 2)                     // the starred unit is finished
                    || fits && rest(s, i + 1, p, j);        // or it takes one more letter
        }
        return fits && rest(s, i + 1, p, j + 1);
    }
}
```

#### Time complexity

**Exponential.** With m and n for the lengths of `s` and `p`, a path has at most m + n steps, and there can be two options at each of them. So O(2^(m + n)) is an upper bound.

The bad inputs have several starred units for the same letter, and fail at the end. I counted the calls for 20 letters `a`: with `a*` nine times and a `b`, 24,322,154 calls. With `a*` nine times and `ab`, 31,229,054 calls. That is the largest number I found within the limits. It took about a tenth of a second on my laptop, with JDK 17.

So for 20 characters this approach finishes. But if both limits were 40, the same kind of input would need about 4.4 · 10^15 calls. By the rough rule of 10^8 simple steps per second, that is more than a year.

#### Space complexity

**O(m + n)** for the call stack, at most 41 open calls.

#### The bridge to the next approach

> "Where do millions of calls come from, if there are only 441 pairs of positions? Let me look at `ab` with `a*.*c`. The letter a can be taken by the first unit or by the second. Both routes lead to the same question: the text `b` and the pattern `.*c`."

```mermaid title="All calls for ab and a*.*c"
flowchart TD
    A["(0,0) ab | a*.*c"] -->|a* finished| B["(0,2) ab | .*c"]
    B -->|.* finished| C["(0,4) ab | c: no fit"]
    B -->|.* takes a| D["(1,2) b | .*c"]
    D -->|finished| E["(1,4) b | c: no fit"]
    D -->|.* takes b| F["(2,2) empty | .*c"]
    F -->|finished| G["(2,4) empty | c: no fit"]
    A -->|a* takes a| H["(1,0) b | a*.*c"]
    H -->|a* finished| I["(1,2) b | .*c, again"]
    I -->|finished| J["(1,4), again"]
    I -->|.* takes b| K["(2,2), again"]
    K -->|finished| L["(2,4), again"]
```

> "The whole part below (1, 2) is computed twice. I should store the results."

### Approach 2: Store the result for each pair of positions

#### What I say out loud

> "`rest(i, j)` depends only on i and j. How the letters before i were divided among the units makes no difference. So I store the result for each pair. I need three values: unknown, true, false. A `Boolean` object can be null, so null means unknown."

#### Intuition

This is **[[a11-memoization|memoization]]**: a recursion that remembers its results. [[cses-dice-combinations|Dice Combinations]] introduces it with one number as the state. Here the state is a pair of positions.

A plain `boolean` table would not be enough. It starts with `false` everywhere, and I couldn't tell "not computed" from "computed, does not fit". And `false` is the result that is worth storing: the first `true` ends the whole search.

#### Algorithm

1. Make a table `memo` of `Boolean` with m + 1 rows and n + 1 columns, all `null`.
2. `rest(i, j)`: at the end of the pattern, return as before.
3. If `memo[i][j]` is not `null`, return it.
4. Otherwise compute the result as in Approach 1, store it, and return it.

#### Why it is correct

The text from i and the pattern from j are the same on every visit, so the result is the same. It is stored after the smaller calls have returned, so it is complete.

#### Dry run

`s = "ab"`, `p = "a*.*c"`, because this input has repeated calls.

| Moment | Finished? | One more? | Effect |
|---|---|---|---|
| (0, 4) | plain `c`, `a` does not fit | | store `false` |
| (1, 4) | plain `c`, `b` does not fit | | store `false` |
| (2, 4) | plain `c`, no letter left | | store `false` |
| (2, 2) | (2, 4) is `false` | no letter left | store `false` |
| (1, 2) | (1, 4) is `false` | (2, 2) is `false` | store `false` |
| (0, 2) | (0, 4) is `false` | (1, 2) is `false` | store `false` |
| (1, 2) again | | | **read `false`** |
| (1, 0) | (1, 2) is `false` | `b` is not `a` | store `false` |
| (0, 0) | (0, 2) is `false` | (1, 0) is `false` | store `false` |

There are 9 calls instead of 12. For 20 letters `a` with `a*` nine times and `ab`, it is 390 calls instead of 31,229,054.

#### Java code

```java title="Approach 2: store the result for each pair of positions"
class Solution {
    public boolean isMatch(String s, String p) {
        return rest(s, 0, p, 0, new Boolean[s.length() + 1][p.length() + 1]);
    }

    private static boolean rest(String s, int i, String p, int j, Boolean[][] memo) {
        if (j == p.length()) return i == s.length();
        if (memo[i][j] != null) return memo[i][j];          // null means: not computed yet
        boolean fits = i < s.length() && (p.charAt(j) == '.' || p.charAt(j) == s.charAt(i));
        boolean result;
        if (j + 1 < p.length() && p.charAt(j + 1) == '*') {
            result = rest(s, i, p, j + 2, memo) || fits && rest(s, i + 1, p, j, memo);
        } else {
            result = fits && rest(s, i + 1, p, j + 1, memo);
        }
        memo[i][j] = result;
        return result;
    }
}
```

#### Time complexity

**O(m · n).** Each pair is computed at most once, with a fixed amount of work and at most two calls.

#### Space complexity

**O(m · n)** for the table, at most 21 · 21 = 441 references. The call stack is at most 41 calls deep.

#### The bridge to the next approach

> "Every call asks for a pair further right, further down, or both. So if I start at the ends of both strings and go backwards, everything I need is there already. That's two loops instead of a recursion, and `false` and 'unknown' can't be mixed up any more."

### Approach 3: Fill a table from the ends (recommended)

#### What I say out loud

> "`can[i][j]` means the same as `rest(i, j)`: the text from i fits the pattern from j. The entry for both ends is true. The rest of the last column is false: no pattern left, but some text. Then I fill the rows from the bottom to the top, and each row from right to left. The answer is `can[0][0]`."

#### Intuition

The two rules read different neighbours.

```text
star at j + 1:                          no star at j + 1:

 [i][j]  ----------->  [i][j+2]          [i][j]
    |     finished                              \  the letter fits
    |  the letter fits,                          \
    v  one more                                   v
 [i+1][j]                                       [i+1][j+1]
```

Notice that all arrows go to the right or down. So the order "from the bottom to the top, from right to left" always finds finished entries.

Here is the table for `s = "aab"`, `p = "c*a*b"`.

```text
                  c   *   a   *   b  end
           j =    0   1   2   3   4   5
 aab   i = 0     [T]  .   T   .   .   .
 ab        1      T   .   T   .   .   .
 b         2      T   .   T   .   T   .
 end       3      .   .   .   .   .  [T]
```

Notice the columns 1 and 3. There the pattern would begin with a `*`, which has no meaning. No rule ever reads these columns: a starred unit jumps over its star, from j to j + 2. The code computes them anyway, and gets `false`, because no letter of the text is equal to `*`.

Many solutions define the table over beginnings, as on [[cses-longest-common-subsequence|Longest Common Subsequence]]. That works too. Then a star is met *after* its character, and the rule has to look back two places. I prefer the ends, because the pattern is read in the same direction as by a person.

#### Algorithm

1. Make a table `can` with m + 1 rows and n + 1 columns, all `false`. Set `can[m][n] = true`.
2. For i from m down to 0, and j from n − 1 down to 0:
   - `fits`: i < m, and `p` has a dot or the letter of `s`;
   - star at j + 1: `can[i][j] = can[i][j + 2] || fits && can[i + 1][j]`;
   - otherwise: `can[i][j] = fits && can[i + 1][j + 1]`.
3. Return `can[0][0]`.

#### Why it is correct

**Invariant:** when an entry is filled, all entries further right in its row and all entries in the rows below are final, and each says correctly whether the two rests fit.

- The last column is right: an empty pattern fits only the empty text, which is row m.
- The other entries follow the rule of Approach 1, whose reasons are the same here: a plain character takes one letter; a starred unit is finished or takes one more.
- **Row m must be computed too.** There the text is empty. `fits` is false in the whole row, but the skip rule can make entries true. For `ab*c*` that is needed.

**The 25-second version to say to the interviewer:**

> "`can[i][j]` says whether the text from i fits the pattern from j. A plain character must fit one letter, then I look at i + 1, j + 1. A character with a star has two options. It's finished, then I look at j + 2. Or it takes the current letter, then I stay at j and look at i + 1. By repeating the second option it can take any number. I fill the table from the ends, 21 by 21 entries."

#### Dry run

`s = "aab"`, `p = "c*a*b"`. The star columns are left out.

| Entry | Text, pattern | Rule | Result |
|---|---|---|---|
| (3, 4) | empty, b | no letter left | . |
| (3, 2) | empty, a\*b | finished: (3, 4) is false; no letter left | . |
| (3, 0) | empty, c\*a\*b | finished: (3, 2) is false; no letter left | . |
| (2, 4) | b, b | `b` fits, (3, 5) is true | **T** |
| (2, 2) | b, a\*b | finished: (2, 4) is true | T |
| (2, 0) | b, c\*a\*b | finished: (2, 2) is true | T |
| (1, 4) | ab, b | `a` is not `b` | . |
| (1, 2) | ab, a\*b | finished: false; `a` fits, (2, 2) is true | T |
| (1, 0) | ab, c\*a\*b | finished: (1, 2) is true | T |
| (0, 4) | aab, b | `a` is not `b` | . |
| (0, 2) | aab, a\*b | finished: false; `a` fits, (1, 2) is true | T |
| (0, 0) | aab, c\*a\*b | finished: (0, 2) is true | T |

It returns `can[0][0]` = `true`.

#### Java code

```java title="Approach 3: fill a table from the ends (recommended)"
class Solution {
    public boolean isMatch(String s, String p) {
        int m = s.length(), n = p.length();
        boolean[][] can = new boolean[m + 1][n + 1];        // can[i][j]: s from i on fits p from j on
        can[m][n] = true;                                   // nothing fits nothing
        for (int i = m; i >= 0; i--) {                      // row m: the text is used up
            for (int j = n - 1; j >= 0; j--) {
                boolean fits = i < m && (p.charAt(j) == '.' || p.charAt(j) == s.charAt(i));
                if (j + 1 < n && p.charAt(j + 1) == '*') {
                    can[i][j] = can[i][j + 2] || fits && can[i + 1][j];     // finished, or one more
                } else {
                    can[i][j] = fits && can[i + 1][j + 1];
                }
            }
        }
        return can[0][0];
    }
}
```

#### Time complexity

**O(m · n).** The inner step runs (m + 1) · n times, at most 21 · 20 = 420 times. That is nothing for a computer. With 1000 characters in both strings it would be about 10^6 steps, which is still fast.

#### Space complexity

**O(m · n)**: 441 `boolean` values. No recursion.

#### The bridge to the next approach

> "For 441 entries, memory is no topic. But if you ask how to reduce it: a row reads only itself and the row below. So one row is enough, plus one variable for the value on the diagonal."

### Approach 4: One row and one saved value

#### What I say out loud

> "I keep one array for the current row and overwrite it from right to left. At place j, the old value is the entry below. Place j + 2 is already new, and that's what the skip rule needs. The diagonal entry is the old value of place j + 1, but I've overwritten it a moment ago. So I save it in a variable before I write."

#### Intuition

Three neighbours, three sources:

```text
index            j       j+1      j+2
array now      [old]    new      new
                 |        :        |
                 |        :        +--  can[i][j+2]:    read directly
                 |        :
                 |        +..  old value: saved in `diagonal`
                 |                      can[i+1][j+1]
                 +--  can[i+1][j]:      read before writing
```

Notice that no single direction can serve all three. The skip rule wants a new value on the right, the plain rule an old one. That is why the extra variable is needed. The one-row version of [[nc-longest-common-subsequence|Longest Common Subsequence]] needs one for the same reason.

#### Algorithm

1. Make an array `can` with n + 1 places, all `false`.
2. For i from m down to 0:
   - save `diagonal = can[n]`, then set `can[n]` to "i is m";
   - for j from n − 1 down to 0: save `below = can[j]`; write `can[j]` with the known rule, where `can[i + 1][j]` is `below` and `can[i + 1][j + 1]` is `diagonal`; then set `diagonal = below`.
3. Return `can[0]`.

#### Why it is correct

**Invariant:** before the step for j, the places right of j hold row i, the places from 0 to j hold row i + 1, and `diagonal` is the entry (i + 1, j + 1).

- So the three values that the rule reads are the right ones.
- After writing, `diagonal = below` is the entry (i + 1, j), which is the diagonal value for the next step, j − 1.
- In the first round, i is m, and there is no row below. The array contains only `false`, and `fits` is false anyway.

#### Dry run

`s = "aab"`, `p = "c*a*b"`.

| Row i | Text left | `can[0..5]` after | What happened |
|---|---|---|---|
| 3 | empty | `. . . . . T` | only the end of the pattern fits |
| 2 | b | `T . T . T .` | j = 5 becomes false; j = 4 reads the saved T; then the skip rule goes on to 2 and 0 |
| 1 | ab | `T . T . . .` | j = 4 fails; j = 2 takes `a`: the value below is T |
| 0 | aab | `T . T . . .` | the same with the first `a` |

It returns `can[0]` = `true`. These are the rows of the table from Approach 3.

#### Java code

```java title="Approach 4: one row and one saved value"
class Solution {
    public boolean isMatch(String s, String p) {
        int m = s.length(), n = p.length();
        boolean[] can = new boolean[n + 1];
        for (int i = m; i >= 0; i--) {
            boolean diagonal = can[n];                      // entry (i + 1, n)
            can[n] = i == m;                                // the empty pattern fits only the empty text
            for (int j = n - 1; j >= 0; j--) {
                boolean below = can[j];                     // entry (i + 1, j), before it is overwritten
                boolean fits = i < m && (p.charAt(j) == '.' || p.charAt(j) == s.charAt(i));
                if (j + 1 < n && p.charAt(j + 1) == '*') can[j] = can[j + 2] || fits && below;
                else can[j] = fits && diagonal;
                diagonal = below;
            }
        }
        return can[0];
    }
}
```

#### Time complexity

**O(m · n)**, the same 420 steps at most.

#### Space complexity

**O(n)**: 21 `boolean` values and two variables.

#### The bridge to the next approach

> "All versions so far need the end of the text at the start. If the text arrives letter by letter, that doesn't work. Then I'd go forward. After each letter, I keep the set of all places in the pattern where I could be."

### Alternative: Walk forward with a set of places

#### What I say out loud

> "I split the pattern into units. At any moment, I could be waiting at several units. With at most 20 units, I store this set as the bits of an `int`. For every letter, each open place either stays, if it has a star, or moves on. And a place with a star can always be skipped."

#### Intuition

The pattern becomes a small machine. Each place is a unit that is waiting for a letter. A solid arrow uses up a letter. A dotted arrow is free.

```mermaid title="The places for c*a*b"
flowchart LR
    A["place 0: c*"] -->|c| A
    A -.->|free| B["place 1: a*"]
    B -->|a| B
    B -.->|free| C["place 2: b"]
    C -->|b| D["place 3: end"]
```

Notice that before the first letter, three places are already open: 0, and through the free arrows 1 and 2. Such a machine, which can be in several places at once, is called a **nondeterministic finite automaton** (NFA).

#### Algorithm

1. Split the pattern into k units. Remember the character of each one, and set a bit in `starred` if it has a star.
2. Start with the set {0}. Add free moves: if a place with a star is open, the next place is open too.
3. For each letter of the text, build the next set. An open place whose character fits stays open if it has a star. Otherwise it opens the next place. Then add the free moves.
4. If the set is empty, return `false`.
5. After the last letter, return whether place k, the end, is open.

#### Why it is correct

**Invariant:** after some letters, place u is open exactly if these letters can be used up by the units before u, plus any number of letters taken by unit u itself.

A letter must be taken by the unit where I am waiting. A plain unit is finished after it, a starred one may take more. Skipping a starred unit is "zero more". These are the options of Approach 1, but all of them are followed at the same time. So nothing is missing, and no going back is needed.

One pass from left to right is enough for the free moves, because they only go to the next place.

#### Dry run

`s = "aab"`, `p = "c*a*b"`, units `c*`, `a*`, `b`, so k = 3.

| Letter | Places that take it | After the letter | With free moves |
|---|---|---|---|
| start | | {0} | {0, 1, 2} |
| a | 1 stays | {1} | {1, 2} |
| a | 1 stays | {1} | {1, 2} |
| b | 2 moves on | {3} | {3} |

Place 3 is the end, so it returns `true`.

#### Java code

```java title="Alternative: walk forward with a set of places"
class Solution {
    public boolean isMatch(String s, String p) {
        char[] unit = new char[p.length()];                 // the character of each unit
        int starred = 0, k = 0;                             // bit u of starred: unit u has a star
        for (int j = 0; j < p.length(); j++) {
            unit[k] = p.charAt(j);
            if (j + 1 < p.length() && p.charAt(j + 1) == '*') {
                starred |= 1 << k;
                j++;                                        // the star belongs to this unit
            }
            k++;
        }
        int open = addFreeMoves(1, starred, k);             // bit u of open: we may be waiting at unit u
        for (int i = 0; i < s.length(); i++) {
            int next = 0;
            for (int u = 0; u < k; u++) {
                boolean fits = unit[u] == '.' || unit[u] == s.charAt(i);
                if ((open >> u & 1) == 1 && fits) {
                    next |= (starred >> u & 1) == 1 ? 1 << u : 1 << (u + 1);
                }
            }
            open = addFreeMoves(next, starred, k);
            if (open == 0) return false;                    // no place left
        }
        return (open >> k & 1) == 1;
    }

    /** A starred unit may take nothing more, so the place behind it is open too. */
    private static int addFreeMoves(int places, int starred, int k) {
        for (int u = 0; u < k; u++) {
            if ((places & starred & 1 << u) != 0) places |= 1 << (u + 1);
        }
        return places;
    }
}
```

#### Time complexity

**O(m · k + n)**, where k ≤ n is the number of units. For each letter, two loops run over the units. At most 20 · 20 · 2 = 800 small steps.

#### Space complexity

**O(n)** for the units, and one `int` for the set. It works for up to 30 units: place k, the end, needs a bit too, and I leave the sign bit alone. For longer patterns, use a `long`, a `BitSet` or a `boolean[]`.

## 5. Comparison table

m = length of `s`, n = length of `p`, k = number of units in the pattern (at most n). No approach depends on chance.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Finished, or one more letter | exponential for several stars with the same letter | exponential, at most O(2^(m + n)) | O(m + n) call stack |
| 2. Store the result for each pair | O(m · n) | O(m · n) | O(m · n) |
| 3. Fill a table from the ends | O(m · n) | O(m · n) | O(m · n), 441 entries |
| 4. One row and one saved value | O(m · n) | O(m · n) | O(n) |
| Alternative: a set of places | O(m · k + n) | O(m · k + n) | O(n) |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Recursion | The rules of the problem, almost word by word | Repeats work; hopeless for longer inputs | To agree on the rules first |
| 2. Store each pair | Three more lines; visits only pairs that come up | Needs a third value for "unknown" | If you have written the recursion: a complete answer |
| 3. Table | No recursion, can be checked on paper | The order must be right | The answer here |
| 4. One row | Little memory | Three neighbours from two rows, easy to mix up | If the pattern is long and memory counts |
| Alternative | Reads the text once from left to right, stops early | More code; a new idea to explain | Text as a stream, or many texts for one pattern |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 3. Say the rules as a recursion first, then write the table. Approach 2 is an equally good answer. If you have the recursion on the board and it is right, adding the memo is the smallest risk.

**Is it optimal?** For these limits, yes, for all practical purposes: at most 420 steps. In general, m · n is the usual time for this problem, and I don't know a method that is much faster for all patterns.

**When another one is better in practice:** the alternative, if the text is long or comes from a stream. It keeps only a few bits per letter.

**Where to stop:** after the table and its tests. Approach 4 saves about 400 bytes here. Explain it if you are asked, and don't write it without need.

## 7. Interview script: code it and test it

### What I say while coding

> "I write the meaning first: `can[i][j]` is true if s from i on fits p from j on. So the answer is at (0, 0), and the start is at the other end."

> "The table has one more row and one more column, for the empty rests."

> "The loop over i starts at m, not at m − 1. With an empty text, starred units can still be skipped."

> "`fits` checks i < m first. So `s.charAt(i)` is never called behind the end."

> "I look for the star at j + 1. I check the length before, because j can be the last character."

> "With a star: finished is j + 2, one more is i + 1 with the same j. Without a star: both move by one."

### Testing out loud

**A normal case, Example 4:** this is the dry run. It returns `true`. Correct.

**The pattern is finished too early, `"aa"`, `"a"`:** (1, 0) is true: the last `a` fits. (0, 0) needs (1, 1), and that is "one letter, no pattern", so false. It returns `false`. Correct.

**The text is finished, stars are left, `"a"`, `"ab*c*"`:** in row 1, the entries at 5, 3 and 1 are true: `c*` is skipped, then `b*`. (0, 0) fits `a` and reads (1, 1), which is true. It returns `true`. Correct.

**A star takes nothing, `"b"`, `"a*b"`:** (0, 2) is true, since `b` fits. (0, 0) skips to it. It returns `true`. Correct.

**A star must not take everything, `"aa"`, `"a*a"`:** (1, 2) is true: the last `a` for the plain one. (1, 0) skips to it. (0, 0) takes one `a` and reads (1, 0). It returns `true`. Correct.

**`.*` with different letters, `"ab"`, `".*"`:** column 0 is true in all rows. It returns `true`. Correct.

**`.*` and a missing letter, `"ab"`, `".*c"`:** only (2, 3) is true. `c` fits no letter, so nothing else gets true. It returns `false`. Correct.

**A star is not "anything", `"ab"`, `"a*"`:** (1, 0): skipping leads to (1, 2), which is false, and `b` doesn't fit `a`. So (0, 0) can't use it, and (0, 2) is false too. It returns `false`. Correct.

**A longer one, `"mississippi"`, `"mis*is*p*."`:** it returns `false`. After `mis*is*` the text still has `ippi`. The pattern has only `p*` and one dot left, and `p*` can't take the `i`. Correct.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 6 min | Meaning of `*`, zero times, `.*`, whole text |
| By hand | 3 min | Units; `aa` with `a*a` |
| Recursion | 8 min | Finished or one more; the two ends |
| Its cost and storing | 4 min | One repeated pair |
| Table | 5 min | Order, last row and last column |
| Code | 7 min | One rule with two cases |
| Test | 6 min | Four short patterns with stars |
| Challenges and follow-ups | 6 min | Greedy, end of the text, stream |

**Where the time should go:** into the meaning of the star and the two options. The table is a rewriting of these two lines.

**If you get stuck:**

1. Solve the problem without `*`, and write this down. Then add the dot. Then only one question is left.
2. If you try to compute the number of letters for a star with a loop, stop. Ask only "finished or one more?".
3. If the table confuses you, write the recursion with a memo. It is a full solution.
4. If an example fails, test the smallest one with the same feature: `a` with `a*`, or `a` with `ab*`.

## 9. Interviewer challenges

### About the star

#### Why doesn't the star take as many letters as possible? Real regex engines are called greedy.

**What they are testing:** whether you know the difference between a preference and a decision.

**How to reason:** find a pattern in which the next unit needs a letter that the star would take.

**What I say:** "`aa` with `a*a`. If the star takes both letters, the last `a` finds nothing. Real engines try the longest version first, but they go back if the rest fails. So greedy is only the order in which they try. My recursion tries 'finished' first. For yes or no, the order doesn't matter, because all options are tried before I say no."

**Nuance:** the order matters if you want to know *which* letters a unit took. There, "greedy" gives a different answer than "as few as possible".

#### The text is used up. Why do you go on?

**What they are testing:** the most common mistake at the end of the text.

**How to reason:** which patterns can fit an empty text?

**What I say:** "Units with a star can take nothing. For `a` with `ab*c*`, the text is finished after the first letter, and the pattern still has two units. Both can be skipped, so the answer is `true`. If I returned `false` as soon as the text is empty and the pattern isn't, I'd get this wrong. So row m of the table is computed like the others."

**Nuance:** the other side is different. If the pattern is used up and the text isn't, the answer is `false` at once. Nothing can take the remaining letters.

#### "One more" goes to the same place in the pattern. Couldn't that run for ever?

**What they are testing:** whether you can prove that a recursion or a table order is valid.

**How to reason:** name a number that changes in one direction with every step.

**What I say:** "No. 'One more' uses a letter, so i grows. 'Finished' and the plain rule let j grow. So i + j grows in every step, and it's at most m + n. In the table, the same fact says that every entry reads only entries that are further right or further down."

**Nuance:** if a star could apply to a unit that takes no letters, as in `(a*)*`, this argument would break. The statement has no brackets, so this can't happen here.

### About the choice of tool

#### Why don't you write `s.matches(p)`?

**What they are testing:** whether you know your tools and their limits.

**How to reason:** what does the library do more, and what does it cost?

**What I say:** "In production code I'd use the library. For these inputs it has the same meaning: `matches` tests the whole text. Here the task is to build it. And there's a point to know: the engine in the JDK works with backtracking, like my first approach. For some patterns its time can grow exponentially. My table can't do that."

**Nuance:** how the engine handles a given pattern is a detail of the implementation, and versions differ. If patterns come from users, this is a known way to attack a server. Engines that keep a set of places, as in the alternative, avoid it, but don't support every feature, such as back-references.

## 10. Follow-up questions the interviewer might ask

**"Add `+` (once or more) and `?` (zero times or once)."**
Only the options change. For `?`: finished, so (i, j + 2), or take one and be finished, so (i + 1, j + 2). For `+`: the letter must fit, then (i + 1, j) or (i + 1, j + 2). Still O(m · n) time and space.

**"Find out whether some part of the text fits, not the whole text."**
Allow a start and an end anywhere. In the table: the last column is `true` in every row, since the text may go on after the match. The answer is `true` if any entry in column 0 is `true`. O(m · n) time. With one row, O(n) space.

**"Now `*` alone means any letters, as on the command line, and `?` means one letter."**
Then a star is a unit of its own. At a star: it's finished, so (i, j + 1), or it takes a letter, so (i + 1, j). O(m · n) for the table. For this easier pattern a greedy method exists too: remember only the last star, and let it take one more letter when something fails. It uses O(1) space.

**"The text has a million letters and arrives as a stream."**
Use the alternative. It needs O(k) time for each letter and one set of places in memory. It can stop as soon as the set is empty.

**"Tell me which letters each unit took."**
Keep the table of Approach 3 and walk from (0, 0). At a starred unit, go to j + 2 if that entry is `true`. Otherwise take the letter and go to i + 1. The walk has at most m + n steps. For the longest version of each star, check "one more" first.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Reading `*` as "anything".** `ab` with `a*` is `false`. "Anything" is `.*`.
- **Forgetting zero times.** `aab` with `c*a*b` needs a `c*` that takes nothing. If "the letter must fit" is checked before looking for the star, the result is `false` (verified).
- **Letting the star take all it can.** `aa` with `a*a` and `ab` with `.*b` give `false` (verified). Both should be `true`.
- **Believing that `.*` repeats one chosen letter.** The dot is compared anew each time.

### Implementation mistakes

> [!MISTAKE] Stopping when the text is empty
> `if (i == s.length()) return j == p.length();` returns `false` for `a` with `ab*`, and also for `aa` with `a*` (verified). Both are `true`. The rest of the pattern may consist of starred units that take nothing.

- **Moving on after one letter.** With `rest(i + 1, j + 2)` for "one more", a star takes at most one letter. `aa` with `a*` gives `false` (verified).
- **`p.charAt(j + 1)` without a length check.** At the last character of the pattern this throws a `StringIndexOutOfBoundsException`.
- **Starting the loop over i at m − 1.** Row m then stays false except for the corner, and `a` with `ab*c*` fails.
- **One row without the saved value.** If the plain rule reads `can[j + 1]`, it gets the new value instead of the old one. `aa` with `aa` gives `false` (verified).

## 12. Pattern recognition

**The pattern:** dynamic programming over two rests, one of a text and one of a pattern. The pattern decides which neighbours are read. The lessons are [[a11-2d-dp|2D Dynamic Programming]] and [[a11-subsequences|Subsequences]].

**Signals in the problem statement:**

- Two strings are read together, and one step can use a letter of one, of the other, or of both.
- Something can take "zero or more", so the right number is not known when you need it.
- The question is yes or no, and different divisions lead to the same rests.
- The strings are short, so the product of the lengths is small.

**Related problems in this list:**

- [[nc-interleaving-string|Interleaving String]]: two positions, yes or no, two options for each letter.
- [[cses-edit-distance|Edit Distance]]: three neighbours, with costs.
- [[cses-longest-common-subsequence|Longest Common Subsequence]]: the introduction to tables over two strings.
- [[nc-distinct-subsequences|Distinct Subsequences]]: use a letter or not, and count.
- [[nc-word-break|Word Break]]: divide a text into pieces when the right piece is not known.
- [[nc-coin-change-ii|Coin Change II]]: "take one more of the same, or go on to the next" for coins.

**Takeaway:** replace "how many?" by "one more, or finished?". A choice with many answers becomes a choice with two, and the state stays small.

## 13. 60-second revision card

**Key insight:** a character and its star are one unit. It is finished, or it takes one more letter and stays.

**Invariant:** `can[i][j]` is true exactly if the text from i on fits the pattern from j on. Entries to the right and below are final.

**Complexity:** O(m · n) time and space, at most 21 · 21 entries. O(n) space with one row.

**Code skeleton:**

```java title="Regular Expression Matching with a table" fragment="public boolean isMatch(String s, String p)"
int m = s.length(), n = p.length();
boolean[][] can = new boolean[m + 1][n + 1];
can[m][n] = true;
for (int i = m; i >= 0; i--) {
    for (int j = n - 1; j >= 0; j--) {
        boolean fits = i < m && (p.charAt(j) == '.' || p.charAt(j) == s.charAt(i));
        boolean star = j + 1 < n && p.charAt(j + 1) == '*';
        can[i][j] = star ? can[i][j + 2] || fits && can[i + 1][j] : fits && can[i + 1][j + 1];
    }
}
return can[0][0];
```

**Main traps:**

- Look for the star **before** you ask whether the letter fits.
- Zero times is allowed. The star may skip.
- An empty text can still fit `a*b*`. Start with row m.
- "One more" keeps j. It does not move on.

**What to say in one breath:** "`can[i][j]` says whether the text from i fits the pattern from j. A plain character takes one fitting letter, and both move on. A starred one is finished, then j jumps by two, or it takes a fitting letter, and only i moves. I fill from the ends, and the row for the empty text counts too."
