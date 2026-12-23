---
problemId: nc-longest-palindromic-substring
title: Longest Palindromic Substring
source: neetcode
sourceUrl: https://leetcode.com/problems/longest-palindromic-substring/
difficulty: medium
patterns: [1d-dp, dynamic-programming, string, two-pointers, palindrome, manacher]
relatedLessons: [a11-2d-dp, a2-two-pointers, a2-array-string-traversal, a1-strings-stringbuilder, a14-complexity-in-interview]
companies: []
timeToSolve: 30
---

## 1. Problem restatement

You get a string `s`. Find a piece of neighbouring characters that reads the same forwards and backwards, and that is as long as possible. Return this piece. If several pieces share the greatest length, any of them is accepted.

**Example 1** (a LeetCode example)

- Input: `s = "babad"`
- Output: `"bab"`
- Why: `bab` and `aba` both read the same in both directions, and nothing longer does. `"aba"` is also accepted.

**Example 2** (a LeetCode example)

- Input: `s = "cbbd"`
- Output: `"bb"`
- Why: it has an even length, so no character stands in its middle.

**What the problem statement guarantees**

- 1 ≤ length of `s` ≤ 1000.
- `s` contains only digits and English letters.

## 2. Practice first: try it before reading on

If you have not solved this yet, stop here and try. This is a very common interview question. A correct solution is not hard to find, but the indices at the end cost many people time.

**How to practise**

1. Set a timer for 30 minutes and talk out loud.
2. Find the longest palindromes in `"babad"`, `"cbbd"` and `"abaaba"` by hand. How did your eyes find them?
3. Write a first solution that you are sure about, and estimate its time for 1000 characters.
4. Find out which comparisons it repeats, and improve it.
5. Check the start and the end of your returned piece with a palindrome at the very beginning of the string, and with one at the very end.

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> Suppose you look for the longest palindrome around one fixed place. In which direction would you compare: from the outside to the inside, or from the inside to the outside?

> [!HINT] Hint 2: the kind of tool you need
> A palindrome is fixed by its middle and its length. There are only about 2n possible middles. For each one, two pointers can find the greatest length.

> [!HINT] Hint 3: almost the whole plan
> For each letter and for each gap between two letters, put one pointer on the left and one on the right. Move them apart as long as both characters exist and are equal. When the loop ends, both pointers are one step too far. So the length is right − left − 1, and the piece starts at left + 1. Keep the best start and length, and cut the piece out once at the end.

**Check yourself before revealing the walkthrough**

- [ ] `"babad"` gives `"bab"` or `"aba"`
- [ ] `"cbbd"` gives `"bb"`
- [ ] `"abaaba"` gives the whole string
- [ ] `"ac"` gives one character, not an empty string
- [ ] I can say how many characters are compared at most for n = 1000

## 3. Interview script: understand the problem (≈3 min)

**Me:** I look for the longest palindrome in `s`, and it has to be a contiguous piece?

**Interviewer:** Yes. No letters may be skipped.

**Me:** `babad` has two of length 3. Which one do I return?

**Interviewer:** Either one.

**Me:** Are capital letters different from small ones? Is `Aa` a palindrome?

**Interviewer:** Compare the characters as they are. `Aa` is not a palindrome.

**Me:** And there's always an answer, since one character alone is a palindrome. Let me look at `babad` by hand. I put my finger on each place and look to both sides.

```text
b a b a d
^               b            border on the left
  ^           b a b          border on the left
    ^           a b a        next pair: b and d differ
      ^           a          b and d differ
        ^           d        border on the right
```

**Me:** From each place I walked outwards until something stopped me: a border or a difference. The longest have length 3. For `cbbd` I'd have to put my finger between the two `b`.

**Interviewer:** You already have a plan, it seems.

**Me:** I have a feeling. Let me first write down the direct way, so that I can say what this plan saves.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| 1 ≤ length ≤ 1000 | About 500,000 pieces. A quadratic solution is fast. A cubic one is on the edge. |
| Only digits and English letters | Characters such as `#` never occur in `s`. That will be useful for a separator, even though it isn't strictly needed. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| Any longest piece is fine | I keep the first one I find, and replace it only by a longer one. |
| `A` and `a` are different | No conversion, a direct comparison of characters. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| I return the text, not the positions | I keep start and length while searching, and cut out the text once. |
| An empty input does not occur | The statement says at least one character. My code would return `""` for it. |

### Edge cases I will keep in mind

- One character: `"a"`.
- Two different characters: `"ac"`.
- An even length: `"cbbd"`.
- The whole string is the answer, although no piece with one character less is a palindrome: `"abaaba"`.
- Capital and small letters: `"Aa"`.
- 1000 equal characters.

