---
problemId: cses-required-substring
title: Required Substring
source: cses
sourceUrl: https://cses.fi/problemset/task/1112
difficulty: hard
patterns: [strings, dynamic-programming, 2d-dp, automaton, counting]
relatedLessons: [a11-state-machine-dp, a11-memoization, a11-tabulation, a1-strings-stringbuilder, a14-deriving-optimization]
companies: []
timeToSolve: 45
---

## 1. Problem restatement

You get a number n and a pattern of m capital letters. Think of all strings with exactly n letters from A to Z. How many of them contain the pattern somewhere, with its letters next to each other? Print this number modulo 10^9 + 7.

**Example 1** (the CSES example)

- Input: `6`, then `ABCDB`
- Output: `52`
- Why: there is room for one more letter, before or after the pattern. `ABCDB` + any letter gives 26 strings, any letter + `ABCDB` gives 26 more.

**Example 2** (an extra example)

- Input: `3`, then `AA`
- Output: `51`
- Why: `AA` + any letter gives 26 strings, any letter + `AA` gives 26. But `AAA` is in both lists, so there are 51 different strings.

**What the problem statement guarantees**

- 1 ≤ n ≤ 1000.
- 1 ≤ m ≤ 100.
- All strings consist of the characters A–Z.
- Time limit: 1 second (memory limit 512 MB).

The statement does not promise that m ≤ n. A pattern can be longer than the string.

## 2. Practice first: try it before reading on

If you have not solved this yet, stop here and try. It is a counting problem with a trap that is easy to fall into, and a good exercise in asking "what do I have to remember?".

**How to practise**

1. Set a timer for 45 minutes and talk out loud.
2. Solve Example 2 by hand. Then do n = 4 with the pattern `AAB`.
3. Imagine that the letters come one by one, and you may write down only one small number. Which number tells you how close you are to the pattern?
4. For the pattern `ABABC`: you have read `ABAB`, and now comes an `A`. What is the number now?
5. Write a program for n = 1000 and m = 100, and test it with both examples.

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> Placing the pattern at each position and filling the rest freely counts some strings more than once. Build the strings from left to right instead, letter by letter.

> [!HINT] Hint 2: the kind of tool you need
> While you write a string, remember only how many letters at its end fit the beginning of the pattern. This number and the next letter tell you the new number. So you can keep one count for each value from 0 to m.

> [!HINT] Hint 3: almost the whole plan
> Make a table: for each matched length k from 0 to m − 1 and each letter, the new matched length. If the letter continues the pattern, it is k + 1. If not, it is the longest beginning of the pattern that fits at the end now. Length m stays m for every letter. Start with one empty string of matched length 0. Add n letters: each time, move each count to 26 new places. The answer is the count for length m.

**Check yourself before revealing the walkthrough**

- [ ] n = 3 with `AA` gives 51, not 52
- [ ] n = 4 with `AAB` gives 52, not 51
- [ ] n = 2 with `ABC` gives 0
- [ ] n = 5 with `ABA` gives 2027
- [ ] n = 1000 with 100 times the letter `A` finishes within a second

## 3. Interview script: understand the problem (≈5 min)

**Me:** I count strings of n capital letters that contain the pattern. Contain means: as one connected piece?

**Interviewer:** Yes. As a substring.

**Me:** If the pattern is in the string twice, does the string count once?

**Interviewer:** Once. You count strings, not places.

**Me:** My first idea is a formula. The pattern can start at n − m + 1 places, and the other n − m letters are free. So (n − m + 1) · 26^(n−m). For the example that's 2 · 26 = 52, which is right. Let me test it with `AA` and n = 3.

```text
pattern at place 1:   A A x      26 strings
pattern at place 2:   x A A      26 strings
in both lists:        A A A      counted twice

formula: 52        different strings: 51
```

**Me:** So the formula counts `AAA` twice. The problem is overlap, and also strings with the pattern at two separate places. The example hides it, because in 6 letters `ABCDB` can't appear twice.

**Interviewer:** Good. So what do you do?

**Me:** I'd like a way in which every string is made once. From left to right, letter by letter, each string is made in exactly one way. Then the question is what I have to know about the letters that I've already written. May the pattern be longer than n?

**Interviewer:** The limits allow it.

**Me:** Then the answer is 0 in that case.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| 1 ≤ n ≤ 1000 | There are 26^1000 strings, so I can't write them down. A loop over the n letters is no problem. |
| 1 ≤ m ≤ 100 | A table with n times m entries has 10^5 entries, and 26 steps for each are 2.6 · 10^6. Fine. |
| Letters A–Z | 26 possible next letters at each step. |
| Print the number modulo 10^9 + 7 | I reduce after each addition. |
| Time limit 1 s | I have to be careful with work that compares the pattern with itself again and again. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| The pattern must be connected | One wrong letter breaks the match. |
| A string counts once, even if the pattern is in it several times | Once the pattern was found, the rest of the string is free. |
| m may be larger than n | The answer is 0, and the program must not crash. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| The pattern has only capital letters | The statement says that all strings do. I use `letter - 'A'` as an index. |
| n is on the first line and the pattern on the second | I read two lines. |

### Edge cases I will keep in mind

- The pattern is as long as the string: n = 3, `ABC`. The answer is 1.
- The pattern is longer than the string: n = 2, `ABC`. The answer is 0.
- One letter: n = 1, `A`. The answer is 1.
- The pattern overlaps itself: n = 3, `AA`.
- A wrong letter that is still part of a match: n = 4, `AAB`. The string `AAAB` must be found.
- The largest input: n = 1000 and 100 times `A`.

## 4. Think out loud: from first idea to best solution

