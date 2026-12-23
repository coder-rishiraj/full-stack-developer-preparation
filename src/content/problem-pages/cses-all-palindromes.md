---
problemId: cses-all-palindromes
title: All Palindromes
source: cses
sourceUrl: https://cses.fi/problemset/task/3138
difficulty: hard
patterns: [strings, palindrome, manacher, hashing, palindromic-tree]
relatedLessons: [a1-strings-stringbuilder, a2-array-string-traversal, a2-two-pointers, a2-hashing, a1-time-complexity]
companies: []
timeToSolve: 45
---

## 1. Problem restatement

You get one line with a string of n small letters. A palindrome reads the same in both directions. For each position of the string, look at all pieces of neighbouring letters that end exactly there. Some of them are palindromes. Print the length of the longest one. So the output consists of n numbers.

**Example 1** (the CSES example)

- Input: `ababbababaa`
- Output: `1 1 3 3 2 4 6 8 5 5 2`
- Why: at the third position, `aba` ends. At the fifth position, only `b` and `bb` are palindromes, so the number is 2. At the eighth position, all 8 letters so far, `ababbaba`, form a palindrome.

**Example 2** (an extra example)

- Input: `aabaab`
- Output: `1 2 1 3 5 4`
- Why: the longest palindromes that end at the six positions are `a`, `aa`, `b`, `aba`, `aabaa` and `baab`.

**What the problem statement guarantees**

- 1 ≤ n ≤ 2 · 10^5.
- Each character is one of a–z.
- Time limit: 1 second (memory limit 512 MB).

## 2. Practice first: try it before reading on

If you have not solved this yet, stop here and try. You need an answer for every end, not only one for the whole string. The numbers go up and down, and it is worth finding out by how much.

**How to practise**

1. Set a timer for 45 minutes and talk out loud.
2. Solve `aabaab` by hand. Write the palindrome next to each number.
3. Write a direct solution and estimate its steps for n = 200,000.
4. Compare neighbouring numbers in the output. How much larger can the next one be? How much smaller?
5. Test with one letter, with equal letters, and with `aaab`.

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> A palindrome is given by its middle and its end. For a fixed end, how does the length depend on the middle? Which of the possible middles is the best one?

> [!HINT] Hint 2: the kind of tool you need
> For each middle, find out how far its longest palindrome reaches. Manacher's algorithm does this for all middles in linear time. The rest is a question about the order in which the ends are reached.

> [!HINT] Hint 3: almost the whole plan
> Run Manacher's algorithm on the string with separators, with the middles from left to right. The palindrome that reaches furthest to the right moves its end forward from time to time. Each time it passes a position that was never reached before, the current middle is the leftmost one that reaches this position. So it gives the longest palindrome for this end: twice the distance from the middle to the end, plus one if the middle is a letter. In the text with separators this is the index difference plus one.

**Check yourself before revealing the walkthrough**

- [ ] Example 1 gives `1 1 3 3 2 4 6 8 5 5 2`
- [ ] `aaaa` gives `1 2 3 4`
- [ ] `aaab` gives `1 2 3 1`
- [ ] `abaaba` gives `1 1 3 2 4 6`
- [ ] I can say how many steps my solution needs for 200,000 equal letters

## 3. Interview script: understand the problem (≈3 min)

**Me:** For each position I need the longest palindrome that ends exactly there. It may start anywhere before?

**Interviewer:** Yes. And you print the length, not the text.

**Me:** One letter is a palindrome, so every number is at least 1. Let me do `aabaab` by hand.

```text
index        0   1   2   3   4   5
             a   a   b   a   a   b      longest palindrome that ends there
             a                          a          1
             a   a                      aa         2
                     b                  b          1
                 a   b   a              aba        3
             a   a   b   a   a          aabaa      5
                     b   a   a   b      baab       4
```

**Me:** The numbers are 1, 2, 1, 3, 5, 4. From 2 it falls to 1, then it rises by 2 twice. The last one starts in the middle of the string.

**Interviewer:** Do you see a connection between neighbouring numbers?

**Me:** `aabaa` at index 4 contains `aba` at index 3. If I take the first and the last letter away, I get a palindrome that ends one place earlier. So a number is at most 2 larger than the one before. It can fall by a lot, though: many equal letters followed by a different one give 1.

**Interviewer:** Good. How long is the string?

**Me:** Up to 200,000 letters. Quadratic would be about 2 · 10^10 steps for equal letters. So I'm looking for something near linear.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| 1 ≤ n ≤ 2 · 10^5 | Quadratic time is too slow in the worst case. O(n) or O(n log n) is fine. |
| Only the letters a–z | The value 0 can serve as a separator. |
| Time limit 1 s | The n numbers should be printed at once, not one by one. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| The palindrome has to end exactly at the position | A longer palindrome that contains the position somewhere inside doesn't count. |
| Only lengths are printed | I don't need to store any text. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| The numbers are separated by spaces in one line | The example shows it. |
| The string is not empty | The statement says n ≥ 1. |

### Edge cases I will keep in mind

- One letter: `a`.
- Only different letters: `abcd`.
- Only equal letters: `aaaa`.
- A sharp fall at the end: `aaab`.
- The whole string is a palindrome with an even length: `abaaba`.

## 4. Think out loud: from first idea to best solution

> "For each end I could try all starts. That checks many pieces letter by letter. If I start from the middles instead, one walk outwards finds a palindrome for many ends at once. But long walks repeat each other. There are two ways out. I can use that a number is at most 2 larger than the one before, together with fast comparisons. Or I use Manacher's algorithm for the walks, and find out which middle belongs to which end."

