---
problemId: cses-finding-patterns
title: Finding Patterns
source: cses
sourceUrl: https://cses.fi/problemset/task/2102
difficulty: hard
patterns: [strings, suffix-array, binary-search, string-hashing, aho-corasick]
relatedLessons: [a12-prefix-matching, a3-lower-upper-bounds, a3-counting-sort, a12-trie, a2-hashing, a1-time-complexity]
companies: []
timeToSolve: 45
---

## 1. Problem restatement

You get one text and k patterns. For each pattern, print `YES` if it appears somewhere in the text as a block of neighbouring letters, and `NO` if it doesn't.

**Example 1** (the CSES example)

```text
Input        Output
aybabtu      YES
3            NO
bab          YES
abc
ayba
```

`bab` stands in the middle of the text, and `ayba` at its beginning. The text has an `ab`, but no `c` behind it.

**Example 2** (an extra example)

```text
Input        Output
banana       YES
4            NO
nan          YES
nab          NO
ana
bananas
```

`nab` starts well: `na` is in the text, even twice. But no `b` follows. `bananas` is longer than the text, so it can't appear.

**What the problem statement guarantees**

- 1 ≤ n ≤ 10^5, where n is the length of the text.
- 1 ≤ k ≤ 5 · 10^5.
- All patterns together have at most 5 · 10^5 letters.
- The text and the patterns consist of the letters a–z.
- Time limit: 1 second (memory limit 512 MB).

## 2. Practice first: try it before reading on

If you have not solved this yet, stop here and try. Finding one word in a text is familiar. Here there may be half a million words, and one text that is always the same.

**How to practise**

1. Set a timer for 45 minutes and talk out loud.
2. Write the direct solution. Which input makes it slow?
3. Suppose each search takes n steps, which is good for one pattern. What does that mean for 500,000 patterns?
4. How do you find a word in a printed dictionary? What would you have to prepare to search the text like that?
5. Test with both examples, with a pattern longer than the text, and with a text of equal letters.

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> A pattern appears in the text exactly if some ending of the text begins with it. The text `banana` has six endings: `banana`, `anana`, `nana`, `ana`, `na`, `a`. In which order would you like to have them?

> [!HINT] Hint 2: the kind of tool you need
> Sort all endings alphabetically and store only their starting places. This list is called a suffix array. Then a binary search finds the place where a pattern would stand. The remaining problem is to sort the endings quickly, because they can be long and very similar.

> [!HINT] Hint 3: almost the whole plan
> Sort the endings by their first letter and give equal ones the same rank. If you know the ranks for the first h letters, then the first 2h letters of the ending at i are described by two numbers: the rank of i and the rank of i + h. Sort by these pairs, give new ranks, and double h. With counting sort, a round takes O(n), and there are about 17 rounds. Then search each pattern: find the first ending that is not smaller, and check if it begins with the pattern.

**Check yourself before revealing the walkthrough**

- [ ] Example 1 gives YES, NO, YES
- [ ] Example 2 gives YES, NO, YES, NO
- [ ] A pattern after the last ending in the alphabet, such as `z`, gives NO and doesn't crash
- [ ] A text of 100,000 equal letters is not slow
- [ ] I can say how many steps one search takes

## 3. Interview script: understand the problem (≈3 min)

**Me:** A pattern must appear as a block, without gaps?

**Interviewer:** Yes, as neighbouring letters.

**Me:** Can the same pattern come twice? Can a pattern be longer than the text?

**Interviewer:** Both. Answer each line on its own.

**Me:** The text is fixed, and there are many patterns. The sum of their lengths is limited, so there are two extremes: 500,000 patterns with one letter, or one pattern with 500,000 letters. Let me do Example 2 by hand.

```text
place         0  1  2  3  4  5
text          b  a  n  a  n  a

nan                [n  a  n]              found at place 2
nab                [n  a] b?              the text goes on with n
                         [n  a]           ... and here it ends
ana             [a  n  a]                 found at place 1 (and 3)
```

**Me:** For each pattern, I look at places where the beginning fits, and then I follow the text. If I do this for every pattern from scratch, I read the same text again and again.

**Interviewer:** So what would you like to change?

**Me:** I want to prepare the text once. After that, the cost of a pattern should depend on its own length and not on the length of the text.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| n ≤ 10^5, k ≤ 5 · 10^5 | n · k = 5 · 10^10. I can't walk over the text once per pattern. |
| Total pattern length ≤ 5 · 10^5 | A cost of "pattern length times log n" is fine: about 9 · 10^6. |
| Letters a–z | 26 possible letters, so counting sort and small child tables work. |
| Time limit 1 s | Up to 500,002 lines must be read quickly. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| A match is a block without gaps | It is about substrings, not subsequences. |
| Patterns may repeat | The answers are printed line by line, not once per different pattern. |
| A pattern may be longer than the text | The comparison must stop at the end of the text. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| No pattern is empty | The statement speaks of lines that describe patterns. The empty word would always be found. |
| I may read all patterns before I answer | The input is a file. My recommended solution doesn't need this, but some others do. |

### Edge cases I will keep in mind

- A text with one letter.
- A pattern that is the whole text.
- A pattern longer than the text.
- A pattern that is larger than every ending of the text, such as `z`.
- All letters equal.
- The same pattern twice.

## 4. Think out loud: from first idea to best solution

> "One search costs about n steps, and I have up to 500,000 of them. I can group patterns by length and use hashes. That helps, but there can be about a thousand lengths. The better way is to sort the text itself: all its endings, like the words of a dictionary. Then each pattern is a lookup."

### Approach 1: Try every place for every pattern (too slow)

#### What I say out loud

> "For each pattern, I lay it on every place of the text and compare letter by letter."

#### Intuition

It's the definition of "appears". The pattern slides over the text, and at each place I compare until the first difference.

#### Algorithm

For each pattern, try all places where it still fits. If all its letters agree at one place, the answer is YES. If no place works, it is NO.

#### Why it is correct

It checks every place at which the pattern can stand.

#### Dry run

Example 2, `banana`.

| Pattern | Letters that agree at place 0, 1, 2, … | Answer |
|---|---|---|
| `nan` | 0, 0, 3 | YES |
| `nab` | 0, 0, 2, 0 | NO |
| `ana` | 0, 3 | YES |
| `bananas` | no place, it is too long | NO |

