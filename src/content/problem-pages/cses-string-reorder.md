---
problemId: cses-string-reorder
title: String Reorder
source: cses
sourceUrl: https://cses.fi/problemset/task/1743
difficulty: medium
patterns: [introductory, greedy, counting, strings]
relatedLessons: [a10-local-vs-global, a10-heap-greedy, a2-frequency-counting, a1-strings-stringbuilder, a9-permutations]
companies: []
timeToSolve: 35
---

## 1. Problem restatement

You get a string of capital letters. Put all its letters into a new order in which no two neighbours are equal. Among all such orders, print the one that comes first in the dictionary. If there is no such order, print `-1`.

**Example 1** (the CSES example)

- Input: `HATTIVATTI`
- Output: `AHATITITVT`
- Why: it uses the same ten letters, no two neighbours are equal, and no valid order comes earlier in the dictionary.

**Example 2** (an extra example)

- Input: `CACBCA`
- Output: `ACACBC`
- Why: the letters are two `A`s, one `B` and three `C`s. An answer that starts with `AB` would have `A`, `C`, `C`, `C` left, and one `A` cannot keep three `C`s apart. So the second letter must be `C`.

**What the problem statement guarantees**

- The only line has a string of length n, with 1 ≤ n ≤ 10^6.
- All characters are letters from `A` to `Z`.
- Output: the lexicographically minimal string without equal neighbours, or `-1`.
- Time limit: 1 second (memory limit 512 MB).

## 2. Practice first: try it before reading on

If you have not solved this yet, stop here and try. Finding some valid order is one task. Finding the first one in the dictionary is another. Notice where the two pull in different directions.

**How to practise**

1. Set a timer for 35 minutes and talk out loud.
2. Do `AABCCC` by hand. Write down for each place why you did not take a smaller letter.
3. Find the shortest string for which "always take the smallest letter" fails.
4. Write a slow version that is surely right. You will need it for testing.
5. Then count the steps of your fast version for 10^6 letters.

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> Work from left to right. A smaller letter in an early place is worth more than anything that happens later. So the only reason to refuse the smallest letter is that the rest could not be finished.

> [!HINT] Hint 2: the kind of tool you need
> Whether the rest can be finished depends only on how many copies of each letter are left and on the letter you wrote last. Find a condition on these counts. Think of r places and one letter with k copies: how large may k be?

> [!HINT] Hint 3: almost the whole plan
> Before a place is filled, m letters are left. If some letter has (m + 1) / 2 copies left, it needs every second place from now on, so it must come now. Otherwise take the smallest letter that differs from the last one. Check once at the start that no letter has more than (n + 1) / 2 copies.

**Check yourself before revealing the walkthrough**

- [ ] `ABB` gives `BAB`, and `ABBB` gives `-1`
- [ ] `AABCCC` gives `ACACBC`
- [ ] A single letter is printed as it is
- [ ] I can prove that my program never gets stuck
- [ ] My program needs a small, fixed number of steps per place

## 3. Interview script: understand the problem (≈3 min)

**Me:** I reorder the letters so that no two neighbours are equal, and I want the first such string in the dictionary. All letters must be used?

**Interviewer:** Yes, all of them.

**Me:** So all candidates have the same length. Then "first in the dictionary" means: compare from the left, and at the first difference the smaller letter wins. That tells me something. A better letter in place 0 beats everything after it.

**Interviewer:** What does that suggest?

**Me:** Going from left to right and taking the smallest letter each time, if it differs from the previous one. Let me try to break it. `ABB`: I take `A`, then `B`, and then only a `B` is left. Stuck. But `BAB` is valid. So "smallest first" is wrong.

**Interviewer:** How would you repair it?

**Me:** I may take a letter only if the rest can still be finished. Let me do `AABCCC` by hand.

```text
place 0:  A          left: A B C C C     fine: A C B C ... can go on
place 1:  B ?        left: A C C C       three C need two separators
          C          left: A B C C       fine
place 2:  A          left: B C C         fine: C B C
place 3:  B ?        left: C C           two C in a row
          C          left: B C           fine
place 4:  B          left: C
place 5:  C                              A C A C B C
```

**Me:** Twice I had to skip `B`, because the `C`s were running out of separators. So the answer is `ACACBC`. The real question is how to see this quickly.

**Interviewer:** How long can the string be?

**Me:** 10^6 letters in one second. So I have maybe a hundred simple steps per place. The alphabet has only 26 letters, so looking at all counts once per place is affordable.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| 1 ≤ n ≤ 10^6 | Trying orders is out. Even n² steps are far too many. About 26 steps per place are fine. |
| Letters `A`–`Z` | 26 counters describe the input. Their order in the input plays no role. |
| The lexicographically minimal order | One correct output. I may not choose any valid order. |
| Print `-1` if impossible | I must detect this case before I print anything. |
| Time limit 1 s | Read the line with `BufferedReader`, build the answer in one buffer, print once. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| All letters must be used | Leaving out surplus letters is not allowed. All candidates have the same length. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| The line may end with a space or a carriage return | I call `trim()`. Then a stray character cannot become a wrong array index. |

