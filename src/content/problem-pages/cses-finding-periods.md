---
problemId: cses-finding-periods
title: Finding Periods
source: cses
sourceUrl: https://cses.fi/problemset/task/1733
difficulty: medium
patterns: [strings, prefix-function, z-function, rolling-hash]
relatedLessons: [a1-strings-stringbuilder, a2-array-string-traversal, a2-hashing, a1-time-complexity, a14-deriving-optimization]
companies: []
timeToSolve: 35
---

## 1. Problem restatement

You get a string of n letters. Take its first p letters and write them again and again. If this gives the whole string, p is a period length. The last copy may be cut off when the string ends. Print all period lengths in increasing order.

**Example 1** (the CSES example)

- Input: `abcabca`
- Output: `3 6 7`
- Why: `abc|abc|a` works with a cut last copy. `abcabc|a` works too. The whole string, written once, always works.

**Example 2** (an extra example)

- Input: `abaababaab`
- Output: `5 8 10`
- Why: `abaab|abaab` are two complete copies. `abaababa|ab` is one copy and the first two letters of another one. 10 is the whole string.

**What the problem statement guarantees**

- 1 ≤ n ≤ 10^6.
- The string consists of the letters a–z.
- Time limit: 1 second (memory limit 512 MB).

## 2. Practice first: try it before reading on

If you have not solved this yet, stop here and try. Look closely at the last copy: it may be cut off, and that changes which lengths are possible.

**How to practise**

1. Set a timer for 35 minutes and talk out loud.
2. Write the direct solution. Find a string that makes it slow although only one length works.
3. For `abaababaab` and p = 8, write the string down twice, the second time moved 8 places to the right. Do the same for p = 5 and p = 3. What do you see where the two copies overlap?
4. Say in one sentence what has to be true in the overlap. Prove it in both directions.
5. Test with both examples, with one letter, and with a string of different letters.

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> If the string repeats every p letters, each letter is equal to the one p places before it. You can check this without thinking about copies at all.

> [!HINT] Hint 2: the kind of tool you need
> "Each letter is equal to the one p places before" means: the string without its first p letters is equal to the string without its last p letters. So there is a beginning of length n − p that is also an ending. Such a piece is called a border, and the prefix function finds all of them.

> [!HINT] Hint 3: almost the whole plan
> Compute `pi[i]`, the length of the longest border of the first i letters, for all i in linear time. Start with k = `pi[n]`. While k > 0, print n − k and set k = `pi[k]`. At the end print n. Long borders come first, so the periods come out in increasing order.

**Check yourself before revealing the walkthrough**

- [ ] `abcabca` gives `3 6 7`
- [ ] `abaababaab` gives `5 8 10`: 8 is there, although 10 is not a multiple of 8
- [ ] `abc` gives `3`
- [ ] A million equal letters finish within a second
- [ ] I can prove why a cut last copy causes no trouble

## 3. Interview script: understand the problem (≈4 min)

**Me:** A period is a beginning that produces the whole string when I repeat it. The last copy can be incomplete. So the length of the period doesn't have to divide n?

**Interviewer:** Right. Look at the example.

**Me:** `abcabca` has 7 letters and the period 3. The third copy has only its `a`. And 6 is a period too: one complete copy, and then only `a`. How short can the last copy be?

**Interviewer:** What does the definition say?

**Me:** Nothing about a minimum. So a last copy with a single letter is fine. And the whole string is a period of itself, with one copy. So the output always contains n, and it's never empty.

**Interviewer:** Good. Try Example 2 by hand.

**Me:** I put the copies below the string:

```text
place      1 2 3 4 5 6 7 8 9 10
string     a b a a b a b a a b
p = 3      a b a|a b a|a          place 7 should be a, but it is b
p = 5      a b a a b|a b a a b    works
p = 8      a b a a b a b a|a b    works, the last copy is cut
```