I count positions from 0 in the explanations, as the programs do.

### Approach 1: Try every start for every end (too slow)

#### What I say out loud

> "For each end I try the starts from the left. The first piece that is a palindrome is the longest one for this end."

#### Intuition

The definition asks for the longest piece with a fixed end. A start further to the left means a longer piece. So I try the long pieces first and stop at the first success.

#### Algorithm

1. For each `end`, begin with `start = 0`.
2. While the piece from `start` to `end` is no palindrome, move `start` one to the right.
3. The answer is `end - start + 1`.

#### Why it is correct

The pieces are tried from long to short, so the first palindrome is the longest one. The loop always ends, since the piece with one letter is a palindrome.

#### Dry run

Example 2, `aabaab`.

| End | Letter | Pieces tried | Answer |
|---|---|---|---|
| 0 | `a` | `a` yes | 1 |
| 1 | `a` | `aa` yes | 2 |
| 2 | `b` | `aab` no, `ab` no, `b` yes | 1 |
| 3 | `a` | `aaba` no, `aba` yes | 3 |
| 4 | `a` | `aabaa` yes | 5 |
| 5 | `b` | `aabaab` no, `abaab` no, `baab` yes | 4 |

#### Java code

```java title="Approach 1: try every start for every end (only for small inputs)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;

public class Main {
    public static void main(String[] args) throws IOException {
        byte[] s = new BufferedReader(new InputStreamReader(System.in)).readLine().trim().getBytes();
        int n = s.length;
        int[] longest = new int[n];                         // longest[end]: the longest palindrome that ends there
        for (int end = 0; end < n; end++) {
            int start = 0;
            while (!isPalindrome(s, start, end)) start++;   // the longest piece first
            longest[end] = end - start + 1;
        }
        StringBuilder out = new StringBuilder();
        for (int length : longest) out.append(length).append(' ');
        System.out.println(out);
    }

    /** Does s[left..right] read the same in both directions? */
    static boolean isPalindrome(byte[] s, int left, int right) {
        while (left < right) {
            if (s[left++] != s[right--]) return false;
        }
        return true;
    }
}
```

#### Time complexity

**O(n³)** in the worst case, where n is the number of letters: n ends, up to n starts, and up to n/2 comparisons per check.

A bad string has many times `a`, then `bc`, and then many times `a`. I counted 41,917,248 comparisons for n = 1000, and 334,334,498 for n = 2000. That is eight times as many.

#### Space complexity

**O(n)** for the letters and the answers.

#### The bridge to the next approach

> "I compare the same outer letters for many pieces that lie inside each other. And `aba` and `aabaa` in the example have the same middle, but I find them separately. If I begin at the middle and go outwards, one walk finds both of them, and each step is one comparison."

### Approach 2: Walk outwards and report every end (too slow for repetitive strings)

#### What I say out loud

> "For each middle, a letter or a gap, I walk outwards while the letters are equal. Each step gives a palindrome, and I know where it ends. I store its length there if it is longer than what is stored already."

#### Intuition

One walk serves several ends:

```text
index        0   1   2   3   4   5
             a   a   b   a   a   b

middle b             b                 length 1, ends at 2
                 a   b   a             length 3, ends at 3
             a   a   b   a   a         length 5, ends at 4
```

Notice that each step moves the end one to the right and makes the palindrome two letters longer. So this walk gives candidates for the ends 2, 3 and 4.

There are n letters and n − 1 gaps. I number these middles from 0 to 2n − 2: even numbers are letters, odd numbers are gaps.

#### Algorithm

1. Set all answers to 0.
2. For each middle, set `left = middle / 2` and `right = left + middle % 2`.
3. While both are inside the string and the letters are equal: set `longest[right]` to the maximum of its value and `right - left + 1`. Then move both one step outwards.

#### Why it is correct

Every palindrome has exactly one middle. Its inside pieces with the same middle are palindromes too. So the walk from this middle reaches it before it stops. That means every palindrome is reported at its end, and nothing else is reported. The maximum per end is the answer. It is at least 1, because each letter is a middle.

#### Dry run

Example 2.

| Middle | Place | Reported | `longest` after |
|---|---|---|---|
| 0 | letter 0 | `a` ends at 0 | 1 0 0 0 0 0 |
| 1 | gap 0/1 | `aa` ends at 1 | 1 2 0 0 0 0 |
| 2 | letter 1 | `a` ends at 1 | 1 2 0 0 0 0 |
| 3 | gap 1/2 | none | 1 2 0 0 0 0 |
| 4 | letter 2 | `b` ends at 2, `aba` ends at 3, `aabaa` ends at 4 | 1 2 1 3 5 0 |
| 5 | gap 2/3 | none | 1 2 1 3 5 0 |
| 6 | letter 3 | `a` ends at 3 | 1 2 1 3 5 0 |
| 7 | gap 3/4 | `aa` ends at 4, `baab` ends at 5 | 1 2 1 3 5 4 |
| 8 | letter 4 | `a` ends at 4 | 1 2 1 3 5 4 |
| 9 | gap 4/5 | none | 1 2 1 3 5 4 |
| 10 | letter 5 | `b` ends at 5 | 1 2 1 3 5 4 |

Look at the columns of `longest`. Once an entry is set, no later middle improves it. That is no accident, and I will use it later.

#### Java code

