---
problemId: cses-finding-borders
title: Finding Borders
source: cses
sourceUrl: https://cses.fi/problemset/task/1732
difficulty: medium
patterns: [strings, prefix-function, rolling-hash, z-function]
relatedLessons: [a1-strings-stringbuilder, a2-array-string-traversal, a2-hashing, a1-time-complexity, a14-deriving-optimization]
companies: []
timeToSolve: 30
---

## 1. Problem restatement

A border of a string is a piece that stands at its beginning and also at its end. The whole string itself doesn't count. You get one string of n letters. Print the lengths of all its borders, from the smallest to the largest.

**Example 1** (the CSES example)

- Input: `abcababcab`
- Output: `2 5`
- Why: the string begins with `ab` and ends with `ab`. It also begins with `abcab` and ends with `abcab`. No other length works.

**Example 2** (an extra example)

- Input: `aaaaa`
- Output: `1 2 3 4`
- Why: the first four letters are `aaaa`, and so are the last four. They share three letters, and that is allowed. The length 5 is the whole string, so it doesn't count.

**What the problem statement guarantees**

- 1 ≤ n ≤ 10^6.
- The string consists of the letters a–z.
- Time limit: 1 second (memory limit 512 MB).

The statement doesn't say what to print if there is no border. The official data has an empty line in this case.

## 2. Practice first: try it before reading on

If you have not solved this yet, stop here and try. The definition is easy to turn into a program. The hard question is how to avoid comparing the same letters for every length.

**How to practise**

1. Set a timer for 30 minutes and talk out loud.
2. Write the direct solution, and find a string that makes it slow.
3. Find all borders of `abaababaab` by hand. Then find all borders of its longest border. What do you notice?
4. Try to prove what you noticed.
5. Test with both examples, with one letter, and with a string without a border.

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> Suppose you know the longest border. Every shorter border stands at the beginning of the string, so it also stands at the beginning of the longest one. What about the end?

> [!HINT] Hint 2: the kind of tool you need
> Borders are nested: the shorter ones are borders of the longest one. So it is enough to know the *longest* border of each beginning of the string. The table with these lengths is called the prefix function, and it can be built in linear time.

> [!HINT] Hint 3: almost the whole plan
> Let `pi[i]` be the length of the longest border of the first i letters. To get `pi[i + 1]`, start with k = `pi[i]`. While the new letter differs from the letter after the first k, replace k by `pi[k]`. If they are equal, the border has k + 1 letters. When the table is complete, start at k = `pi[n]` and go on with `pi[k]` until you reach 0. These are all borders, from long to short. Print them in reverse order.

**Check yourself before revealing the walkthrough**

- [ ] `abcababcab` gives `2 5`
- [ ] `aaaaa` gives `1 2 3 4`, not `1 2`
- [ ] `abc` gives an empty line
- [ ] A million equal letters finish within a second
- [ ] I can say why no border is missing

## 3. Interview script: understand the problem (≈3 min)

**Me:** I print all lengths L for which the first L letters are equal to the last L letters. May the two pieces overlap? In `aaaaa`, the first four and the last four share three letters.

**Interviewer:** Read the definition again. Does it forbid that?

**Me:** It says "a prefix that is also a suffix, but not the whole string". A **prefix** is a beginning, a **suffix** is an ending. Nothing about overlapping. So the lengths go from 1 to n − 1, not only to n / 2.

**Interviewer:** Correct. And if there is no border?

**Me:** The statement doesn't say it. I'd print an empty line. The empty string would be a border of everything, but the example doesn't list 0, so I don't print it.

**Interviewer:** Fine.

**Me:** Then the example by hand. Which lengths can work at all? The last L letters must begin with the first letter, `a`. In `abcababcab` there is an `a` at the places 1, 4, 6 and 9. So the ending can begin at 4, 6 or 9, which gives the lengths 7, 5 and 2.

