---
problemId: cses-substring-distribution
title: Substring Distribution
source: cses
sourceUrl: https://cses.fi/problemset/task/2110
difficulty: medium
patterns: [strings, suffix-array, lcp-array, difference-array, suffix-automaton]
relatedLessons: [a2-prefix-suffix, a2-hashing, a12-prefix-matching, a3-counting-sort, a1-time-complexity]
companies: []
timeToSolve: 40
---

## 1. Problem restatement

You get one string of length n. For each length 1, 2, …, n, count how many different substrings of this length the string has. Print the n numbers in one line. The same text at several places counts once.

**Example 1** (the CSES example)

```text
Input     Output
abab      2 2 2 1
```

Length 1: a, b. Length 2: ab, ba. Length 3: aba, bab. Length 4: abab.

**Example 2** (an extra example)

```text
Input     Output
aabaa     2 3 3 2 1
```

Length 1: a, b. Length 2: aa, ab, ba. Length 3: aab, aba, baa. Length 4: aaba, abaa. Length 5: aabaa.

**What the problem statement guarantees**

- 1 ≤ n ≤ 10^5.
- The string contains only the letters a–z.
- Time limit: 1 second (memory limit 512 MB).

## 2. Practice first: try it before reading on

If you have not solved this yet, stop here and try. One length alone is not hard. The task is to get all n lengths at once.

**How to practise**

1. Set a timer for 40 minutes and talk out loud.
2. Write a solution for one length. What does it cost for all lengths together?
3. How many places does length L have? When is the answer smaller than that?
4. For `aabaa`, choose one start and make the substring longer and longer. From which length on is it new?

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> Don't go length by length. Go start by start. If the substring with 3 letters from this start is new, the longer ones from the same start are new too. So each start is responsible for a connected range of lengths.

> [!HINT] Hint 2: the kind of tool you need
> Take the starts in the order of the sorted suffixes (a suffix array). How many letters a suffix shares with the one before it (the LCP array) tells you where its range begins. To add 1 to many ranges quickly, use a difference array.

> [!HINT] Hint 3: almost the whole plan
> The suffix at place j brings one new substring for each length from lcp[j] + 1 to n − sa[j]. Add 1 at the first length of this range and subtract 1 behind the last one. After all suffixes, running sums give the counts.

**Check yourself before revealing the walkthrough**

- [ ] `abab` gives 2 2 2 1
- [ ] `aaaa` gives 1 1 1 1, and `abcd` gives 4 3 2 1
- [ ] The last number is always 1
- [ ] I can say why the lengths of one start form a range without a gap
- [ ] My arrays are large enough for the subtraction behind length n

## 3. Interview script: understand the problem (≈3 min)

**Me:** For each length, I count different texts, not places?

**Interviewer:** Yes.

**Me:** So for length L there are n − L + 1 places, and the answer is at most that. It's also at most 26^L. And for length n, it is always 1.

**Interviewer:** Correct. Are these bounds the answer?

**Me:** No, `aaaa` has only one substring for each length. The answer depends on how much repeats. Do you want all numbers in one line?

**Interviewer:** Yes, with spaces between them.

**Me:** Let me do `aabaa` by hand. I list the substrings by start.

```text
length       1     2     3      4      5
start 0      a     aa    aab    aaba   aabaa
start 1     (a)    ab    aba    abaa
start 2      b     ba    baa
start 3     (a)   (aa)
start 4     (a)
new          2     3     3      2      1
```

**Me:** The known ones are in parentheses. In each row, they stand at the left. If `aa` is known from an earlier start, then its beginning `a` is known from there too. So each start has a border: up to this length known, and new from there on.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| n ≤ 10^5 | n lengths with up to n places each: 5 · 10^9 pairs. Too many to look at one by one. |
| Time limit 1 s | O(n log n) is the goal. |
| Letters a–z | Counting sort and tables with 26 places are possible. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| Different texts are counted | I must recognise repetitions. |
| n numbers in one line | Each count is at most n and fits into an `int`. I build the line in one `StringBuilder`. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| No space at the end of the line is needed | The stored official outputs have one there, but judges usually ignore it. |

