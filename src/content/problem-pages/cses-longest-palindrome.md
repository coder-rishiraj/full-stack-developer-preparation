---
problemId: cses-longest-palindrome
title: Longest Palindrome
source: cses
sourceUrl: https://cses.fi/problemset/task/1111
difficulty: medium
patterns: [strings, palindrome, manacher, hashing]
relatedLessons: [a1-strings-stringbuilder, a2-array-string-traversal, a2-hashing, a3-binary-search, a1-time-complexity]
companies: []
timeToSolve: 40
---

## 1. Problem restatement

You get one line with a string of n small letters. A palindrome is a text that reads the same from left to right and from right to left. Find a longest piece of neighbouring letters that is a palindrome, and print it. If several pieces share the greatest length, you may print any of them.

**Example 1** (the CSES example)

- Input: `aybabtu`
- Output: `bab`
- Why: `bab` reads the same in both directions. No piece with four or more letters does.

**Example 2** (an extra example)

- Input: `aabaab`
- Output: `aabaa`
- Why: the first five letters form a palindrome. The whole string does not, because it starts with `a` and ends with `b`. The piece `baab` is a palindrome too, but it is shorter.

**What the problem statement guarantees**

- 1 ≤ n ≤ 10^6.
- Each character is one of a–z.
- Any longest palindrome is accepted.
- Time limit: 1 second (memory limit 512 MB).

## 2. Practice first: try it before reading on

If you have not solved this yet, stop here and try. Finding a palindrome is easy. Finding the longest one among a million letters, even when nearly every piece is a palindrome, is the real task.

**How to practise**

1. Set a timer for 40 minutes and talk out loud.
2. Write a direct solution. Estimate its steps for n = 1,000,000.
3. Find a solution that is fast for random letters. Then try it with a million times the same letter.
4. Write down which comparisons it repeats in that case.
5. Test with both examples, with one letter, and with an answer that has an even length.

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> Every palindrome has a middle: a letter, or the gap between two letters. How many middles are there? If you know the longest palindrome around one middle, what does it tell you about middles that lie inside it?

> [!HINT] Hint 2: the kind of tool you need
> The right half of a palindrome is the mirror image of its left half. So a middle in the right half has a partner in the left half, and you have already measured that partner. This is the idea of Manacher's algorithm.

> [!HINT] Hint 3: almost the whole plan
> Put a separator between all letters and at both ends, so that only one kind of middle is left. Go through the middles from left to right and store how far each palindrome reaches to both sides. Remember the palindrome whose right end is furthest to the right. For a new middle inside it, start with the smaller of two numbers: the value of the mirrored middle, and the distance to that right end. Then compare letters outwards. At the end, turn the best middle back into a start and a length in the original string.

**Check yourself before revealing the walkthrough**

- [ ] Example 1 gives `bab`, Example 2 gives `aabaa`
- [ ] `abb` gives `bb`, so even lengths work
- [ ] `abaaba` gives the whole string
- [ ] A million times `a` finishes within a second
- [ ] I can say why the total number of comparisons is limited

## 3. Interview script: understand the problem (≈3 min)

**Me:** The piece has to be contiguous? I may not skip letters?

**Interviewer:** Right, neighbouring letters only.

**Me:** And if two pieces have the same greatest length?

**Interviewer:** Print any one of them.

**Me:** One letter alone counts as a palindrome, so there is always an answer. Let me do `aabaab` by hand. I put a finger on each letter and on each gap, and I look outwards.

```text
index          0   1   2   3   4   5
               a   a   b   a   a   b

middle b (2)   [-------+-------]        a a b a a      length 5
gap 3 | 4              [-----|-----]      b a a b      length 4
gap 0 | 1      [-|-]                          a a      length 2
```

**Me:** The first one stops at the left border, the second one at the right border. The answer is `aabaa` with length 5. I also see that I need both kinds of middles. `baab` has no letter in its middle.

**Interviewer:** Good. The string can have a million letters.

**Me:** That changes the problem. With a thousand letters I'd walk outwards from each middle and be done. With a million times the letter `a`, each walk goes on until the border, so that would be about 5 · 10^11 steps. May the input look like that?

**Interviewer:** Assume the worst.

**Me:** Then I need about linear time. I'll start with the direct ideas and find out what they repeat.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| 1 ≤ n ≤ 10^6 | A quadratic number of steps is 10^12 in the worst case. I need O(n) or O(n log n). |
| Only the letters a–z | One byte per letter is enough. Any other value, such as 0, can serve as a separator. |
| Any longest palindrome is accepted | I may keep the first one that I find. |
| Time limit 1 s, memory 512 MB | Arrays with a few million numbers are fine. A table with n² entries is not. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| Neighbouring letters only | A piece is given by its start and its length. |
| Repetitive input is possible | The worst case counts, not the behaviour for random letters. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| The line may end with a line break or spaces | I cut them off with `trim()`, otherwise they would count as characters. |
| The string is not empty | The statement says n ≥ 1. |

### Edge cases I will keep in mind

- One letter: `a`.
- No two equal letters near each other: `abcde`. The answer has one letter.
- An even length, at the end of the string: `abb`.
- The whole string is the answer, with an even length: `abaaba`.
- Only one kind of letter: `aaaa`, and the same with a million letters.

## 4. Think out loud: from first idea to best solution

> "The definition gives me a check for one piece, but there are about n²/2 pieces. If I walk outwards from each middle, one walk covers all pieces with this middle. That's quadratic only if the walks are long. To make long walks cheap, I can compare whole pieces by fingerprints and search the length. And finally I can reuse the walks: inside a big palindrome, the right half repeats the left half."

### Approach 1: Check every piece (too slow)

#### What I say out loud

> "I try each start and each end. I only look at pieces that are longer than the best one so far, and I compare the letters from the outside to the inside."

#### Intuition

This is the definition, written as a program. The order of the questions saves some work: a piece that is too short to win is not checked at all.

