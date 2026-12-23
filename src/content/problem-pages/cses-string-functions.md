---
problemId: cses-string-functions
title: String Functions
source: cses
sourceUrl: https://cses.fi/problemset/task/2107
difficulty: hard
patterns: [strings, z-function, prefix-function, rolling-hash]
relatedLessons: [a1-strings-stringbuilder, a2-array-string-traversal, a3-binary-search, a2-hashing, a1-time-complexity, a14-deriving-optimization]
companies: []
timeToSolve: 45
---

## 1. Problem restatement

You get a string of n letters. Its places are counted from 1. For every place i, compute two numbers:

- z(i): start at place i and read to the right. How many letters agree with the beginning of the string? By definition, z(1) = 0.
- π(i): look at the pieces that end at place i. How long is the longest one that is also a beginning of the string? It may have at most i − 1 letters.

Print all values of z in the first line and all values of π in the second line.

**Example 1** (the CSES example)

- Input: `abaabca`
- Output: `0 0 1 2 0 0 1` and `0 0 1 1 2 0 1`
- Why, for two of the values: from place 4 on, the string reads `abca`. It agrees with the beginning `abaa` for 2 letters, so z(4) = 2. At place 5 the string so far is `abaab`. It ends with `ab`, which is also its beginning, so π(5) = 2.

**Example 2** (an extra example)

- Input: `aabaabaaab`
- Output: `0 1 0 5 1 0 2 3 1 0` and `0 1 0 1 2 3 4 5 2 3`
- Why, for two of the values: from place 4 on, `aabaaab` agrees with `aabaaba` for 5 letters, so z(4) = 5. The beginning `aabaa` ends at place 8, so π(8) = 5.

**What the problem statement guarantees**

- 1 ≤ n ≤ 10^6.
- Each character is one of the letters a–z.
- Time limit: 1 second (memory limit 512 MB).

## 2. Practice first: try it before reading on

If you have not solved this yet, stop here and try. Both definitions are easy to turn into slow programs. The task is to use earlier values for the later ones.

**How to practise**

1. Set a timer for 45 minutes and talk out loud.
2. Compute both lines for `aabaabaaab` by hand. Write the places above the letters.
3. You know that places 4 to 8 look like places 1 to 5. Which z values can you now write down without looking at the letters? Where do you have to be careful?
4. For π: you know π(8) = 5. What can π(9) be at most? Which smaller values are possible?
5. Test with both examples, with one letter, and with equal letters.

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> For z, remember the piece that agrees with the beginning and reaches farthest to the right. Inside of it, you are reading a copy of the beginning, and you have been there before. For π, a piece that ends at place i + 1 is a piece that ends at place i, plus one letter.

> [!HINT] Hint 2: the kind of tool you need
> For z, keep the borders l and r of that farthest piece. A place inside of it can take over the value from the matching place in the beginning, but not beyond r. For π, keep the current length k. If the next letter doesn't fit, the next candidate is the π value that belongs to the first k letters.

> [!HINT] Hint 3: almost the whole plan
> Count from 0 now. For z: if i < r, start with min(r − i, z[i − l]), otherwise with 0. Then compare further letters and count. If i + z[i] > r, set l = i and r = i + z[i]. For π: start with k = pi[i − 1]. While k > 0 and s[i] differs from s[k], set k = pi[k − 1]. If they are equal now, add 1. Store k. Both loops are linear, because r and k can only grow by as much as you compare.

**Check yourself before revealing the walkthrough**

- [ ] Example 1 and Example 2 are right
- [ ] z(1) is 0, not n
- [ ] `aaaa` gives `0 3 2 1` and `0 1 2 3`
- [ ] One letter gives `0` and `0`
- [ ] A million equal letters finish within a second
- [ ] I can explain why the minimum is needed in the z loop

## 3. Interview script: understand the problem (≈4 min)

**Me:** Two numbers per place. Let me say them back in my words. z looks forward: how far does the string from here on agree with its beginning? π looks backward: which beginning ends here?

**Interviewer:** Yes. Why does π have the limit i − 1?

**Me:** Because the first i letters always end at place i. Without the limit, π(i) would always be i. In the same way, z(1) would be n, and the statement sets it to 0.

**Interviewer:** May the pieces overlap with the beginning?

**Me:** I see nothing against it. In `aaaa`, from place 2 on there are three letters that agree with the first three. So z(2) = 3, and the two pieces share places 2 and 3. Let me do Example 2 by hand:

```text
place         1 2 3 4 5 6 7 8 9 10
letter        a a b a a b a a a b
from 4 on           a a b a a a b
beginning           a a b a a b a       5 letters agree, then a and b
from 7 on                 a a a b
beginning                 a a b a       2 letters agree
```

**Me:** So z(4) = 5 and z(7) = 2. The piece from 7 lies completely inside the places 4 to 8, plus something. I have the feeling that I read the same letters again.

**Interviewer:** Keep that thought. What about the output?