### Edge cases I will keep in mind

- One letter: the answer is `1`.
- All letters equal: every count is 1.
- All letters different: n, n − 1, …, 1.
- A string that repeats completely, such as `abcabc`.

## 4. Think out loud: from first idea to best solution

> "First I count each length on its own with a set. Then I avoid copying strings by giving equal substrings the same number, and extending them by one letter. Both look at every pair of start and length. In the end, I turn the question around: for one start, which lengths are new? That's a range, and ranges can be added with two steps."

### Approach 1: One set per length (too slow)

#### What I say out loud

> "For each length, I cut out the substring at every place and put it into a set. The size of the set is the answer for this length."

#### Intuition

The set does what the statement asks for: equal texts are stored once.

#### Algorithm

1. For each length from 1 to n, create an empty set.
2. Add the substring of this length from every start.
3. Print the size of the set.

#### Why it is correct

All substrings of the length are added, and the set keeps each text once.

#### Dry run

`aabaa`:

| Length | Substrings from start 0, 1, 2, … | Different ones |
|---|---|---|
| 1 | a, a, b, a, a | 2 |
| 2 | aa, ab, ba, aa | 3 |
| 3 | aab, aba, baa | 3 |
| 4 | aaba, abaa | 2 |
| 5 | aabaa | 1 |

#### Java code

```java title="Approach 1: one set per length (only for small inputs)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.HashSet;
import java.util.Set;

public class Main {
    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        String s = in.readLine().trim();
        int n = s.length();
        StringBuilder out = new StringBuilder();
        for (int length = 1; length <= n; length++) out.append(countDistinct(s, length)).append(' ');
        System.out.println(out.toString().trim());
    }

    static int countDistinct(String s, int length) {
        Set<String> seen = new HashSet<>();
        for (int from = 0; from + length <= s.length(); from++) seen.add(s.substring(from, from + length));
        return seen.size();
    }
}
```

#### Time complexity

**O(n³)** expected, assuming that hash codes spread well. There are n(n + 1)/2 substrings, and each one is copied and hashed letter by letter. For n = 100,000, all of them together have about n³/6 ≈ 1.7 · 10^14 letters.

#### Space complexity

**O(n²)** letters for one set: for a length near n/2, there can be n/2 strings with n/2 letters.

#### The bridge to the next approach

> "For length 4, I read all letters again, although I did the same for length 3. A substring of length 4 is a substring of length 3 plus one letter. If I had a short name for each text of length 3, I would only have to compare a name and a letter."

### Approach 2: Extend names by one letter (too slow)

#### What I say out loud

> "Each start has a name, a number. Two starts have the same name exactly if their substrings of the current length are equal. To go to the next length, I look at the pair of the old name and the next letter. Equal pairs get the same new name. The number of names is the answer."

#### Intuition

The names for `aabaa` when the length grows from 1 to 2:

```text
start                 0        1        2        3       4
length 1              a        a        b        a       a
name                  0        0        1        0       0
pair (name, letter)   (0,a)    (0,b)    (1,a)    (0,a)   too short
length 2              aa       ab       ba       aa
new name              0        1        2        0
```

Notice that the texts are never compared. The starts 0 and 3 have the same pair, so their longer substrings are equal too.

#### Algorithm

1. For length 0, all starts have the name 0, for the empty text.
2. For each length, go through the starts that are long enough. The pair (old name, next letter) becomes a key: 26 · name + letter.
3. If the key is new in this round, it gets the next free number. Store this number as the new name of the start.
4. The count of numbers is the answer for this length.

#### Why it is correct

Two substrings of length L are equal exactly if their first L − 1 letters are equal and their last letters are equal. By the rule for the names, the first part means that the old names are equal. So equal pairs belong exactly to equal substrings. This starts right with the empty text and stays right in each round.

