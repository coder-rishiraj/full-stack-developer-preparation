---
problemId: cses-string-matching
title: String Matching
source: cses
sourceUrl: https://cses.fi/problemset/task/1753
difficulty: medium
patterns: [strings, kmp, rolling-hash, z-function]
relatedLessons: [a1-strings-stringbuilder, a2-array-string-traversal, a2-hashing, a1-time-complexity, a14-deriving-optimization]
companies: []
timeToSolve: 40
---

## 1. Problem restatement

You get two lines. The first is a string, which I call the text. The second is a pattern. Count the places in the text where the pattern begins, with all its letters next to each other. Two occurrences may share letters.

**Example 1** (the CSES example)

- Input: `saippuakauppias`, then `pp`
- Output: `2`
- Why: `pp` stands at the places 4–5 and at the places 11–12.

**Example 2** (an extra example)

- Input: `abacababab`, then `abab`
- Output: `2`
- Why: `abab` begins at place 5 and again at place 7. The two occurrences share the letters at the places 7 and 8.

**What the problem statement guarantees**

- 1 ≤ n, m ≤ 10^6, where n is the length of the text and m the length of the pattern.
- Both consist of the letters a–z.
- Time limit: 1 second (memory limit 512 MB).

The statement does not promise that the pattern is shorter than the text.

## 2. Practice first: try it before reading on

If you have not solved this yet, stop here and try. A correct program takes five minutes. A program that is also fast for the worst input takes an idea.

**How to practise**

1. Set a timer for 40 minutes and talk out loud.
2. Write the direct solution. Then invent an input that makes it as slow as possible.
3. Take the pattern `abab`. You have matched `aba`, and the next letter of the text is a `c`. Which starting places can you rule out without reading any letter again?
4. Do the same for an `a` after the complete match `abab`.
5. Test with both examples, and with `aaaaa` and `aa`.

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> After a mismatch you have already read some letters of the text. You know them exactly, because they were equal to letters of the pattern. So what the pattern says about itself can replace a second look at the text.

> [!HINT] Hint 2: the kind of tool you need
> For each beginning of the pattern, find the longest shorter beginning of the pattern that is also its ending. For `aba` that is `a`, and for `abab` it is `ab`. The table of these lengths is called the prefix function, and the search with it is known as KMP. (There is another way: compare one number per window instead of m letters.)

> [!HINT] Hint 3: almost the whole plan
> Go through the text once and keep k, the number of pattern letters that fit at the end of what you have read. If the next letter equals the letter k + 1 of the pattern, increase k. If not, replace k by the table value for k and compare again, until it fits or k is 0. When k reaches m, count one occurrence and also replace k by the table value. The table itself is built with the same loop, by running the pattern against itself.

**Check yourself before revealing the walkthrough**

- [ ] `abacababab` with `abab` gives 2
- [ ] `aaaaa` with `aa` gives 4
- [ ] A pattern that is longer than the text gives 0
- [ ] A million times `a`, and a pattern of half a million letters, finishes within a second
- [ ] I can say why my solution never misses an occurrence

## 3. Interview script: understand the problem (≈4 min)

**Me:** I count the positions where the pattern begins. If two occurrences overlap, do both count?

**Interviewer:** What does the statement say?

**Me:** It asks for the number of positions where the pattern occurs. So yes, each starting position counts on its own. In `aaaaa`, the pattern `aa` begins at the places 1, 2, 3 and 4. That's 4.

**Interviewer:** Right.

**Me:** Can the pattern be longer than the text? The limits allow it.

**Interviewer:** Yes. What would you print?

**Me:** 0, as it fits nowhere. Now the sizes. Both can have a million letters. The direct way compares up to m letters at each start. For ordinary words, a mismatch comes after one or two letters. But a text of only `a` with a pattern like `aaaa…ab` goes wrong at the very last letter, at every start.

**Interviewer:** Do you think such inputs matter?

**Me:** For a judge, yes. For a real search, DNA data or log files with long runs can look like this. Let me do Example 2 by hand to see what is wasted:

```text
place     1 2 3 4 5 6 7 8 9 10
text      a b a c a b a b a b
start 1   a b a x                 fits 3 letters, then c is not b
start 5           a b a b         found
start 7               a b a b     found, shares places 7 and 8
```

**Me:** At start 5 I read the places 7 and 8. At start 7 I read them again, although I know what is there. That's the repeated work.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| n, m ≤ 10^6 | With m = n / 2 there are n / 2 starts with n / 2 letters each: 2.5 · 10^11 comparisons. I need about n + m steps. |
| Letters a–z | One `char` per letter. Any other character, such as `#`, never occurs, so I may use it as a marker. |
| Time limit 1 s | Lines of a million letters are read with `BufferedReader.readLine`. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| Overlapping occurrences all count | After a match I must not jump behind it. |
| The pattern may be longer than the text | The program must not read outside the text. The answer is 0. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| Only the number is wanted, not the positions | I don't store them. The number is at most n, so an `int` is enough. |
| Each line contains only the letters, with no spaces | I take the line as it is. |

### Edge cases I will keep in mind