#### Java code

```java title="Approach 1: try every place for every pattern (only for small inputs)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;

public class Main {
    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        String text = in.readLine().trim();
        int k = Integer.parseInt(in.readLine().trim());
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < k; i++) {
            String pattern = in.readLine().trim();
            out.append(tryAll(text, pattern) ? "YES" : "NO").append('\n');
        }
        System.out.print(out);
    }

    /** Tries every start position. */
    static boolean tryAll(String text, String pattern) {
        int m = pattern.length();
        for (int start = 0; start + m <= text.length(); start++) {
            int same = 0;
            while (same < m && text.charAt(start + same) == pattern.charAt(same)) same++;
            if (same == m) return true;
        }
        return false;
    }
}
```

#### Time complexity

**O(n · L)** in the worst case, where L is the total length of all patterns. At each of the up to n places, a pattern of length m costs at most m comparisons. With a text of equal letters `a` and patterns like `aaa…ab`, this really happens: about 10^5 · 5 · 10^5 = 5 · 10^10 comparisons. By the rough rule of 10^8 simple steps per second, that is minutes.

#### Space complexity

**O(1)** besides the text, the current pattern and the output.

#### The bridge to the next approach

> "In the bad case, I compare almost the whole pattern, fail, move by one, and compare the same letters again. For a single pattern, there is a standard method that never goes back in the text."

### Approach 2: One KMP search per pattern (too slow)

#### What I say out loud

> "KMP reads the text once per pattern. After a mismatch, it uses the longest border of the matched part, so it never steps back. Then one pattern costs n + m."

#### Intuition

A **border** of a word is a beginning that is also an ending, for example `n` for `nan`. If I matched some letters and the next one fails, the next possible match can only start at a border of the matched part. [[cses-string-matching|String Matching]] teaches the method in detail.

#### Algorithm

For each pattern:

1. Compute the longest border for each of its beginnings.
2. Read the text letter by letter. `same` is the number of pattern letters that match at the current end. On a mismatch, shorten `same` to the next border.
3. If `same` reaches the pattern length, the answer is YES.

#### Why it is correct

After each letter, `same` is the length of the longest beginning of the pattern that ends here in the text. If the pattern appears, it is the full length at the last letter of the first occurrence. The page about String Matching proves the invariant.

#### Dry run

Example 2.

| Pattern | Borders | `same` after each text letter | Answer |
|---|---|---|---|
| `nan` | 0, 0, 1 | 0, 0, 1, 2, 3 | YES |
| `nab` | 0, 0, 0 | 0, 0, 1, 2, 1, 2 | NO |
| `ana` | 0, 0, 1 | 0, 1, 2, 3 | YES |
| `bananas` | all 0 | 1, 2, 3, 4, 5, 6 | NO |

For `nab`, the fifth letter is `n` instead of `b`. So `same` falls from 2 to 0 and grows to 1 with this `n`.

#### Java code

```java title="Approach 2: one KMP search per pattern (only for small inputs)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;

public class Main {
    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        String text = in.readLine().trim();
        int k = Integer.parseInt(in.readLine().trim());
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < k; i++) {
            String pattern = in.readLine().trim();
            out.append(kmp(text, pattern) ? "YES" : "NO").append('\n');
        }
        System.out.print(out);
    }

    static boolean kmp(String text, String pattern) {
        int m = pattern.length();
        int[] border = new int[m];                          // longest border of pattern[0..i]
        for (int i = 1, same = 0; i < m; i++) {
            while (same > 0 && pattern.charAt(i) != pattern.charAt(same)) same = border[same - 1];
            if (pattern.charAt(i) == pattern.charAt(same)) same++;
            border[i] = same;
        }
        for (int i = 0, same = 0; i < text.length(); i++) {
            while (same > 0 && text.charAt(i) != pattern.charAt(same)) same = border[same - 1];
            if (text.charAt(i) == pattern.charAt(same)) same++;
            if (same == m) return true;
        }
        return false;
    }
}
```

#### Time complexity

**O(k · n + L)**. One search is linear, but there are k of them. For 500,000 patterns with one letter that don't appear, it reads 500,000 · 100,000 = 5 · 10^10 text letters. The bad case is now "many patterns" instead of "long partial matches".

#### Space complexity

**O(m)** for the borders of the current pattern, where m is its length.

#### The bridge to the next approach

> "Each search is as good as it can be alone. The waste is that I read the text k times. If many patterns have the same length m, one pass is enough for all of them: at each place, I ask if the next m letters are one of my patterns. That's a lookup in a set."

### Approach 3: One pass per pattern length (too slow in the worst case)

#### What I say out loud

> "I put all patterns of the same length into a hash set, as fingerprints. Then I move a window of this length over the text and remove its fingerprint from the set. What stays in the set doesn't appear. The number of passes is the number of different lengths, and that can't be large."

#### Intuition

Why can't it be large? The total length is at most 500,000. Different lengths cost at least 1 + 2 + 3 + … + d = d(d + 1)/2 letters. For d = 1,000 that is already 500,500. So there are at most 999 different lengths.

```text
text        b a n a n a
length 3   [b a n]           set {nan, nab, ana}
             [a n a]         remove ana        {nan, nab}
               [n a n]       remove nan        {nab}
                 [a n a]     nothing           {nab}  -> nab: NO
length 7    longer than the text               bananas: NO
```

Notice that one pass answers three patterns. The fingerprint of a window comes from two prefix hashes in one step, as on [[cses-string-matching|String Matching]].

#### Algorithm

1. Compute the prefix hashes of the text.
2. Compute the hash of each pattern and chain the patterns of the same length together.
3. For each length that occurs, fill a set with the hashes of its patterns. Move the window over the text and remove each window's hash. Stop early if the set is empty.
4. A pattern whose hash is still in the set gets NO, the others YES.

#### Why it is correct

If a pattern of length m appears, one of the windows of length m is equal to it, has the same hash, and removes it. If it doesn't appear, no window is equal to it.

A wrong YES is only possible if two different words have the same hash. For words of length m, this happens for fewer than m of the about 2.3 · 10^18 possible bases. Summed over all patterns and windows, the chance is at most n · L / 2^61, which is about 2 · 10^−8 for a base chosen at random.

#### Dry run

