---
problemId: cses-repeating-substring
title: Repeating Substring
source: cses
sourceUrl: https://cses.fi/problemset/task/2106
difficulty: hard
patterns: [strings, suffix-array, lcp-array, binary-search-on-answer, hashing]
relatedLessons: [a3-binary-search-on-answer, a2-hashing, a3-counting-sort, a12-prefix-matching, a1-time-complexity]
companies: []
timeToSolve: 45
---

## 1. Problem restatement

You get one string of length n. Find a substring that occurs at two or more places in the string, and make it as long as possible. Print this substring. If several longest ones exist, any of them is fine. If no substring occurs twice, print `-1`.

**Example 1** (the CSES example)

```text
Input        Output
cabababc     abab
```

`abab` starts at index 1 and again at index 3. The two places overlap, and that is allowed. No substring of length 5 occurs twice.

**Example 2** (an extra example)

```text
Input        Output
banana       ana
```

`ana` starts at index 1 and at index 3. They share the `a` in the middle.

**What the problem statement guarantees**

- 1 ≤ n ≤ 10^5.
- The string contains only the letters a–z.
- Any longest repeating substring is accepted.
- Time limit: 1 second (memory limit 512 MB).

## 2. Practice first: try it before reading on

If you have not solved this yet, stop here and try. A correct slow program is short. The work is to avoid looking at every pair of places.

**How to practise**

1. Set a timer for 45 minutes and talk out loud.
2. Write the direct solution. What does it do on a string of 100,000 equal letters?
3. Suppose I tell you that some substring of length 10 repeats. What do you know about length 9?
4. Test with `banana`, with `aaaa`, and with a string of different letters.

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> A repeating substring is the common beginning of two endings of the string. For `banana`, `ana` is the beginning of `anana` and of `ana`. You don't need every pair of endings. Which pairs have a chance of sharing many letters?

> [!HINT] Hint 2: the kind of tool you need
> Words with the same beginning stand together in a dictionary. So sort all suffixes of the string (a suffix array). There is a second way: if length 10 repeats, then length 9 repeats too, so you can binary search the length and use hashes to look for a repeat.

> [!HINT] Hint 3: almost the whole plan
> Sort all suffixes. For each pair of neighbours in this order, count how many first letters are equal. The largest count is the answer, and the letters are the beginning of that suffix. To get all counts in O(n), handle the suffixes by their start in the text: from one start to the next one, the count falls by at most 1.

**Check yourself before revealing the walkthrough**

- [ ] `banana` gives `ana`, so overlapping places are counted
- [ ] A string without a repeat gives `-1`, not an empty line
- [ ] `aaaa` gives `aaa`
- [ ] I can say why it is enough to compare neighbours
- [ ] My solution doesn't slow down on 100,000 equal letters

## 3. Interview script: understand the problem (≈3 min)

**Me:** I look for the longest substring that starts at two different places. May the two places overlap?

**Interviewer:** Yes. Only the starts must be different.

**Me:** Then for `aaaa` the answer is `aaa`, from the starts 0 and 1?

**Interviewer:** Right.

**Me:** If there are two different answers of the same length, do you want a certain one, say the first in the alphabet?

**Interviewer:** No, print any of them.

**Me:** And if nothing repeats, I print -1. That happens only if all letters are different, because one repeated letter is already a repeating substring. So with more than 26 letters there is always an answer.

**Interviewer:** Good observation. How would you find it?

**Me:** Let me do `banana` by hand. I write down the string from each start.

```text
start 0   b a n a n a
start 1   a n a n a          starts 1 and 3 share "ana"
start 2   n a n a            starts 2 and 4 share "na"
start 3   a n a
start 4   n a
start 5   a
```

**Me:** Each of these endings is a suffix. A repeating substring is a common beginning of two suffixes. So I look for two suffixes with the longest common beginning.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| n ≤ 10^5 | There are about 5 · 10^9 pairs of starts. I can't look at all of them. |
| Time limit 1 s | I aim for O(n log n). |
| Letters a–z | The letters can be used as small numbers, for counting sort. |
| Any longest answer | I only have to find one place with the best length. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| The places may overlap | I don't have to compare the distance of the starts with the length. |
| Any answer is fine for a tie | My programs may print different answers, and all are right. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| The line may have spaces at the end | I call `trim()`, so they never become part of the string. |

### Edge cases I will keep in mind

- One letter: no second place, so `-1`.
- All letters different: `-1`.
- All letters equal: the answer has length n − 1, and the places overlap.
- The repeat is at the very start and the very end.
- Several answers of the same length.

## 4. Think out loud: from first idea to best solution

> "I want two suffixes with a long common beginning. First I compare all pairs. Then I save letter comparisons by reusing the pair of the next two starts. Still there are too many pairs. So I either search for the length, or I sort the suffixes, so that similar ones become neighbours."

### Approach 1: Compare every pair of starts (too slow)

#### What I say out loud

> "For each pair of starts i and j, I read from both at the same time, until the letters differ or the string ends. I keep the longest run."

#### Intuition

A repeating substring has two starts. If I look at every pair of starts and take the longest equal run, I can't miss it.