- Overlapping occurrences: `aaaaa` with `aa`.
- The pattern is longer than the text.
- The pattern equals the text.
- A mismatch at the last letter only.
- One letter each, equal or different.
- An occurrence that begins inside a failed attempt: `aabaaabaaac` with `aabaaac`.

## 4. Think out loud: from first idea to best solution

> "Trying each start is correct. It is slow because one letter of the text can be compared with many letters of the pattern. There are two ways out. I can make the comparison of a whole window cheap, by comparing one number. Or I can use what I learned in a failed attempt, so that I never go back in the text."

### Approach 1: Try every start (too slow)

#### What I say out loud

> "For each place in the text I put the pattern there and compare letter by letter. I stop at the first difference. If all m letters fit, I count one."

#### Intuition

It is what the problem says, word for word. It is also a useful first program: for random letters it is fast, and I can test better solutions against it.

#### Algorithm

1. For each start from which m letters still fit into the text:
2. Count how many letters agree, from the left, until the first difference.
3. If all m agree, add 1 to the answer.

#### Why it is correct

It checks every possible start, and it counts a start only if all letters of the pattern are there. Each start is looked at once, so nothing is counted twice.

#### Dry run

Example 2: text `abacababab`, pattern `abab`.

| Start | Letters that fit | What stops it | Count |
|---|---|---|---|
| 1 | 3 (`aba`) | text `c`, pattern `b` | 0 |
| 2 | 0 | text `b`, pattern `a` | 0 |
| 3 | 1 (`a`) | text `c`, pattern `b` | 0 |
| 4 | 0 | text `c`, pattern `a` | 0 |
| 5 | 4 | nothing: found | 1 |
| 6 | 0 | text `b`, pattern `a` | 1 |
| 7 | 4 | nothing: found | 2 |

These are 17 comparisons for 10 letters.

#### Java code

```java title="Approach 1: try every start (only for small inputs)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;

public class Main {
    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        char[] text = in.readLine().toCharArray();
        char[] pattern = in.readLine().toCharArray();
        System.out.println(tryEveryStart(text, pattern));
    }

    static int tryEveryStart(char[] text, char[] pattern) {
        int count = 0;
        for (int start = 0; start + pattern.length <= text.length; start++) {
            int k = 0;                                      // letters that fit so far
            while (k < pattern.length && text[start + k] == pattern[k]) k++;
            if (k == pattern.length) count++;
        }
        return count;
    }
}
```

Both lines are read with `readLine`, which copes well with a million letters. An array of `char` avoids a method call for each letter.

#### Time complexity

**O((n − m + 1) · m)** in the worst case, which is at most n · m. How bad it gets depends on the letters:

- Text `aaaa…` and pattern `a…ab`: every start needs all m comparisons. For n = 20,000 and m = 10,000 I counted 100,010,000. For n = 10^6 and m = 500,000 it would be 500,001 · 500,000, about 2.5 · 10^11. At a rough 10^8 simple steps per second that is more than half an hour.
- A million random letters and a pattern of 1000 letters: I counted 1,039,861 comparisons. Nearly every start fails at once.

#### Space complexity

**O(1)** besides the two strings.

#### The bridge to the next approach

> "The starts are not the problem, there are only n of them. The problem is that one start can cost m comparisons. If I could describe a window of m letters by one number, a start would cost one comparison. Then I must get from the number of one window to the number of the next in a constant number of steps."

### Approach 2: One number per window (rolling hash)

#### What I say out loud

> "I read the letters as the digits of a number in a large base. Equal strings give equal numbers. When the window moves by one letter, I multiply by the base, add the new letter and take away the old one. The numbers would become huge, so I keep only the remainder modulo a large prime. Then different strings could get the same number by bad luck. I make that very unlikely with a random base, and I say so."

#### Intuition

Take a = 1, b = 2, c = 3 and so on, and the base 100. Then a window of letters can be read off from its number:

```text
window      number (base 100)
a b a b     01 02 01 02
b a b a     02 01 02 01      1. drop the first letter:         02 01 02
                             2. times 100, plus the new a:     02 01 02 01
```

Notice that only the first and the last digit pair are touched. The m − 2 letters in between move over together, in one multiplication. This is why it is called a **rolling hash**; the search method is known as Rabin–Karp. (A **hash** is a number that is computed from an object and stands for it, see [[a2-hashing|Hashing]].)

For long patterns the real number has millions of digits. So I calculate modulo the prime P = 2^61 − 1. The remainder fits into a `long`.

**What can go wrong.** Two different strings can have the same remainder. This is called a **collision**. Then the program counts an occurrence that is not there. With a fixed base, somebody who knows my program could build such an input. With a base that is chosen at random at the start, nobody can prepare for it.

#### Algorithm

1. Choose a random base.
2. Compute the number of the pattern, `want`, and base^m, called `power`.
3. Go through the text. Multiply `have` by the base and add the new letter. From letter m + 1 on, subtract the letter that leaves the window, times `power`.
4. Whenever a full window has been read and `have == want`, count one.

#### Why it is correct

**No occurrence is missed.** `have` is always the number of the last m letters: the new letter comes in with weight 1, all old weights grow by one factor, and the leaving letter has the weight base^m by then. Equal windows have equal numbers.