Example 2, length 3.

| `start` | Window | Patterns still missing after it |
|---|---|---|
| 0 | `ban` | 3 |
| 1 | `ana` | 2 |
| 2 | `nan` | 1 |
| 3 | `ana` | 1 |

`nab` stays. `bananas` never enters a set.

#### Java code

```java title="Approach 3: one pass per pattern length"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;

public class Main {
    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        String text = in.readLine().trim();
        int k = Integer.parseInt(in.readLine().trim());
        int n = text.length();
        long[] hash = new long[n + 1], power = new long[n + 1];
        power[0] = 1;
        for (int i = 0; i < n; i++) {
            hash[i + 1] = (times(hash[i], BASE) + text.charAt(i)) % MOD;
            power[i + 1] = times(power[i], BASE);
        }

        long[] wanted = new long[k];                        // fingerprint of each pattern
        int[] first = new int[n + 1], next = new int[k];    // the patterns of one length form a chain
        Arrays.fill(first, -1);
        for (int i = 0; i < k; i++) {
            String pattern = in.readLine().trim();
            int m = pattern.length();
            if (m > n) continue;                            // too long: the answer stays NO
            for (int c = 0; c < m; c++) wanted[i] = (times(wanted[i], BASE) + pattern.charAt(c)) % MOD;
            next[i] = first[m];
            first[m] = i;
        }

        boolean[] found = new boolean[k];
        for (int m = 1; m <= n; m++) {
            if (first[m] == -1) continue;                   // no pattern has this length
            Set<Long> missing = new HashSet<>();
            for (int i = first[m]; i != -1; i = next[i]) missing.add(wanted[i]);
            for (int start = 0; start + m <= n && !missing.isEmpty(); start++) {
                long window = hash[start + m] - times(hash[start], power[m]);
                missing.remove(window < 0 ? window + MOD : window);
            }
            for (int i = first[m]; i != -1; i = next[i]) found[i] = !missing.contains(wanted[i]);
        }
        StringBuilder out = new StringBuilder();
        for (boolean yes : found) out.append(yes ? "YES" : "NO").append('\n');
        System.out.print(out);
    }

    static final long MOD = (1L << 61) - 1;                 // a prime number
    static final long BASE = 1_170_330_612_840_275_413L;    // drawn at random once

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

#### Time complexity

**O(n · √L + L)** expected, assuming that the hash codes spread well in the `HashSet`. There are at most √(2L) different lengths, so at most 1,000 passes. I ran the worst case: 999 patterns with the lengths 1 to 999, none of which appears, and a text with 100,000 letters. The program looked at 99,401,499 windows and took about 1.1 seconds on my laptop. For a limit of 1 second, that's too risky.

#### Space complexity

**O(n + k)** for the hashes and the sets.

#### The bridge to the next approach

> "Now I have at most a thousand passes. But I still go over the text for each length. I want to prepare the text only once, for all lengths together. A pattern of any length is the beginning of some ending of the text. If I sort all endings like words in a dictionary, all endings with the same beginning stand next to each other. Then I can look up patterns of every length in the same list."

### Approach 4: Sort the endings and search (too slow in the worst case)

#### What I say out loud

> "An ending of the text is called a **suffix**. I sort the starting places of all suffixes by comparing the suffixes. Then I do a binary search per pattern: I look for the first suffix that is not smaller than the pattern, and check if it begins with it."

#### Intuition

The sorted list of starting places is called the **suffix array**. For `banana`:

```text
index   start   suffix
  0       5     a
  1       3     ana
  2       1     anana
  3       0     banana
  4       4     na
  5       2     nana
```

Notice the places 1 and 2: every suffix that begins with `ana` stands there, in one block. A pattern `nan` would stand between `na` and `nana`. So I only have to check the first suffix from there on.

I store no suffix as text. Together, they have n(n + 1)/2 letters, about 5 · 10^9 for n = 10^5. A starting place is enough, because the letters are in the text.

#### Algorithm

1. Put the places 0 to n − 1 into a list. Sort it with a comparison that walks through both suffixes. If one of them ends, it is smaller.
2. For a pattern p, compare it with a suffix only over the first |p| letters. The result is "suffix is smaller", "suffix is larger", or "begins with p".
3. A [[a3-lower-upper-bounds|binary search]] finds the first suffix that is not smaller. The answer is YES if it exists and begins with p.

#### Why it is correct

**A pattern appears exactly if a suffix begins with it:** an occurrence at place i is the beginning of the suffix from i, and the other way round.

**The binary search is allowed:** in sorted order, first come all suffixes that are smaller than p in the first |p| letters, then those that begin with p, then the larger ones. So the comparison results are ordered.

**One check is enough:** the search ends at the first suffix that is not smaller. If any suffix begins with p, the first one of them is exactly there.

#### Dry run

Example 2. The sort gives the order 5, 3, 1, 0, 4, 2.

| Pattern | `lo`, `hi` | Middle suffix | Result |
|---|---|---|---|
| `nan` | 0, 6 | 3: `banana` | smaller, lo = 4 |
| | 4, 6 | 5: `nana` | begins with it, hi = 5 |
| | 4, 5 | 4: `na` | smaller, lo = 5. Index 5 is `nana`: YES |
| `nab` | 0, 6 | 3: `banana` | smaller, lo = 4 |
| | 4, 6 | 5: `nana` | larger, hi = 5 |
| | 4, 5 | 4: `na` | smaller, lo = 5. Index 5 is `nana`: NO |
| `ana` | 0, 6 | 3: `banana` | larger, hi = 3 |
| | 0, 3 | 1: `ana` | begins with it, hi = 1 |
| | 0, 1 | 0: `a` | smaller, lo = 1. Index 1 is `ana`: YES |
| `bananas` | 0, 6 | 3: `banana` | ended too early, so smaller, lo = 4 |
| | 4, 6 | 5: `nana` | larger, hi = 5 |
| | 4, 5 | 4: `na` | larger, hi = 4. Index 4 is `na`: NO |

#### Java code

```java title="Approach 4: sort the endings and search (only for small inputs)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.Arrays;

public class Main {
    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        String text = in.readLine().trim();
        int k = Integer.parseInt(in.readLine().trim());
        Integer[] order = new Integer[text.length()];
        for (int i = 0; i < order.length; i++) order[i] = i;
        Arrays.sort(order, (a, b) -> compareSuffixes(text, a, b));