**Me:** Two lines with n numbers each. For a million letters, that's up to 14 million characters. So I collect them in one `StringBuilder`.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| n ≤ 10^6 | Comparing letter by letter for each place can cost n² / 2 = 5 · 10^11 steps for z, and even more for π. I need about n steps for each. |
| z(1) = 0 | The loop starts with the second place, and the array keeps its 0. |
| The length for π(i) is at most i − 1 | The whole beginning up to i is excluded. π(1) = 0. |
| Places are counted from 1 | In Java, place i is index i − 1. |
| Time limit 1 s | Two linear passes and fast output. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| The piece and the beginning may overlap | z(2) can be n − 1. No limit other than the end of the string. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| Both functions must be printed, z first | I can't choose the easier one. |
| A space at the end of a line is accepted | Judges usually ignore it. I would ask if the format were strict. |

### Edge cases I will keep in mind

- One letter: two lines with a single 0.
- All letters different: only zeros.
- All letters equal: the largest values, and every piece overlaps with the beginning.
- Equal letters with a different last one: `aaab`.
- A repeated block: `abab`.

## 4. Think out loud: from first idea to best solution

> "The definitions give me slow programs. For z, 'how many letters agree' has a yes-or-no structure: if 5 agree, then 4 agree as well. So I could search the number, if I can compare pieces quickly. For π that doesn't work, but maybe I can get π from z. And then there is the idea from the example: inside a copy of the beginning, the answers are copies too."

### Approach 1: Both definitions, letter by letter (too slow)

#### What I say out loud

> "For z, I start at each place and count letters until the first difference. For π, I try the lengths from long to short, and take the first one for which the piece is a beginning."

#### Intuition

This follows the statement word for word. It is a good reference to test the fast version.

#### Algorithm

1. For each index i ≥ 1: compare `s[0]` with `s[i]`, `s[1]` with `s[i + 1]`, and so on. The number of agreeing letters is `z[i]`.
2. For each index `end` ≥ 1: for `length` from `end` down to 1, check whether the last `length` letters up to `end` are the first `length` letters. The first length that works is `pi[end]`. If none works, it is 0.

#### Why it is correct

For z, agreement ends at the first difference, so the count is the largest possible length. For π, all allowed lengths are tried from long to short, so the first hit is the longest one. Index `end` is place `end` + 1, so the largest allowed length is `end`.

#### Dry run

Example 2, `aabaabaaab`. The first table shows z:

| Place | Letters that agree | z |
|---|---|---|
| 2 | a, then b against a | 1 |
| 3 | none, b against a | 0 |
| 4 | a a b a a, then a against b | 5 |
| 5 | a, then b against a | 1 |
| 6 | none | 0 |
| 7 | a a, then a against b | 2 |
| 8 | a a b, then the string ends | 3 |
| 9 | a, then b against a | 1 |
| 10 | none | 0 |

For π, three places in detail. The number after a length says how many letters agreed:

| Place | Lengths that are tried | π |
|---|---|---|
| 3 | 2 (1 letter), 1 (0 letters) | 0 |
| 8 | 7 (1), 6 (0), 5 (all) | 5 |
| 9 | 8 (1), 7 (0), 6 (5), 5 (1), 4 (0), 3 (2), 2 (all) | 2 |

All together, z took 21 comparisons and π took 69.

#### Java code

```java title="Approach 1: both definitions, letter by letter (only for small inputs)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;

public class Main {
    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        char[] s = in.readLine().toCharArray();
        int n = s.length;
        int[] z = new int[n], pi = new int[n];              // place i of the statement is index i - 1
        for (int i = 1; i < n; i++) {
            while (i + z[i] < n && s[z[i]] == s[i + z[i]]) z[i]++;
        }
        for (int end = 1; end < n; end++) {
            int length = end;                               // at most: everything except the first letter
            while (length > 0 && !isPrefix(s, end - length + 1, length)) length--;
            pi[end] = length;
        }
        StringBuilder out = new StringBuilder();
        for (int v : z) out.append(v).append(' ');
        out.append('\n');
        for (int v : pi) out.append(v).append(' ');
        System.out.println(out);
    }

    /** Do the length letters from start on agree with the beginning of s? */
    static boolean isPrefix(char[] s, int start, int length) {
        for (int k = 0; k < length; k++) if (s[k] != s[start + k]) return false;
        return true;
    }
}
```

#### Time complexity

- **z: O(n²)** in the worst case. For equal letters, place i needs all n − i + 1 letters.
- **π: O(n³)** in the worst case: n places, up to n lengths, up to n letters each. This is not only a rough upper bound. For 1000 times `a`, then `b`, then 999 times `a` I counted 501,499,000 comparisons for n = 2000. That is about n³ / 16.

For equal letters alone, π is cheaper: the first length works at once.

For n = 10^6 both are hopeless. Already z alone would take about 5 · 10^11 comparisons, more than an hour at a rough 10^8 per second.

#### Space complexity

**O(n)** for the two arrays of results. Besides them, only a few variables.

#### The bridge to the next approach

> "For z, I compare the same letters again and again. The number of agreeing letters is found by the question 'do the first L letters agree?'. The answer is yes up to some L and no from then on. So I can search L by halving, if one question costs constant time. Hashes can do that.
>
> For π, the lengths don't behave like this. At place 8, length 5 works, 4 doesn't, 3 doesn't, 2 works. So halving would go wrong. But every piece that ends at a place has started somewhere. If I know z for all starts, I know how far each one reaches."

