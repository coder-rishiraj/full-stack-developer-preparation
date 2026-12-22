---
problemId: cses-shortest-subsequence
title: Shortest Subsequence
source: cses
sourceUrl: https://cses.fi/problemset/task/1087
difficulty: medium
patterns: [additional, greedy, dynamic-programming, strings]
relatedLessons: [a10-local-vs-global, a11-subsequences, a11-1d-dp, a1-strings-stringbuilder]
companies: []
timeToSolve: 30
---

## 1. Problem restatement

You get a DNA string: a text of the letters A, C, G and T. A **subsequence** of it is what remains when you delete some letters and keep the order of the others. For example, `GTC` is a subsequence of `GATTCAG`: keep the letters at positions 0, 2 and 4.

Find a DNA string that is **not** a subsequence of the input, and make it as short as possible. If there are several, print any one of them.

**Example 1** (the CSES example)

- Input: `ACGTACGT`
- Output: `AAA`
- Why: there are only two A's, so `AAA` cannot be found. Every string of one or two letters can be found. `TTA` is another correct output.

**Example 2** (an extra example)

- Input: `GATTCAG`
- Output: `CC`
- Why: there is only one C. All four single letters occur, so one letter is not enough.

**What the problem statement guarantees**

- The input is one line with n letters, 1 ≤ n ≤ 10^6. All of them are A, C, G or T.
- The output is a DNA sequence too, so it uses only these four letters.
- Any shortest solution is accepted.
- Time limit: 1 second (memory limit 512 MB).

## 2. Practice first: try it before reading on

If you have not solved this yourself yet, stop here. The program is short, but the answer cannot be guessed from the examples. You need two arguments: why your string is missing, and why nothing shorter is missing.

**How to practise**

1. Set a timer for 30 minutes and talk out loud.
2. Write down when the answer has length 1. What must be true for the input, so that length 1 is not enough?
3. Find a string of 8 letters for which the answer has length 2, although every letter occurs twice.
4. Write a slow program that is certainly correct. You will need it to test your ideas.
5. Write a checker. Many outputs are right, so comparing with one expected text does not work.

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> You want to make the search for your string fail as early as possible. Which first letter forces the search to go furthest to the right?

> [!HINT] Hint 2: the kind of tool you need
> Read the input until you have seen all four letters. Every single letter can be found in this part. Now ask the same question for what comes after it. Cut the whole input into such parts, greedily.

> [!HINT] Hint 3: almost the whole plan
> Go through the letters and remember which of the four you have seen in the current part. When the fourth one shows up, write it down and start a new part. At the end, the last part misses at least one letter. Write one of those down too. Then explain why every string that is one letter shorter can be found.

**Check yourself before revealing the walkthrough**

- [ ] `AACCGGTT` gives a string of length 2, not 3
- [ ] `ACGT` gives a string of length 2
- [ ] `AAAA` gives one letter that is not A
- [ ] I can prove that no shorter answer exists
- [ ] My output has at most 250,001 letters, and I do not build it with `+` on strings

## 3. Interview script: understand the problem (≈3 min)

**Me:** I look for a string that can't be obtained by deleting letters from the input. As short as possible. Is it about subsequences, or about substrings, where the letters stand next to each other?

**Interviewer:** Subsequences. The letters keep their order, but there may be gaps.

**Me:** Good, that's a big difference. In `GATTCAG`, `GTC` counts as contained, although these letters are not neighbours. May my output contain other letters, like X?

**Interviewer:** No, only A, C, G and T.

**Me:** Otherwise "X" would always be the answer. And if one of the four letters is missing in the input, that letter alone is the answer?

**Interviewer:** Right. When is one letter not enough?

**Me:** When all four occur. Then I need at least two. Let me try `GATTCAG`. All four occur. With two letters: `CC` is missing, because there's only one C. `CT` is missing too, since there's no T after the C.

```text
position    0   1   2   3   4   5   6
letter      G   A   T   T   C   A   G

"CT":                       C   then only A, G: no T left
```

**Me:** The C is a good first letter, because it comes late. After it, little of the input is left.