### Edge cases I will keep in mind

- One letter: `Q`.
- Two equal letters: `AA`, which is impossible.
- The most frequent letter is not the smallest: `ABB`.
- One copy too many: `ABBB`.
- All letters different: `ZYX`.
- Nothing is critical at first, but later it is: `AABBCC`.

## 4. Think out loud: from first idea to best solution

> "I start with the definition: go through all orders in dictionary order and stop at the first valid one. That's hopeless for long strings, but it's right. Then I build the answer letter by letter, and test each letter by trying to finish the rest. Then I replace this test by a condition on the counts. At the end I look closely at the condition and see that at most one letter can ever be critical."

### Approach 1: Try all orders, starting with the smallest (too slow)

#### What I say out loud

> "I sort the letters. That is the first order in the dictionary. While it has two equal neighbours, I go to the next order. The first valid one is the answer, because all earlier ones were invalid. If I run out of orders, I print -1."

#### Intuition

A dictionary lists words in a fixed sequence. I turn the pages from the front and stop at the first word that fits the rule.

The step to the next order is a known procedure, called **next permutation**. Look at the end of the word. The longest falling part at the end is already as large as it can be. So the letter before it has to grow. Swap it with the smallest larger letter behind it, and make the end small again by reversing it.

```text
A B C C C A        falling end: C C C A,   letter before it: B
    ^
A C C C B A        swap B with the smallest larger letter: C
A C A B C C        reverse the end: this is the next order
```

If the whole word is falling, it was the last order.

#### Algorithm

1. Sort the letters.
2. If no two neighbours are equal, print the word and stop.
3. Go to the next order. If there is none, print `-1`. Otherwise repeat step 2.

#### Why it is correct

- **Only valid answers:** a word is printed only after all neighbours have been compared.
- **It is the smallest:** the orders come in dictionary order, and none is left out. Every order before the printed one was invalid.
- **`-1` is right:** it is printed only after all orders have failed. Equal letters do not create duplicate orders, because the procedure needs a letter that is strictly larger.

#### Dry run

`CACBCA`, sorted `AABCCC`.

| Order | Word | Equal neighbours |
|---|---|---|
| 1 | `AABCCC` | `A` at 0 and 1 |
| 2 | `AACBCC` | `A` at 0 and 1 |
| 3 | `AACCBC` | `A` at 0 and 1 |
| 4 | `AACCCB` | `A` at 0 and 1 |
| 5 | `ABACCC` | `C` at 3 and 4 |
| 6 | `ABCACC` | `C` at 4 and 5 |
| 7 | `ABCCAC` | `C` at 2 and 3 |
| 8 | `ABCCCA` | `C` at 2 and 3 |
| 9 | `ACABCC` | `C` at 4 and 5 |
| 10 | `ACACBC` | none |

Prints `ACACBC`, after 10 of the 60 orders. The rows 5 to 8 all start with `AB`. None of them could work, and the program finds that out four times.

#### Java code

```java title="Approach 1: all orders in dictionary order (only for small strings)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.Arrays;

public class Main {
    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        char[] text = in.readLine().trim().toCharArray();
        Arrays.sort(text);                           // the first order in the dictionary
        System.out.println(firstGood(text));
    }

    static String firstGood(char[] text) {
        do {
            if (noEqualNeighbours(text)) return new String(text);
        } while (nextOrder(text));
        return "-1";
    }

    static boolean noEqualNeighbours(char[] text) {
        for (int i = 1; i < text.length; i++) {
            if (text[i] == text[i - 1]) return false;
        }
        return true;
    }

    /** Changes text into the next order in the dictionary. Returns false if it was the last one. */
    static boolean nextOrder(char[] text) {
        int i = text.length - 2;
        while (i >= 0 && text[i] >= text[i + 1]) i--;            // the falling end cannot grow
        if (i < 0) return false;
        int j = text.length - 1;
        while (text[j] <= text[i]) j--;                          // the smallest larger letter behind i
        swap(text, i, j);
        for (int a = i + 1, b = text.length - 1; a < b; a++, b--) swap(text, a, b);
        return true;
    }

    static void swap(char[] text, int a, int b) {
        char letter = text[a];
        text[a] = text[b];
        text[b] = letter;
    }
}
```

#### Time complexity

**O(n · P)** in the worst case, where P is the number of different orders: n! divided by the factorial of each letter's count. Each order costs O(n) for the test and for the next step. For `HATTIVATTI` P is 37,800, and the answer is the 876th order. For 20 different letters P is about 2.4 · 10^18. If the answer is `-1`, all orders are visited.

#### Space complexity

**O(n)** for the word.

#### The bridge to the next approach

> "The program rejects many words for the same reason. After `AB`, the three `C`s cannot be separated, whatever comes next. I want to know this when I write the `B`, not at the end. So I fix one letter at a time. For each place I try the letters from `A` on, and ask one question: can the rest be finished? If yes, I keep the letter for good. How do I answer the question? I know a method that finds some valid order if there is one: always take the letter with the most copies left. I can use it as a test."