A name is always smaller than n, so the key is smaller than 26 · n. The array `round` remembers in which round a key was last used, so nothing must be cleared.

#### Dry run

`aabaa`. Names in parentheses are old: the start is too short for this length and isn't used any more.

| Length | Names of the starts 0–4 | Answer |
|---|---|---|
| 1 | 0, 0, 1, 0, 0 | 2 |
| 2 | 0, 1, 2, 0, (0) | 3 |
| 3 | 0, 1, 2, (0), (0) | 3 |
| 4 | 0, 1, (2), (0), (0) | 2 |
| 5 | 0, (1), (2), (0), (0) | 1 |

#### Java code

```java title="Approach 2: extend names by one letter (only for small inputs)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;

public class Main {
    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        String s = in.readLine().trim();
        int n = s.length();
        int[] name = new int[n];                            // equal substrings have equal names; length 0: all 0
        int[] given = new int[26 * n], round = new int[26 * n];
        StringBuilder out = new StringBuilder();
        for (int length = 1; length <= n; length++) {
            out.append(extendNames(s, length, name, given, round)).append(' ');
        }
        System.out.println(out.toString().trim());
    }

    /** Turns the names for length - 1 into names for length, and returns how many there are. */
    static int extendNames(String s, int length, int[] name, int[] given, int[] round) {
        int names = 0;
        for (int from = 0; from + length <= s.length(); from++) {
            int key = 26 * name[from] + s.charAt(from + length - 1) - 'a';
            if (round[key] != length) {                     // this pair is new for this length
                round[key] = length;
                given[key] = names++;
            }
            name[from] = given[key];
        }
        return names;
    }
}
```

#### Time complexity

**O(n²)** for every input: one step per pair of start and length. For n = 100,000, that's 5 · 10^9 steps. By the rough rule of 10^8 simple steps per second, it takes most of a minute.

#### Space complexity

**O(26 · n)** for the two tables: 5.2 million `int` values or about 21 MB for n = 100,000.

#### The bridge to the next approach

> "This is exact and has no hashing. But n rounds are too many. Names have another use: if I join two names of length 4, I get names of length 8. This doubling builds the suffix array in 17 rounds. But then I no longer see each length. So I need a way to get all lengths from the sorted suffixes at once. My table from the beginning helps: for each start, the new lengths form one range."

### Approach 3: Ranges of new lengths from the LCP array (recommended)

#### What I say out loud

> "I sort the suffixes and compute the LCP array. The suffix at place j shares lcp[j] letters with the one before it. Its beginnings up to this length are known, and all longer ones are new. So it adds 1 to each length from lcp[j] + 1 to its full length. I mark the start and the end of this range in a difference array. A running sum gives all answers."

#### Intuition

The **suffix array** `sa` lists the starts of all suffixes in alphabetical order; [[cses-finding-patterns|Finding Patterns]] builds it by doubling. `lcp[j]` is the number of equal first letters of neighbours in this order; [[cses-repeating-substring|Repeating Substring]] computes it in O(n). For `aabaa`, each suffix covers a range of lengths:

```text
 j   sa[j]   suffix   lcp[j]   length   1   2   3   4   5
 0     4     a          0               #
 1     3     aa         1               .   #
 2     0     aabaa      2               .   .   #   #   #
 3     1     abaa       1               .   #   #   #
 4     2     baa        0               #   #   #
                                       --------------------
                     number of #        2   3   3   2   1
```

Notice that each column counts the different substrings of one length. A dot is a beginning that the row above has too.

I don't want to fill in every `#`, because there can be n²/2 of them. A **difference array** stores only the changes ([[a2-prefix-suffix|prefix sums]] turn them back into the counts): +1 where a range begins, −1 behind its end.

```mermaid title="From the string to the counts"
flowchart LR
    A["string aabaa"] --> B["sorted suffixes 4, 3, 0, 1, 2"]
    B --> C["LCP 0, 1, 2, 1, 0"]
    C --> D["ranges 1–1, 2–2, 3–5, 2–4, 1–3"]
    D --> E["changes +2, +1, 0, −1, −1"]
    E --> F["running sums 2, 3, 3, 2, 1"]
```