**Me:** 5 works, so 10 works as well, two copies at once. But 8 isn't a multiple of 5. So I can't find one period and print its multiples.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| n ≤ 10^6 | Testing each p letter by letter can cost n² / 2 = 5 · 10^11 steps. I need about n or n log n. |
| The last repetition may be partial | p doesn't have to divide n. All p from 1 to n are candidates. |
| Letters a–z | A `char` array is enough. |
| Time limit 1 s | Up to a million numbers are printed, so they go into one `StringBuilder`. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| p doesn't have to divide n | I must not restrict the search to divisors. |
| The last copy can be as short as one letter | Even n − 1 can be a period. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| The whole string counts as a period | The example prints 7. So n is always the last number. |
| The numbers are separated by spaces, in one line | The example shows it. |

### Edge cases I will keep in mind

- One letter: the only period is 1.
- All letters different: only n.
- All letters equal: every length from 1 to n.
- Equal letters with a different last one: only n, but only the last letter shows it.
- Complete copies only: `abab`.
- A last copy with one letter: `abcda`.

## 4. Think out loud: from first idea to best solution

> "I can test each p by writing the copies below the string. To be faster, I can compare whole copies by one number each. But maybe I don't need the copies at all. If the string repeats every p letters, I can move it by p places and it still agrees with itself. That's one comparison of two long pieces instead of many short ones."

### Approach 1: Write the copies below the string (too slow)

#### What I say out loud

> "For each p, I go through the string and compare each letter with the letter that the repeated beginning has there. That's the letter at index i modulo p."

#### Intuition

This is the picture from the interview as a program. Index i lies in some copy, and i modulo p says at which place of this copy.

#### Algorithm

1. For each p from 1 to n:
2. For each index i from p to n − 1, compare `s[i]` with `s[i % p]`. Stop at the first difference.
3. If there was no difference, print p.

#### Why it is correct

The repeated beginning has the letter `s[i % p]` at index i. The first p letters are the beginning itself, so they need no test. The loop ends at n, so a cut last copy is handled without a special case.

#### Dry run

Example 2, `abaababaab`.

| p | First place that differs | Period? |
|---|---|---|
| 1 | 2: b, wanted a | no |
| 2 | 4: a, wanted b | no |
| 3 | 7: b, wanted a | no |
| 4 | 5: b, wanted a | no |
| 5 | none, 5 letters compared | **yes** |
| 6 | 7: b, wanted a | no |
| 7 | 9: a, wanted b | no |
| 8 | none, 2 letters compared | **yes** |
| 9 | 10: b, wanted a | no |
| 10 | none, nothing to compare | **yes** |

These are 19 comparisons.

#### Java code

```java title="Approach 1: write the copies below the string (only for small inputs)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;

public class Main {
    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        char[] s = in.readLine().toCharArray();
        StringBuilder out = new StringBuilder();
        for (int p = 1; p <= s.length; p++) {
            if (repeats(s, p)) out.append(p).append(' ');
        }
        System.out.println(out);
    }

    /** Do the first p letters, written again and again, give s? */
    static boolean repeats(char[] s, int p) {
        for (int i = p; i < s.length; i++) if (s[i] != s[i % p]) return false;
        return true;
    }
}
```

#### Time complexity

**O(n²)** in the worst case. For equal letters, p needs n − p comparisons, n(n − 1) / 2 together. For `aaa…ab` it is the same number, because only the last letter is wrong. In both cases I counted 199,990,000 comparisons for n = 20,000. For n = 10^6 it would be about 5 · 10^11, more than an hour at a rough 10^8 per second.

For a million random letters I counted 1,040,177.

#### Space complexity

**O(1)** besides the string and the output.

#### The bridge to the next approach

> "Many comparisons are of the form 'is this copy equal to the first one?'. A copy has p letters. If I could compare a whole copy in one step, p would cost only n / p steps. For small p that's still a lot, but for large p it's almost nothing."

### Approach 2: Compare whole copies by their hash

#### What I say out loud

> "I prepare the hash of every beginning of the string. From two of them I get the hash of any piece in constant time. For each p, I go from copy to copy and compare its hash with the hash of the beginning of the same length. The last copy may be shorter."

#### Intuition

For p = 3 and the string of Example 2:

```text
a b a | a b a | b a a | b
[1-3]   [4-6]   [7-9]
        equal   differs from the first block: stop
```

