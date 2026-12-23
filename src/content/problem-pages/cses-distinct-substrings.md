---
problemId: cses-distinct-substrings
title: Distinct Substrings
source: cses
sourceUrl: https://cses.fi/problemset/task/2105
difficulty: hard
patterns: [strings, suffix-array, lcp-array, suffix-automaton, trie]
relatedLessons: [a12-trie, a2-hashing, a3-counting-sort, a12-prefix-matching, a1-time-complexity]
companies: []
timeToSolve: 45
---

## 1. Problem restatement

You get one string of length n. A substring is a non-empty piece of neighbouring letters. Count how many different substrings the string has. If the same text occurs at several places, it counts once.

**Example 1** (the CSES example)

```text
Input     Output
abaa      8
```

The different substrings are a, b, aa, ab, ba, aba, baa and abaa. The letter `a` occurs at three places and counts once.

**Example 2** (an extra example)

```text
Input     Output
abb       5
```

The substrings are a, b, ab, bb and abb.

**What the problem statement guarantees**

- 1 ≤ n ≤ 10^5.
- The string contains only the letters a–z.
- Time limit: 1 second (memory limit 512 MB).

## 2. Practice first: try it before reading on

If you have not solved this yet, stop here and try. Listing all substrings is easy. The task is to count them without listing them.

**How to practise**

1. Set a timer for 45 minutes and talk out loud.
2. Count the pairs of start and end for n = 4 and for n = 100,000. Which type can hold the answer?
3. For `abaa`, mark each substring that you have already seen at an earlier start. What do the marked ones have in common?
4. Test with `aaaa`, with four different letters, and with one letter.

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> Fix a start and let the substring grow letter by letter. At first the substrings may be known from another start. From some length on, they are all new. It never changes back. So for each start, you need only one number.

> [!HINT] Hint 2: the kind of tool you need
> The substrings with a fixed start are the beginnings of one suffix. Sort all suffixes (a suffix array), and use the number of letters each suffix shares with the one before it (the LCP array).

> [!HINT] Hint 3: almost the whole plan
> There are n(n + 1)/2 pairs of start and end. Go through the suffixes in alphabetical order. Of the beginnings of a suffix, exactly the first lcp ones have occurred before. Subtract all lcp values from n(n + 1)/2, and use a 64-bit number.

**Check yourself before revealing the walkthrough**

- [ ] `abaa` gives 8
- [ ] `aaaa` gives 4, and `abcd` gives 10
- [ ] I can say why no repetition is missed and none is subtracted twice
- [ ] The answer for 100,000 random letters doesn't overflow
- [ ] I know how many substrings a string of length n has at most

## 3. Interview script: understand the problem (≈3 min)

**Me:** I count different texts, not places. So `a` in `abaa` counts once, although it occurs three times?

**Interviewer:** Correct.

**Me:** Does the empty string count?

**Interviewer:** No.

**Me:** But the whole string does. How large can the answer be? There are n(n + 1)/2 pairs of start and end. That's 5,000,050,000 for n = 100,000, which is more than an `int` can hold. So I need a `long`.

**Interviewer:** Right. Can you reach that number?

**Me:** Not with 26 letters, because the single letters repeat. But random letters come close. Let me do `abaa` by hand. I go start by start and cross out what I've seen before.

```text
start 0   a  ab  aba  abaa          4 new
start 1   b  ba  baa                3 new
start 2   (a)  aa                   1 new, a is known
start 3   (a)                       0 new
                                    ---
                                      8
```

**Me:** The known ones always come first in a row. If `aa` is known from another place, then `a` is known from that place too.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| n ≤ 10^5 | Up to about 5 · 10^9 different substrings. I can't create each one. |
| Time limit 1 s | O(n log n) or O(n) is the goal. |
| Memory 512 MB | No structure with one entry per substring. |
| Letters a–z | 26 arrows per node are possible, if there are only O(n) nodes. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| Equal texts count once | I must recognise repetitions. |
| The empty string doesn't count | In a tree or an automaton, the start node is left out. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| The line may have spaces at the end | I call `trim()`. |

