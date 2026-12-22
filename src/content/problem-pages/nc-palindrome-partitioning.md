---
problemId: nc-palindrome-partitioning
title: Palindrome Partitioning
source: neetcode
sourceUrl: https://leetcode.com/problems/palindrome-partitioning/
difficulty: medium
patterns: [backtracking, recursion, dynamic-programming, strings]
relatedLessons: [a9-constraint-backtracking, a9-subsets, a9-pruning, a11-2d-dp, a2-two-pointers]
companies: []
timeToSolve: 30
---

## 1. Problem restatement

A **palindrome** reads the same from both ends, like `noon` or `a`. You get a string. Cut it into pieces so that every piece is a palindrome. Return all ways to do that. Each way is the list of its pieces from left to right.

The pieces must cover the whole string. Nothing is left out and nothing is moved.

**Example 1**

- Input: `s = "aab"`
- Output: `[["a", "a", "b"], ["aa", "b"]]`
- Why: `aa` may stay together or be cut. `ab` and `aab` are not palindromes, so there must be a cut in front of the `b`.

**Example 2**

- Input: `s = "a"`
- Output: `[["a"]]`

**Example 3** (an extra example)

- Input: `s = "noon"`
- Output: `[["n", "o", "o", "n"], ["n", "oo", "n"], ["noon"]]`
- Why: the whole word is a palindrome, and so is `oo` in the middle. All single letters are.

**What the problem statement guarantees**

- The string has between 1 and 16 characters.
- It contains only lowercase English letters.

LeetCode accepts the ways in any order.

## 2. Practice first: try it before reading on

If you have not solved this problem yet, stop here and try it. Everything below this section stays hidden until you ask for it.

**How to practise**

1. Set a timer for 30 minutes and talk out loud.
2. Write all ways to cut `noon` by hand. Say which piece you choose first, and why the others are not allowed.
3. Count in how many places a string of 16 letters can be cut.
4. Write the code and check it with `aab`, `noon` and `aba`.
5. Then ask: how often does my code check the same part of the string?

> [!HINT] Hint 1: a small nudge
> Look only at the first piece. For `noon`, which first pieces are allowed? After you have chosen one, what is left to do?

> [!HINT] Hint 2: the kind of tool you need
> Use a method that receives the place where the next piece starts. It tries every end for that piece, and calls itself for the rest of the string. It keeps one list with the pieces chosen so far.

> [!HINT] Hint 3: almost the whole plan
> For each end: if the part from start to end is a palindrome, append it, call the method for the position behind it, and remove it again. If start is the end of the string, store a copy of the list. You can prepare a table that tells for every start and end whether that part is a palindrome: it is one if its two outer letters are equal and the part between them is one.

**Check yourself before revealing the walkthrough**

- [ ] `noon` gives three ways, and `abc` gives one
- [ ] I can say why every string has at least one way
- [ ] My pieces always cover the whole string
- [ ] I can say how many ways there are for 16 equal letters

## 3. Interview script: understand the problem (≈3 min)

**Me:** I cut the string into pieces, and every piece must read the same in both directions. I return all possible cuttings. Do the pieces have to stay in their order?

**Interviewer:** Yes. Put together, they give the original string.

**Me:** Does a single letter count as a palindrome?

**Interviewer:** Yes.

**Me:** Then there's always at least one answer: cut everywhere. I never have to return an empty result. How long can the string be?

**Interviewer:** 16 characters, lowercase letters.

**Me:** Between 16 letters there are 15 gaps, and each gap is cut or not. That makes 2^15 = 32,768 cuttings at most. If all letters are equal, all of them are valid. So the answer itself can be that large. Does the order of the cuttings matter?

**Interviewer:** No.

**Me:** Let me do `noon`. The first piece can be `n`, or all of `noon`. `no` and `noo` don't work. After `n`, the rest is `oon`. There the next piece is `o` or `oo`. After `n, o` the rest is `on`, so `o`, `n`. After `n, oo` only `n` is left. That's three cuttings.

**Interviewer:** You reached the rest `n` in two different ways.

**Me:** True. Cutting that rest gives the same result each time. I'll come back to whether that is worth using.

### Given constraints

| Constraint | How it shapes the solution |
|---|---|
| 1 ≤ length ≤ 16 | At most 2^15 = 32,768 cuttings. Listing all of them is possible. |
| Only lowercase letters | I compare characters directly. No upper case, spaces or accents to think about. |
| Every piece must be a palindrome | A bad first piece ruins everything behind it, so it can be refused at once. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| A single letter is a palindrome | There is always an answer, and no branch of a search can get stuck. |
| The pieces keep their order and cover the string | A cutting is described by its cut places alone. |
| The cuttings may come in any order | I return them as I find them. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| Two cuttings are different if they cut at different places | Then no cutting can appear twice as a list either: the lengths of the pieces differ somewhere. |
| The returned lists are independent | Each finished list is copied. |