How many blocks are there, for all p together? For p there are about n / p. So the sum is n/1 + n/2 + n/3 + … + n/n. The sum 1 + 1/2 + 1/3 + … + 1/n is called the harmonic sum and grows like the natural logarithm of n. For n = 10^6 it is about 14.4. So all lengths together need about 14 million block comparisons, and not 10^12.

The hash is the one from [[cses-string-matching|String Matching]]: letters are digits in a large base, modulo the prime 2^61 − 1. If `hash[i]` belongs to the first i letters, then the piece from index a with L letters has the hash `hash[a + L] - hash[a] * base^L`. This is like cutting off the first digits of a number: 12345 − 12 · 1000 = 345.

#### Algorithm

1. Choose a random base. Compute `hash[i]` and `power[i] = base^i` for all i.
2. For each p: go through the blocks that start at p, 2p, 3p, …. The length of a block is p, or less at the end of the string.
3. Compare the hash of the block with `hash[length]`. Stop at the first difference.
4. If the end is reached, print p.

#### Why it is correct

p is a period exactly if every complete block is equal to the first p letters, and the cut block is equal to the beginning of its own length. The program tests this.

Equal pieces have equal hashes, so no period is missed. Different pieces may have equal hashes by bad luck. For a block of L letters, at most L − 1 bases are bad. The blocks of one p have at most n letters together. So for all p there are fewer than n² = 10^12 bad bases, out of 2^60 ≈ 1.15 · 10^18 values. If all values were equally likely, the chance of a wrong output would be below 10^-6. (`java.util.Random` can't produce all of them, but the base is unknown to whoever writes the input.)

#### Dry run

Example 2, run with the fixed base 100. So 1020101 means `abaa`.

| p | Blocks after the first one | Period? |
|---|---|---|
| 1 | place 2: 2, wanted 1 | no |
| 2 | places 3–4: 101, wanted 102 | no |
| 3 | places 4–6: 10201, equal; places 7–9: 20101, wanted 10201 | no |
| 4 | places 5–8: 2010201, wanted 1020101 | no |
| 5 | places 6–10: 102010102, equal | **yes** |
| 6 | places 7–10: 2010102, wanted 1020101 | no |
| 7 | places 8–10: 10102, wanted 10201 | no |
| 8 | places 9–10: 102, equal | **yes** |
| 9 | place 10: 2, wanted 1 | no |
| 10 | none | **yes** |

For p = 8 the block has only two letters, so it is compared with the first two letters. In total there are 10 block comparisons.

#### Java code

```java title="Approach 2: compare whole copies by their hash"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.Random;

public class Main {
    static final long P = (1L << 61) - 1;                   // a prime number

    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        char[] s = in.readLine().toCharArray();
        long base = 1000 + (new Random().nextLong() >>> 4); // different in every run, always below P
        int n = s.length;
        long[] hash = new long[n + 1];                      // hash[i] = hash of the first i letters
        long[] power = new long[n + 1];                     // power[i] = base^i
        power[0] = 1;
        for (int i = 0; i < n; i++) {
            hash[i + 1] = (times(hash[i], base) + s[i] - 'a' + 1) % P;
            power[i + 1] = times(power[i], base);
        }

        StringBuilder out = new StringBuilder();
        for (int p = 1; p <= n; p++) {
            int start = p;                                  // everything before start is right
            while (start < n) {
                int length = Math.min(p, n - start);        // the last block may be shorter
                long block = (hash[start + length] + P - times(hash[start], power[length])) % P;
                if (block != hash[length]) break;
                start += length;
            }
            if (start == n) out.append(p).append(' ');
        }
        System.out.println(out);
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

**O(n log n)** in the worst case, by the harmonic sum. For a million equal letters I counted 13,969,985 blocks. That run took about 0.15 seconds on my laptop, including the start of the JVM. If most lengths fail at the first block, it is close to n blocks.

#### Space complexity

**O(n)**: two `long` arrays with n + 1 entries, about 16 MB.

#### The bridge to the next approach

> "This is fast enough. But it tests a chain of equalities: block 2 equals block 1, block 3 equals block 1, and so on. If all blocks are equal, then each block also equals the block before it. So I could move the whole string by p places and lay it over itself. Everything in the overlap must agree.
>
> That's a single statement about one piece: the string without its first p letters equals the string without its last p letters. So the last n − p letters are also the first n − p letters. I know these pieces. They are the borders."

### Approach 3: Periods are borders, seen from the other side (recommended)

#### What I say out loud

> "p is a period exactly if the first n − p letters are equal to the last n − p letters. So each border of length k gives the period n − k, and the other way round. The prefix function gives me all borders, from the longest to the shortest. So the periods come out from the shortest to the longest, as the output wants them."

#### Intuition

A **border** is a beginning that is also an ending, but not the whole string. Here is Example 2, laid over itself for p = 5, 8 and 3:

```text
string           a b a a b a b a a b
moved by 5                 a b a a b a b a a b
overlap                    a b a a b              agrees: border of 5

string           a b a a b a b a a b
moved by 8                       a b a a b a b a a b
overlap                          a b              agrees: border of 2

string           a b a a b a b a a b
moved by 3             a b a a b a b a a b
overlap                a b a x                    b against a: differs
```

Notice that nobody talks about copies any more. A cut last copy is not a special case. The overlap ends where the string ends.

All borders form a chain, because the shorter ones are borders of the longest one:

```mermaid title="The chain of abaababaab: each border k gives the period 10 - k"
flowchart LR
    A["pi[10] = 5: border abaab"] --> B["pi[5] = 2: border ab"]
    B --> C["pi[2] = 0: empty border"]
    A -.-> P1["period 10 - 5 = 5"]
    B -.-> P2["period 10 - 2 = 8"]
    C -.-> P3["period 10 - 0 = 10"]
```

`pi[i]` is the length of the longest border of the first i letters. This table is called the **prefix function**. [[cses-finding-borders|Finding Borders]] builds it step by step and proves the chain. In short: a border of the first i + 1 letters is a border of the first i letters plus one letter. So I try the borders of the first i letters from long to short, until one is followed by the new letter.

#### Algorithm

1. Compute `pi[1]` to `pi[n]`.
2. Start with `k = pi[n]`. While k > 0: append n − k, then set `k = pi[k]`.
3. Append n.

#### Why it is correct

**p is a period exactly if the first n − p letters equal the last n − p letters** (for 1 ≤ p < n). I count from index 0.

*From the period to the border.* Let p be a period, so `s[i] = s[i % p]` for every i. Take any i ≥ p. The indices i and i − p have the same remainder modulo p. So `s[i] = s[i % p] = s[i - p]`. For i from p to n − 1, the left sides are the last n − p letters, and the right sides are the first n − p letters. They are equal, one by one.

*From the border to the period.* Let the two pieces be equal, so `s[i] = s[i - p]` for every i from p to n − 1. Take any index i and go back in steps of p: `s[i] = s[i - p] = s[i - 2p] = …`. The steps end at an index below p, and that is i % p. So `s[i] = s[i % p]` for every i. That is the definition of a period.

The second part uses only indices up to n − 1. It doesn't matter whether the last copy is complete, since each letter finds its own way back into the first copy.

**All periods are printed, in the right order.** The chain `pi[n]`, `pi[pi[n]]`, … contains all borders from long to short. If k gets smaller, n − k gets larger. The length n belongs to the empty border and is added at the end.

**The 30-second version to say to the interviewer:**

> "If the string repeats every p letters, each letter equals the one p places before. So the string without its first p letters equals the string without its last p letters. That's a border of length n − p. In the other direction, if that border exists, I can go back from any letter in steps of p, always to an equal letter, until I'm in the first p letters. So periods and borders are the same thing. The prefix function lists all borders from long to short, and n minus that gives the periods from short to long."

#### Dry run

**The table for Example 2:**

| i + 1 | New letter | k before | Tried | `pi[i + 1]` |
|---|---|---|---|---|
| 2 | b | 0 | b against a: no | 0 |
| 3 | a | 0 | a against a: yes | 1 |
| 4 | a | 1 | a against b: no, k falls to 0; a against a: yes | 1 |
| 5 | b | 1 | b against b: yes | 2 |
| 6 | a | 2 | a against a: yes | 3 |
| 7 | b | 3 | b against a: no, k falls to 1; b against b: yes | 2 |
| 8 | a | 2 | a against a: yes | 3 |
| 9 | a | 3 | a against a: yes | 4 |
| 10 | b | 4 | b against b: yes | 5 |

**The chain:**

| k | Printed | Next k |
|---|---|---|
| `pi[10]` = 5 | 10 − 5 = 5 | `pi[5]` = 2 |
| 2 | 10 − 2 = 8 | `pi[2]` = 0 |
| 0 | 10 | stop |

#### Java code

```java title="Approach 3: periods from the prefix function (recommended)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;

public class Main {
    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        char[] s = in.readLine().toCharArray();
        int n = s.length;
        int[] pi = prefixFunction(s);
        StringBuilder out = new StringBuilder();
        for (int k = pi[n]; k > 0; k = pi[k]) out.append(n - k).append(' ');    // long border = short period
        out.append(n);                                      // the whole string: the empty border
        System.out.println(out);
    }

    /** pi[i] = length of the longest border of the first i letters of s. */
    static int[] prefixFunction(char[] s) {
        int[] pi = new int[s.length + 1];
        int k = 0;                                          // the border that is being extended
        for (int i = 1; i < s.length; i++) {
            while (k > 0 && s[i] != s[k]) k = pi[k];        // the next shorter border
            if (s[i] == s[k]) k++;
            pi[i + 1] = k;
        }
        return pi;
    }
}
```

#### Time complexity

**O(n)** in the worst case. In the table, k grows by at most 1 per letter, and every fallback makes it smaller. So there are fewer than n fallbacks in total. The chain has at most n − 1 steps.

For a million letters, my laptop needed less than 0.1 seconds, including the start of the JVM (JDK 17, three runs per input).

#### Space complexity

**O(n)**: the table has n + 1 numbers, about 4 MB. No list is needed, because the periods come out in the right order.

#### The bridge to the next approach

> "That's my answer. If I didn't remember the chain, I could still use the picture with the moved string. For each p, I need one number: how far does the string from index p on agree with its beginning? If it agrees up to the end, p is a period."

### Alternative: The Z-function

#### What I say out loud

> "`z[p]` is the number of letters from index p on that agree with the beginning. The overlap for p has n − p letters. So p is a period exactly if p + `z[p]` = n."

#### Intuition

`z[p]` is the answer to "how far do the two copies agree if I move the string by p places?". For Example 2:

```text
p              1  2  3  4  5  6  7  8  9
z[p]           0  1  3  0  5  0  1  2  0
p + z[p]       1  3  6  4 10  6  8 10  9
                          ^^       ^^        10 = n: periods 5 and 8