### Edge cases I will keep in mind

- One letter: the answer is 1.
- All letters equal: one substring per length, so n.
- All letters different: nothing repeats, so n(n + 1)/2.
- A repeating pattern such as `abab`.
- An answer larger than 2^31 − 1.

## 4. Think out loud: from first idea to best solution

> "First I collect all substrings in a set. Then I store them in a tree, where equal beginnings share nodes. Both create every substring. To avoid this, I count what repeats and subtract it. If the suffixes are sorted, everything that repeats can be seen between neighbours."

### Approach 1: Put all substrings into a set (too slow)

#### What I say out loud

> "Two loops create all substrings. A hash set drops the repetitions. The answer is the size of the set."

#### Intuition

It's the definition of the task, written as code. A set keeps each text once.

#### Algorithm

1. For each start, and for each end behind it, cut out the substring.
2. Add it to a `HashSet`.
3. Print the size.

#### Why it is correct

Every non-empty substring has a start and an end, so it is added. The set compares the texts with `equals`, so equal texts are stored once.

#### Dry run

`abaa`:

| Start | Added | New ones | Size of the set |
|---|---|---|---|
| 0 | `a`, `ab`, `aba`, `abaa` | all | 4 |
| 1 | `b`, `ba`, `baa` | all | 7 |
| 2 | `a`, `aa` | `aa` | 8 |
| 3 | `a` | none | 8 |

#### Java code

```java title="Approach 1: put all substrings into a set (only for small inputs)"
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
        Set<String> seen = new HashSet<>();
        for (int from = 0; from < n; from++) collect(s, from, seen);
        System.out.println(seen.size());
    }

    static void collect(String s, int from, Set<String> seen) {
        for (int to = from + 1; to <= s.length(); to++) seen.add(s.substring(from, to));
    }
}
```

#### Time complexity

**O(n³)** expected, assuming that hash codes spread well. There are n(n + 1)/2 substrings, and creating one copies its letters. The average length is about n/3. For n = 100,000, that's about 1.7 · 10^14 letters.

#### Space complexity

**O(n³)** letters in the worst case, if most substrings are different. Already for n = 2,000 with random letters, it is more than 10^9 letters.

#### The bridge to the next approach

> "The set stores `aba` and `abaa` separately, although one is the beginning of the other. And I build each string from its first letter again. If strings with a common beginning shared their storage, a longer substring would cost only one more step."

### Approach 2: A trie of all suffixes (too slow)

#### What I say out loud

> "I insert every suffix into a trie. That's a tree in which each edge has a letter. Each node stands for one text: the letters on the way from the root. The beginnings of the suffixes are all the substrings, so each node except the root is one different substring. I count the nodes."

#### Intuition

A [[a12-trie|trie]] shares equal beginnings. For `abaa`, with the nodes numbered as the program creates them:

```mermaid title="The trie of the suffixes abaa, baa, aa and a"
flowchart TD
    R["root"] -->|a| N1["1: a"]
    R -->|b| N5["5: b"]
    N1 -->|b| N2["2: ab"]
    N1 -->|a| N8["8: aa"]
    N2 -->|a| N3["3: aba"]
    N3 -->|a| N4["4: abaa"]
    N5 -->|a| N6["6: ba"]
    N6 -->|a| N7["7: baa"]
```

Notice that there are 8 nodes below the root, one for each different substring. The suffix `a` created no node, because its way was already there.

#### Algorithm

1. Start with the root only.
2. For each suffix, walk from the root along its letters. Create a node wherever one is missing.
3. Print the number of nodes without the root.

#### Why it is correct

A node exists only if some suffix passed through it, so its text is the beginning of a suffix, and that is a substring. Each substring is the beginning of the suffix with the same start, so it has a node. And one text leads to one node only, because each node has at most one edge per letter.