```text
place       1 2 3 4 5 6 7 8 9 10
string      a b c a b a b c a b
length 2                    a b      agrees with the beginning
length 5              a b c a b      agrees
length 7          a b a              third letter: a, but the string has c
```

**Me:** So 2 and 5. And I see something: `ab` is also a border of `abcab`. I'll come back to that.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| n ≤ 10^6 | Comparing up to L letters for each length L can cost n² / 2 = 5 · 10^11 steps. I need about n steps. |
| Letters a–z | A `char` array is enough. |
| Increasing order | If my method finds the long borders first, I must turn the order around. |
| Time limit 1 s | There can be 999,999 numbers in the output. They go into one `StringBuilder`. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| Beginning and ending may overlap | All lengths from 1 to n − 1 are candidates. |
| The whole string is not a border | The length n is left out. |
| No border: print an empty line | No special text is needed. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| The empty string is not reported | The example shows 2 and 5, without 0. |
| A space after the last number is allowed | The official outputs have one too. |

### Edge cases I will keep in mind

- One letter: no border is possible.
- Two equal letters: the smallest string with a border.
- No border at all: `abc`.
- Overlapping borders: `aaaaa`.
- Only the first and the last letter agree: `abcda`.
- Borders inside borders: `aabaa`.

## 4. Think out loud: from first idea to best solution

> "Each length is a yes-or-no question. There are n of them. If one answer costs a constant number of steps, I'm done. A hash can do that. But the borders also have a structure: they lie inside each other. If I use it, I don't have to ask about every length."

### Approach 1: Compare both ends for every length (too slow)

#### What I say out loud

> "For each length from 1 to n − 1, I compare the first letters with the last letters, one by one. At the first difference I stop."

#### Intuition

This is the definition as a program. The lengths come out in the right order without any extra work.

#### Algorithm

1. For each `length` from 1 to n − 1, the ending begins at `n - length`.
2. Compare the letters i and `n - length + i` for i from 0 to `length - 1`.
3. If all are equal, print the length.

#### Why it is correct

Every possible length is tested, and the test is the definition itself.

#### Dry run

Example 1, `abcababcab`.

| Length | Letters that agree | What stops it | Border? |
|---|---|---|---|
| 1 | 0 | a against b | no |
| 2 | 2 | nothing | **yes** |
| 3 | 0 | a against c | no |
| 4 | 0 | a against b | no |
| 5 | 5 | nothing | **yes** |
| 6 | 0 | a against b | no |
| 7 | 2 | c against a | no |
| 8 | 0 | a against c | no |
| 9 | 0 | a against b | no |

These are 16 comparisons.

#### Java code

```java title="Approach 1: compare both ends for every length (only for small inputs)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;

public class Main {
    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        char[] s = in.readLine().toCharArray();
        StringBuilder out = new StringBuilder();
        for (int length = 1; length < s.length; length++) {
            if (sameEnds(s, length)) out.append(length).append(' ');
        }
        System.out.println(out);
    }

    /** Are the first and the last length letters equal? */
    static boolean sameEnds(char[] s, int length) {
        int shift = s.length - length;
        for (int i = 0; i < length; i++) if (s[i] != s[shift + i]) return false;
        return true;
    }
}
```

#### Time complexity

**O(n²)** in the worst case. For equal letters, every comparison succeeds, and there are 1 + 2 + … + (n − 1) = n(n − 1) / 2 of them. For n = 20,000 I counted 199,990,000. For n = 10^6 it would be about 5 · 10^11, which is more than an hour at a rough 10^8 steps per second.

For a million random letters I counted only 1,040,177 comparisons, because nearly all lengths fail at the first letter.

#### Space complexity

**O(1)** besides the string and the output.

#### The bridge to the next approach

> "From one length to the next, both pieces change by one letter: the beginning gets a new last letter, the ending gets a new first letter. But I compare everything again. If each piece had a number that I can update in one step, I'd only compare two numbers per length."

### Approach 2: One number for each end (rolling hash)

#### What I say out loud

