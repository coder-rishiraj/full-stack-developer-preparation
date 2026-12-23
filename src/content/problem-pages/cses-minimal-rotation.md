---
problemId: cses-minimal-rotation
title: Minimal Rotation
source: cses
sourceUrl: https://cses.fi/problemset/task/1110
difficulty: medium
patterns: [strings, two-pointers, string-hashing, lyndon-words]
relatedLessons: [a1-strings-stringbuilder, a2-two-pointers, a2-hashing, a3-binary-search, a1-time-complexity]
companies: []
timeToSolve: 35
---

## 1. Problem restatement

Write a string on a ring and cut the ring at some place. What you read from the cut, once around, is a **rotation** of the string. A string of n letters has n places to cut. Print the rotation that comes first in alphabetical order.

**Example 1** (the CSES example)

```text
Input        Output
acab         abac
```

The four rotations are `acab`, `caba`, `abac` and `baca`. In a dictionary, `abac` stands before the other three.

**Example 2** (an extra example)

```text
Input        Output
aabaaba      aaabaab
```

The smallest rotation starts at the last letter. It is the only one that begins with three `a`: one from the end and two from the beginning of the input.

**What the problem statement guarantees**

- 1 ≤ n ≤ 10^6.
- Every character is one of a–z.
- Time limit: 1 second (memory limit 512 MB).

## 2. Practice first: try it before reading on

If you have not solved this yet, stop here and try. A correct program takes a few lines. The difficulty is a string of a million letters in which many rotations look almost the same.

**How to practise**

1. Set a timer for 35 minutes and talk out loud.
2. Write the direct solution. How many letters does it look at for a million times `a`?
3. Compare two rotations of `aabaaba` by hand, letter by letter. What else do you know once you find the first difference?
4. Try to use this knowledge, so that you don't start from zero for the next rotation.
5. Test with one letter, with equal letters, and with a string that repeats, such as `baba`.

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> Suppose the rotations from places 0 and 3 agree in five letters, and the sixth letter is smaller for place 3. So place 0 is not the answer. Now move both places one step to the right. What do you know about places 1 and 4, without reading anything?

> [!HINT] Hint 2: the kind of tool you need
> One long comparison can rule out a whole block of starting places, not only one. Keep two candidate places and the number of letters in which they agree. The candidate that loses can jump forward.

> [!HINT] Hint 3: almost the whole plan
> Let i = 0 and j = 1 be the candidates and k = 0 the number of equal letters. Compare the letters at i + k and j + k, going around the end. If they are equal, increase k. If the letter of i is larger, set i to i + k + 1, otherwise set j to j + k + 1, and start again with k = 0. If i and j meet, move one of them by one. Stop when a candidate leaves the string or k reaches n. The smaller one of i and j is the answer.

**Check yourself before revealing the walkthrough**

- [ ] `acab` gives `abac`, and `aabaaba` gives `aaabaab`
- [ ] `z` gives `z`
- [ ] `baba` gives `abab`, and the program stops
- [ ] I can say why a whole block of places may be skipped
- [ ] I know how many letters are compared for a million equal letters

## 3. Interview script: understand the problem (≈3 min)

**Me:** A rotation moves letters from the front to the back. Is the string itself one of its rotations?

**Interviewer:** Yes, moving nothing counts.

**Me:** And "minimal" means dictionary order. All rotations have the same length, so I never have to compare a short word with a long one.

**Interviewer:** Right.

**Me:** If two cuts give the same text, as in `baba`, which one do you want?

**Interviewer:** You print the text, not the place. So does it matter?

**Me:** No. Let me write down all rotations of Example 2.

```text
place      0  1  2  3  4  5  6
letter     a  a  b  a  a  b  a

start 0    a  a  b  a  a  b  a
start 1    a  b  a  a  b  a  a
start 2    b  a  a  b  a  a  a
start 3    a  a  b  a  a  a  b
start 4    a  b  a  a  a  b  a
start 5    b  a  a  a  b  a  a
start 6    a  a  a  b  a  a  b     <- smallest
```

**Me:** Starts 0 and 3 agree in five letters. So one comparison can be long. And the winner begins at the end of the string and goes around. So I can't only look at what follows a place inside the string.

**Interviewer:** How long can the string be?

**Me:** A million letters. All rotations together have 10^12 letters. I can't even write them down.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| n ≤ 10^6 | n² = 10^12 steps are too many. I need about n or n log n steps. |
| Only letters a–z | I can compare `char` values directly. |
| Time limit 1 s | The string must be read as one line, not letter by letter with a slow reader. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| The string itself is a rotation | Place 0 is a normal candidate. |
| Only the text counts, not the place | For equal rotations I may keep either place. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| The line may end with a space or line break | I call `trim()` once. |

### Edge cases I will keep in mind

- One letter: `z`.
- All letters equal: `aaaaa`.
- A string that repeats: `baba`. Two different places give the same text.
- The string is already the answer: `abcde`.
- The answer starts at the last letter: `abca`.
- Falling letters: `edcba`.