        StringBuilder out = new StringBuilder();
        for (int i = 0; i < k; i++) {
            String pattern = in.readLine().trim();
            out.append(contains(text, order, pattern) ? "YES" : "NO").append('\n');
        }
        System.out.print(out);
    }

    static int compareSuffixes(String text, int a, int b) {
        int n = text.length();
        while (a < n && b < n) {
            if (text.charAt(a) != text.charAt(b)) return text.charAt(a) - text.charAt(b);
            a++;
            b++;
        }
        return b - a;                                       // the one that reached the end is shorter: smaller
    }

    /** Is there a suffix that begins with the pattern? */
    static boolean contains(String text, Integer[] order, String pattern) {
        int lo = 0, hi = order.length;                      // find the first suffix that is not too small
        while (lo < hi) {
            int mid = (lo + hi) / 2;
            if (compare(text, order[mid], pattern) < 0) lo = mid + 1;
            else hi = mid;
        }
        return lo < order.length && compare(text, order[lo], pattern) == 0;
    }

    /** Compares the first letters of a suffix with the pattern. 0 means: the suffix begins with it. */
    static int compare(String text, int start, String pattern) {
        for (int i = 0; i < pattern.length(); i++) {
            if (start + i == text.length()) return -1;      // the suffix ended: it is smaller
            int difference = text.charAt(start + i) - pattern.charAt(i);
            if (difference != 0) return difference;
        }
        return 0;
    }
}
```

#### Time complexity

**O(n² log n + L log n)** in the worst case. The search is already good: at most 17 steps, plus one last check, with at most |p| letters each. That makes about 18 · L = 9 · 10^6 letters for all patterns.

The sort is the problem. It needs O(n log n) comparisons, but one comparison may read up to n letters. Counted runs with n = 100,000:

| Text | Comparisons | Letters read |
|---|---|---|
| Random letters a–z | 1,534,497 | 3,413,764 |
| All equal | 99,999 | 4,999,950,000 |
| `ababab…` | 493,625 | 16,192,682,107 |

For equal letters, the suffixes stand in the exact opposite order at the start. The sort of Java 17 notices this and compares only neighbours. The `abab` text has no such luck. The program needed about 4.4 seconds for it on my laptop.

#### Space complexity

**O(n)** for the list of places. Sorting objects can take another O(n).

#### The bridge to the next approach

> "The search is what I want. Only the sort is slow, because it compares long equal parts again and again. But the suffixes are not independent words. The rest of a suffix is another suffix. If I already know the order by the first two letters, I know the order of the letters 3 and 4 as well: they are the first two letters of the suffix two places further. So I can double the number of sorted letters in each round."

### Approach 5: Suffix array by doubling (recommended)

#### What I say out loud

> "I sort the suffixes by their first letter, then by two letters, four, eight, and so on. In each round, a suffix is a pair of two numbers that I already know: the rank of its front half and the rank of its back half. Pairs of small numbers can be sorted in linear time with counting sort. After at most 17 rounds, all suffixes are different."

#### Intuition

A **rank** says where a suffix stands among all suffixes if I look only at its first h letters. Equal beginnings get the same rank. Look at the suffixes 1 (`anana`) and 3 (`ana`) in `banana`:

```mermaid title="Two known ranks describe twice as many letters"
flowchart BT
    A1["place 1, 1 letter: a, rank 1"] --> B1["place 1, 2 letters: an, rank 2"]
    N2["place 2, 1 letter: n, rank 14"] --> B1
    A3["place 3, 1 letter: a, rank 1"] --> B3["place 3, 2 letters: an, rank 2"]
    N4["place 4, 1 letter: n, rank 14"] --> B3
    B1 --> C1["place 1, 4 letters: anan, rank 3"]
    B3 --> C1
```

Notice that the last step reads no letters. The four letters `anan` are the pair (2, 2). Suffix 3 has only three letters, `ana`. Its back half starts at place 5: only `a`, with rank 1. So its pair is (2, 1), which is smaller than (2, 2).

If the back half lies completely behind the end of the text, I take rank 0. So the shorter suffix comes first, as in a dictionary.

To sort pairs, I sort by the back half first and then by the front half. The second sort must be **stable**: entries with the same front rank keep their order. Then the back halves decide among equal front halves.

The sort by the back half needs no work of its own. The current order is already sorted by the first h letters. Suffix i is the back half of suffix i − h. So I walk through the current order and write down i − h:

```text
h = 2, order by two letters:  5  1  3  0  2  4    (a  an an ba na na)

no back half (i >= 6 - 2):    4  5                they come first
i - 2 for each i >= 2:              3  1  0  2    from 5, 3, 2, 4
sorted by the back half:      4  5  3  1  0  2
then stable by front rank:    5  3  1  0  4  2
```

Notice how 3 comes before 1 in the last line. Both have the front half `an`. Suffix 3 was in front of suffix 1 in the line above, and the stable sort kept it that way.

#### Algorithm

1. The first ranks are the letters: `a` = 1, …, `z` = 26. Sort all places by rank with [[a3-counting-sort|counting sort]].
2. For h = 1, 2, 4, …, while h < n and some ranks are equal:
   - `byBack`: first the places n − h to n − 1, which have no back half. Then i − h for each i in the current order, if i ≥ h.
   - Sort `byBack` stably by the rank of the front half. This is the new order.
   - Walk through the new order. If a pair differs from the one before it, increase the rank number. Give the current suffix this number.
3. For each pattern, do the binary search of Approach 4.

#### Why it is correct

**Invariant:** at the start of a round, `order` is sorted by the first h letters, and two suffixes have the same rank exactly if these letters are equal, where the end of the text counts as a letter before `a`.

- For h = 1 this is the first counting sort.
- The first 2h letters of suffix i are the first h letters of i and the first h letters of i + h. So comparing 2h letters is the same as comparing the pairs (rank[i], rank[i + h]). `byBack` is sorted by the second number: those without a back half come first, the others follow the current order. The stable sort by the first number then gives the order of the pairs. The new ranks change exactly where the pair changes. So the invariant holds for 2h.

**The end:** if all ranks are different, more letters can't change the order. If h ≥ n, all letters have been compared, and two suffixes always differ because their lengths are different. So `order` is the suffix array. The search is correct for the reasons given in Approach 4.

**The 30-second version to say to the interviewer:**

> "A pattern appears exactly if some suffix begins with it. I sort all suffixes once. To do this fast, I sort by 1, 2, 4, 8 letters. A suffix with 2h letters is a pair of ranks for h letters, at i and at i + h. Two stable linear passes sort the pairs, so the array takes O(n log n). For each pattern I search the first suffix that isn't smaller, in at most 17 steps, and check if it begins with the pattern."

#### Dry run

The sort of `banana`. The ranks are listed for the places 0 to 5.

| Round | `byBack` | New `order` | New ranks | Different ranks |
|---|---|---|---|---|
| first letter | | 1, 3, 5, 0, 2, 4 | 2, 1, 14, 1, 14, 1 | |
| h = 1 | 5, 0, 2, 4, 1, 3 | 5, 1, 3, 0, 2, 4 | 3, 2, 4, 2, 4, 1 | 4 |
| h = 2 | 4, 5, 3, 1, 0, 2 | 5, 3, 1, 0, 4, 2 | 4, 3, 6, 2, 5, 1 | 6 = n, stop |

The final order is the same as in Approach 4, and so are all steps of the searches: YES, NO, YES, NO.

#### Java code

```java title="Approach 5: suffix array by doubling (recommended)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.Arrays;