**Interviewer:** Is the answer always a letter that is rare?

**Me:** I'm not sure. In `AACCGGTT` each letter occurs twice, so repeating one letter needs length 3. But `TA` is missing already, because all the T's come after the A's. So the order matters, not only the counts.

**Me:** Several outputs can be right. Is any of them fine?

**Interviewer:** Any of the shortest ones.

### Given constraints

| Constraint | How it shapes the solution |
|---|---|
| 1 ≤ n ≤ 10^6 | One pass, or a few. Anything quadratic is far too slow. |
| Four letters | "All letters seen" is a small state: four flags. |
| Any shortest string is accepted | I can choose the one that is easiest to prove. Tests need a checker. |
| Time limit 1 s | Read the line with a `BufferedReader`, and build the output in a `StringBuilder`. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| Subsequence, not substring | Gaps are allowed. What counts is what comes *after* a position. |
| Only the four DNA letters in the output | There is always an answer, but it can be long: up to n / 4 + 1 letters. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| The line may end with a line break or spaces | I trim it. |
| The empty string is not an answer | It is a subsequence of everything. |

### Edge cases I will keep in mind

- One letter: `C`.
- One letter of the alphabet is missing: `ACG`.
- The same letter again and again: `AAAA`.
- Each letter exactly once: `ACGT`.
- Equal letters stand together: `AACCGGTT`.
- The last part is complete, and nothing is left: `ACGTTGCA`.
- The longest answer: `ACGT` repeated 250,000 times.

## 4. Think out loud: from first idea to best solution

> "I could try all strings of length 1, then length 2, and so on, and test each one. That's correct, but the number of strings grows by a factor of 4 per letter. Then I think about one position: which first letter is best? The one after which the shortest missing string for the rest is shortest. That's a table from right to left, linear. And then I see that the best first letter is always the one that shows up last. So a single pass with four flags does it."

### Approach 1: Try all strings, short ones first (too slow)

#### What I say out loud

> "I generate all strings of length 1, 2, 3 and so on. For each one I test whether it's a subsequence, with one walk through the input. The first one that fails is the answer. It's shortest, because I tried all shorter ones before. But for length L there are 4 to the L strings."

#### Intuition

Testing one string is easy. Walk through the input and look for its first letter, then for the second one after that, and so on. Always take the *earliest* possible place. That leaves the most room for the rest, so if this fails, every other way fails as well. ([[a11-subsequences|Subsequences]] explains this test in detail.)

```text
input      G   A   T   T   C   A   G
"GTC"      G       T       C             found
"CC"                       C             no second C: "CC" is missing
```

#### Algorithm

1. For length = 1, 2, 3, …: generate all strings of this length in alphabetical order.
2. Test each one. Print the first that is not a subsequence, and stop.

#### Why it is correct

All strings of a smaller length were tested and found. So the first missing one has the smallest length. The search always ends: a string with n + 1 letters cannot be a subsequence of n letters.

#### Dry run

Input `GATTCAG`:

| String | Places of its letters | Subsequence? |
|---|---|---|
| A | 1 | yes |
| C | 4 | yes |
| G | 0 | yes |
| T | 2 | yes |
| AA | 1, 5 | yes |
| AC | 1, 4 | yes |
| AG | 1, 6 | yes |
| AT | 1, 2 | yes |
| CA | 4, 5 | yes |
| CC | 4, then none | no: print `CC` |

Ten strings were tested.

#### Java code

```java title="Approach 1: try all strings, short ones first (only for small inputs)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;

public class Main {
    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        String s = in.readLine().trim();
        for (int length = 1; ; length++) {               // short strings first
            String absent = firstAbsent(s, "", length);
            if (absent != null) {
                System.out.println(absent);
                return;
            }
        }
    }

    /** The first string with this many letters after `prefix` that is no subsequence, or null. */
    private static String firstAbsent(String s, String prefix, int missing) {
        if (missing == 0) {
            return isSubsequence(prefix, s) ? null : prefix;
        }
        for (char c : "ACGT".toCharArray()) {
            String absent = firstAbsent(s, prefix + c, missing - 1);
            if (absent != null) {
                return absent;
            }
        }
        return null;
    }

    private static boolean isSubsequence(String t, String s) {
        int matched = 0;
        for (int i = 0; i < s.length() && matched < t.length(); i++) {
            if (s.charAt(i) == t.charAt(matched)) {
                matched++;                               // take the earliest possible place
            }
        }
        return matched == t.length();
    }
}
```

