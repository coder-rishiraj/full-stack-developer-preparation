---
problemId: nc-palindromic-substrings
title: Palindromic Substrings
source: neetcode
sourceUrl: https://leetcode.com/problems/palindromic-substrings/
difficulty: medium
patterns: [1d-dp, dynamic-programming, string, two-pointers, palindrome]
relatedLessons: [a11-2d-dp, a2-two-pointers, a2-array-string-traversal, a11-partition-dp, a14-deriving-optimization]
companies: []
timeToSolve: 25
---

## 1. Problem restatement

A palindrome reads the same from left to right and from right to left, like `level` or `noon`. You get a string `s`. Count the pieces of `s` that are palindromes. A piece is a run of neighbouring letters, and it must have at least one letter.

Each piece is counted by its position. If the same text occurs at two places, it counts twice.

**Example 1** (a LeetCode example)

- Input: `s = "aaa"`
- Output: `6`
- Why: `a` at three places, `aa` at two places, and `aaa` once.

**Example 2** (an extra example)

- Input: `s = "aabaa"`
- Output: `9`
- Why: five single letters, `aa` at the start and at the end, `aba` in the middle, and the whole string.

**What the problem statement guarantees**

- 1 ≤ length of `s` ≤ 1000.
- `s` contains only lowercase English letters.

## 2. Practice first: try it before reading on

If you have not solved this yet, stop here and try. A first solution takes a few minutes. The interesting part is to make it faster, and there is more than one way.

**How to practise**

1. Set a timer for 25 minutes and talk out loud.
2. List all palindromes in `"aabaa"` with their positions. Did you find nine?
3. Write a first solution. How many letter comparisons does it make for 1000 times the letter `a`?
4. Look at `aba` and `aabaa` in your list. What did you compare twice?
5. Improve your solution, and test it with a palindrome of even length.

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> If you know that `aba` is a palindrome, how much more work is it to find out about the piece that is one letter longer on each side?

> [!HINT] Hint 2: the kind of tool you need
> Every palindrome has a middle. Look at the pieces with the same middle together, from the shortest to the longest. When one of them fails, what does this mean for the longer ones?

> [!HINT] Hint 3: almost the whole plan
> Go through all middles. A middle is a letter, or a gap between two letters. From each middle, move one pointer to the left and one to the right. As long as both letters exist and are equal, count one more palindrome and move on. Stop at the first difference. Add up the counts of all middles.

**Check yourself before revealing the walkthrough**

- [ ] `"aaa"` gives 6, not 3 and not 4
- [ ] `"abc"` gives 3
- [ ] `"abaaba"` gives 11
- [ ] 1000 times `a` gives 500500, and it is fast
- [ ] I can say how many middles a string with n letters has

## 3. Interview script: understand the problem (≈3 min)

**Me:** I count the pieces that read the same in both directions. In `aaa` the piece `aa` appears twice. Do I count it once or twice?

**Interviewer:** Twice. Different positions are different substrings.

**Me:** Good, so I don't need a set of texts. And a single letter is a palindrome?

**Interviewer:** Yes.

**Me:** Then the answer is at least n. And "substring" means neighbouring letters, so in `abca` I can't leave out letters and count `aa`?

**Interviewer:** Right. No gaps.

**Me:** Let me list all palindromes of `aabaa` under the letters.

```text
index        0   1   2   3   4
             a   a   b   a   a

length 1     a   a   b   a   a          5
length 2     a---a       a---a          2
length 3         a---b---a              1
length 5     a---a---b---a---a          1
                                       ---
                                        9
```

**Me:** The one with length 3 and the one with length 5 sit on top of the `b`, and the letter `b` itself does too. Three palindromes with the same middle. The two pieces `aa` have their middle in a gap between letters.

**Interviewer:** That's a useful way to see it.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| 1 ≤ length ≤ 1000 | There are at most 500,500 pieces. Looking at each one once is fine. Comparing all letters of each one again is about a hundred times more. |
| Only lowercase English letters | No capital letters, no spaces. I compare characters directly. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| The same text at another position counts again | I count positions. A set of strings would be wrong. |
| Single letters count | Each letter gives one. The answer is never 0. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| The empty string is not counted | A piece needs at least one letter. The example `aaa` with 6 confirms it. |
| The count fits in an `int` | The largest answer is 1000 · 1001 / 2 = 500,500. |