### Approach 2: Binary search with hashes, and π from z

#### What I say out loud

> "With hashes of all beginnings I can compare any two pieces in constant time. So I find each z value by binary search. For π, I go through the starts from left to right. A start i with the value z covers z places. Each place gets its π value from the first start that covers it, because the earliest start gives the longest piece."

#### Intuition

**Binary search for z.** For place 4 of Example 2, the possible values are 0 to 7. I ask: do 4 letters agree? Yes. 6? No. 5? Yes. So it is 5. This is [[a3-binary-search|binary search]], and it needs only about log₂ n questions per place. The hash is the one from [[cses-string-matching|String Matching]]: letters are digits in a large random base, modulo the prime 2^61 − 1.

**π from z.** Draw a bar for each start, as long as its z value:

```text
place        1 2 3 4 5 6 7 8 9 10
letter       a a b a a b a a a b
start 2        =                       z = 1
start 4            = = = = =           z = 5
start 5              =                 z = 1
start 7                  = =           z = 2
start 8                    = = =       z = 3
start 9                      =         z = 1

pi           0 1 0 1 2 3 4 5 2 3
```

Take place 8. It is covered by the starts 4, 7 and 8. The pieces from there to place 8 have 5, 2 and 1 letters. All of them are beginnings of the string. The longest one belongs to the earliest start. So π(8) = 5.

#### Algorithm

1. Compute the hash of every beginning, and all powers of the base.
2. For each i ≥ 1, search the largest L for which the hash of the L letters from i on is equal to the hash of the first L letters. This is `z[i]`.
3. Keep `end`, the first place that has no π value yet. For each start i from left to right: for all places from max(`end`, i) to i + `z[i]` − 1, set `pi = place - i + 1`, and move `end` behind them.
4. Places that are never covered keep π = 0.

#### Why it is correct

**z.** If L letters agree, then every shorter length agrees too. So the answers are "yes" up to z(i) and "no" from there on, and the search finds the last "yes".

**π.** Let a piece begin at i > 1 and end at place e. It has e − i + 1 letters. It is a beginning of the string exactly if at least that many letters agree from i on, so if i + z(i) − 1 ≥ e. In the picture: if the bar of i covers e. The longest such piece has the smallest i. The program goes through the starts from left to right and fills only places that have no value yet. So each place gets its value from the smallest i that covers it. As the filled places of a start always go on from `end`, no place is visited twice.

**The hash can be wrong, but it's very unlikely.** A comparison of two different pieces with L letters goes wrong for at most L − 1 bases. There are at most 20 questions for each place. In total that is fewer than 20 · n² / 2 = 10^13 bad bases, out of 2^60 ≈ 1.15 · 10^18 values. If all were equally likely, the chance of an error would be below 10^-5. (`java.util.Random` can't produce all of them, but nobody who writes an input knows the base.)

#### Dry run

Example 2. In "4..7", the first number is known to agree, and nothing above the second one is possible.

| Place | Questions | z |
|---|---|---|
| 2 | 0..9: 5? no. 0..4: 2? no. 0..1: 1? yes | 1 |
| 3 | 0..8: 4? no. 0..3: 2? no. 0..1: 1? no | 0 |
| 4 | 0..7: 4? yes. 4..7: 6? no. 4..5: 5? yes | 5 |
| 5 | 0..6: 3? no. 0..2: 1? yes. 1..2: 2? no | 1 |
| 6 | 0..5: 3? no. 0..2: 1? no | 0 |
| 7 | 0..4: 2? yes. 2..4: 3? no | 2 |
| 8 | 0..3: 2? yes. 2..3: 3? yes | 3 |
| 9 | 0..2: 1? yes. 1..2: 2? no | 1 |
| 10 | 0..1: 1? no | 0 |

Then π:

| Start | Reaches place | Places it fills | Values |
|---|---|---|---|
| 2 | 2 | 2 | 1 |
| 4 | 8 | 4 to 8 | 1 2 3 4 5 |
| 8 | 10 | 9 to 10 | 2 3 |

The starts 5, 7 and 9 reach nothing new. Place 3 is never covered, so π(3) = 0.

#### Java code