### Approach 2: Fix letter by letter, and test by building the rest (too slow)

#### What I say out loud

> "For each place I go through the letters from `A` to `Z`. A letter that is left and differs from the previous one is a candidate. I take it out of the counts and try to build any valid rest, always with the most frequent letter. If that works, the candidate is the right letter for this place. If not, I put it back and try the next one."

#### Intuition

Two different rules work together here, and it helps to keep them apart:

- **What goes into the answer:** the smallest letter that leaves a rest that can be finished.
- **How I test the rest:** I build one example of a rest. For this, the most frequent letter is the best choice, because it is the hardest one to place. The example is thrown away.

The second rule is the solution of [[nc-reorganize-string|Reorganize String]], where any valid order is accepted.

This is a **greedy** method: it decides for one place and never changes the decision. The test is what makes the decision safe.

#### Algorithm

1. Count the letters.
2. For each place, try the letters from `A` to `Z`. Skip letters that are used up or equal to the last one.
3. Take the letter out of the counts. Copy the counts and fill the rest: always the letter with the most copies left that differs from the one before.
4. If the rest can be filled, keep the letter and go to the next place. If not, put it back.
5. If no letter works, print `-1`.

#### Why it is correct

- **The test is reliable.** If it fills the rest, a valid rest exists, because the test has built one. If it gets stuck, no valid rest exists. I prove this in Approach 3, together with the condition on the counts.
- **The answer is the smallest.** All valid words have the same length. In place 0, the program takes the smallest letter with which some valid word starts. So every valid word that starts differently is larger. Among the words with this first letter, the same argument holds for place 1, and so on.
- **`-1` is right.** If a valid word exists, its first letter passes the test. After that, there is always a letter that passes, because the test has shown a complete rest. So "no letter works" can only happen in place 0, and it means that no word exists.

#### Dry run

`CACBCA`. The counts are those after the candidate has been taken out.

| Place | Candidate | Left A, B, C | The rest built as a test | Decision |
|---|---|---|---|---|
| 0 | `A` | 1, 1, 3 | `CACBC` | keep `A` |
| 1 | `B` | 1, 0, 3 | `CAC`, then stuck | put back |
| 1 | `C` | 1, 1, 2 | `ACBC` | keep `C` |
| 2 | `A` | 0, 1, 2 | `CBC` | keep `A` |
| 3 | `B` | 0, 0, 2 | `C`, then stuck | put back |
| 3 | `C` | 0, 1, 1 | `BC` | keep `C` |
| 4 | `B` | 0, 0, 1 | `C` | keep `B` |
| 5 | `C` | 0, 0, 0 | nothing left | keep `C` |

Prints `ACACBC`. In place 1, `A` is not a candidate, because it is the last letter.

#### Java code

```java title="Approach 2: test each letter by building the rest (only for small n)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;

public class Main {
    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        String s = in.readLine().trim();
        int[] left = new int[26];
        for (int i = 0; i < s.length(); i++) left[s.charAt(i) - 'A']++;
        System.out.println(smallest(left, s.length()));
    }

    static String smallest(int[] left, int n) {
        StringBuilder out = new StringBuilder(n);
        int last = -1;                               // the letter in the previous place
        for (int rest = n; rest > 0; rest--) {
            int pick = -1;
            for (int c = 0; c < 26 && pick == -1; c++) {
                if (c == last || left[c] == 0) continue;
                left[c]--;                           // try it
                if (canBuildRest(left, c, rest - 1)) pick = c;
                else left[c]++;                      // no way to finish: put it back
            }
            if (pick == -1) return "-1";
            out.append((char) ('A' + pick));
            last = pick;
        }
        return out.toString();
    }

    /** Tries to place all letters that are left behind the letter last, most copies first. */
    static boolean canBuildRest(int[] left, int last, int rest) {
        int[] copy = left.clone();
        while (rest-- > 0) {
            int most = -1;
            for (int c = 0; c < 26; c++) {
                if (c != last && copy[c] > 0 && (most == -1 || copy[c] > copy[most])) most = c;
            }
            if (most == -1) return false;            // only copies of last are left
            copy[most]--;
            last = most;
        }
        return true;
    }
}
```

#### Time complexity

**O(26² · n²)** in the worst case. There are n places and up to 25 candidates for each. One test fills up to n places, and each of them looks at 26 counters. Even if the first candidate always works, the tests fill about n² / 2 places. For 750 copies of `AB`, so n = 1,500, I counted 2,248,500 filled places, each with 26 counters. For n = 10^6 it would be about 10^12 places. That is far too slow.

#### Space complexity

**O(n)** for the answer. The counts and their copy need 26 numbers each.

#### The bridge to the next approach

> "The test builds a whole word and throws it away. I only need a yes or a no. When does the building fail? Both times in the dry run, too many `C`s were left. That's the only thing that can go wrong: one letter has more copies than there are places that don't touch. For r places that is r / 2, rounded up. So maybe the test is only a comparison of the counts with this limit. I have to prove that, because so far I only know one direction."

### Approach 3: Test with the counts

#### What I say out loud