### Edge cases I will keep in mind

- One letter: `"a"`.
- Two different and two equal letters: `"ab"`, `"aa"`.
- No palindrome longer than one letter: `"abc"`.
- A palindrome of even length: `"abaaba"`.
- Equal letters outside a difference: `"abca"`.
- The largest answer: 1000 equal letters.

## 4. Think out loud: from first idea to best solution

> "I can check every piece from scratch. That is right, but `aabaa` contains `aba`, and I compare the same letters again. So I use what I know about the shorter piece. One way is a table of all pieces. Another way is to sort the pieces by their middle and grow each one until it breaks. This needs no table. And if I want even less, I can use the symmetry of a large palindrome to know something about the middles inside it."

### Approach 1: Check every piece

#### What I say out loud

> "Two loops choose the start and the end. For each piece I check with two pointers from the outside to the inside whether the letters match. If they do, I count it."

#### Intuition

This follows the definition. The check is the same as on the page [[nc-valid-palindrome|Valid Palindrome]]: compare the first with the last letter, then the second with the second last, until the pointers meet.

```text
piece s[0..4] of aabaa:

a   a   b   a   a        a = a, go on
^               ^
    a   b   a            a = a, go on
    ^       ^
        b                pointers meet: palindrome
```

#### Algorithm

1. For each `start` and for each `end` from `start` to the last index:
2. compare the letters from both ends of the piece, moving inwards.
3. If no difference was found, add 1 to the count.
4. Return the count.

#### Why it is correct

It is correct by inspection. The loops visit each pair of `start` and `end` exactly once, so each position is counted at most once and none is left out. The check compares each letter with its partner, which is the definition of a palindrome.

#### Dry run

`"aabaa"`.

| `start` | Pieces that are palindromes | `count` after |
|---|---|---|
| 0 | `a`, `aa`, `aabaa` | 3 |
| 1 | `a`, `aba` | 5 |
| 2 | `b` | 6 |
| 3 | `a`, `aa` | 8 |
| 4 | `a` | 9 |

It checks 15 pieces with 13 letter comparisons, and returns 9.

#### Java code

```java title="Approach 1: check every piece"
class Solution {
    public int countSubstrings(String s) {
        int count = 0;
        for (int start = 0; start < s.length(); start++) {
            for (int end = start; end < s.length(); end++) {
                if (isPalindrome(s, start, end)) count++;
            }
        }
        return count;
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

**O(n³)** in the worst case, for a string of n letters. There are n(n + 1)/2 pieces, and a check compares up to half of the piece's length in pairs.

For 1000 times `a` no check stops early. I counted 83,458,250 comparisons. At a rough 10^8 simple steps per second that is about one second. It might pass, but it leaves no room.

#### Space complexity

**O(1).** The pieces are not copied, only their ends are used.

#### The bridge to the next approach

> "To check `aabaa` I compared the two outer letters, and then I checked `aba`. But `aba` is a piece of its own, and I check it separately anyway. If its result were stored, one comparison would do: the outer letters."

### Approach 2: A table of all pieces

#### What I say out loud

> "`pal[start][end]` says whether this piece is a palindrome. It is one if the outer letters are equal and the inside is a palindrome. The inside is `pal[start + 1][end - 1]`. So I need the row below first. That's why `start` runs from the end of the string to the front."

#### Intuition

A long palindrome is a shorter one with the same letter added on both sides. This turns a check into one comparison and one lookup.

The table for `aabaa`, with a `1` for each palindrome:

```text
              end
              0   1   2   3   4
start  0      1   1   0   0  [1]     s[0] = s[4], and the inside is <1>
       1          1   0  <1>  0
       2              1   0   0
       3                  1   1
       4                      1      <- filled first, then upwards