#### Algorithm

1. For each i, and for each j > i, count how many letters from i and from j are equal, one after the other.
2. If the count is larger than the best one, store it with the start i.
3. Print the best substring, or `-1` if the best count is 0.

#### Why it is correct

The run of a pair is the longest substring that starts at both places. Every repeating substring starts at some pair, so it is not longer than the run of this pair. The program takes the largest run of all pairs.

#### Dry run

`banana`, with the letters b, a, n, a, n, a at the indices 0 to 5.

| i | Equal letters with j = i + 1, i + 2, … | Best after this i |
|---|---|---|
| 0 | 0, 0, 0, 0, 0 | 0 |
| 1 | j = 2: 0, j = 3: 3, j = 4: 0, j = 5: 1 | 3, start 1 |
| 2 | j = 3: 0, j = 4: 2, j = 5: 0 | 3, start 1 |
| 3 | j = 4: 0, j = 5: 1 | 3, start 1 |
| 4 | j = 5: 0 | 3, start 1 |
| 5 | no j | 3, start 1: `ana` |

#### Java code

```java title="Approach 1: compare every pair of starts (only for small inputs)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;

public class Main {
    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        String s = in.readLine().trim();
        int n = s.length();
        int start = 0, best = 0;
        for (int i = 0; i < n; i++) {
            for (int j = i + 1; j < n; j++) {
                int same = commonLetters(s, i, j);
                if (same > best) {
                    best = same;
                    start = i;
                }
            }
        }
        System.out.println(best == 0 ? "-1" : s.substring(start, start + best));
    }

    /** How many letters are equal if I read from i and from j at the same time. */
    static int commonLetters(String s, int i, int j) {
        int same = 0;
        while (j + same < s.length() && s.charAt(i + same) == s.charAt(j + same)) same++;
        return same;
    }
}
```

#### Time complexity

**O(n³)** in the worst case. There are n(n − 1)/2 pairs, and each one can read up to n letters. With n = 100,000 equal letters, that is about n³/6 ≈ 1.7 · 10^14 comparisons. Random letters differ early, but 5 · 10^9 pairs alone are too many: by the rough rule of 10^8 simple steps per second, that is about a minute.

#### Space complexity

**O(1)** besides the string.

#### The bridge to the next approach

> "In `banana`, the pair (1, 3) reads a, n, a. The pair (2, 4) reads n, a. That's the same run without its first letter. So the pair (i, j) can use the result of (i + 1, j + 1), and needs only one new comparison."

### Approach 2: Reuse the run of the next pair (too slow)

#### What I say out loud

> "Let run(i, j) be the number of equal letters from i and j. If the first letters are different, it's 0. If they are equal, it's 1 plus run(i + 1, j + 1). I fill this from the end of the string, and one row is enough."

#### Intuition

The numbers for `banana`. Row i needs only the row below it:

```text
            j=1  j=2  j=3  j=4  j=5
i=0   b      0    0    0    0    0
i=1   a           0    3    0    1
i=2   n                0    2    0        3 = 1 + 2: one step down
i=3   a                     0    1        and one step right
i=4   n                          0
```

Notice the diagonal 3, 2, 1. It is one long run, seen from its first, second and third letter.

#### Algorithm

1. Keep one array `run`, first all 0. `run[n]` stays 0: behind the end nothing is equal.
2. For i from n − 1 down to 0, go through j from i + 1 to n − 1. Set `run[j]` to `run[j + 1] + 1` if the letters are equal, otherwise to 0.
3. Take the largest number and its i.

#### Why it is correct

If the letters at i and j differ, no common substring starts there. If they are equal, the common run is this letter and then the common run from i + 1 and j + 1.

The loop over j goes upwards. So when `run[j]` is computed, `run[j + 1]` still holds the number of the row i + 1, and this is the one I need.

#### Dry run

`banana`. The table shows `run[j]` for j = i + 1 to 5 after each row.

| i | Letter | New numbers | Largest in the row | Best |
|---|---|---|---|---|
| 5 | a | none | 0 | 0 |
| 4 | n | j = 5: 0 | 0 | 0 |
| 3 | a | j = 4: 0, j = 5: 1 | 1 | 1, start 3 |
| 2 | n | j = 3: 0, j = 4: 1 + 1 = 2, j = 5: 0 | 2 | 2, start 2 |
| 1 | a | j = 2: 0, j = 3: 2 + 1 = 3, j = 4: 0, j = 5: 1 | 3 | 3, start 1 |
| 0 | b | all 0 | 0 | 3, start 1: `ana` |

#### Java code

```java title="Approach 2: reuse the run of the next pair (only for small inputs)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;

public class Main {
    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        String s = in.readLine().trim();
        int n = s.length();
        int[] run = new int[n + 1];                         // run[j] = common letters from i and from j
        int start = 0, best = 0;
        for (int i = n - 1; i >= 0; i--) {
            int largest = fillRow(s, i, run);
            if (largest > best) {
                best = largest;
                start = i;
            }
        }
        System.out.println(best == 0 ? "-1" : s.substring(start, start + best));
    }

    /** Turns the row of i + 1 into the row of i, and returns its largest number. */
    static int fillRow(String s, int i, int[] run) {
        int largest = 0;
        for (int j = i + 1; j < s.length(); j++) {
            run[j] = s.charAt(i) == s.charAt(j) ? run[j + 1] + 1 : 0;           // run[j + 1] is from row i + 1
            largest = Math.max(largest, run[j]);
        }
        return largest;
    }
}
```