```java title="Approach 2: walk outwards and report every end (only for small inputs)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;

public class Main {
    public static void main(String[] args) throws IOException {
        byte[] s = new BufferedReader(new InputStreamReader(System.in)).readLine().trim().getBytes();
        int[] longest = new int[s.length];                  // longest[end]: the longest palindrome that ends there
        for (int middle = 0; middle < 2 * s.length - 1; middle++) {
            int left = middle / 2;                          // even: a letter, odd: the gap behind it
            walk(s, left, left + middle % 2, longest);
        }
        StringBuilder out = new StringBuilder();
        for (int length : longest) out.append(length).append(' ');
        System.out.println(out);
    }

    /** Walks outwards and reports every palindrome on the way to the place where it ends. */
    static void walk(byte[] s, int left, int right, int[] longest) {
        while (left >= 0 && right < s.length && s[left] == s[right]) {
            longest[right] = Math.max(longest[right], right - left + 1);
            left--;
            right++;
        }
    }
}
```

#### Time complexity

**O(n + P)**, where P is the number of palindromic pieces, each counted at its position. P can be n(n + 1)/2, so the worst case is **O(n²)**. For 20,000 equal letters I counted 200,010,000 steps. For 200,000 equal letters it would be about 2 · 10^10, which is minutes at a rough 10^8 simple steps per second.

#### Space complexity

**O(n)** for the letters and the answers.

#### The bridge to the next approach

> "This walks through every palindrome in the string, but I need only one per end. In section 3 I saw that the answer grows by at most 2 from one end to the next. So for each end there is a good first guess: the answer before, plus 2. If the guess is wrong, I try one letter less. I only need a fast check for a long piece."

### Approach 3: Guess from the previous answer and compare fingerprints

#### What I say out loud

> "Let the previous answer be L. The next one is at most L + 2. So I try L + 2, then L + 1, and so on, until the piece is a palindrome. For the check I compare a fingerprint of the piece with a fingerprint of its reverse, in constant time."

#### Intuition

**The limit.** Take the longest palindrome that ends here, and remove its first and last letter. The rest is a palindrome that ends one place earlier.

```text
index        0   1   2   3   4
             a   a   b   a   a
                [---------]              ends at 3, length 3
            [-----------------]          ends at 4, length at most 3 + 2
```

**The number of tries.** Think of the current length as money. Each new end adds at most 2 to it. Each failed try takes 1 away. As it can't fall below 1, there can't be more failed tries than money that came in. So there are fewer than 2n failed tries in the whole run.

**The check.** The letters of a piece are read as the digits of a number in a random base, modulo a large prime number. This **polynomial hash** is explained in [[cses-string-matching|String Matching]]. With prefix values for the string and for the reversed string, both directions are available for any piece. The page [[cses-longest-palindrome|Longest Palindrome]] uses the same check with a drawing of the indices.

#### Algorithm

1. Choose a random base. Compute the powers, and the prefix fingerprints of the string and of its reverse.
2. Start with `length = 0`.
3. For each end: set `length` to `length + 2`, but at most to the number of letters read so far.
4. While the fingerprints of the piece and of its reverse differ, lower `length` by 1.
5. Print `length`.

#### Why it is correct

If the longest palindrome for this end has 3 or more letters, its inside ends one place earlier. So its length is at most the previous answer plus 2. If it has 1 or 2 letters, this is true as well, because the previous answer is at least 0. So the search starts at or above the right value and goes down one by one. The first palindrome it meets is the longest.

A palindrome always has equal fingerprints. A different piece has them only if the random base is one of fewer than n bad values among 2^60. There are at most 3n = 600,000 checks. So the probability of any mistake is below 600,000 · 200,000 / 2^60, which is about 1 in 10 million. This assumes a truly random base, and `java.util.Random` only comes close to that.

#### Dry run

Example 2.

| End | Letter | Previous answer | First guess | Tried | Answer |
|---|---|---|---|---|---|
| 0 | `a` | 0 | 1 | 1: `a` yes | 1 |
| 1 | `a` | 1 | 2 | 2: `aa` yes | 2 |
| 2 | `b` | 2 | 3 | 3: `aab` no, 2: `ab` no, 1: `b` yes | 1 |
| 3 | `a` | 1 | 3 | 3: `aba` yes | 3 |
| 4 | `a` | 3 | 5 | 5: `aabaa` yes | 5 |
| 5 | `b` | 5 | 6 | 6: `aabaab` no, 5: `abaab` no, 4: `baab` yes | 4 |

There are 10 checks for 6 letters. At the end 2, the guess falls from 3 to 1.

#### Java code

```java title="Approach 3: guess from the previous answer and compare fingerprints"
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

        StringBuilder out = new StringBuilder();
        int length = 0;                                     // the answer of the place before
        for (int to = 1; to <= n; to++) {                   // pieces that end with letter to - 1
            length = Math.min(length + 2, to);              // more is impossible
            while (piece(forward, power, to - length, to) != piece(backward, power, n - to, n - to + length)) length--;
            out.append(length).append(' ');
        }
        System.out.println(out);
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

`multiply` splits its factors into two parts, because the product of two numbers with 61 bits doesn't fit into a `long`.

#### Time complexity

**O(n)**: n successful checks, and fewer than 2n failed ones by the argument above. For n = 200,000 I counted 200,000 checks for equal letters and 599,995 for random letters from a–z. Counting over the whole run like this is called **amortized analysis**.

#### Space complexity

**O(n)**: three `long` arrays with n + 1 entries, 4.8 MB.

#### The bridge to the next approach

> "This is linear already. What bothers me is that the fingerprints can fail, even if it's very unlikely. The walks in Approach 2 were exact, but slow for repetitive strings. Manacher's algorithm makes these walks linear. It only gives me the longest palindrome for each middle, though, not for each end. But I noticed something in the table of Approach 2: an entry never changed after it was set. If the first middle that reaches an end is always the best, then I can fill in the answers while the algorithm runs."

### Approach 4: Manacher's algorithm, the first middle wins (recommended)

#### What I say out loud

> "For a fixed end, a middle further to the left gives a longer palindrome. So I want the leftmost middle whose palindrome reaches this end. Manacher's algorithm goes through the middles from left to right and knows the furthest place reached so far. When a new middle moves this border, it is the first one to reach all the places in between. So I write down their answers at this moment."

#### Intuition

**One kind of middle.** I put a separator `#` between the letters and at both ends, as in [[cses-longest-palindrome|Longest Palindrome]]. The **radius** of a place in this text `t` is the number of steps that fit to both sides.