```

Notice where the inside lies: one row down and one column to the left. So the rows must be filled from the bottom to the top. The answer is the number of ones, which is 9.

This is **dynamic programming** with a state of two numbers, the start and the end of a piece. The lesson [[a11-2d-dp|2D Dynamic Programming]] shows more tables of this kind.

#### Algorithm

1. Make a boolean table `pal` with n rows and n columns.
2. For `start` from n − 1 down to 0, and for `end` from `start` to n − 1:
3. If `s[start]` equals `s[end]`, and the piece has at most 3 letters or `pal[start + 1][end - 1]` is true, mark it and add 1 to the count.
4. Return the count.

#### Why it is correct

- **The rule:** a piece with more than 3 letters is a palindrome exactly if its outer letters are equal and the inside is a palindrome.
- **Short pieces:** with 1, 2 or 3 letters the inside has at most one letter. So equal outer letters are enough. This also avoids reading entries outside the table.
- **The order:** the row `start + 1` was finished in the round before.

#### Dry run

`"aabaa"`, row by row from the bottom.

| `start` | New ones in this row (`end`: piece) | `count` after |
|---|---|---|
| 4 | 4: `a` | 1 |
| 3 | 3: `a`, 4: `aa` | 3 |
| 2 | 2: `b` | 4 |
| 1 | 1: `a`, 3: `aba` | 6 |
| 0 | 0: `a`, 1: `aa`, 4: `aabaa`, since `pal[1][3]` is true | 9 |

It fills 15 entries and returns 9. For `start` = 0 and `end` = 3 the outer letters are equal too, but the inside `ab` is not a palindrome. So the entry stays 0.

#### Java code

```java title="Approach 2: a table of all pieces"
class Solution {
    public int countSubstrings(String s) {
        int n = s.length(), count = 0;
        boolean[][] pal = new boolean[n][n];                // pal[a][b] = s[a..b] is a palindrome
        for (int start = n - 1; start >= 0; start--) {      // the row below must be ready
            for (int end = start; end < n; end++) {
                if (s.charAt(start) == s.charAt(end)
                        && (end - start <= 2 || pal[start + 1][end - 1])) {
                    pal[start][end] = true;
                    count++;
                }
            }
        }
        return count;
    }
}
```

#### Time complexity

**O(n²).** Each of the n(n + 1)/2 pieces costs one comparison and at most one lookup. For n = 1000 that is 500,500 pieces, always, whatever the letters are.

#### Space complexity

**O(n²)**: one million booleans for n = 1000, about 1 MB, because a Java `boolean[]` usually takes one byte per entry. Since a row only reads the row below it, one row would be enough. But the next approach needs no row at all.

#### The bridge to the next approach

> "Each entry reads the entry at the lower left. So the information moves along diagonals: `b`, then `aba`, then `aabaa`. These are the pieces with the same middle. If I follow one diagonal at a time, I only need to know whether the last piece was a palindrome. And once a piece fails, all longer ones with this middle fail too. So I can stop."

### Approach 3: Grow from every middle (recommended)

#### What I say out loud

> "Every palindrome has a middle: a letter if the length is odd, a gap between two letters if it's even. For each middle I start with the smallest piece and move outwards, one letter on each side. Each step that matches is one more palindrome. At the first mismatch, or at the border, I stop."

#### Intuition

Here are the nine palindromes of `aabaa` again, now sorted by their middle. An arrow means "add one letter on each side".

```mermaid title="The palindromes of aabaa, one chain per middle"
flowchart LR
    M0["middle 0"] --> A0["a"]
    M1["middle 1"] --> A1["a"]
    M2["middle 2"] --> B["b"] --> C["aba"] --> D["aabaa"]
    M3["middle 3"] --> A3["a"]
    G01["gap 0|1"] --> AA["aa"]
    G34["gap 3|4"] --> AB["aa"]