#### Time complexity

**O(4ᴸ · n) in the worst case**, where L is the length of the answer. All 4 + 16 + … + 4^(L − 1) shorter strings are tested, with up to n steps each. For `ACGT` repeated 6 times, the answer has 7 letters, and I counted 5,461 tests. L can be 250,001 for the largest input. Even L = 20 is out of reach.

#### Space complexity

**O(L²) auxiliary space** at most: the recursion is L + 1 calls deep, and each keeps its own prefix. The input itself is not counted.

#### The bridge to the next approach

> "The test always takes the earliest place for each letter. So after the first letter, the only thing that matters is the position where it was found. Many strings land at the same position, and from there the question is the same: what is the shortest string missing in the *rest*? There are only n + 1 different rests. So let me solve the question once for each of them, from right to left."

### Approach 2: The shortest missing string for every suffix

#### What I say out loud

> "Let shortest[i] be the length of the shortest string that is missing in the part from position i on. I choose a first letter. If it doesn't occur any more, I'm done with length 1. Otherwise I jump behind its next occurrence and need shortest of that position. I take the best of the four letters, plus 1. I fill the table from right to left, and I remember the best letter to rebuild the string. That's four steps per position."

#### Intuition

You stand at a position and choose the next letter of your string. The search for it jumps to its next occurrence and stands right behind it. If there is none, the search has failed. That is what you want.

For `GATTCAG` at position 0 there are four choices:

```mermaid title="GATTCAG: the four choices for the first letter"
flowchart LR
    S["position 0"] -->|"A"| P2["position 2, rest TTCAG: needs 2 more"]
    S -->|"C"| P5["position 5, rest AG: needs 1 more"]
    S -->|"G"| P1["position 1, rest ATTCAG: needs 2 more"]
    S -->|"T"| P3["position 3, rest TCAG: needs 2 more"]
    P5 -->|"C"| F["no C left: the search fails"]
```

Notice that C jumps furthest and leaves the shortest rest. The path at the bottom spells the answer `CC`.

Solving the question for every rest, and building longer ones from shorter ones, is [[a11-1d-dp|dynamic programming]].

#### Algorithm

1. `after[c]` is the position right behind the next occurrence of the letter c, or n + 1 if there is none. In the beginning, all four are n + 1.
2. `shortest[n + 1] = 0`: the search has failed already, nothing more is needed.
3. For i from n down to 0:
   - if i < n, set `after` for the letter at position i to i + 1;
   - find the letter c with the smallest `shortest[after[c]]`;
   - `shortest[i] = shortest[after[c]] + 1`. Store c and the jump.
4. Start at position 0 and follow the stored jumps to n + 1. Print the letters on the way.

#### Why it is correct

**Claim:** `shortest[i]` is the smallest length of a string that is missing in the part from i on.

Take any string with the first letter c. If c does not occur from i on, the string is missing, and c alone would be enough. If c occurs, the earliest place is best for the search. So the string is missing exactly if the rest of it is missing from `after[c]` on. For that, `shortest[after[c]]` letters are needed. The code takes the minimum over all four first letters.

All values on the right side belong to positions larger than i, so they are finished.

#### Dry run

Input `GATTCAG`, n = 7. "–" means that the letter does not occur any more; the code stores 8 there. With equal values the code takes the letter that comes first in the alphabet.