```

Notice p = 3: the copies agree for three letters, up to place 6. Then they differ, long before the end.

All values can be computed in linear time. The method keeps the piece that agrees with the beginning and reaches farthest to the right, and copies known values inside of it. [[cses-string-functions|String Functions]] derives it.

#### Algorithm

1. Compute `z[i]` for all i ≥ 1. If i lies inside the farthest piece s[l..r−1], start with `min(r - i, z[i - l])`, otherwise with 0. Compare further letters. If the new piece reaches beyond r, keep it.
2. For p from 1 to n − 1: print p if p + `z[p]` = n.
3. Print n.

#### Why it is correct

p + `z[p]` = n means that all letters from index p to the end agree with the first n − p letters. By the proof in Approach 3, this is the same as "p is a period". The loop tests every p, so none is missed.

The z values are exact: the start value is a copy of known information, cut off at r, and after that real letters are compared.

#### Dry run

Example 2. The piece [l, r) is given before the step.

| p | Letter | Piece | Start value | `z[p]` | p + `z[p]` | Period? |
|---|---|---|---|---|---|---|
| 1 | b | – | 0 | 0 | 1 | no |
| 2 | a | – | 0 | 1 | 3 | no |
| 3 | a | – | 0 | 3 | 6 | no |
| 4 | b | [3, 6) | min(2, 0) = 0 | 0 | 4 | no |
| 5 | a | [3, 6) | min(1, 1) = 1 | 5 | 10 | **yes** |
| 6 | b | [5, 10) | min(4, 0) = 0 | 0 | 6 | no |
| 7 | a | [5, 10) | min(3, 1) = 1 | 1 | 8 | no |
| 8 | a | [5, 10) | min(2, 3) = 2 | 2 | 10 | **yes** |
| 9 | b | [5, 10) | min(1, 0) = 0 | 0 | 9 | no |

At p = 8 the copied value would be 3, but only 2 letters are left in the piece. The minimum cuts it.

#### Java code

```java title="Alternative: the Z-function"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;