```

Notice that no chain has a hole. If `aabaa` is a palindrome, then its inside `aba` is one, too. So the number of palindromes with one middle is the number of steps before the first failure. (Middle 4 gives one more `a`. The other two gaps give nothing. They are left out here.)

This is called **expanding around the centre**. The two pointers move apart instead of towards each other, unlike in the usual [[a2-two-pointers|two pointers]] problems.

#### Algorithm

1. For each index i, grow from the letter i: `left = i`, `right = i`.
2. Also grow from the gap behind it: `left = i`, `right = i + 1`.
3. To grow: while both pointers are inside the string and their letters are equal, add 1, move `left` one step to the left and `right` one step to the right.
4. Return the sum of all counts.

#### Why it is correct

- **Nothing is missing:** a palindrome with an odd length has a middle letter, one with an even length has a middle gap. All n letters and all n − 1 gaps are tried. If the piece is a palindrome, all smaller pieces around the same middle are as well, so the loop gets as far as this piece.
- **Nothing is counted twice:** a piece has only one middle, and for one middle each step gives a longer piece.
- **Nothing wrong is counted:** before a piece is counted, all its pairs of letters were compared, from the inside to the outside.

For the last index, the gap behind it does not exist. Then `right` is n, and the loop ends at once.

**The 20-second version to say to the interviewer:**

> "Each palindrome has one middle, a letter or a gap. From each of the 2n − 1 middles I walk outwards while the letters match, and count one palindrome per step. When it stops matching, no longer piece with this middle can work. That's n squared in the worst case, constant memory, and very little work on ordinary text."

#### Dry run

`"aabaa"`.

| i | From the letter i | Count | From the gap i, i + 1 | Count | Total after |
|---|---|---|---|---|---|
| 0 | `a`, then the border | 1 | `aa`, then the border | 1 | 2 |
| 1 | `a`, then `a` ≠ `b` | 1 | `a` ≠ `b` | 0 | 3 |
| 2 | `b`, `aba`, `aabaa`, then the border | 3 | `b` ≠ `a` | 0 | 6 |
| 3 | `a`, then `b` ≠ `a` | 1 | `aa`, then the border | 1 | 8 |
| 4 | `a`, then the border | 1 | no gap: `right` = 5 | 0 | 9 |

It returns 9.

#### Java code

```java title="Approach 3: grow from every middle (recommended)"
class Solution {
    public int countSubstrings(String s) {
        int count = 0;
        for (int i = 0; i < s.length(); i++) {
            count += grow(s, i, i);                         // odd length: the middle is a letter
            count += grow(s, i, i + 1);                     // even length: the middle is a gap
        }
        return count;
    }

    /** The number of palindromes around the middle between left and right. */
    private static int grow(String s, int left, int right) {
        int found = 0;
        while (left >= 0 && right < s.length() && s.charAt(left) == s.charAt(right)) {
            found++;
            left--;
            right++;
        }
        return found;
    }
}
```

#### Time complexity

**O(n²)** in the worst case. There are 2n − 1 middles, and from each one at most about n/2 steps are possible. A sharper way to say it: **O(n + answer)**, because each step that matches counts one palindrome, and each middle has at most one step that fails.

For 1000 times `a` I counted 500,500 comparisons. For a string of 1000 random letters it was 3,075. The table of Approach 2 always needs 500,500.

#### Space complexity

**O(1).** Two pointers and two counters.

#### The bridge to the next approach

> "For 1000 letters this is more than enough. In the worst case the work is as large as the answer, because I count the palindromes one by one. But I could add a whole chain at once if I knew how long it is. So the question is: can I find the length of each chain without walking through it? If I'm inside a large palindrome, its left half is the mirror of its right half. And I know everything about the left half."

### Approach 4: Reuse the mirror image (Manacher's algorithm, fastest)

#### What I say out loud

> "Let `chain[i]` be the number of palindromes with middle i. The answer is the sum of all of these. I go from left to right and remember the palindrome that reaches furthest to the right. If the next middle lies inside it, I look at the mirrored middle on the left side. Its chain is a safe starting value, as far as the big palindrome reaches. Only beyond this border I have to compare letters. I do this once for letters and once for gaps."

#### Intuition

First the part that is special for counting. The chain lengths are all I need:

```text
s = aabaa            a   a   b   a   a
middle is a letter   1   1   3   1   1       sum 7
middle is the gap      1   0   0   1         sum 2
                                             total 9
```

A middle with chain length 3 has three palindromes: `b`, `aba`, `aabaa`. So a chain length is a radius and a count at the same time, and nobody has to list the pieces.

Now the mirror. Suppose the big palindrome `aabaa` is known, and I come to middle 3.

```text
index         0   1   2   3   4
              a   a   b   a   a
              |-------+-------|       known palindrome 0..4
                  ^       ^
               mirror     i = 3       chain[3] starts with chain[1] = 1