## 4. Think out loud: from first idea to best solution

> "The direct way checks each piece. It repeats comparisons, because a long palindrome contains shorter ones. I can store results for short pieces and build long ones from them, sorted by length. Or I can walk outwards from each middle, which does the same without a table. That's the version I'd write. Beyond that there's a linear algorithm. It uses the fact that the right half of a palindrome is a copy of the left half."

### Approach 1: Check every piece

#### What I say out loud

> "I go through all starts and ends. If a piece is longer than the best one so far, I check it with two pointers from the outside to the inside. If it's a palindrome, it becomes the new best."

#### Intuition

It is the definition as a program. The only small improvement is the order of the questions: "is it longer?" costs one step, "is it a palindrome?" costs many. So I ask the cheap question first.

#### Algorithm

1. Remember `bestStart` and `bestLength`, both 0 at first.
2. For each `start` and each `end` from `start` on: if the piece is longer than `bestLength` and is a palindrome, store it.
3. Return the piece that was stored.

#### Why it is correct

- Only pieces that passed the check are stored, so the result is a palindrome.
- Every piece is looked at. One that is skipped is not longer than a palindrome I have already.
- The first piece has one character and passes. So the result is never empty.

#### Dry run

`"babad"`. The table shows only the pieces that are longer than the best one.

| `start` | `end` | Piece | Palindrome? | Best after |
|---|---|---|---|---|
| 0 | 0 | `b` | yes | `b` |
| 0 | 1 | `ba` | no | `b` |
| 0 | 2 | `bab` | yes | `bab` |
| 0 | 3 | `baba` | no | `bab` |
| 0 | 4 | `babad` | no | `bab` |
| 1 | 4 | `abad` | no | `bab` |

For `start` = 1 the piece `aba` is skipped, since it is not longer than `bab`. After 5 comparisons of characters the result is `bab`.

#### Java code

```java title="Approach 1: check every piece"
class Solution {
    public String longestPalindrome(String s) {
        int bestStart = 0, bestLength = 0;
        for (int start = 0; start < s.length(); start++) {
            for (int end = start; end < s.length(); end++) {
                int length = end - start + 1;
                if (length > bestLength && isPalindrome(s, start, end)) {
                    bestStart = start;
                    bestLength = length;
                }
            }
        }
        return s.substring(bestStart, bestStart + bestLength);
    }

    private static boolean isPalindrome(String s, int left, int right) {
        while (left < right) {
            if (s.charAt(left++) != s.charAt(right--)) return false;
        }
        return true;
    }
}
```

#### Time complexity

**O(n³)** in the worst case, for n characters: n(n + 1)/2 pieces with up to n/2 comparisons each.

A string of equal letters is not the bad case here, because the best length grows quickly and most pieces are skipped. A bad case is a string that looks symmetric from the outside and breaks in the middle, such as 499 times `a`, then `bc`, then 499 times `a`. For it I counted 31,468,627 comparisons. That is still less than a second at a rough 10^8 simple steps per second, but it grows eightfold when n doubles.

#### Space complexity

**O(1)** besides the returned text.

#### The bridge to the next approach

> "In the bad case I compare the same outer letters for hundreds of pieces that lie inside each other, and I find the difference in the middle each time again. If I already knew that the inside is no palindrome, I could stop after one lookup. So I should know the short pieces before the long ones."

### Approach 2: A table, filled by length

#### What I say out loud

> "`pal[start][end]` says whether this piece is a palindrome. I fill it by length: first all pieces with 1 character, then 2, then 3, and so on. A piece is a palindrome if its outer characters are equal and the inside is one. The inside is two characters shorter, so it's done already. The last palindrome that is longer than the best so far is the answer."

#### Intuition

For `"babad"`, with the round in which each palindrome is found:

```text
length 1     b    a    b    a    d
length 2     (none)
length 3     bab = b + a + b         aba = a + b + a
                      ^                       ^
                      inside: length 1, known since the first round
length 4     (none)
length 5     babad: b and d differ, the inside is not even looked at
```

Notice that length 2 has no palindrome, but length 3 has two. Odd and even lengths are two separate families, because the inside is always two shorter. So "nothing found for this length" is no reason to stop.

The page [[nc-palindromic-substrings|Palindromic Substrings]] fills the same table in another order, row by row from the bottom. Both orders work, since both have the inside ready. Going by length fits this question, because the longest piece comes last.

#### Algorithm

1. Make a boolean table with n rows and n columns.
2. For each `length` from 1 to n and each `start` with `start + length ≤ n`: let `end = start + length - 1`.
3. If the outer characters are equal and (`length` is at most 2, or `pal[start + 1][end - 1]` is true), mark the piece.
4. If a marked piece is longer than the best so far, store it.
5. Return the best piece.