**A wrong hit is possible, but very unlikely.** Look at one window that differs from the pattern. The difference of the two numbers is a polynomial in the base, of degree at most m − 1, and not all coefficients are 0. Modulo a prime, such a polynomial has at most m − 1 zeros. So at most m − 1 of all possible bases are bad for this window.

There are at most n − m + 1 windows, so at most (n − m + 1)(m − 1) ≤ 2.5 · 10^11 bad bases in total. The program chooses between 2^60 ≈ 1.15 · 10^18 values. If all of them were equally likely, the chance of any error would be below 2.2 · 10^-7. (`java.util.Random` has only 48 bits of inner state, so it can't produce all of these values. In practice the point is that the input can't be made for a base that nobody knows.)

**The multiplication.** Two numbers below 2^61 have a product with up to 122 bits, too much for a `long`. So I split a = aHigh · 2^31 + aLow, and b in the same way:

```text
a * b  =  aHigh * bHigh * 2^62      2^61 leaves the remainder 1,
                                    so 2^62 counts as 2
       +  mid * 2^31                mid = aHigh * bLow + aLow * bHigh
                                    mid = midHigh * 2^30 + midLow,
                                    so mid * 2^31 = midHigh * 2^61
                                                  + midLow  * 2^31
                                    and 2^61 counts as 1
       +  aLow * bLow
```

The four parts are below 2^61, 2^32, 2^61 and 2^62. More exactly, the sum of their largest values is still below 2^63, so nothing overflows.

#### Dry run

Example 2, run with the fixed base 100 instead of a random one, so that the numbers are readable. `want` is 1 02 01 02, written 1020102.

| Place | New letter | Leaves | `have` | Equal to `want`? | Count |
|---|---|---|---|---|---|
| 1 | a | – | 1 | window not full | 0 |
| 2 | b | – | 102 | window not full | 0 |
| 3 | a | – | 10201 | window not full | 0 |
| 4 | c | – | 1020103 | no | 0 |
| 5 | a | a | 2010301 | no | 0 |
| 6 | b | b | 1030102 | no | 0 |
| 7 | a | a | 3010201 | no | 0 |
| 8 | b | c | 1020102 | yes | 1 |
| 9 | a | a | 2010201 | no | 1 |
| 10 | b | b | 1020102 | yes | 2 |

At place 4 the numbers 1020103 and 1020102 differ in the last digit pair only: `c` instead of `b`. One comparison finds this, not four.

#### Java code

```java title="Approach 2: one number per window (rolling hash)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.Random;

public class Main {
    static final long P = (1L << 61) - 1;                   // a prime number

    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        char[] text = in.readLine().toCharArray();
        char[] pattern = in.readLine().toCharArray();
        long base = 1000 + (new Random().nextLong() >>> 4); // different in every run, always below P
        System.out.println(count(text, pattern, base));
    }

    static int count(char[] text, char[] pattern, long base) {
        int m = pattern.length, count = 0;
        long want = 0, power = 1;                           // hash of the pattern, base^m
        for (char c : pattern) {
            want = (times(want, base) + c - 'a' + 1) % P;
            power = times(power, base);
        }
        long have = 0;                                      // hash of the last m letters of the text
        for (int i = 0; i < text.length; i++) {
            have = (times(have, base) + text[i] - 'a' + 1) % P;
            if (i >= m) {                                   // the letter that leaves the window
                have = (have + P - times(power, text[i - m] - 'a' + 1)) % P;
            }
            if (i >= m - 1 && have == want) count++;
        }
        return count;
    }

    /** a * b modulo 2^61 - 1, without a number above the limit of long. */
    static long times(long a, long b) {
        long aHigh = a >> 31, aLow = a & ((1L << 31) - 1);  // a = aHigh * 2^31 + aLow
        long bHigh = b >> 31, bLow = b & ((1L << 31) - 1);
        long mid = aHigh * bLow + aLow * bHigh;             // belongs to 2^31
        long midHigh = mid >> 30, midLow = mid & ((1L << 30) - 1);
        return (2 * aHigh * bHigh + midHigh + (midLow << 31) + aLow * bLow) % P;
    }
}
```

#### Time complexity

**O(n + m)** in every case. For each letter of the pattern there are two multiplications, for each letter of the text at most two. Together that is at most 2 · 10^6 letters. The running time doesn't depend on luck here, only the correctness does.

#### Space complexity

**O(1)** besides the two strings. The program needs only a few numbers.

#### The bridge to the next approach

> "This is linear, and I'd accept it in practice. But the answer is only right with very high probability, and the multiplication is a strange piece of code to write under time pressure. Can I get linear time with certainty?
>
> Back to the letters. After `aba` and then `c`, I know what the last letters of the text are: they are the beginning of the pattern. So the question 'where could the next occurrence begin?' is a question about the pattern alone. I can answer it before I look at the text."

### Approach 3: The prefix function, KMP (recommended)

#### What I say out loud

> "I read the text once from left to right and never go back. I keep k: how many letters of the pattern fit at the end of what I have read. If the next letter continues the pattern, k grows. If not, I fall back to the next shorter beginning of the pattern that still fits. These lengths depend only on the pattern, so I compute them first."