#### Algorithm

1. Keep the start and the length of the best piece. Both are 0 at first.
2. For each start, go through the ends that give a longer piece than the best one.
3. Check the piece with two pointers. If it is a palindrome, store it.
4. Print the best piece.

#### Why it is correct

Only checked palindromes are stored. Every piece is either checked or not longer than a palindrome that is already known. So no longer palindrome can be missed.

#### Dry run

Example 2, `aabaab`.

| Start | End | Piece | Palindrome? | Best after |
|---|---|---|---|---|
| 0 | 0 | `a` | yes | `a` |
| 0 | 1 | `aa` | yes | `aa` |
| 0 | 2 | `aab` | no | `aa` |
| 0 | 3 | `aaba` | no | `aa` |
| 0 | 4 | `aabaa` | yes | `aabaa` |
| 0 | 5 | `aabaab` | no | `aabaa` |

For the later starts, no piece is longer than 5 letters, so nothing is checked any more.

#### Java code

```java title="Approach 1: check every piece (only for small inputs)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;

public class Main {
    public static void main(String[] args) throws IOException {
        String s = new BufferedReader(new InputStreamReader(System.in)).readLine().trim();
        int n = s.length();
        int bestStart = 0, bestLength = 0;
        for (int start = 0; start < n; start++) {
            for (int end = start + bestLength; end < n; end++) {    // only pieces longer than the best one
                if (isPalindrome(s, start, end)) {
                    bestStart = start;
                    bestLength = end - start + 1;
                }
            }
        }
        System.out.println(s.substring(bestStart, bestStart + bestLength));
    }

    /** Does s[left..right] read the same in both directions? */
    static boolean isPalindrome(String s, int left, int right) {
        while (left < right) {
            if (s.charAt(left++) != s.charAt(right--)) return false;
        }
        return true;
    }
}
```

A `BufferedReader` reads the whole line at once. That matters for a million letters.

#### Time complexity

**O(n³)** in the worst case, where n is the number of letters. There are n(n + 1)/2 pieces, and one check compares up to n/2 pairs.

The bad strings look symmetric from the outside and break in the middle: many times `a`, then `bc`, then many times `a`. I counted the compared pairs for them: 31,468,627 for n = 1000, and 250,874,752 for n = 2000. Twice the length costs eight times the work.

#### Space complexity

**O(n)** for the string itself, and O(1) besides it.

#### The bridge to the next approach

> "In a bad string, I compare the outer letters of many nested pieces, and each time I fail at the same pair in the middle. So I should begin in the middle. If the innermost pair fails, all pieces around it are done with one comparison."

### Approach 2: Walk outwards from each middle (too slow for repetitive strings)

#### What I say out loud

> "There are n letters and n − 1 gaps that can be a middle. From each one I go outwards as long as the two letters are equal. The last equal pair gives the longest palindrome around this middle."

#### Intuition

All palindromes with the same middle lie inside each other. If one of them is broken by a pair, then every larger one contains this pair too, and is broken as well. So the first unequal pair ends the search for this middle.

I number the middles from 0 to 2n − 2. An even number is a letter, an odd number is a gap:

```text
letters       a   a   b   a   a   b
middle        0 1 2 3 4 5 6 7 8 9 10

middle 4:   left = 4 / 2 = 2,   right = 2 + 0 = 2     (letter b)
middle 7:   left = 7 / 2 = 3,   right = 3 + 1 = 4     (gap)
```

Notice that both kinds need the same walk. Only the starting pair is different. The page [[nc-longest-palindromic-substring|Longest Palindromic Substring]] discusses this version in detail. There n is at most 1000, and it is the recommended answer.

#### Algorithm

1. For each middle, set `left = middle / 2` and `right = left + middle % 2`.
2. Count the steps: how many pairs, starting with (`left`, `right`) and going outwards, are inside the string and equal?
3. The length is `2 * steps - 1` for a letter and `2 * steps` for a gap.
4. Keep the best start and length.

#### Why it is correct

Each palindrome has exactly one middle. For this middle, the walk finds the longest palindrome, because the first unequal pair would be part of every longer one. The best over all middles is the longest of all.

#### Dry run

Example 2.

| Middle | Place | Steps | Length | Best after |
|---|---|---|---|---|
| 0 | letter 0 | 1 | 1 | `a` |
| 1 | gap 0/1 | 1 | 2 | `aa` |
| 2 | letter 1 | 1 | 1 | `aa` |
| 3 | gap 1/2 | 0 | 0 | `aa` |
| 4 | letter 2 | 3 | 5 | `aabaa` |
| 5 | gap 2/3 | 0 | 0 | `aabaa` |
| 6 | letter 3 | 1 | 1 | `aabaa` |
| 7 | gap 3/4 | 2 | 4 | `aabaa` |
| 8 | letter 4 | 1 | 1 | `aabaa` |
| 9 | gap 4/5 | 0 | 0 | `aabaa` |
| 10 | letter 5 | 1 | 1 | `aabaa` |

#### Java code

```java title="Approach 2: walk outwards from each middle (only for small inputs)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;

public class Main {
    public static void main(String[] args) throws IOException {
        byte[] s = new BufferedReader(new InputStreamReader(System.in)).readLine().trim().getBytes();
        int n = s.length;
        int bestStart = 0, bestLength = 0;
        for (int middle = 0; middle < 2 * n - 1; middle++) {
            int left = middle / 2;                          // even: a letter, odd: the gap behind it
            int right = left + middle % 2;
            int steps = walk(s, left, right);
            int length = 2 * steps - 1 + middle % 2;
            if (length > bestLength) {
                bestStart = left - steps + 1;
                bestLength = length;
            }
        }
        System.out.println(new String(s, bestStart, bestLength));
    }

    /** How many equal pairs are there, going outwards from left and right? */
    static int walk(byte[] s, int left, int right) {
        int steps = 0;
        while (left - steps >= 0 && right + steps < s.length && s[left - steps] == s[right + steps]) {
            steps++;
        }
        return steps;
    }
}
```