> "In r places, a letter can stand at most r / 2 times, rounded up. The letter I used last can't take the first of these places, so for it the limit is rounded down. I claim that these limits are not only necessary, but also enough. Then the test for a candidate is one look at 26 counters."

#### Intuition

Think of the free places and put one letter into as many as possible, without two copies touching:

```text
5 free places       X . X . X      3 copies: (5 + 1) / 2
4 free places       X . X .        2 copies: 4 / 2

if X itself stands before them:
5 free places    X | . X . X .     2 copies: 5 / 2, rounded down
4 free places    X | . X . X       2 copies: 4 / 2
```

A letter with more copies cannot be placed. This is the easy half of the claim. The surprising half is that nothing else can go wrong. Even with many letters, it is enough if each single one stays within its own limit.

#### Algorithm

1. Count the letters.
2. For each place, try the letters from `A` to `Z`, as before.
3. After taking the candidate out, r letters are left. The candidate is now the last letter. The test succeeds if
   - the last letter has at most r / 2 copies left, rounded down, and
   - every other letter has at most r / 2 copies left, rounded up.
4. Keep the first candidate that passes. If there is none, print `-1`.

#### Why it is correct

The method around the test is the same as in Approach 2. So I only have to prove the claim:

> r letters are left, and the letter L stands before them. They can be placed without equal neighbours **exactly if** L has at most ⌊r / 2⌋ copies and every other letter has at most ⌈r / 2⌉.

(⌊ ⌋ means rounded down, ⌈ ⌉ means rounded up.)

**If a limit is broken, it is impossible.** Cut the r places into pairs of neighbours. If r is odd, one place remains alone. Each pair holds at most one copy of a letter. That gives at most ⌈r / 2⌉ copies. For L, the first place is forbidden. So only r − 1 places remain, and ⌈(r − 1) / 2⌉ is the same number as ⌊r / 2⌋.

**If all limits hold, it is possible.** I show that one letter can always be placed so that all limits hold again for the remaining r − 1 letters. Repeating this fills all places.

Choose the letter X with the most copies among the letters other than L. There is such a letter, because L has at most half of the r letters. After placing X, the last letter is X, and r − 1 letters are left.

- **X** had at most ⌈r / 2⌉ copies and lost one. ⌈r / 2⌉ − 1 is at most ⌊(r − 1) / 2⌋, its new limit.
- **L** had at most ⌊r / 2⌋. Its new limit is ⌈(r − 1) / 2⌉, which is the same number.
- **Any other letter Y** has at most as many copies as X had. Together they have at most r. So Y has at most ⌊r / 2⌋, and this is again the new limit ⌈(r − 1) / 2⌉.

This also proves that the builder in Approach 2 is reliable: it chooses exactly this X, so it only gets stuck if a limit was broken at the start.

At the beginning there is no last letter. Then all letters have the limit ⌈n / 2⌉, by the same arguments.

#### Dry run

`CACBCA`. r is the number of letters left after the candidate.

| Place | Candidate | Left A, B, C | r | Limit for the candidate, for others | Decision |
|---|---|---|---|---|---|
| 0 | `A` | 1, 1, 3 | 5 | 2, 3 | keep `A` |
| 1 | `B` | 1, 0, 3 | 4 | 2, 2 | `C` has 3: put back |
| 1 | `C` | 1, 1, 2 | 4 | 2, 2 | keep `C` |
| 2 | `A` | 0, 1, 2 | 3 | 1, 2 | keep `A` |
| 3 | `B` | 0, 0, 2 | 2 | 1, 1 | `C` has 2: put back |
| 3 | `C` | 0, 1, 1 | 2 | 1, 1 | keep `C` |
| 4 | `B` | 0, 0, 1 | 1 | 0, 1 | keep `B` |
| 5 | `C` | 0, 0, 0 | 0 | 0, 0 | keep `C` |

The same decisions as before, without building anything.

#### Java code

```java title="Approach 3: test each letter with the counts"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;

public class Main {
    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        String s = in.readLine().trim();
        int[] left = new int[26];
        for (int i = 0; i < s.length(); i++) left[s.charAt(i) - 'A']++;
        System.out.println(smallest(left, s.length()));
    }

    static String smallest(int[] left, int n) {
        StringBuilder out = new StringBuilder(n);
        int last = -1;                               // the letter in the previous place
        for (int rest = n; rest > 0; rest--) {
            int pick = -1;
            for (int c = 0; c < 26 && pick == -1; c++) {
                if (c == last || left[c] == 0) continue;
                left[c]--;                           // try it
                if (canFinish(left, c, rest - 1)) pick = c;
                else left[c]++;                      // no way to finish: put it back
            }
            if (pick == -1) return "-1";
            out.append((char) ('A' + pick));
            last = pick;
        }
        return out.toString();
    }

    /** Can the letters that are left fill rest places, if the letter last stands before them? */
    static boolean canFinish(int[] left, int last, int rest) {
        for (int c = 0; c < 26; c++) {
            int most = c == last ? rest / 2 : (rest + 1) / 2;
            if (left[c] > most) return false;
        }
        return true;
    }
}
```

#### Time complexity