> "I could write every string and look for the pattern. Then I ask what I need to remember while I write. Only this: how many letters at the end fit the beginning of the pattern. With that number as a state, there are few different situations, so I store results. Next, I notice that I work out the same steps between the states for every length. I put them into a table once. And at the end I build this table fast, by looking at how the pattern overlaps itself."

### Approach 1: Write every string and look for the pattern (too slow)

#### What I say out loud

> "With n nested choices of 26 letters I make every string of length n once. For each finished string, I ask whether it contains the pattern, and count the yes answers."

#### Intuition

This is the definition of the problem as a program. The strings form a tree: 26 branches at each letter, and the finished strings are the leaves.

```text
n = 3, pattern AA                                         good strings
AA?    AAA  AAB  AAC  ...  AAZ      all 26 are good           26
BA?    BAA  BAB  BAC  ...  BAZ      only BAA is good           1
CA?    CAA  ...                     only CAA is good           1
...    (the same for D to Z)                                  23
rest   no A in the middle           no string is good          0
                                                              --
                                                              51
```

Notice that `AAA` is one leaf. It contains the pattern at two places, but it is counted once.

#### Algorithm

1. `build`: if the text has n letters, return 1 if it contains the pattern, else 0.
2. Otherwise, for each letter from A to Z: add it, call `build`, add up the result modulo 10^9 + 7, and take the letter away again.

#### Why it is correct

Each string of length n is made by exactly one sequence of n letters, so it is looked at once. `indexOf` answers whether the pattern is in it.

#### Dry run

n = 3, pattern `AA`.

| Beginning | Strings below it | Good ones | Count so far |
|---|---|---|---|
| `AA` | 26 | 26 | 26 |
| `AB` to `AZ` | 650 | 0 | 26 |
| `BA` | 26 | 1 (`BAA`) | 27 |
| `BB` to `BZ` | 650 | 0 | 27 |
| `C…` to `Z…` | 24 · 676 | 24 (`CAA` to `ZAA`) | 51 |

There are 17,576 strings and 18,279 calls. The program prints `51`.

#### Java code

```java title="Approach 1: write every string and look for the pattern (only for small n)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;

public class Main {
    static final int MOD = 1_000_000_007;

    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        int n = Integer.parseInt(in.readLine().trim());
        String pattern = in.readLine().trim();
        System.out.println(build(n, pattern, new StringBuilder()));
    }

    /** Writes every string of length n and counts those that contain the pattern. */
    static int build(int n, String pattern, StringBuilder text) {
        if (text.length() == n) return text.indexOf(pattern) >= 0 ? 1 : 0;
        int good = 0;
        for (char c = 'A'; c <= 'Z'; c++) {
            text.append(c);
            good = (good + build(n, pattern, text)) % MOD;
            text.setLength(text.length() - 1);              // undo
        }
        return good;
    }
}
```

#### Time complexity

**O(26^n · n · m).** There are 26^n strings, and in the worst case the search in one string compares up to m letters at up to n places. For n = 5 there are 11,881,376 strings. For the CSES example, n = 6, there are about 309 million, and the program took more than a second on my laptop. For n = 10 there would be 1.4 · 10^14, which is about 16 days at a rough 10^8 strings per second.

#### Space complexity

**O(n)** for the text and the open calls.

#### The bridge to the next approach

> "Say the pattern is `ABA`. Compare the two beginnings `XYAB` and `QQAB`. What can still happen after them is the same: the next letter `A` completes the pattern. The letters in front play no role any more. What counts is only how much of the pattern is matched at the end. That number is between 0 and m. So there are few situations, and I can store the result for each."

### Approach 2: Remember only the matched length (too slow for long patterns)

#### What I say out loud

> "The matched length k is the length of the longest beginning of the pattern that stands at the end of my text. finish(left, k) is the number of ways to write `left` more letters so that the pattern is somewhere in the whole string. For each next letter I work out the new matched length. If k is m, the pattern was found, and it stays at m."

#### Intuition

Such a number that sums up everything important about the past is a **state**. If states and stored results are new to you, begin with [[cses-dice-combinations|Dice Combinations]]. Here is how the state changes for the pattern `ABA`.

```mermaid title="States for the pattern ABA: how many letters are matched"
flowchart LR
    S0(("0")) -->|A| S1(("1: A"))
    S0 -->|other| S0
    S1 -->|B| S2(("2: AB"))
    S1 -->|A| S1
    S1 -->|other| S0
    S2 -->|A| S3(("3: found"))
    S2 -->|other| S0
    S3 -->|any| S3
```

Notice the arrow from 1 to itself. After `A`, another `A` is a wrong letter, because `B` is wanted. But the new `A` is itself a beginning of the pattern. So the matched length stays 1 and does not fall to 0. And notice the last state: nothing leads out of it. It is called an **absorbing** state.

Such a picture of states and arrows is called a finite automaton. The lesson [[a11-state-machine-dp|State Machine DP]] has more examples.

#### Algorithm

1. `step(k, c)`: if k = m, return m. Otherwise take the first k letters of the pattern and add c. Try the lengths k + 1, k, … and return the first length for which this text ends with the beginning of the pattern of that length.
2. `finish(left, k)`: if `left` is 0, return 1 if k = m, else 0. If the result is stored, return it.
3. Otherwise add up `finish(left - 1, step(k, c))` over the 26 letters, store the sum, and return it.
4. Print `finish(n, 0)`.

#### Why it is correct

**Why the matched length is enough.** Suppose the text ends with the first k letters of the pattern, and k is the largest such number. After the letter c, let L be the new largest length, L ≥ 1. The matched piece of length L ends with c. Without c, it is a beginning of the pattern with L − 1 letters, standing at the end of the old text. So L − 1 ≤ k. Therefore the new match lies completely inside "the last k letters and c", and these are known: they are the first k letters of the pattern, and c. So `step` looks at all the letters it needs.