#### Time complexity

**O(n²)** in the worst case: 2n − 1 middles with up to n/2 steps.

- For 20,000 equal letters I counted 200,010,000 steps, which is n(n + 1)/2. For 10^6 equal letters that formula gives about 5 · 10^11. At a rough 10^8 simple steps per second, this takes more than an hour.
- For 10^6 random letters from a–z, there were only 3,080,181 comparisons in total. So this program is fast on random tests, and that can hide the problem.

#### Space complexity

**O(n)** for the letters, O(1) besides them.

#### The bridge to the next approach

> "The number of middles is fine. The walks are too long. For one middle I look for the largest number of steps that works. If k steps work, then all smaller numbers work too. That's the situation for a binary search. But then I must be able to check a long piece in one go, without reading all its letters."

### Approach 3: Compare fingerprints and search the length

#### What I say out loud

> "A piece is a palindrome if it is equal to its own reverse. I compute a number for each prefix of the string, and also for each prefix of the reversed string. From these I get a fingerprint for any piece, forwards and backwards, in constant time. Then I use a binary search per middle."

#### Intuition

**The fingerprint.** Read the letters as the digits of a large number in some base, and keep only the rest after dividing by a prime number. This is called a **polynomial hash**. With the values for all prefixes, the value of any piece can be computed from two of them, like in a prefix sum. [[cses-string-matching|String Matching]] builds this from the beginning.

Equal pieces always have equal fingerprints. Different pieces almost always have different ones. More about "almost" below.

**Reading backwards.** The reversed piece is a piece of the reversed string:

```text
index            0  1  2  3  4  5            n = 6
s                a  a  b  a  a  b
                [--------------]             from = 0, to = 5

reversed s       b  a  a  b  a  a
                   [--------------]          n - to = 1, n - from = 6
```

Notice that the two frames have the same length but different places. A letter with index i in s has the index n − 1 − i in the reversed string.

**The search.** For one middle, the answers for 1, 2, 3, … steps look like "yes, yes, yes, no, no". A [[a3-binary-search|binary search]] finds the last "yes".

#### Algorithm

1. Choose a random base. Compute its powers, and the fingerprints of all prefixes of s and of the reversed string.
2. For each middle, the number of steps lies between 0 and the distance to the nearer border.
3. Try the middle of this range, rounded up. Compare the fingerprint of the piece with the one of its reverse. If they are equal, continue with this number or more, otherwise with less.
4. Keep the best start and length, as in Approach 2.

#### Why it is correct

Suppose first that different pieces have different fingerprints. Then each check gives the right answer. If k steps give a palindrome, then k − 1 steps do as well, because the inside of a palindrome is a palindrome. So the binary search is allowed, and it finds the number of steps that the walk would find.

**How likely is a mistake?** Two different pieces with L letters have equal fingerprints only if the base is a zero of a certain polynomial of degree less than L. Modulo a prime, such a polynomial has fewer than L zeros. My base is one of 2^60 random values. So one comparison goes wrong with a probability of less than 10^6 / 2^60, about 10^−12. With 36 million comparisons, the total stays below about 1 in 30,000 for the worst input.

This calculation assumes a truly random base. `java.util.Random` only comes close to that.

#### Dry run

Example 2. The column "Tried" shows the number of steps, the piece, and the result of the comparison.

| Middle | Place | Range | Tried | Steps | Length | Best after |
|---|---|---|---|---|---|---|
| 0 | letter 0 | 0..1 | 1: `a` yes | 1 | 1 | `a` |
| 1 | gap 0/1 | 0..1 | 1: `aa` yes | 1 | 2 | `aa` |
| 2 | letter 1 | 0..2 | 1: `a` yes, 2: `aab` no | 1 | 1 | `aa` |
| 3 | gap 1/2 | 0..2 | 1: `ab` no | 0 | 0 | `aa` |
| 4 | letter 2 | 0..3 | 2: `aba` yes, 3: `aabaa` yes | 3 | 5 | `aabaa` |
| 5 | gap 2/3 | 0..3 | 2: `abaa` no, 1: `ba` no | 0 | 0 | `aabaa` |
| 6 | letter 3 | 0..3 | 2: `baa` no, 1: `a` yes | 1 | 1 | `aabaa` |
| 7 | gap 3/4 | 0..2 | 1: `aa` yes, 2: `baab` yes | 2 | 4 | `aabaa` |
| 8 | letter 4 | 0..2 | 1: `a` yes, 2: `aab` no | 1 | 1 | `aabaa` |
| 9 | gap 4/5 | 0..1 | 1: `ab` no | 0 | 0 | `aabaa` |
| 10 | letter 5 | 0..1 | 1: `b` yes | 1 | 1 | `aabaa` |

#### Java code