## 4. Think out loud: from first idea to best solution

> "I could build all rotations, but that's n² letters. I don't have to build them, I can compare them inside the string. That's fast for random letters, and slow if many rotations share a long beginning. So I either make one comparison fast, or I learn more from each comparison."

### Approach 1: Build every rotation (too slow)

#### What I say out loud

> "I cut the string at each place, put the second part in front of the first part, and keep the smallest result."

#### Intuition

It follows the definition. A rotation from place `start` is the rest of the string from there, followed by the part before it.

#### Algorithm

1. Start with the string itself as the best rotation.
2. For each place from 1 to n − 1, build the rotation.
3. If it is smaller than the best one, keep it.

#### Why it is correct

Every rotation belongs to one of the n places. The loop builds each of them and keeps the smallest one so far.

#### Dry run

Example 2, `aabaaba`.

| `start` | Rotation | Best before | Smaller? |
|---|---|---|---|
| 1 | `abaabaa` | `aabaaba` | no |
| 2 | `baabaaa` | `aabaaba` | no |
| 3 | `aabaaab` | `aabaaba` | yes |
| 4 | `abaaaba` | `aabaaab` | no |
| 5 | `baaabaa` | `aabaaab` | no |
| 6 | `aaabaab` | `aabaaab` | yes |

It prints `aaabaab`.

#### Java code

```java title="Approach 1: build every rotation (only for small inputs)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;

public class Main {
    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        String s = in.readLine().trim();
        System.out.println(smallestBuilt(s));
    }

    /** Builds every rotation as a new string and keeps the smallest one. */
    static String smallestBuilt(String s) {
        String best = s;
        for (int start = 1; start < s.length(); start++) {
            String rotation = s.substring(start) + s.substring(0, start);
            if (rotation.compareTo(best) < 0) best = rotation;
        }
        return best;
    }
}
```

`BufferedReader.readLine` reads the whole string at once. A `Scanner` would also work for one line, but it is slower.

#### Time complexity

**O(n²)** for every input, because each of the n rotations has n letters that must be copied. For n = 10^6 these are 10^12 letters. Copying is fast per letter: with n = 100,000 my laptop needed between 0.9 and 1.5 seconds. Ten times the length means about a hundred times the work, so more than a minute.

#### Space complexity

**O(n)**: the best rotation and the current one. The old ones can be removed by the garbage collector.

#### The bridge to the next approach

> "Most of the work is copying. Often the first letter already tells me that a rotation is worse. So I leave the string where it is, remember only the place of the best rotation, and stop a comparison at the first difference."

### Approach 2: Compare inside the string (too slow in the worst case)

#### What I say out loud

> "Letter k of the rotation from place a is the letter at (a + k) mod n. So I can compare two places without building anything."

#### Intuition

The remainder brings me back to the beginning when I run over the end:

```text
place         0  1  2  3  4  5  6
letter        a  a  b  a  a  b  a
              ^     ^           ^
start 6:     k=1   k=3         k=0        place (6 + k) mod 7
```

Notice that the rotation is read as `a`, then `a`, `a`, `b`, … from the front.

#### Algorithm

1. Let `best` = 0.
2. For each other place, compare its rotation with the one from `best`, letter by letter.
3. At the first difference, the smaller letter decides. If all n letters agree, both rotations are the same text, and `best` stays.
4. Build the one rotation that has to be printed.

#### Why it is correct

Two texts of equal length are ordered by the first letter in which they differ. The method finds this letter. After the loop, no rotation is smaller than the one from `best`.

#### Dry run

Example 2.

| `start` | `best` | Letters compared | Result |
|---|---|---|---|
| 1 | 0 | 2 | `b` against `a`: worse |
| 2 | 0 | 1 | `b` against `a`: worse |
| 3 | 0 | 6 | `a` against `b`: better, `best` = 3 |
| 4 | 3 | 2 | `b` against `a`: worse |
| 5 | 3 | 1 | `b` against `a`: worse |
| 6 | 3 | 3 | `a` against `b`: better, `best` = 6 |

These are 15 comparisons, instead of 42 copied letters.

#### Java code

```java title="Approach 2: compare inside the string (only for small inputs)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;

public class Main {
    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        String s = in.readLine().trim();
        int best = 0;
        for (int start = 1; start < s.length(); start++) {
            if (smaller(s, start, best)) best = start;
        }
        System.out.println(s.substring(best) + s.substring(0, best));
    }

    /** Is the rotation that starts at a smaller than the one that starts at b? */
    static boolean smaller(String s, int a, int b) {
        int n = s.length();
        for (int k = 0; k < n; k++) {
            char x = s.charAt((a + k) % n), y = s.charAt((b + k) % n);
            if (x != y) return x < y;
        }
        return false;                                       // the same text
    }
}
```

#### Time complexity

**O(n²)** in the worst case. For equal letters, no comparison ever finds a difference: n − 1 comparisons of n letters. A counted run with 1,000 times `a` took 999,000 letter comparisons. For 100,000 times `a`, my laptop needed about 14 seconds.