```text
s              a     a     b     a     a     b
t           #  a  #  a  #  b  #  a  #  a  #  b  #
index       0  1  2  3  4  5  6  7  8  9 10 11 12
radius      0  1  2  1  0  5  0  1  4  1  0  1  0
```

**Which middle for which end?** Letter number k is at place p = 2k + 1. A middle i reaches it if i ≤ p ≤ i + radius[i]. Then the palindrome from the mirror image of p up to p has p − i + 1 letters. For example, i = 5 and p = 9: 9 − 5 + 1 = 5, which is `aabaa`. A smaller i gives a larger length. So I want the smallest i that reaches p.

```mermaid title="The first middle that reaches each letter of aabaab"
flowchart LR
    M1["middle 1, reaches 2"] --> P0["index 0: 1 − 1 + 1 = 1"]
    M2["middle 2, reaches 4"] --> P1["index 1: 3 − 2 + 1 = 2"]
    M5["middle 5, reaches 10"] --> P2["index 2: 5 − 5 + 1 = 1"]
    M5 --> P3["index 3: 7 − 5 + 1 = 3"]
    M5 --> P4["index 4: 9 − 5 + 1 = 5"]
    M8["middle 8, reaches 12"] --> P5["index 5: 11 − 8 + 1 = 4"]
```

Notice that the middles 3, 7, 9 and 11 are missing. They are letters too, but an earlier middle had already reached their places.

**Computing the radii.** `right` is the furthest place reached so far, and `middle` is the middle that did it. A new middle i in front of `right` has a mirror image `2 * middle - i` in the left half of that palindrome. The surroundings are the same, only reversed. So its radius starts with the radius of the mirror, but at most with `right - i`. Then letters are compared as usual. The page [[cses-longest-palindrome|Longest Palindrome]] explains the three cases slowly.

#### Algorithm

1. Build `t` with 2n + 1 places: letters at odd places, 0 at even places.
2. Keep `middle` and `right`, both 0, and `open = 1`. This is the place of the first letter without an answer.
3. For each i, compute the radius: start with `min(radius[2 * middle - i], right - i)` if i < `right`, else with 0. Compare outwards.
4. If `i + r > right`, set `middle = i` and `right = i + r`.
5. While `open <= right`: the answer for the letter at `open` is `open - i + 1`. Go to the next letter with `open += 2`.

#### Why it is correct

- **The radii are exact.** The starting value counts only steps inside the known palindrome, which are mirrored from known steps. After that, the program compares until the first failure.
- **The first middle is the best.** All middles before i were handled, and none of them reached beyond the old `right`. So when i moves `right` over a letter, i is the smallest middle that reaches it. For a fixed end p, the length p − i + 1 is largest for the smallest i.
- **The length is right.** The place p and its mirror image 2i − p are both odd, so both are letters. Between them there are p − i steps on each side of i. The letters from 2i − p to p sit at every second place, which makes (2p − 2i)/2 + 1 = p − i + 1 letters.
- **Every letter gets an answer.** The letter at p is a middle itself, with a radius of at least 1. So `right` has passed p after the round i = p at the latest. For the same reason, i is never larger than `open`.

**The 30-second version to say to the interviewer:**

> "A palindrome with a fixed end is longest if its middle is as far left as possible. Manacher's algorithm visits the middles from left to right and keeps the furthest end reached so far. When a middle pushes this border over new letters, no earlier middle has reached them, so it is the best one for them. I write down their lengths immediately. The border only moves to the right, and each letter gets its answer once. So everything is linear and exact."

#### Dry run

Example 2. In `t`, `#` stands for the separator.

| i | `t[i]` | Mirror and room | Start r | Radius | `right` after | Answers written: `open` − i + 1 |
|---|---|---|---|---|---|---|
| 0 | `#` | outside | 0 | 0 | 0 | – |
| 1 | `a` | outside | 0 | 1 | 2 | index 0: 1 − 1 + 1 = 1 |
| 2 | `#` | outside | 0 | 2 | 4 | index 1: 3 − 2 + 1 = 2 |
| 3 | `a` | mirror 1 has 1, room 1 | 1 | 1 | 4 | – |
| 4 | `#` | outside | 0 | 0 | 4 | – |
| 5 | `b` | outside | 0 | 5 | 10 | index 2: 5 − 5 + 1 = 1, index 3: 7 − 5 + 1 = 3, index 4: 9 − 5 + 1 = 5 |
| 6 | `#` | mirror 4 has 0, room 4 | 0 | 0 | 10 | – |
| 7 | `a` | mirror 3 has 1, room 3 | 1 | 1 | 10 | – |
| 8 | `#` | mirror 2 has 2, room 2 | 2 | 4 | 12 | index 5: 11 − 8 + 1 = 4 |
| 9 | `a` | mirror 7 has 1, room 3 | 1 | 1 | 12 | – |
| 10 | `#` | mirror 6 has 0, room 2 | 0 | 0 | 12 | – |
| 11 | `b` | mirror 5 has 5, room 1 | 1 | 1 | 12 | – |
| 12 | `#` | outside | 0 | 0 | 12 | – |