```

Notice that the letters around index 3 are the letters around index 1 in reverse order, as long as I stay inside the big palindrome. So a palindrome around 1 is also one around 3. Outside the border nothing is known. This is the whole idea of **Manacher's algorithm**. The page [[nc-longest-palindromic-substring|Longest Palindromic Substring]] derives it slowly, with one pass over a string that has separators. Here I use two short passes without separators, because the counts can then be added directly.

#### Algorithm

One pass, with `gap = 0` for letters and `gap = 1` for gaps. For `gap = 1`, middle i is the gap between i − 1 and i.

1. Keep the palindrome `left..right` that reaches furthest to the right. At the start it is empty.
2. For each i: if i is at most `right`, start with `k = min(chain[left + right - i + gap], right - i + 1)`. Otherwise start with `k = 0`.
3. While the letters at `i - k - gap` and `i + k` exist and are equal, increase k.
4. Store `chain[i] = k` and add k to the sum.
5. If this palindrome reaches further than `right`, it becomes the new `left..right`: from `i - k + 1 - gap` to `i + k - 1`.

The answer is the sum of both passes.

#### Why it is correct

- **The starting value is safe.** Inside `left..right`, the surroundings of i are the mirror image of the surroundings of the mirrored middle. The first `min(…)` palindromes around i lie completely inside, so they are palindromes too.
- **Nothing is missed.** After the start value, the loop compares letters until it fails. So k ends at the true chain length.
- **The sum is the answer.** `chain[i]` counts the palindromes with middle i, as in Approach 3.
- **Why the limit `right - i + 1`:** the mirror says nothing about letters after `right`. Without the limit the counts get too large. For `"babad"` the letter pass gives 9 instead of 7 (I tried it).

#### Dry run

`"aabaa"`. First the letters (`gap = 0`).

| i | Inside the known palindrome? | Start k | Letters compared | `chain[i]` | `left..right` after | Sum |
|---|---|---|---|---|---|---|
| 0 | no | 0 | `a` with itself, then the border | 1 | 0..0 | 1 |
| 1 | no | 0 | `a` with itself, then `a` ≠ `b` | 1 | 1..1 | 2 |
| 2 | no | 0 | 3 matches, then the border | 3 | 0..4 | 5 |
| 3 | yes, mirror 1 has 1, room 2 | 1 | `b` ≠ `a` | 1 | 0..4 | 6 |
| 4 | yes, mirror 0 has 1, room 1 | 1 | none, border | 1 | 0..4 | 7 |

Then the gaps (`gap = 1`). Middle i is the gap before i.

| i | Inside? | Start k | Letters compared | `chain[i]` | Sum |
|---|---|---|---|---|---|
| 0 | no | 0 | none, there is no gap before 0 | 0 | 0 |
| 1 | no | 0 | `a` = `a`, then the border | 1 | 1 |
| 2 | no | 0 | `a` ≠ `b` | 0 | 1 |
| 3 | no | 0 | `b` ≠ `a` | 0 | 1 |
| 4 | no | 0 | `a` = `a`, then the border | 1 | 2 |

7 + 2 = 9.

#### Java code

```java title="Approach 4: reuse the mirror image (Manacher)"
class Solution {
    public int countSubstrings(String s) {
        return sumOfChains(s, 0) + sumOfChains(s, 1);
    }