public class Main {
    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        String text = in.readLine().trim();
        int k = Integer.parseInt(in.readLine().trim());
        int[] order = suffixArray(text);
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < k; i++) {
            String pattern = in.readLine().trim();
            out.append(contains(text, order, pattern) ? "YES" : "NO").append('\n');
        }
        System.out.print(out);
    }

    /** The start positions of all suffixes, in alphabetical order of the suffixes. */
    static int[] suffixArray(String text) {
        int n = text.length();
        int[] order = new int[n], rank = new int[n], byBack = new int[n], fresh = new int[n];
        int[] place = new int[Math.max(n, 26) + 2];
        for (int i = 0; i < n; i++) {
            rank[i] = text.charAt(i) - 'a' + 1;             // ranks start at 1; 0 means "no letters left"
            byBack[i] = i;
        }
        sortByRank(byBack, rank, place, order);             // sorted by the first letter
        int different = 0;
        for (int half = 1; half < n && different < n; half *= 2) {
            int size = 0;                                   // order by the back half: no back half comes first
            for (int i = n - half; i < n; i++) byBack[size++] = i;
            for (int i : order) if (i >= half) byBack[size++] = i - half;
            sortByRank(byBack, rank, place, order);         // then by the front half
            different = 0;
            for (int r = 0; r < n; r++) {                   // equal pairs get the same new rank
                int i = order[r], before = r == 0 ? -1 : order[r - 1];
                if (r == 0 || rank[i] != rank[before] || back(rank, i + half) != back(rank, before + half)) different++;
                fresh[i] = different;
            }
            int[] old = rank;
            rank = fresh;
            fresh = old;
        }
        return order;
    }

    static int back(int[] rank, int i) {
        return i < rank.length ? rank[i] : 0;
    }

    /** Counting sort by rank. Entries with equal rank keep their order from the list from. */
    static void sortByRank(int[] from, int[] rank, int[] place, int[] to) {
        Arrays.fill(place, 0);
        for (int r : rank) place[r + 1]++;
        for (int r = 1; r < place.length; r++) place[r] += place[r - 1];    // place[r] = entries with a smaller rank
        for (int i : from) to[place[rank[i]]++] = i;
    }

    /** Is there a suffix that begins with the pattern? */
    static boolean contains(String text, int[] order, String pattern) {
        int lo = 0, hi = order.length;                      // find the first suffix that is not too small
        while (lo < hi) {
            int mid = (lo + hi) / 2;
            if (compare(text, order[mid], pattern) < 0) lo = mid + 1;
            else hi = mid;
        }
        return lo < order.length && compare(text, order[lo], pattern) == 0;
    }

    /** Compares the first letters of a suffix with the pattern. 0 means: the suffix begins with it. */
    static int compare(String text, int start, String pattern) {
        for (int i = 0; i < pattern.length(); i++) {
            if (start + i == text.length()) return -1;      // the suffix ended: it is smaller
            int difference = text.charAt(start + i) - pattern.charAt(i);
            if (difference != 0) return difference;
        }
        return 0;
    }
}
```

The first ranks have gaps, for example 1, 2 and 14. That doesn't matter, because only their order is used. The array `place` is large enough for 26 letters and for n ranks.

#### Time complexity

**O(n log n + L log n)** in the worst case. A round consists of a few loops over n entries and over `place`, so it is O(n). The number h doubles, so there are at most 17 rounds for n = 100,000, since 2^17 > 100,000. The counted runs needed 17 rounds for equal letters and for `abab…`, 5 for random letters a and b, and 3 for random letters a–z.

A search has at most 17 steps and one last check, each with at most |p| letters. All patterns together need at most 18 · 500,000 = 9 · 10^6 letter comparisons.

My laptop needed about 0.1 seconds for each of my large inputs, including the start of Java: 500,000 patterns with one letter, 1,000 patterns of the form `aaa…ab`, and the 999 lengths of Approach 3.

#### Space complexity

**O(n)**: five `int` arrays with about n entries, 2 MB for n = 100,000.

#### The bridge to the next approach

> "The log factor in the search is small, so I'd stop here. If I may read all patterns first, I can turn the idea around: prepare the patterns instead of the text, and read the text once for all of them. That's the Aho-Corasick automaton."

### Alternative: One pass for all patterns (Aho-Corasick)

#### What I say out loud

> "I put all patterns into a tree of letters, a **trie**. While I read the text, I always stand at the longest word in the tree that ends here. Each node has a link to the longest shorter word in the tree that is an ending of its own word. At the end, a visited node passes its mark along this link."

#### Intuition

[[cses-counting-patterns|Counting Patterns]] builds this automaton step by step and proves it. Here is the short version, for Example 2:

```text
path               nodes            link of these nodes
n  na  nan         1  2  3          root, 5 (a), 6 (an)
   nab                4             8 (b)