Notice the last step: 2, 2 + 1, 3 + 0, 3 − 1, 2 − 1.

#### Algorithm

1. Build the suffix array and the LCP array.
2. For each place j, add 1 to `change[lcp[j] + 1]` and subtract 1 from `change[n - sa[j] + 1]`.
3. Go through the lengths from 1 to n. Add `change[length]` to a running count and print it.

#### Why it is correct

**Every different substring gets exactly one `#`.** Take a text t with L letters. The suffixes that begin with t stand together in the sorted order, because words with the same beginning do. For the first of them, the suffix before it doesn't begin with t, so its lcp is smaller than L. It has at least L letters, so L is in its range. For every other one, the suffix before it also begins with t, so its lcp is at least L, and L is not in its range. So t is counted once, at the length L.

**Nothing else is counted:** each `#` in the row j at length L stands for the first L letters of this suffix, which is a real substring.

**The ranges are never reversed:** the lcp is always smaller than n − `sa[j]`, the length of the suffix. If it were equal, the whole suffix would be the beginning of the longer one before it. Then it would be the smaller word and stand first. So each suffix brings at least one new length: the whole suffix.

**The difference array is right:** the running sum at a length has received +1 from all ranges that began up to there, and −1 from all that ended before. What is left is the number of ranges that contain this length.

**The 30-second version to say to the interviewer:**

> "Each substring is the beginning of a suffix. In sorted order, a suffix shares its first lcp letters with the one before, so these beginnings are known. All longer ones are new. So a suffix adds one new substring for each length from lcp plus 1 to its own length. That's a range update. With a difference array, each range takes two steps, and the running sums are the answers. The total is O(n log n) for sorting the suffixes."

#### Dry run

`aabaa`. The sorting takes two rounds:

| Sorted by | `sa` | Ranks of the suffixes 0–4 | Different ranks |
|---|---|---|---|
| first 2 letters (`half = 1`) | 4, 0, 3, 1, 2 | 1, 2, 3, 1, 0 | 4 |
| first 4 letters (`half = 2`) | 4, 3, 0, 1, 2 | 2, 3, 4, 1, 0 | 5: finished |

The ranges:

| j | `sa[j]` | `lcp[j]` | New lengths | +1 at | −1 at |
|---|---|---|---|---|---|
| 0 | 4 | 0 | 1 to 1 | 1 | 2 |
| 1 | 3 | 1 | 2 to 2 | 2 | 3 |
| 2 | 0 | 2 | 3 to 5 | 3 | 6 |
| 3 | 1 | 1 | 2 to 4 | 2 | 5 |
| 4 | 2 | 0 | 1 to 3 | 1 | 4 |

The running sums:

| Length | 1 | 2 | 3 | 4 | 5 | 6 |
|---|---|---|---|---|---|---|
| `change` | 2 | 1 | 0 | −1 | −1 | −1 |
| Count | 2 | 3 | 3 | 2 | 1 | not printed |

#### Java code