> "I compute a hash of the first L letters and a hash of the last L letters. When L grows by one, I add one letter to each. The only care needed: one letter is added on the right side, and the other one on the left side."

#### Intuition

Read the letters as digits: a = 1, b = 2, c = 3. In the base 100, `abcab` is the number 01 02 03 01 02.

```text
              beginning                    ending
length 4      01 02 03 01                  02 03 01 02
length 5      01 02 03 01 | 02          01 | 02 03 01 02
                            ^ new          ^ new
              old number * 100 + 2         1 * 100^4 + old number
```

Notice where the new digit goes. At the beginning, all old digits move one place up. At the end, the old digits stay, and the new one gets the highest weight.

The real numbers would have millions of digits, so I keep remainders modulo the prime 2^61 − 1. Then two different pieces may get the same number (a **collision**). A random base makes this very unlikely. [[cses-string-matching|String Matching]] explains the method and the multiplication `times` in detail.

#### Algorithm

1. Choose a random base. Start with `front = 0`, `back = 0`, `power = 1`.
2. For each length from 1 to n − 1: `front = front * base + new letter`, and `back = new letter * power + back`. Then multiply `power` by the base.
3. If `front == back`, print the length.

#### Why it is correct

`front` and `back` are computed with the same formula for the first and the last L letters: the last letter has the weight 1, the one before it has the weight base, and so on. So equal pieces give equal numbers, and no border is missed.