**O(26² · n)** in the worst case: up to 25 candidates per place, and up to 26 counters per test. This is linear in n, but with a large factor. I counted the counters that are read for n = 10^6:

- All 26 letters equally often (n = 999,986): 26.0 million. The first candidate always passes.
- Half of the letters are `Z`, and the others are spread over `A` to `Y`: 182 million, for 7.0 million candidates. In every second place all smaller letters are tried in vain, until `Z` passes.

At a rough 10^8 simple steps per second, the second input is on the edge of the limit.

#### Space complexity

**O(n)** for the answer, and 26 counters.

#### The bridge to the next approach

> "Look at the refused candidates. Each time it was the same letter that said no: `C`. And in the end I had to take `C` itself. Is that always so? If a letter blocks others because it has too many copies, then it's the one that must come now. So I could search for this letter directly, instead of trying the others first. When exactly does it block? That should be one comparison."

### Approach 4: Look for the forced letter (recommended)

#### What I say out loud

> "Before a place is filled, m letters are left. If a letter has exactly (m + 1) / 2 copies, it needs places 1, 3, 5 and so on of the rest. It must come now. There can be only one such letter. If there is none, nothing can go wrong, and I take the smallest letter that differs from the last one. One pass over 26 counters per place."

#### Intuition

With m = 5 letters left, three of them `C`:

```text
free places         1  2  3  4  5
                    C  .  C  .  C       the only way to place three C

any other letter now:
                    B | 4 places for 3 C: impossible
```

So a letter with (m + 1) / 2 copies has no freedom. It is **forced**. A letter with fewer copies can wait for at least one more place.

The decision for one place looks like this:

```mermaid title="The decision for one place, with m letters left"
flowchart TD
    A["m letters left, last letter L"] --> B{"Is there a letter with 2 * copies = m + 1?"}
    B -->|"yes"| C["take it: it is forced"]
    B -->|"no"| D["take the smallest letter that is not L"]
    C --> E["m becomes m - 1, L becomes the letter taken"]
    D --> E
```

Notice that the smallest letter is the normal case. The counts only step in when they must.

#### Algorithm

1. Count the letters. If one has more than (n + 1) / 2 copies, print `-1`.
2. For each place, m letters are left. Go through the letters from `A` to `Z`, without the last one and without those that are used up:
   - remember the first one: it is the smallest;
   - if a letter has 2 · copies = m + 1, take it instead and stop looking.
3. Write the chosen letter and lower its count.

#### Why it is correct

**Invariant:** before each place, the letters that are left can be placed. By the claim from Approach 3, with m letters left this means: L has at most ⌊m / 2⌋ copies, and the others have at most ⌈m / 2⌉.

At the start this is the check in step 1. Now take one step. For which letters X does the invariant still hold afterwards? Then m − 1 letters are left, and a letter that was not taken may have at most ⌈(m − 1) / 2⌉ = ⌊m / 2⌋ copies.

- **X itself** never breaks its limit. It had at most ⌈m / 2⌉ and loses one, as in the proof above.
- **L** never breaks its limit. It has at most ⌊m / 2⌋ copies already.
- **Another letter Y** breaks its limit only if it has more than ⌊m / 2⌋ copies. But it has at most ⌈m / 2⌉. Both together are possible only if m is odd and Y has exactly (m + 1) / 2 copies.

So there are two cases:

- **Some Y has (m + 1) / 2 copies.** Every other choice makes the rest impossible, so Y must be taken. There is only one such Y: two of them would need m + 1 letters. And Y is not L, since L has at most ⌊m / 2⌋ copies.
- **No letter has that many.** Then every letter except L is a safe choice, and the smallest one is the best for the dictionary order.

In both cases the program takes the smallest letter that leaves a rest that can be finished. That is the rule from Approach 2, so the answer is the smallest one. And because the invariant holds, there is always a letter to take: L has at most half of the m letters, so another letter is left.

**The 30-second version to say to the interviewer:**

> "A letter may have at most half of the remaining places, rounded up. If that holds for all letters, the rest can be finished. One step can only break it for a letter that is exactly at (m + 1) / 2 and isn't taken now. So that letter is forced. If no letter is at this limit, every choice is safe, and I take the smallest. That's the smallest possible letter in every place, and so the smallest word."

#### Dry run

`CACBCA`. m is the number of letters left before the place is filled.

| Place | m | Left | Last | Forced if copies = | Forced letter | Taken |
|---|---|---|---|---|---|---|
| 0 | 6 | A2 B1 C3 | none | impossible, m is even | none | `A`, the smallest |
| 1 | 5 | A1 B1 C3 | `A` | 3 | `C` | `C` |
| 2 | 4 | A1 B1 C2 | `C` | impossible, m is even | none | `A`, the smallest |
| 3 | 3 | B1 C2 | `A` | 2 | `C` | `C` |
| 4 | 2 | B1 C1 | `C` | impossible, m is even | none | `B`, the smallest that is not `C` |
| 5 | 1 | C1 | `B` | 1 | `C` | `C` |