| i | Letter | after A, C, G, T | shortest of these | shortest[i] | Best letter, jump to |
|---|---|---|---|---|---|
| 7 | (end) | –, –, –, – | 0, 0, 0, 0 | 1 | A, 8 |
| 6 | G | –, –, 7, – | 0, 0, 1, 0 | 1 | A, 8 |
| 5 | A | 6, –, 7, – | 1, 0, 1, 0 | 1 | C, 8 |
| 4 | C | 6, 5, 7, – | 1, 1, 1, 0 | 1 | T, 8 |
| 3 | T | 6, 5, 7, 4 | 1, 1, 1, 1 | 2 | A, 6 |
| 2 | T | 6, 5, 7, 3 | 1, 1, 1, 2 | 2 | A, 6 |
| 1 | A | 2, 5, 7, 3 | 2, 1, 1, 2 | 2 | C, 5 |
| 0 | G | 2, 5, 1, 3 | 2, 1, 2, 2 | 2 | C, 5 |

From position 0: letter C, jump to 5. From position 5: letter C, jump to 8. Output `CC`.

#### Java code

```java title="Approach 2: the shortest missing string for every suffix"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;

public class Main {
    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        String s = in.readLine().trim();
        int n = s.length();
        int[] shortest = new int[n + 2];                 // answer length for s[i..]; n + 1: failed
        int[] jump = new int[n + 1];                     // where we stand after the best letter
        char[] letter = new char[n + 1];                 // the best first letter
        int[] after = {n + 1, n + 1, n + 1, n + 1};      // position after the next A, C, G, T
        for (int i = n; i >= 0; i--) {
            if (i < n) {
                after["ACGT".indexOf(s.charAt(i))] = i + 1;
            }
            int best = 0;
            for (int c = 1; c < 4; c++) {
                if (shortest[after[c]] < shortest[after[best]]) {
                    best = c;
                }
            }
            shortest[i] = shortest[after[best]] + 1;
            jump[i] = after[best];
            letter[i] = "ACGT".charAt(best);
        }
        StringBuilder answer = new StringBuilder();
        for (int i = 0; i <= n; i = jump[i]) {
            answer.append(letter[i]);
        }
        System.out.println(answer);
    }
}
```

#### Time complexity

**O(4 · n) = O(n) in the worst case.** For each of the n + 1 positions the code compares four values. With an alphabet of σ letters it would be O(σ · n). For n = 10^6 that is some 10^7 simple steps, well within the time limit by the rough guide of 10⁸ steps per second.

#### Space complexity

**O(n) auxiliary space**: two `int` arrays and a `char` array, about 10 MB for n = 10^6. The limit is 512 MB.

#### The bridge to the next approach

> "This is fast enough. But look at the column shortest[i], read by growing i: 2, 2, 2, 2, 1, 1, 1, 1. It never grows on the way to the right, because a shorter rest can't contain more. So the best jump is always the *longest* jump. The best first letter is the one whose first occurrence comes last. I can find that letter while walking to the right: it's the fourth different letter that I meet. So I don't need the table."

### Approach 3: Cut into blocks with all four letters (recommended)

#### What I say out loud

> "I walk through the input and collect the letters I've seen. When I have all four, the block is complete. The letter that completed it goes into the answer, and I start a new block. At the end, the last block misses at least one letter. I append one of those. If there are k complete blocks, the answer has k + 1 letters. It can't be shorter: any string with k letters can take one letter from each block."

#### Intuition

A **block** ends as soon as it contains A, C, G and T. Two things are true for it:

- Every letter can be found in it. So each block can serve one letter of *any* string.
- Its last letter occurs only once in it, at the very end. Otherwise the block would have been complete earlier. So looking for that letter uses up the whole block.

```text
input ACGTTGCAGG

| A C G T | T G C A | G G |
        ^         ^    rest: A, C and T are missing
        T         A    A

answer  T A A

search for T A A:  T at the end of block 1, A at the end of block 2,
                   and there is no A in the rest: not found
```

This is a **greedy** algorithm: each block is closed as early as possible, and never changed.

Some shorter ideas fail. I ran each of them:

| Rule | Input | A shortest answer | The rule prints | What goes wrong |
|---|---|---|---|---|
| Repeat the rarest letter, once more than it occurs | `AACCGGTT` | `TA` | `AAA` | missing, but too long; the order is ignored |
| Take the first letter of each block instead of the last | `GATTCAG` | `CC` | `GC` | it is a subsequence |
| Cut into pieces of four letters each | `AACCGGTT` | `TA` | `A` | it is a subsequence; blocks have different lengths |

#### Algorithm

1. No letter is seen, the count is 0, the answer is empty.
2. For each letter of the input: if it was not seen in this block, mark it and increase the count. If the count is 4, append the letter to the answer, and forget all marks.
3. Append any letter that is not marked now. There is one, because a block with four marks would have been closed.
4. Print the answer.

#### Why it is correct

Let k be the number of complete blocks. The answer has k + 1 letters. Two things must be shown.

**Nothing shorter is missing (lower bound).** Take any string t with at most k letters. Find its first letter in block 1, its second letter in block 2, and so on. Every block contains all four letters, so this always works, and the blocks stand in the right order. So t is a subsequence. Therefore a missing string has at least k + 1 letters.

**The printed string is missing (upper bound).** Search for it, and take the earliest place for each letter.

- The first letter is the one that completed block 1. In block 1 it occurs only at the last position. So the search stands at the end of block 1.
- From there, the second letter occurs first at the end of block 2, for the same reason. And so on. After k letters the search stands at the end of block k.
- The last letter does not occur in the rest. The search fails.

The earliest places are the best ones for a search. So if this search fails, no other can succeed.

Both bounds are k + 1, so the answer is a shortest one.

**The 25-second version to say to the interviewer:**

> "I cut the input into k blocks that each contain all four letters, plus a rest that doesn't. Any string of k letters is a subsequence: take one letter from each block. So I need k + 1. And my string is missing: its i-th letter occurs in block i only at the very end, so the search needs the whole block for each letter. After k letters only the rest is left, and the last letter doesn't occur there."

#### Dry run

Input `GATTCAG`:

| i | Letter | New in this block? | Seen afterwards | Answer |
|---|---|---|---|---|
| 0 | G | yes | G | |
| 1 | A | yes | A, G | |
| 2 | T | yes | A, G, T | |
| 3 | T | no | A, G, T | |
| 4 | C | yes, the fourth | none, a new block begins | C |
| 5 | A | yes | A | C |
| 6 | G | yes | A, G | C |
| end | | C and T are missing, take the first | | CC |

Output `CC`. For the CSES example `ACGTACGT` there are two blocks, both completed by T, and the rest is empty. The output is `TTA`. It differs from the sample output `AAA`, and it is equally short.

#### Java code

```java title="Approach 3: cut into blocks with all four letters (recommended)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;

public class Main {
    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        String s = in.readLine().trim();
        StringBuilder answer = new StringBuilder();
        boolean[] seen = new boolean[4];                 // letters of the current block
        int count = 0;
        for (int i = 0; i < s.length(); i++) {
            int c = "ACGT".indexOf(s.charAt(i));
            if (!seen[c]) {
                seen[c] = true;
                count++;
                if (count == 4) {                        // the block is complete
                    answer.append(s.charAt(i));
                    seen = new boolean[4];
                    count = 0;
                }
            }
        }
        int missing = 0;
        while (seen[missing]) {
            missing++;                                   // at most 3 letters are marked here
        }
        answer.append("ACGT".charAt(missing));
        System.out.println(answer);
    }
}
```

#### Time complexity

**O(n) in the worst case**: one pass, with a lookup in a text of 4 letters per step. A new array of 4 flags is created at most n / 4 times. For n = 10^6 this is some 10^6 to 10^7 simple steps, a small part of a second by the rough guide.

#### Space complexity

**O(1) auxiliary space** besides the input and the output: four flags and a counter. The output has at most n / 4 + 1 letters, because a block needs at least four. This program stores the whole line. It could also read letter by letter.

## 5. Comparison table