#### Why it is correct

**Invariant:** when the round for `length` begins, all entries for shorter pieces are right.

- With 1 or 2 characters there is no inside, so equal outer characters are enough.
- For longer pieces the rule uses the entry of the inside, which has `length - 2` characters.
- Every piece gets its entry, so the longest palindrome is found in the round of its length.

#### Dry run

`"babad"`.

| `length` | Pieces marked | Best after |
|---|---|---|
| 1 | 0: `b`, 1: `a`, 2: `b`, 3: `a`, 4: `d` | `b` |
| 2 | none | `b` |
| 3 | 0 to 2: `bab`, 1 to 3: `aba` | `bab` |
| 4 | none | `bab` |
| 5 | none | `bab` |

15 entries are looked at. `aba` does not replace `bab`, because it is not longer.

#### Java code

```java title="Approach 2: a table, filled by length"
class Solution {
    public String longestPalindrome(String s) {
        int n = s.length();
        boolean[][] pal = new boolean[n][n];                // pal[a][b] = s[a..b] is a palindrome
        int bestStart = 0, bestLength = 0;
        for (int length = 1; length <= n; length++) {       // short pieces first
            for (int start = 0; start + length <= n; start++) {
                int end = start + length - 1;
                if (s.charAt(start) == s.charAt(end)
                        && (length <= 2 || pal[start + 1][end - 1])) {
                    pal[start][end] = true;
                    if (length > bestLength) {
                        bestStart = start;
                        bestLength = length;
                    }
                }
            }
        }
        return s.substring(bestStart, bestStart + bestLength);
    }
}
```

#### Time complexity

**O(n²)**: n(n + 1)/2 entries with constant work. For n = 1000 that is 500,500 entries, for every input.

#### Space complexity

**O(n²)**: 10^6 booleans for n = 1000, about 1 MB, since a Java `boolean[]` usually takes one byte per entry. For n = 100,000 it would be about 10 GB.

#### The bridge to the next approach

> "The time is fine. The memory is large for what I need: one start and one length. The table is used only to ask about the inside. But if I start with the inside and go outwards, I know the answer without asking. So I fix the middle and let the length grow."

### Approach 3: Walk outwards from every middle (recommended)

#### What I say out loud

> "There are 2n − 1 middles: n characters and n − 1 gaps. From each one I move two pointers apart while the characters are equal. When they stop, the piece between them is the longest palindrome with this middle. I keep the best."

#### Intuition

This is what I did with my finger in section 3. To have one loop for characters and gaps, I number the middles from 0 to 2n − 2.

```text
s            c     b     b     d
middle       0  1  2  3  4  5  6

middle 3:    left  = 3 / 2         = 1
             right = left + 3 % 2  = 2
```

Notice that even numbers are characters: there `left` and `right` start at the same place. Odd numbers are gaps: there `right` starts one place further.

The part that causes the most mistakes comes after the loop. Here is the end of the walk from middle 3 of `cbbd`:

```text
index          0     1     2     3
               c     b     b     d
               ^                 ^
             left              right        c and d differ, stop

the palindrome lies strictly between the pointers:
start  = left + 1          = 1
length = right - left - 1  = 2
```

Both pointers have moved one step too far, because the loop ends at the first pair that does not fit.

#### Algorithm

1. For each `middle` from 0 to 2n − 2: `left = middle / 2`, `right = left + middle % 2`.
2. While both are inside the string and the characters are equal, move `left` down and `right` up.
3. The palindrome has the length `right - left - 1` and starts at `left + 1`. If it is longer than the best, store it.
4. Return the best piece.

#### Why it is correct

- **The result of one walk is right:** the inside of a palindrome is a palindrome with the same middle. So for one middle, the lengths that work have no holes. The walk stops at the first length that fails, and no longer one can work.
- **Nothing is missed:** each palindrome has one middle, a character or a gap, and all are tried. So the longest palindrome is found in the walk of its middle.
- **A gap with different neighbours** gives the length `right - left - 1` = 0. This never replaces the best.

**The 20-second version to say to the interviewer:**

> "Every palindrome has a middle, a character or a gap between two. From each of the 2n − 1 middles I walk outwards while the characters match. The first mismatch ends it, because every longer piece would contain this mismatch. I keep the longest piece. That's quadratic in the worst case with constant extra memory."

#### Dry run

`"babad"`.