**Why nothing is counted twice:** each sequence of letters is one path through the calls. Different strings are different paths.

**Why `step` always ends:** at length 0 the empty beginning fits every text.

#### Dry run

n = 5, pattern `ABA`. These are the stored results. A dot means that this pair is never asked for.

| Letters left | k = 0 | k = 1 | k = 2 | k = 3 (found) |
|---|---|---|---|---|
| 1 | 0 | 0 | 1 | 26 |
| 2 | 0 | 1 | 26 | 676 |
| 3 | 1 | 27 | 676 | · |
| 4 | 52 | 727 | · | · |
| 5 | **2027** | · | · | · |

One entry in detail, 3 letters left and k = 1. The letter `B` leads to k = 2 with 26 ways, `A` leads to k = 1 with 1 way, and the 24 others lead to k = 0 with 0 ways. Together 27.

There are 365 calls instead of more than 12 million. The program prints `2027`.

#### Java code

```java title="Approach 2: remember only the matched length (only for small inputs)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.Arrays;

public class Main {
    static final int MOD = 1_000_000_007;
    static String pattern;
    static int[][] memo;                                    // memo[left][matched], -1 = not known yet

    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        int n = Integer.parseInt(in.readLine().trim());
        pattern = in.readLine().trim();
        memo = new int[n + 1][pattern.length() + 1];
        for (int[] row : memo) Arrays.fill(row, -1);
        System.out.println(finish(n, 0));
    }

    /** Ways to write `left` more letters, so that the pattern is somewhere in the whole string. */
    static int finish(int left, int matched) {
        if (left == 0) return matched == pattern.length() ? 1 : 0;
        if (memo[left][matched] >= 0) return memo[left][matched];
        int ways = 0;
        for (char c = 'A'; c <= 'Z'; c++) {
            ways = (ways + finish(left - 1, step(matched, c))) % MOD;
        }
        memo[left][matched] = ways;
        return ways;
    }

    /** The new matched length when c is written after the first `matched` letters of the pattern. */
    static int step(int matched, char c) {
        if (matched == pattern.length()) return matched;    // found once is enough
        String text = pattern.substring(0, matched) + c;
        int length = matched + 1;                           // the longest beginning that could fit
        while (!text.endsWith(pattern.substring(0, length))) length--;
        return length;                                      // at the latest 0: the empty beginning
    }
}
```

#### Time complexity

**O(26 · n · m³)** in the worst case. There are up to n · (m + 1) states with 26 letters each. A call of `step` tries up to m + 1 lengths, and each comparison reads up to m letters.

The bad case is a pattern such as 100 times `A`. For n = 1000, I counted 2,494,701 calls and 3,978,498,575 comparisons of letters. `substring` also copies about as many letters. At a rough 10^8 simple steps per second that is more than a minute. Java compares and copies whole blocks of letters at once, so it is faster than this rough guide: on my laptop with JDK 17, the program took about 2 seconds for this input. That is still too slow for a limit of one second. For patterns with different letters, the comparisons fail at the first letter, but the copies remain.

#### Space complexity

**O(n · m)** for the stored results: 1001 · 101 `int` values, about 400 KB. The recursion is n + 1 calls deep, at most 1,001.

#### The bridge to the next approach

> "The number of calls is fine. The expensive part is `step`. But `step` doesn't depend on how many letters are left. For k = 7 and the letter C the result is always the same, and I work it out up to a thousand times. There are only 101 times 26 different questions. I'll answer each once, before I start. And with these steps in a table, the counting is a loop."

### Approach 3: Work out all steps once, then count with a loop

#### What I say out loud

> "First I fill step[k][c] for all matched lengths and letters. Then I count forwards. ways[k] is the number of strings of the current length with matched length k. At the start there's one empty string with k = 0. For each new letter, every string with matched length k moves to 26 new places. After n letters, ways[m] is the answer."

#### Intuition

The strings flow through the picture of Approach 2. In each round, each circle sends its number along its 26 arrows.

```text
pattern ABA             k = 0       k = 1       k = 2      k = 3
2 letters written        649          26           1          0
                          |  \________
      25 letters each     |    A      \
      stay at 0           v            v
3 letters written      16874         675          26          1

k = 0:  649 * 25  +  26 * 24  +  1 * 25   =  16874
k = 1:  649 * 1   +  26 * 1               =    675
k = 2:               26 * 1               =     26
k = 3:                           1 * 1    =      1
```

Notice that the numbers of each row add up to all strings: 649 + 26 + 1 = 676 = 26². No string is lost, and none is in two places.

This loop is **tabulation**: fill a table in a fixed order instead of asking questions with a recursion.

#### Algorithm

1. For each k from 0 to m and each letter c, compute `step[k][c]` as in Approach 2.
2. `ways` has m + 1 entries. `ways[0] = 1`, all others 0.
3. Repeat n times: make a new array `after` with zeros. For each k and each letter, add `ways[k]` to `after[step[k][c]]`, modulo 10^9 + 7. Then `after` becomes `ways`.
4. Print `ways[m]`.

#### Why it is correct

**Invariant:** after i rounds, `ways[k]` is the number of strings of length i whose matched length is k, where m means "the pattern was found at some point".

At the start there is one string without letters, and its matched length is 0. In a round, each string of length i − 1 gets each of the 26 letters, which gives each string of length i exactly once. Its new matched length is `step[k][c]`. So it is counted in the right place.