```java title="Approach 2: binary search with hashes, and pi from z"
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

        int[] z = new int[n], pi = new int[n];              // place i of the statement is index i - 1
        for (int i = 1; i < n; i++) {
            int low = 0, high = n - i;                      // low letters agree for sure, more than high don't
            while (low < high) {
                int mid = (low + high + 1) / 2;
                long piece = (hash[i + mid] + P - times(hash[i], power[mid])) % P;
                if (piece == hash[mid]) low = mid;
                else high = mid - 1;
            }
            z[i] = low;
        }
        int end = 1;                                        // the first place that has no pi value yet
        for (int i = 1; i < n; i++) {
            for (end = Math.max(end, i); end < i + z[i]; end++) pi[end] = end - i + 1;
        }
        StringBuilder out = new StringBuilder();
        for (int v : z) out.append(v).append(' ');
        out.append('\n');
        for (int v : pi) out.append(v).append(' ');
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

**O(n log n)** in the worst case. Each z value takes at most about log₂ n ≈ 20 questions. For a million equal letters I counted 18,951,425 questions. The π part is O(n): `end` only moves to the right. The run took about 0.2 seconds on my laptop, including the start of the JVM.

#### Space complexity

**O(n)**: two `long` arrays and two `int` arrays, about 24 MB for n = 10^6.

#### The bridge to the next approach

> "This is fast enough. But it treats each place as if I knew nothing. When I'm at place 7, I already know that the places 4 to 8 look like the places 1 to 5. So place 7 looks like place 4, and I know z(4). And for π, I can use the value at the place before, without z at all. So both functions can live from their own earlier values."

### Approach 3: Two linear scans (recommended)

#### What I say out loud

> "For z, I keep the piece that agrees with the beginning and reaches farthest to the right. Inside of it I copy the z value from the matching place at the beginning. The copy is only valid up to the end of the piece, so I take a minimum. After that I compare new letters. For π, I extend the longest piece from the place before. If the letter doesn't fit, I fall back to the next shorter candidate, which is a π value again."

#### Intuition

**z: a window that is a copy of the beginning.** After place 4 of Example 2, I know this:

```text
place        1 2 3 4 5 6 7 8 9 10
letter       a a b a a b a a a b
window            [a a b a a]         places 4..8 = places 1..5
same as           [1 2 3 4 5]

place 5  looks like place 2:  z(2) = 1, and 4 places are left:  1
place 6  looks like place 3:  z(3) = 0, and 3 places are left:  0
place 7  looks like place 4:  z(4) = 5, but only 2 are left:    2 so far
place 8  looks like place 5:  z(5) = 1, and 1 is left:          1 so far
```

Look at place 7. Its copy is place 4 with the value 5. But the window says nothing about place 9. So I may only take over 2. After that I compare real letters. At place 7 the next letter doesn't fit. At place 8 two more letters fit, and z(8) = 3.

There are three cases:

```mermaid title="How z(i) is found; r is the first index behind the window"
flowchart TD
    A{"Is i inside the window?"} -->|no| B["start with 0, compare from i on"]
    A -->|yes| C{"Does the copied value end before r?"}
    C -->|yes| D["take the copy; one comparison confirms the end"]
    C -->|"no, it reaches r"| E["start with r - i, compare from r on"]
    B --> F["if the piece reaches beyond r: it is the new window"]
    E --> F
```

Notice that letters before r are never compared again in the two cases with "compare from": the comparison starts at r, or at i when i is not before r.

**π: extend, or fall back.** Let k = π(i − 1). Then the last k letters before place i are the first k letters of the string. If the new letter is equal to letter k + 1, the piece grows. If not, I need the next shorter piece that ends at i − 1 and is a beginning. It lies inside the first k letters, at their end. So its length is π(k).

At place 9 of Example 2, k = 5 and the new letter is `a`:

```text
5 letters: a a b a a   next in the string: b     a doesn't fit
2 letters: a a         next in the string: b     a doesn't fit
1 letter:  a           next in the string: a     fits: pi(9) = 2
```

[[cses-finding-borders|Finding Borders]] proves in detail that this chain skips no candidate.

#### Algorithm

All indices from 0 here. Index i is place i + 1.

*z:*
1. `l = r = 0`. The window is s[l..r−1], and it is empty at the start.
2. For i from 1: if i < r, set `z[i] = min(r - i, z[i - l])`.
3. While the letter `s[z[i]]` is equal to `s[i + z[i]]`, add 1 to `z[i]`.
4. If i + `z[i]` > r, the new window is l = i, r = i + `z[i]`.

*π:*
1. For i from 1: k = `pi[i - 1]`.
2. While k > 0 and `s[i]` differs from `s[k]`, set `k = pi[k - 1]`.
3. If they are equal now, add 1 to k. Store `pi[i] = k`.

#### Why it is correct

**z.** *Invariant:* s[l..r−1] is equal to the first r − l letters, and no earlier start reaches beyond r.

Take an index i < r. The letters from i to r − 1 are equal to the letters from i − l to r − l − 1. Let c = `z[i - l]`.

- If c < r − i, then c letters agree from i − l on, and the next one doesn't. All of these letters are inside the copy. So the same is true from i on: `z[i]` = c.
- If c ≥ r − i, then the letters from i to r − 1 all agree with the beginning. Nothing is known about index r. So r − i is a safe start value, and the loop compares the rest.

In both cases, min(r − i, c) letters really agree. The loop then finds the first difference by looking at letters. So `z[i]` is exact.

**π.** *Invariant:* `pi[0..i-1]` are right. A piece of length L ≥ 1 that ends at index i and is a beginning becomes, without its last letter, such a piece for index i − 1, or it becomes empty. The candidates for index i − 1 are `pi[i - 1]`, then the longest shorter one, and so on. Each one is found by `pi[k - 1]`, the value that belongs to the first k letters. The loop tries them from long to short, and takes the first one that is followed by `s[i]`. So it finds the longest L.

**The 30-second version to say to the interviewer:**

> "For z, I keep the matching piece that reaches farthest right. A place inside of it looks like a place near the beginning, so I copy that value, cut off at the end of the piece. If the copy ends before, it's final. If not, I compare on from there, and each success moves the right end. So there are at most n successes. For π, the best piece at the place before either grows by one letter or falls back to its own π value. It grows at most n times, so it falls back at most n times."

#### Dry run

**z for Example 2.** The window is given in places, before the step.

| Place | Letter | Window | Start value | z | What happened |
|---|---|---|---|---|---|
| 2 | a | – | 0 | 1 | one letter agrees; window 2..2 |
| 3 | b | 2..2 | 0 | 0 | outside the window; b against a |
| 4 | a | 2..2 | 0 | 5 | five letters agree; window 4..8 |
| 5 | a | 4..8 | min(4, z(2) = 1) = 1 | 1 | copy |
| 6 | b | 4..8 | min(3, z(3) = 0) = 0 | 0 | copy |
| 7 | a | 4..8 | min(2, z(4) = 5) = 2 | 2 | cut at the window's end; the next letter doesn't fit |
| 8 | a | 4..8 | min(1, z(5) = 1) = 1 | 3 | two new letters agree; window 8..10 |
| 9 | a | 8..10 | min(2, z(2) = 1) = 1 | 1 | copy |
| 10 | b | 8..10 | min(1, z(3) = 0) = 0 | 0 | copy |

There were only 8 successful comparisons: one at place 2, five at place 4 and two at place 8.

**π for Example 2:**

| Place | Letter | k before | Fallbacks | π |
|---|---|---|---|---|
| 2 | a | 0 | – | 1 |
| 3 | b | 1 | 1 → 0 | 0 |
| 4 | a | 0 | – | 1 |
| 5 | a | 1 | – | 2 |
| 6 | b | 2 | – | 3 |
| 7 | a | 3 | – | 4 |
| 8 | a | 4 | – | 5 |
| 9 | a | 5 | 5 → 2 → 1 | 2 |
| 10 | b | 2 | – | 3 |

#### Java code

```java title="Approach 3: two linear scans (recommended)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;