| `middle` | Starts at `left`, `right` | Stops at `left`, `right` | Reason | Length | Best after |
|---|---|---|---|---|---|
| 0 | 0, 0 | −1, 1 | border | 1 | `b` |
| 1 | 0, 1 | 0, 1 | `b` ≠ `a` | 0 | `b` |
| 2 | 1, 1 | −1, 3 | border | 3 | `bab` |
| 3 | 1, 2 | 1, 2 | `a` ≠ `b` | 0 | `bab` |
| 4 | 2, 2 | 0, 4 | `b` ≠ `d` | 3 | `bab` |
| 5 | 2, 3 | 2, 3 | `b` ≠ `a` | 0 | `bab` |
| 6 | 3, 3 | 2, 4 | `b` ≠ `d` | 1 | `bab` |
| 7 | 3, 4 | 3, 4 | `a` ≠ `d` | 0 | `bab` |
| 8 | 4, 4 | 3, 5 | border | 1 | `bab` |

It returns `bab`, after 13 comparisons. Middle 4 finds `aba`, which has the same length and is not stored.

#### Java code

```java title="Approach 3: walk outwards from every middle (recommended)"
class Solution {
    public String longestPalindrome(String s) {
        int bestStart = 0, bestLength = 0;
        for (int middle = 0; middle < 2 * s.length() - 1; middle++) {
            int left = middle / 2;                          // even: a character, odd: a gap
            int right = left + middle % 2;
            while (left >= 0 && right < s.length() && s.charAt(left) == s.charAt(right)) {
                left--;
                right++;
            }
            int length = right - left - 1;                  // both pointers are one step too far
            if (length > bestLength) {
                bestStart = left + 1;
                bestLength = length;
            }
        }
        return s.substring(bestStart, bestStart + bestLength);
    }
}
```

#### Time complexity

**O(n²)** in the worst case: 2n − 1 middles, and at most about n/2 steps from each. For 1000 equal characters I counted 500,500 comparisons. On a string with few palindromes most walks end at once. For the alphabet repeated up to 1000 letters it was 2,997 comparisons.

#### Space complexity

**O(1)** besides the returned text. `substring` is called once.

#### The bridge to the next approach

> "In a string like `aaaa…` each middle walks almost to the border, and all of them read the same characters again. When I'm at a middle on the right, I've already seen this area as part of a large palindrome. Its right half is the mirror image of its left half. So whatever I found out on the left should tell me something about the right."

### Approach 4: Use the mirror inside a known palindrome (Manacher's algorithm, fastest)

#### What I say out loud

> "I go through the middles from left to right and store the radius of each. I always remember the palindrome that reaches furthest to the right. If my new middle is inside it, I look up the radius of the mirrored middle. That's my starting value, but only as far as the border of the big palindrome. From there I compare characters as before. Since the border only moves to the right, all comparisons together are linear."

#### Intuition

**Step 1: one kind of middle.** To avoid two cases, I put a separator between all characters, and also at both ends. Now every palindrome has a character in its middle, a letter or a `#`.

```text
s          b   a   b   a   d
t        # b # a # b # a # d #
index    0 1 2 3 4 5 6 7 8 9 10
R        0 1 0 3 0 3 0 1 0 1 0
```

`R[i]` is the **radius**: how many steps I can go from i to both sides in `t`. Notice `R[3] = 3`. The palindrome around index 3 is `#b#a#b#`, from index 0 to 6. Without the separators it is `bab`, with 3 letters. So the radius in `t` is the length in `s`. And its start in `s` is `(i - R[i]) / 2`, here 0.

**Step 2: the mirror.** Suppose I know the palindrome around `middle`, and it reaches to `right`. I come to an index i inside it. Its mirror image is `2 * middle - i`, equally far from `middle` on the other side.

```text
index        0 1 2 3 4 5 6 7 8 9 10
t            # b # a # b # a # d #
                 |-----+-----|            known: middle = 5, right = 8
                   ^       ^
              mirror = 3   i = 7          room = right - i = 1
```

The part from 2 to 8 reads the same in both directions. So what I see around 7 is what I saw around 3, in reverse, as long as I stay between 2 and 8. `R[3]` is 3, but only 1 step of it stays inside. So I know for sure: `R[7]` is at least 1. About index 9 the mirror says nothing.

**Step 3: three cases.** The room is the distance from i to `right`.

```mermaid title="Where the starting radius for index i comes from"
flowchart TD
    A{"i < right?"} -->|no| B["start with 0, compare characters"]
    A -->|yes| C{"R[mirror] against room"}
    C -->|smaller| D["R[i] = R[mirror]: the next comparison fails"]
    C -->|larger| E["R[i] = room: no step beyond right"]
    C -->|equal| F["start with room, compare beyond right"]
```