```java title="Approach 3: fingerprints and binary search"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.Random;

public class Main {
    static final long MOD = (1L << 61) - 1;                 // a prime number

    public static void main(String[] args) throws IOException {
        byte[] s = new BufferedReader(new InputStreamReader(System.in)).readLine().trim().getBytes();
        int n = s.length;
        long base = 1000 + (new Random().nextLong() >>> 4); // random, so that no input can be prepared against it
        long[] power = new long[n + 1];
        long[] forward = new long[n + 1];                   // forward[i]: fingerprint of the first i letters
        long[] backward = new long[n + 1];                  // the same for the reversed string
        power[0] = 1;
        for (int i = 0; i < n; i++) {
            power[i + 1] = multiply(power[i], base);
            forward[i + 1] = reduce(multiply(forward[i], base) + s[i]);
            backward[i + 1] = reduce(multiply(backward[i], base) + s[n - 1 - i]);
        }

        int bestStart = 0, bestLength = 0;
        for (int middle = 0; middle < 2 * n - 1; middle++) {
            int left = middle / 2, right = left + middle % 2;
            int low = 0, high = Math.min(left + 1, n - right);      // the number of steps is in low..high
            while (low < high) {
                int steps = (low + high + 1) / 2;
                int from = left - steps + 1, to = right + steps;    // the piece is from..to-1
                if (piece(forward, power, from, to) == piece(backward, power, n - to, n - from)) low = steps;
                else high = steps - 1;
            }
            int length = 2 * low - 1 + middle % 2;
            if (length > bestLength) {
                bestStart = left - low + 1;
                bestLength = length;
            }
        }
        System.out.println(new String(s, bestStart, bestLength));
    }

    /** The fingerprint of the letters from..to-1. */
    static long piece(long[] prefix, long[] power, int from, int to) {
        return reduce(prefix[to] + MOD - multiply(prefix[from], power[to - from]));
    }

    /** a * b modulo 2^61 - 1. The factors are cut into a high part and the 31 lowest bits, so nothing overflows. */
    static long multiply(long a, long b) {
        long aHigh = a >>> 31, aLow = a & ((1L << 31) - 1);
        long bHigh = b >>> 31, bLow = b & ((1L << 31) - 1);
        long middle = aLow * bHigh + aHigh * bLow;
        return reduce(2 * aHigh * bHigh + (middle >>> 30) + ((middle & ((1L << 30) - 1)) << 31) + aLow * bLow);
    }

    /** x modulo 2^61 - 1, for 0 <= x < 2^63. */
    static long reduce(long x) {
        x = (x >>> 61) + (x & MOD);                         // 2^61 leaves the rest 1
        return x >= MOD ? x - MOD : x;
    }
}
```

**Why this prime?** 2^61 − 1 is prime, and the rest is cheap to compute, because 2^61 leaves the rest 1. The product of two such numbers doesn't fit into a `long`. So `multiply` works with halves, like multiplying on paper.

#### Time complexity

**O(n log n)**: 2n − 1 middles, and up to about 19 checks for each. For 10^6 equal letters I counted 35,902,909 checks, and for random letters 34,397,302. So the kind of input hardly matters. On my laptop (JDK 17), the whole program took about 0.3 seconds. That is a measurement from one machine, not a promise.

#### Space complexity

**O(n)**: three `long` arrays with n + 1 entries, together 24 MB for n = 10^6.

#### The bridge to the next approach

> "This is fast enough, but it has two weak points. It can be wrong with a tiny probability, and every middle starts from nothing. When I come to a middle inside a large palindrome, I've already seen the same letters in mirror order on the left side. If I copy the result from there, I may not need fingerprints at all."

### Approach 4: Use the mirror (Manacher's algorithm, recommended)

#### What I say out loud

> "I go through the middles from left to right and store the radius of each. I remember the palindrome that reaches furthest to the right. If my new middle lies inside it, I take the radius of the mirrored middle, but at most up to the right end of the big palindrome. From there I compare letters. Each successful comparison moves the right end, so the total is linear."

#### Intuition

**One kind of middle.** I put a separator `#` between the letters and at both ends. In the new text `t`, every palindrome of s has one character in its middle, a letter or a `#`.

```text
s              a     a     b     a     a     b
t           #  a  #  a  #  b  #  a  #  a  #  b  #
index       0  1  2  3  4  5  6  7  8  9 10 11 12
radius      0  1  2  1  0  5  0  1  4  1  0  1  0
```

The **radius** is the number of steps that fit to both sides in `t`. Look at index 5, the letter `b`: five steps to both sides, from 0 to 10. This is `aabaa` in s, with 5 letters. And index 8, a `#`: four steps, from 4 to 12, which is `baab` with 4 letters. Notice that the radius in `t` is always the length in s.

**The mirror.** Suppose the palindrome around 5 is known. It covers 0 to 10. Now I come to index 7.

```text
index       0  1  2  3  4  5  6  7  8  9 10 11 12
t           #  a  #  a  #  b  #  a  #  a  #  b  #
            [--------------+--------------]
                     ^           ^
                  mirror 3     i = 7           room = 10 - 7 = 3
```

Index 7 is two places to the right of 5, so its mirror is two places to the left: 2 · 5 − 7 = 3. Inside the frame, everything around 7 is the reverse of everything around 3. The radius of 3 is 1, and this lies well inside the frame. So the radius of 7 is 1 as well.

**Three cases.** The `room` is the distance from i to the right end of the frame.

```mermaid title="What the mirror tells me, with real values from aabaab"
flowchart TD
    A{"Is i inside the known palindrome?"} -->|"no, i = 5"| B["start with 0 and compare"]
    A -->|yes| C{"radius of the mirror against the room"}
    C -->|"smaller, i = 7: 1 against 3"| D["the radius is 1, finished"]
    C -->|"larger, i = 11: 5 against 1"| E["the radius is 1, cut at the frame"]
    C -->|"equal, i = 8: 2 against 2"| F["start with 2 and compare: it grows to 4"]
```

Notice that only the boxes B and F can discover new letters. In the two other cases the first comparison fails, or the string ends there.

**Why it cannot grow in the case "larger".** Take index 11 with the frame 4 to 12 around middle 8. The frame ends because the string ends, so there is nothing to compare. If the frame had ended because of two unequal letters, let them be x in front of the frame and y behind it. The mirror's palindrome sticks out on the left. So it contains x, and x is equal to some letter z inside. The mirror image of z has the same letter. A longer palindrome around i would need y to be equal to it. Then x = y, but the frame ended because they are different.

#### Algorithm

1. Build `t` with 2n + 1 places. The letter i goes to place 2i + 1. The other places stay 0; this is the separator.
2. Keep `middle` and `right` of the palindrome that reaches furthest to the right. Both start at 0.
3. For each i: if i < `right`, start with `r = min(radius[2 * middle - i], right - i)`, otherwise with 0.
4. While the characters at `i - r - 1` and `i + r + 1` exist and are equal, increase r.
5. Store r. If `i + r > right`, then i becomes the new `middle`, and `right = i + r`.
6. Remember the index `best` with the largest radius. The answer starts at `(best - radius[best]) / 2` in s and has the length `radius[best]`.