The output is `1 2 1 3 5 4`.

#### Java code

```java title="Approach 4: Manacher's algorithm, the first middle wins (recommended)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;

public class Main {
    public static void main(String[] args) throws IOException {
        byte[] s = new BufferedReader(new InputStreamReader(System.in)).readLine().trim().getBytes();
        byte[] t = new byte[2 * s.length + 1];              // 0 is the separator: abc -> 0a0b0c0
        for (int i = 0; i < s.length; i++) t[2 * i + 1] = s[i];

        int[] radius = new int[t.length];
        int middle = 0, right = 0;                          // the palindrome that reaches furthest to the right
        int[] longest = new int[s.length];
        int open = 1;                                       // the first letter of t that has no answer yet
        for (int i = 0; i < t.length; i++) {
            int r = 0;
            if (i < right) r = Math.min(radius[2 * middle - i], right - i);
            while (i - r - 1 >= 0 && i + r + 1 < t.length && t[i - r - 1] == t[i + r + 1]) r++;
            radius[i] = r;
            if (i + r > right) {
                middle = i;
                right = i + r;
            }
            for (; open <= right; open += 2) longest[open / 2] = open - i + 1;  // i is the first middle that reaches it
        }

        StringBuilder out = new StringBuilder();
        for (int length : longest) out.append(length).append(' ');
        System.out.println(out);
    }
}
```

`open / 2` turns a place in `t` back into an index in s: the letter k is at 2k + 1.

#### Time complexity

**O(n).** The two inner loops are counted over the whole run.

- **Comparisons.** A match always reads a place behind the old `right`, and `right` moves there. So there are at most 2n matches. Each of the 2n + 1 middles has at most one mismatch.
- **Answers.** `open` grows by 2 with each answer, so that loop runs n times in total.

For n = 200,000 I counted 399,999 comparisons for equal letters and 799,990 for random letters from `ab`. On my laptop (JDK 17), the whole program took less than 0.1 seconds. That is one machine, not a promise.

#### Space complexity

**O(n)**: 0.4 MB for `t`, 1.6 MB for the radii and 0.8 MB for the answers.

#### The bridge to the next approach

> "I'd hand this in. There is one more idea worth knowing. The answers describe the longest palindrome at the end of each prefix. If I also know all the shorter ones at this end, I can go from one letter to the next without radii. There are few different palindromes in a string, so I can store them in a small structure."

### Alternative: Palindromic tree

#### What I say out loud

> "I store every different palindrome once, as a node. A new letter c can only extend a palindrome at the current end: from v to c + v + c. I look for the longest v for which the letter in front of it is also c. Each node has a link to the longest shorter palindrome at its end, so I can go through the candidates from long to short."

#### Intuition

This structure is also called an **eertree**. It has two kinds of arrows:

- **Child:** from v with the letter c to c + v + c.
- **Link:** from a palindrome to its longest shorter palindrome at its end, for example from `aabaa` to `aa`.

Two helper nodes are the roots. The empty palindrome has the length 0, and `aa` is its child. The other root has the length −1. Putting a letter around it gives one letter, since −1 + 2 = 1.

```mermaid title="All palindromes in aabaab: solid = child, dotted = link"
flowchart TD
    N0["node 0: length −1"] -->|a| N2["node 2: a"]
    N0 -->|b| N4["node 4: b"]
    N1["node 1: empty"] -->|a| N3["node 3: aa"]
    N4 -->|a| N5["node 5: aba"]
    N5 -->|a| N6["node 6: aabaa"]
    N3 -->|b| N7["node 7: baab"]
    N5 -.-> N2
    N3 -.-> N2
    N6 -.-> N3
    N7 -.-> N4
```

The links of `a` and `b` go to the empty node. They are left out here. Notice how the last letter `b` is handled: the longest palindrome before it is `aabaa`, but nothing is in front of it. The link leads to `aa`, and in front of this `aa` there is a `b`. So the new palindrome is `baab`.

#### Algorithm

1. Create the two roots. `last` is the longest palindrome at the current end, at first the empty one.
2. For each letter c at index i: start with v = `last`. While the letter in front of v is not c, follow the link.
3. If v has no child with c, create it with the length of v plus 2. Its link: go on from the link of v in the same way to a node w, and take the child of w with c. A single letter links to the empty node.
4. `last` becomes this child. Its length is the answer for i.

#### Why it is correct

- **The answer is right.** The longest palindrome that ends at i is c + v + c, where v is a palindrome that ends at i − 1 (or the root with length −1). The links go through all palindromes that end at i − 1, from long to short. So the first v with c in front is the longest.
- **The search ends.** For the root with length −1, the letter "in front" is the letter i itself.
- **One new node per letter is enough.** Let P be the longest palindrome at the new end. A shorter palindrome Q at the same end lies inside P. The mirror image of Q inside P is Q again, and it ends earlier. So Q was found before. That also shows that the child of w exists already.