#### Dry run

`abaa`:

| Suffix | Way that already exists | New nodes | Nodes without the root |
|---|---|---|---|
| `abaa` | none | 1, 2, 3, 4 | 4 |
| `baa` | none | 5, 6, 7 | 7 |
| `aa` | node 1 (`a`) | 8 | 8 |
| `a` | node 1 (`a`) | none | 8 |

#### Java code

```java title="Approach 2: a trie of all suffixes (only for small inputs)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.Arrays;

public class Main {
    static int[] child;                                     // child[26 * v + c]: from node v with letter c, 0 = none
    static int nodes;

    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        String s = in.readLine().trim();
        child = new int[26 * 16];
        nodes = 1;                                          // node 0 is the root, the empty string
        for (int from = 0; from < s.length(); from++) insertSuffix(s, from);
        System.out.println(nodes - 1);
    }

    static void insertSuffix(String s, int from) {
        int v = 0;
        for (int i = from; i < s.length(); i++) {
            int slot = 26 * v + s.charAt(i) - 'a';
            if (child[slot] == 0) {
                child[slot] = nodes++;
                if (26 * nodes > child.length) child = Arrays.copyOf(child, 2 * child.length);
            }
            v = child[slot];
        }
    }
}
```

#### Time complexity

**O(n²)** steps, one per pair of start and end, and the creation of up to n²/2 nodes with 26 places each. For n = 100,000, there are 5 · 10^9 steps.

#### Space complexity

**O(26 · n²)** in the worst case. For 100,000 random letters, I computed 4,999,757,776 different substrings with Approach 3. With 26 `int` values per node, this trie would need about 520 GB.

#### The bridge to the next approach

> "The trie has one node per answer, and there are too many answers. So I must count without creating. While inserting a suffix, I only need one number: how many of its first letters are already in the trie. The rest is new. If I insert the suffixes in alphabetical order, this number is easy: the best match is the suffix that was inserted right before."

### Approach 3: Subtract the LCP array (recommended)

#### What I say out loud

> "There are n(n + 1)/2 pairs of start and end. I subtract the ones that repeat something. I sort the suffixes. Then the beginnings of a suffix that occurred before are exactly the ones it shares with its neighbour. So I subtract the sum of the LCP array."

#### Intuition

The **suffix array** `sa` lists the starts of all suffixes in alphabetical order ([[cses-finding-patterns|Finding Patterns]] builds it by sorting the first 1, 2, 4, 8, … letters). `lcp[j]` is the number of equal first letters of the suffixes `sa[j - 1]` and `sa[j]` ([[cses-repeating-substring|Repeating Substring]] computes the whole array in O(n)). For `abaa`:

```text
 j   sa[j]   suffix   lcp[j]   beginnings, known ones in ( )    new
 0     3     a          0      a                                 1
 1     2     aa         1      (a)  aa                           1
 2     0     abaa       1      (a)  ab  aba  abaa                3
 3     1     baa        0      b  ba  baa                        3
                       ---                                      ---
                        2                                        8
```

Notice that the known ones are always the first `lcp[j]` beginnings. There are 10 beginnings in total, 2 of them are known, and 10 − 2 = 8.

#### Algorithm

1. Build the suffix array by doubling.
2. Compute the LCP array.
3. Start with n(n + 1)/2 as a `long` and subtract each `lcp[j]`.

#### Why it is correct

The suffix with the start i has n − i beginnings, and they are all different, since they have different lengths. Over all suffixes, that's n(n + 1)/2 beginnings.

Go through the suffixes in alphabetical order. I claim: a beginning of the suffix at place j occurred at an earlier place **exactly if** its length is at most `lcp[j]`.

- **Length at most `lcp[j]`:** then it is also a beginning of the suffix at place j − 1. So it occurred before.
- **It occurred at some earlier place x:** then the suffixes at x and j both begin with this text. All suffixes between them begin with it too, because in alphabetical order, words with the same beginning stand together. So the one at place j − 1 begins with it, and its length is at most `lcp[j]`.