Prints `ACACBC`. Once `C` was forced, it was forced in every second place until the end. That is no accident: after `C` and one other letter, m is smaller by 2 and the count of `C` by 1, so 2 · copies = m + 1 holds again.

#### Java code

```java title="Approach 4: look for the forced letter (recommended)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;

public class Main {
    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        String s = in.readLine().trim();
        int[] left = new int[26];
        for (int i = 0; i < s.length(); i++) left[s.charAt(i) - 'A']++;
        System.out.println(smallest(left, s.length()));
    }

    static String smallest(int[] left, int n) {
        for (int count : left) {
            if (2 * count > n + 1) return "-1";
        }
        char[] out = new char[n];
        int last = -1;                               // the letter in the previous place
        for (int at = 0; at < n; at++) {
            int rest = n - at;                       // letters left, before this place is filled
            int pick = -1;
            for (int c = 0; c < 26; c++) {
                if (c == last || left[c] == 0) continue;
                if (pick == -1) pick = c;            // the smallest letter that is allowed
                if (2 * left[c] == rest + 1) {       // this one cannot wait any longer
                    pick = c;
                    break;
                }
            }
            out[at] = (char) ('A' + pick);
            left[pick]--;
            last = pick;
        }
        return new String(out);
    }
}
```

#### Time complexity

**O(26 · n) = O(n)**. For each place, one pass over at most 26 counters. For n = 10^6 that is at most 26 million short steps, a fraction of a second at a rough 10^8 per second. Nothing depends on chance.

#### Space complexity

**O(n)** for the answer, which has to be complete before it is printed, or at least buffered. The method itself needs 26 counters.

## 5. Comparison table

n = length of the string (at most 10^6), P = number of different orders of its letters. The alphabet has 26 letters. No step depends on chance, so the expected and the worst-case time differ only if some inputs are easier.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. All orders | O(n · P) | O(n · P) | O(n) |
| 2. Build the rest as a test | O(26 · n²) if the first candidates pass | O(26² · n²) | O(26) |
| 3. Test with the counts | O(26 · n) if the first candidates pass | O(26² · n) | O(26) |
| 4. Forced letter | O(26 · n) | O(26 · n) | O(26) |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. All orders | Follows the definition; needs no proof | Hopeless from about 12 letters on | As a reference in tests |
| 2. Build the rest as a test | Needs only one known method | Builds and discards a word per candidate | As a step in the interview |
| 3. Test with the counts | The proof idea is visible in the code; easy to change | Tries letters that cannot pass | If the rule for a valid rest may change |
| 4. Forced letter | One pass per place, short code | Needs a second look at the proof | The answer |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 4. If the last observation does not come to you, Approach 3 is a good answer too. It is linear, and its proof is most of the work.

**Is it optimal?** Yes, up to the factor for the alphabet. In the worst case a correct program must read essentially every letter, and it has to print n letters. That is an Ω(n) lower bound.

**When another one is better in practice:** if the rule changes, for example "no three equal letters in a row", the structure of Approach 3 stays, and only the test is replaced.

**When to stop:** after Approach 4. One could avoid looking at all 26 counters for each place, because the answer consists of long regular pieces. That saves a constant factor and adds many cases.

## 7. Interview script: code it and test it

### What I say while coding

> "I count the letters first. The order in the input doesn't matter after that."

> "This check decides about `-1`: two times the count greater than n + 1. I compare doubled numbers, so I don't have to think about rounding."

> "In the loop, `rest` is the number of letters before I fill this place. The condition for the forced letter is `2 * left[c] == rest + 1`."

> "I skip `last` at the top of the loop. The first letter that remains is the smallest. I keep looking, because a forced letter may come later in the alphabet."

> "The output goes into a `char` array of known size, and I print it once."

### Testing out loud

**Normal case:** `HATTIVATTI`, counts A2 H1 I2 T4 V1.

| Place | m | Left | Last | Forced | Taken |
|---|---|---|---|---|---|
| 0 | 10 | A2 H1 I2 T4 V1 | none | none | `A` |
| 1 | 9 | A1 H1 I2 T4 V1 | `A` | none: 5 copies needed | `H` |
| 2 | 8 | A1 I2 T4 V1 | `H` | none | `A` |
| 3 | 7 | I2 T4 V1 | `A` | `T` with 4 | `T` |
| 4 | 6 | I2 T3 V1 | `T` | none | `I` |
| 5 | 5 | I1 T3 V1 | `I` | `T` with 3 | `T` |
| 6 | 4 | I1 T2 V1 | `T` | none | `I` |
| 7 | 3 | T2 V1 | `I` | `T` with 2 | `T` |
| 8 | 2 | T1 V1 | `T` | none | `V` |
| 9 | 1 | T1 | `V` | `T` with 1 | `T` |

Prints `AHATITITVT`. Correct.

**One letter:** `Q`. 2 · 1 > 2 is false. In place 0, m = 1 and 2 · 1 = 2, so `Q` counts as forced. It is the smallest as well. Prints `Q`. Correct.

**Two equal letters:** `AA`. 2 · 2 > 3 is true. Prints `-1`. Correct.