public class Main {
    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        char[] s = in.readLine().toCharArray();
        int[] z = zFunction(s), pi = prefixFunction(s);
        StringBuilder out = new StringBuilder();
        for (int v : z) out.append(v).append(' ');
        out.append('\n');
        for (int v : pi) out.append(v).append(' ');
        System.out.println(out);
    }

    /** z[i] = how many letters from index i on agree with the beginning of s. */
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

    /** pi[i] = longest beginning of s that ends at index i and is not s[0..i] itself. */
    static int[] prefixFunction(char[] s) {
        int[] pi = new int[s.length];
        for (int i = 1; i < s.length; i++) {
            int k = pi[i - 1];                              // the longest one that may be extended
            while (k > 0 && s[i] != s[k]) k = pi[k - 1];    // the next shorter one
            if (s[i] == s[k]) k++;
            pi[i] = k;
        }
        return pi;
    }
}
```

#### Time complexity

**O(n)** in the worst case, for both functions.

- *z:* each successful comparison is about an index at or behind r, and it moves r one place to the right. r never moves back. So there are fewer than n successes. Each i has at most one comparison that fails. Together fewer than 2n. For a million equal letters I counted 999,999 successes.
- *π:* k grows by at most 1 per place and every fallback makes it smaller. So there are fewer than n fallbacks. This is an **amortized** argument: it bounds the sum, not the single step.

On my laptop the program took about 0.1 seconds for a million letters, including the start of the JVM (JDK 17, three runs per input). Most of the work is the output.

#### Space complexity

**O(n)**: the two arrays of results, about 8 MB, and the output text of up to about 14 million characters.

#### The bridge to the next approach

> "This is optimal, and it's what I'd write. One question is still interesting. In Approach 2, I got π from z without looking at the letters. Does it work in the other direction? If somebody gives me only the π values, can I find z?"

### Alternative: z from π, without the letters

#### What I say out loud

> "Each π value tells me about one piece: it begins at place i − π(i) + 1 and has at least that length. I note it at its start. Later ends overwrite earlier ones, so the longest note stays. That gives some of the z values. The others lie inside a longer piece, and there I can copy, as before."

#### Intuition

Example 2 has the π values 0 1 0 1 2 3 4 5 2 3. Each one that isn't 0 gives a note:

```text
end place       2    4  5  6  7  8    9  10
pi              1    1  2  3  4  5    2  3
starts at       2    4  4  4  4  4    8  8