#### Intuition

**What survives a mismatch?** I have matched `aba`, and the next letter is not `b`. Can an occurrence begin inside these three letters? Move the pattern to the right until the overlap agrees:

```text
matched        a b a
moved by 1       a b ...      b against a: no
moved by 2         a ...      a against a: possible
```

So one letter survives: `a` is both the end of `aba` and its beginning. Such a piece has a name. A **border** of a string is a beginning that is also its ending, but not the whole string. For every length i, I store the longest border of the first i letters of the pattern. This table is the **prefix function**, usually written π (pi). For `abab`:

```text
i   first i letters   longest border   pi[i]
1   a                 none             0
2   ab                none             0
3   aba               a                1
4   abab              ab               2
```

**Reading the text with the table.** k can only be one of the numbers 0 to m. That gives a small map. A solid arrow means "the next letter fits", a dotted arrow means "fall back and compare again".

```mermaid title="The search for abab: k is the number of letters that fit"
flowchart LR
    S0["k = 0"] -->|a| S1["k = 1: a"]
    S1 -->|b| S2["k = 2: ab"]
    S2 -->|a| S3["k = 3: aba"]
    S3 -->|b| S4["k = 4: abab, count 1"]
    S1 -.-> S0
    S2 -.-> S0
    S3 -.-> S1
    S4 -.-> S2
```

Notice the dotted arrow from 4 to 2. After a complete match I don't start again from 0. The last two letters `ab` may be the beginning of the next occurrence.

**Building the table with the same idea.** The longest border of the first i + 1 letters is a border of the first i letters, extended by one letter. So I keep the current border k. If the new letter equals the letter after that border, the border grows. If not, I try the next shorter border, and that is `pi[k]`, which I already know.

#### Algorithm

1. **Table.** `pi[1] = 0`. For i = 1 to m − 1 (the letter `p[i]`, counted from 0): start with k, the longest border of the first i letters. While k > 0 and `p[i]` differs from `p[k]`, set `k = pi[k]`. If they are equal now, add 1 to k. Store `pi[i + 1] = k`.
2. **Search.** Start with k = 0. For each letter c of the text: while k > 0 and c differs from `pattern[k]`, set `k = pi[k]`. If they are equal now, add 1 to k.
3. If k = m, count one occurrence and set `k = pi[m]`.

With letters counted from 0, `pattern[k]` is the letter right after the first k letters.

#### Why it is correct

**Two facts about borders.**

*Fact 1: shorter candidates are borders.* Suppose the first k letters of the pattern fit at the end of the text read so far. Let a shorter beginning, of length j < k, fit there too. Then it is the ending of those k letters, and it is a beginning of the pattern. So it is a border of the first k letters.

*Fact 2: the chain k, `pi[k]`, `pi[pi[k]]`, … meets all of them.* `pi[k]` is the longest border. Any border that is shorter is a beginning and an ending of this longest border as well, so it is a border of the first `pi[k]` letters. The longest of those is `pi[pi[k]]`, and so on. No border is skipped.

**Invariant of the search:** before each letter, k is the length of the longest beginning of the pattern, shorter than m, that fits at the end of the letters read so far.

It is true at the start, with nothing read and k = 0. Now a letter c is read. Suppose the longest beginning that fits afterwards has the length L ≥ 1. Without c, a beginning of length L − 1 < m fitted before. By the two facts, L − 1 is in the chain that starts at k. The loop goes through this chain from long to short, and stops at the first one that is followed by c. So it finds exactly L. If no one fits, not even the empty beginning with `pattern[0] == c`, then L = 0.

An occurrence ends at this letter exactly if L = m, and then the program counts it. After that, `pi[m]` is the longest one shorter than m. So the invariant holds for the next letter.

**The table is right** for the same reason: a border of the first i + 1 letters without its last letter is a border of the first i letters, or empty. The loop tries all of these from long to short.

**The 30-second version to say to the interviewer:**

> "k is the length of the longest beginning of the pattern that fits at the end of the text so far. If the next letter doesn't fit, any other candidate must be a beginning of the pattern and also an ending of the part that is matched. That's a border. The table gives me the longest border, then the next one, and so on, so I skip no candidate. k grows at most once per letter, and each fallback makes it smaller, so there are at most as many fallbacks as letters. That's linear."

#### Dry run

**The table for `abab`:**

| Letter | k before | Comparison | `pi` |
|---|---|---|---|
| 2: b | 0 | b against a: no | `pi[2]` = 0 |
| 3: a | 0 | a against a: yes | `pi[3]` = 1 |
| 4: b | 1 | b against b: yes | `pi[4]` = 2 |

**The search in `abacababab`:**

| Place | Letter | k before | Fallbacks | k after | Count |
|---|---|---|---|---|---|
| 1 | a | 0 | – | 1 | 0 |
| 2 | b | 1 | – | 2 | 0 |
| 3 | a | 2 | – | 3 | 0 |
| 4 | c | 3 | 3 → 1 → 0, because `c` is neither the second `b` nor the first `b` nor `a` | 0 | 0 |
| 5 | a | 0 | – | 1 | 0 |
| 6 | b | 1 | – | 2 | 0 |
| 7 | a | 2 | – | 3 | 0 |
| 8 | b | 3 | – | 4: found, go on with `pi[4]` = 2 | 1 |
| 9 | a | 2 | – | 3 | 1 |
| 10 | b | 3 | – | 4: found, go on with 2 | 2 |