a  an  ana         5  6  7          root, 1 (n), 2 (na)
b ba ban bana ...  8  9 10 11       root, 5 (a), 6 (an), 7 (ana)
banan banana       12 13            3 (nan), 7 (ana)
bananas            14               root
```

Reading `banana` visits the nodes 8 to 13. The word `nan` is never visited itself. But node 12, `banan`, ends with it, and its link leads there.

#### Algorithm

1. Put all patterns into the trie. Remember the last node of each pattern.
2. Go through the nodes by depth. Compute the links, and replace each missing child by the child of the linked node.
3. Read the text, one step per letter, and mark each visited node.
4. Go through the nodes from deep to shallow. If a node is marked, mark its link.
5. A pattern gets YES if its node is marked.

#### Why it is correct

After reading some letters, the current node is the longest word of the trie that ends here. All other words of the trie that end here are shorter endings of it, and they lie on its chain of links. A link leads to a smaller depth. So going from deep to shallow, a mark reaches the whole chain.

#### Dry run

Example 2.

| Step | What happens |
|---|---|
| Read `b a n a n a` | visits 8, 9, 10, 11, 12, 13 |
| Node 13 `banana` | marks 7 `ana` |
| Node 12 `banan` | marks 3 `nan` |
| Nodes 11, 3, 10, 7, 2, 9, 6, 1, 8, 5 | mark 7, 6, 6, 2, 5, 5, 1, and the root |
| Answers | 3 `nan` YES, 4 `nab` NO, 7 `ana` YES, 14 `bananas` NO |

#### Java code

```java title="Alternative: one pass for all patterns (Aho-Corasick)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;

public class Main {
    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        String text = in.readLine().trim();
        int k = Integer.parseInt(in.readLine().trim());
        String[] patterns = new String[k];
        int letters = 0;
        for (int i = 0; i < k; i++) {
            patterns[i] = in.readLine().trim();
            letters += patterns[i].length();
        }

        int[] next = new int[26 * (letters + 1)];           // next[26 * v + c] = child of v for letter c, 0 = none
        int[] nodeOf = new int[k];
        int nodes = 1;                                      // node 0 is the root, the empty word
        for (int i = 0; i < k; i++) {
            int v = 0;
            for (int p = 0; p < patterns[i].length(); p++) {
                int slot = 26 * v + patterns[i].charAt(p) - 'a';
                if (next[slot] == 0) next[slot] = nodes++;
                v = next[slot];
            }
            nodeOf[i] = v;
        }

        int[] queue = new int[nodes], link = new int[nodes];    // queue: nodes by depth, the root first
        int size = 1;
        for (int head = 0; head < size; head++) {
            int v = queue[head];
            for (int c = 0; c < 26; c++) {
                int child = next[26 * v + c];
                int detour = v == 0 ? 0 : next[26 * link[v] + c];
                if (child == 0) {
                    next[26 * v + c] = detour;              // no child: go where the shorter word would go
                } else {
                    link[child] = detour;
                    queue[size++] = child;
                }
            }
        }