note at start 2:  1       z(2) = 1    right
note at start 4:  5       z(4) = 5    right
note at start 8:  3       z(8) = 3    right
no note at 5, 7, 9:       z = 1, 2, 1 are missing
```

The missing starts are hidden: at every place they cover, an earlier start covers it too, and π names only the earliest. But then they lie inside the window of an earlier start, and the window rule gives the value.

This is useful if only the table is there. For example, a search program has stored π for its pattern, and now you need z.

#### Algorithm

1. For each index `end` from left to right with `pi[end] > 0`: set `z[end - pi[end] + 1] = pi[end]`.
2. Go through i from left to right with the window l, r as before. If i < r, set `z[i] = max(z[i], min(r - i, z[i - l]))`.
3. If i + `z[i]` > r, take the new window.

#### Why it is correct

**No value is too large.** A note comes from a real piece that is a beginning. The window value min(r − i, `z[i - l]`) is safe, as shown in Approach 3.

**No value is too small.** Let Z be the true value for index i. Earlier values are right already.

- *Case 1: i + Z > r.* The piece from i reaches beyond r, and no earlier start does. So at the end of this piece, i is the earliest start that covers it. There, `pi` is exactly Z, and it was noted at i. A later end can't belong to i, because the piece from i has no more letters. So the note is Z.
- *Case 2: i + Z ≤ r.* If i ≥ r, this is only possible for Z = 0, and then the value 0 is right. Otherwise i is inside the window. If `z[i - l]` < r − i, the true value is `z[i - l]`. If not, all letters up to r − 1 agree, so Z ≥ r − i, and in this case Z = r − i. In both cases the minimum is Z.

#### Dry run

Example 2. "Note" is the value from step 1.

| Place | Note | Window | min(places left, copy) | z |
|---|---|---|---|---|
| 2 | 1 | – | – | 1 |
| 3 | 0 | 2..2 | outside | 0 |
| 4 | 5 | 2..2 | outside | 5 |
| 5 | 0 | 4..8 | min(4, 1) = 1 | 1 |
| 6 | 0 | 4..8 | min(3, 0) = 0 | 0 |
| 7 | 0 | 4..8 | min(2, 5) = 2 | 2 |
| 8 | 3 | 4..8 | min(1, 1) = 1 | 3, from the note |
| 9 | 0 | 8..10 | min(2, 1) = 1 | 1 |
| 10 | 0 | 8..10 | min(1, 0) = 0 | 0 |

#### Java code

```java title="Alternative: z from pi, without the letters"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;