public class Main {
    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        char[] s = in.readLine().toCharArray();
        int n = s.length;
        int[] z = zFunction(s);
        StringBuilder out = new StringBuilder();
        for (int p = 1; p < n; p++) if (p + z[p] == n) out.append(p).append(' ');
        out.append(n);                                      // the whole string is always a period
        System.out.println(out);
    }

    /** z[i] = how many letters from place i on agree with the beginning of s. Places count from 0. */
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

**O(n)** in the worst case. Each successful comparison moves r to the right, so there are fewer than n of them. For a million equal letters I counted 999,999. Each index has at most one failed comparison.

#### Space complexity

**O(n)** for the table, about 4 MB.

## 5. Comparison table

n = length of the string.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Copies below the string | O(n) for random letters | O(n²) | O(1) |
| 2. Whole copies by hash | O(n) for random letters | O(n log n), wrong with a tiny probability | O(n) |
| 3. Borders, prefix function | O(n) | O(n) | O(n) |
| Alternative: Z-function | O(n) | O(n) | O(n) |

The string and the output are not counted.

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Copies below the string | The definition as a program | About 5 · 10^11 steps for equal letters | Short strings; as a reference for tests |
| 2. Whole copies by hash | Needs no new insight into periods | Not certain; most code; most memory | If the link to borders doesn't come to mind |
| 3. Borders, prefix function | Certain, linear, right order for free | Needs the proof that periods are borders | The answer in an interview |
| Alternative: Z-function | The test per p is one line and matches the picture | The table is a little harder to build | If you know z better than the prefix function |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 3. Its center is one sentence: "p is a period if the string, moved by p, agrees with itself." Draw this for one p that works and one that fails. Then name the border.