        boolean[] reached = new boolean[nodes];
        int v = 0;
        for (int p = 0; p < text.length(); p++) {
            v = next[26 * v + text.charAt(p) - 'a'];
            reached[v] = true;
        }
        for (int i = size - 1; i > 0; i--) {                // deep nodes first
            if (reached[queue[i]]) reached[link[queue[i]]] = true;
        }
        StringBuilder out = new StringBuilder();
        for (int node : nodeOf) out.append(reached[node] ? "YES" : "NO").append('\n');
        System.out.print(out);
    }
}
```

#### Time complexity

**O(26 · L + n)** in the worst case: each of the at most L + 1 nodes gets 26 entries, and the text is read once. About 0.1 seconds on my laptop for the same inputs.

#### Space complexity

**O(26 · L)**: 26 `int` values for each of up to 500,001 nodes are 52 MB. That fits into 512 MB. The patterns must be stored too.

## 5. Comparison table

n = length of the text, k = number of patterns, L = total length of the patterns, m = length of the longest pattern. Only Approach 3 depends on chance.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Try every place | O(n · k) for random letters | O(n · L) | O(1) |
| 2. KMP per pattern | O(n · k + L) | O(n · k + L) | O(m) |
| 3. One pass per length | O(n · √L + L), good hashing assumed | more, if many hash codes collide | O(n + k) |
| 4. Sort the endings by comparing | O(n log² n + L log n) for random letters | O(n² log n + L log n) | O(n) |
| 5. Suffix array by doubling | O(n log n + L log n) | O(n log n + L log n) | O(n) |
| Alternative: Aho-Corasick | O(26 · L + n) | O(26 · L + n) | O(26 · L) |

The input and the output are not counted.

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Try every place | Short, no preparation | n · L letter comparisons | For a handful of patterns |
| 2. KMP per pattern | Safe for one long pattern | Reads the text k times | If there is one pattern |
| 3. One pass per length | Easy to explain, great for few lengths | Slow for many lengths, tiny chance of an error | If all patterns have the same length |
| 4. Sort the endings by comparing | Very short code for the sort | Breaks down for repeating texts | If the text is known to be random |
| 5. Suffix array by doubling | Patterns can come later, little memory | The sort needs care | The answer in an interview |
| Alternative: Aho-Corasick | No log factor, reads the text once | All patterns needed first, much more memory | If the patterns are fixed and the texts change |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 5. Say the idea in two parts: a pattern is the beginning of a suffix, so sort the suffixes; and doubling makes the sort fast. If time is short, write Approach 4 first. It has the same search, and you can replace the sort later.

**Is it optimal?** Not quite. A correct program must read essentially the whole input in the worst case, so Ω(n + L) is a lower bound. Aho-Corasick reaches it for an alphabet of constant size. There are also linear methods for building a suffix array. With n = 10^5, the factor log n is 17, and all of them are fast enough.

**When another one is better in practice:** for a few patterns, call `text.contains(pattern)`. For a filter with a fixed list of forbidden words and a stream of texts, use Aho-Corasick.

**Where to stop:** after Approach 5. Nobody expects a linear suffix array construction in an interview.

## 7. Interview script: code it and test it

### What I say while coding

> "I write the search first, because it shows what I need: an array with the starting places in sorted order."

> "My comparison looks only at the first letters, as many as the pattern has. It returns 0 if the suffix begins with the pattern. If the suffix ends too early, it is smaller."

> "In the sort, rank 0 is reserved for 'behind the end'. So my ranks start at 1."

> "For the order by the back half, I don't sort. I take the current order and subtract h. The places without a back half come first."

> "The counting sort must be stable. I go through the list from front to back and give out places in increasing order, so equal ranks keep their order."

> "The new ranks go into a second array, because I still need the old ones to compare pairs."

### Testing out loud

**A normal case, Example 1, `aybabtu`:** the letters give the order 0, 3, 2, 4, 5, 6, 1. One round with h = 1 makes all ranks different, with the order 3, 0, 2, 4, 5, 6, 1. `bab` ends at index 2, `babtu`: YES. `abc` ends at index 0, `abtu`: NO. `ayba` ends at index 1, `aybabtu`: YES. Correct.

**One letter, `a` with `a`, `b`, `aa`:** no round is needed. `a` is found at index 0. For `b` and `aa`, the only suffix is smaller, so the search ends at index 1, behind the list. It prints YES, NO, NO. Correct.

**The whole text and a pattern behind everything, `banana` with `banana`, `a`, `z`:** `banana` ends at index 3 and `a` at index 0. `z` is larger than all suffixes, so the search ends at 6 = n. The check `lo < order.length` prevents a crash. It prints YES, YES, NO. Correct.

**A pattern longer than the text:** `bananas` in Example 2. The comparison with `banana` reaches the end of the text and returns −1. It prints NO. Correct.

**All letters equal, `aaaa` with `aa`, `aaaa`, `aaaaa`:** the first order is 0, 1, 2, 3, with equal ranks. After h = 1 it is 3, 0, 1, 2, and after h = 2 it is 3, 2, 1, 0: the shortest first. It prints YES, YES, NO. Correct.

**The same pattern twice, `banana` with `ana`, `ana`, `zz`:** both searches take the same steps. It prints YES, YES, NO. Correct.

**Official tests:** all programs on this page pass the 3 CSES tests stored with this site. They are tiny, with 3 patterns each. So I also compared all programs with Java's own string search on about 1,500 other inputs: all short texts over `a`, `ab` and `abc`, random ones, and large shapes. Approach 5 and the alternative ran with n = 100,000 and L = 500,000, Approach 3 with 50,000 and 100,000, and the others with 2,000 each.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 3 min | Substrings, repeated patterns, sum of lengths |
| Slow ways | 5 min | One search per pattern, why KMP doesn't help |
| Suffixes in order | 6 min | "Appears" means "a suffix begins with it", binary search |
| Doubling | 9 min | Pairs of ranks, order by the back half for free |
| Code | 13 min | Search first, then the sort |
| Test | 4 min | `banana` with `nan` and `z` |
| Challenges and follow-ups | 5 min | Aho-Corasick, counting |

**Where the time should go:** into one round of doubling on `banana`, with ranks written above the letters. If this round is clear, the code follows it line by line.

**If you get stuck:**

1. Write the version with a comparison sort. It is complete and correct, and you can say exactly why it is slow for `ababab…`.
2. If the counting sort is a problem, sort the pairs with `Arrays.sort` and a comparator. That gives O(n log² n), about 3 · 10^7 comparisons for n = 10^5, which may still be fine.
3. If suffixes don't come to your mind, offer the pass per length. It is O(n · √L), and it shows that you use the limit on the total length.

## 9. Interviewer challenges

### About the search

#### Why is it enough to look at one suffix after the binary search?

**What they are testing:** whether you know what the search returns.

**How to reason:** where do the suffixes that begin with the pattern stand?

**What I say:** "The search ends at the first suffix that is not smaller than the pattern, compared over the length of the pattern. All suffixes that begin with the pattern are equal to it in this comparison. So if there is one, the first of them is exactly at this index. If the suffix there doesn't begin with the pattern, it's larger, and so are all behind it."

**Nuance:** a search for exact equality with the whole suffix would be wrong. `nan` is not a suffix of `banana`, but the suffix `nana` begins with it.

#### Java has String.contains. Why don't you call it k times?

**What they are testing:** whether you know the cost of library methods.

**How to reason:** does the library remember anything about the text between two calls?

**What I say:** "Each call starts from scratch, so it's like Approach 1 with a fast loop. For 100,000 random patterns with five letters and a random text of 100,000 letters, the calls took about 6 seconds on my laptop. My solution took about 0.1 seconds for the same input."

**Nuance:** for a few hundred patterns, `contains` is the best choice. The documentation of `String` doesn't promise a running time, so I measure instead of guessing.

### About the sort

#### Why must the counting sort be stable?

**What they are testing:** whether you understand sorting by two keys.

**How to reason:** what holds the information about the back halves during the second sort?

**What I say:** "Only the order of the list. The second sort looks at the front ranks alone. If two suffixes have the same front rank, their order in the list is the order of their back halves. A sort that mixes equal entries would destroy it."

**Nuance:** you could also sort one number that contains both ranks, front · (n + 1) + back, as a `long`. Then stability doesn't matter, but you need a general sort, with O(n log² n) in total.

#### When would you prefer Aho-Corasick?

**What they are testing:** whether you can compare two good tools.

**How to reason:** ask which side is fixed, the text or the patterns.

**What I say:** "A suffix array prepares the text. It's right for one text and patterns that come later. Aho-Corasick prepares the patterns. It's right for a fixed list of patterns and many texts, or a text that comes as a stream. In this problem both are known, so both work."

**Nuance:** memory is another difference: about 2 MB for the suffix array, and 52 MB for the table of the automaton in the worst case.

## 10. Follow-up questions the interviewer might ask

**"How often does each pattern appear?"**
The matching suffixes stand in one block. Search its beginning and its end, O(|p| log n) per pattern and no extra space. See [[cses-counting-patterns|Counting Patterns]].

**"Where does it appear first?"**
Take the smallest starting place in the block, with a table for range minimums: O(|p| log n) per pattern, O(n log n) space. See [[cses-pattern-positions|Pattern Positions]].

**"Print all places of a pattern."**
Walk through the block and sort the starting places. For c occurrences, that is O(|p| log n + c log c) time and O(c) space.

**"The patterns come one by one, and each must be answered at once."**
Nothing changes in Approach 5. The array depends only on the text. O(|p| log n) per pattern. Aho-Corasick and the passes per length would need all patterns first.

**"Letters are added at the end of the text between the questions."**
A suffix array would have to be rebuilt. A suffix automaton can be extended by one letter in O(1) amortized time for a fixed alphabet, and it answers a pattern in O(|p|). [[cses-distinct-substrings|Distinct Substrings]] explains it. O(n) states, each with up to 26 arrows.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Stopping at KMP.** It makes one search linear. With 500,000 patterns, that's still 5 · 10^10 steps.
- **Testing the sort only with random texts.** Random suffixes differ after a few letters. `ababab…` is the test that counts.
- **Believing that a sorted list of all substrings is needed.** The suffixes are enough, because every substring is the beginning of a suffix.
- **Looking for a suffix that is equal to the pattern.** For Example 2, a program with `equals` in the last check prints NO, NO, YES, NO (verified). Only `ana` is a suffix itself.

### Implementation mistakes

> [!MISTAKE] Putting the suffixes without a back half last
> A word that ends early comes first in a dictionary. If these places are added after the others, `banana` is sorted wrongly, and Example 2 prints NO for `nan` (verified). Example 1 is still right.

- **Leaving out the check `lo < order.length`.** For `z` in `banana`, the program ends with an `ArrayIndexOutOfBoundsException` (verified). Both examples work.
- **Comparing without looking at the end of the text.** `bananas` in Example 2 leads to a `StringIndexOutOfBoundsException` (verified).
- **Writing the new ranks into the old array.** The next comparison of pairs then mixes old and new ranks. Example 2 prints NO for `nan` (verified).
- **Building suffixes with `substring` for the comparison.** In current versions of Java, it copies the letters. All suffixes together have 5 · 10^9 letters.
- **In Aho-Corasick: not passing the marks along the links.** Example 2 prints NO four times (verified), because no pattern is visited directly.

## 12. Pattern recognition

**The pattern:** one fixed text, many questions about its substrings. A substring is the beginning of a suffix. So sort the suffixes once, and answer by binary search.

**Signals in the problem statement:**

- One long string and many short ones, with a limit on the total length.
- Questions like "does it appear", "how often", "where".
- n about 10^5, so that n log n is fine but n · k is not.
- Dictionary order of substrings.

**Related problems in this list:**

- [[cses-counting-patterns|Counting Patterns]]: the same input, count the places.
- [[cses-pattern-positions|Pattern Positions]]: the same input, find the first place.
- [[cses-string-matching|String Matching]]: one pattern only, with KMP and hashing.
- [[cses-repeating-substring|Repeating Substring]]: compares neighbours in the suffix array.
- [[nc-implement-trie|Implement Trie]]: the tree of letters behind the alternative.

**Takeaway:** prepare the side that stays the same. Here it's the text, and its sorted suffixes work like a dictionary.

## 13. 60-second revision card

**Key insight:** a pattern appears exactly if a suffix begins with it. In the sorted list of suffixes, a binary search finds the only place to check.

**Invariant:** at the start of a round, the order and the ranks are right for the first h letters. The pair (rank[i], rank[i + h]) describes 2h letters.

**Complexity:** O(n log n) for the array, O(|p| log n) per pattern, O(n) space.

**Code skeleton:**

```java title="Finding Patterns with a suffix array"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.Arrays;