#### Time complexity

**O(n²)** for every input: one step per pair. For n = 100,000 that is 5 · 10^9 steps. The worst case is much better than before, but it's still far more than a second.

#### Space complexity

**O(n)** for one row. The complete table would need n² numbers.

#### The bridge to the next approach

> "Now each pair costs one step, so the number of pairs is the problem. I need a different question. Instead of 'what is the longest', I ask 'does some substring of length L repeat?'. I can answer that without pairs: put all substrings of length L into a set and wait for a repetition. And the lengths are ordered: if length L repeats, every smaller length repeats too. So I don't have to try all lengths."

### Approach 3: Binary search the length, with hashes

#### What I say out loud

> "I guess a length L. A window of length L slides over the string, and I look up each window in a hash map. If I've seen it before, L is possible. I find the largest possible L with a binary search. The windows are long, so I don't store them. I store a rolling hash, which changes in O(1) when the window moves."

#### Intuition

If `abab` occurs at 1 and 3, then `aba` also occurs at 1 and 3. So the answers for the lengths look like yes, yes, …, yes, no, …, no. [[a3-binary-search-on-answer|Binary search]] finds the border. For `cabababc`:

```mermaid title="Which lengths are tried for cabababc"
flowchart TD
    A["length 0 repeats, length 8 does not"] --> B["try 4: abab at 1 and 3"]
    B -->|"yes: longer"| C["try 6: no repeat"]
    C -->|"no: shorter"| D["try 5: no repeat"]
    D -->|"nothing between 4 and 5"| E["answer: length 4"]
```

Notice that only 3 of the 7 lengths are tried. For n = 100,000, at most 17 are tried.

A **rolling hash** treats the window as a number in a large base, modulo a prime. When the window moves by one, I subtract the part of the first letter, multiply by the base and add the new letter. [[cses-string-matching|String Matching]] explains this from the beginning.

#### Algorithm

1. `yes = 0` (the empty string repeats), `no = n` (the whole string occurs once).
2. While there is a length between them, try the middle one:
   - Move a window of this length over the string and update its hash.
   - If the hash is new, store it with the start of the window.
   - If the hash is known, compare the letters of the two windows. If they are equal, the length is possible.
3. A possible length becomes `yes`, an impossible one becomes `no`.
4. Print the substring of length `yes`, or `-1` if it is 0.

#### Why it is correct

**The search is allowed:** two equal substrings of length L have equal beginnings of length L − 1 at the same two starts. So there is one border between possible and impossible lengths. `yes` is always possible and `no` is always impossible, and in the end they are neighbours.

**The hash can't produce a wrong repeat:** equal windows always have equal hashes. Different windows can have equal hashes too, which is a **collision**. That's why I compare the letters before I believe it. So the program never prints something that doesn't repeat.

**What can still go wrong:** the map keeps only the first start for each hash. If a different window has taken the place of a hash, a real repeat could be missed. I use the prime 2^61 − 1. For a random base, two different windows of length L collide with probability at most about L / 2^61. This makes a failure very unlikely, but it isn't a proof that it never happens.

#### Dry run

`banana`:

| `yes`, `no` | Length | Windows until the end or the first repeat | Result |
|---|---|---|---|
| 0, 6 | 3 | `ban`, `ana`, `nan`, `ana` (known from start 1) | repeats, start 3 |
| 3, 6 | 4 | `bana`, `anan`, `nana` | no repeat |
| 3, 4 | | nothing left between 3 and 4 | print `ana` |

#### Java code

```java title="Approach 3: binary search the length, with rolling hashes"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.HashMap;
import java.util.Map;

public class Main {
    static final long MOD = (1L << 61) - 1, BASE = 1_234_567_890_123_457L;

    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        String s = in.readLine().trim();
        int yes = 0, no = s.length(), start = 0;            // length 0 repeats, length n does not
        while (no - yes > 1) {
            int length = (yes + no) / 2;
            int found = findRepeat(s, length);
            if (found >= 0) {
                yes = length;
                start = found;
            } else {
                no = length;
            }
        }
        System.out.println(yes == 0 ? "-1" : s.substring(start, start + yes));
    }

    /** A start of a substring of this length that occurred before, or -1. */
    static int findRepeat(String s, int length) {
        long power = 1, hash = 0;                           // power = BASE^(length - 1)
        for (int i = 1; i < length; i++) power = times(power, BASE);
        Map<Long, Integer> firstStart = new HashMap<>();
        for (int end = 0; end < s.length(); end++) {
            int start = end - length + 1;
            if (start > 0) hash = reduce(hash + MOD - times(power, s.charAt(start - 1)));
            hash = reduce(times(hash, BASE) + s.charAt(end));
            if (start < 0) continue;                        // the first window is not full yet
            Integer earlier = firstStart.putIfAbsent(hash, start);
            if (earlier != null && s.regionMatches(earlier, s, start, length)) return start;
        }
        return -1;
    }

    /** a * b modulo 2^61 - 1, without overflow. */
    static long times(long a, long b) {
        long aHigh = a >>> 31, aLow = a & 0x7fffffffL, bHigh = b >>> 31, bLow = b & 0x7fffffffL;
        long mid = aLow * bHigh + aHigh * bLow;
        return reduce(aHigh * bHigh * 2 + (mid >>> 30) + ((mid & 0x3fffffffL) << 31) + aLow * bLow);
    }

    static long reduce(long x) {
        x = (x & MOD) + (x >>> 61);
        return x >= MOD ? x - MOD : x;
    }
}
```