**Why a new array is needed:** all moves of a round must use the numbers from before the round. If I wrote into `ways` directly, a string could get two letters in one round.

#### Dry run

n = 5, pattern `ABA`.

| Letters written | `ways[0]` | `ways[1]` | `ways[2]` | `ways[3]` (found) | Comment |
|---|---|---|---|---|---|
| 0 | 1 | 0 | 0 | 0 | the empty string |
| 1 | 25 | 1 | 0 | 0 | only `A` begins a match |
| 2 | 649 | 26 | 1 | 0 | `AB` has 2 matched letters |
| 3 | 16874 | 675 | 26 | 1 | `ABA` itself |
| 4 | 438700 | 17549 | 675 | 52 | 26 · 1 stay, 26 new ones arrive |
| 5 | 11405551 | 456249 | 17549 | **2027** | 26 · 52 stay, 675 new ones arrive |

The program prints `2027`. The formula from the beginning would give 3 · 26² = 2028. It counts `ABABA` twice.

#### Java code

```java title="Approach 3: work out all steps once, then count with a loop"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;

public class Main {
    static final int MOD = 1_000_000_007;

    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        int n = Integer.parseInt(in.readLine().trim());
        String pattern = in.readLine().trim();
        int m = pattern.length();

        int[][] step = new int[m + 1][26];                  // step[k][c]: matched k, then letter c
        for (int k = 0; k <= m; k++) {
            for (int c = 0; c < 26; c++) step[k][c] = step(pattern, k, (char) ('A' + c));
        }

        int[] ways = new int[m + 1];                        // ways[k] = strings so far with matched k
        ways[0] = 1;                                        // the empty string
        for (int i = 1; i <= n; i++) {
            int[] after = new int[m + 1];
            for (int k = 0; k <= m; k++) {
                for (int next : step[k]) after[next] = (after[next] + ways[k]) % MOD;
            }
            ways = after;
        }
        System.out.println(ways[m]);
    }

    /** The new matched length when c is written after the first k letters of the pattern. */
    static int step(String pattern, int k, char c) {
        if (k == pattern.length()) return k;                // found once is enough
        String text = pattern.substring(0, k) + c;
        int length = k + 1;
        while (!text.endsWith(pattern.substring(0, length))) length--;
        return length;
    }
}
```

#### Time complexity

**O(26 · m³ + 26 · n · m).** The first part fills the table of steps, the second part is the counting.

For 100 times `A`, I counted 4,297,550 comparisons of letters for the whole table of steps, instead of almost 4 billion. The counting takes 1000 · 101 · 26 = 2,626,000 additions. Both together are well below one second at a rough 10^8 simple steps per second.

#### Space complexity

**O(26 · m)** for the table of steps, 101 · 26 `int` values or about 10 KB, and O(m) for the two rows.

#### The bridge to the next approach

> "For m = 100 this passes. But the first part grows with m³. For m = 1000 it would be more than 4 billion comparisons, and the counting only 26 million. For each k and each letter I compare the pattern with itself from the beginning, although I know a lot from smaller k. If a letter doesn't continue the match, I fall back to a shorter match. And for the shorter match I have already worked out the steps."

### Approach 4: Build the steps from the shorter match (recommended)

#### What I say out loud

> "Suppose k letters are matched, and the next letter is not the wanted one. Then I fall back to the longest shorter match, call it back. From there, this letter leads to a place I already know: step[back][c]. So the row for k is a copy of the row for back, with one change: the wanted letter goes to k + 1. And back itself moves forward with the pattern, one step for each k."

#### Intuition

This is the idea of the **Knuth–Morris–Pratt algorithm** (KMP). Let me show it with a pattern that overlaps itself: `ABABC`. Four letters are matched, `C` is wanted, but an `A` comes.

```text
text          ...  A  B  A  B  A
pattern            A  B  A  B  C          wanted C, got A: does not fit
moved by 2               A  B  A  B  C    here A B A fits: 3 matched
```

We do not need to look at the text again. The last four letters of the text are `ABAB`, because they were matched. The question "what is the longest beginning of the pattern at the end of `ABAB`, apart from `ABAB` itself?" is about the pattern only. The answer is `AB`, with length 2. Such a piece, which is both a beginning and an end, is called a **border**. The array of the longest border lengths is known as the failure function.

```text
matched so far     A    AB    ABA    ABAB
longest border     -    -     A      AB
back               0    0     1      2
```

Notice how `back` follows the pattern: when the border can be continued by the next letter of the pattern, it grows by one. It is the same matching game, played by the pattern without its first letter.

So the row of k = 4 is the row of `back` = 2, with one change.

| k | matched | `back` | A | B | C | other |
|---|---|---|---|---|---|---|
| 0 | nothing | 0 | **1** | 0 | 0 | 0 |
| 1 | `A` | 0 | 1 | **2** | 0 | 0 |
| 2 | `AB` | 0 | **3** | 0 | 0 | 0 |
| 3 | `ABA` | 1 | 1 | **4** | 0 | 0 |
| 4 | `ABAB` | 2 | 3 | 0 | **5** | 0 |

The bold entries are the wanted letters. All others are copied from the row of `back`. In row 4, the 3 under A comes from row 2: it is the case from the picture.

#### Algorithm

1. `back = 0`. For k from 0 to m − 1, with the wanted letter w = letter k of the pattern (counted from 0):
   - copy row `back` into row k, and set `step[k][w] = k + 1`;
   - if k > 0, set `back = step[back][w]`.
2. Row m: every letter leads to m.
3. Count with a loop as in Approach 3.

#### Why it is correct

**Invariant:** when the row for k ≥ 1 is built, `back` is the length of the longest border of the first k letters.