**Is it optimal?** In the worst case, a correct program must look at essentially every letter, so Ω(n) is a lower bound. Approach 3 reaches it.

**When another one is better in practice:** the Z-function is equally good. If a program already has hashes of all beginnings, one hash comparison per p is enough: compare the first n − p letters with the last n − p letters. This turns Approach 2 into a linear one.

**Where to stop:** after Approach 3. There is nothing left to gain but memory.

## 7. Interview script: code it and test it

### What I say while coding

> "The prefix function is the standard loop. `pi[i]` belongs to the first i letters, so the array has n + 1 places."

> "Now the chain. I print n − k, not k. k is the border, n − k is the period."

> "The loop stops at k = 0. The empty border would give n. I append it after the loop, so n is always there, even if the string has no border."

> "I don't need to reverse anything. The longest border gives the shortest period."

> "I never use a division or a remainder. So whether p divides n plays no role."

### Testing out loud

**A normal case, Example 1:** the table of `abcabca` is 0, 0, 0, 1, 2, 3, 4. The chain is 4, 1, 0. It prints 7 − 4, 7 − 1 and 7: `3 6 7`. Correct.

**One letter, `a`:** `pi[1]` is 0. Only n is printed: `1`. Correct.

**All letters different, `abc`:** the table is 0, 0, 0. It prints `3`. Correct.

**All letters equal, `aaaa`:** the table is 0, 1, 2, 3, the chain is 3, 2, 1. It prints `1 2 3 4`. Correct.

**A different last letter, `aaab`:** at the `b`, k falls from 2 to 1 to 0. `pi[4]` is 0. It prints `4`. Correct.

**Complete copies only, `abab`:** `pi[4]` is 2, `pi[2]` is 0. It prints `2 4`. Correct.