For random letters it is fast. A string of a million random letters took 1,040,035 comparisons, about one per place. So a test with random strings doesn't show the problem.

#### Space complexity

**O(1)** besides the string and the output.

#### The bridge to the next approach

> "The bad case is a long common beginning. I read it letter by letter to find its end. Could I find the end faster? If I could check in one step whether two pieces of the string are equal, I'd find the first difference by binary search."

### Approach 3: Fingerprints and binary search

#### What I say out loud

> "I compute a number for each piece of the string, a **hash**. Equal pieces have equal numbers, and different pieces almost surely have different ones. With prefix hashes I get the number of any piece in constant time. Then I search for the length of the common beginning."

#### Intuition

A piece of text is read as a number in some large base, modulo a prime number. The number of a piece in the middle comes from two stored numbers of beginnings. [[cses-string-matching|String Matching]] explains this **polynomial hash** from the start.

To avoid the jump over the end, I write the string twice. Then each rotation is an ordinary piece of `s + s`. This is the comparison of starts 0 and 3:

```text
              0  1  2  3  4  5  6  7  8  9 10 11 12 13
s + s         a  a  b  a  a  b  a  a  a  b  a  a  b  a
start 0      [a  a  b  a  a] b  a
start 3               [a  a  b  a  a] a  b

first 4 letters equal?   yes   -> the common beginning has 4 to 7
first 6 letters equal?   no    -> 4 to 5
first 5 letters equal?   yes   -> exactly 5
```

Notice that the answers are "yes" up to some length and "no" after it. That's why a [[a3-binary-search|binary search]] works.

#### Algorithm

1. Compute the hash of each beginning of `s + s`, and the powers of the base.
2. For each place, search for the largest length up to n at which the piece from `start` and the piece from `best` have the same hash.
3. If this length is n, the rotations are equal. Otherwise compare the next letter.
4. Print the rotation from `best`.

#### Why it is correct

If two pieces agree in m letters, they also agree in every smaller number of letters. So the lengths split into "equal" and then "not equal", and the binary search finds the border. The letter behind the border is the first difference.

This is only true if different pieces never have the same hash. That can't be guaranteed. Two different pieces of at most n letters collide for fewer than n of the possible bases, out of about 2.3 · 10^18. The program makes at most about 2 · 10^7 checks. So for a fixed input and a randomly chosen base, the chance of any wrong check is below 10^−5.

#### Dry run

Example 2.

| `start` | `best` | Checked lengths | Common beginning | Next letters | Result |
|---|---|---|---|---|---|
| 1 | 0 | 4 no, 2 no, 1 yes | 1 | `b`, `a` | worse |
| 2 | 0 | 4 no, 2 no, 1 no | 0 | `b`, `a` | worse |
| 3 | 0 | 4 yes, 6 no, 5 yes | 5 | `a`, `b` | `best` = 3 |
| 4 | 3 | 4 no, 2 no, 1 yes | 1 | `b`, `a` | worse |
| 5 | 3 | 4 no, 2 no, 1 no | 0 | `b`, `a` | worse |
| 6 | 3 | 4 no, 2 yes, 3 no | 2 | `a`, `b` | `best` = 6 |

#### Java code

```java title="Approach 3: fingerprints and binary search"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;

public class Main {
    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        String s = in.readLine().trim();
        int n = s.length();
        String twice = s + s;                               // rotation a is twice[a .. a + n - 1]
        long[] hash = new long[2 * n + 1];                  // hash[i] = fingerprint of the first i letters
        long[] power = new long[2 * n + 1];
        power[0] = 1;
        for (int i = 0; i < 2 * n; i++) {
            hash[i + 1] = (times(hash[i], BASE) + twice.charAt(i)) % MOD;
            power[i + 1] = times(power[i], BASE);
        }

        int best = 0;
        for (int start = 1; start < n; start++) {
            int lo = 0, hi = n;                             // the common beginning has lo to hi letters
            while (lo < hi) {
                int mid = (lo + hi + 1) / 2;
                if (part(hash, power, start, mid) == part(hash, power, best, mid)) lo = mid;
                else hi = mid - 1;
            }
            if (lo < n && twice.charAt(start + lo) < twice.charAt(best + lo)) best = start;
        }
        System.out.println(twice.substring(best, best + n));
    }

    static final long MOD = (1L << 61) - 1;                 // a prime number
    static final long BASE = 1_170_330_612_840_275_413L;    // drawn at random once

    /** Fingerprint of the length letters that start at from. */
    static long part(long[] hash, long[] power, int from, int length) {
        long value = hash[from + length] - times(hash[from], power[length]);
        return value < 0 ? value + MOD : value;
    }

    /** a * b % MOD for 0 <= a, b < MOD, without overflow. */
    static long times(long a, long b) {
        long aHigh = a >> 31, aLow = a & 0x7fffffffL;
        long bHigh = b >> 31, bLow = b & 0x7fffffffL;
        long middle = aHigh * bLow + aLow * bHigh;
        long sum = 2 * aHigh * bHigh + (middle >> 30) + ((middle & 0x3fffffffL) << 31) + aLow * bLow;
        sum = (sum & MOD) + (sum >>> 61);
        return sum >= MOD ? sum - MOD : sum;
    }
}
```