public class Main {
    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        char[] s = in.readLine().toCharArray();
        int[] pi = prefixFunction(s), z = zFromPi(pi);
        StringBuilder out = new StringBuilder();
        for (int v : z) out.append(v).append(' ');
        out.append('\n');
        for (int v : pi) out.append(v).append(' ');
        System.out.println(out);
    }

    /** The z values, computed from the pi values without looking at a letter. */
    static int[] zFromPi(int[] pi) {
        int n = pi.length;
        int[] z = new int[n];
        for (int end = 1; end < n; end++) {
            if (pi[end] > 0) z[end - pi[end] + 1] = pi[end];        // a later end is a longer piece
        }
        int l = 0, r = 0;                                   // the copy of the beginning that reaches farthest
        for (int i = 1; i < n; i++) {
            if (i < r) z[i] = Math.max(z[i], Math.min(r - i, z[i - l]));
            if (i + z[i] > r) {
                l = i;
                r = i + z[i];
            }
        }
        return z;
    }

    /** pi[i] = longest beginning of s that ends at index i and is not s[0..i] itself. */
    static int[] prefixFunction(char[] s) {
        int[] pi = new int[s.length];
        for (int i = 1; i < s.length; i++) {
            int k = pi[i - 1];                              // the longest one that may be extended
            while (k > 0 && s[i] != s[k]) k = pi[k - 1];    // the next shorter one
            if (s[i] == s[k]) k++;
            pi[i] = k;
        }
        return pi;
    }
}
```

`zFromPi` gets only the table. It has no access to the string.

#### Time complexity

**O(n)** in the worst case: two loops with a constant number of steps per place, after π is known.

#### Space complexity

**O(n)** for the two results. No other array is needed, because the notes are written into `z` itself.

## 5. Comparison table

n = length of the string.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Both definitions | O(n²) for random letters | O(n²) for z, O(n³) for π | O(1) |
| 2. Binary search, π from z | O(n log n) | O(n log n), wrong with a tiny probability | O(n) |
| 3. Two linear scans | O(n) | O(n) | O(1) |
| Alternative: z from π | O(n) | O(n) | O(1) |

The two arrays of results and the output text are not counted. (For random letters, z in Approach 1 is fast. But π tries up to i − 1 lengths at each place, so the sum is quadratic.)

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Both definitions | Follows the statement | Much too slow for a million letters | As a reference for tests |
| 2. Binary search, π from z | Uses only general tools; shows how the functions are related | Not certain; most code and memory | If you forget the window rule |
| 3. Two linear scans | Certain, short, linear | Two different ideas to explain | The answer in an interview |
| Alternative: z from π | Needs no letters | The proof is harder than the Z-algorithm | If only the π table is available |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 3. Explain z with the picture of the window, and π with the fallback at one place. The two loops are independent. Write and test one after the other.

**Is it optimal?** In the worst case, a correct program must look at essentially every letter, and it prints 2n numbers. So Ω(n) is a lower bound, and both scans reach it.

**When another one is better in practice:** if you need only one of the two functions, write only that one. Many problems can be solved with either.

**Where to stop:** after Approach 3. The conversions between z and π are a nice topic for the end, if there is time.

## 7. Interview script: code it and test it

### What I say while coding

> "I count from 0 in the code. Place i of the statement is index i − 1. The order of the output doesn't change."

> "Both loops start with index 1. So z(1) and π(1) stay 0, as the statement wants."

> "r is the first index behind the window. So `r - i` is the number of letters that are left in it."

> "The minimum is the important part. Without it I would promise letters that I haven't seen."

> "In the `while`, I check the end of the string first."

> "For π, k is a length. The first k letters end at index k − 1, so the next candidate is `pi[k - 1]`. On pages where the table is indexed by length, this is written `pi[k]`. I decide for one version and stay with it."

### Testing out loud

**A normal case, Example 1, `abaabca`:** for z, index 2 agrees for 1 letter, index 3 for 2 letters, so the window is the indices 3 and 4. Index 4 copies `z[1]` = 0. Index 6 agrees for 1 letter. For π, the `a` at index 3 makes k fall from 1 to 0 and then grow to 1. The `c` makes it fall from 2 to 0. It prints `0 0 1 2 0 0 1` and `0 0 1 1 2 0 1`. Correct.

**One letter, `a`:** no loop runs. It prints `0` and `0`. Correct.

**All letters different, `abcd`:** no comparison succeeds. Eight zeros. Correct.

**All letters equal, `aaaa`:** index 1 agrees for 3 letters, up to the end. Index 2 copies min(2, 3) = 2, and index 3 min(1, 2) = 1. π grows: 0, 1, 2, 3. It prints `0 3 2 1` and `0 1 2 3`. Correct.

**A different last letter, `aaab`:** index 1 agrees for 2 letters. Index 2 copies min(1, 2) = 1. The `b` gets 0. For π, k falls from 2 to 1 to 0 at the `b`. It prints `0 2 1 0` and `0 1 2 0`. Correct.

**A repeated block, `abab`:** index 2 agrees for 2 letters, and index 3 copies 0. π is 0, 0, 1, 2. It prints `0 0 2 0` and `0 0 1 2`. Correct.

**Official tests:** the site has no stored CSES test for this problem. So I checked all programs on this page with my own tests: every string over `a` and `b` with up to 11 letters and over `a`, `b` and `c` with up to 7, compared with the definitions, and random strings. With a million letters I tested equal letters, `aaa…ab`, `abab…`, a Fibonacci string and random letters. Approach 1 got only strings of up to 300 letters.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 4 min | Both definitions in own words, z(1), the limit for π |
| Definitions as programs | 3 min | Say them, name the costs, don't write them |
| Window for z | 11 min | Picture, three cases, the minimum |
| Fallback for π | 7 min | One place with two fallbacks |
| Code | 8 min | Two methods, output |
| Test | 5 min | Example, equal letters |
| Challenges and follow-ups | 6 min | Linear time, relation of z and π |
| Reserve | 1 min | |

**Where the time should go:** into the window. Once the three cases are drawn, the code has four lines.

**If you get stuck:**

1. If you know only one of the two functions, write that one first. Then derive the other one: π from z needs only one more loop.
2. If the window doesn't come to mind, take `aaaa…`, and ask which comparisons you have made before.
3. If the linear z fails, use binary search with hashes. It is correct with very high probability and fast enough.

## 9. Interviewer challenges

### About the idea

#### Why do you need the minimum? Isn't the copied value right?

**What they are testing:** whether you know what the window guarantees.

**How to reason:** the copy is only equal to the beginning up to r − 1.

**What I say:** "The value at the beginning may count letters that lie behind the window in the copy. In `aabaabaaab`, place 7 looks like place 4, and z(4) is 5. But the window ends at place 8, so only two letters are known. The third one is `a` and not `b`. Without the minimum I'd print 5 instead of 2."

**Nuance:** the minimum also protects the end of the string. In `aaaa`, the last place would get 3, although only one letter is left.

#### If the copy is smaller than what is left in the window, you still run the `while`. Can it go wrong?

**What they are testing:** whether you understand the case without extra code.

**How to reason:** the copied value ended at a difference, and this difference is inside the copy.

**What I say:** "No. The matching place at the beginning stopped at a letter that doesn't fit. That letter is inside the window, so I see the same letter here. The first comparison of the loop fails, and the value stays. It costs one comparison per place. I could avoid it with an `if`, but the code is shorter this way."

**Nuance:** the time bound counts these failed comparisons: at most one per place.

#### Which of the two functions would you use for searching a pattern?

**What they are testing:** whether you can compare tools by what they need.

**How to reason:** look at how each one reads the text, and at the memory.

**What I say:** "Both work in linear time. With π, I build the table for the pattern only and read the text letter by letter, so the text can be a stream. With z, I join pattern, a marker and text, and look for values equal to the pattern's length. That's easier to explain, but the whole text is in memory."

**Nuance:** z answers "how long is the agreement from here?" directly. For questions like that, z is the better table. [[cses-string-matching|String Matching]] has both programs.

## 10. Follow-up questions the interviewer might ask

**"How often does each beginning of the string occur in it?"**
Count how many places have each z value, then add up from long to short: a beginning of length L occurs once at the start and at every place with z ≥ L. O(n) time and space.

**"Find all lengths for which beginning and ending are equal."**
With z: the length L works if z at place n − L + 1 is L. With π: follow the chain from the last place. O(n) time and space. See [[cses-finding-borders|Finding Borders]].

**"The string grows at the end, and after each letter I want the new values."**
π works directly: the old values never change, and a new letter costs amortized O(1). z values can change, because an old piece may get longer. So here π is the right choice. O(n) space.

**"Compute how far the string from place i on agrees with the string from place j on, for many pairs."**
z only compares with the beginning. Use hashes and binary search: O(log n) per question, O(n) space. A suffix array with a table for range minimums can answer in O(1) after more preparation.

**"How far does each place of a second string T agree with the beginning of S?"**
Compute z for S, a marker and T, joined. O(|S| + |T|) time and space.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Binary search for π.** The lengths that work are not one connected range. For place 8 of Example 2, 5 and 2 and 1 work, but 4 and 3 don't.
- **Filling only the last place that a start reaches.** Then the places in between get no value, and π for Example 2 becomes `0 1 0 0 1 0 0 2 1 3` (verified).
- **Letting later starts overwrite earlier ones.** Then π gets the shortest piece instead of the longest. Example 2 gives `0 1 0 1 1 3 1 1 1 3` (verified).
- **Falling back from k to k − 1.** Nothing says that k − 1 letters fit. The π line of Example 2 becomes `0 1 0 1 2 3 4 5 5 6` (verified).

### Implementation mistakes

> [!MISTAKE] Copying without the minimum
> With `z[i] = z[i - l]`, the z line of Example 2 is `0 1 0 5 1 0 5 3 1 5` (verified). Example 1 is still right, so it doesn't reveal the mistake. Always test with `aaaa` too: it gives `0 3 3 3`.

- **Printing n for z(1).** Many descriptions of the Z-algorithm set it to n. Here the statement says 0. With n, Example 1 starts with `7` (verified).
- **Allowing the full length for π.** If the search starts at length i instead of i − 1, every value is i. Example 1 gives `0 2 3 4 5 6 7` (verified).
- **`pi[k]` instead of `pi[k - 1]`.** With a table indexed by place, this can stay at the same k for ever. For Example 2 the program didn't end within 5 seconds (verified). Example 1 is still right.
- **`if` instead of `while` in the π loop.** `aaab` gives `0 1 2 1` (verified) instead of `0 1 2 0`.
- **Leaving out the copy.** The values are still right, but the time is O(n²) for equal letters.
- **Printing number by number.** Two million calls of `print` are slow. Collect the text first.

## 12. Pattern recognition

**The pattern:** keep the information that reaches farthest, and copy earlier answers inside of it. New work happens only at the frontier, and the frontier only moves forward.

**Signals in the problem statement:**

- A value for every place, about agreement with the beginning.
- n is a million, and neighbouring places have almost the same letters to compare.
- The words "prefix of the string" and "substring that begins (or ends) at position i".

**Related problems in this list:**

- [[cses-string-matching|String Matching]]: both functions as search methods.
- [[cses-finding-borders|Finding Borders]]: the chain of π values from the last place.
- [[cses-finding-periods|Finding Periods]]: place + z reaches the end of the string.
- [[cses-longest-palindrome|Longest Palindrome]]: Manacher's algorithm uses the same window idea, with a mirror instead of a copy.
- [[cses-required-substring|Required Substring]]: π as the fallback rule of a counting table.

**Takeaway:** if a part of the input is a copy of something you have already handled, copy the answer too, but only as far as the copy is proven.

## 13. 60-second revision card

**Key insight:** inside the window s[l..r−1], index i looks like index i − l. For π, the next shorter candidate after k letters is the π value of those k letters.

**Invariant:** the window is equal to the beginning, and no earlier start reaches beyond r. All values before i are final.

**Complexity:** O(n) time for both, O(1) space besides the results.

**Code skeleton:**

```java title="String Functions: z and pi in linear time"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;