**A last copy with one letter, `abcda`:** `pi[5]` is 1. It prints 5 − 1 and 5: `4 5`. The copies are `abcd|a`. Correct.

**Official tests:** the site stores 7 small CSES tests for this problem, with at most 18 letters. All programs on this page pass them. As that is little, I also compared all programs with a reference that writes out the repeated beginning. This was done for every string over `a` and `b` with up to 11 letters, and over `a`, `b` and `c` with up to 8. With a million letters I tested equal letters, `abab…`, `aaa…ab`, a `b` in the middle, a Fibonacci string, random letters, and a random block of 300,000 letters repeated with a cut last copy. Approach 1 got only the inputs that need at most 100 million comparisons.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 4 min | Cut last copy, the whole string, divisors |
| Direct solution | 4 min | The index modulo p; the bad inputs |
| Whole copies | 5 min | n/1 + n/2 + n/3 + …, hashes |
| Move the string over itself | 9 min | Picture, proof in both directions |
| Code | 6 min | Prefix function, chain |
| Test | 5 min | Example, one letter, `abcda` |
| Challenges and follow-ups | 9 min | Multiples, divisors, linear time |
| Reserve | 3 min | |

**Where the time should go:** into the proof. The code is the prefix function and one loop.

**If you get stuck:**

1. Write the string on two lines, the second one moved by p. Say what must be true where they overlap.
2. If the word "border" doesn't come to mind, compare the two overlapping pieces with hashes. That is one comparison per p, and it's linear.
3. If you are not sure about n − k, test it with `abab`: the border has 2 letters, the period has 2. That doesn't tell them apart. Better take `abcabca`: border 4, period 3.

## 9. Interviewer challenges

### About the idea

#### The last copy may be cut. Where does your proof use that?

**What they are testing:** whether the proof covers the unusual part of the definition.

**How to reason:** go through the proof with a letter in the last copy.

**What I say:** "In the direction from the border to the period, I take any letter and go back in steps of p. Each step leads to an equal letter. I stop in the first copy, at the right place. A letter of a cut copy goes back in the same way. I never ask whether the copy is complete. And letters that don't exist need no check."

**Nuance:** if only complete copies were allowed, n would have to be divisible by p. Then the condition is "border of length n − p, and p divides n".

#### Isn't every period a multiple of the smallest one?

**What they are testing:** whether you check a tempting shortcut.

**How to reason:** look for a counterexample with a cut last copy.

**What I say:** "No. `abaababaab` has the periods 5, 8 and 10. The other direction is true: if p is a period, then 2p, 3p and so on are periods too, as long as they are at most n. But there can be more between them. The chain finds them all."

**Nuance:** there is a theorem by Fine and Wilf: if p and q are periods and p + q − gcd(p, q) ≤ n, then gcd(p, q) is a period too. So periods that are not multiples of the smallest one, p, must be longer than n − p.

#### Your second approach has a loop inside a loop. Why is it not quadratic?

**What they are testing:** the harmonic sum.

**How to reason:** add up the number of steps of the inner loop for all p.

**What I say:** "For p, the inner loop makes at most n / p steps, because it jumps by p letters. For p = 1 that's n, but for all p above n / 2 it's one step. The sum n/1 + n/2 + … + n/n is about n times the natural logarithm of n. For a million letters I counted about 14 million steps."

**Nuance:** this needs the comparison of a block in constant time. If each block is compared letter by letter, p costs n steps again.

## 10. Follow-up questions the interviewer might ask

**"Only complete copies count. What is the shortest piece?"**
Take the smallest period p = n − `pi[n]`. If p divides n, the answer is p. If not, it is n. (Suppose a smaller piece q < n did the job. Then q ≤ n / 2, and p ≤ q, so the theorem of Fine and Wilf makes gcd(p, q) a period. As p is the smallest, p divides q, and so it divides n.) O(n) time and space.

**"Give the smallest period of every beginning of the string."**
For the first i letters it is i − `pi[i]`. The table is already there. O(n) time and space.

**"How many letters must I add at the end, so that the string becomes a piece written at least twice?"**
The piece must be a period p of the string. With c copies, c the larger one of 2 and n / p rounded up, I add c · p − n letters. Take the minimum over all periods. O(n) time and space.