The product of two numbers below 2^61 doesn't fit into a `long`. So `times` multiplies them in parts of 30 and 31 bits. It uses that 2^61 leaves the remainder 1 when divided by 2^61 − 1.

#### Time complexity

**O(n log n)** in every case. The hashes take O(n). Each place needs a binary search with at most 20 checks for n = 10^6, and each check computes two hashes. My laptop needed about 0.3 seconds for a million letters, random or equal.

#### Space complexity

**O(n)**: two arrays with 2n + 1 `long` values, about 32 MB for n = 10^6, and the doubled string.

#### The bridge to the next approach

> "This is fast enough. But it treats every place on its own, and it depends on a tiny bit of luck. Look at starts 0 and 3 again: they agree in five letters, and then 3 is better. This says something about the places behind them too. If I drop the first letter of both, I have starts 1 and 4, and they still differ at the same letter. So 1 is beaten by 4, 2 by 5, and so on. One comparison removes six places."

### Approach 4: Two candidates that jump (recommended)

#### What I say out loud

> "I keep two candidate places i and j, and k, the number of letters in which their rotations agree. At the first difference one of them loses. Then not only this place is out, but also the next k places behind it. So the loser jumps by k + 1. A long comparison is paid back by a long jump."

#### Intuition

In the picture, i = 0 and j = 3 agree in five letters. Then i has `b` and j has `a`:

```text
i = 0       a  a  b  a  a [b]
j = 3       a  a  b  a  a [a]          0 is beaten by 3

i + 1 = 1      a  b  a  a [b]
j + 1 = 4      a  b  a  a [a]          1 is beaten by 4

...
i + 5 = 5                 [b]
j + 5 = 8, that is place 1 [a]         5 is beaten by 1
```

Notice that the difference stays at the same letters. Only the common part in front of it gets shorter. So all six places 0 to 5 are out, and i jumps to 6.

A place may be beaten by a place that is itself beaten. This does no harm. This graph shows the comparisons of the whole run on `aabaaba`:

```mermaid title="aabaaba: an arrow leads from a beaten place to a better one"
flowchart LR
    P2["2: baabaaa"] --> P1["1: abaabaa"]
    P1 --> P0["0: aabaaba"]
    P0 --> P3["3: aabaaab"]
    P5["5: baaabaa"] --> P1
    P4["4: abaaaba"] --> P0
    P3 --> P6["6: aaabaab"]
```

Notice that each arrow leads to a strictly smaller rotation. So following the arrows can't go in a circle, and only place 6 has no arrow that leaves it. To keep the graph readable, it shows one arrow per place, although some places are beaten twice.

#### Algorithm

1. Start with i = 0, j = 1, k = 0.
2. While i, j and k are all smaller than n, compare the letters at (i + k) mod n and (j + k) mod n.
3. If they are equal, increase k.
4. If the letter of i is larger, set i = i + k + 1. If the letter of j is larger, set j = j + k + 1. If i = j now, increase j. Set k = 0.
5. The answer starts at the smaller one of i and j.

#### Why it is correct

**A jump removes only beaten places.** Suppose the rotations from i and j agree in k letters, and then i has the larger letter. Take any p from 0 to k. The rotations from i + p and j + p agree in k − p letters, and then come the same two different letters. So the rotation from i + p is larger than the one from j + p. It is not the smallest one. The same holds with i and j exchanged.

**Invariant:** all places before the larger candidate are beaten, except possibly the smaller candidate.

- At the start, the larger candidate is 1 and the smaller one is 0. There is no other place.
- Suppose the smaller candidate loses. Its places up to the end of the jump are beaten. If it stays behind the other candidate, the places between them were beaten already. If it lands on it or passes it, everything before its new place is beaten, except possibly the other candidate.
- Suppose the larger candidate loses. Then the places from it to the end of its jump are beaten, and the smaller candidate stays.
- If both are at the same place, all places before it are beaten. Moving j by one keeps this place as the smaller candidate.

**The end, case 1:** one candidate is n or more. Then every place of the string is beaten, except possibly the smaller candidate. A smallest rotation is never beaten. So it must be there.

**The end, case 2:** k = n. The rotations from i and j are the same text. Let d be the distance between i and j. Then turning the ring by d places changes nothing. So a place at or behind the larger candidate has the same text as the place d before it. I go back in steps of d until I land in front of the larger candidate, at the smaller one or behind it. There, only the smaller candidate is not beaten. So its text is the smallest.

**The 30-second version to say to the interviewer:**

> "Two candidates i and j agree in k letters, then i has the larger letter. If I shift both by p, up to k, they still differ at this letter. So all places from i to i + k are beaten, and i jumps by k + 1. In the end, all places but one are ruled out. Each comparison increases i + j + k by at least one, and this sum stays below 3n. So it's linear, with no extra memory."