```java title="Approach 3: ranges of new lengths from the LCP array (recommended)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;

public class Main {
    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        String s = in.readLine().trim();
        int n = s.length();
        int[] sa = suffixArray(s), lcp = lcpArray(s, sa);
        int[] change = new int[n + 2];                      // change[l] = count for l minus count for l - 1
        for (int j = 0; j < n; j++) {
            change[lcp[j] + 1]++;                           // new lengths: lcp + 1 up to the whole suffix
            change[n - sa[j] + 1]--;
        }
        StringBuilder out = new StringBuilder();
        int count = 0;
        for (int length = 1; length <= n; length++) {
            count += change[length];
            out.append(count).append(' ');
        }
        System.out.println(out.toString().trim());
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

**O(n log n)** in the worst case, for at most ⌈log₂ n⌉ rounds of sorting (17 for n = 100,000). The LCP array, the ranges and the running sums are O(n) together.

#### Space complexity

**O(n)** for the arrays.

#### The bridge to the alternative

> "This is a complete answer. The ranges have a second source. In a suffix automaton, each state stands for substrings of all lengths in a range. If I have the automaton already, I can read the ranges from it and skip the sorting."

### Alternative: Ranges from the suffix automaton

#### What I say out loud

> "In the automaton, a state is a group of substrings with the same end positions. It contains exactly one string for each length from len of its link plus 1 to its own len. I add these ranges to the same difference array."

#### Intuition

[[cses-distinct-substrings|Distinct Substrings]] explains and builds the **suffix automaton**. Here I need only one fact: each different substring belongs to exactly one state v, and the strings of v have the lengths `len[link[v]] + 1` to `len[v]`, one string per length. The **suffix link** `link[v]` leads to the state with the next shorter endings.

For `aabaa`, only with the suffix links:

```mermaid title="States of aabaa: an arrow is a suffix link"
flowchart RL
    A["1: a (length 1)"] --> S["0: start, len 0"]
    B["2: aa (length 2)"] --> A
    C["3: aab, ab, b (1 to 3)"] --> S
    D["4: aaba, aba, ba (2 to 4)"] --> A
    E["5: aabaa, abaa, baa (3 to 5)"] --> B
```

Notice that each range begins directly behind the longest length of the state that the link leads to. The ranges are 1–1, 2–2, 1–3, 2–4 and 3–5. These are the same five ranges as in Approach 3, in another order.

#### Algorithm

1. Build the automaton, letter by letter.
2. For each state v except the start, add 1 to `change[len[link[v]] + 1]` and subtract 1 from `change[len[v] + 1]`.
3. Print the running sums.

#### Why it is correct

Each different substring is in exactly one state, and a state has one string for each length in its range. So the number of ranges that contain L is the number of different substrings of length L.

#### Dry run

`aabaa`:

| State | `len` | Link, and its `len` | Range | Strings |
|---|---|---|---|---|
| 1 | 1 | 0, 0 | 1 to 1 | a |
| 2 | 2 | 1, 1 | 2 to 2 | aa |
| 3 | 3 | 0, 0 | 1 to 3 | b, ab, aab |
| 4 | 4 | 1, 1 | 2 to 4 | ba, aba, aaba |
| 5 | 5 | 2, 2 | 3 to 5 | baa, abaa, aabaa |

Length 1 is in two ranges, the lengths 2 and 3 in three, length 4 in two and length 5 in one: `2 3 3 2 1`.

#### Java code

```java title="Alternative: ranges from the suffix automaton"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;