### Edge cases I will keep in mind

- One letter: `a` gives `[["a"]]`.
- No palindrome longer than one letter: `abc` has exactly one cutting.
- All letters equal: `aaa` has 4 cuttings, and 16 equal letters have 32,768.
- The whole string is a palindrome with an odd length: `aba`.

## 4. Think out loud: from first idea to best solution

> "Every gap between two letters is cut or not. I can try all combinations and check the pieces. That builds many cuttings that are ruined by their first piece. So I choose the pieces one after the other and go on only behind a palindrome. Then the check itself: the same part of the string is tested again and again. A small table answers all these tests in advance. Finally I could store the results for each rest of the string."

### Approach 1: Try every combination of cuts

#### What I say out loud

> "A string of n letters has n − 1 gaps. I number all combinations of cuts from 0 to 2^(n − 1) − 1. Bit i of the number says whether I cut behind letter i. For each number I build the pieces, and keep them if all are palindromes."

#### Intuition

A number in binary is a row of yes/no answers. That fits: one bit for each gap. (Reading a number this way is called a **bitmask**, see [[a13-bitmasking|Bitmasking]].)

```text
n o o n         gaps:   0   1   2
                      n | o | o | n

mask   gap 0, 1, 2    pieces            all palindromes?

 0     . . .          noon              yes: keep
 1     x . .          n, oon            no
 5     x . x          n, oo, n          yes: keep
 7     x x x          n, o, o, n        yes: keep
```

#### Algorithm

1. For each `mask` from 0 to 2^(n − 1) − 1:
2. Walk over the gaps. Where the bit is 1, end the current piece and start a new one. The last piece goes to the end of the string.
3. Check each piece with two pointers: compare the outer letters and move inwards.
4. If no piece fails, add the list to the result.

#### Why it is correct

- **None is missing:** each way to cut is one combination of cut gaps, and all combinations are tried.
- **None comes twice:** different numbers have different bits, so they cut at different places.
- **Only valid ones:** each piece is checked before the list is added.

#### Dry run

`s = "noon"`, 3 gaps, 8 masks.

| mask | Pieces | Result of the check |
|---|---|---|
| 0 | noon | keep |
| 1 | n, oon | `oon`: o and n differ |
| 2 | no, on | `no`: differ |
| 3 | n, o, on | `on`: differ |
| 4 | noo, n | `noo`: differ |
| 5 | n, oo, n | keep |
| 6 | no, o, n | `no`: differ |
| 7 | n, o, o, n | keep |

Masks 2 and 6 both begin with the piece `no`. Both were built completely before that piece was found to be wrong.

#### Java code

```java title="Approach 1: try every combination of cuts"
import java.util.ArrayList;
import java.util.List;

class Solution {
    public List<List<String>> partition(String s) {
        List<List<String>> result = new ArrayList<>();
        int gaps = s.length() - 1;
        for (int mask = 0; mask < (1 << gaps); mask++) {
            List<String> pieces = cut(s, mask);
            if (allPalindromes(pieces)) {
                result.add(pieces);
            }
        }
        return result;
    }

    /** Bit i of mask says whether to cut between s[i] and s[i + 1]. */
    private static List<String> cut(String s, int mask) {
        List<String> pieces = new ArrayList<>();
        int start = 0;
        for (int i = 0; i < s.length() - 1; i++) {
            if ((mask >> i & 1) == 1) {
                pieces.add(s.substring(start, i + 1));
                start = i + 1;
            }
        }
        pieces.add(s.substring(start));          // the last piece ends at the end of s
        return pieces;
    }

    private static boolean allPalindromes(List<String> pieces) {
        for (String piece : pieces) {
            for (int lo = 0, hi = piece.length() - 1; lo < hi; lo++, hi--) {
                if (piece.charAt(lo) != piece.charAt(hi)) {
                    return false;
                }
            }
        }
        return true;
    }
}
```

#### Time complexity

Let n be the length of the string.

**O(n · 2^n)**: 2^(n − 1) masks, and for each the pieces together have n letters to copy and to check. For n = 16 that is 32,768 masks with 278,528 pieces, for every string. That is fine by the rough guide of 10^8 simple operations per second.

#### Space complexity

**O(n) auxiliary space** for the pieces of one mask. The cuttings that are returned are the output and are not counted.

#### The bridge to the next approach

> "For the string `abcdefghijklmnop` there's one answer, and I build 32,768 cuttings to find it. Half of them don't cut behind the `a`, so they start with `ab…`, which can never be a palindrome here. The first piece already decides, but I look at it only when the whole cutting is finished. So I should choose the first piece, check it, and continue only if it is good. The rest of the string is the same problem again, a bit shorter."