#### Dry run

Example 2. One row is one comparison.

| i | j | k | Letters | What happens |
|---|---|---|---|---|
| 0 | 1 | 0 | `a`, `a` | equal, k grows |
| 0 | 1 | 1 | `a`, `b` | j loses: places 1 and 2 are out, j = 3 |
| 0 | 3 | 0 | `a`, `a` | equal |
| 0 | 3 | 1 | `a`, `a` | equal |
| 0 | 3 | 2 | `b`, `b` | equal |
| 0 | 3 | 3 | `a`, `a` | equal |
| 0 | 3 | 4 | `a`, `a` | equal |
| 0 | 3 | 5 | `b`, `a` | i loses: places 0 to 5 are out, i = 6 |
| 6 | 3 | 0 | `a`, `a` | equal |
| 6 | 3 | 1 | `a`, `a` | equal |
| 6 | 3 | 2 | `a`, `b` | j loses: j = 6. That is the place of i, so j = 7 |

Now j = 7 = n, and the loop stops. The smaller candidate is 6. It prints `aaabaab`.

Look at the row i = 0, j = 3, k = 5. The six letters that were read are paid back by a jump over six places.

#### Java code

```java title="Approach 4: two candidates that jump (recommended)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;

public class Main {
    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        String s = in.readLine().trim();
        int n = s.length();
        int i = 0, j = 1, k = 0;                            // two candidates, and how many letters agree
        while (i < n && j < n && k < n) {
            char x = s.charAt((i + k) % n), y = s.charAt((j + k) % n);
            if (x == y) {
                k++;
                continue;
            }
            if (x > y) i += k + 1;                          // the starts i to i + k are all beaten
            else j += k + 1;                                // the starts j to j + k are all beaten
            if (i == j) j++;
            k = 0;
        }
        int best = Math.min(i, j);
        System.out.println(s.substring(best) + s.substring(0, best));
    }
}
```

#### Time complexity

**O(n)** in the worst case. Look at the sum i + j + k. An equal pair increases k by 1. At a difference, a candidate moves by k + 1 while k falls back to 0, so the sum grows by 1. A meeting adds one more. So each comparison increases the sum by at least 1. The sum starts at 1, and before each comparison it is at most 3(n − 1), since all three are below n. So there are at most 3n − 3 comparisons.

Counted runs:

| Input | Letters | Comparisons |
|---|---|---|
| All equal | 1,000,000 | 1,000,000 |
| Random | 1,000,000 | 1,598,774 |
| A Fibonacci word | 832,040 | 1,664,064 |
| 500,000 `a`, one `b`, 499,999 `a` | 1,000,000 | 2,000,000 |

For all strings over `a` and `b` with 4 to 14 letters, the largest number was 3n − 6, for example 15 for `aaaabaa`. My laptop needed less than 0.1 seconds for a million letters, including the start of Java.

#### Space complexity

**O(1)** besides the string and the output: three numbers.

#### The bridge to the next approach

> "I'm done here: linear time and constant memory. There is another linear method, which cuts the doubled string into special blocks. It's shorter to write but harder to explain. I'd mention it if the interviewer asks about the theory."

### Alternative: Cut the doubled string into blocks (Duval)

#### What I say out loud

> "A **Lyndon word** is a word that is strictly smaller than each of its proper endings, for example `aab`. Every string can be cut into Lyndon words that never increase from left to right, and in only one way. If I cut `s + s` like this, the last block that starts inside the first copy is the smallest rotation."

#### Intuition

For Example 2:

```text
place       0  1  2  3  4  5  6  7  8  9 10 11 12 13
s + s       a  a  b  a  a  b  a  a  a  b  a  a  b  a
blocks     [a  a  b][a  a  b][a  a  a  b  a  a  b][a]
                              ^ last block that starts before place 7
```

Notice that the blocks get smaller: `aab`, `aab`, `aaabaab`, `a`. The third one has seven letters. It is a complete rotation.

#### Algorithm

This is Duval's algorithm. While i < n:

1. Remember i in `best`. The block grows from i. Compare letter j with letter k, where k starts at i and j one behind it.
2. If letter j is larger, the whole part from i to j is one block. Set k back to i.
3. If it is equal, the block seems to repeat. Move k along.
4. If it is smaller, or the string ends, the block of length j − k is finished. Move i over all its complete copies.

#### Why it is correct

I use two known facts without proving them here: the cut into non-increasing Lyndon words exists in exactly one way, and Duval's algorithm finds it, with equal neighbours in one round.

Let m be the smallest rotation. First suppose that s is not a repetition of a shorter word. Then m is strictly smaller than all other rotations, and such a word is a Lyndon word. If m starts at place 0, `s + s` is m twice, and both copies are cut off in the first round. Otherwise, there is a rest x in `s + s`, then m, then a rest y. Here x is an ending of m and y is a beginning of m, and neither is all of m.

- Cut x into its blocks. The last one is an ending of m, so it is larger than m. The blocks before it are at least as large.
- Cut y into its blocks. The first one is a beginning of m, so it is smaller than m.