#### Why it is correct

**Invariant:** before each round, all radii to the left of i are right, and `middle` ± (`right` − `middle`) is a palindrome in `t`.

- **The starting value is safe.** The first `min(…)` steps around i lie inside the frame. They are the mirror image of steps around the mirrored middle, and those are palindromes. So I never start too large.
- **The end value is exact.** The loop goes on until a pair fails or a border is reached. As in Approach 2, the first failure ends all longer palindromes.
- **The translation is right.** Letters sit at odd places of `t`, separators at even ones. For two places at the same distance from i, both are letters or both are separators. After each pair of equal letters, the next pair consists of two separators, and these are always equal. So a longest walk ends on a separator, and `i - r` is even. Between the places `i - r` and `i + r` there are r letters, and the first one is letter number `(i - r) / 2`.

**The 30-second version to say to the interviewer:**

> "With separators, each palindrome has one character in its middle, and its radius is its length. I go from left to right and keep the palindrome that ends furthest to the right. Inside it, the text around my new middle is the mirror image of the text around the mirrored middle. So I start with that radius, limited by the right end. Then I compare letters. Every match moves the right end by one, and each middle has at most one mismatch. So there are at most about 4n comparisons."

#### Dry run

Example 2. In `t`, `#` stands for the separator. "Mirror" gives the index and its radius.

| i | `t[i]` | Mirror and room | Start r | Radius | `middle`, `right` after | What happens |
|---|---|---|---|---|---|---|
| 0 | `#` | outside | 0 | 0 | 0, 0 | border |
| 1 | `a` | outside | 0 | 1 | 1, 2 | 1 more, then border |
| 2 | `#` | outside | 0 | 2 | 2, 4 | 2 more, then border |
| 3 | `a` | mirror 1 has 1, room 1 | 1 | 1 | 2, 4 | `a` ≠ `b` |
| 4 | `#` | outside | 0 | 0 | 2, 4 | `a` ≠ `b` |
| 5 | `b` | outside | 0 | 5 | 5, 10 | 5 more, then border |
| 6 | `#` | mirror 4 has 0, room 4 | 0 | 0 | 5, 10 | `b` ≠ `a` |
| 7 | `a` | mirror 3 has 1, room 3 | 1 | 1 | 5, 10 | `b` ≠ `a` |
| 8 | `#` | mirror 2 has 2, room 2 | 2 | 4 | 8, 12 | 2 more, then border |
| 9 | `a` | mirror 7 has 1, room 3 | 1 | 1 | 8, 12 | `a` ≠ `b` |
| 10 | `#` | mirror 6 has 0, room 2 | 0 | 0 | 8, 12 | `a` ≠ `b` |
| 11 | `b` | mirror 5 has 5, room 1 | 1 | 1 | 8, 12 | border |
| 12 | `#` | outside | 0 | 0 | 8, 12 | border |

The largest radius is 5 at i = 5. The start is (5 − 5) / 2 = 0. The answer is `aabaa`.

#### Java code

```java title="Approach 4: Manacher's algorithm (recommended)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;

public class Main {
    public static void main(String[] args) throws IOException {
        byte[] s = new BufferedReader(new InputStreamReader(System.in)).readLine().trim().getBytes();
        byte[] t = new byte[2 * s.length + 1];              // 0 is the separator: abc -> 0a0b0c0
        for (int i = 0; i < s.length; i++) t[2 * i + 1] = s[i];

        int[] radius = new int[t.length];                   // steps to both sides in t = length in s
        int middle = 0, right = 0;                          // the palindrome that reaches furthest to the right
        int best = 0;
        for (int i = 0; i < t.length; i++) {
            int r = 0;
            if (i < right) r = Math.min(radius[2 * middle - i], right - i);
            while (i - r - 1 >= 0 && i + r + 1 < t.length && t[i - r - 1] == t[i + r + 1]) {
                r++;
            }
            radius[i] = r;
            if (i + r > right) {
                middle = i;
                right = i + r;
            }
            if (r > radius[best]) best = i;
        }
        System.out.println(new String(s, (best - radius[best]) / 2, radius[best]));
    }
}
```

#### Time complexity

**O(n).** The loop inside the loop looks quadratic, so I count comparisons over the whole run.

- **Matches.** If the start value is smaller than the room, or cut at the room, no match can follow, as shown above. So a match always reads a character behind `right`. Afterwards `right` has moved there. It starts at 0, never goes back, and ends at 2n at the latest. So there are at most 2n matches.
- **Mismatches.** A mismatch ends the walk of this middle. So there are at most 2n + 1.

Together that is at most 4n + 1. This way of counting over all rounds is called **amortized analysis**. For n = 10^6 I counted 1,999,999 comparisons for equal letters, 3,078,576 for random letters from a–z, and 3,999,992 for random letters from `ab`. My laptop needed less than 0.1 seconds for the whole program.

#### Space complexity

**O(n)**: `t` with 2 MB and `radius` with 8 MB for n = 10^6.

#### The bridge to the next approach

> "This is linear and exact, so I'd stop here. But suppose I can't remember the mirror argument in the interview. Is there an easier way to linear time with the fingerprints from Approach 3? The binary search finds the exact length for every middle. I don't need that. I only need to know if a middle, or an end, can beat the record."

### Alternative: Fingerprints that only try to beat the record

#### What I say out loud

> "I read the letters from left to right and keep the length of the longest palindrome so far. When one letter is added, the record can grow by at most two. So for each new end, I check only two lengths: the record plus two, and the record plus one."

#### Intuition

Take a palindrome that ends at the new letter. Remove its first and its last letter. What is left is a palindrome that ended one place earlier, and it is two letters shorter. It was already known, so it is not longer than the record.