### Approach 2: Choose the next piece, check it, go on

#### What I say out loud

> "The method gets the place where the next piece starts. It tries every end. If the part between them is a palindrome, I append it to my list, solve the rest of the string the same way, and then remove it and try a longer piece. If the start is behind the last letter, the list is a complete cutting, and I store a copy."

#### Intuition

At each step there is one decision: how long is the next piece? A piece that is not a palindrome is refused at once, with everything that could follow it. Making a choice, going deeper and taking the choice back is called **backtracking**. (See [[a9-constraint-backtracking|Constraint Backtracking]].)

```mermaid title="The search for noon. A bar marks a cut, the rest is not cut yet"
flowchart TD
    R["start 0: noon"] -->|"n"| A["n | rest oon"]
    R -->|"no"| X1["no: refused"]
    R -->|"noo"| X2["noo: refused"]
    R -->|"noon"| S3["noon: save"]
    A -->|"o"| B["n | o | rest on"]
    A -->|"oo"| C["n | oo | rest n"]
    A -->|"oon"| X3["oon: refused"]
    B -->|"o"| D["n | o | o | rest n"]
    B -->|"on"| X4["on: refused"]
    D -->|"n"| S1["n | o | o | n: save"]
    C -->|"n"| S2["n | oo | n: save"]
```

Notice that `no` is refused once here. In Approach 1 it was part of two complete cuttings.

Also notice that no box that was accepted ends without a "save" below it. A single letter is always a palindrome, so there is always a way to go on. **The search has no dead ends.** That is special: in most backtracking problems, a choice that looks good can still lead nowhere.

#### Algorithm

1. `cutFrom(start)`: if `start` is n, store a copy of `path`.
2. Otherwise, for each `end` from `start` to n − 1: check whether the part from `start` to `end` is a palindrome.
3. If it is: append it to `path`, call `cutFrom(end + 1)`, and remove it from `path`.
4. If not, try the next `end`. A longer piece may work again.

#### Why it is correct

- **Only valid cuttings:** each piece is checked before it is appended. Each piece starts where the last one ended. So a stored list covers the string from 0 to its end with palindromes.
- **None is missing:** take any valid cutting. Its first piece is a palindrome that starts at 0, so the loop tries it. Its second one starts right behind it, and so on.
- **None comes twice:** two different paths separate where they chose different ends for a piece. So their cut places differ.

The invariant: when `cutFrom(start)` begins, `path` holds palindromes that cover exactly the letters before `start`. When it returns, `path` is as it was.

#### Dry run

`s = "noon"`. The rows are in the order of the program.

| start | end | Part | What happens | `path` after |
|---|---|---|---|---|
| 0 | 0 | n | palindrome: take | n |
| 1 | 1 | o | take | n, o |
| 2 | 2 | o | take | n, o, o |
| 3 | 3 | n | take, end of the string: **save** | n, o, o, n |
| 3 | 3 | | undo `n` | n, o, o |
| 2 | 2 | | undo `o` | n, o |
| 2 | 3 | on | refused | n, o |
| 1 | 1 | | undo `o` | n |
| 1 | 2 | oo | take | n, oo |
| 3 | 3 | n | take, **save** | n, oo, n |
| 3 | 3 | | undo `n` | n, oo |
| 1 | 2 | | undo `oo` | n |
| 1 | 3 | oon | refused | n |
| 0 | 0 | | undo `n` | (empty) |
| 0 | 1 | no | refused | (empty) |
| 0 | 2 | noo | refused | (empty) |
| 0 | 3 | noon | take, **save** | noon |
| 0 | 3 | | undo `noon` | (empty) |

The refused `noo` does not end the loop. One letter more makes `noon`, which is fine.

#### Java code

```java title="Approach 2: choose the next piece, check it, go on"
import java.util.ArrayList;
import java.util.List;

class Solution {
    public List<List<String>> partition(String s) {
        List<List<String>> result = new ArrayList<>();
        cutFrom(s, 0, new ArrayList<>(), result);
        return result;
    }

    /** path holds palindromes that cover s[0 .. start - 1]. Cuts the rest in every way. */
    private static void cutFrom(String s, int start, List<String> path, List<List<String>> result) {
        if (start == s.length()) {
            result.add(new ArrayList<>(path));   // a copy: path keeps changing
            return;
        }
        for (int end = start; end < s.length(); end++) {
            if (isPalindrome(s, start, end)) {   // only a palindrome may be the next piece
                path.add(s.substring(start, end + 1));
                cutFrom(s, end + 1, path, result);
                path.remove(path.size() - 1);    // undo
            }
        }
    }

    private static boolean isPalindrome(String s, int lo, int hi) {
        while (lo < hi) {
            if (s.charAt(lo++) != s.charAt(hi--)) {
                return false;
            }
        }
        return true;
    }
}
```