Notice that the first two "yes" cases are finished. Only in the case "equal", or outside, does the walk get further. In the code all three are one line: start with the smaller of the two numbers and try to go on.

Why can "larger" not grow? Call the characters next to the big palindrome x (before it) and y (after it). In the example, x is `b` at index 1 and y is `d` at index 9. The walk around the mirror went past the left border, so it matched x with some character inside. The walk around i would have to match y with the mirror image of that character, which is the same letter. Then x and y would be equal, and the big palindrome would have been one step longer. But it was as long as possible.

#### Algorithm

1. Build `t`: `#`, then each character of `s` followed by `#`.
2. Keep `middle` and `right`, both 0 at first, and `best`, the index with the greatest radius.
3. For each index i of `t`: `r = 0`. If `i < right`, set `r = min(R[2 * middle - i], right - i)`.
4. While the characters at `i - r - 1` and `i + r + 1` exist and are equal, increase r.
5. Store `R[i] = r`. If `i + r > right`, set `middle = i` and `right = i + r`. If r is greater than `R[best]`, set `best = i`.
6. The answer starts at `(best - R[best]) / 2` in `s` and has the length `R[best]`.

#### Why it is correct

- **The starting value is never too large.** The first `min(…)` steps around i lie inside the known palindrome. They are the mirror image of steps that matched on the left.
- **The final value is the true radius.** The loop goes on until a comparison fails or the border is reached, as in Approach 3.
- **The way back to `s` is right.** A longest walk in `t` always ends on a `#`, because the separators match each other: whenever two letters match, the next pair is `#` and `#`. So a palindrome of radius r covers r letters and r + 1 separators, and `i - r` is an even index. The letter after it has the index `(i - r) / 2` in `s`.

#### Dry run

`"babad"`, so `t` = `#b#a#b#a#d#`.

| i | `t[i]` | Mirror and room | Start r | `R[i]` | `middle`, `right` after | What happened |
|---|---|---|---|---|---|---|
| 0 | `#` | outside | 0 | 0 | 0, 0 | border |
| 1 | `b` | outside | 0 | 1 | 1, 2 | one match, border |
| 2 | `#` | outside | 0 | 0 | 1, 2 | `b` ≠ `a` |
| 3 | `a` | outside | 0 | 3 | 3, 6 | three matches, border |
| 4 | `#` | `R[2]` = 0, room 2 | 0 | 0 | 3, 6 | smaller: `a` ≠ `b` |
| 5 | `b` | `R[1]` = 1, room 1 | 1 | 3 | 5, 8 | equal: two more matches (`a` and `#`), then `b` ≠ `d` |
| 6 | `#` | `R[4]` = 0, room 2 | 0 | 0 | 5, 8 | smaller: `b` ≠ `a` |
| 7 | `a` | `R[3]` = 3, room 1 | 1 | 1 | 5, 8 | larger: cut to 1, `b` ≠ `d` |
| 8 | `#` | outside | 0 | 0 | 5, 8 | `a` ≠ `d` |
| 9 | `d` | outside | 0 | 1 | 9, 10 | one match, border |
| 10 | `#` | outside | 0 | 0 | 9, 10 | border |

The greatest radius is 3, first at `best` = 3. The start is (3 − 3) / 2 = 0, the length 3: `bab`.

#### Java code

```java title="Approach 4: use the mirror inside a known palindrome (Manacher)"
class Solution {
    public String longestPalindrome(String s) {
        StringBuilder sb = new StringBuilder("#");
        for (int i = 0; i < s.length(); i++) sb.append(s.charAt(i)).append('#');
        String t = sb.toString();                           // abc -> #a#b#c#

        int[] radius = new int[t.length()];                 // steps to both sides = length in s
        int middle = 0, right = 0;                          // the palindrome that reaches furthest right
        int best = 0;
        for (int i = 0; i < t.length(); i++) {
            int r = 0;
            if (i < right) r = Math.min(radius[2 * middle - i], right - i);
            while (i - r - 1 >= 0 && i + r + 1 < t.length()
                    && t.charAt(i - r - 1) == t.charAt(i + r + 1)) {
                r++;
            }
            radius[i] = r;
            if (i + r > right) {
                middle = i;
                right = i + r;
            }
            if (r > radius[best]) best = i;
        }
        int start = (best - radius[best]) / 2;
        return s.substring(start, start + radius[best]);
    }
}
```

#### Time complexity

**O(n).** There is a loop inside a loop, so this needs a reason. `t` has 2n + 1 characters.

- A comparison that **matches** always reads a character to the right of `right`: either i is not inside, or the walk starts at the border. Afterwards `right` moves to this character. `right` only grows, from 0 to at most 2n. So there are at most 2n matches in the whole run.
- A comparison that **fails** ends the walk. So there is at most one per index, 2n + 1 in total.