```text
             x [ inside, a palindrome ] x
                                      ^ ^
                 ends one place earlier   the new letter

length of the whole = length of the inside + 2  <=  record + 2
```

Notice that this uses only the inside. No mirror and no radii are needed.

#### Algorithm

1. Prepare the fingerprints as in Approach 3.
2. For each end, check the piece with `best + 2` letters, if it fits. If it is a palindrome, store it.
3. Otherwise check the piece with `best + 1` letters.

#### Why it is correct

**Invariant:** after the round for an end, `best` is the greatest length among all palindromes that end there or earlier. A longer palindrome than `best` that ends at the new letter can only have `best + 1` or `best + 2` letters, by the argument above. Both are checked, the longer one first. With one or two letters, the inside is empty, and the statement holds too.

As in Approach 3, this is right as long as no two different pieces get the same fingerprint. There are at most 2n comparisons now. So with a random base, the bound for a mistake falls to about 2 in a million.

#### Dry run

Example 2.

| End | Letter | Record before | Tried | Record after |
|---|---|---|---|---|
| 0 | `a` | 0 | 1: `a` yes | 1 |
| 1 | `a` | 1 | 2: `aa` yes | 2 |
| 2 | `b` | 2 | 3: `aab` no | 2 |
| 3 | `a` | 2 | 4: `aaba` no, 3: `aba` yes | 3 |
| 4 | `a` | 3 | 5: `aabaa` yes | 5 |
| 5 | `b` | 5 | 6: `aabaab` no | 5 |

#### Java code

```java title="Alternative: fingerprints that only try to beat the record"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.Random;

public class Main {
    static final long MOD = (1L << 61) - 1;                 // a prime number

    public static void main(String[] args) throws IOException {
        byte[] s = new BufferedReader(new InputStreamReader(System.in)).readLine().trim().getBytes();
        int n = s.length;
        long base = 1000 + (new Random().nextLong() >>> 4);
        long[] power = new long[n + 1];
        long[] forward = new long[n + 1];                   // forward[i]: fingerprint of the first i letters
        long[] backward = new long[n + 1];                  // the same for the reversed string
        power[0] = 1;
        for (int i = 0; i < n; i++) {
            power[i + 1] = multiply(power[i], base);
            forward[i + 1] = reduce(multiply(forward[i], base) + s[i]);
            backward[i + 1] = reduce(multiply(backward[i], base) + s[n - 1 - i]);
        }

        int bestStart = 0, best = 0;                        // the longest palindrome in the letters read so far
        for (int to = 1; to <= n; to++) {                   // pieces that end with letter to - 1
            for (int length = best + 2; length > best; length--) {
                int from = to - length;
                if (from >= 0 && piece(forward, power, from, to) == piece(backward, power, n - to, n - from)) {
                    bestStart = from;
                    best = length;
                }
            }
        }
        System.out.println(new String(s, bestStart, best));
    }

    /** The fingerprint of the letters from..to-1. */
    static long piece(long[] prefix, long[] power, int from, int to) {
        return reduce(prefix[to] + MOD - multiply(prefix[from], power[to - from]));
    }

    /** a * b modulo 2^61 - 1. The factors are cut into a high part and the 31 lowest bits, so nothing overflows. */
    static long multiply(long a, long b) {
        long aHigh = a >>> 31, aLow = a & ((1L << 31) - 1);
        long bHigh = b >>> 31, bLow = b & ((1L << 31) - 1);
        long middle = aLow * bHigh + aHigh * bLow;
        return reduce(2 * aHigh * bHigh + (middle >>> 30) + ((middle & ((1L << 30) - 1)) << 31) + aLow * bLow);
    }

    /** x modulo 2^61 - 1, for 0 <= x < 2^63. */
    static long reduce(long x) {
        x = (x >>> 61) + (x & MOD);                         // 2^61 leaves the rest 1
        return x >= MOD ? x - MOD : x;
    }
}
```

If the check for `best + 2` succeeds, `best` changes, and the loop condition `length > best` ends the loop.

#### Time complexity

**O(n)**: at most two fingerprint comparisons per end. I counted 1,000,000 for equal letters and 1,999,995 for random letters from a–z.

#### Space complexity

**O(n)**: three `long` arrays, 24 MB for n = 10^6.

## 5. Comparison table

n = the number of letters. The printed text is not counted as space, the letters are.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Check every piece | O(n³) | O(n³) | O(n) |
| 2. Walk outwards | O(n + matching pairs) | O(n²) | O(n) |
| 3. Fingerprints and binary search | O(n log n) | O(n log n) | O(n) |
| 4. Manacher | O(n) | O(n) | O(n) |
| Alternative: beat the record | O(n) | O(n) | O(n) |

The random base in Approach 3 and in the alternative doesn't influence the time. It only influences the tiny probability of a wrong answer.

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Check every piece | Follows the definition | Hopeless from a few thousand letters on | As a reference in tests |
| 2. Walk outwards | Short, no extra arrays | 5 · 10^11 steps for a million equal letters | For short strings or text without repetitions |
| 3. Fingerprints and binary search | Finds the exact length for each middle; easy to derive | Long arithmetic, a small risk of error | If you know hashing but not the mirror idea |
| 4. Manacher | Linear, exact, short code | The mirror needs an explanation | The answer for this problem |
| Alternative: beat the record | Linear, and the idea fits into one sentence | The same small risk, more memory | If only the longest one is needed and Manacher doesn't come to mind |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 4. Explain the walk from each middle first, because Manacher's algorithm is this walk with a better starting value.

**Is it optimal?** Yes, up to a constant factor. In the worst case, a correct program must read essentially every letter: in a string of equal letters, one unread letter could be different and change the answer. So O(n) is a lower bound.

**When another one is better in practice:** for short strings, Approach 2 is shorter and needs no arrays. If you also need to compare pieces of the string for other reasons, you may have the fingerprints already.

**Where to stop:** after Approach 4 is written and tested. The alternative is worth one sentence, if the interviewer asks for an easier way.