Together, the blocks of x, m and the blocks of y never increase. There is only one such cut, so it is the one that the algorithm finds. The block m starts at a place before n and ends at n or behind it. So it is the last round, and `best` is its place.

If s is a word u repeated p times, take the smallest rotation m of u. In `s + s`, it appears 2p − 1 times in a row between two such rests (or 2p times without rests, if it starts at place 0). The algorithm takes all copies in one round, which starts before n and ends behind it. The answer is p times m, and it starts at the same place.

#### Dry run

Example 2.

| Round | Compared letters (j with k) | End of the round | New i |
|---|---|---|---|
| i = 0 | 1 with 0 equal, 2 with 1 larger, 3 with 0 equal, 4 with 1 equal, 5 with 2 equal, 6 with 3 equal, 7 with 4 equal | 8 with 5: `a` is smaller than `b`. Block length 3 | 0 + 3 + 3 = 6 |
| i = 6 | 7 with 6 equal, 8 with 7 equal, 9 with 8 larger, 10 with 6 equal, 11 with 7 equal, 12 with 8 larger, 13 with 6 equal | the string ends, j = 14, k = 7. Block length 7 | 6 + 7 = 13 |

`best` is 6, and it prints `aaabaab`.

#### Java code

```java title="Alternative: cut the doubled string into blocks (Duval)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;

public class Main {
    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        String s = in.readLine().trim();
        int n = s.length();
        String twice = s + s;
        int best = 0, i = 0;                                // everything before i is already split into blocks
        while (i < n) {
            best = i;
            int j = i + 1, k = i;                           // letter j is compared with letter k
            while (j < 2 * n && twice.charAt(k) <= twice.charAt(j)) {
                if (twice.charAt(k) < twice.charAt(j)) k = i;   // everything so far is one block
                else k++;                                       // the block repeats
                j++;
            }
            while (i <= k) i += j - k;                      // cut off the finished blocks of length j - k
        }
        System.out.println(twice.substring(best, best + n));
    }
}
```

#### Time complexity

**O(n)**. In a round that cuts off c blocks of length b, j reads at most one more incomplete block behind them. So the number of letters read in this round is less than (c + 1) · b, at most twice the number of letters that are cut off. The last round may read to the end of the doubled string. In the counted runs, there were between 2,000,000 and 2,500,000 steps for a million letters, and 2,496,105 for the Fibonacci word.

#### Space complexity

**O(n)** for the doubled string. With remainders, as in Approach 4, it would be O(1).

## 5. Comparison table

n = number of letters. Only Approach 3 depends on chance: its hashes can collide, with a very small probability.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Build every rotation | O(n²) | O(n²) | O(n) |
| 2. Compare inside the string | O(n) for random letters | O(n²) | O(1) |
| 3. Fingerprints and binary search | O(n log n) | O(n log n) | O(n) |
| 4. Two candidates that jump | O(n) | O(n) | O(1) |
| Alternative: blocks (Duval) | O(n) | O(n) | O(n) |

The input and the output are not counted.

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Build every rotation | Three lines, hard to get wrong | Copies n² letters | As a check for short strings |
| 2. Compare inside the string | Very short, no memory | Breaks down for equal or repeating letters | If the letters are known to be random |
| 3. Fingerprints and binary search | Compares any two places quickly, in any order | Memory, long code, tiny chance of an error | If you need to compare many pieces, not only find the smallest |
| 4. Two candidates that jump | Fast, no memory, short | The jump needs a proof | The answer in an interview |
| Alternative: blocks (Duval) | Also gives the cut into Lyndon words | Needs theory that few people know | If the blocks themselves are asked for |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 4. Start with Approach 2 and say why equal letters are its bad case. Then ask what a long comparison tells you. That leads to the jump.

**Is it optimal?** Yes, up to a constant factor. In the worst case, a correct program must look at essentially every letter, because a single changed letter can change the answer. So Ω(n) is a lower bound.

**When another one is better in practice:** for short strings, such as names of a ring of ten beads, Approach 1 is good enough, and everyone can read it. If your program already has hashes for other questions, Approach 3 costs only a few more lines.

**Where to stop:** after Approach 4. If you know Duval's algorithm, mention it in one sentence. Without the theory behind it, it looks like a trick.

## 7. Interview script: code it and test it

### What I say while coding

> "i and j are places, k is a length. All three start again or grow, and the loop needs all three to stay below n."

> "I take the remainder in both accesses. The candidates are below n and so is k, so the sum is below 2n."

> "The letters differ. The larger one loses, and its candidate jumps by k + 1, not by k, because the place itself is out too."

> "If both land on the same place, they'd agree in all n letters, and I'd stop too early. So I move j by one."

> "At the end I take the smaller candidate. The other one may already be outside of the string."

### Testing out loud

**A normal case, Example 1, `acab`:** 0 against 1: `a` beats `c`, so j = 2. 0 against 2: `a` and `a`, then `c` against `b`. i loses with k = 1 and jumps to 2. That is where j stands, so j = 3. 2 against 3: `a` beats `b`, j = 4. The loop ends, and place 2 gives `abac`. Correct.