So each different substring is counted at the first suffix that contains it as a beginning, and nowhere else.

**The 30-second version to say to the interviewer:**

> "Every substring is the beginning of a suffix. I go through the suffixes in alphabetical order and count only new beginnings. Words with the same beginning stand together, so what is known is exactly what the suffix shares with its neighbour, and that's the LCP value. So the answer is n times n plus 1 over 2, minus the sum of the LCP array. Sorting takes n log n, the LCP array is linear."

#### Dry run

`abaa`. First the sorting. One round is enough, because all ranks are different after the first 2 letters:

| Sorted by | `sa` | Ranks of the suffixes 0–3 | Different ranks |
|---|---|---|---|
| first 2 letters (`half = 1`) | 3, 2, 0, 1 | 2, 3, 1, 0 | 4: finished |

Then the LCP array, in the order of the text:

| i | Suffix | Suffix before it in `sa` | Equal letters | Stored |
|---|---|---|---|---|
| 0 | `abaa` | 2: `aa` | 1 | `lcp[2] = 1` |
| 1 | `baa` | 0: `abaa` | 0 | `lcp[3] = 0` |
| 2 | `aa` | 3: `a` | 1 | `lcp[1] = 1` |
| 3 | `a` | nobody | | `lcp[0]` stays 0 |

The count: 4 · 5 / 2 = 10, then 10 − 0 − 1 − 1 − 0 = 8.

#### Java code

```java title="Approach 3: subtract the LCP array (recommended)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;

public class Main {
    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        String s = in.readLine().trim();
        int n = s.length();
        int[] lcp = lcpArray(s, suffixArray(s));
        long count = (long) n * (n + 1) / 2;                // all pairs of start and end
        for (int same : lcp) count -= same;                 // these beginnings were counted before
        System.out.println(count);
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

**O(n log n)** in the worst case. The sorting has at most ⌈log₂ n⌉ rounds with a few passes over n numbers, so 17 rounds for n = 100,000. The LCP array and the sum are O(n).

#### Space complexity

**O(n)** for the arrays.

#### The bridge to the alternative

> "This is a complete answer. But it needs the whole string before it starts. If the letters arrive one by one, and I should know the count after each letter, sorting doesn't fit. There is a machine for this: the trie again, but with equal parts merged, so that it has O(n) nodes."

### Alternative: The suffix automaton

#### What I say out loud

> "In the trie, many subtrees are equal. I merge substrings that always end at the same places in the text. Each group becomes one state. There are fewer than 2n groups, and I can update them when a letter is added at the end. The number of substrings in a group is a difference of two lengths, and I add these up."

#### Intuition

For each substring, look at the set of its **end positions**. In `abb` (indices 0, 1, 2):

```text
substring    ends at      group
a            0            {a}
ab           1            {ab}
b            1, 2         {b}
abb, bb      2            {abb, bb}
```

Notice that `abb` and `bb` end at the same places, so they are one group: whenever `bb` occurs, there is an `a` before it. `b` also occurs without the `b` before it, so it has its own group.

Three facts make this useful:

- In one group, the shorter strings are endings of the longer ones, and no length is missing between the shortest and the longest. So for a group, I store only the **longest length**, `len`.
- If I shorten the shortest string of a group by its first letter, I get a string with more end positions. It's in another group. An arrow to that group is called the **suffix link**, `link`. The lengths in a group are therefore `len[link] + 1` to `len`. That makes `len - len[link]` different strings.
- If two strings have the same end positions, they can also be continued by the same letters. So arrows with letters go from group to group. Every way from the start state spells a substring. Together this is called the **suffix automaton**.

The interesting moment is when a group must be split. Adding the last `b` to `ab`:

```mermaid title="Before: the automaton of ab"
flowchart LR
    S["0: start"] -->|a| A["1: a, len 1"]
    S -->|b| B["2: ab and b, len 2"]
    A -->|b| B