Together at most 4n + 1 comparisons. For 1000 equal characters I counted 1,999, where Approach 3 needs 500,500.

#### Space complexity

**O(n)**: the string `t` and the array `radius`, each with 2n + 1 entries. For n = 1000 that is about 2,000 characters and 2,000 numbers.

## 5. Comparison table

n = the length of the string. No approach depends on chance. The returned text is not counted as space.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Check every piece | O(n³) | O(n³) | O(1) |
| 2. A table, filled by length | O(n²) | O(n²) | O(n²) |
| 3. Walk outwards from every middle | O(n²) | O(n²) | O(1) |
| 4. Use the mirror (Manacher) | O(n) | O(n) | O(n) |

The statement says nothing about how the characters are distributed, so "expected" is the worst-case bound here. On text with few palindromes, Approach 3 behaves almost like a linear one.

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Check every piece | Hard to get wrong | Cubic on strings that break in the middle | As a first step, and as a reference in tests |
| 2. Table by length | Shows the dynamic programming idea; answers questions about any piece | 1 MB for n = 1000, always n²/2 steps | If the table is needed for something else |
| 3. Walk outwards | Short, constant memory, fast on ordinary text | Quadratic on repetitive text; the end indices need care | The answer in an interview |
| 4. Mirror | Linear in the worst case | Hard to derive under pressure | Long strings, or if the interviewer asks for O(n) |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 3. Mention the direct check, say that it is cubic, and go to the middles. For 1000 characters it makes at most about half a million comparisons.

**Is it optimal?** No. Manacher's algorithm is linear, and a correct algorithm must read essentially every character in the worst case. So linear time cannot be beaten. Say this honestly, and say why you still choose the walk: it is 15 lines that you can prove in one minute.

**When another one is better in practice:** Manacher for long strings with many repetitions, as in [[cses-longest-palindrome|the CSES version]] with up to 10^6 letters.

**Where to stop:** after Approach 3 is tested with an even length and with the whole string as the answer. If there are ten minutes left, explain Manacher with the picture of the mirror. Few interviewers expect the code.

## 7. Interview script: code it and test it

### What I say while coding

> "One loop over 2n − 1 middles. Even numbers are characters, odd numbers are gaps. `middle / 2` and `middle % 2` give the two starting points."

> "The borders are checked before the characters, so `charAt` never fails."

> "Now the important line. The loop stops when the pair does not fit any more. So the palindrome is strictly between the pointers. It starts at `left + 1`, and its length is `right - left - 1`."

> "I check this with the smallest case. One character at index 0: the pointers stop at −1 and 1. The length is 1 − (−1) − 1 = 1. Right."

> "I only store numbers, and I cut out the text once at the end. A `substring` in each round would copy characters for nothing."

> "With `>` I keep the first of several longest pieces. With `>=` I'd get the last one. Both are allowed."

### Testing out loud

**A normal case, `"babad"`:** middle 2 walks to −1 and 3, so the length is 3 and the start is 0. No other middle beats it. It returns `"bab"`. Correct.

**`"a"`:** there is one middle, 2 · 1 − 1 = 1. The length is 1. It returns `"a"`. Correct.

**`"ac"`:** the middles 0, 1 and 2 give the lengths 1, 0, 1. It returns `"a"`. The answer `"c"` would be fine, too. Correct.

**`"cbbd"`:** middle 3 is the gap between the two `b`. The pointers stop at 0 and 3, the length is 2, the start is 1. It returns `"bb"`. Correct.

**`"abaaba"`:** middle 5 is the gap in the centre. The pointers stop at −1 and 6, the length is 6. It returns the whole string. Correct.

**`"Aa"`:** the gap compares `A` with `a`, and they differ. It returns `"A"`. Correct.

**1000 equal characters:** middle 999 is the gap in the centre, and it walks to both borders. The length is 1000. It returns the whole string, after 500,500 comparisons in total. Correct.

My tests check three things: the result occurs in the string, it reads the same backwards, and it has the length that a direct check finds. So any longest answer passes.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 3 min | Contiguous, any longest, capital letters |
| By hand | 3 min | `babad` and `cbbd`, finger on the middle |
| Direct check | 3 min | O(n³), what is repeated |
| Table, in words | 4 min | The inside must be known first, memory |
| Middles | 4 min | 2n − 1 of them, why the walk may stop |
| Code | 7 min | One loop, the two formulas after the walk |
| Test | 5 min | Even length, one character, whole string |
| Challenges | 6 min | Reverse trick, memory, linear time |
| Manacher in words, or follow-ups | 8 min | The mirror picture |
| Reserve | 2 min | |