- **The wanted letter:** then k + 1 letters are matched, and more is not possible.
- **Another letter c:** the new match has some length L ≤ k. Without its last letter c, it is a beginning of the pattern with L − 1 letters, at the end of the k matched letters, and it is shorter than k. So it is a border, or empty. All borders of the k letters are also at the end of the longest border. So the longest new match is the one that I get from the state `back` with the letter c. That is `step[back][c]`, and this row is ready, because `back` < k.
- **The next `back`:** the longest border of k + 1 letters is found in the same way. Take the first k + 1 letters without the very first one. After reading all but the last of them, the matched length is `back`. Then the letter w is read, and the matched length is `step[back][w]`. For k = 0 nothing is left after removing the first letter, so `back` stays 0.

**The 30-second version to say to the interviewer:**

> "I write the strings letter by letter and remember one number: how many letters at the end match the beginning of the pattern. For each number and letter, I need the next number. If the letter fits, it's one more. If not, I do what the longest shorter match would do, and that's a row I've already filled. Once the whole pattern is matched, it stays matched. Then I start with one empty string, and for n rounds I send each count along its 26 letters. The count for the full match is the answer. Each string is built once, so nothing is counted twice."

#### Dry run

First the steps for `ABA`.

| k | Wanted | `back` | Row before the change (A, B, other) | Row k (A, B, other) | New `back` |
|---|---|---|---|---|---|
| 0 | `A` | 0 | 0, 0, 0 | **1**, 0, 0 | 0 |
| 1 | `B` | 0 | 1, 0, 0 | 1, **2**, 0 | `step[0][B]` = 0 |
| 2 | `A` | 0 | 1, 0, 0 | **3**, 0, 0 | `step[0][A]` = 1 |
| 3 | found | | | 3, 3, 3 | |

These are the arrows of the picture in Approach 2. Then the counting for n = 5 runs exactly as in Approach 3, and the last entry goes 0, 0, 0, 1, 52, 2027. The program prints `2027`.

#### Java code

```java title="Approach 4: build the steps from the shorter match (recommended)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;

public class Main {
    static final int MOD = 1_000_000_007;

    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        int n = Integer.parseInt(in.readLine().trim());
        String pattern = in.readLine().trim();
        int m = pattern.length();
        int[][] step = buildSteps(pattern);

        int[] ways = new int[m + 1];                        // ways[k] = strings so far with matched k
        ways[0] = 1;                                        // the empty string
        for (int i = 1; i <= n; i++) {
            int[] after = new int[m + 1];
            for (int k = 0; k <= m; k++) {
                for (int next : step[k]) after[next] = (after[next] + ways[k]) % MOD;
            }
            ways = after;
        }
        System.out.println(ways[m]);
    }

    /** step[k][c] = the matched length after letter c, if k letters were matched before. */
    static int[][] buildSteps(String pattern) {
        int m = pattern.length();
        int[][] step = new int[m + 1][26];
        int back = 0;                                       // where the text without its first letter would be
        for (int k = 0; k < m; k++) {
            int wanted = pattern.charAt(k) - 'A';
            step[k] = step[back].clone();                   // every other letter: do as the shorter match does
            step[k][wanted] = k + 1;                        // the wanted letter: one more is matched
            if (k > 0) back = step[back][wanted];           // the shorter match reads this letter too
        }
        for (int c = 0; c < 26; c++) step[m][c] = m;        // found once is enough
        return step;
    }
}
```

#### Time complexity

**O(26 · m + 26 · n · m) = O(26 · n · m)** for n ≥ 1. Building the steps copies 26 numbers for each k. For the largest input the counting has 2,626,000 additions with a remainder. That is a few hundredths of a second at a rough 10^8 simple steps per second.

#### Space complexity

**O(26 · m)** for the table of steps, about 10 KB, and O(m) for the two rows.

#### The bridge to the next approach

> "This is what I'd write. But my first idea still bothers me: place the pattern somewhere and fill the rest freely. It was so short. It failed because some strings were counted at several places. Can I repair it, by counting each string only at the first place where the pattern ends?"

### Alternative: Count each string at its first match

#### What I say out loud

> "first[i] is the number of strings of length i in which the pattern ends exactly at the last letter, and was not there before. I start with everything that has the pattern at its end, that's 26^(i−m). Then I subtract the strings in which the pattern had been completed earlier. It was either complete before the last m letters began, or it overlaps them. For the overlap, I need to know by how many places the pattern can be moved so that it fits itself."

#### Intuition

A string that contains the pattern has exactly one first match. So if I count by the end of the first match, nothing is counted twice.

```text
length i = 5, pattern ABA at the end:   x  x  A  B  A       26 * 26 = 676

was it there before?
  first match ends at 3:                A  B  A  B  A       1 string
                                        \_____/
                                              \ the shift is 2, and
                                                ABA fits itself there
  first match ends at 4:                x  A  B  A          the shift is 1:
                                              A  B  A       does not fit

first[5] = 676 - 1 = 675
```

Notice that an overlap leaves no freedom: if the first match ended 2 letters ago, the last 2 letters are fixed by the pattern. So there is one string for each string of `first[3]`.

#### Algorithm

1. For each shift d from 1 to m − 1: `fits[d]` is true if the pattern without its first d letters is a beginning of the pattern.
2. For i from m to n:
   - `free` = 26^(i−m): all strings of length i with the pattern at the end;
   - `found` = the number of strings of length i − m that contain the pattern;
   - `first[i]` = `free` − `found` − the sum of `first[i - d]` over all shifts d with `fits[d]`;
   - `answer` = `answer` · 26 + `first[i]`.
3. Print `answer`.

#### Why it is correct