Place 9 needs one comparison. The letters at the places 7 and 8 are not read again: k = 2 says that they are `ab`.

#### Java code

```java title="Approach 3: the prefix function, KMP (recommended)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;

public class Main {
    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        char[] text = in.readLine().toCharArray();
        char[] pattern = in.readLine().toCharArray();
        int[] pi = prefixFunction(pattern);

        int k = 0;                                          // letters of the pattern that fit at the end
        int count = 0;
        for (char c : text) {
            while (k > 0 && c != pattern[k]) k = pi[k];     // shorter and shorter beginnings
            if (c == pattern[k]) k++;
            if (k == pattern.length) {
                count++;
                k = pi[k];                                  // the next occurrence may overlap this one
            }
        }
        System.out.println(count);
    }

    /** pi[i] = length of the longest border of the first i letters of p. */
    static int[] prefixFunction(char[] p) {
        int[] pi = new int[p.length + 1];
        int k = 0;                                          // the border that is being extended
        for (int i = 1; i < p.length; i++) {
            while (k > 0 && p[i] != p[k]) k = pi[k];
            if (p[i] == p[k]) k++;
            pi[i + 1] = k;
        }
        return pi;
    }
}
```

#### Time complexity

**O(n + m)** in the worst case. There is a loop inside a loop, so this needs an argument. In the search, k grows by at most 1 per letter, so by at most n in total. Each fallback makes k smaller by at least 1, and k is never negative. So there are at most n fallbacks in the whole run, however they are spread. The same holds for the table with m letters.

Counting this way over the whole run, and not for one letter, is called an **amortized** argument. In a counted run with a million times `a` and the pattern `a…ab` of 500,000 letters there were 500,001 fallbacks in the text.

So the whole program takes a few million steps. On my laptop it needed less than 0.1 seconds for texts of a million letters, including the start of the JVM (JDK 17, three runs per input). Approach 2 was about as fast.

#### Space complexity

**O(m)** besides the two strings: the table has m + 1 numbers, about 4 MB for the longest pattern. The text itself isn't needed after a letter was processed.

#### The bridge to the next approach

> "This is the solution I'd hand in. There is a second classical table that solves the problem too. It answers a slightly different question: how far does the string agree with its own beginning, from each place on? Some people find it easier to remember, and it's useful for other tasks."

### Alternative: The Z-function on pattern + # + text

#### What I say out loud

> "I write the pattern, a marker and the text one after the other. For each place I compute how many letters from there on agree with the beginning of the whole string. The beginning is the pattern. So wherever this number is m, the pattern occurs."

#### Intuition

For a string s, let `z[i]` be the number of letters from place i on that agree with the beginning of s. For the joined string of Example 2:

```text
index   0 1 2 3 4 5 6 7 8 9 10 11 12 13 14
letter  a b a b # a b a c a b  a  b  a  b
z       0 0 2 0 0 3 0 1 0 4 0  4  0  2  0
                          ^    ^            z = 4 = m: two occurrences
```

The `#` occurs nowhere else. So no agreement can run past the end of the pattern, and `z` is never larger than m in the text part.

All values can be found in linear time. I keep the piece s[l..r−1] that agrees with the beginning and reaches farthest to the right. Inside this piece, the letters are a copy of the beginning. So the value for i has been computed before, at the index i − l. Only letters beyond r are new.

The page [[cses-string-functions|String Functions]] builds this step by step and compares it with the prefix function.

#### Algorithm

1. Join pattern, `#` and text.
2. For i from 1 on: if i < r, start with `z[i] = min(r - i, z[i - l])`, otherwise with 0.
3. Compare further letters while they agree, and count them.
4. If the piece from i reaches beyond r, set l = i and r = i + `z[i]`.
5. Count all indices i > m with `z[i] = m`.

#### Why it is correct

**The start value never promises too much.** The letters i to r − 1 are equal to the letters i − l to r − l − 1, because s[l..r−1] is a copy of the beginning. `z[i - l]` letters from there agree with the beginning. The minimum cuts off what lies behind r, because nothing is known about it. After that, the loop compares letter by letter until the first difference. So `z[i]` is exact.

**The count is right.** `z[i] = m` for an index in the text part means that the m letters from there are the pattern. More than m is impossible: letter m of the joined string is `#`, and the text has none.

#### Dry run

The joined string `abab#abacababab`. The piece [l, r) is given before the step.