```

```mermaid title="After: the automaton of abb"
flowchart LR
    S["0: start"] -->|a| A["1: a, len 1"]
    S -->|b| D["4: b, len 1"]
    A -->|b| B["2: ab, len 2"]
    B -->|b| C["3: abb and bb, len 3"]
    D -->|b| C
```

Notice the state 2. Before, `ab` and `b` had the same end positions. The new letter creates one more place for `b`, but not for `ab`. So `b` moves to its own state 4, and the arrow from the start now leads there. Both 2 and 3 have a suffix link to 4.

#### Algorithm

State 0 is the start with `len` 0. `last` is the state of the whole text so far. For each new letter c:

1. Create `cur` with `len[cur] = len[last] + 1`.
2. Go from `last` along the suffix links. As long as a state p has no arrow with c, add the arrow p → `cur`.
3. If there is no state left, `link[cur] = 0`.
4. Otherwise p has an arrow with c to a state q. If `len[q] == len[p] + 1`, then `link[cur] = q`.
5. Otherwise split q. Create a copy with the arrows and the link of q, and with `len[p] + 1`. The new link of q and of `cur` is the copy. All arrows with c that lead to q, from p and further along the suffix links, now lead to the copy.
6. `last = cur`.

At the end, print the sum of `len[v] - len[link[v]]` over all states except 0.

#### Why it is correct

**The count:** each substring lies in exactly one group, and a group v has one string for each length from `len[link[v]] + 1` to `len[v]`.

**The update:** the new letter creates new occurrences only for the endings of the new text. Each of them is an ending of the old text, plus c. The states on the way from `last` along the links contain all endings of the old text, from long to short.

- A state p without an arrow c: its strings plus c never occurred before. Now they end at the new place only. So they belong to `cur`.
- The first p with an arrow to q: its longest string plus c has the length `len[p] + 1`, and it has occurred before. It is the longest ending of the new text with an earlier occurrence.
- If this string is the longest one in q, all strings of q are endings of the new text. All of them get the new end position, so q stays one group.
- If q has longer strings, those are not endings of the new text. They don't get the new position. So the group must be split at the length `len[p] + 1`, and this is what the copy does. The copy can be continued in the same ways as q, so it takes over the arrows of q.

**The number of states:** each letter creates one state and at most one copy, so there are never more than 2n + 1 states with the start. The first two letters never cause a copy. So for n ≥ 2 there are at most 2n − 1 states, and arrays with 2n places are enough.

#### Dry run

`abaa`, which needs no split. The strings of `cur` are the new substrings:

| Letter | New state | States that get an arrow to it | `len`, `len` of the link | New substrings | Sum |
|---|---|---|---|---|---|
| a | 1 | 0 | 1, 0 | `a` | 1 |
| b | 2 | 1, 0 | 2, 0 | `ab`, `b` | 3 |
| a | 3 | 2 | 3, 1 (state 1) | `aba`, `ba` | 5 |
| a | 4 | 3, 1 | 4, 1 (state 1) | `abaa`, `baa`, `aa` | 8 |

`abb`, with the split from the picture:

| Letter | What happens | `len` of the states | `link` of the states | Sum |
|---|---|---|---|---|
| a | arrow 0 → 1 | 0, 1 | −1, 0 | 1 |
| b | arrows 1 → 2, 0 → 2 | 0, 1, 2 | −1, 0, 0 | 3 |
| b | arrow 2 → 3. State 0 has an arrow to q = 2, but 2 ≠ 0 + 1: split. The copy is 4, and the arrow 0 → 2 becomes 0 → 4 | 0, 1, 2, 3, 1 | −1, 0, 4, 4, 0 | 5 |

After the last letter, the terms are 1 for state 1, 2 − 1 for state 2, 3 − 1 for state 3 and 1 − 0 for state 4: 1 + 1 + 2 + 1 = 5.

#### Java code

```java title="Alternative: suffix automaton"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;