n = length of the input, at most 10^6. L = length of the answer, at most n / 4 + 1. Nothing depends on chance.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Try all strings, short ones first | exponential in L | O(4ᴸ · n) | O(L²) |
| 2. The shortest missing string for every suffix | O(n) | O(n), four comparisons per position | O(n) |
| 3. Cut into blocks with all four letters | O(n) | O(n) | O(1) besides input and output |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Try all strings, short ones first | Correct by its definition | Works only for very short answers | As a judge for small tests |
| 2. The shortest missing string for every suffix | Needs no clever insight; can also find the alphabetically first answer, or count the answers | Arrays of size n; the string must be rebuilt | For questions about all suffixes, or if the greedy idea does not come |
| 3. Cut into blocks with all four letters | Shortest program, almost no memory, works on a stream | Needs a proof in two parts | The answer |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 3, with both halves of the proof. An interviewer will ask for them, because the code alone looks like a trick.

**Is it optimal?** Yes. In the worst case a correct algorithm must look at essentially every letter. In `ACGACG…ACG` without any T, the answer is `T`. One changed letter anywhere makes it wrong. So O(n) time cannot be improved.

**When another one is better in practice:** if you need the alphabetically first answer, or the number of answers, use Approach 2. If you must answer the question for many parts of the same text, see the follow-ups.

**When to stop:** after Approach 3. If you found it early, do not present the table. Say in one sentence that a DP over the suffixes exists.

## 7. Interview script: code it and test it

### What I say while coding

> "I read the line with a `BufferedReader` and trim it."

> "I need four flags and a count. The flags say which letters occurred in the current block."

> "Only a letter that is new in this block changes something. If it's the fourth, the block is complete: append this letter, clear the flags, set the count to 0."

> "After the loop I look for a letter that isn't marked. There is always one. If the last block was complete, nothing is marked, and I take A."

> "I collect the answer in a `StringBuilder`. It can have 250,001 letters, and joining strings with plus would copy it again and again."

### Testing out loud

**Normal case:** `GATTCAG`. Block `GATTC`, completed by C. The rest `AG` misses C. Output `CC`. Correct.

**One letter:** `C`. No block. The rest misses A. Output `A`. Correct.

**One letter of the alphabet is missing:** `ACG`. No block. The first unmarked letter is T. Output `T`. Correct.

**The same letter:** `AAAA`. A is marked. Output `C`. Correct.

**Each letter once:** `ACGT`. One block, completed by T. The rest is empty. Output `TA`. No A comes after the T. Correct.

**Equal letters together:** `AACCGGTT`. The block is `AACCGGT`, completed by the first T. The rest is `T`. Output `TA`. Length 2, although each letter occurs twice. Correct.

**The last part is complete:** `ACGTTGCA`. Blocks `ACGT` and `TGCA`, completed by T and A. The rest is empty. Output `TAA`. The search takes the first T, then the last A, and nothing is left. Correct.

**The longest answer:** `ACGT` repeated 250,000 times. 250,000 blocks, output `TTT…TA` with 250,001 letters. My tests check this case with n = 10^6. Correct.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 3 min | Subsequence, not substring; four letters; any answer |
| Small examples | 4 min | When is length 1 enough? When is length 2 enough? |
| Correct but slow | 3 min | All strings by length, with the subsequence test |
| Think per position | 5 min | Which first letter jumps furthest? |
| Blocks | 4 min | Cut greedily |
| Prove both halves | 4 min | One letter per block; the last letter of a block |
| Code | 4 min | One loop, four flags |
| Trace | 4 min | `GATTCAG`, `ACGT`, `AACCGGTT` |
| Challenges and follow-ups | the rest, about 14 min | Larger alphabet, stream, queries |

**Where the time should go:** into the question "when is length 1 not enough?" The answer, "when all four letters occur", is the definition of a block. The rest follows from repeating it.

**If you get stuck:**

1. Ask for the condition for length 1, then for length 2. Write both in words. The second one contains the first one.
2. Think like an opponent: you choose letters so that the search runs out of text. Which letter costs it the most text?
3. If the greedy idea does not come, write the table from right to left. It is linear and passes the limits.
4. Test each idea on `AACCGGTT`. It breaks the ideas that only count letters.

## 9. Interviewer challenges