The last point gives a nice fact: a string with n letters has at most n different palindromes.

#### Dry run

Example 2. "Framed" is the palindrome v that gets the letter on both sides. `node 0` is the root with length −1.

| i | Letter | Longest before | Framed | Longest now | Its link | Answer |
|---|---|---|---|---|---|---|
| 0 | `a` | empty | node 0 | node 2: `a`, new | empty | 1 |
| 1 | `a` | `a` | empty | node 3: `aa`, new | `a` | 2 |
| 2 | `b` | `aa` | node 0 | node 4: `b`, new | empty | 1 |
| 3 | `a` | `b` | `b` | node 5: `aba`, new | `a` | 3 |
| 4 | `a` | `aba` | `aba` | node 6: `aabaa`, new | `aa` | 5 |
| 5 | `b` | `aabaa` | `aa` | node 7: `baab`, new | `b` | 4 |

#### Java code

```java title="Alternative: palindromic tree"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;

public class Main {
    public static void main(String[] args) throws IOException {
        byte[] s = new BufferedReader(new InputStreamReader(System.in)).readLine().trim().getBytes();
        int n = s.length;
        int[][] child = new int[n + 2][];                   // child[v][c]: the palindrome c + v + c, 0 if it is unknown
        int[] length = new int[n + 2], link = new int[n + 2];   // link[v]: the longest shorter palindrome at the end of v
        length[0] = -1;                                     // node 0: put a letter around it and get one letter
        length[1] = 0;                                      // node 1: the empty palindrome; both links stay 0
        int nodes = 2, last = 1;                            // last: the longest palindrome at the end of the text read so far

        StringBuilder out = new StringBuilder();
        for (int i = 0; i < n; i++) {
            int c = s[i] - 'a';
            int v = extend(s, i, last, length, link);       // the longest one that can be framed by this letter
            if (child[v] == null) child[v] = new int[26];
            if (child[v][c] == 0) {                         // a palindrome that did not occur before
                length[nodes] = length[v] + 2;
                if (length[nodes] == 1) {
                    link[nodes] = 1;
                } else {
                    int w = extend(s, i, link[v], length, link);
                    link[nodes] = child[w][c];
                }
                child[v][c] = nodes++;
            }
            last = child[v][c];
            out.append(length[last]).append(' ');
        }
        System.out.println(out);
    }

    /** From v along the links: the first palindrome that has the letter s[i] also in front of it. */
    static int extend(byte[] s, int i, int v, int[] length, int[] link) {
        while (i - length[v] - 1 < 0 || s[i - length[v] - 1] != s[i]) {
            v = link[v];
        }
        return v;
    }
}
```

The 26 places for the children are only created for nodes that get a child.

#### Time complexity

**O(26 · n)** in the worst case with this storage, because creating the child arrays costs 26 steps each. The walks along the links are O(n) in total. The start of the palindrome moves to the right with each link, and to the left by only one with each new letter. The same holds for the second walk, for the start of the linked palindrome. For n = 200,000 the largest number of links I counted was 399,999, for equal letters followed by one `b`.

#### Space complexity

**O(26 · n)** in the worst case: up to n arrays with 26 `int` values, about 21 MB plus the array headers for n = 200,000.

## 5. Comparison table

n = the number of letters. The answers are counted as space only where they are stored.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Try every start | O(n³) | O(n³) | O(n) |
| 2. Walk outwards | O(n + number of palindromic pieces) | O(n²) | O(n) |
| 3. Guess and compare fingerprints | O(n) | O(n) | O(n) |
| 4. Manacher, first middle wins | O(n) | O(n) | O(n) |
| Alternative: palindromic tree | O(26 · n) | O(26 · n) | O(26 · n) |

The random base in Approach 3 influences only the tiny probability of a wrong answer, not the time.

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Try every start | Follows the definition | Cubic | As a reference in tests |
| 2. Walk outwards | Short and exact | About 2 · 10^10 steps for equal letters | For short strings or strings with few palindromes |
| 3. Guess and compare | The idea "at most 2 more" is easy to find | Long arithmetic, a small risk of error | If you know hashing and not Manacher |
| 4. Manacher, first middle wins | Exact, linear, one pass | The mirror must be understood | The answer for this problem |
| Alternative: palindromic tree | Reads letters one by one; knows all different palindromes | More memory, less known | If letters arrive as a stream, or different palindromes are counted |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 4. Say first that a middle further to the left is better. Then the only question left is who reaches an end first, and Manacher's algorithm answers it on the way.

**Is it optimal?** Yes, up to a constant factor. The output has n numbers, and in the worst case the program has to read essentially every letter. So O(n) is a lower bound.

**When another one is better in practice:** if the letters arrive one after the other and each answer is needed at once, the palindromic tree fits better. If you remember only hashing, Approach 3 is a full solution as well.

**Where to stop:** after Approach 4. Mention the palindromic tree in one sentence if the interviewer asks for more.

## 7. Interview script: code it and test it

### What I say while coding

> "`t` has 2n + 1 bytes. Letters are at the odd places, and the zeros at the even places are the separators."

> "This is Manacher's loop: start with the mirror's radius, at most up to `right`. Then compare."

> "`open` is the place of the first letter that has no answer. It starts at 1 and moves by 2, because only odd places are letters."

> "I fill in the answers directly after moving `right`. At this moment, i is the middle that reached these letters first."

> "The length is `open - i + 1`. I check it with the smallest case: a letter as its own middle, `open` = i, gives 1."

> "The output goes into one `StringBuilder`."