## 7. Interview script: code it and test it

### What I say while coding

> "I build `t` as a byte array with 2n + 1 places. Java fills it with zeros, and 0 is my separator. No letter has this value."

> "`right` is the last place of the known palindrome. If i is equal to `right`, the room is 0 and the mirror helps nothing. So I ask for `i < right`."

> "The minimum is the important line. The mirror only knows what lies inside the frame."

> "In the loop I check the borders first and then the characters."

> "I move the frame only if the new palindrome reaches further. Then `middle` and `right` always belong together."

> "I store only the index of the best radius. The text is cut out once, at the end."

### Testing out loud

**A normal case, `aybabtu`:** at i = 7, the letter `a`, three pairs match: `#`, `b`, `#`. Then `y` ≠ `t`. The radius is 3 and the frame goes to 10. At i = 9 the mirror 5 has radius 1, and the room is 1. The comparison `a` ≠ `t` ends it. The best index is 7, the start is (7 − 3) / 2 = 2. It prints `bab`. Correct.

**One letter, `a`:** `t` is `#a#`. The radii are 0, 1, 0. The start is (1 − 1) / 2 = 0. It prints `a`. Correct.

**No equal neighbours, `abcde`:** each letter has the radius 1 and each separator 0. The first one stays the best. It prints `a`. Correct, any single letter is fine.

**An even length at the end, `abb`:** the radii are 0, 1, 0, 1, 2, 1, 0. The best index is 4, a separator. The start is (4 − 2) / 2 = 1. It prints `bb`. Correct.

**The whole string, `abaaba`:** index 6 is a separator, and all six pairs match until the border. After that, the indices 7 to 11 take their values from the mirrors 5 to 1, without a single match. It prints `abaaba`. Correct.

**Equal letters, `aaaa`:** the radii are 0, 1, 2, 3, 4, 3, 2, 1, 0. At i = 3 the mirror gives 1 and the room is 1, then two more pairs match. From i = 5 on, the values are only copied. It prints `aaaa`. For a million letters it takes 1,999,999 comparisons.

**Official tests:** the site stores 12 of the 20 official CSES tests, the small ones with at most 33 letters. All programs on this page pass them. In my own tests, I accept any longest palindrome: the output must occur in the string, read the same backwards and have the greatest length. These tests cover all strings with up to 8 letters over `ab` and up to 6 letters over `abc`, random strings, and strings with 10^6 letters.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 3 min | Contiguous, any longest, a million letters |
| Direct check | 2 min | O(n³), start in the middle instead |
| Walk from middles | 5 min | Two kinds of middles, why one failure ends the walk, the bad string |
| Mirror idea | 11 min | Separators, one drawing with the frame, three cases |
| Code | 8 min | About 20 lines |
| Test | 5 min | Even length, whole string, one letter |
| Challenges and follow-ups | 9 min | Linear time, hashing, counting |
| Reserve | 2 min | |

**Where the time should go:** into the drawing of the frame with i and its mirror. If the minimum is clear from the drawing, the code follows.

**If you get stuck:**

1. If the mirror doesn't work out, write Approach 2 completely. It is correct, and you can say for which strings it is slow.
2. Then offer the fingerprints. "The record grows by at most two" can be found by looking at the inside of a palindrome.
3. If the positions confuse you, write down `t` for `abb` with its indices. The formula for the start can be checked there.

## 9. Interviewer challenges

### About the running time

#### Which input causes the most comparisons in your program? And how many?

**What they are testing:** whether you understand the counting argument or only remember "Manacher is linear".

**How to reason:** separate matches from mismatches. For the maximum, the right end must go through the whole string, and each middle should also fail once.

**What I say:** "Matches are limited by 2n, because each one moves the right end. Mismatches are limited by one per middle. A string of equal letters has all the matches but no mismatch, because every walk ends at a border. A random string from two letters comes close to both limits. For a million letters I counted 3,999,992 comparisons, and the limit is 4n + 1."

**Nuance:** the limit holds for the sum, not for one middle. One middle can cause n comparisons, but then the frame has moved far, and the next middles get their values for free.

#### In two of your three cases the first comparison must fail. Why do you still do it?

**What they are testing:** whether you see the difference between correct code and minimal work.

**How to reason:** what would the code look like with separate cases, and what would it save?

**What I say:** "If the mirror's radius is different from the room, the answer is the minimum, and I could skip the loop. That saves at most one comparison per middle. It costs an extra condition, and I'd have to be sure about both cases. With one common loop, the code is right even if I got the case analysis wrong. The loop never stops too early."

**Nuance:** for the running time, the case analysis is needed. It shows that a match always lies behind `right`.

### About the alternatives

#### Your hashing solution can print a wrong answer. Would you hand it in?

**What they are testing:** honest handling of randomized algorithms.

**How to reason:** estimate the probability for the worst input. Then compare with a solution that is always right.

**What I say:** "For a fixed input and a random base, the probability of an error is below about 1 in 30,000 for the version with the binary search. For the version with the record it is about 2 in a million. The real values are far smaller, because this counts each comparison with the worst possible bound. I'd accept this in a contest. Here the exact solution is shorter, so I prefer it."

**Nuance:** I could also check the final result letter by letter. This finds a false palindrome, but not a longer one that the program missed. With this hash, however, equal pieces always have equal fingerprints. So a palindrome is never rejected.

#### Can you do it without the separators?

**What they are testing:** whether the trick is understood as a convenience.

**How to reason:** what do the separators do? They turn gaps into characters.

**What I say:** "Yes. I run the algorithm twice, once for letters as middles and once for gaps. The arrays are half as long, but the index formulas differ by one between the two runs. The separators cost 2 MB here and save me this source of mistakes."

**Nuance:** the page [[nc-palindromic-substrings|Palindromic Substrings]] shows the version with two passes.

## 10. Follow-up questions the interviewer might ask