public class Main {
    static int[] next;                                      // next[26 * v + c]: the arrow of state v with letter c
    static int[] link, len;                                 // suffix link and longest length of each state
    static int states;

    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        build(in.readLine().trim());
        long count = 0;
        for (int v = 1; v < states; v++) count += len[v] - len[link[v]];
        System.out.println(count);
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

**O(26 · n)**, because a split copies 26 arrows. The two `while` loops take O(n) steps in total.

Here is the reason. Count the states on the way from `last` along the links to the start. In one step, let the first loop pass a states and the second loop b states. The way from the new `last` consists of `cur`, at most one state for those b states together (the copy), at most one state for each remaining state of the old way, and the start. So the way gets shorter by at least a + b − 3. It can never have a negative length, so all a and b together are at most about 3n.

I counted for n = 100,000. The largest sum of both loops was 286,638 steps, for random letters a and b.

#### Space complexity

**O(26 · n)**: at most 2n states with 26 arrows, 5,200,000 `int` values or about 21 MB for n = 100,000. The string `abbb…b` really needs 2n − 1 states: 199,999 in my run. Random letters a–z needed 127,222.

## 5. Comparison table

n = length of the string. The alphabet has 26 letters.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Set of substrings | O(n³), assuming good hash codes | O(n³) or worse with many collisions | O(n³) letters |
| 2. Trie of suffixes | O(n²) | O(n²), plus 26 places per node | O(26 · n²) |
| 3. Subtract the LCP array | O(n log n) | O(n log n) | O(n) |
| Alternative: suffix automaton | O(26 · n) | O(26 · n) | O(26 · n) |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Set of substrings | Four lines, easy to trust | Memory explodes | As a checker for small strings |
| 2. Trie of suffixes | Shows the structure of all substrings | One node per answer | For n up to about a thousand |
| 3. Subtract the LCP array | Little memory, a short proof | Needs the whole string first | The answer in an interview |
| Alternative: suffix automaton | Letters may arrive one by one; short code | Hard to derive under pressure | If the count is needed after each letter |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 3. Its idea fits into two sentences, and you can prove it at the whiteboard. The long part, the suffix array, is a standard tool.

**Is it optimal?** A correct program must read essentially every letter in the worst case, so there is a lower bound of Ω(n). The automaton reaches O(n) for a fixed alphabet. For n = 100,000, both took less than 0.1 seconds on my laptop, so the difference doesn't matter here.

**When the alternative is better:** for a text that grows at its end. The automaton knows the number of new substrings after each letter: `len[cur] - len[link[cur]]`.

**Where to stop:** after Approach 3. Offer the automaton if there is time. Only write it if you have practised it, because the split is easy to get wrong.

## 7. Interview script: code it and test it

### What I say while coding

> "The count starts as a `long`. I cast n before the multiplication, otherwise the product overflows before it is stored."

> "The suffix array is built by doubling. The LCP function goes through the text positions and keeps the counter from the position before, minus one."

> "`lcp[0]` is 0, because the first suffix has nobody before it. So I can subtract the whole array."

### Testing out loud

**A normal case, `abaa`:** `lcp` is 0, 1, 1, 0. The result is 10 − 2 = `8`. Correct.

**One letter, `a`:** 1 − 0 = `1`. Correct.

**All equal, `aaaa`:** the sorted suffixes are `a`, `aa`, `aaa`, `aaaa`, and `lcp` is 0, 1, 2, 3. The result is 10 − 6 = `4`. Correct.

**All different, `abcd`:** all `lcp` values are 0. The result is `10`. Correct.

**A pattern, `abab`:** the sorted starts are 2, 0, 3, 1, and `lcp` is 0, 2, 0, 1. The result is 10 − 3 = `7`. The substrings are a, b, ab, ba, aba, bab and abab. Correct.

**A large answer, 100,000 random letters:** the program printed `4999757776` for my test string. That's more than twice the largest `int`.

**Official tests:** this site stores only one CSES test for this problem, the string `a`. All programs pass it, but it proves little. So I compared all programs with a set of substrings, on every string over a, b up to 9 letters and over a, b, c up to 6 letters. I also ran the fast ones with n = 100,000.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 3 min | Different texts, no empty string, `long` |
| Set and trie | 5 min | Each node of the trie is one answer |
| Count what repeats | 6 min | Known beginnings come first |
| Sorted order | 6 min | Known = shared with the neighbour, with proof |
| Code | 14 min | Suffix array, LCP array, one sum |
| Test | 4 min | `abaa`, `aaaa`, overflow |
| Follow-ups | 7 min | Letters that arrive one by one, count per length |

**Where the time should go:** into the claim "known exactly if the length is at most lcp". Say both directions.

**If you get stuck:**

1. Write the suffixes of `abaa` in sorted order and mark what is new. The formula becomes visible.
2. If you can't write the doubling, sort the starts with a comparator that compares letters. Say that it's slow for equal letters, and go on.
3. If the LCP trick is gone, compare neighbours letter by letter first.

## 9. Interviewer challenges

### About the count

#### You only look at the neighbour before. What if a substring occurred much earlier in the order?

**What they are testing:** the second direction of the proof.

**How to reason:** ask what stands between the two suffixes.

**What I say:** "If two suffixes begin with the same text, all suffixes between them begin with it too. So the direct neighbour also has it. The LCP value with the neighbour sees every repetition."

**Nuance:** this only holds in sorted order. In the order of the text, the neighbour says nothing about the others.

#### Do you subtract some substring twice?

**What they are testing:** whether you understand what is counted.

**How to reason:** count one text t that occurs m times. How often must it be subtracted?

**What I say:** "A text that occurs m times is the beginning of m suffixes. They stand together. The first one counts it, and each of the other m − 1 subtracts it once. So it stays exactly once."

**Nuance:** in `aaaa`, the text `a` occurs 4 times and is subtracted 3 times. All subtractions together are 3 + 2 + 1 = 6.

### About the other ways

#### Could you use hashes instead?

**What they are testing:** whether you can judge an alternative by its numbers.

**How to reason:** there is one hash per substring.

**What I say:** "I could store a 64-bit hash for each substring and count the different ones. But there are 5 · 10^9 substrings, so the time is O(n²), and the memory is 40 GB. I could go length by length to save memory, but the time stays."

**Nuance:** hashes help in another way: with a binary search, they can compare two suffixes in O(log n), so they can sort them. That is a longer way to the same LCP array.

#### Why does the automaton have so few states, although there are n²/2 substrings?

**What they are testing:** whether the automaton is more than memorised code.

**How to reason:** count what is created per letter.

**What I say:** "A state isn't one substring. It's all substrings with the same end positions, and they are stored as a range of lengths. Each letter adds one state for the new text, and at most one more state from a split. So there are at most about 2n."

**Nuance:** the number of arrows is also O(n), at most 3n − 4 for n ≥ 3. That is a known result, which I don't prove here. My table with 26 places per state doesn't use it.

## 10. Follow-up questions the interviewer might ask

**"How many different substrings of each length are there?"**
The suffix at place j brings the new lengths `lcp[j] + 1` to n − `sa[j]`, each once. Add these ranges with a difference array: [[cses-substring-distribution|Substring Distribution]]. O(n log n) time, O(n) space.

**"Give the count after each new letter."**
Use the automaton. Each letter adds `len[cur] - len[link[cur]]` new substrings. O(26) amortized per letter, O(26 · n) space.

**"Print the k-th different substring in alphabetical order."**
Walk along the suffix array and subtract the number of new substrings per suffix: [[cses-substring-order-i|Substring Order I]]. O(n log n) time, O(n) space.

**"What is the total length of all different substrings?"**
For each suffix, add up the lengths from `lcp[j] + 1` to n − `sa[j]` with the formula for 1 + 2 + … + x. The result can be about n³/6 ≈ 1.7 · 10^14, which fits into a `long`. O(n) after the arrays are built.

**"Count the different substrings of two strings together."**
Join them with a sign that occurs in none of them, and count as before. Then subtract the substrings that contain the sign. There are (n + 1)(m + 1) of them, and they are all different, because the sign occurs once. O((n + m) log(n + m)) time.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Counting places instead of texts.** n(n + 1)/2 alone gives 10 for `abaa`. The right answer is 8.
- **Looking for the known beginnings in the order of the text.** The neighbour in the text shares nothing in general. The suffixes must be sorted.
- **Counting the states of the automaton.** For `abaa`, that gives 4 (verified). A state stands for several substrings, so its lengths must be counted.
- **Expecting a number near 26^k.** The number of substrings of a long length is limited by the number of starts.

### Implementation mistakes

> [!MISTAKE] Multiplying as int
> `n * (n + 1) / 2` overflows from n = 46,341 on, even if the result goes into a `long`. For 46,341 equal letters, the program prints `-2147437307` instead of `46341`. For my 100,000 random letters, it prints `704790480` instead of `4999757776` (both verified).

- **Forgetting `same--` in the LCP function.** `abaa` gives 7 instead of 8 (verified).
- **Automaton without the split.** If `link[cur] = q` is always used, `abb` gives 4 instead of 5 (verified). `abaa` is still right, because it needs no split.
- **Splitting without redirecting all arrows.** If only the first arrow is moved, `abb` still gives 5. For `bbabaaa`, the program prints 20 instead of 21 (verified).
- **Forgetting `link[q] = copy`.** `abb` gives 6 (verified).
- **Too few places.** The automaton needs up to 2n − 1 states, not n + 1.

## 12. Pattern recognition

**The pattern:** count all candidates by a formula, then subtract the repetitions. Sorting the suffixes makes each repetition visible exactly once, between neighbours.

**Signals in the problem statement:**

- "Distinct substrings", with n around 10^5.
- The answer can be about n²/2, so nothing may be listed.
- Substrings of one text, not a search for given patterns.

**Related problems in this list:**

- [[cses-repeating-substring|Repeating Substring]]: the maximum of the same LCP array, and how to compute it.
- [[cses-finding-patterns|Finding Patterns]]: builds the suffix array from zero.
- [[cses-substring-distribution|Substring Distribution]]: the same count, separated by length.
- [[cses-substring-order-i|Substring Order I]]: finds the k-th of the counted substrings.
- [[cses-distinct-subsequences|Distinct Subsequences]]: letters may be skipped there, and a small DP is enough.
- [[nc-implement-trie|Implement Trie]]: the tree of Approach 2.

**Takeaway:** in sorted order, a suffix brings exactly its length minus its LCP value of new substrings.

## 13. 60-second revision card

**Key insight:** every substring is a beginning of a suffix. In alphabetical order, the known beginnings of a suffix are exactly those that it shares with its neighbour.

**Invariant:** after the first j suffixes in sorted order, the sum of n − `sa` − `lcp` is the number of different substrings among their beginnings.

**Complexity:** O(n log n) time, O(n) space.

**Code skeleton:**

```java title="Distinct Substrings: all pairs minus the LCP array"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;

public class Main {
    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        String s = in.readLine().trim();
        int n = s.length();
        int[] lcp = lcpArray(s, suffixArray(s));
        long count = (long) n * (n + 1) / 2;
        for (int same : lcp) count -= same;
        System.out.println(count);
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

- `(long) n * (n + 1) / 2`, with the cast first.
- Subtract LCP values of neighbours in sorted order.
- A missing second half has the rank −1 when sorting.

**What to say in one breath:** "All n times n plus 1 over 2 pairs of start and end are beginnings of suffixes. I sort the suffixes. A beginning is a repetition exactly if the neighbour before has it too, so I subtract the sum of the LCP array. For letters that arrive one by one, a suffix automaton gives the same count."