    /** gap 0: the middle is letter i. gap 1: the middle is the gap between i - 1 and i. */
    private static int sumOfChains(String s, int gap) {
        int n = s.length(), sum = 0;
        int[] chain = new int[n];                           // chain[i] = palindromes with middle i
        int left = 0, right = -1;                           // the palindrome that reaches furthest right
        for (int i = 0; i < n; i++) {
            int k = 0;
            if (i <= right) k = Math.min(chain[left + right - i + gap], right - i + 1);
            while (i - k - gap >= 0 && i + k < n && s.charAt(i - k - gap) == s.charAt(i + k)) k++;
            chain[i] = k;
            sum += k;
            if (i + k - 1 > right) {
                left = i - k + 1 - gap;
                right = i + k - 1;
            }
        }
        return sum;
    }
}
```

#### Time complexity

**O(n).** Look at the inner loop. Each match reads a letter to the right of `right`, and afterwards `right` moves there. `right` never moves back, so there are at most n matches in one pass. Each i has at most one failed comparison. So one pass makes at most 2n comparisons, and both make at most 4n.

For 1000 times `a` I counted 1,999 comparisons, where Approach 3 needs 500,500. The sum is still 500,500, but it is added in chunks.

#### Space complexity

**O(n)**: one array of n numbers per pass.

## 5. Comparison table

n = the length of the string. No approach depends on chance.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Check every piece | O(n³) | O(n³) | O(1) |
| 2. A table of all pieces | O(n²) | O(n²) | O(n²) |
| 3. Grow from every middle | O(n²), or O(n + answer) | O(n²) | O(1) |
| 4. Reuse the mirror image | O(n) | O(n) | O(n) |

"Expected" is the same worst-case bound here, since the statement says nothing about how the letters are distributed. On text with few palindromes, Approach 1 stops most checks early.

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Check every piece | Follows the definition | About 83 million comparisons for 1000 times `a` | As a first step, and as a reference in tests |
| 2. Table | Answers "is this piece a palindrome?" for all pieces afterwards | One million entries, order of filling | If the table is needed later, as in partitioning problems |
| 3. Grow from every middle | Short, no memory, fast on ordinary text | Quadratic for repetitive text | The answer in an interview |
| 4. Mirror image | Linear in the worst case | Index work that is easy to get wrong | Strings with 10^5 or more letters |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 3. Say in one sentence that a direct check is O(n³), and go to the middles. Many candidates know the table. It is a good answer too, but it is longer and needs more memory for the same time.

**Is it optimal?** No. Approach 4 is linear, and linear is the limit, since a correct program must read essentially every letter in the worst case. Be honest about this: "There is a linear algorithm, Manacher's. For 1000 letters I'd give the version that I can prove and write without mistakes."

**When another one is better in practice:** the table, if you later ask many questions about pieces. Manacher, if the strings are long and may be repetitive.

**Where to stop:** when Approach 3 is written and tested with an even palindrome. Explain the mirror idea if there is time. Code it only if asked.

## 7. Interview script: code it and test it

### What I say while coding

> "I write one helper, `grow`, and call it twice. For a letter in the middle both pointers start at the same place. For a gap they start next to each other."

> "The loop condition has three parts, in this order: left border, right border, equal letters. The borders come first, so `charAt` never gets a wrong index."

> "Inside the loop I count first and then move. When I get into the loop body, the piece from `left` to `right` is a palindrome."

> "For the last index, the second call starts with `right = n`. The loop doesn't run, and I get 0. No special case."

### Testing out loud

**A normal case, `"aabaa"`:** letters give 1, 1, 3, 1, 1, and gaps give 1, 0, 0, 1. Sum 9. Correct.

**`"a"`:** the letter gives 1. The gap call starts with `right` = 1, outside. It returns 1. Correct.

**`"ab"`:** two letters, and the gap compares `a` with `b`. It returns 2. **`"aa"`:** the gap gives 1 more. It returns 3. Correct.

**`"abc"`:** each letter gives 1, each gap 0. It returns 3. Correct.

**`"abaaba"`:** letters give 1, 2, 1, 1, 2, 1, which is 8. The gap between index 2 and 3 gives 3: `aa`, `baab`, `abaaba`. It returns 11. Correct.

**`"abca"`:** at the gap between `b` and `c` the first comparison fails, and I stop. The two outer `a` are never compared. It returns 4. Correct.

**1000 times `a`:** all pieces are palindromes. 1000 · 1001 / 2 = 500,500. The program returns `500500`. Correct.

My tests compare all strings with up to 7 letters over an alphabet of three, and random longer ones, with a check that turns each piece round and compares.

## 8. Time plan for the interview

This is a medium problem on the easy side. In 45 minutes there is room for a second one, often [[nc-longest-palindromic-substring|the longest palindrome]].

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 3 min | Positions count, single letters count |
| By hand | 3 min | All palindromes of `aabaa`, sorted by length |
| Direct check and its cost | 3 min | O(n³), what is compared twice |
| Middles | 5 min | Letters and gaps, no holes in a chain |
| Code | 5 min | One helper, two calls |
| Test | 4 min | `aaa`, an even palindrome, `abca` |
| Challenges | 8 min | Table or middles, linear time |
| Second problem or Manacher | 14 min | As the interviewer wishes |

**Where the time should go:** into the sentence "if a piece fails, every longer piece with this middle fails". It is the reason why you may stop.

**If you get stuck:**

1. Write all palindromes of a small example under the letters, as in section 3. The common middles become visible.
2. If you don't see how to treat even lengths, solve odd lengths first and test with `aa`. The missing part shows itself.
3. If you know the table but not the order of filling, draw an arrow from one entry to the entry it needs.

## 9. Interviewer challenges

### About correctness

#### How many middles are there, and why do you need the gaps?

**What they are testing:** whether you handle even lengths on purpose.

**How to reason:** what is in the middle of `noon`?

**What I say:** "There are n letters and n − 1 gaps, so 2n − 1 middles. In `noon` the middle is between the two `o`. If I only start from letters, I find all palindromes with an odd length and none with an even one. For `aaa` I'd get 4 instead of 6."

**Nuance:** some solutions insert a separator between all letters, so that each middle is a character. It is the same thing with other indices. For counting, two calls are easier, because no separators have to be taken out of the result.

#### Why may you stop at the first mismatch? The letters further out could be equal again.

**What they are testing:** whether you can prove the early stop.

**How to reason:** what does a palindrome need from all its pairs?

**What I say:** "They could be equal, as in `abca`. But a palindrome needs all pairs to match, and the pair `b`, `c` is part of every longer piece with this middle. So none of them can be a palindrome. If I went on and counted equal pairs, `abca` would give 5 instead of 4."

**Nuance:** the task "at most one wrong pair" would be different. Then I'd go on after the first mismatch and stop at the second. [[nc-valid-palindrome-ii|Valid Palindrome II]] plays with a similar idea.

### About the choice

#### You said dynamic programming works too. Why not use it?

**What they are testing:** whether you can compare two solutions with the same time.

**How to reason:** both are O(n²). Look at the memory, and at what happens on ordinary text.

**What I say:** "The table fills all 500,500 pieces, for every string. Growing stops when a middle fails, so for random letters it made only about 3,000 comparisons. It also needs no memory. What the table can do better is answer later questions: is the piece from 17 to 42 a palindrome? If the task needs that, I'd build it."

**Nuance:** [[nc-palindrome-partitioning|Palindrome Partitioning]] is such a task. There the table is the right choice.

#### Can it be done in linear time? The answer can be about n² / 2.

**What they are testing:** whether you distinguish the size of a count from the work to compute it.

**How to reason:** does one have to touch each palindrome to count it?

**What I say:** "Yes. The palindromes with one middle form a chain without holes, so the length of the chain is their number. I need n + n − 1 chain lengths and add them. Manacher's algorithm finds all of them in linear time, because inside a known palindrome the right half mirrors the left half. For 1000 times `a` it needs about 2,000 comparisons to get 500,500."

**Nuance:** printing all palindromes cannot be done in linear time, because the output itself can be longer than that.

## 10. Follow-up questions the interviewer might ask

**"Return the longest palindrome instead of the count."**
The same middles. Keep the longest piece instead of a sum. O(n²) time, O(1) space, or O(n) time with Manacher. See [[nc-longest-palindromic-substring|Longest Palindromic Substring]].

**"Count each text only once."**
Collect the texts in a hash set: O(n²) palindromes with up to n letters each, so up to O(n³) time and space for the letters. For `aabaa` the answer is 5. A special tree for palindromes does it in about O(n) time, since a string of length n has at most n different palindromes. That is far beyond a normal interview.

**"The string has 10^6 letters."**
Use Approach 4 with a `long` sum. The count can be about 5 · 10^11. O(n) time and O(n) space.

**"Answer many questions: is the piece from a to b a palindrome?"**
For small n, use the table: O(n²) to build, O(1) per question. For large n, keep the two arrays of chain lengths: a piece is a palindrome if the chain at its middle is long enough. O(n) to build, O(1) per question.

**"Letters change between the questions."**
Then stored chain lengths get wrong. Use hash values of the string and of its reverse in a tree that supports updates. O(log n) per change and per question, with a small chance of a wrong answer because of hashing. This is [[cses-palindrome-queries|Palindrome Queries]].

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Forgetting even lengths.** With letters as the only middles, `"aaa"` gives `4` instead of `6`, and `"aabaa"` gives `7` instead of `9` (both verified). For `"abc"` the result is right, so that example does not show the mistake.
- **Counting texts instead of positions.** With a set of strings, `"aabaa"` gives `5` (verified).
- **Not stopping at a mismatch.** `"abca"` gives `5` instead of `4` (verified).
- **Mixing up substring and subsequence.** Leaving out letters is not allowed.

### Implementation mistakes

> [!MISTAKE] Filling the table from the first row down
> The entry for a piece needs the row below. If `start` runs upwards from 0, this row is still empty, and all longer palindromes are missed. `"aabaa"` gives `8` instead of `9`, and `"abaaba"` gives `9` instead of `11` (both verified). `"aaa"` still gives 6, because pieces with up to 3 letters don't use the table.

- **No special rule for short pieces in the table.** For the piece with only the last letter, the program reads the row after the last one and stops with an `ArrayIndexOutOfBoundsException` (verified).
- **Checking the letters before the borders.** `charAt(-1)` throws a `StringIndexOutOfBoundsException`.
- **Copying each piece with `substring` to turn it round.** This is right, but each piece costs a copy, and the memory for it.
- **In Manacher, forgetting the limit at the right border.** The letter pass gives `9` instead of `7` for `"babad"` (verified).
- **In Manacher, using the letter formula for gaps.** Without `+ gap` in the mirrored index, the gap pass gives `4` instead of `3` for `"aabba"` (verified).

## 12. Pattern recognition

**The pattern:** group the solutions by something they share, here the middle, so that each group is easy to count. Behind it is the rule "a palindrome is a shorter palindrome with one equal letter on each side".

**Signals in the problem statement:**

- Substrings with a symmetry: the condition can be checked from the inside to the outside.
- "How many" together with "contiguous".
- n around 1000: a quadratic solution is wanted, and a cubic one is too slow or close to it.

**Related problems in this list:**

- [[nc-longest-palindromic-substring|Longest Palindromic Substring]]: the longest one instead of the number, with Manacher in detail.
- [[nc-palindrome-partitioning|Palindrome Partitioning]]: cut the string into palindromes. There the table is useful.
- [[nc-valid-palindrome|Valid Palindrome]]: one check, from the outside to the inside.
- [[cses-all-palindromes|All Palindromes]]: the longest palindrome that ends at each position.
- [[cses-longest-palindrome|Longest Palindrome]]: up to 10^6 letters, so a linear solution is needed.

**Takeaway:** before you check all pieces one by one, ask what neighbouring pieces have in common.

## 13. 60-second revision card

**Key insight:** every palindrome has one middle, a letter or a gap. Around one middle, the palindromes come without holes.

**Invariant:** in the loop body, the piece from `left` to `right` is a palindrome.

**Complexity:** O(n²) time in the worst case, O(1) space. O(n) time with Manacher.

**Code skeleton:**

```java title="Palindromic Substrings"
class Solution {
    public int countSubstrings(String s) {
        int count = 0;
        for (int i = 0; i < s.length(); i++) count += grow(s, i, i) + grow(s, i, i + 1);
        return count;
    }

    private static int grow(String s, int left, int right) {
        int found = 0;
        while (left >= 0 && right < s.length() && s.charAt(left--) == s.charAt(right++)) found++;
        return found;
    }
}
```

**Main traps:**

- Letters and gaps are both middles.
- Positions count, not texts.
- Borders before letters in the loop condition.
- A table must be filled from the last row upwards.

**What to say in one breath:** "Every palindrome has a middle, a letter or a gap between two letters. From each of the 2n − 1 middles I move outwards while the letters are equal and count one per step. It's quadratic at worst, needs no extra memory, and Manacher's algorithm would make it linear."