| i | Letter | Piece | Start value | `z[i]` | What happened |
|---|---|---|---|---|---|
| 1 | b | – | 0 | 0 | b against a |
| 2 | a | – | 0 | 2 | `ab` agrees, `#` stops it; the piece is [2, 4) |
| 3 | b | [2, 4) | min(1, 0) = 0 | 0 | copy of index 1 |
| 4 | # | – | 0 | 0 | the marker agrees with nothing |
| 5 | a | – | 0 | 3 | `aba`, then c against b; the piece is [5, 8) |
| 6 | b | [5, 8) | min(2, 0) = 0 | 0 | copy of index 1 |
| 7 | a | [5, 8) | min(1, 2) = 1 | 1 | cut off at r; the next letter c doesn't fit |
| 8 | c | – | 0 | 0 | c against a |
| 9 | a | – | 0 | 4 | found; the piece is [9, 13) |
| 10 | b | [9, 13) | min(3, 0) = 0 | 0 | copy |
| 11 | a | [9, 13) | min(2, 2) = 2 | 4 | two letters known, two more compared: found |
| 12 | b | [11, 15) | min(3, 0) = 0 | 0 | copy |
| 13 | a | [11, 15) | min(2, 2) = 2 | 2 | the string ends |
| 14 | b | [11, 15) | min(1, 0) = 0 | 0 | copy |

The value 4 occurs twice, so the answer is 2.

#### Java code

```java title="Alternative: the Z-function on pattern + # + text"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;

public class Main {
    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        String text = in.readLine(), pattern = in.readLine();
        int[] z = zFunction((pattern + "#" + text).toCharArray());
        int m = pattern.length(), count = 0;
        for (int i = m + 1; i < z.length; i++) if (z[i] == m) count++;
        System.out.println(count);
    }

    /** z[i] = how many letters from place i on agree with the beginning of s. */
    static int[] zFunction(char[] s) {
        int[] z = new int[s.length];
        int l = 0, r = 0;                                   // s[l..r-1] copies the beginning, r as large as possible
        for (int i = 1; i < s.length; i++) {
            if (i < r) z[i] = Math.min(r - i, z[i - l]);    // known from the copy
            while (i + z[i] < s.length && s[z[i]] == s[i + z[i]]) z[i]++;
            if (i + z[i] > r) {
                l = i;
                r = i + z[i];
            }
        }
        return z;
    }
}
```

#### Time complexity

**O(n + m)** in the worst case. Every successful comparison moves r one place to the right, so there are at most n + m of them. Each index has at most one failed comparison. For a million times `a` and a pattern of 500,000 times `a` I counted 1,499,999 successful comparisons.

#### Space complexity

**O(n + m)**: the joined string and the table have n + m + 1 entries. For the largest input that is about 8 MB for the numbers and 4 MB for the letters. This is more than KMP needs, because the table also covers the text.

## 5. Comparison table

n = length of the text, m = length of the pattern.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Try every start | O(n + m) for random letters | O(n · m) | O(1) |
| 2. Rolling hash | O(n + m) | O(n + m), wrong with a tiny probability | O(1) |
| 3. KMP | O(n + m) | O(n + m) | O(m) |
| Alternative: Z-function | O(n + m) | O(n + m) | O(n + m) |

The two strings themselves are not counted.

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Try every start | Five lines, fast for ordinary texts | Up to 2.5 · 10^11 comparisons here | Short patterns; as a reference for tests |
| 2. Rolling hash | Constant memory; the idea carries over to other tasks | Not certain; needs a careful multiplication | If many substrings must be compared with each other |
| 3. KMP | Certain and linear; reads the text once | The fallback needs an explanation | The answer in an interview |
| Alternative: Z-function | One table, one simple test at the end | Holds the whole text in memory | If you remember it better, or need z for something else |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 3. Say in two sentences why trying every start can be slow, with `aaaa…ab` as the example. Then ask what a failed attempt has told you. This leads to the borders of the pattern.

**Is it optimal?** In the worst case, a correct program must look at essentially all letters of both strings, so Ω(n + m) is a lower bound. KMP reaches it.

**When another one is better in practice:** for short patterns and ordinary texts, `String.indexOf` or Approach 1 is fine. If many pieces of one text have to be compared, the hash is more flexible.

**Where to stop:** after Approach 3. Mention that the Z-function would also work. Don't write both.

## 7. Interview script: code it and test it

### What I say while coding

> "I index the table by length: `pi[i]` belongs to the first i letters. So `pi[0]` and `pi[1]` are 0, and the array has m + 1 places. Then `p[k]` is the letter after a border of length k."

> "The table loop starts with the second letter. A single letter has no border, because the whole string doesn't count."

> "Here is the step that is easy to get wrong: after a mismatch, k becomes `pi[k]`, not 0. And it's a `while`, because the shorter border may not fit either."

> "The condition `k > 0` comes first. At k = 0 there is no shorter beginning. Then only the first letter is compared."

> "After a match I set `k = pi[k]` at once. That handles overlaps, and it keeps k below m, so `pattern[k]` is always inside the array."

### Testing out loud

**A normal case, Example 2:** the table is 0, 0, 1, 2. k runs 1, 2, 3, then falls to 0 at the `c`, then 1, 2, 3, 4. I count one and go on with 2, then 3, 4. It prints `2`. Correct.

**Overlapping, `aaaaa` with `aa`:** `pi[2]` is 1. After the second letter k is 2, and it goes on with 1. Each further letter gives another match. It prints `4`. Correct.