Take a string of length i with the pattern at its end, and look at its first match, which ends at some place j.

- j = i: this is what `first[i]` should count.
- j ≤ i − m: the match lies completely in the first i − m letters. The number of such strings is the number of strings of length i − m that contain the pattern, since the last m letters are fixed.
- i − m < j < i: with d = i − j, the two matches overlap. This is possible only if the pattern fits itself with shift d. Then the last d letters are fixed, so there are `first[i - d]` such strings.

These cases don't overlap, because j is unique. For the answer: a string of length i contains the pattern if it was found before the last letter (then the last letter is free, factor 26), or if the first match ends at i.

If m > n, the loop does not run, and the answer is 0.

#### Dry run

n = 5, pattern `ABA`. Only the shift 2 fits: `ABA` without its first two letters is `A`, a beginning of `ABA`.

| i | `free` | `found` | Overlap | `first[i]` | `answer` |
|---|---|---|---|---|---|
| 3 | 1 | 0 | none | 1 | 1 |
| 4 | 26 | 0 | none | 26 | 1 · 26 + 26 = 52 |
| 5 | 676 | 0 | d = 2: `first[3]` = 1 | 675 | 52 · 26 + 675 = 2027 |

It prints `2027`. Without the column "overlap" it would be 2028, the number of the wrong formula.

#### Java code

```java title="Alternative: count each string at its first match"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;

public class Main {
    static final long MOD = 1_000_000_007;

    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        int n = Integer.parseInt(in.readLine().trim());
        String pattern = in.readLine().trim();
        int m = pattern.length();

        boolean[] fits = new boolean[m];                    // fits[d] = the pattern, d places further right,
        for (int d = 1; d < m; d++) {                       //           agrees with itself where they overlap
            fits[d] = pattern.startsWith(pattern.substring(d));
        }

        long[] first = new long[n + 1];                     // first[i] = strings of length i in which the
        long free = 1;                                      //            pattern ends at i for the first time
        long found = 0;                                     // strings of length i - m that contain the pattern
        long answer = 0;                                    // strings of length i that contain the pattern
        for (int i = m; i <= n; i++) {
            if (i > m) free = free * 26 % MOD;              // 26^(i - m): anything, then the pattern
            found = (found * 26 + first[i - m]) % MOD;
            long tooEarly = found;                          // the pattern was there before the last m letters
            for (int d = 1; d < m && i - d >= m; d++) {     // or it ended d letters ago and overlaps
                if (fits[d]) tooEarly += first[i - d];
            }
            first[i] = ((free - tooEarly) % MOD + MOD) % MOD;
            answer = (answer * 26 + first[i]) % MOD;
        }
        System.out.println(answer);
    }
}
```

#### Time complexity

**O(m² + n · m).** The shifts take up to m²/2 comparisons, and for each i there are up to m − 1 shifts. That is about 10^5 steps for the largest input. The size of the alphabet is only a factor in a formula, so it costs nothing, however large it is.

#### Space complexity

**O(n + m)** for `first` and `fits`.

## 5. Comparison table

n = length of the strings, m = length of the pattern, 26 = size of the alphabet. No approach depends on chance, so the two time columns differ only where some patterns are easier than others.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Write every string | O(26^n · (n + m)) for patterns that fail early | O(26^n · n · m) | O(n) |
| 2. Remember the matched length | O(26 · n · m³) | O(26 · n · m³) | O(n · m) |
| 3. Work out all steps once | O(26 · m³ + 26 · n · m) | O(26 · m³ + 26 · n · m) | O(26 · m) |
| 4. Build the steps from the shorter match | O(26 · n · m) | O(26 · n · m) | O(26 · m) |
| Alternative: count at the first match | O(m² + n · m) | O(m² + n · m) | O(n + m) |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Write every string | Right by definition | 26 times slower with each letter | As a reference for n ≤ 5 |
| 2. Remember the matched length | The state becomes visible; little to prepare | Compares the pattern with itself for each length again | To explain the idea |
| 3. All steps once | Needs no knowledge of KMP; fast enough for m = 100 | m³ for the preparation | If you can't derive the fast version in time |
| 4. Steps from the shorter match | Fast for long patterns too; the table can be reused for searching | The line with `back` needs an explanation | The answer in an interview |
| Alternative: first match | Shortest loop, independent of the alphabet | Harder to prove; subtraction modulo 10^9 + 7; no state for other questions | A very large alphabet, or as a check for the main solution |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 4. If the building of the steps does not come to your mind, give Approach 3. It is correct and fast enough for m ≤ 100, and you can say where it could be improved. The main idea, the matched length as a state, is the same in both.

**Is it optimal?** Not in every sense. The alternative needs fewer steps, and for a huge n a matrix power is better (see the follow-ups). For these limits, 2.6 million steps are far below one second.

**When another one is better in practice:** the alternative, if the alphabet has thousands of characters. Approach 4 is better if the question changes, for example to "exactly two matches" or "none of these letters twice in a row". A state machine can be extended easily, a formula can't.

**Where to stop:** after Approach 4. Mention the matrix power in one sentence.

## 7. Interview script: code it and test it

### What I say while coding

> "`step[k][c]`: k letters are matched, the letter c comes, and this is the new number. m + 1 rows, 26 columns."

> "`clone` is needed. Without it, two rows would be the same array, and a change in one would change the other."

> "The wanted letter overwrites one entry of the copy."

> "`back` moves only from k = 1 on. For k = 0 there is no shorter match."

> "The last row: once found, always found."

> "In each round I fill a new array. I must not mix the numbers from before and after the letter."

> "Two numbers below 10^9 + 7 add up to at most 2,000,000,012. That fits in an `int`, if I reduce after each addition."