**Where the time should go:** into the two formulas `left + 1` and `right - left - 1`. Derive them from a drawing, and don't guess.

**If you get stuck:**

1. If you see no better way than the direct check, write it. It is a complete solution, and you can improve it.
2. If one loop for both kinds of middles confuses you, write a helper and call it twice, as on the page [[nc-palindromic-substrings|Palindromic Substrings]].
3. If your result is one character too long or too short, take `"a"` and write down where the pointers stop.

## 9. Interviewer challenges

### About correctness

#### Couldn't you reverse the string and look for the longest common piece of both?

**What they are testing:** whether you check a clever idea with a counterexample.

**How to reason:** a palindrome in `s` also occurs in the reversed string. Is the opposite true as well? A common piece only tells you that a text and its reverse both occur somewhere, not that they are at the same place.

**What I say:** "It sounds right, but it fails. Take `abcdba`. Reversed it is `abdcba`. The longest common piece is `ab`, with length 2. But `ab` is no palindrome. It appears at the start, and its reverse `ba` at the end. The longest palindrome has only one letter."

**Nuance:** the idea can be repaired. For each common piece one has to check that both occurrences belong to the same positions. Then it is correct, with O(n²) time and a table, and more complicated than walking outwards. I tried all strings over four letters, and there is no counterexample with fewer than 6 letters. So small tests don't reveal the mistake.

#### Your table found nothing for length 2 in `babad`. Why did you go on?

**What they are testing:** whether you see that odd and even lengths are independent.

**How to reason:** which shorter piece does a palindrome of length L depend on?

**What I say:** "On the one with length L − 2, not L − 1. So an empty round for even lengths says nothing about odd ones. In `abaaba` there's no palindrome with 5 letters, but the whole string has 6. If I stopped at the first empty round, I'd return `baab`. I could stop after two empty rounds in a row."

**Nuance:** this is also why a binary search over all lengths doesn't work. Within the odd lengths alone, or the even ones alone, it does work: if a palindrome with length L exists, one with length L − 2 exists, too.

### About the cost

#### Can you do better than quadratic?

**What they are testing:** whether you know the limits of your solution, and whether you can explain an advanced idea in plain words.

**How to reason:** when does the walk do a lot of work? When palindromes overlap a lot. What is known about the overlapping part?

**What I say:** "Yes, Manacher's algorithm is linear. It stores the radius for each middle. If a middle lies inside a palindrome I already know, then its mirrored middle on the left has the same surroundings. So I start with that radius, cut off at the border of the big palindrome. I only compare characters beyond the furthest border so far, and this border moves to the right only. That gives at most about 4n comparisons."

**Nuance:** there is also a middle way with hash values: for each middle, find the radius with a binary search and compare a piece with its reverse in O(1). That is O(n log n) and easier to invent, but equal hash values don't prove equal texts, so it can be wrong with a small probability.

#### Why is the loop inside the loop in Manacher's algorithm not quadratic?

**What they are testing:** whether you can count work over the whole run instead of per round.

**How to reason:** find a quantity that grows with each successful comparison and can't grow for ever.

**What I say:** "I count matches and failures separately. Each match pushes the right border one step further, and it can move at most 2n steps. Each index has at most one failure. One single round can be long, but then the border has moved far, and the next rounds get their radius from the mirror."

**Nuance:** this way of counting is called **amortized analysis**. The same argument shows that a [[a2-sliding-window|sliding window]] is linear: both of its borders only move forward.

## 10. Follow-up questions the interviewer might ask

**"Count all palindromic pieces."**
Add up the steps of all walks instead of taking the longest. O(n²) time, O(1) space. That is [[nc-palindromic-substrings|Palindromic Substrings]], where Manacher's radii are turned into a count.

**"Return all longest palindromes."**
Two passes: first find the greatest length, then collect every middle that reaches it. Different positions can have the same text, so ask whether duplicates are wanted. O(n²) time, and the output needs up to O(n²) characters.

**"Letters may be skipped: the longest palindromic subsequence."**
A different problem. Now a table over pieces is needed: if the outer letters are equal, add 2 to the inside, otherwise take the better of the two pieces with one letter less. O(n²) time and space. It equals the [[nc-longest-common-subsequence|longest common subsequence]] of the string and its reverse. For subsequences the reverse trick does work.

**"What is the shortest palindrome you can make by adding letters at the front?"**
Find the longest palindrome that starts at index 0. With Manacher: the largest radius r with `i - r = 0`. Then put the reversed rest in front. O(n) time and space.