**One letter, `z`:** j = 1 is not below n = 1, so the loop doesn't run. It prints `z`. Correct.

**All equal, `aaaaa`:** k grows from 0 to 5, and the loop ends with i = 0, j = 1. It prints `aaaaa` after 5 comparisons. Correct.

**A repeating string, `baba`:** i loses at once and jumps to 1, and j moves to 2. 1 against 2: j loses, j = 3. Now 1 and 3 agree in all four letters, so k = 4 ends the loop. It prints `abab`. Correct.

**Already the answer, `abcde`:** j loses four times: 2, 3, 4, 5. It prints `abcde`. Correct.

**The answer starts at the last letter, `abca`:** j loses twice and stands at 3. 0 against 3: `a` and `a`, then `b` against `a`. i jumps to 2. `c` against `a`: i jumps to 3, and j moves to 4. It prints `aabc`. Correct.

**Falling letters, `edcba`:** i loses four times, and j moves on each time. At the end, i = 4 and j = 5. It prints `aedcb`. Correct.

**Official tests:** all programs on this page pass the 12 CSES tests stored with this site. The longest of them has 100 letters. So I also compared the programs with a sorted list of all rotations, for all strings over `ab` up to 11 letters, over `abc` up to 7 letters, and for random strings. Approach 4 and the alternative also ran on strings of a million letters with known answers, Approach 3 on 200,000 letters.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 3 min | Dictionary order, the string itself counts, equal rotations |
| Two slow ways | 6 min | Build all, compare in place, the bad case with equal letters |
| Find the jump | 10 min | Draw two rotations that agree in k letters, shift both |
| Proof | 6 min | What is beaten, what is left at the end |
| Code | 6 min | One loop with three numbers |
| Test | 5 min | `acab`, `baba`, one letter |
| Challenges and follow-ups | 8 min | Why linear, periodic strings |
| Reserve | 1 min | |

**Where the time should go:** into the drawing with the shifted rotations. The code is ten lines long, but nobody believes it without the drawing.

**If you get stuck:**

1. Write Approach 2 and run it by hand on `aabaaba`. Look for work that you do twice.
2. If the jump doesn't come, offer hashing with binary search. It is a correct plan with O(n log n), and it fits into the time limit.
3. If you are unsure about the special cases, try `baba` and `cba`. They cover equal rotations and candidates that meet.

## 9. Interviewer challenges

### About the jump

#### You jump over places that you never looked at. How can you be sure that none of them is the answer?

**What they are testing:** whether you can prove the main step.

**How to reason:** give for each skipped place another place that is better.

**What I say:** "Say i loses against j after k equal letters. For a skipped place i + p, I name the place j + p. Both rotations are the old ones without the first p letters. So they first agree, and then comes the same difference, with the larger letter on the side of i + p. So j + p is better than i + p. I don't say that j + p is the answer. I only say that i + p isn't."

**Nuance:** this needs p ≤ k. For p = k + 1, the difference itself would be cut off, and I know nothing. That's why the jump is exactly k + 1 places long.

#### Could a place that is still possible be behind the larger candidate when the loop ends with k = n?

**What they are testing:** whether you thought about repeating strings.

**How to reason:** what does it mean that two different places give the same text?

**What I say:** "Yes, but it can't give a new text. If the rotations from i and j are equal, the ring looks the same after a turn by j − i. So every place behind has a twin further in front, with the same text. The twins in front are all beaten, except for the smaller candidate."

**Nuance:** if the task asked for all places that give the smallest text, I'd continue from here: they are the smaller candidate plus multiples of the shortest such distance.

### About other ideas

#### Why not take the smallest suffix of the string as the starting place?

**What they are testing:** whether you see the difference between a suffix and a rotation.

**How to reason:** a suffix ends, a rotation goes on at the front. Look for a small counterexample.

**What I say:** "For `baa`, the smallest suffix is `a`, because a shorter word comes before a longer one with the same beginning. The rotation from there is `aba`. But the best rotation is `aab`, from place 1. Inside `s + s`, this problem is gone for places in the first copy, because each of them has at least n letters behind it."

**Nuance:** so sorting all suffixes of `s + s` also works, with a suffix array, as in [[cses-finding-patterns|Finding Patterns]]. That does far more than this task needs.

#### Is the hashing solution correct?

**What they are testing:** whether you are honest about probability.

**How to reason:** separate "always" from "with high probability", and count the checks.

**What I say:** "It can fail if two different pieces get the same hash. With a prime of about 2.3 · 10^18 and a base that the input doesn't know, the chance over all checks is below 10^−5. But my base is a constant in the program. Someone who reads the program could construct a bad input. In a real system, I'd draw the base at the start of the program, or check the final result."

**Nuance:** with a modulus of about 10^9, the same estimate gives no useful bound: 2 · 10^7 checks times 10^6 / 10^9 is far above 1.

## 10. Follow-up questions the interviewer might ask