**"Is p a period of the piece from place a to place b? There are many such questions."**
Prepare the hashes of all beginnings. Then compare the pieces a to b − p and a + p to b. O(n) to prepare, O(1) per question with a tiny error probability, O(n) space.

**"Single letters change between the questions."**
Keep the hashes in a Fenwick tree or a segment tree. O(log n) per change and per question, O(n) space. [[cses-palindrome-queries|Palindrome Queries]] uses this idea.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Testing only divisors of n.** Example 1 then gives `7` instead of `3 6 7` (verified). The last copy may be cut.
- **Printing the multiples of the smallest period.** Example 1 gives `3 6`, without the 7. Example 2 gives `5 10`, without the 8 (verified).
- **Ignoring the cut copy.** If only the complete blocks are compared, Example 1 gives `3 4 5 6 7` (verified). For p = 4, the rest `bca` was never looked at.
- **Mixing up borders and periods.** With `k` instead of `n - k`, Example 1 gives `4 1 7` (verified).

### Implementation mistakes

> [!MISTAKE] Forgetting the whole string
> The chain contains only real borders. Without the last `append(n)`, Example 1 prints `3 6`, and `abc` prints nothing at all (verified). Every string has at least one period: itself.

- **Using the full length for the last block.** With `length = p` in Approach 2, the last block reads beyond the string. Example 1 ends with an `ArrayIndexOutOfBoundsException` (verified).
- **Comparing the last block with the whole beginning.** If the block is compared with `hash[p]` instead of `hash[length]`, Example 1 gives only `7` (verified).
- **`if` instead of `while` in the table.** `aaab` gives `3 4` instead of `4` (verified).
- **Testing `z[p] >= p`.** This asks whether the second copy is complete and right, and says nothing about the rest. Example 1 gives `3 7`, without the 6 (verified).

## 12. Pattern recognition

**The pattern:** translate a statement about repetition into a statement about one string that is laid over itself.

**Signals in the problem statement:**

- The words "repeat", "period", "generate the string from a piece".
- A cut last copy is allowed.
- All lengths are wanted, for a string of a million letters.

**Related problems in this list:**

- [[cses-finding-borders|Finding Borders]]: the same chain; each number here is n minus a number there.
- [[cses-string-matching|String Matching]]: introduces the prefix function and the hash.
- [[cses-string-functions|String Functions]]: both tables, side by side.
- [[nc-greatest-common-divisor-of-strings|Greatest Common Divisor of Strings]]: complete copies only, for two strings.
- [[cses-minimal-rotation|Minimal Rotation]]: another question in which a string is compared with a moved copy of itself.

**Takeaway:** "the string repeats every p letters" and "the string has a border of length n − p" are the same statement.

## 13. 60-second revision card

**Key insight:** p is a period exactly if the first n − p letters equal the last n − p letters. So periods are n minus the border lengths.

**Invariant:** in the chain, k is a border of the whole string, and all periods below n − k are already printed.

**Complexity:** O(n) time, O(n) space.

**Code skeleton:**

```java title="Finding Periods with the prefix function"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;

public class Main {
    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        char[] s = in.readLine().toCharArray();
        int n = s.length;
        int[] pi = new int[n + 1];
        for (int i = 1, k = 0; i < n; i++) {
            while (k > 0 && s[i] != s[k]) k = pi[k];
            if (s[i] == s[k]) k++;
            pi[i + 1] = k;
        }
        StringBuilder out = new StringBuilder();
        for (int k = pi[n]; k > 0; k = pi[k]) out.append(n - k).append(' ');
        System.out.println(out.append(n));
    }
}
```

**Main traps:**

- p doesn't have to divide n.
- Not all periods are multiples of the smallest one.
- Print n − k, not k.
- Always print n at the end.

**What to say in one breath:** "I move the string by p places over itself. If the overlap agrees, p is a period, and the overlap is a border of length n − p. In the other direction, I can go back from each letter in steps of p to the first copy. So I compute the prefix function, follow the chain of borders from long to short, and print n minus each length, and n at the end. That's linear."