#### Time complexity

**O(n · 2^n) in the worst case.** Here is where it comes from.

- **Calls:** there is one call for each way to cut a beginning of the string into palindromes. A beginning of length i can be cut in at most 2^(i − 1) ways. Added up for all lengths, that is at most 2^n calls. For 16 equal letters it is exactly 65,536.
- **Checks:** a call with r letters left makes r checks. Most calls have few letters left, so in total there are fewer than 2^n checks.
- **Storing:** copying the finished lists is the largest part. 16 equal letters give 32,768 lists with 278,528 pieces.

For strings with few palindromes it is much faster. I counted the calls for n = 16:

| String | Cuttings | Lists built, Approach 1 | Calls, Approach 2 |
|---|---|---|---|
| 16 times `a` | 32,768 | 32,768 | 65,536 |
| `abababababababab` | 987 | 32,768 | 2584 |
| `abcdefghhgfedcba` | 9 | 32,768 | 53 |
| `abcdefghijklmnop` | 1 | 32,768 | 17 |

#### Space complexity

**O(n) auxiliary space**: `path` has at most n pieces with n letters in total, and at most n + 1 calls are nested, 17 for n = 16. The returned lists are the output and are not counted.

#### The bridge to the next approach

> "Now I look at the check. For `noon`, the last `n` is tested twice, because two paths lead to it. For 16 equal letters there are 65,535 checks, but the string has only 16 · 17 / 2 = 136 different parts. So the same questions come again and again. And the answers depend on each other: `noon` is a palindrome because the outer letters are equal and `oo` is one. So I can answer all 136 questions in advance, short parts first, each with one comparison."

### Approach 3: The same search with a palindrome table (recommended)

#### What I say out loud

> "Before the search, I fill a table: `pal[i][j]` is true if the part from i to j is a palindrome. That holds if the two outer letters are equal, and the part inside is a palindrome or is empty. The inside starts one row further down, so I fill the rows from the bottom up. The search stays the same, but the check is now one lookup."

#### Intuition

Storing answers to small questions and building the larger ones from them is called **dynamic programming**. (See [[a11-2d-dp|2D DP]].)

The rule for one part of the string:

```text
  i               j
  n    o    o     n
  |    -------    |
  |    inside: pal[i + 1][j - 1] is already known
  equal?

pal[i][j] = outer letters equal  AND  (there is no inside
                                       OR the inside is a palindrome)
```

If j − i is 0 or 1, the part has one or two letters and there is no inside. The code tests this case on its own. From j − i = 2 on, the inside has at least one letter, and the table already knows about it.

The table for `noon`, rows filled from the bottom to the top:

```text
            j=0  j=1  j=2  j=3
             n    o    o    n
i=0  n       T    .    .    T     noon: outer equal, inside [1][2] = T
i=1  o            T    T    .     oo
i=2  o                 T    .
i=3  n                      T     filled first
```

Notice where `[0][3]` looks: one row down and one column to the left, at `[1][2]`. That row must be finished before. This is the reason for going upwards.

The search tree is the one from Approach 2. The trues in row i are the allowed ends for a piece that starts at i: 0 and 3 for start 0, 1 and 2 for start 1.

#### Algorithm

1. For i from n − 1 down to 0, and j from i to n − 1: set `pal[i][j]` with the rule above.
2. Search as in Approach 2, but ask the table instead of comparing letters.

#### Why it is correct

**The table:** a part with one letter is a palindrome. A part with two is one if both are equal. A longer part reads the same from both ends exactly if its outer letters are equal and the inside reads the same from both ends. The inside belongs to row i + 1, which was filled earlier. So every entry is right.

**The search** gets the same answers to its checks as before. So it finds the same cuttings.

**The 20-second version to say to the interviewer:**

> "I choose the pieces from left to right, and only palindromes. Any valid cutting is found, because its first piece is one of the ends I try, and the same holds for the rest. Two different paths cut at different places, so nothing comes twice. The table is correct because a part is a palindrome exactly if the outer letters match and the inside is one. I fill the rows from the bottom, so the inside is always known."

#### Dry run

`s = "noon"`. First the table, in the order in which the code fills it:

| i | j = i | j = i + 1 | j = i + 2 | j = i + 3 |
|---|---|---|---|---|
| 3 | n: true | | | |
| 2 | o: true | on: false | | |
| 1 | o: true | oo: true | oon: false | |
| 0 | n: true | no: false | noo: false | noon: equal, and `pal[1][2]` is true: true |

Then the search. It makes the same steps as in Approach 2:

| start | Allowed ends | `path` when it starts | Result |
|---|---|---|---|
| 0 | 0, 3 | (empty) | |
| 1 | 1, 2 | n | |
| 2 | 2 | n, o | |
| 3 | 3 | n, o, o | |
| 4 | | n, o, o, n | save, then undo three pieces |
| 3 | 3 | n, oo | the end 2 for start 1 |
| 4 | | n, oo, n | save, then undo all three pieces |
| 4 | | noon | save: the end 3 for start 0 |

These are all 8 calls.

#### Java code

```java title="Approach 3: the same search with a palindrome table (recommended)"
import java.util.ArrayList;
import java.util.List;

class Solution {
    public List<List<String>> partition(String s) {
        int n = s.length();
        boolean[][] pal = new boolean[n][n];     // pal[i][j]: s[i .. j] is a palindrome
        for (int i = n - 1; i >= 0; i--) {       // pal[i][j] needs pal[i + 1][j - 1], so go upwards
            for (int j = i; j < n; j++) {
                pal[i][j] = s.charAt(i) == s.charAt(j) && (j - i < 2 || pal[i + 1][j - 1]);
            }
        }
        List<List<String>> result = new ArrayList<>();
        cutFrom(s, 0, pal, new ArrayList<>(), result);
        return result;
    }

    /** path holds palindromes that cover s[0 .. start - 1]. Cuts the rest in every way. */
    private static void cutFrom(String s, int start, boolean[][] pal, List<String> path,
                                List<List<String>> result) {
        if (start == s.length()) {
            result.add(new ArrayList<>(path));   // a copy: path keeps changing
            return;
        }
        for (int end = start; end < s.length(); end++) {
            if (pal[start][end]) {               // only a palindrome may be the next piece
                path.add(s.substring(start, end + 1));
                cutFrom(s, end + 1, pal, path, result);
                path.remove(path.size() - 1);    // undo
            }
        }
    }
}
```

#### Time complexity

**O(n · 2^n) in the worst case**, the same bound as before. The table adds O(n²), 136 entries for n = 16.

What did the table save? I counted for 16 equal letters:

| | Without the table | With the table |
|---|---|---|
| Checks in the search | 65,535 | 65,535 |
| Letter comparisons for them | 43,682 | 136, to fill the table |
| Pieces copied into the result | 278,528 | 278,528 |

So the comparisons nearly vanish, but the copying stays, and it is the larger part. The table makes each check O(1) for sure. It does not change the bound. This is worth saying in the interview, because it is easy to assume otherwise.

#### Space complexity

**O(n²) auxiliary space** for the table, 256 flags for n = 16, plus O(n) for `path` and the nested calls.

### Alternative: Store the cuttings of every rest

Use this when you need the answers for all endings of the string anyway, or when someone asks what happens if you store the results of the calls.

#### What I say out loud

> "The cuttings of a rest don't depend on how I got there. So I compute them once for each start, from the back of the string to the front. For start i, I take every palindrome that begins there and put it in front of every cutting of what remains behind it."

#### Intuition

```text
s = noon

rest ""       [ ]                        one way: no pieces
rest n        n
rest on       o + (n)
rest oon      o + (o, n)      oo + (n)
rest noon     n + (o, o, n)   n + (oo, n)      noon + ( )
```

Notice that the cuttings of the rest `n` are used in two lines: behind `o` and behind `oo`. They are computed once.

Storing results of calls for later use is called **memoization**, or dynamic programming if you fill a table in a fixed order as here.

#### Algorithm

1. `ways.get(n)` holds one empty list: the empty rest has one cutting with no pieces.
2. For i from n − 1 down to 0, for each j from i: set `pal[i][j]`.
3. If it is true, take each cutting in `ways.get(j + 1)`, put the piece from i to j in front, and add the new list to `ways.get(i)`.
4. Return `ways.get(0)`.

#### Why it is correct

Each cutting of a rest has a first piece. That is a palindrome from i to some j. What follows is a cutting of the rest from j + 1, and all of these are already known, because j + 1 is larger than i. So step 3 forms every cutting once.

#### Dry run

| i | j | Piece | In front of | `ways.get(i)` after |
|---|---|---|---|---|
| 3 | 3 | n | the empty list | [n] |
| 2 | 2 | o | [n] | [o, n] |
| 1 | 1 | o | [o, n] | [o, o, n] |
| 1 | 2 | oo | [n] | [o, o, n], [oo, n] |
| 0 | 0 | n | both lists of rest 1 | [n, o, o, n], [n, oo, n] |
| 0 | 3 | noon | the empty list | [n, o, o, n], [n, oo, n], [noon] |

#### Java code