**"Are two strings rotations of each other?"**
Compute the smallest rotation of both and compare them, O(n) time. Or search one string in the other one written twice, with [[cses-string-matching|KMP]], also O(n) time and O(n) space.

**"Find the largest rotation."**
Exchange the two cases: the candidate with the smaller letter loses. The proof is the same. O(n) time and O(1) space.

**"Group a list of ring words that are equal up to rotation."**
Use the smallest rotation as a key in a `HashMap`. With L letters in total, it takes O(L) expected time, assuming hash codes spread well, and O(L) space.

**"How many different rotations does the string have?"**
It is the length of the shortest word whose repetition gives the string, or n if there is none. With the Z function or the prefix function it takes O(n) time and space, see [[cses-finding-periods|Finding Periods]].

**"The ring can be read in both directions."**
Compute the smallest rotation of the string and of the reversed string, and take the smaller one. O(n) time, O(n) space for the reversed copy.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Starting at the first smallest letter.** For `aba`, that gives `aba` instead of `aab`. The smallest letter may appear many times, and what follows decides.
- **Using the smallest suffix.** For `baa` it gives `aba` instead of `aab`, as shown in section 9.
- **Believing that Approach 2 is fast because random tests are fast.** A million random letters need about a million comparisons. A million equal letters need about 10^12.
- **Counting only the jumps.** One jump can follow a comparison of n letters. The bound comes from the sum i + j + k, not from the number of jumps.

### Implementation mistakes

> [!MISTAKE] Forgetting to separate the candidates when they meet
> Without `if (i == j) j++`, both candidates stand at the same place. They agree in all n letters, and the loop ends. For `cba`, the program prints `bac` instead of `acb` (verified). Both examples of this page are still right.

- **Jumping by k instead of k + 1.** If the first letters already differ, k is 0 and nobody moves. The program doesn't end for `acab` (verified: stopped after 6 seconds).
- **Leaving out the condition k < n.** For `baba`, k grows until the `int` overflows, and the program ends with a `StringIndexOutOfBoundsException` (verified). `acab` still works.
- **Forgetting the remainder.** For `aabaaba`, the access behind the last letter throws a `StringIndexOutOfBoundsException` (verified). `acab` doesn't show the mistake for the second candidate.
- **Building the rotation with `+=` letter by letter.** Each step copies the string so far, which is n² copying again. Two calls of `substring` are enough.
- **In the hashing solution: multiplying two `long` values directly.** The product of two 61-bit numbers overflows, and the remainder is wrong.

## 12. Pattern recognition

**The pattern:** two candidates run a race. When one of them loses after k equal steps, the same argument shifted by 1, 2, …, k removes a whole block of candidates. Long comparisons are paid by long jumps.

**Signals in the problem statement:**

- "Rotation" or "circular", and only the best one is wanted.
- Dictionary order between pieces of the same string.
- A length of 10^6, so that n log n is the upper limit.
- The bad inputs repeat themselves.

**Related problems in this list:**

- [[cses-string-matching|String Matching]]: also learns from a partial match instead of starting again.
- [[cses-string-functions|String Functions]]: common beginnings of a string and its suffixes, with a window that only moves right.
- [[cses-finding-periods|Finding Periods]]: strings that repeat themselves.
- [[cses-finding-patterns|Finding Patterns]]: puts all suffixes in order, not only the first one.
- [[cses-minimal-grid-path|Minimal Grid Path]]: another "smallest string", where many candidates are kept at the same time.

**Takeaway:** when a comparison fails late, ask what it says about the places next to it.

## 13. 60-second revision card

**Key insight:** if the rotations from i and j agree in k letters and then i has the larger letter, the places i to i + k are all beaten.

**Invariant:** all places before the larger candidate are beaten, except possibly the smaller candidate.

**Complexity:** O(n) time, at most 3n − 3 comparisons, O(1) extra space.

**Code skeleton:**

```java title="Minimal Rotation with two candidates"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;

public class Main {
    public static void main(String[] args) throws IOException {
        String s = new BufferedReader(new InputStreamReader(System.in)).readLine().trim();
        int n = s.length(), i = 0, j = 1, k = 0;
        while (i < n && j < n && k < n) {
            char x = s.charAt((i + k) % n), y = s.charAt((j + k) % n);
            if (x == y) {
                k++;
            } else {
                if (x > y) i += k + 1;
                else j += k + 1;
                if (i == j) j++;
                k = 0;
            }
        }
        int best = Math.min(i, j);
        System.out.println(s.substring(best) + s.substring(0, best));
    }
}
```

**Main traps:**

- Jump by k + 1, not by k.
- Move j if the candidates meet.
- Stop at k = n, or repeating strings never end.
- Take the smaller candidate at the end.

**What to say in one breath:** "I keep two starting places and count in how many letters they agree. At the first difference, the one with the larger letter loses, and so do the next k places behind it, because shifting both rotations keeps the difference. So it jumps by k + 1. Each comparison moves i + j + k forward, so it's linear. If all n letters agree, the string repeats, and I can stop."