### About the proof

#### Why can't there be a shorter answer?

**What they are testing:** whether you know that a valid answer and a shortest answer are two different claims.

**How to reason:** you must show that *every* string of k letters is a subsequence, not only the ones you tried.

**What I say:** "There are k complete blocks. Take any string with k letters. Its first letter is in block 1, because all four letters are there. Its second letter is in block 2, and so on. The blocks follow each other, so the order is right. So all strings of length k can be found, and all shorter ones as well."

**Nuance:** the bound holds for any way of cutting the input into parts with all four letters. Greedy cutting gives the largest number of parts, and only for that number can the bound be reached.

#### Why do you append the letter that completes the block, and not any letter of it?

**What they are testing:** whether you understand the other half of the proof.

**How to reason:** follow the search. Where does it stand after each letter?

**What I say:** "That letter occurs in the block only at its last position. So the search for it uses up the whole block. Any other letter occurs earlier. Then the search keeps a part of the block, and may find the next letter there. For `GATTCAG`, starting with G would give `GC`, and that is contained."

**Nuance:** sometimes another letter also works by luck. For `ACGTACGT` the first letters of the blocks give `AAA`, a correct answer. One example that works is not a proof.

### About the implementation

#### Your output differs from the sample. How do you test such a program?

**What they are testing:** testing when many answers are right.

**How to reason:** list the properties of a right answer, and check them one by one.

**What I say:** "I check the output, not the text. It must consist of A, C, G and T. It must fail the subsequence test. And its length must be the minimum. The minimum comes from a second, independent method: for short inputs I collect all subsequences in a set, for long ones I use the table from right to left. I also give the checker wrong answers, to see that it refuses them."

**Nuance:** checking only that the output is missing is not enough. `AAA` for `AACCGGTT` is missing, and still wrong, because `TA` is shorter.

#### How long can the answer get, and does it matter?

**What they are testing:** whether you think about the output as well.

**How to reason:** a block needs at least four letters.

**What I say:** "At most n / 4 + 1, so 250,001 letters. That's small enough to print, but large enough to be careful. If I built it with plus on strings, each step would copy everything so far, about 3 · 10^10 letters in total. A `StringBuilder` appends in constant time on average."

**Nuance:** for random text the answer is shorter. A random string of 10^6 letters that I generated had 119,804 blocks, about 8.3 letters per block.

## 10. Follow-up questions the interviewer might ask

**"The alphabet has σ letters instead of 4."**
The same algorithm. A block is complete when σ different letters were seen. Clearing the flags costs σ per block, but a block has at least σ letters, so it is still O(n) in total. Space O(σ). The answer has at most n / σ + 1 letters.

**"The text is a stream that you can't store."**
Approach 3 reads each letter once and never goes back. It needs four flags. If even the answer is too long to store, write each letter out as soon as its block is complete. O(n) time, O(1) space.

**"Print the alphabetically first among the shortest answers."**
Use Approach 2. It chooses the smallest letter among the best ones at every step, and that is the alphabetically first answer. For 300 random short inputs it printed the same strings as Approach 1, which tries them in alphabetical order. O(n) time, O(n) space.

**"How many shortest answers are there?"**
Store a second number for each position: the number of shortest missing strings from there on. It is the sum over all letters that reach the minimum. For `ACGTACGT` this gives 20. The numbers can get huge, so count modulo a prime. O(n) time, O(n) space.

**"Many queries: what is the length for the part from l to r?"**
For each position, store where the block that begins there ends. A query follows these jumps while they stay inside the part. Store jumps of 1, 2, 4, … blocks in a table. Then each query takes O(log n), after O(n log n) time and space for the table.