### Testing out loud

**A normal case, Example 1, `ababbababaa`:** I follow only the middles that move `right`.

| Middle i | `right` after | Answers written |
|---|---|---|
| 1 | 2 | index 0: 1 |
| 3 | 6 | index 1: 1, index 2: 3 |
| 5 | 8 | index 3: 3 |
| 8 | 16 | index 4: 2, index 5: 4, index 6: 6, index 7: 8 |
| 13 | 18 | index 8: 5 |
| 15 | 20 | index 9: 5 |
| 20 | 22 | index 10: 2 |

Together: `1 1 3 3 2 4 6 8 5 5 2`. Correct.

**One letter, `a`:** middle 1 reaches 2, and the answer is 1 − 1 + 1 = 1. It prints `1`. Correct.

**Different letters, `abcd`:** the middles 1, 3, 5 and 7 each reach one place further. Every letter is its own first middle. It prints `1 1 1 1`. Correct.

**Equal letters, `aaaa`:** the middles 1, 2, 3 and 4 move `right` to 2, 4, 6 and 8. They write 1, 2, 3 and 4. The later middles write nothing. Correct.

**A sharp fall, `aaab`:** the middles 1, 2 and 3 write 1, 2 and 3. The middles 4, 5 and 6 don't get beyond 6. Middle 7, the `b` itself, writes 1. It prints `1 2 3 1`. Correct.

**An even palindrome, `abaaba`:** middle 1 writes 1. Middle 3 writes 1 and 3. Middle 6, the gap in the centre, reaches 12 and writes 2, 4 and 6. It prints `1 1 3 2 4 6`. Correct.

**Official tests:** the site stores only one of the 7 official CSES tests, and it is the example. All programs on this page pass it. That says little, so I compared the programs with a check by reversing each piece: on all strings with up to 8 letters over `ab` and up to 6 letters over `abc`, and on random strings. For n = 200,000, I used equal letters, `abab…`, random letters and other repetitive strings.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 3 min | Ends exactly there, lengths only |
| Direct ideas | 4 min | Try starts, then walk from the middles |
| Observation | 5 min | Leftmost middle is best; or: at most 2 more than before |
| Manacher | 10 min | Separators, mirror, border |
| Filling in the answers | 4 min | The first middle that reaches a letter |
| Code | 7 min | One loop with two short inner loops |
| Test | 4 min | `aabaab`, `aaab` |
| Challenges and follow-ups | 6 min | Linear time, streams |
| Reserve | 2 min | |

**Where the time should go:** into the reason why the leftmost middle wins. It connects the radii with the question.

**If you get stuck:**

1. Write Approach 2. It is exact, and its table shows that entries never improve later.
2. If you can't recall Manacher's algorithm, use the limit "previous answer plus 2" with fingerprints. That is linear too.
3. If the formula for the length is unclear, draw `t` for `aa` and test it: middle 2, letter at 3, 3 − 2 + 1 = 2.

## 9. Interviewer challenges

### About correctness

#### Why is the first middle the best one? A later middle could have a larger radius.

**What they are testing:** whether you separate the length of a middle's own longest palindrome from the length at a given end.

**How to reason:** fix the end. What decides the length then?

**What I say:** "For a fixed end p, the length is p − i + 1. The radius isn't part of this formula. It only decides whether middle i reaches p at all. Among all middles that reach p, the smallest i gives the longest palindrome. In `aabaab`, middle 5 has the radius 5, and it gives the end 2 only the length 1, because it is the middle itself."

**Nuance:** using the radius as the answer is a typical mistake. It is right only for the last letter that the palindrome covers.

#### Could a letter be left without an answer?

**What they are testing:** whether you check the boundary of the second loop.

**How to reason:** find a middle that certainly reaches the letter.

**What I say:** "No. Each letter is a middle too, and its radius is at least 1, because it has a separator on both sides. So at the latest in its own round, `right` passes it. Then the loop writes the answer 1 or it was written earlier."

**Nuance:** the separators at both ends of the text are needed for this. Without them, the first and the last letter would have the radius 0.

### About the running time

#### There are two loops inside the main loop. Why is this not quadratic?

**What they are testing:** whether you can count over the whole run.

**How to reason:** find for each loop a variable that only grows.

**What I say:** "The comparison loop: each match moves `right`, which goes from 0 to 2n and never back. Each middle has at most one mismatch. The answer loop: `open` moves by 2 each time and never goes back, so it runs exactly n times. Together that is about 5n steps at most."

**Nuance:** a single round can take n steps, for example at the centre of a long palindrome. The average over all rounds is constant.

#### In Approach 3, a single letter can cause many tries. Is it still linear?

**What they are testing:** the same skill on another algorithm.

**How to reason:** the length goes up by at most 2 per letter and down by 1 per failed try.

**What I say:** "Yes. After 199,999 equal letters, one `b` causes 199,999 failed tries. But the length was built up by the letters before, and they caused no failure. In total I counted 399,999 checks for this string. The limit is 3n."

**Nuance:** this is the time for the whole string. If each answer had to come within a fixed time, one slow letter would be a problem.

## 10. Follow-up questions the interviewer might ask

**"Now print the longest palindrome that starts at each position."**
Reverse the string, solve the same problem, and reverse the answers. O(n) time and space.

**"Print how many palindromes end at each position."**
Each middle i contributes one palindrome to each letter from i to i + radius[i]. So add 1 to a range per middle with a [[a2-difference-arrays|difference array]] and sum up at the end. O(n) time and space.