**The frequent letter is larger:** `ABB`. m = 3, and `B` has 2 = (3 + 1) / 2 copies: forced. Then `A`, then `B`. Prints `BAB`. Correct.

**One copy too many:** `ABBB`. 2 · 3 > 5 is true. Prints `-1`. Correct.

**All different:** `ZYX`. m = 3: no letter has 2 copies, so `X`. Then `Y`. Then m = 1 and `Z`. Prints `XYZ`. Correct.

**Critical later:** `AABBCC`. The places 0 to 2 get `A`, `B`, `A`. Now m = 3 and C2 is forced, although `B` is smaller. Then `B`, then `C`. Prints `ABACBC`. Correct.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 3 min | All letters used, meaning of `-1`, size |
| Example by hand | 5 min | `ABB` breaks the first idea; `AABCCC` in full |
| First version | 4 min | All orders, or letter by letter with a slow test |
| The condition | 9 min | The limit for r places, the last letter, why it is enough |
| The forced letter | 5 min | Which letter can break the limit in one step |
| Code | 6 min | Counts, check for `-1`, loop |
| Trace | 5 min | One forced letter in the middle, `ABB`, `ABBB` |
| Challenges and follow-ups | the rest, about 8 min | Proof, other alphabets |

**Where the time should go:** into the condition. The code has two loops and takes a few minutes. A wrong limit is hard to find by staring at the code.

**If you get stuck:**

1. Say the general rule: "the smallest letter after which the rest can be finished". It is right for any problem of this kind. Then only the test is missing.
2. If you don't see the limit, draw five places and put in as many `X` as you can. Then do it with an `X` in front.
3. If you doubt the limit, use Approach 2 as the test. It is slow, but you can compare both on short strings.

## 9. Interviewer challenges

### About correctness

#### Why is it enough to look at one letter at a time? Couldn't two frequent letters together cause a problem?

**What they are testing:** whether you proved the condition or only guessed it.

**How to reason:** try to build a bad case with two frequent letters, and see what the counts allow.

**What I say:** "Two letters that are both frequent help each other, because each separates the other one. For the formal reason I use the step in the proof. I place the most frequent letter X that isn't the last one. Any other letter Y has at most as many copies, and both together have at most r. So Y has at most half, rounded down. That's within its limit for the next step. So all limits hold again, and I can repeat this until all places are filled."

**Nuance:** this is about finding any valid rest. The answer itself does not use the most frequent letter. The proof only needs that some rest exists.

#### Could two letters be forced at the same time?

**What they are testing:** whether `break` after the first forced letter is safe.

**How to reason:** add the copies.

**What I say:** "No. Each of them would have (m + 1) / 2 copies. Together that's m + 1 letters, but only m are left. It also can't happen that the last letter is forced: it has at most m / 2 copies, rounded down. That follows from the invariant. So skipping the last letter at the top of the loop doesn't hide a forced one."

**Nuance:** without the check at the start, the invariant would not hold, and both statements would be wrong. For `ABBB`, the loop then finds no letter for the last place.

#### How do you know that the result is the smallest, and not only valid?

**What they are testing:** the greedy argument itself.

**How to reason:** compare the result with any other valid word at the first place where they differ.

**What I say:** "Take another valid word, and look at the first place where it differs from mine. Before it, both are equal, so the same letters are left. The other word has a letter there after which the rest can be finished, because the word is complete. I took the smallest letter with this property. So mine is smaller at this place, and the word that is smaller at the first difference comes first in the dictionary."

**Nuance:** this works because all words have the same length and earlier places always outweigh later ones. If the cost were a sum over all places, a better first letter would not decide everything. The lesson [[a10-local-vs-global|Local vs Global Optimum]] has examples of that kind.

### About the implementation

#### In Approach 3 the last letter has a special limit. Approach 4 has no such case. Did you forget it?

**What they are testing:** whether you understand your own simplification.

**How to reason:** ask when the special limit could be broken in one step.

**What I say:** "The special limit belongs to the letter I took in this step. Before the step it had at most m / 2 copies, rounded up. After the step it has one less. That's always within the special limit. So the case can't occur, once the counts were fine before. I even removed it from Approach 3 in an experiment, and the answers for my test strings were the same."

**Nuance:** the test as a separate method still needs the special case to be right. Take an `A` that is already written, and the letters `AAB` left. With r = 3, two copies would be fine for any other letter. For `A` the limit is 1, and indeed the rest cannot be placed.

## 10. Follow-up questions the interviewer might ask

**"Any valid order is enough."**
Then write the most frequent letter into the places 0, 2, 4, …, and continue with the other letters, then with the places 1, 3, 5, …. O(n) time and O(n) space for the output. That is the last approach of [[nc-reorganize-string|Reorganize String]].

**"The alphabet is large: up to n different symbols."**
Keep the symbols that are left in a `TreeSet`, and look up the smallest or second smallest. For the forced symbol, only the largest count matters. It never grows, so a count of counts gives it in O(1) amortized time per place. O(n log n) time, O(n) space.