`times` multiplies two 61-bit numbers. The direct product would not fit into a `long`, so it is put together from the upper and lower halves.

The base is a fixed number here, so that each run does the same. If somebody could choose the input to break my hash, I'd take a random base.

#### Time complexity

**O(n log n) expected**, assuming that hash codes spread well and collisions are rare. There are at most 17 rounds for n = 100,000, and each one moves the window over n letters. The comparison of the letters costs O(L), but the first real repeat ends the round.

In the worst case, with many collisions, the letters are compared again and again: O(n²) per round. On my laptop, 100,000 random letters took about 0.24 seconds from start to end (two runs, JDK 17).

#### Space complexity

**O(n)** for the map, with up to n boxed keys and values.

#### The bridge to the next approach

> "This is fast enough, but it depends on hashing. And it starts again for every length. Can I find similar suffixes directly? In a dictionary, words with the same beginning stand next to each other. If I sort all suffixes, the best pair should be two neighbours. Then there are only n − 1 pairs."

### Approach 4: Suffix array and the largest LCP (recommended)

#### What I say out loud

> "I sort all suffixes. That's the suffix array. Then I compute for each pair of neighbours how many first letters are equal. This is the LCP array, for 'longest common prefix'. The largest number is the answer. I can compute all of them in O(n) together, because I know something about the next suffix from the one before."

#### Intuition

The **suffix array** `sa` contains the starts of all suffixes in alphabetical order. I store only the starts, not the texts. `lcp[j]` is the number of equal first letters of the suffixes `sa[j - 1]` and `sa[j]`. For `banana`:

```text
 j   sa[j]   suffix     lcp[j]
 0     5     a            0       nobody before it
 1     3     ana          1       a|      a|na
 2     1     anana        3       ana|    ana|na       <- largest
 3     0     banana       0
 4     4     na           0
 5     2     nana         2       na|     na|na
```

Notice that all suffixes with `a` at the start stand together, and inside this group those with `an`. A common beginning always makes a block.

**Building the suffix array.** [[cses-finding-patterns|Finding Patterns]] builds it from zero; here is the short version. First I sort the suffixes by their first letter only, and give equal ones the same rank. Then I sort by the first 2 letters, then 4, then 8. For the step from 2 to 4 letters I need no new letters: the first 4 letters are the first 2 letters at i and the first 2 letters at i + 2, and both have a rank already. So each round sorts pairs of ranks, with a [[a3-counting-sort|counting sort]]. After at most 17 rounds, 100,000 suffixes are in order.