### Testing out loud

**A normal case, n = 5, `ABA`:** the count for "found" is 0, 0, 0, 1, 52, 2027. It prints `2027`, and that is 2028 − 1, since only `ABABA` contains the pattern twice. Correct.

**Example 1, n = 6, `ABCDB`:** after 5 letters there is 1 string with the pattern and 26 with four matched letters. After 6 letters: 26 · 1 + 26 = 52. It prints `52`. Correct.

**The pattern overlaps itself, n = 3, `AA`:** the rows are 25, 1, 0, then 650, 25, 1, then 16875, 650, 51. It prints `51`. Correct.

**A wrong letter that still belongs to a match, n = 4, `AAB`:** with two `A` matched, another `A` leads to `step[1][A]` = 2, not to 0. So `AAAB` is found. It prints `52`: `AABx` and `xAAB`, 26 each. Correct.

**As long as the string, n = 3, `ABC`:** after three letters one string has reached the last state. It prints `1`. Correct.

**Longer than the string, n = 2, `ABC`:** after two letters no string can have three matched letters. The last entry is still 0. It prints `0` without a special case. Correct.

**One letter, n = 1, `A`:** one string moves to "found", 25 stay. It prints `1`. Correct.

**The largest input, n = 1000, 100 times `A`:** it prints `12360518`. I can't check that by hand. The alternative, which uses no table of steps, gives the same number, and so does the formula with a power series in my tests.

**Official tests:** the site stores 12 CSES tests, with n up to 1000 and patterns of up to 16 letters. Approaches 2, 3, 4 and the alternative pass all of them. I ran Approach 1 on the four tests with n ≤ 6, and it passes them.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 3 min | Substring, count strings once, m > n |
| The wrong formula | 4 min | `AA` with n = 3 |
| The state | 7 min | Matched length, picture for `ABA` |
| Counting loop | 5 min | What `ways[k]` means, new array for each round |
| The steps | 8 min | Slow way first, then `back` with `ABABC` |
| Code | 7 min | Two small parts |
| Test | 5 min | `AA`, `AAB`, m > n |
| Challenges and follow-ups | 6 min | Overlap, large n |

**Where the time should go:** into the picture of the states for a short pattern. If the arrows are right, the counting is a simple loop over them.

**If you get stuck:**

1. If you don't find a state, write down two beginnings of a string and ask: "Can the same endings complete both?" If yes, they are the same situation.
2. If you can't derive `back`, compute each step by trying all lengths. Say that it costs m³, and go on. You can come back to it.
3. If your number is too small, test `AAB` with n = 4. If it prints 51, a wrong letter throws away too much.
4. If your number is too large, check whether you count places instead of strings.

## 9. Interviewer challenges

### About the counting

#### Why not (n − m + 1) · 26^(n−m)? It works for the example.

**What they are testing:** whether you test a formula on a case that can break it.

**How to reason:** for which strings does the pattern occur at two places? Are there any in the example?

**What I say:** "The formula counts pairs of a string and a place. If the pattern is there twice, the string is counted twice. In the CSES example this can't happen, because `ABCDB` doesn't fit into 6 letters twice. For `AA` and n = 3 it does: `AAA` is counted twice, and the formula gives 52 instead of 51. For `ABA` and n = 5 it's 2028 instead of 2027."

**Nuance:** the formula can be repaired by inclusion and exclusion, or by counting only the first match. The alternative on this page does the second. It has to know the overlaps of the pattern, so the difficulty does not go away.

#### Could you count the strings without the pattern instead?

**What they are testing:** whether you see the two sides of the same calculation.

**How to reason:** what changes in the table if the last state is removed?

**What I say:** "Yes. I'd leave out the last state. A string that would get there is thrown away. After n rounds I add up the states 0 to m − 1, and the answer is 26^n minus this sum. It saves one row. I prefer the absorbing state, because the answer is directly there, and I need no subtraction."

**Nuance:** with the subtraction, the result can become negative after the reduction modulo 10^9 + 7. Then the modulus has to be added.

### About the steps

#### If a letter doesn't fit, why don't you start again from 0?

**What they are testing:** the heart of the KMP idea.

**How to reason:** find a string in which the wrong letter belongs to the real match.

**What I say:** "Because the letters that I've read may contain the beginning of another match. With `AAB`, take the text `AAAB`. After two `A`, the third `A` is not the wanted `B`. If I start again, I lose the `A` before it, and I miss the match. For n = 4 the program would then print 51 instead of 52: exactly the string `AAAB` is missing."

**Nuance:** starting again but looking at the new letter once more is also not enough. This means copying row 0 instead of row `back`. It gives 51 for `AAB` as well. But for `ABA` it gives the right 2027 by luck, so this test does not show the mistake.

#### You read `step[back]` while the table is still being built. Is that row finished?

**What they are testing:** whether you can defend the order of the construction.

**How to reason:** how large can `back` be?

**What I say:** "`back` is the length of a border of the first k letters, and a border is shorter than the whole piece. So `back` is at most k − 1, and the rows 0 to k − 1 are finished. Only for k = 0 is `back` equal to k. Then the program copies a row of zeros, which is right: without a match, every wrong letter leads to 0."

**Nuance:** the usual KMP keeps only the array of borders, and follows it step by step when a letter doesn't fit. That needs O(m) instead of O(26 · m) memory. For searching in a text it is the better choice. Here I need all 26 next states for each k anyway.

## 10. Follow-up questions the interviewer might ask