```java title="Alternative: store the cuttings of every rest"
import java.util.ArrayList;
import java.util.List;

class Solution {
    public List<List<String>> partition(String s) {
        int n = s.length();
        boolean[][] pal = new boolean[n][n];     // pal[i][j]: s[i .. j] is a palindrome
        List<List<List<String>>> ways = new ArrayList<>();
        for (int i = 0; i <= n; i++) {
            ways.add(new ArrayList<>());         // ways.get(i): all partitions of s[i ..]
        }
        ways.get(n).add(new ArrayList<>());      // the empty rest has one partition: no pieces
        for (int i = n - 1; i >= 0; i--) {
            for (int j = i; j < n; j++) {
                pal[i][j] = s.charAt(i) == s.charAt(j) && (j - i < 2 || pal[i + 1][j - 1]);
                if (!pal[i][j]) {
                    continue;
                }
                String piece = s.substring(i, j + 1);
                for (List<String> rest : ways.get(j + 1)) {
                    List<String> whole = new ArrayList<>();
                    whole.add(piece);
                    whole.addAll(rest);
                    ways.get(i).add(whole);
                }
            }
        }
        return ways.get(0);
    }
}
```

#### Time complexity

**O(n · 2^n) in the worst case.** For 16 equal letters it builds 65,535 lists with 524,288 pieces in total. The search stores 278,528. So in the worst case, saving calls costs more copying. What it does save are strings: it creates 136 substrings, and the search creates 65,535.

#### Space complexity

**O(n · 2^n) auxiliary space** in the worst case: the cuttings of all shorter rests are kept, 32,767 lists for 16 equal letters. The search needs only O(n²).

## 5. Comparison table

n is the length of the string. There is no hashing and no randomness. "Expected" is the time for the worst string as well. The table under Approach 2 shows how much faster the search is for strings with few palindromes.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Try every combination of cuts | O(n · 2^n), for every string | O(n · 2^n) | O(n) |
| 2. Choose the next piece, check it | O(n · 2^n), less with few palindromes | O(n · 2^n) | O(n) |
| 3. Search with a palindrome table | O(n · 2^n), less with few palindromes | O(n · 2^n) | O(n²) |
| Alternative: store the cuttings of every rest | O(n · 2^n), less with few palindromes | O(n · 2^n) | O(n · 2^n) |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Try every combination of cuts | No recursion, no undo | Builds 2^(n − 1) lists even if one is valid | To test the others |
| 2. Choose the next piece, check it | Short; finds bad pieces at once | Compares the same letters many times | A complete answer; write this first |
| 3. Search with a palindrome table | Every check is one lookup | A table to fill in the right order | The answer, if time allows the extra lines |
| Alternative: store the cuttings of every rest | Each rest is solved once; few strings are created | Keeps many lists that are not part of the answer | When the answers for the rests are needed too |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** write Approach 2 first, then add the table and present Approach 3. The step is small: a few lines before the search, and one changed condition.

**Is it optimal?** For the worst case, yes, up to a constant factor. 16 equal letters have 2^15 cuttings with 17 · 2^14 pieces in total, and the answer must contain them.

**What to be honest about:** the table does not improve the bound. It removes repeated comparisons, and they were not the largest part of the work. Approach 2 alone is a good answer if the time is short.

**When to stop:** after Approach 3 is traced. Storing cuttings for every rest uses more memory and does not make the worst case better.

## 7. Interview script: code it and test it

### What I say while coding

> "First the table. The row i goes from n − 1 down to 0, because each entry looks into row i + 1. The column j starts at i."

> "The condition: outer letters equal, and either j − i is less than 2, or the inside is a palindrome. The short test must come first. For j = i = n − 1, the inside would be row n, which doesn't exist."

> "Then the search with `start`. If `start` is n, I store a copy of `path`."

> "The loop goes over `end`, and `end` belongs to the piece. So the substring goes to `end + 1`, because Java leaves out the second index. And the next piece starts at `end + 1` too."

> "After the call I remove the last piece. If a part isn't a palindrome, I go on with the loop. I don't stop it."

### Testing out loud

**Normal case, `noon`:** the table allows the ends 0 and 3 for start 0, 1 and 2 for start 1. The search saves n o o n, n oo n and noon. Correct.

**One letter, `a`:** the table has one entry, true. Start 0 takes `a`, start 1 is the end: save. Result `[["a"]]`. Correct.

**No longer palindrome, `abc`:** only the diagonal of the table is true. Each call has one allowed end. One path: a, b, c. Correct.

**All equal, `aaa`:** every entry is true. The search saves a a a, a aa, aa a, aaa. That is 2^2 = 4. For 16 letters it is 32,768, with 17 nested calls. Correct.