public class Main {
    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        char[] s = in.readLine().toCharArray();
        int n = s.length;
        int[] z = new int[n], pi = new int[n];
        for (int i = 1, l = 0, r = 0; i < n; i++) {
            if (i < r) z[i] = Math.min(r - i, z[i - l]);
            while (i + z[i] < n && s[z[i]] == s[i + z[i]]) z[i]++;
            if (i + z[i] > r) {
                l = i;
                r = i + z[i];
            }
        }
        for (int i = 1; i < n; i++) {
            int k = pi[i - 1];
            while (k > 0 && s[i] != s[k]) k = pi[k - 1];
            pi[i] = s[i] == s[k] ? k + 1 : k;
        }
        StringBuilder out = new StringBuilder();
        for (int v : z) out.append(v).append(' ');
        out.append('\n');
        for (int v : pi) out.append(v).append(' ');
        System.out.println(out);
    }
}
```

**Main traps:**

- `min(r - i, z[i - l])`: never copy beyond the window.
- z(1) = 0, and π(i) is at most i − 1.
- `pi[k - 1]` if the table is indexed by place.
- Use one `StringBuilder` for the output.

**What to say in one breath:** "For z I keep the matching piece that reaches farthest right. Inside of it I copy the value from the beginning, cut off at its end, and then compare new letters. For π I extend the value of the place before, and if the letter doesn't fit, I fall back to the π value of the matched part. The right end and the length each grow at most n times, so both are linear."