**"Find two neighbouring palindromes with the greatest total length."**
Compute the longest palindrome that ends at each position and the longest one that starts at each position. Take the maximum of end[k] + start[k + 1]. O(n) time and space.

**"The letters arrive one by one, and you must answer after each letter."**
Use the palindromic tree. It needs only the letters read so far. O(n) time in total for a fixed alphabet, though one letter can take longer. O(26 · n) space.

**"How many different palindromes does the string contain?"**
The number of nodes in the palindromic tree without the two roots. For `aabaab` it is 6. O(26 · n) time and space.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Using the radius as the answer.** With `longest[open / 2] = r`, `aabaab` gives `1 2 5 5 5 4` instead of `1 2 1 3 5 4` (verified). The radius belongs to the last end of a middle, not to all of them.
- **Writing only the last end of each middle.** Then ends inside a palindrome are missed: `aabaab` gives `1 2 0 1 5 4` (verified).
- **Forgetting the gaps.** With letters as the only middles, `aabaab` gives `1 1 1 3 5 1` (verified).
- **Guessing that an answer is either the previous one plus 2, or small.** With "plus 2, otherwise 1", `aabaab` ends with 1 instead of 4 (verified). A fall can stop anywhere.

### Implementation mistakes

> [!MISTAKE] Overwriting instead of keeping the maximum
> In Approach 2, `longest[right] = right - left + 1` without the maximum gives `1 1 1 1 1 1` for `aabaab` (verified). The last middle for an end is the letter itself, and it always reports 1.

- **`open - i` instead of `open - i + 1`.** `aabaab` gives `0 1 0 2 4 3` (verified). Every answer is one too small.
- **`open++` instead of `open += 2`.** The even places are separators. For `aabaab`, the program stops with an `ArrayIndexOutOfBoundsException` (verified).
- **Starting the search at the previous answer plus 1.** In Approach 3, `aabaab` then gives `1 2 1 1 2 1` (verified).
- **Forgetting the limit for the first letters.** Without `Math.min(length + 2, to)`, the piece would start before the string. The program ends with an `ArrayIndexOutOfBoundsException` (verified).
- **Letting `long` overflow instead of using a prime number.** For the first 8,192 letters of the string `abbabaab…` (the Thue–Morse string), Approach 3 then prints 770 for index 2048, where 2 is right (verified).
- **In the palindromic tree: searching the link from v and not from the link of v.** Then a palindrome can link to itself. `aabaab` gives `1 2 1 3 5 1` (verified).

## 12. Pattern recognition

**The pattern:** compute for each middle how far it reaches, and then give each end to the first middle that reaches it. This works because an earlier middle is always better.

**Signals in the problem statement:**

- An answer for each position, about pieces that end there.
- Palindromes, and n is above 10^5.
- The best choice for a fixed end is as far to the left as possible.

**Related problems in this list:**

- [[cses-longest-palindrome|Longest Palindrome]]: explains Manacher's algorithm slowly. Its answer is the largest number of this problem's output.
- [[nc-palindromic-substrings|Palindromic Substrings]]: counts all palindromic pieces with the same radii.
- [[cses-palindrome-queries|Palindrome Queries]]: fingerprints for pieces while letters change.
- [[nc-longest-palindromic-substring|Longest Palindromic Substring]]: the small version with at most 1000 letters.
- [[cses-string-functions|String Functions]]: other values per position, also with a border that only moves to the right.
- [[nc-palindrome-partitioning|Palindrome Partitioning]]: needs to know which pieces are palindromes.

**Takeaway:** turn "the longest for each end" into "the first middle that reaches this end". Then a sweep from left to right answers all ends at once.

## 13. 60-second revision card

**Key insight:** for a fixed end, the leftmost middle that reaches it gives the longest palindrome. In Manacher's algorithm, this is the middle that moves the right border over this end.

**Invariant:** after round i, `right` is the furthest place reached by the middles 0 to i, and all letters up to `right` have their final answer.

**Complexity:** O(n) time and O(n) space, exact.

**Code skeleton:**

```java title="All Palindromes with Manacher's algorithm"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;

public class Main {
    public static void main(String[] args) throws IOException {
        byte[] s = new BufferedReader(new InputStreamReader(System.in)).readLine().trim().getBytes();
        byte[] t = new byte[2 * s.length + 1];
        for (int i = 0; i < s.length; i++) t[2 * i + 1] = s[i];
        int[] radius = new int[t.length];
        StringBuilder out = new StringBuilder();
        for (int i = 0, middle = 0, right = 0, open = 1; i < t.length; i++) {
            int r = i < right ? Math.min(radius[2 * middle - i], right - i) : 0;
            while (i - r > 0 && i + r + 1 < t.length && t[i - r - 1] == t[i + r + 1]) r++;
            radius[i] = r;
            if (i + r > right) {
                middle = i;
                right = i + r;
            }
            for (; open <= right; open += 2) out.append(open - i + 1).append(' ');
        }
        System.out.println(out);
    }
}
```

**Main traps:**

- The answer is `open - i + 1`, not the radius.
- `open` moves by 2.
- Limit the mirror's radius by `right - i`.
- Gaps are middles too.

**What to say in one breath:** "With a fixed end, the longest palindrome has the leftmost middle. I put separators between the letters and run Manacher's algorithm from left to right. It keeps the furthest place reached so far. When a middle moves this border over new letters, it is the first one to reach them, so their answer is the distance to the middle plus one. The border and the pointer to the next open letter only move forward, so it's linear."