**Odd length, `aba`:** `pal[0][2]` has equal outer letters and looks at `pal[1][1]`, which is true. The results are a b a and aba. Correct.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 2–3 min | Single letters, order of the pieces, size |
| Example | 3 min | `noon` by hand, first piece by first piece |
| Simple version in words | 2 min | All combinations of cuts, 2^(n − 1) |
| The search | 4 min | Draw the first two levels, name `start` and `path` |
| Code the search | 6–7 min | With a separate palindrome check |
| Trace | 4 min | `noon` until the first undo |
| Add the table | 5 min | The rule, the direction of the rows |
| Challenges and follow-ups | the rest, about 15 min | Bounds, counting only, fewest cuts |

**Where the time should go:** the search. It has to work before you think about the table.

**If you get stuck:**

1. Ask only about the first piece. Write down the allowed ones for `noon`. The loop over `end` is that list.
2. If you mix up indices, write next to the code: "the piece is start … end, both included".
3. If the table confuses you, leave it out. Use the check with two pointers and say what you would improve.
4. If results are missing, check whether your loop stops at the first part that is not a palindrome.

## 9. Interviewer challenges

### About correctness

#### Can your search run into a dead end?

**What they are testing:** whether you know the structure of your own search.

**How to reason:** ask whether, from any start, there is always at least one allowed piece.

**What I say:** "No. One letter is always a palindrome. So from every start I can finish with single letters. Every call I make leads to at least one result. The number of calls is at most n times the number of results, plus the first call."

**Nuance:** for this reason, a clever early stop is not possible here. Refusing bad pieces is all there is to save. With an extra rule, such as "at most three pieces", dead ends appear, and it pays to look ahead.

#### Why do you fill the table from the last row upwards?

**What they are testing:** whether you see which entry depends on which.

**How to reason:** write down what `pal[i][j]` reads.

**What I say:** "`pal[i][j]` reads `pal[i + 1][j - 1]`, one row below. So that row has to be complete. If I go from the top down, I read entries that are still false. For `noon`, the entry for the whole word would then be false, and the result `noon` would be missing."

**Nuance:** I ran it: the wrong order returns only `[[n, o, o, n], [n, oo, n]]`. For `aab` the result is still right, because there no entry needs a longer inside. Filling by length, from short to long, also works.

### About complexity

#### What exactly does the table improve?

**What they are testing:** whether you check a claim, or repeat what everybody says.

**How to reason:** compare the cost of all checks with the cost of the output.

**What I say:** "Each check becomes one lookup. But the worst case stays O(n · 2^n). Long checks are rare: only calls near the start of the string have many letters left, and there are few of those calls. For 16 equal letters, all checks together compared 43,682 pairs of letters. Copying the results moves 278,528 pieces."

**Nuance:** the table is still a good step. It answers a repeated question once, and the same table solves the follow-ups about counting and about the fewest cuts.

#### Why not store the results for every start?

**What they are testing:** whether you know when storing results helps.

**How to reason:** ask what is saved, and what must still be done with a stored result.

**What I say:** "The rest from a given start is solved only once then. But each stored cutting still has to be copied behind every beginning. The output is that large, whatever I do. In the worst case I even copy more, and I need memory for all the shorter rests. If only a number per start were needed, storing would change everything."

**Nuance:** that is the difference between listing and counting. Counting with stored results takes O(n²). Listing cannot be faster than its output.

## 10. Follow-up questions the interviewer might ask

**"Return only the number of cuttings."**
Let `count[i]` be the number for the rest from i, with `count[n] = 1`. It is the sum of `count[j + 1]` over all j where the part from i to j is a palindrome. O(n²) time and memory, also for long strings. The number itself can be huge, up to 2^(n − 1).

**"Return the fewest cuts."**
The same idea with a minimum: `cuts[i]` is 1 plus the smallest `cuts[j + 1]` for an allowed piece, or 0 if the whole rest is a palindrome. O(n²) time and memory with the table.

**"The cutting may have at most k pieces."**
Stop when `path` has k pieces and the string is not finished. To avoid dead ends, compute first the fewest pieces for each rest, as in the question before. Then refuse a piece if the pieces so far plus this minimum exceed k. The worst case stays O(n · 2^n), plus O(n²) for the preparation.

**"The pieces must be words from a dictionary."**
Exchange the check: ask a set of words instead of the table. Now dead ends are possible, so it helps to compute first which rests can be cut at all. That is [[nc-word-break-ii|Word Break II]]. The worst case is still about 2^n results.

**"Your search creates the same substring many times. Can you avoid that?"**
Create each allowed piece once and keep it in a second table beside `pal`. The lists then share the strings, which is safe because strings cannot be changed in Java. At most 136 strings instead of 65,535 for n = 16, for O(n³) letters of extra memory at most.