**Pattern longer than the text, `abc` with `abcd`:** k reaches 3 and the text ends. k is never 4. It prints `0`, without a special case. Correct.

**Pattern equal to the text, `abc` with `abc`:** k is 3 at the last letter. It prints `1`. Correct.

**Mismatch at the last letter, `abc` with `abd`:** k is 2, then `c` against `d` fails, `pi[2]` is 0, and `c` is not `a`. It prints `0`. Correct.

**One letter, `a` with `b` and `a` with `a`:** in the first case k stays 0, and it prints `0`. In the second, k becomes 1 = m, and it prints `1`. Correct.

**An occurrence inside a failed attempt, `aabaaabaaac` with `aabaaac`:** the first six letters fit, and then `b` comes instead of `c`. The border of `aabaaa` is `aa`, so k falls to 2, and `b` fits there: k = 3. Four letters later k reaches 7. It prints `1`. Correct.

**Official tests:** the site stores 12 small CSES tests for this problem, with at most 13 letters. All programs on this page pass them. As they are so short, I also compared every program with a plain search, on all texts of up to 9 letters `a` and `b` with all patterns of up to 5. With a million letters I tested equal letters, `abab…`, Fibonacci strings and random letters. Approach 1 got only the inputs that need at most 100 million comparisons.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 4 min | Overlaps, a pattern that is too long, the sizes |
| Direct solution | 4 min | Code in words, the bad input `aaaa…ab` |
| Hash idea | 4 min | One number per window, collisions |
| Borders | 10 min | What survives a mismatch, the table for a small pattern |
| Code | 9 min | Table, then search |
| Test | 5 min | Example, overlap, last-letter mismatch |
| Challenges and follow-ups | 8 min | Why linear, why nothing is missed |
| Reserve | 1 min | |

**Where the time should go:** into the table for one small pattern, by hand. Once you can explain `pi[3]` and `pi[4]` for `abab`, the code follows.

**If you get stuck:**

1. Write down a matched part and move the pattern below it, one step at a time. The first position that agrees is the border.
2. If you can't remember how to build the table, compute it by trying all lengths. It is slow, but the search is right, and you can improve the table afterwards.
3. If the fallback stays unclear, switch to the rolling hash. It is linear too, and its idea can be explained in a minute. Say honestly that it can fail with a tiny probability.

## 9. Interviewer challenges

### About the idea

#### There is a `while` inside the `for`. Why isn't that O(n · m)?

**What they are testing:** the amortized argument.

**How to reason:** look at how k changes over the whole run, not at one letter.

**What I say:** "One letter can cause many fallbacks, that's true. But each fallback makes k smaller by at least 1. And k grows by at most 1 per letter. Over the whole text it can grow at most n times, so it can shrink at most n times. That's at most 2n steps together."

**Nuance:** a single letter can still take up to m steps. If letters arrive one by one and each needs a guaranteed quick answer, a table with the next state for every k and every letter helps. It costs 26 · m entries.

#### When you fall back, how do you know that you don't skip an occurrence?

**What they are testing:** the correctness, which is the heart of KMP.

**How to reason:** an occurrence that is still possible has begun inside the matched part.

**What I say:** "Suppose an occurrence begins somewhere inside the k matched letters. Then the rest of these letters, from there on, is a beginning of the pattern. It's also an ending of the matched part. So it's a border of it. I try the longest border first, which is the earliest possible start. Then the next one. Every possible start is tried."

**Nuance:** this is why the table must hold the *longest* border. A shorter one would jump over a start.

### About the alternatives

#### How sure are you about the hash solution?

**What they are testing:** whether you can speak about probability precisely.

**How to reason:** count the bad bases for one window, then add up over all windows.

**What I say:** "For one wrong window, fewer than m bases give the same remainder. With all windows that is at most 2.5 · 10^11 bad bases, and I choose from about 10^18. So the chance is around one in five million per run, if the base is really chosen evenly. If I need certainty, I compare the letters at every hit. But for `aaaa` with `aaa`, each start is a real hit, and then I'm back at n · m."

**Nuance:** the size of the prime matters. With a prime near 10^9, a million different windows are too many to be safe.

#### Why don't you call `indexOf` in a loop?

**What they are testing:** whether you know what a library method costs.

**How to reason:** the documentation of `String.indexOf` says what it returns, but gives no bound for the time.

**What I say:** "For everyday texts I would. But I don't know its worst case, so I tried it. With 200,000 times `a` and 99,999 times `a` plus `b`, it took more than two seconds on my laptop with JDK 17. For five times these lengths I'd expect about 25 times as much. KMP needs less than 0.1 seconds for a million letters."

**Nuance:** this is the behaviour of one implementation, not a rule of the language. Another Java version may differ.

## 10. Follow-up questions the interviewer might ask

**"Print the starting positions instead of the number."**
A match that ends at the letter i (counted from 1) begins at i − m + 1. Append this number. O(n + m) time, O(m) space besides the output.

**"The text is a stream and doesn't fit into memory."**
KMP needs only the pattern, the table and k. Each new letter is processed and forgotten. O(m) space, and amortized O(1) per letter.