**"What if n is up to 10^18?"**
One round is a fixed linear rule for m + 1 numbers, so it is a matrix with m + 1 rows. Compute its n-th power by repeated squaring: O(m³ · log n) time and O(m²) space. For m = 100 that is about 10^6 · 60 steps, and up to twice as many with the extra multiplications. [[cses-throwing-dice|Throwing Dice]] and [[cses-graph-paths-i|Graph Paths I]] use the same tool.

**"The string must contain the pattern at least twice, and overlaps count."**
Add the number of matches to the state: 0, 1 or 2. After a full match, don't stay in the last state. Go on from the longest border of the whole pattern, with the counter one higher. O(2 · 26 · n · m) time and O(26 · m) space.

**"There are several patterns, and one of them is enough."**
Put all patterns into a [[nc-implement-trie|trie]]. A state is a node of the trie, and `back` is computed node by node in the order of a breadth-first search. This is the Aho–Corasick automaton. With M letters in all patterns: O(26 · n · M) time and O(26 · M) space.

**"The letters are not equally likely. What is the probability of a match?"**
Give each arrow its probability instead of 1, start with 1.0 in state 0, and use `double`. O(26 · n · m) time, O(26 · m) space.

**"Print one string of length n without the pattern, the first in alphabetical order."**
Compute from the end, for each state, whether n − i more letters can be written without a match. Then choose the smallest possible letter at each place. O(26 · n · m) time and O(n · m) space.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Counting places instead of strings.** (n − m + 1) · 26^(n−m) gives 52 for `AA` with n = 3. The right answer is 51.
- **Starting again from 0 after a wrong letter.** For `AAB` with n = 4 the program prints `51` instead of `52`. For `ABA` with n = 5 it prints `1976` instead of `2027` (both verified).
- **Believing that the last few letters must be remembered.** The matched length is enough. With the last m − 1 letters as a state, there could be 26^(m−1) states.
- **Testing only patterns with different letters, such as `ABC`.** For these, the mistakes with `back` and with overlaps are easy to miss.

### Implementation mistakes

> [!MISTAKE] Leaving the last state again
> If the row for m is filled like the others, with the steps of the longest border, the program counts only the strings that **end** with the pattern. For the CSES example it prints `26` instead of `52` (verified). Once the pattern is found, every letter must lead back to m.

- **Copying the reference and not the row.** `step[k] = step[back]` without `clone()` makes several rows the same array. For `AA` with n = 3 the program prints `1951` (verified).
- **Moving `back` already for k = 0.** Then the pattern is compared with itself without a shift. For `AAB` with n = 4 it prints `51` (verified).
- **Writing into `ways` while reading from it.** The numbers of two lengths get mixed. The CSES example then prints `866021744` (verified).
- **Leaving out the modulus until the end.** `AA` with n = 6 is still right, and with n = 8 the program prints a number larger than the modulus (verified).
- **A crash for m > n.** With the table there is no problem. In a formula with 26^(n−m), the exponent is negative.

## 12. Pattern recognition

**The pattern:** counting strings with a finite automaton. Build the string letter by letter, keep the smallest state that decides the future, and count how many strings are in each state.

**Signals in the problem statement:**

- "How many strings of length n contain …" or "do not contain …".
- The strings are built from a small alphabet, and the condition can be checked while reading from left to right.
- n is around 1000 or larger, so the strings themselves can't be listed.
- The same string could be counted several times by a direct formula.

**Related problems in this list:**

- [[cses-string-matching|String Matching]]: finds the pattern in one given text, with the same borders.
- [[cses-finding-borders|Finding Borders]]: asks for the borders themselves.
- [[cses-finding-periods|Finding Periods]]: the shifts at which a string fits itself, as in the alternative.
- [[cses-dice-combinations|Dice Combinations]]: counting sequences step by step, with a sum as the state.
- [[cses-throwing-dice|Throwing Dice]]: a counting rule with a matrix power for a huge n.

**Takeaway:** ask which facts about the past can still change the future. Here it is one number: the length of the current match.

## 13. 60-second revision card

**Key insight:** while a string grows, only the matched length at its end matters. A wrong letter does what the longest shorter match would do.

**Invariant:** `ways[k]` counts the strings of the current length with matched length k. The sum of all entries is 26 to the power of the length.

**Complexity:** O(26 · n · m) time and O(26 · m) space.

**Code skeleton:**

```java title="Required Substring, compact"
import java.util.Scanner;

public class Main {
    public static void main(String[] args) {
        Scanner in = new Scanner(System.in);                // only two tokens to read
        int n = in.nextInt();
        String pattern = in.next();
        int m = pattern.length(), back = 0;
        int[][] step = new int[m + 1][26];
        for (int k = 0; k < m; k++) {
            int wanted = pattern.charAt(k) - 'A';
            step[k] = step[back].clone();
            step[k][wanted] = k + 1;
            if (k > 0) back = step[back][wanted];
        }
        java.util.Arrays.fill(step[m], m);
        int[] ways = new int[m + 1];
        ways[0] = 1;
        for (int i = 0; i < n; i++) {
            int[] after = new int[m + 1];
            for (int k = 0; k <= m; k++) {
                for (int next : step[k]) after[next] = (after[next] + ways[k]) % 1_000_000_007;
            }
            ways = after;
        }
        System.out.println(ways[m]);
    }
}
```

**Main traps:**

- The formula "places times free letters" counts strings twice.
- After a wrong letter, go to `step[back]`, not to 0.
- The state m keeps everything.
- A new array for each round, and `clone` for each row.

**What to say in one breath:** "I build the strings letter by letter and remember how many letters at the end match the pattern. A table tells me the next number for each letter: one more if it fits, otherwise what the longest shorter match would do. The full match stays forever. I start with one empty string and move the counts n times. The count in the full state is the answer, and each string is counted once."