**"What is the shortest *substring* that does not occur?"**
A different problem: no gaps are allowed. A text of n letters has at most n substrings of each length. For length 10 there are 4^10 = 1,048,576 strings, more than 10^6. So the answer has at most 10 letters. For each length from 1 to 10, mark the substrings that occur, as numbers with 2 bits per letter. O(n · log n) time, O(n) space.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Only counting letters.** For `AACCGGTT`, "repeat the rarest letter" gives `AAA`. The string `TA` is shorter, because no A comes after a T.
- **Confusing subsequence and substring.** `GG` does not stand together anywhere in `GATTCAG`, but it is a subsequence.
- **Proving only one half.** "My string is missing" does not show that it is shortest. "Every string of k letters is contained" does not show that yours is missing.
- **Expecting the sample output.** For `ACGTACGT` this program prints `TTA`, the sample shows `AAA`. Both are right.

### Implementation mistakes

> [!MISTAKE] Forgetting the last letter
> If the program prints only the letters that completed blocks, `ACGT` gives `T`, which is contained. With k blocks, a string of k letters is always a subsequence. The letter that is missing in the rest must be added.

- **Appending a fixed letter at the end.** Always `A` gives `CA` for `GATTCAG`. The rest is `AG`, so the A is found.
- **Not clearing the flags after a block.** Then no letter is ever new again. For `ACGT`, all four flags are still set after the loop, and the search for a missing letter runs out of the array: `ArrayIndexOutOfBoundsException`.
- **Not setting the count back to 0.** The count goes on to 5, and a second block is never recognised. `ACGTACGT` ends with the same exception.
- **Building the answer with `answer += c`.** The time becomes quadratic in the length of the answer.

## 12. Pattern recognition

**The pattern:** greedy blocks. Close a part as soon as it can serve every possible request. The number of parts gives a bound, and the element that closed each part gives an example that reaches it.

**Signals in the problem statement:**

- "Shortest string that is *not* …": you need a bound for all strings and one example.
- Subsequences: only the earliest place of each letter matters.
- A small alphabet, so "all letters seen" is easy to test.

**Related problems in this list:**

- [[cses-missing-coin-sum|Missing Coin Sum]]: also asks for the smallest thing that cannot be made, with a greedy proof that everything smaller can.
- [[nc-partition-labels|Partition Labels]]: cuts a text greedily into parts, closing each one as early as possible.
- [[cses-distinct-values-subsequences|Distinct Values Subsequences]]: subsequences again, there counted instead of avoided.
- [[nc-longest-common-subsequence|Longest Common Subsequence]]: subsequences of two texts, where a table is really needed.
- [[nc-minimum-window-substring|Minimum Window Substring]]: also keeps track of whether all required letters are present.

**Takeaway:** to make something impossible with as few steps as possible, use the choice that costs the other side the most in each step.

## 13. 60-second revision card

**Key insight:** cut the text into blocks that end as soon as all four letters were seen. With k blocks, every string of k letters is contained. The closing letters of the blocks, plus a letter missing in the rest, are not.

**Invariant:** the search for the answer so far ends exactly at the end of the last complete block.

**Complexity:** O(n) time, O(1) auxiliary space besides input and output.

**Code skeleton:**

```java title="Shortest Subsequence: the core"
import java.util.Scanner;

public class Main {
    public static void main(String[] args) {
        String s = new Scanner(System.in).next();        // use fast input when you submit
        StringBuilder answer = new StringBuilder();
        int seen = 0;                                    // one bit per letter of the block
        for (char c : s.toCharArray()) {
            seen |= 1 << "ACGT".indexOf(c);
            if (seen == 0b1111) {                        // c completes the block
                answer.append(c);
                seen = 0;
            }
        }
        int missing = 0;
        while ((seen >> missing & 1) == 1) missing++;
        System.out.println(answer.append("ACGT".charAt(missing)));
    }
}
```

**Main traps:**

- The answer has k + 1 letters: do not forget the last one.
- Take the letter that closes a block, not the one that opens it.
- The last letter must be missing in the rest. It is not always A.
- Clear the flags and the count together.
- Test with a checker: missing, and of minimal length.

**What to say in one breath:** "I collect letters until I have all four. That closes a block, and the closing letter goes into the answer. At the end I add a letter that the rest doesn't contain. Any string with one letter per block can be found, so k letters are never enough. Mine fails, because each closing letter occurs only at the very end of its block. One pass, four flags."