**Computing the LCP array.** Comparing each pair of neighbours from the first letter can cost n²/2 steps, for example for `aaaa…a`. The trick (Kasai's algorithm) is to go through the suffixes by their start in the text, not by their place in the sorted order.

```mermaid title="banana: what the suffix at 1 tells me about the suffix at 2"
flowchart LR
    A["suffix 3: ana"] ---|"3 equal letters"| B["suffix 1: anana"]
    A -->|"drop the first letter"| C["suffix 4: na"]
    B -->|"drop the first letter"| D["suffix 2: nana"]
    C ---|"at least 3 - 1 = 2 equal letters"| D
```

Notice the direction. I know that `anana` shares 3 letters with the suffix before it. If I remove the first letter of both, they still share 2. So for `nana` I don't start at 0. I skip 2 letters and compare from the third one.

#### Algorithm

1. Build `sa`: sort by the first letter, then double the number of sorted letters until all ranks are different.
2. Store `place[i]`: where the suffix i stands in `sa`.
3. For i from 0 to n − 1, with a counter `same` that starts at 0:
   - If the suffix i is the first in `sa`, there is no neighbour before it. Go on.
   - Otherwise compare it with the suffix before it, starting after the first `same` letters. Increase `same` while the letters are equal.
   - Store `same` as `lcp[place[i]]`. Then lower `same` by 1, if it isn't 0.
4. Find the largest entry of `lcp`. Print that many letters from the start of this suffix, or `-1` if it is 0.

#### Why it is correct

**Neighbours are enough.** Take any two suffixes that share k first letters. Everything that stands between them in alphabetical order begins with the same k letters, because a word with another beginning would stand before both or behind both. So the second one shares at least k letters with its direct neighbour before it. The largest `lcp` is therefore at least as large as the common beginning of any pair. And it belongs to a real pair, so it's not too large.

**Skipping `same - 1` letters is allowed.** Let the suffix i share k ≥ 1 letters with b, the suffix before it. Remove the first letter of both. If k = 1, there is nothing to skip. If k ≥ 2, the suffixes i + 1 and b + 1 share k − 1 letters. The suffix b + 1 still stands before i + 1, since the removed letters were equal and could not decide the order. As I said above, everything between b + 1 and i + 1 shares these k − 1 letters, also the direct neighbour before i + 1. So the first k − 1 letters are equal without a look.

**Only O(n) comparisons.** Each comparison with equal letters raises `same` by 1. `same` falls by at most 1 per suffix, so by at most n in total, and it is never larger than n. So it rises at most 2n times. Each suffix has at most one comparison with different letters. Together at most 3n comparisons.

**The 30-second version to say to the interviewer:**

> "A repeating substring is a common beginning of two suffixes. In sorted order, everything between two suffixes shares their common beginning, so the best pair can be found among neighbours. I sort the suffixes by doubling, in O(n log n). Then I compute the common beginnings of all neighbours in O(n): from one text position to the next, the value falls by at most one. The largest value is the answer."

#### Dry run

`banana`. The ranks start as the letters themselves, a = 0, b = 1, n = 13.

| Sorted by | `sa` | Ranks of the suffixes 0–5 | Different ranks |
|---|---|---|---|
| first 2 letters (`half = 1`) | 5, 1, 3, 0, 2, 4 | 2, 1, 3, 1, 3, 0 | 4 |
| first 4 letters (`half = 2`) | 5, 3, 1, 0, 4, 2 | 3, 2, 5, 1, 4, 0 | 6: finished |

After the first round, `anana` and `ana` have the same rank, because both begin with `an`. The second round separates them: behind `an`, the suffix 3 has only `a`, and the suffix 1 has `an`.

Now the common beginnings, in the order of the text:

| i | Suffix | Suffix before it in `sa` | Skipped | `same` in the end | Stored |
|---|---|---|---|---|---|
| 0 | `banana` | 1: `anana` | 0 | 0 | `lcp[3] = 0` |
| 1 | `anana` | 3: `ana` | 0 | 3 | `lcp[2] = 3` |
| 2 | `nana` | 4: `na` | 2 | 2 | `lcp[5] = 2` |
| 3 | `ana` | 5: `a` | 1 | 1 | `lcp[1] = 1` |
| 4 | `na` | 0: `banana` | 0 | 0 | `lcp[4] = 0` |
| 5 | `a` | nobody | | | `lcp[0]` stays 0 |

The largest entry is `lcp[2] = 3`. The suffix there starts at `sa[2] = 1`, so the program prints 3 letters from index 1: `ana`.

#### Java code

```java title="Approach 4: suffix array and the largest LCP (recommended)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;

public class Main {
    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        String s = in.readLine().trim();
        int n = s.length();
        int[] sa = suffixArray(s), lcp = lcpArray(s, sa);
        int best = 0;                                       // the place with the largest lcp
        for (int j = 1; j < n; j++) if (lcp[j] > lcp[best]) best = j;
        System.out.println(lcp[best] == 0 ? "-1" : s.substring(sa[best], sa[best] + lcp[best]));
    }

    /** The start places of all suffixes, in alphabetical order. */
    static int[] suffixArray(String s) {
        int n = s.length(), kinds = 26;
        int[] sa = new int[n], order = new int[n], rank = new int[n], next = new int[n];
        for (int i = 0; i < n; i++) {
            order[i] = i;
            rank[i] = s.charAt(i) - 'a';
        }
        sortByRank(order, rank, kinds, sa);                 // sorted by the first letter
        for (int half = 1; half < n; half *= 2) {
            int size = 0;
            for (int i = n - half; i < n; i++) order[size++] = i;               // nothing behind the first half
            for (int i : sa) if (i >= half) order[size++] = i - half;           // by the second half
            sortByRank(order, rank, kinds, sa);
            kinds = 0;
            for (int j = 0; j < n; j++) {
                if (j == 0 || !samePair(rank, half, sa[j - 1], sa[j])) kinds++;
                next[sa[j]] = kinds - 1;
            }
            int[] swap = rank;
            rank = next;
            next = swap;
            if (kinds == n) break;                          // all suffixes are different already
        }
        return sa;
    }

    /** Stable counting sort of the starts in order by their rank, into sa. */
    static void sortByRank(int[] order, int[] rank, int kinds, int[] sa) {
        int[] end = new int[kinds];
        for (int i : order) end[rank[i]]++;
        for (int r = 1; r < kinds; r++) end[r] += end[r - 1];
        for (int j = order.length - 1; j >= 0; j--) sa[--end[rank[order[j]]]] = order[j];
    }

    static boolean samePair(int[] rank, int half, int a, int b) {
        int n = rank.length;
        int secondA = a + half < n ? rank[a + half] : -1, secondB = b + half < n ? rank[b + half] : -1;
        return rank[a] == rank[b] && secondA == secondB;
    }

    /** lcp[j] = number of equal first letters of the suffixes sa[j - 1] and sa[j]; lcp[0] = 0. */
    static int[] lcpArray(String s, int[] sa) {
        int n = s.length();
        int[] place = new int[n], lcp = new int[n];
        for (int j = 0; j < n; j++) place[sa[j]] = j;
        int same = 0;
        for (int i = 0; i < n; i++) {
            if (place[i] == 0) {
                same = 0;                                   // the first suffix has nobody before it
                continue;
            }
            int before = sa[place[i] - 1];
            while (i + same < n && before + same < n && s.charAt(i + same) == s.charAt(before + same)) same++;
            lcp[place[i]] = same;
            if (same > 0) same--;                           // the next suffix lost one letter
        }
        return lcp;
    }
}
```

#### Time complexity

**O(n log n)** in the worst case. The sorting has at most ⌈log₂ n⌉ rounds, 17 for n = 100,000, and each one makes a few passes over n numbers. Random letters needed only 3 rounds in a counted run, equal letters all 17. The LCP array takes O(n).

On my laptop, the program took less than 0.1 seconds for random letters, for `abab…ab` and for a Fibonacci string, all with n = 100,000 (two runs each, JDK 17, from start to end).

#### Space complexity

**O(n)**: a handful of `int` arrays with n entries, about 400 KB each.

## 5. Comparison table

n = length of the string. The alphabet has 26 letters.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. All pairs | O(n²) for random letters | O(n³) | O(1) |
| 2. Reuse the next pair | O(n²) | O(n²) | O(n) |
| 3. Binary search and hashes | O(n log n), assuming good hashes | O(n² log n) if hashes collide | O(n) |
| 4. Suffix array and LCP | O(n log n) | O(n log n) | O(n) |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. All pairs | A few lines, no extra memory | Terrible for equal letters | As a checker for small strings |
| 2. Reuse the next pair | Easy to prove, no bad inputs | 5 · 10^9 steps for n = 100,000 | For n up to a few thousand |
| 3. Binary search and hashes | Short idea, little to remember | Needs a good hash; a tiny risk remains | If you don't remember suffix arrays |
| 4. Suffix array and LCP | No probability; answers many other questions too | The construction needs practice | The complete answer |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 4, if you can write the suffix array safely. Its worst case is certain, and the LCP array is what follow-up questions are about.

**Approach 3 is a good second choice.** Many interviewers accept it. Say yourself that it depends on hashing, and that you compare the letters.

**Is it optimal?** A correct program must read essentially every letter in the worst case, so Ω(n) is a lower bound. O(n) is possible: with a suffix automaton, or with a faster suffix array construction. For n = 100,000, the factor of 17 at most doesn't matter.

**Where to stop:** after Approach 4. Mention the linear methods in one sentence.

## 7. Interview script: code it and test it

### What I say while coding

> "I write three parts: sort the suffixes, compute the LCP array, take the largest entry."

> "In each round, I first create the order by the second half. The suffixes without a second half come first, because a shorter word stands before a longer one. The others I read from the old order. Then a stable counting sort by the first half finishes the round. Stable means that equal ones keep their order."

> "When I give new ranks, two suffixes get the same rank only if both halves are equal. If the second half is missing, I use −1, not 0. Otherwise it would look like the smallest rank."

> "In the LCP part, the loop runs over the text positions, not over the sorted order. This is the point where the saving comes from."

### Testing out loud

**A normal case, `cabababc`:** the sorted starts are 1, 3, 5, 2, 4, 6, 7, 0, and `lcp` is 0, 4, 2, 0, 3, 1, 0, 1. The largest entry is 4, at the start 3. It prints `abab`. Correct.

**One letter, `a`:** no sorting round is needed. `lcp` is `[0]`, so it prints `-1`. Correct.

**All different, `abc`:** `lcp` is 0, 0, 0. It prints `-1`. Correct.

**All equal, `aaaa`:** the sorted starts are 3, 2, 1, 0, from the shortest suffix to the longest. `lcp` is 0, 1, 2, 3. It prints `aaa`. Correct.

**Repeat at both ends, `xyzabxyz`:** the sorted starts are 3, 4, 5, 0, 6, 1, 7, 2, and `lcp` is 0, 0, 0, 3, 0, 2, 0, 1. It prints `xyz`. Correct.

**Several answers, `aabb`:** `lcp` is 0, 1, 0, 1. The first largest entry wins, so it prints `a`. The answer `b` would also be right.

**Official tests:** this site stores 3 CSES tests for this problem, with at most 17 letters. All programs pass them. Because they are so small, I also compared all programs with a direct check on every string over a, b up to 9 letters and over a, b, c up to 6 letters. The fast programs also ran on strings with 100,000 letters.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 3 min | Overlap allowed, any answer, `-1` |
| Slow ways | 4 min | All pairs, reuse the next pair |
| Search for the length | 5 min | Why the lengths are ordered, rolling hash |
| Suffix array idea | 6 min | Sorted suffixes, why neighbours are enough |
| LCP array | 6 min | Falls by at most one |
| Code | 13 min | Sorting rounds, LCP, answer |
| Test | 4 min | `banana`, `aaaa`, `abc` |
| Reserve | 4 min | Follow-ups |

**Where the time should go:** into the argument with the neighbours and into the sorting code. The last step, taking the largest entry, is one line.

**If you get stuck:**

1. If the suffix array doesn't come back to you, write Approach 3. It is a full solution.
2. Or sort the starts with a comparator that compares the suffixes letter by letter. It's slow for equal letters, but the rest of the solution stays the same. Improve the sorting later.
3. If you forget the LCP trick, compare neighbours directly. Then ask what the next text position could reuse.

## 9. Interviewer challenges

### About the idea

#### Why is it enough to compare neighbours? The best pair could be far apart.

**What they are testing:** whether you can prove the central claim.

**How to reason:** take the best pair and look at what stands between them.

**What I say:** "Let two suffixes share k first letters. A word between them in the alphabet must begin with the same k letters. If it differed inside of these letters, it would be smaller than both or larger than both. So the later one of the pair also shares k letters with the neighbour before it."

**Nuance:** the common beginning of two suffixes that are far apart is exactly the smallest `lcp` entry between them. That's more than I need here, but it's the key for many other questions.

#### You have a loop inside a loop in the LCP part. Why is it linear?

**What they are testing:** amortized analysis, which means counting over the whole run and not per step.

**How to reason:** find a number that goes up with each step of the inner loop, and see how it can go down.

**What I say:** "Every step of the inner loop raises `same` by one. After each suffix, `same` goes down by at most one. It can't be larger than n. So it goes up at most 2n times in the whole run."

**Nuance:** a single suffix can still cost n steps. For 100,000 equal letters, the first suffix takes 99,999 equal comparisons, and all others together take none. I counted that.

### About the other ways

#### Why don't you sort the suffixes with Arrays.sort and substring?

**What they are testing:** whether you know the real cost of comparing strings.

**How to reason:** multiply the number of comparisons with the cost of one, and count the memory.

**What I say:** "In Java, `substring` copies the letters. All suffixes together have n(n + 1)/2 letters, 5 · 10^9 bytes for n = 100,000. That doesn't fit into 512 MB. With a comparator on the starts, memory is fine. But one comparison can read up to n letters, so equal letters cost O(n² log n)."

**Nuance:** for random letters, a comparator is fine, because two suffixes differ after a few letters. The problem says nothing about random input.

#### In the hash version, how likely is a wrong answer?

**What they are testing:** whether you are honest about randomness.

**How to reason:** separate two kinds of errors: a false repeat and a missed repeat.

**What I say:** "A false repeat can't be printed, because I compare the letters. A repeat could be missed if an earlier, different window has the same hash. With a 61-bit prime, this is very unlikely. With a 31-bit prime it's not: 100,000 windows make 5 · 10^9 pairs, more than the 2 · 10^9 possible hashes."

**Nuance:** I tried a 31-bit prime without the comparison, on 100,000 random letters. It printed a very long string that doesn't repeat. The right answer had 7 letters.

## 10. Follow-up questions the interviewer might ask

**"The two places must not overlap."**
Now the distance of the starts must be at least the length. Binary search the length L. In the sorted order, cut wherever `lcp` < L. In each group, take the smallest and the largest start. If they are at least L apart, L is possible. O(n log n) time, O(n) space.

**"Find the longest substring that occurs at least k times."**
k suffixes with a common beginning stand together, so I look at k neighbours. Their common beginning is the smallest of k − 1 entries of `lcp`. Take the largest of these minimums with a sliding window, as in [[cses-sliding-window-minimum|Sliding Window Minimum]]. O(n log n) for the sorting plus O(n), O(n) space.

**"Find the longest common substring of two strings."**
Join them with a sign that occurs in none of them, for example `s#t`. Build both arrays and take the largest `lcp` between two neighbours from different strings. O((n + m) log(n + m)) time, O(n + m) space.

**"Print the alphabetically smallest answer among the longest ones."**
The recommended program already does this: it takes the first largest entry in sorted order. No extra cost.

**"How many different substrings repeat?"**
Going down the sorted order, `lcp[j] - lcp[j - 1]` new ones appear, if this is positive. Sum up these positive differences. O(n) after the arrays are built.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Forbidding overlaps.** If the places must not overlap, `banana` gives `an`, and `cabababc` gives `ab` (verified). The problem allows overlaps.
- **Believing that a longer length can repeat although a shorter one doesn't.** The beginning of a repeat is also a repeat. That's why the binary search works.
- **Comparing only suffixes that are neighbours in the text.** The neighbours must be neighbours in the sorted order.
- **Trusting random tests.** `aaaa…a` is the bad case for most slow solutions.

### Implementation mistakes

> [!MISTAKE] Forgetting to lower `same` after each suffix
> Then the program skips one letter that it never checked. `banana` and `cabababc` still give the right answer, so it's easy to miss. For `acbc`, the program prints `bc`, but only `c` repeats (verified).

- **Using rank 0 for a missing second half.** Then a missing half looks like the smallest real one. `aabaa` gives `a` instead of `aa` (verified), while `banana` is still right.
- **Running the counting sort upwards.** The loop that fills `sa` goes from the last place to the first one. In the other direction the sort is not stable, and `banana` gives `nana`, which occurs only once (verified).
- **Leaving out the bounds in the LCP loop.** `banana` ends with a `StringIndexOutOfBoundsException` (verified).
- **Printing an empty line instead of `-1`.** For `abc`, the best length is 0 and the substring is empty.
- **Multiplying two 61-bit numbers directly.** The product overflows, and the hash loses its guarantees.

## 12. Pattern recognition

**The pattern:** questions about substrings are questions about beginnings of suffixes. Sorting the suffixes puts equal beginnings next to each other. The LCP array says how much neighbours share.

**Signals in the problem statement:**

- "Longest substring that occurs twice", or k times, or in two strings.
- One long string, no list of patterns.
- n around 10^5, so O(n²) is too slow.
- If a length works, all smaller lengths work: binary search is possible.

**Related problems in this list:**

- [[cses-finding-patterns|Finding Patterns]]: the suffix array from the beginning.
- [[cses-distinct-substrings|Distinct Substrings]]: the sum of the LCP array instead of its maximum.
- [[cses-substring-order-i|Substring Order I]]: walks along the same two arrays to find the k-th substring.
- [[cses-string-matching|String Matching]]: rolling hashes and their risk.
- [[nc-longest-common-subsequence|Longest Common Subsequence]]: looks similar, but letters may be skipped there.

**Takeaway:** sort the suffixes, and the best partner of each one is its neighbour.

## 13. 60-second revision card

**Key insight:** a repeating substring is a common beginning of two suffixes. In sorted order, the best pair is a pair of neighbours.

**Invariant:** from the suffix i to the suffix i + 1, the common beginning with the neighbour before falls by at most 1.

**Complexity:** O(n log n) time, O(n) space.

**Code skeleton:**

```java title="Repeating Substring with a suffix array and the LCP array"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;

public class Main {
    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        String s = in.readLine().trim();
        int n = s.length();
        int[] sa = suffixArray(s), lcp = lcpArray(s, sa);
        int best = 0;
        for (int j = 1; j < n; j++) if (lcp[j] > lcp[best]) best = j;
        System.out.println(lcp[best] == 0 ? "-1" : s.substring(sa[best], sa[best] + lcp[best]));
    }

    static int[] suffixArray(String s) {
        int n = s.length(), kinds = 26;
        int[] sa = new int[n], order = new int[n], rank = new int[n], next = new int[n];
        for (int i = 0; i < n; i++) {
            order[i] = i;
            rank[i] = s.charAt(i) - 'a';
        }
        sortByRank(order, rank, kinds, sa);
        for (int half = 1; half < n; half *= 2) {
            int size = 0;
            for (int i = n - half; i < n; i++) order[size++] = i;
            for (int i : sa) if (i >= half) order[size++] = i - half;
            sortByRank(order, rank, kinds, sa);
            kinds = 0;
            for (int j = 0; j < n; j++) {
                if (j == 0 || !samePair(rank, half, sa[j - 1], sa[j])) kinds++;
                next[sa[j]] = kinds - 1;
            }
            int[] swap = rank;
            rank = next;
            next = swap;
            if (kinds == n) break;
        }
        return sa;
    }

    static void sortByRank(int[] order, int[] rank, int kinds, int[] sa) {
        int[] end = new int[kinds];
        for (int i : order) end[rank[i]]++;
        for (int r = 1; r < kinds; r++) end[r] += end[r - 1];
        for (int j = order.length - 1; j >= 0; j--) sa[--end[rank[order[j]]]] = order[j];
    }

    static boolean samePair(int[] rank, int half, int a, int b) {
        int n = rank.length;
        int secondA = a + half < n ? rank[a + half] : -1, secondB = b + half < n ? rank[b + half] : -1;
        return rank[a] == rank[b] && secondA == secondB;
    }

    static int[] lcpArray(String s, int[] sa) {
        int n = s.length();
        int[] place = new int[n], lcp = new int[n];
        for (int j = 0; j < n; j++) place[sa[j]] = j;
        int same = 0;
        for (int i = 0; i < n; i++) {
            if (place[i] == 0) {
                same = 0;
                continue;
            }
            int before = sa[place[i] - 1];
            while (i + same < n && before + same < n && s.charAt(i + same) == s.charAt(before + same)) same++;
            lcp[place[i]] = same;
            if (same > 0) same--;
        }
        return lcp;
    }
}
```

**Main traps:**

- Overlaps are allowed.
- Print `-1` if the largest entry is 0.
- A missing second half has the rank −1.
- Lower `same` by one after each suffix.

**What to say in one breath:** "I sort all suffixes by doubling, so suffixes with the same beginning become neighbours. Kasai's algorithm gives the common beginning of all neighbours in linear time, since the value falls by at most one from one text position to the next. The largest value is the longest repeating substring."