public class Main {
    static int[] next;                                      // next[26 * v + c]: the arrow of state v with letter c
    static int[] link, len;                                 // suffix link and longest length of each state
    static int states;

    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        String s = in.readLine().trim();
        int n = s.length();
        build(s);
        int[] change = new int[n + 2];                      // change[l] = count for l minus count for l - 1
        for (int v = 1; v < states; v++) {
            change[len[link[v]] + 1]++;                     // state v has one string of each of these lengths
            change[len[v] + 1]--;
        }
        StringBuilder out = new StringBuilder();
        int count = 0;
        for (int length = 1; length <= n; length++) {
            count += change[length];
            out.append(count).append(' ');
        }
        System.out.println(out.toString().trim());
    }

    static void build(String s) {
        int n = s.length(), last = 0;
        next = new int[26 * 2 * n];                         // 0 = no arrow, because no arrow leads to the start
        link = new int[2 * n];
        len = new int[2 * n];
        link[0] = -1;                                       // state 0 is the start, the empty string
        states = 1;
        for (int i = 0; i < n; i++) {
            int c = s.charAt(i) - 'a', cur = states++, p = last;
            len[cur] = len[last] + 1;
            while (p != -1 && next[26 * p + c] == 0) {
                next[26 * p + c] = cur;
                p = link[p];
            }
            if (p != -1) {
                int q = next[26 * p + c];
                link[cur] = len[q] == len[p] + 1 ? q : split(p, q, c);
            }                                               // otherwise link[cur] stays 0
            last = cur;
        }
    }

    /** Moves the strings of q with at most len[p] + 1 letters into a new state. */
    static int split(int p, int q, int c) {
        int copy = states++;
        len[copy] = len[p] + 1;
        System.arraycopy(next, 26 * q, next, 26 * copy, 26);
        link[copy] = link[q];
        link[q] = copy;
        while (p != -1 && next[26 * p + c] == q) {
            next[26 * p + c] = copy;
            p = link[p];
        }
        return copy;
    }
}
```

#### Time complexity

**O(26 · n)** for building the automaton, and O(n) for the rest.

#### Space complexity

**O(26 · n)**: at most 2n states with 26 arrows, about 21 MB for n = 100,000.

## 5. Comparison table

n = length of the string. The alphabet has 26 letters.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. One set per length | O(n³), assuming good hash codes | O(n³) or worse with many collisions | O(n²) letters |
| 2. Extend names | O(n²) | O(n²) | O(26 · n) |
| 3. Ranges from the LCP array | O(n log n) | O(n log n) | O(n) |
| Alternative: ranges from the automaton | O(26 · n) | O(26 · n) | O(26 · n) |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. One set per length | Short, easy to trust | Copies all substrings | As a checker for small strings |
| 2. Extend names | Exact without hashing, few lines | n rounds | For n up to some ten thousand, or if only short lengths are asked |
| 3. Ranges from the LCP array | Little memory, short proof | Needs the suffix array code | The answer in an interview |
| Alternative: ranges from the automaton | Shorter code, linear | Harder to explain | If you know the automaton well |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 3. The new idea is small and easy to draw: every suffix is responsible for one range of lengths. The rest is standard code.

**Is it optimal?** The output alone has n numbers, so Ω(n) is a lower bound. The automaton reaches O(n) for a fixed alphabet. For n = 100,000, both programs took between 0.06 and 0.2 seconds on my laptop, start of Java included.

**When another one is better:** if only lengths up to a small number m are asked, Approach 2 with m rounds is O(m · n) and much shorter.

**Where to stop:** after Approach 3.

## 7. Interview script: code it and test it

### What I say while coding

> "The array `change` has n + 2 places. The lengths go from 1 to n, and the −1 for the longest suffix goes to n + 1."

> "`lcp[0]` is 0. So the first suffix brings all its lengths, without a special case."

> "I collect the numbers in one `StringBuilder`. Printing 100,000 numbers one by one is slow."

### Testing out loud

**A normal case, `abab`:** the sorted starts are 2, 0, 3, 1, and `lcp` is 0, 2, 0, 1. The ranges are 1–2, 3–4, 1–1 and 2–3. The changes are 2, 0, 0, −1. It prints `2 2 2 1`. Correct.

**One letter, `a`:** one range, 1–1. It prints `1`. Correct.

**All equal, `aaaa`:** the ranges are 1–1, 2–2, 3–3 and 4–4. It prints `1 1 1 1`. Correct.

**All different, `abcd`:** the ranges are 1–4, 1–3, 1–2 and 1–1. It prints `4 3 2 1`. Correct.

**Complete repetition, `abcabc`:** the ranges are 1–3, 4–6, 1–2, 3–5, 1–1 and 2–4. It prints `3 3 3 3 2 1`. Correct.

**A check that always works:** the last number is 1. And the sum of all numbers is the answer of [[cses-distinct-substrings|Distinct Substrings]]: 11 for `aabaa`.

**Official tests:** this site stores 2 CSES tests for this problem, with 9 and 17 letters. All programs pass them. I also compared all programs with one set per length on every string over a, b up to 9 letters and over a, b, c up to 6 letters. The two fast ones also ran with n = 100,000.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 3 min | Different texts, output in one line |
| One length at a time | 5 min | Set, then names |
| Turn the question around | 7 min | Table by start: known on the left, new on the right |
| Suffix array and LCP | 6 min | Why the neighbour is enough |
| Code | 13 min | Suffix array, LCP array, difference array |
| Test | 4 min | `abab`, `aaaa`, `abcd` |
| Follow-ups | 7 min | Occurrences, one length only |

**Where the time should go:** into turning the question around, from "which substrings has this length" to "which lengths does this start bring".

**If you get stuck:**

1. Draw the table for `aabaa` with one row per start. Mark what is new. The ranges become visible.
2. If you know the total number of different substrings from the LCP array, ask which part of the formula belongs to which length.
3. If you forget the difference array, add 1 to each length in a loop. It's correct, but O(n²). Then improve it.

## 9. Interviewer challenges

### About the ranges

#### Why do the new lengths of a suffix have no gap?

**What they are testing:** the base of the range idea.

**How to reason:** suppose a long beginning is known. What about its shorter beginnings?

**What I say:** "If the first 5 letters of this suffix occurred in an earlier suffix, then the first 4 letters occurred there too. So the known lengths are 1 up to some border. Everything longer is new. The border is the LCP value."

**Nuance:** for the order of the text, there is also such a border, but it's harder to compute: it is the largest common beginning with any earlier start. In sorted order, the neighbour is enough.

#### Can you write the answer without ranges, directly with the LCP array?

**What they are testing:** whether you see the same thing from another side.

**How to reason:** for a length L, count all places and subtract those that repeat.

**What I say:** "Length L has n − L + 1 places. A place repeats something exactly if its suffix has an lcp of at least L. So the answer is n − L + 1 minus the number of lcp values that are at least L. I count the lcp values in buckets and sum them from the back."

**Nuance:** it's the same complexity. I used this formula as an independent check in my tests.

### About other views

#### Why not use hashes for each length?

**What they are testing:** whether you check the cost for all lengths, not for one.

**How to reason:** a rolling hash makes one length O(n). How many lengths are there?

**What I say:** "One length takes O(n) with a rolling hash. But there are n lengths, so it's O(n²), the same as my names in Approach 2. The names are exact, and hashes can collide. Then the count would be too small."

**Nuance:** binary search doesn't help here. In [[cses-repeating-substring|Repeating Substring]], the lengths have an order of yes and no. Here I need the count for every length.

#### Do the numbers have a certain shape? Can they go up again after going down?

**What they are testing:** whether you explore the result, and separate a guess from a proof.

**How to reason:** look at examples: `2 3 3 2 1`, `3 3 3 3 2 1`, `4 3 2 1`.

**What I say:** "From one length to the next, the count can fall by at most 1. Each substring of length L that has a place where it can be extended gives at least one of length L + 1. Only the ending of the string may have no extension. In my examples, the counts first rise, then stay, then fall. I'd have to prove that before I rely on it."

**Nuance:** my solution doesn't need this property. Don't build a solution on a pattern that you have only seen in examples.

## 10. Follow-up questions the interviewer might ask

**"How many different substrings are there in total?"**
Add all counts, in a `long`. Or use n(n + 1)/2 minus the sum of the LCP array: [[cses-distinct-substrings|Distinct Substrings]]. O(n log n) time, O(n) space.

**"For each length, how often does the most frequent substring occur?"**
In the automaton, compute for each state how many end positions it has: 1 for each state that was created for a letter, 0 for a copy, then add the values along the links, from long to short. For each length, take the largest value of all states with exactly this `len`, and then go from n down to 1 with a running maximum. The maximum is right because a shorter beginning occurs at least as often. O(26 · n) time and space.

**"Count only substrings that occur at least twice, per length."**
Take the sorted suffixes. A repeated text of length L is counted where `lcp` rises from below L to at least L. So the place j adds the range from `lcp[j - 1] + 1` to `lcp[j]`, if it's not empty. O(n) after the arrays are built.

**"Only the length L is asked."**
Count the places j with `lcp[j]` < L and n − `sa[j]` ≥ L. Or slide a window with a rolling hash over the string and use a set: O(n) expected, O(n) space, with a small risk of collisions.

**"Letters are added at the end, and the counts must stay up to date."**
With the automaton, a new letter brings the range from `len[link[cur]] + 1` to `len[cur]`. Adding a range and asking for one count is a job for a Fenwick tree, see [[cses-range-update-queries|Range Update Queries]]. O(log n) more per letter, O(26 · n) space.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Counting places.** Without the LCP values, every suffix brings all its lengths, and `abab` gives `4 3 2 1` (verified).
- **Treating each length as a separate problem.** Then even O(n) per length is too slow for n lengths.
- **Assuming that short substrings always exist in full number.** For length 2, there could be 26² texts, but a string of equal letters has only one.

### Implementation mistakes

> [!MISTAKE] Ending the range one place too early
> The −1 belongs **behind** the last length, at n − `sa[j]` + 1. If it is at n − `sa[j]`, the whole suffix is not counted. `abab` gives `1 1 1 0` (verified). The last number must always be 1, so this is easy to notice.

- **Starting the range at `lcp[j]`.** This length is known already. `abab` gives `1 1 0 -1` (verified).
- **An array with n + 1 places.** The longest suffix writes to index n + 1. `abab` ends with an `ArrayIndexOutOfBoundsException` (verified).
- **Forgetting `same--` in the LCP function.** `abab` gives `2 1 2 1` (verified).
- **In Approach 2: not separating the rounds.** If a key from an earlier round counts as known, no new name is counted. `abab` gives `2 1 0 0` (verified).

## 12. Pattern recognition

**The pattern:** a count for each length, where each object contributes to a connected range of lengths. Find the range of each object, collect the ranges in a difference array, and sum up once.

**Signals in the problem statement:**

- "For every integer between 1 and n, print the number of …".
- One solution per value would be O(n) each, O(n²) in total.
- If an object counts for some value, it counts for all values up to its limit.

**Related problems in this list:**

- [[cses-distinct-substrings|Distinct Substrings]]: the sum of all these counts, and the automaton from the beginning.
- [[cses-repeating-substring|Repeating Substring]]: how the LCP array is computed.
- [[cses-substring-order-i|Substring Order I]]: uses the same new substrings per suffix, but in alphabetical order.
- [[cses-range-update-queries|Range Update Queries]]: the difference array, with questions in between.
- [[cses-finding-patterns|Finding Patterns]]: how the suffix array is built.

**Takeaway:** turn "which objects belong to this length" into "which lengths belong to this object".

## 13. 60-second revision card

**Key insight:** in sorted order, the suffix at place j brings exactly one new substring for each length from lcp[j] + 1 to n − sa[j].

**Invariant:** after the running sum has reached a length, it is the number of suffixes whose range contains this length.

**Complexity:** O(n log n) time, O(n) space.

**Code skeleton:**

```java title="Substring Distribution: one range of lengths per suffix"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;

public class Main {
    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        String s = in.readLine().trim();
        int n = s.length();
        int[] sa = suffixArray(s), lcp = lcpArray(s, sa);
        int[] change = new int[n + 2];
        for (int j = 0; j < n; j++) {
            change[lcp[j] + 1]++;
            change[n - sa[j] + 1]--;
        }
        StringBuilder out = new StringBuilder();
        int count = 0;
        for (int length = 1; length <= n; length++) {
            count += change[length];
            out.append(count).append(' ');
        }
        System.out.println(out.toString().trim());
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

- The range starts at lcp + 1, not at lcp.
- The −1 goes behind the last length.
- `change` needs n + 2 places.

**What to say in one breath:** "Each suffix, in sorted order, shares its first lcp letters with the one before. All its longer beginnings are new. So it adds one substring to each length from lcp plus 1 to its full length. I add these ranges with a difference array, and the running sums are the answers."