**"How many palindromic pieces are there in total?"**
Each middle with radius r has (r + 1) / 2 of them, rounded down. Sum this up in a `long`, because a million equal letters have about 5 · 10^11. O(n) time and space.

**"For each position, print the longest palindrome that ends there."**
In the algorithm, the first middle whose palindrome reaches a position gives the longest one. O(n) time and space. This is [[cses-all-palindromes|All Palindromes]].

**"The string is fixed, and I ask many times if the piece from a to b is a palindrome."**
Compute the radii once. With indices from 0, the middle of the piece in `t` is a + b + 1. The answer is yes if its radius is at least b − a + 1. O(n) preparation, O(1) per question, O(n) space.

**"And now letters can change between the questions."**
One change can alter very many radii, so they are useless. Use fingerprints in a tree instead: O(log n) per operation, O(n) space. See [[cses-palindrome-queries|Palindrome Queries]].

**"Letters may be left out: the longest palindromic subsequence."**
That is a different problem, solved with a table over pieces in O(n²) time. For 10^6 letters this is not possible. The page [[nc-longest-common-subsequence|Longest Common Subsequence]] has the technique.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Testing only with random letters.** Approach 2 needs about 3 million comparisons for a million random letters. For equal letters it needs about 5 · 10^11.
- **Forgetting the gaps.** With letters as the only middles, `abb` gives `a`, and `abaaba` gives `aba` (verified). Both CSES's example and Example 2 still look right.
- **Searching the length of the answer directly with a binary search.** `abaaba` is a palindrome with 6 letters, but it contains none with 5. So "is there one with this length?" doesn't switch from yes to no only once. Per middle, it does.
- **Thinking that the mirror gives the final value.** It gives a safe start. With equal room, the palindrome may go on: in Example 2, index 8 starts with 2 and ends with 4.

### Implementation mistakes

> [!MISTAKE] Taking the mirror's radius without the limit
> With `r = radius[2 * middle - i]`, the string `abaaab` gives `baaab` as it should, and both examples are right too. But `ababbb` gives `babbb`, which is not a palindrome (verified). The mirror knows nothing about the letters behind the frame.

- **Forgetting the division by 2 for the start.** `best - radius[best]` is a place in `t`. `aybabtu` then gives `btu` (verified). Example 2 is still right, because its start is 0.
- **Moving `right` but not `middle`.** Then the mirror index gets negative, and `aybabtu` ends with an `ArrayIndexOutOfBoundsException` (verified).
- **Using `a * b % MOD` for the fingerprints.** The product overflows before the rest is taken. In Approach 3, `aybabtu` then gives `a` (verified).
- **Leaving out the prime number and letting `long` overflow.** This is arithmetic modulo 2^64, and there are strings that break it for every odd base. For the first 8,192 letters of the string `abbabaab…` (the Thue–Morse string), the alternative prints a piece that is not a palindrome (verified).
- **Trying only `best + 1` in the alternative.** `aybabtu` then gives `a`, and `aabaab` gives `baab` (verified).
- **Cutting out a `substring` for each middle.** Each one copies its letters. For equal letters that is quadratic again.

## 12. Pattern recognition

**The pattern:** go from left to right, and reuse what is known inside the interval that reaches furthest to the right. Only letters behind this interval are really compared.

**Signals in the problem statement:**

- Palindromic pieces, and n is 10^5 or more.
- For each middle, a longest extension is needed.
- Repetitive input makes the direct walk quadratic.

**Related problems in this list:**

- [[nc-longest-palindromic-substring|Longest Palindromic Substring]]: the same question with at most 1000 letters, where the walk is enough.
- [[nc-palindromic-substrings|Palindromic Substrings]]: counts all palindromic pieces.
- [[cses-all-palindromes|All Palindromes]]: the longest one for each end, with the same radii.
- [[cses-palindrome-queries|Palindrome Queries]]: questions about pieces while letters change.
- [[cses-string-functions|String Functions]]: the Z function uses the same idea, a known interval that only moves to the right.
- [[cses-string-matching|String Matching]]: explains the fingerprints.

**Takeaway:** if an outward walk is repeated inside an area that is already known to be symmetric, copy the mirrored result and start at its end.

## 13. 60-second revision card

**Key insight:** inside a palindrome, the right half is the mirror image of the left half. So the radius of a new middle starts with the radius of its mirror, limited by the right end.

**Invariant:** `middle` and `right` describe the palindrome that reaches furthest to the right, and all radii before i are exact.

**Complexity:** O(n) time, at most 4n + 1 comparisons, O(n) space.

**Code skeleton:**

```java title="Longest Palindrome with Manacher's algorithm"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;

public class Main {
    public static void main(String[] args) throws IOException {
        byte[] s = new BufferedReader(new InputStreamReader(System.in)).readLine().trim().getBytes();
        byte[] t = new byte[2 * s.length + 1];
        for (int i = 0; i < s.length; i++) t[2 * i + 1] = s[i];
        int[] radius = new int[t.length];
        int middle = 0, right = 0, best = 0;
        for (int i = 0; i < t.length; i++) {
            int r = i < right ? Math.min(radius[2 * middle - i], right - i) : 0;
            while (i - r > 0 && i + r + 1 < t.length && t[i - r - 1] == t[i + r + 1]) r++;
            radius[i] = r;
            if (i + r > right) {
                middle = i;
                right = i + r;
            }
            if (r > radius[best]) best = i;
        }
        System.out.println(new String(s, (best - radius[best]) / 2, radius[best]));
    }
}
```

**Main traps:**

- Limit the mirror's radius by `right - i`.
- Update `middle` and `right` together.
- The start in s is `(best - radius[best]) / 2`.
- Even lengths need the separators.

**What to say in one breath:** "I put separators between the letters, so each palindrome has one middle character, and its radius is its length. From left to right, I keep the palindrome that reaches furthest to the right. A new middle inside it starts with the radius of its mirror, cut at the right end, and then compares letters. Every match moves the right end, every middle fails at most once, so it's linear."