**"There are many patterns for one text."**
One KMP run per pattern costs O(n) each. For many patterns, build one structure for all of them (a trie with fallbacks, known as Aho–Corasick) or a suffix array of the text. See [[cses-finding-patterns|Finding Patterns]]. The first way takes O(n + total length of the patterns) time and space for an alphabet of fixed size, without printing.

**"Is one string a rotation of another one?"**
If both have the length n, search for the second one in the first one written twice. O(n) time and space.

**"How many strings of length n contain the pattern?"**
Use k as the state of a table and count strings per state. For a pattern of length m that is O(n · m · 26) time. [[cses-required-substring|Required Substring]] does this.

**"Find the longest beginning of the text that is also its ending."**
That is the last value of the prefix function of the text itself. O(n) time and space. See [[cses-finding-borders|Finding Borders]].

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Continuing behind a match.** Jumping over the found letters loses overlapping occurrences. `aaaaa` with `aa` gives 2 instead of 4 (verified).
- **Jumping over a failed attempt.** If Approach 1 continues at the letter where it failed, it prints 0 for `aaab` with `aab` (verified). The occurrence begins inside the failed attempt.
- **Testing only with words.** Approach 1 is fast on all of them. Always try equal letters with a different last one.
- **Calling the hash solution certain.** Its running time is certain, its answer is not.

### Implementation mistakes

> [!MISTAKE] Setting k to 0 after a mismatch
> For `aabaaabaaac` with `aabaaac` the program then prints `0` instead of `1` (verified). For Example 2 it still prints the right `2`, so that example doesn't reveal the mistake.

- **Setting k to 0 after a match.** Example 2 gives 1 instead of 2, and `aaaaa` with `aa` gives 2 instead of 4 (verified).
- **No fallback after a match.** k stays m, and the next letter reads `pattern[m]`. Example 2 ends with an `ArrayIndexOutOfBoundsException` (verified).
- **`if` instead of `while` in the search.** `aabaa` with `aaa` gives 1 instead of 0 (verified). After one fallback from 2 to 1, the `b` still doesn't fit, but k stays 1.
- **`if` instead of `while` in the table.** `aaabaab` with `aaab` gives 2 instead of 1 (verified).
- **Leaving out the `#` in the alternative.** With the test `z[i] == m`, `aaaaa` with `aa` gives 1 instead of 4 (verified), because the agreement runs on beyond the pattern.
- **Multiplying two 61-bit numbers directly.** With `a * b % P`, Example 2 gives 0 instead of 2 for a random base (verified), as the product overflows.
- **`start + m < n` instead of `<=`.** The last start is never tried. `abc` with `abc` gives 0 (verified).

## 12. Pattern recognition

**The pattern:** run through the text once and remember how much of the pattern fits at the end. After a mismatch, the pattern's own borders say how to go on.

**Signals in the problem statement:**

- One string is searched in another one, and both are long.
- The words "prefix", "suffix", "repeat" or "period" appear.
- Overlapping occurrences matter.
- n · m is far too large, but n + m is small.

**Related problems in this list:**

- [[cses-finding-borders|Finding Borders]]: the chain of fallbacks is itself the answer.
- [[cses-finding-periods|Finding Periods]]: each border belongs to a period.
- [[cses-string-functions|String Functions]]: print the Z-function and the prefix function.
- [[cses-required-substring|Required Substring]]: the matched length as the state of a table.
- [[cses-finding-patterns|Finding Patterns]]: many patterns in one text.
- [[nc-permutation-in-string|Permutation in String]]: a sliding window in which the order of the letters doesn't matter.

**Takeaway:** a failed attempt is not wasted. The letters that fitted are letters of the pattern, so the pattern itself tells you where to continue.

## 13. 60-second revision card

**Key insight:** after a mismatch, the next candidate is the longest border of the matched part. It depends only on the pattern.

**Invariant:** k is the length of the longest beginning of the pattern (shorter than m) that fits at the end of the text read so far.

**Complexity:** O(n + m) time, O(m) space.

**Code skeleton:**

```java title="String Matching with the prefix function"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;

public class Main {
    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        char[] text = in.readLine().toCharArray(), p = in.readLine().toCharArray();
        int[] pi = new int[p.length + 1];
        for (int i = 1, k = 0; i < p.length; i++) {
            while (k > 0 && p[i] != p[k]) k = pi[k];
            if (p[i] == p[k]) k++;
            pi[i + 1] = k;
        }
        int count = 0, k = 0;
        for (char c : text) {
            while (k > 0 && c != p[k]) k = pi[k];
            if (c == p[k]) k++;
            if (k == p.length) {
                count++;
                k = pi[k];
            }
        }
        System.out.println(count);
    }
}
```

**Main traps:**

- Fall back to `pi[k]`, not to 0, and use `while`.
- Also fall back after a match.
- `pi[i]` belongs to a length, `p[k]` is the letter after it.
- With the Z-function: put a marker between pattern and text.

**What to say in one breath:** "I keep how many letters of the pattern fit at the end of the text. If the next letter fits, the number grows. If not, I go to the longest border of the matched part, and try again. The borders come from a table that I build by running the pattern against itself. The number grows at most once per letter, so all fallbacks together are linear."