**"Count all parts of the string that are palindromes."**
Count the trues in the table: O(n²) time and memory. With a search from every middle outwards, the memory drops to O(1). See [[nc-palindromic-substrings|Palindromic Substrings]].

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Always taking the longest palindrome first and stopping there.** That finds one cutting. The question asks for all.
- **Stopping the loop at the first part that is not a palindrome.** `ab` is none, but `aba` is.
- **Expecting a better worst case from the table.** The size of the output decides.

### Implementation mistakes

Every result below comes from running the mistake.

> [!MISTAKE] `break` instead of going on
> If the loop ends at the first part that is not a palindrome, `noon` returns `[[n, o, o, n], [n, oo, n]]`, and `aba` returns `[[a, b, a]]`. For `aab` the result is right, so Example 1 does not show the bug.

> [!MISTAKE] Going on at the wrong place
> Calling the method with `start + 1` instead of `end + 1` returns `[[a, a, b], [aa, a, b]]` for `aab`. The second list has four letters.

> [!MISTAKE] Filling the table from the top row down
> `aba` returns only `[[a, b, a]]`, because the entry for the inside is not known yet.

- **`substring(start, end)`** leaves out the last letter of each piece: for `noon`, the third list is `[noo]`, and single letters become empty strings.
- **No special case for short parts:** the program ends with an `ArrayIndexOutOfBoundsException`. With `j == i` as the only special case, `noon` returns only the cutting into single letters.
- **Storing `path` without a copy:** `aab` returns `[[], []]`.
- **Forgetting the undo:** `aab` returns `[[a, a, b], [a, a, b, aa, b]]`.
- **Counting masks up to 2^n** in Approach 1: every cutting comes twice.
- **Checking only the outer letters:** `abca` gets the wrong extra result `[abca]`. `aab`, `noon` and `aba` do not show it.

## 12. Pattern recognition

**The pattern:** cut a sequence into valid pieces. Choose the next piece, check it, and solve the rest in the same way.

**Signals in the problem statement:**

- "Partition", "split" or "cut" a string, and every piece has to fulfil a rule.
- "Return all possible": backtracking. "How many" or "the fewest": store one number per start instead.
- A length of about 16 or 20: a hint that 2^n is acceptable.

**Related problems in this list:**

- [[nc-word-break-ii|Word Break II]]: the same search, with a dictionary instead of palindromes.
- [[nc-decode-ways|Decode Ways]]: counts the ways to cut, so one number per start is enough.
- [[nc-longest-palindromic-substring|Longest Palindromic Substring]]: uses the same table, or a search from the middle.
- [[nc-subsets|Subsets]]: also one yes/no decision per position. Here the gaps are the positions.
- [[nc-combination-sum|Combination Sum]]: also a loop over the next choice with a list, a call and an undo.

**Takeaway:** when a string has to be cut, think about the first piece only. What is left is the same problem with a later start.

## 13. 60-second revision card

**Key insight:** choose the next piece, but only if it is a palindrome, and then solve the rest from `end + 1`. A table answers "is this part a palindrome?" in one step.

**Invariant:** `path` holds palindromes that cover exactly the letters before `start`.

**Complexity:** O(n · 2^n) time in the worst case, which is the size of the output for equal letters. O(n²) auxiliary space for the table, O(n) without it. 16 equal letters: 32,768 cuttings, 65,536 calls.

**Code skeleton:**

```java title="Palindrome Partitioning with a table"
import java.util.ArrayList;
import java.util.List;

class Solution {
    public List<List<String>> partition(String s) {
        int n = s.length();
        boolean[][] pal = new boolean[n][n];
        for (int i = n - 1; i >= 0; i--)
            for (int j = i; j < n; j++)
                pal[i][j] = s.charAt(i) == s.charAt(j) && (j - i < 2 || pal[i + 1][j - 1]);
        List<List<String>> result = new ArrayList<>();
        cutFrom(s, 0, pal, new ArrayList<>(), result);
        return result;
    }

    static void cutFrom(String s, int start, boolean[][] pal, List<String> path, List<List<String>> result) {
        if (start == s.length()) {
            result.add(new ArrayList<>(path));
            return;
        }
        for (int end = start; end < s.length(); end++) {
            if (!pal[start][end]) continue;
            path.add(s.substring(start, end + 1));
            cutFrom(s, end + 1, pal, path, result);
            path.remove(path.size() - 1);
        }
    }
}
```

**Main traps:**

- Fill the rows from the bottom up.
- Test j − i < 2 before you look inside.
- Go on with the loop after a part that is not a palindrome.
- `substring` and the next start both use `end + 1`.

**What to say in one breath:** "The method gets the start of the next piece and tries every end. If the part is a palindrome, I append it, go on behind it, and remove it again. At the end of the string I store a copy. Single letters are always allowed, so there are no dead ends. A table filled from the bottom row up makes each check one lookup. With equal letters there are 2^(n − 1) results, so the time is O(n · 2^n)."