**"Find the longest palindrome that ends at each position."**
Compute all radii with Manacher and pass the information on to the ends, from left to right. O(n) time and space. See [[cses-all-palindromes|All Palindromes]].

**"You may change one character."**
Walk outwards as before, and allow one mismatch: at the first one go on, at the second one stop. An odd or even piece with one repaired pair counts. If a walk has no mismatch at all, its length stays. O(n²) time, O(1) space.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Forgetting the gaps.** With characters as the only middles, `"cbbd"` gives `"c"`, and `"abaaba"` gives `"aba"` (both verified). `"babad"` still works, so Example 1 does not show the mistake.
- **Stopping at the first length without a palindrome.** `"abaaba"` gives `"baab"`, and `"babad"` gives `"b"` (both verified).
- **The longest common piece with the reverse.** `"abcdba"` gives `"ab"`, which is not a palindrome (verified).
- **Expecting one fixed answer in tests.** `"aba"` is as good as `"bab"`. A test must check the length and the symmetry.

### Implementation mistakes

> [!MISTAKE] Off by one after the walk
> The pointers stop one step outside. With `length = right - left + 1` the program returns `"babad"` for `"babad"`, and throws a `StringIndexOutOfBoundsException` for `"aaa"` (both verified). With the right length but `bestStart = left`, `"cbbd"` gives `"cb"` (verified). Check the formulas with a single character.

- **Filling the table with `start` running upwards.** Then the inside is not known yet. `"aabaa"` gives `"aba"`, and `"abaaba"` gives `"aba"` (both verified). Go by length, or let `start` run downwards.
- **Cutting out a `substring` in each round.** The result is right, but each copy costs up to n steps and creates garbage.
- **In Manacher, forgetting the room.** If the mirrored radius is taken without `right - i`, `"ababbb"` gives `"babbb"`, which is not a palindrome (verified). For `"babad"` the result is still right by luck.
- **In Manacher, forgetting to divide by 2.** `best - radius[best]` is an index in `t`, not in `s`.

## 12. Pattern recognition

**The pattern:** walk outwards from each middle. It belongs to the family of problems where a solution grows from a smaller one with the same centre, so that the first failure ends the search. The table version is dynamic programming over pieces, see [[a11-2d-dp|2D Dynamic Programming]].

**Signals in the problem statement:**

- "Longest" or "count" together with "palindromic substring".
- The condition is symmetric around a middle.
- n is about 1000, so O(n²) is expected. With n = 10^5 or more it would have to be Manacher or hashing.
- "Return any of them" suggests that only the length is fixed.

**Related problems in this list:**

- [[nc-palindromic-substrings|Palindromic Substrings]]: the number of palindromes with the same walk.
- [[cses-longest-palindrome|Longest Palindrome]]: the same question with 10^6 letters.
- [[nc-palindrome-partitioning|Palindrome Partitioning]]: cut the string into palindromes, with the table as a helper.
- [[nc-valid-palindrome|Valid Palindrome]]: check one string from the outside to the inside.
- [[nc-longest-substring-without-repeating-characters|Longest Substring Without Repeating Characters]]: also a longest piece, but with a condition that suits a sliding window. A palindrome can become one again after it was broken, so a window doesn't work here.

**Takeaway:** if a check from the outside repeats work, try to build from the inside.

## 13. 60-second revision card

**Key insight:** each palindrome has one of 2n − 1 middles. From a middle, walk outwards until the first mismatch.

**Invariant:** during the walk, everything strictly between `left` and `right` is a palindrome.

**Complexity:** O(n²) time, O(1) extra space. Manacher: O(n) time, O(n) space.

**Code skeleton:**

```java fragment="public String longestPalindrome(String s)" title="Longest Palindromic Substring"
int bestStart = 0, bestLength = 0;
for (int middle = 0; middle < 2 * s.length() - 1; middle++) {
    int left = middle / 2, right = left + middle % 2;
    while (left >= 0 && right < s.length() && s.charAt(left) == s.charAt(right)) {
        left--;
        right++;
    }
    if (right - left - 1 > bestLength) {
        bestStart = left + 1;
        bestLength = right - left - 1;
    }
}
return s.substring(bestStart, bestStart + bestLength);
```

**Main traps:**

- Gaps are middles too.
- Start `left + 1`, length `right - left - 1`.
- No palindrome of one length does not mean that there is no longer one.
- The common piece with the reversed string can be wrong.

**What to say in one breath:** "Every palindrome has a middle, a character or a gap. From each of the 2n − 1 middles I walk outwards while the characters match, and I keep the longest piece. The pointers end one step too far, so the length is right − left − 1. It's quadratic at worst with constant memory, and Manacher's algorithm would make it linear."