If the pieces differ, the difference of the numbers is a polynomial in the base of degree at most L − 1. It has at most L − 1 zeros modulo a prime. Over all lengths, that is fewer than n² / 2 = 5 · 10^11 bad bases. The program chooses between 2^60 ≈ 1.15 · 10^18 values. If they were all equally likely, a wrong output would have a probability below 4.4 · 10^-7. (`java.util.Random` can't really produce all of them, but nobody can prepare an input for an unknown base.)

#### Dry run

Example 1, run with the fixed base 100 to make the numbers readable.

| Length | `front` | `back` | Equal? |
|---|---|---|---|
| 1 | 1 | 2 | no |
| 2 | 102 | 102 | **yes** |
| 3 | 10203 | 30102 | no |
| 4 | 1020301 | 2030102 | no |
| 5 | 102030102 | 102030102 | **yes** |
| 6 | 10203010201 | 20102030102 | no |
| 7 | 1020301020102 | 1020102030102 | no |
| 8 | 102030102010203 | 301020102030102 | no |
| 9 | 10203010201020301 | 20301020102030102 | no |

#### Java code

```java title="Approach 2: one number for each end (rolling hash)"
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
        long front = 0, back = 0;                           // hashes of the first and the last length letters
        long power = 1;                                     // base^(length - 1)
        StringBuilder out = new StringBuilder();
        for (int length = 1; length < n; length++) {
            front = (times(front, base) + code(s[length - 1])) % P;     // a new last letter
            back = (times(power, code(s[n - length])) + back) % P;      // a new first letter
            power = times(power, base);
            if (front == back) out.append(length).append(' ');
        }
        System.out.println(out);
    }

    static int code(char c) {
        return c - 'a' + 1;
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

**O(n)** in every case: three multiplications per length. For a million letters, that took about 0.1 seconds on my laptop, including the start of the JVM.

#### Space complexity

**O(1)** besides the string and the output.

#### The bridge to the next approach

> "This is short and linear. What I don't like: the answer is only very probably right. And I ask about all million lengths, although a string may have only two borders.
>
> In the example I saw that `ab` is a border of `abcab`, which is itself a border. If that is always so, then all borders form a chain: the longest one, then the longest border of that one, and so on. Then I need only the longest border, but for every beginning of the string."

### Approach 3: The prefix function and its chain (recommended)

#### What I say out loud

> "For every i, I compute the longest border of the first i letters. That's the prefix function. For the whole string it gives me the longest border. The next one is the longest border of that border, and it's in the same table, because a border is a beginning of the string. So I follow the table until 0."

#### Intuition

**Borders lie inside borders.** Take the longest border of Example 1, `abcab`. It stands at both ends of the string:

```text
               a b c a b a b c a b
longest       [a b c a b]                 at the beginning
                        [a b c a b]       at the end
shorter       [a b]                       beginning of the string
                              [a b]       end of the string
                    [a b]                 the same two letters, seen
                                          in the first copy: its end
```

Look at the last line. The string ends with `ab`, so the second copy of `abcab` ends with `ab`. The first copy has the same letters, so it ends with `ab` too. It also begins with `ab`. So `ab` is a border of `abcab`.

This works in both directions, so I get the complete list by following a chain:

```mermaid title="The chain for abcababcab: each arrow goes to the longest border"
flowchart LR
    A["whole string: 10 letters"] -->|"pi[10] = 5"| B["abcab: 5 letters"]
    B -->|"pi[5] = 2"| C["ab: 2 letters"]
    C -->|"pi[2] = 0"| D["empty: stop"]
```

Notice that each arrow is one look into the same table. `abcab` is the beginning of the string with 5 letters, so its longest border is `pi[5]`.

**Computing the table.** Suppose I know `pi[i]`, and one letter is added. A border of i + 1 letters without its last letter is a border of i letters. So I look for a border of the first i letters that is followed by the new letter. I try them from long to short. That is the same chain again. In Example 1, for i + 1 = 6:

```text
first 5 letters     a b c a b     borders: ab, then the empty one
new letter          a
try ab              followed by c in the string, not a
try the empty one   followed by a: fits, so pi[6] = 1
```

#### Algorithm

1. `pi[1] = 0`. For i from 1 to n − 1 (the letter `s[i]`, counted from 0): start with k, the longest border of the first i letters. While k > 0 and `s[i]` differs from `s[k]`, set `k = pi[k]`. If they are equal now, add 1 to k. Store `pi[i + 1] = k`.
2. Start with `k = pi[n]`. While k > 0, note k and set `k = pi[k]`.
3. Print the noted lengths in reverse order.

#### Why it is correct

**The chain contains all borders and nothing else.** Let B be the longest border of the string, with b letters.

- *Every shorter border X is a border of B.* X is a beginning of the string and shorter than B, so it is a beginning of B. X is an ending of the string and shorter than B, so it is also an ending of B, since B is an ending of the string.
- *Every border X of B is a border of the string.* X is a beginning of B, and B is a beginning of the string. X is an ending of B, and B is an ending of the string.

So the borders of the string are B and the borders of B. The same holds for B, and so on. The length gets smaller each time, so the chain ends at 0. Each step takes the longest border, so nothing is skipped in between.

**The table is right.** Suppose `pi[1]` to `pi[i]` are right. Let L ≥ 1 be the length of any border of the first i + 1 letters. Without its last letter, it is a border of the first i letters, or empty. By the first part, all of these are in the chain that starts at `pi[i]`. The loop goes through the chain from long to short, and stops at the first one that is followed by the letter `s[i]`. That gives the longest border. If the loop ends at k = 0 and `s[0]` doesn't fit either, there is no border, and `pi[i + 1]` is 0.

**The 30-second version to say to the interviewer:**

> "Take the longest border. Every shorter border is at the start of the string, so at the start of the longest one. It's at the end of the string, so at the end of the longest one. So it's a border of the longest one. That means that I find all borders by asking again and again for the longest border. I compute this for every prefix with the prefix function, in linear time, and then I follow the table from n down to 0."

#### Dry run

**The table for Example 1:**

| i + 1 | New letter | k before | Tried | `pi[i + 1]` |
|---|---|---|---|---|
| 2 | b | 0 | b against a: no | 0 |
| 3 | c | 0 | c against a: no | 0 |
| 4 | a | 0 | a against a: yes | 1 |
| 5 | b | 1 | b against b: yes | 2 |
| 6 | a | 2 | a against c: no, k falls to 0; a against a: yes | 1 |
| 7 | b | 1 | b against b: yes | 2 |
| 8 | c | 2 | c against c: yes | 3 |
| 9 | a | 3 | a against a: yes | 4 |
| 10 | b | 4 | b against b: yes | 5 |

**The chain:** k = `pi[10]` = 5, noted. k = `pi[5]` = 2, noted. k = `pi[2]` = 0, stop. In reverse order: `2 5`.

#### Java code

```java title="Approach 3: the prefix function and its chain (recommended)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;

public class Main {
    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        char[] s = in.readLine().toCharArray();
        int[] pi = prefixFunction(s);

        int[] borders = new int[s.length];
        int size = 0;
        for (int k = pi[s.length]; k > 0; k = pi[k]) borders[size++] = k;       // from long to short
        StringBuilder out = new StringBuilder();
        for (int i = size - 1; i >= 0; i--) out.append(borders[i]).append(' ');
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

**O(n)** in the worst case.

- *Table:* k grows by at most 1 per letter, so by less than n in total. Each fallback `k = pi[k]` makes it smaller by at least 1. So there are fewer than n fallbacks in the whole run. This is an **amortized** argument: one letter may be expensive, but all together are not. For `aaaa…ab` with a million letters, I counted 999,998 fallbacks, all of them at the last letter.
- *Chain:* each step makes k smaller, so there are at most n − 1 steps.

On my laptop, a million letters took about 0.1 seconds or less, including the start of the JVM (JDK 17, three runs per input).

#### Space complexity

**O(n)**: the table and the list of borders have up to n + 1 numbers each, about 8 MB together. The output text is not counted. It can have almost 7 million characters.

#### The bridge to the next approach

> "This is certain and linear, and I'd stop here. If I wanted the lengths in increasing order without reversing, I could ask for each length directly: how far does the string from place n − L on agree with its beginning? Another classical table answers that."

### Alternative: The Z-function

#### What I say out loud

> "For each place I compute how many letters from there on agree with the beginning of the string. A border of length L begins at place n − L and must agree up to the very end. So the value there must be exactly L."

#### Intuition

Let `z[i]` be the number of letters from index i on that agree with the beginning. Example 1:

```text
index     0 1 2 3 4 5 6 7 8 9
letter    a b c a b a b c a b
z         0 0 0 2 0 5 0 0 2 0
to end   10 9 8 7 6 5 4 3 2 1       letters from here to the end
                    ^     ^         equal: borders of length 5 and 2
```

Notice index 3. There, `z` is 2, but 7 letters are left. The agreement stops before the end, so this is no border.

The table can be computed in linear time, as [[cses-string-functions|String Functions]] shows in detail. The idea: keep the piece s[l..r−1] that agrees with the beginning and reaches farthest to the right. For an index inside of it, the value at i − l is already known and can be copied, up to the end of the piece.

#### Algorithm

1. Compute `z[i]` for all i ≥ 1. If i < r, start with `min(r - i, z[i - l])`, otherwise with 0. Then compare further letters. If the piece from i reaches beyond r, it becomes the new piece.
2. For each length from 1 to n − 1: print it if `z[n - length] == length`.

#### Why it is correct

The start value is safe, because s[l..r−1] is a copy of the beginning, and the minimum cuts off everything behind r. The comparison loop then finds the exact value.

The last L letters are equal to the first L letters exactly if at least L letters agree from index n − L on. More than L are not possible there, since the string ends. So the test `z[n - L] == L` is the definition of a border.

#### Dry run

Example 1. The piece [l, r) is given before the step.

| i | Letter | Piece | Start value | `z[i]` | What happened |
|---|---|---|---|---|---|
| 1 | b | – | 0 | 0 | b against a |
| 2 | c | – | 0 | 0 | c against a |
| 3 | a | – | 0 | 2 | `ab` agrees, then a against c; the piece is [3, 5) |
| 4 | b | [3, 5) | min(1, 0) = 0 | 0 | copy of index 1 |
| 5 | a | – | 0 | 5 | agrees up to the end; the piece is [5, 10) |
| 6 | b | [5, 10) | min(4, 0) = 0 | 0 | copy |
| 7 | c | [5, 10) | min(3, 0) = 0 | 0 | copy |
| 8 | a | [5, 10) | min(2, 2) = 2 | 2 | copy of index 3, and the string ends |
| 9 | b | [5, 10) | min(1, 0) = 0 | 0 | copy |

Length 2: `z[8]` = 2, a border. Length 5: `z[5]` = 5, a border. Length 7: `z[3]` = 2, no border.

#### Java code

```java title="Alternative: the Z-function"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;

public class Main {
    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        char[] s = in.readLine().toCharArray();
        int[] z = zFunction(s);
        StringBuilder out = new StringBuilder();
        for (int length = 1; length < s.length; length++) {
            int start = s.length - length;                  // where the last length letters begin
            if (z[start] == length) out.append(length).append(' ');
        }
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

**O(n)** in the worst case. Each successful comparison moves r one place to the right, so there are fewer than n. Each index has at most one failed comparison.

#### Space complexity

**O(n)** for the table, about 4 MB.

## 5. Comparison table

n = length of the string.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Compare both ends | O(n) for random letters | O(n²) | O(1) |
| 2. Rolling hash | O(n) | O(n), wrong with a tiny probability | O(1) |
| 3. Prefix function and chain | O(n) | O(n) | O(n) |
| Alternative: Z-function | O(n) | O(n) | O(n) |

The string and the output are not counted.

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Compare both ends | The definition as a program | About 5 · 10^11 comparisons for equal letters | Short strings; as a reference for tests |
| 2. Rolling hash | Constant memory, increasing order | Not certain; needs a careful multiplication | If memory is very tight |
| 3. Prefix function and chain | Certain; after the table, only real borders are visited | Finds the long ones first | The answer in an interview |
| Alternative: Z-function | Increasing order, the test is the definition | The table is a little harder to build | If you know z better |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 3. The code is short, and the proof is the interesting part. Draw the string with its longest border at both ends and show where the shorter border sits.

**Is it optimal?** In the worst case, a correct program must look at essentially every letter, so Ω(n) is a lower bound. Approach 3 reaches it.

**When another one is better in practice:** for one short string, Approach 1 needs no explanation. If the string is so long that a table of n numbers is too much, the hash needs only a few numbers besides the string.

**Where to stop:** after Approach 3. The memory of a few megabytes is no problem here.

## 7. Interview script: code it and test it

### What I say while coding

> "`pi[i]` belongs to the first i letters, so the array has n + 1 places. `s[k]` is then the letter right after a border of length k."

> "The loop starts with i = 1. The first letter alone has the longest border 0, since the whole string doesn't count."

> "A `while`, not an `if`: the next shorter border may be followed by a wrong letter too."

> "For the output I start at `pi[n]`, not at n. So the whole string is left out."

> "The chain goes from long to short. I collect the lengths in an array and read it backwards."

> "If there's no border, the loop doesn't run, and `println` prints an empty line."

### Testing out loud

**A normal case, Example 1:** the table ends with `pi[10]` = 5. The chain is 5, 2, 0. It prints `2 5`. Correct.

**One letter, `a`:** `pi[1]` is 0. The table loop and the chain don't run. It prints an empty line. Correct.

**Two equal letters, `aa`:** `pi[2]` is 1, and `pi[1]` is 0. It prints `1`. Correct.

**No border, `abc`:** `pi[2]` and `pi[3]` are 0. It prints an empty line. Correct.

**Overlapping borders, `aaaaa`:** the table is 0, 1, 2, 3, 4. The chain is 4, 3, 2, 1. It prints `1 2 3 4`. Correct.

**First and last letter only, `abcda`:** `pi[5]` is 1. It prints `1`. Correct.

**Borders inside borders, `aabaa`:** at the third letter, k falls from 1 to 0. The table is 0, 1, 0, 1, 2. The chain is 2, 1. It prints `1 2`. Correct.

**Official tests:** the site stores 6 small CSES tests for this problem, with at most 10 letters. All programs on this page pass them. As that is little, I also compared all programs with the definition on every string over `a` and `b` with up to 11 letters, and over `a`, `b` and `c` with up to 8. With a million letters I tested equal letters, `abab…`, `aaa…ab`, a `b` in the middle of equal letters, a Fibonacci string, random letters, and a random half written twice. Approach 1 got only the inputs that need at most 100 million comparisons.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 3 min | Overlap, whole string, no border |
| Direct solution | 4 min | The bad input: equal letters |
| Hash idea | 4 min | One letter on each side |
| Borders inside borders | 10 min | Picture, both directions of the proof |
| Code | 7 min | Table, chain, reverse order |
| Test | 5 min | Example, one letter, equal letters |
| Challenges and follow-ups | 9 min | Completeness, linear time, periods |
| Reserve | 3 min | |

**Where the time should go:** into the picture of the nested borders. It gives you both the chain at the end and the fallback in the table.

**If you get stuck:**

1. Write down all borders of a string like `abaababaab` by hand. Then write down the borders of its longest border. The pattern shows itself.
2. If you can't build the table in linear time, give the hash solution. It is complete and fast.
3. If you mix up the indices, take `aabaa` and fill the table with your code, letter by letter.

## 9. Interviewer challenges

### About the idea

#### How do you know that the chain doesn't miss a border?

**What they are testing:** the central proof of this problem.

**How to reason:** take any border and compare it with the longest one.

**What I say:** "Take a border X that is shorter than the longest border B. X and B both start at the first letter, so B begins with X. X and B both finish at the last letter, so B ends with X. That makes X a border of B. So all other borders are borders of B, and the chain goes on with the longest one of those. None can lie between two steps, because each step takes the longest that is left."

**Nuance:** the other direction is needed too: a border of B is really a border of the whole string. Otherwise the chain could print too much.

#### The fallback goes to `pi[k]`. Why not to k − 1?

**What they are testing:** whether you know what the table means, or only the code.

**How to reason:** k − 1 is a length for which nothing has been checked.

**What I say:** "k says that the last k letters are equal to the first k. For k − 1 that needn't be true. Take `ab`, repeated: the last two letters fit, but the last one, `b`, isn't a beginning. The lengths that fit are exactly the borders of the first k letters. The longest of them is `pi[k]`."

**Nuance:** for equal letters, `pi[k]` is k − 1. A test with `aaaaa` alone would not find this mistake.

#### In the worst case, one letter causes a million fallbacks. Is that a problem?

**What they are testing:** the difference between the cost of one step and the cost of the whole run.

**How to reason:** each fallback uses up something that was earned before.

**What I say:** "In `aaa…ab`, the last letter falls back 999,998 times, one step at a time. But before that, k had to grow to 999,998, and this took as many letters. Every fallback needs a growth step before it. So in total there are fewer than 2n steps."

**Nuance:** if the letters arrive in real time, one slow letter may matter. Then a table with the next state for all 26 letters gives constant time per letter, for 26 times the memory.

## 10. Follow-up questions the interviewer might ask

**"Print the periods of the string instead."**
A border of length L belongs to the period n − L. So the same chain gives all periods. O(n) time and space. See [[cses-finding-periods|Finding Periods]].

**"I need only the longest border."**
That's `pi[n]`. O(n) time and space.

**"For each border, how often does it occur in the whole string?"**
Every beginning of the string has a chain. Set `count[pi[i]] += count[i]` for i from n down to 1, starting with 1 for each i. Then `count[L]` is the number of occurrences of the first L letters. O(n) time and space.

**"Letters are added at the end, one by one, and after each one I ask for the longest border."**
The table is built in this way already. A new letter costs amortized O(1), and O(n) space in total.

**"Which borders do two different strings A and B have, if I want beginnings of A that are endings of B?"**
Join A, a marker `#` and B, and follow the chain from the last place. The marker keeps the lengths at most as long as the shorter string. O(|A| + |B|) time and space.

**"I have many questions: is the piece from place a to place b a border-like copy of another piece?"**
Then the chain doesn't help. Store the hashes of all beginnings. After that, any two pieces can be compared in O(1), with a tiny error probability. O(n) time to prepare, O(n) space.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Thinking that the two pieces must not overlap.** Testing only lengths up to n / 2 gives `1 2` for `aaaaa` instead of `1 2 3 4` (verified).
- **Printing only the longest border.** Example 1 then gives `5` (verified).
- **Believing that every length below the longest border works.** Counting k down by 1 prints `1 2 3 4 5` for Example 1 (verified). For `aaaaa` this gives the right answer, by luck.
- **Counting the whole string.** It prints `2 5 10` for Example 1 (verified).

### Implementation mistakes

> [!MISTAKE] Starting the chain at the wrong place
> With `k = pi[n - 1]`, Example 1 prints `1 4` (verified). These are the borders of the first 9 letters. With a table indexed by length, the whole string is `pi[n]`.

- **Forgetting the order.** Printing the chain as it comes gives `5 2` (verified).
- **`if` instead of `while` in the table.** `aaab` gets the border 1 (verified), although `a` and `b` differ. After one fallback from 2 to 1, `b` still doesn't fit, but k stays 1.
- **Adding the new letter on the wrong side of the ending's hash.** With `back = back * base + letter`, the ending is read backwards. Example 1 prints an empty line (verified).
- **Raising `power` too early.** If `power` is multiplied before it is used, the two numbers have different weights. Example 1 prints an empty line (verified).
- **Testing `z > 0` in the alternative.** Example 1 gives `2 5 7` (verified). The agreement must reach the end of the string.

## 12. Pattern recognition

**The pattern:** find the longest solution, and show that all others lie inside it. Then one table of longest solutions gives all of them as a chain.

**Signals in the problem statement:**

- A beginning is compared with an ending of the same string.
- "All lengths" are wanted, not only the longest one.
- n is a million, so O(n) or O(n log n) is needed.

**Related problems in this list:**

- [[cses-string-matching|String Matching]]: the same table, used to search a pattern.
- [[cses-finding-periods|Finding Periods]]: the same chain, seen from the other side.
- [[cses-string-functions|String Functions]]: both tables, prefix function and Z-function.
- [[cses-required-substring|Required Substring]]: borders as fallbacks in a counting problem.
- [[nc-longest-palindromic-substring|Longest Palindromic Substring]]: another structure in which small solutions lie inside large ones.

**Takeaway:** borders of a border are borders. So you never need a list for each prefix, only the longest one.

## 13. 60-second revision card

**Key insight:** all shorter borders are borders of the longest border. Follow `pi[n]`, `pi[pi[n]]`, … down to 0.

**Invariant:** when the letter i + 1 is read, k is the length of the longest border of the first i letters, and `pi[1..i]` are final.

**Complexity:** O(n) time, O(n) space.

**Code skeleton:**

```java title="Finding Borders with the prefix function"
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
        int[] borders = new int[n];
        int size = 0;
        for (int k = pi[n]; k > 0; k = pi[k]) borders[size++] = k;
        StringBuilder out = new StringBuilder();
        while (size > 0) out.append(borders[--size]).append(' ');
        System.out.println(out);
    }
}
```

**Main traps:**

- Fall back to `pi[k]`, not to k − 1, and with `while`.
- Start at `pi[n]`, so that the whole string is left out.
- The chain goes from long to short; the output goes from short to long.
- Borders may overlap.

**What to say in one breath:** "A shorter border sits at both ends of the longest one, so it's a border of it. I compute the longest border of every prefix. A new letter extends the current border or falls back to the next shorter one. Then I follow the table from the whole string down to 0 and print the lengths in reverse. All of it is linear."