public class Main {
    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        String text = in.readLine().trim();
        int k = Integer.parseInt(in.readLine().trim());
        int[] order = suffixArray(text);
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < k; i++) {
            String pattern = in.readLine().trim();
            out.append(contains(text, order, pattern) ? "YES" : "NO").append('\n');
        }
        System.out.print(out);
    }

    static int[] suffixArray(String text) {
        int n = text.length();
        int[] order = new int[n], rank = new int[n], byBack = new int[n], fresh = new int[n];
        int[] place = new int[Math.max(n, 26) + 2];
        for (int i = 0; i < n; i++) {
            rank[i] = text.charAt(i) - 'a' + 1;
            byBack[i] = i;
        }
        sortByRank(byBack, rank, place, order);
        int different = 0;
        for (int half = 1; half < n && different < n; half *= 2) {
            int size = 0;
            for (int i = n - half; i < n; i++) byBack[size++] = i;
            for (int i : order) if (i >= half) byBack[size++] = i - half;
            sortByRank(byBack, rank, place, order);
            different = 0;
            for (int r = 0; r < n; r++) {
                int i = order[r], before = r == 0 ? -1 : order[r - 1];
                if (r == 0 || rank[i] != rank[before] || back(rank, i + half) != back(rank, before + half)) different++;
                fresh[i] = different;
            }
            int[] old = rank;
            rank = fresh;
            fresh = old;
        }
        return order;
    }

    static int back(int[] rank, int i) {
        return i < rank.length ? rank[i] : 0;
    }

    static void sortByRank(int[] from, int[] rank, int[] place, int[] to) {
        Arrays.fill(place, 0);
        for (int r : rank) place[r + 1]++;
        for (int r = 1; r < place.length; r++) place[r] += place[r - 1];
        for (int i : from) to[place[rank[i]]++] = i;
    }

    static boolean contains(String text, int[] order, String pattern) {
        int lo = 0, hi = order.length;
        while (lo < hi) {
            int mid = (lo + hi) / 2;
            if (compare(text, order[mid], pattern) < 0) lo = mid + 1;
            else hi = mid;
        }
        return lo < order.length && compare(text, order[lo], pattern) == 0;
    }

    static int compare(String text, int start, String pattern) {
        for (int i = 0; i < pattern.length(); i++) {
            if (start + i == text.length()) return -1;
            int difference = text.charAt(start + i) - pattern.charAt(i);
            if (difference != 0) return difference;
        }
        return 0;
    }
}
```

**Main traps:**

- Behind the end of the text, the rank is 0, and these suffixes come first.
- The new ranks need their own array.
- The search can end behind the last suffix.
- Compare only as many letters as the pattern has.

**What to say in one breath:** "A pattern is in the text exactly if a suffix begins with it. I sort all suffixes by doubling: with ranks for h letters, a pair of ranks gives 2h letters, and counting sort handles a round in linear time. Then I search the first suffix that isn't smaller than the pattern and check its beginning. That's n log n once, and about 17 short comparisons per pattern."