**"Print the largest order instead of the smallest."**
Go through the letters from `Z` to `A`. The forced letter stays as it is, because it does not depend on the alphabet. O(26 · n) time.

**"Give me the k-th valid order in the dictionary."**
Now a yes or no is not enough. For each candidate you need the number of valid rests, and compare it with k. Counting them depends on all counts and needs dynamic programming over the counts. For a long string over 26 letters the number of states is far too large. It works for a small alphabet: with 3 letters there are at most (n / 3 + 1)³ count combinations, times 3 for the last letter.

**"Equal letters must be at least d places apart."**
The structure stays: smallest letter first, if the rest can be finished. The test is harder, because the last d − 1 letters are blocked, each for a different time. For any valid order, a heap and a waiting line work, as in [[nc-task-scheduler|Task Scheduler]]. For the smallest order I would first have to prove a new condition.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Always taking the smallest letter that differs from the last one.** `AABCCC` then becomes `ABAC`, and only two `C`s are left. The rule is right only if no letter is forced.
- **Always taking the most frequent letter.** This gives a valid word, but not the smallest one. For `AABCCC` it starts with `C`.
- **Checking the limit only at the start.** The start tells you whether an answer exists. But the wrong letter in the middle can still ruin the rest: `AABBCC` is fine at the start, and stuck after `ABAB`.

### Implementation mistakes

Each wrong result below comes from running the mistake.

> [!MISTAKE] Acting too early: `2 * left[c] == rest` instead of `rest + 1`
> `AABCCC` then gives `CACABC`. The word is valid, but not the smallest. With exactly half of the letters, `C` could still wait for one place.

> [!MISTAKE] Checking `2 * count > n` for the answer `-1`
> `Q` and `ABB` then give `-1`. With an odd length, the most frequent letter may have one copy more than half.

- **Leaving out the check at the start.** `ABBB` then ends with an `ArrayIndexOutOfBoundsException`, because no letter is left for the last place.
- **Computing `rest` after lowering the count.** Decide on one meaning. Here it is the number of letters before the place is filled.
- **Building the answer with `+` on a `String`.** Each step copies the whole text. For 10^6 letters that is about 5 · 10^11 copied characters.

## 12. Pattern recognition

**The pattern:** build the smallest sequence from left to right. In each place take the smallest element after which the rest can still be completed. The work is in finding a fast and exact test for "can be completed".

**Signals in the problem statement:**

- "Lexicographically minimal", and all candidates have the same length.
- A rule about neighbours, so that the future depends only on the counts and the last element.
- A small alphabet and a long input.
- A single obstacle that can be counted, here a letter with too many copies.

**Related problems in this list:**

- [[nc-reorganize-string|Reorganize String]]: the same rule, and any valid order is accepted.
- [[nc-longest-happy-string|Longest Happy String]]: at most two equal letters in a row, and as many letters as possible.
- [[nc-task-scheduler|Task Scheduler]]: equal tasks need a larger distance, and idle places are allowed.
- [[cses-palindrome-reorder|Palindrome Reorder]]: another reordering where the counts decide whether an answer exists.
- [[cses-creating-strings|Creating Strings]]: lists all orders, as in Approach 1.

**Takeaway:** for a smallest sequence, separate two questions. "Which letter do I want?" is easy: the smallest. "Which letters may I take?" needs a condition, and that condition needs a proof in both directions.

## 13. 60-second revision card

**Key insight:** with m letters left, a letter with (m + 1) / 2 copies must come now. If there is none, every letter except the last one is safe, so take the smallest.

**Invariant:** before each place, no letter has more than half of the remaining places, rounded up. For the last letter it is rounded down.

**Complexity:** O(26 · n) time, 26 counters besides the output.

**Code skeleton:**

```java title="String Reorder: the core"
import java.util.Scanner;

public class Main {
    public static void main(String[] args) {
        String s = new Scanner(System.in).next();
        int n = s.length();
        int[] left = new int[26];
        for (char ch : s.toCharArray()) left[ch - 'A']++;
        boolean possible = true;
        for (int count : left) possible &= 2 * count <= n + 1;
        StringBuilder out = new StringBuilder();
        for (int rest = n, last = -1; possible && rest > 0; rest--) {
            int pick = -1;
            for (int c = 0; c < 26; c++) {
                if (c == last || left[c] == 0) continue;
                boolean forced = 2 * left[c] == rest + 1;
                if (pick == -1 || forced) pick = c;      // the smallest, unless one is forced
            }
            out.append((char) ('A' + pick));
            left[pick]--;
            last = pick;
        }
        System.out.println(possible ? out : "-1");
    }
}
```

**Main traps:**

- `rest + 1`, not `rest`, and counted before the place is filled.
- `-1` only if a letter has more than (n + 1) / 2 copies.
- Keep looking after the smallest letter: the forced one may come later.
- Never take the last letter again.

**What to say in one breath:** "I build the word from the left and always want the smallest letter that differs from the last one. The rest can be finished exactly if no letter has more than half of the remaining places, rounded up. So one letter can become critical: the one with exactly (m + 1) / 2 copies. If it exists, I take it. Otherwise I take the smallest. That's 26 steps per place."
