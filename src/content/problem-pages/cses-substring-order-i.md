---
problemId: cses-substring-order-i
title: Substring Order I
source: cses
sourceUrl: https://cses.fi/problemset/task/2108
difficulty: hard
patterns: [strings, suffix-array, lcp-array, trie, suffix-automaton]
relatedLessons: [a12-trie, a12-prefix-matching, a3-counting-sort, a2-prefix-suffix, a1-time-complexity]
companies: []
timeToSolve: 45
---

## 1. Problem restatement

You get a string of length n and a number k. Collect all different substrings of the string and sort them like words in a dictionary. Print the k-th one, counted from 1. A text that occurs at several places appears only once in this list. A word stands before every longer word that begins with it: `ab` comes before `aba`.

**Example 1** (the CSES example)

```text
Input          Output
babaacbaab     aba
10
```

The first ten substrings are a, aa, aab, aac, aacb, aacba, aacbaa, aacbaab, ab and aba.

**Example 2** (an extra example)

```text
Input     Output
abaab     abaa
6
```

The complete list is a, aa, aab, ab, aba, abaa, abaab, b, ba, baa, baab. The sixth is `abaa`.

**What the problem statement guarantees**

- 1 ≤ n ≤ 10^5, and the string contains only the letters a–z.
- 1 ≤ k ≤ n(n + 1)/2, and k is not larger than the number of different substrings.
- Time limit: 1 second (memory limit 512 MB).

## 2. Practice first: try it before reading on

If you have not solved this yet, stop here and try. The list can have billions of entries, so you have to skip large parts of it.

**How to practise**

1. Set a timer for 45 minutes and talk out loud.
2. Write the list for `abaab` by hand. How do the entries with `a` at the start hang together?
3. How large can k be for n = 100,000? Choose the type.
4. Suppose you know how many entries begin with `a`. How does this help if k is larger?

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> You search in a dictionary by skipping. If you know how many entries a part has, and k is larger, you subtract the number and go on behind this part. Into which parts can you cut the list so that you can count each one quickly?

> [!HINT] Hint 2: the kind of tool you need
> Sort all suffixes (a suffix array). Each suffix brings some substrings that no earlier suffix has. The number of letters it shares with the suffix before it (the LCP array) tells you how many.

> [!HINT] Hint 3: almost the whole plan
> The suffix at place j brings n − sa[j] − lcp[j] new substrings: its beginnings that are longer than lcp[j]. In this order, all new substrings together are sorted. So go through the suffixes and subtract these numbers from k, until k fits. Then print the first lcp[j] + k letters of this suffix.

**Check yourself before revealing the walkthrough**

- [ ] `babaacbaab` with k = 10 gives `aba`
- [ ] k = 1 gives the smallest letter
- [ ] `aaa` with k = 3 gives `aaa`
- [ ] I read k into a 64-bit type
- [ ] I can say why the new substrings come in sorted order

## 3. Interview script: understand the problem (≈3 min)

**Me:** I sort all different substrings, and each text appears once. Do I count k from 1?

**Interviewer:** Yes, k = 1 is the smallest one.

**Me:** How does a word compare with its own beginning? Is `ab` before `aba`?

**Interviewer:** Yes, like in a dictionary.

**Me:** So the length doesn't come first. `aab` stands before `b`, although it's longer. And can k be too large?

**Interviewer:** No. There are always at least k different substrings.

**Me:** Good. k can be about 5 · 10^9, so I read it as a `long`. Let me do `abaab` with k = 6 by hand. I write down the suffixes in sorted order, and next to each one the substrings that are new.

```text
suffix     new substrings           numbers in the list
aab        a, aa, aab               1  2  3
ab         ab                       4
abaab      aba, abaa, abaab         5  6  7
b          b                        8
baab       ba, baa, baab            9 10 11
```

**Me:** Interesting. If I read the new substrings row by row, they are already sorted. Number 6 is in the third row, the second entry: `abaa`.

**Interviewer:** Is that always so?

**Me:** I'll have to prove it.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| n ≤ 10^5 | About 5 · 10^9 substrings are possible. I can't list them. |
| k ≤ n(n + 1)/2 | k doesn't fit into an `int`. |
| k is at most the number of different substrings | The search always ends inside of the list. |
| Time limit 1 s | O(n log n) is the goal. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| k counts from 1 | The first entry is k = 1. This decides all +1 and −1 in the code. |
| A word stands before its extensions | On the way through a tree, a node comes before its children. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| The two values stand on two lines | The statement says so. I read two lines. |

### Edge cases I will keep in mind

- One letter with k = 1.
- All letters equal: the list is ordered by length.
- The first and the last entry of the list.
- k is exactly the last new substring of a suffix, or the first one of the next.
- A string in falling order such as `cba`.

## 4. Think out loud: from first idea to best solution

> "The direct way creates the whole sorted list. In a tree of all substrings, I can skip complete subtrees if I know their sizes. The tree is too large, but the sorted suffixes give me the same skipping with only n parts."

### Approach 1: Sort all different substrings (too slow)

#### What I say out loud

> "I put all substrings into a sorted set. It removes repetitions and keeps the order. Then I walk to the k-th entry."

#### Intuition

This is the statement as code. Java compares strings letter by letter, and a beginning is smaller than the longer word. That's the order I need.

#### Algorithm

1. Add each substring to a `TreeSet`.
2. Go through the set in order and count down k.
3. When k reaches 0, print the entry.

#### Why it is correct

The set contains each different substring once, in the order of `compareTo`, which is dictionary order for the letters a–z. So the k-th entry of the walk is the answer.

#### Dry run

`abaab`, k = 6. The set in order, with the value of k after each step:

| Entry | a | aa | aab | ab | aba | abaa |
|---|---|---|---|---|---|---|
| k after `--k` | 5 | 4 | 3 | 2 | 1 | 0: print |

#### Java code

```java title="Approach 1: sort all different substrings (only for small inputs)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.TreeSet;

public class Main {
    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        String s = in.readLine().trim();
        int n = s.length();
        long k = Long.parseLong(in.readLine().trim());
        TreeSet<String> sorted = new TreeSet<>();
        for (int from = 0; from < n; from++) collect(s, from, sorted);
        for (String t : sorted) {
            if (--k == 0) {
                System.out.println(t);
                return;
            }
        }
    }

    static void collect(String s, int from, TreeSet<String> sorted) {
        for (int to = from + 1; to <= s.length(); to++) sorted.add(s.substring(from, to));
    }
}
```

#### Time complexity

**O(n³ log n)** in the worst case. There are up to n(n + 1)/2 substrings. Creating one costs up to n steps, and adding it needs O(log n) comparisons of up to n letters.

#### Space complexity

**O(n³)** letters in the worst case, if most substrings are different.

#### The bridge to the next approach

> "I create all entries, and then I walk past most of them. If I knew that 7 entries begin with `a`, I could skip them in one step when k is larger. So I want groups by first letter, inside them groups by second letter, and a count for each group. That's a tree."

### Approach 2: Walk down a trie with counts (too slow)

#### What I say out loud

> "I insert all suffixes into a trie. Each node is one different substring. For each node, I count the nodes of its subtree, including itself. Then I walk down from the root. At each node I try the letters from a to z. If the subtree has fewer than k nodes, I skip it and subtract its size. Otherwise I go into it."

#### Intuition

A [[a12-trie|trie]] is a tree with one letter per edge. For `abaab`, each node shows its text and the size of its subtree:

```mermaid title="The trie of abaab with subtree sizes, and the way to k = 6"
flowchart TD
    R["root"] ==>|a| A["a: 7"]
    R -->|b| B["b: 4"]
    A -->|a| AA["aa: 2"]
    A ==>|b| AB["ab: 4"]
    AA -->|b| AAB["aab: 1"]
    AB ==>|a| ABA["aba: 3"]
    ABA ==>|a| ABAA["abaa: 2"]
    ABAA -->|b| ABAAB["abaab: 1"]
    B -->|a| BA["ba: 3"]
    BA -->|a| BAA["baa: 2"]
    BAA -->|b| BAAB["baab: 1"]
```

Notice how the sorted list appears: first a node itself, then its children from a to z, each with its complete subtree. So a subtree is one connected part of the list. The thick way leads to number 6.

#### Algorithm

1. Insert each suffix into the trie.
2. Compute the subtree sizes, from the last created node to the first one.
3. Start at the root with k. While k > 0:
   - Go through the children from a to z. If a child has a size smaller than k, subtract the size and take the next one.
   - Go to the first child with a size of at least k, and append its letter.
   - Subtract 1 for this node itself.
4. Print the letters.

#### Why it is correct

**Invariant:** at the node v, I search the k-th entry among the texts that are longer than v and begin with v. The children cut this part of the list into connected blocks, in the order of the letters. Skipping a block with fewer than k entries can't skip the answer. In the right block, the child itself is the first entry. If k is 1, it's the answer. Otherwise I search the (k − 1)-th entry below it.

A child is always created after its parent, so it has a larger number. When the loop runs downwards, the sizes of all children are ready. That's why I need no recursion.

#### Dry run

`abaab`, k = 6:

| At node | Child | Size | k before | Decision | k after |
|---|---|---|---|---|---|
| root | `a` | 7 | 6 | 7 ≥ 6: go in, minus 1 for `a` | 5 |
| `a` | `aa` | 2 | 5 | 2 < 5: skip | 3 |
| `a` | `ab` | 4 | 3 | go in, minus 1 for `ab` | 2 |
| `ab` | `aba` | 3 | 2 | go in, minus 1 for `aba` | 1 |
| `aba` | `abaa` | 2 | 1 | go in, minus 1 for `abaa` | 0: print `abaa` |

#### Java code

```java title="Approach 2: walk down a trie with counts (only for small inputs)"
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
        long k = Long.parseLong(in.readLine().trim());
        child = new int[26 * 16];
        nodes = 1;                                          // node 0 is the root, the empty string
        for (int from = 0; from < s.length(); from++) insertSuffix(s, from);

        int[] size = new int[nodes];                        // nodes in the part that starts at v, with v
        for (int v = nodes - 1; v >= 0; v--) {              // children have larger numbers than their parent
            size[v] = 1;
            for (int c = 0; c < 26; c++) if (child[26 * v + c] != 0) size[v] += size[child[26 * v + c]];
        }
        StringBuilder answer = new StringBuilder();
        int v = 0;
        while (k > 0) {
            int c = 0;
            while (child[26 * v + c] == 0 || size[child[26 * v + c]] < k) {
                if (child[26 * v + c] != 0) k -= size[child[26 * v + c]];
                c++;
            }
            answer.append((char) ('a' + c));
            v = child[26 * v + c];
            k--;                                            // the string of v itself is the next one
        }
        System.out.println(answer);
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

**O(26 · n²)**: up to n(n + 1)/2 nodes, and 26 places are read for each one to compute the sizes. The walk itself is short, with at most 26 steps per letter of the answer.

#### Space complexity

**O(26 · n²)**. For 100,000 random letters, there are about 5 · 10^9 nodes. This is far too much.

#### The bridge to the next approach

> "The walk is fast, but the trie is too large. Most of it is long ways without a branch. I look at how the trie grows if I insert the suffixes in alphabetical order: each suffix follows the one before it for a while, and then it adds one new way to the end. These new ways are the rows of my table from the beginning. There are only n of them, and I only need their lengths."

### Approach 3: Walk along the suffix array (recommended)

#### What I say out loud

> "I sort the suffixes and compute the LCP array. The suffix at place j brings n − sa[j] − lcp[j] new substrings, namely its beginnings that are longer than lcp[j]. I subtract these numbers from k until k fits into one suffix. The answer is a beginning of this suffix with the length lcp[j] + k."

#### Intuition

The **suffix array** `sa` has the starts of all suffixes in alphabetical order. It is built by sorting the first 1, 2, 4, 8, … letters, as [[cses-finding-patterns|Finding Patterns]] explains. `lcp[j]` is the number of first letters that the suffix at place j shares with the one before it. [[cses-repeating-substring|Repeating Substring]] shows how to compute all of them in O(n). For `abaab`:

```text
 j   sa[j]   suffix    lcp[j]   new: longer than lcp[j]     count   numbers
 0     2     aab         0      a  aa  aab                    3      1 – 3
 1     3     ab          1      ab                            1      4
 2     0     abaab       2      aba  abaa  abaab              3      5 – 7   <- 6
 3     4     b           0      b                             1      8
 4     1     baab        1      ba  baa  baab                 3      9 – 11
```

Notice that the numbers run through without a gap. In the row j = 2, the first two beginnings `a` and `ab` are known, so the second new one has 2 + 2 = 4 letters.

#### Algorithm

1. Build the suffix array and the LCP array.
2. Start with j = 0. While k is larger than n − `sa[j]` − `lcp[j]`, subtract this number and go to the next j.
3. Print the first `lcp[j] + k` letters of the suffix `sa[j]`.

#### Why it is correct

**Each different substring appears once.** A beginning of the suffix at place j is known from an earlier suffix exactly if it has at most `lcp[j]` letters. [[cses-distinct-substrings|Distinct Substrings]] proves this. The reason is that suffixes with the same beginning stand together.

**Inside a row, the order is right:** the beginnings of one suffix get longer, and a shorter one stands before its extension.

**From row to row, the order is right.** Take a new substring t from the row j, and any beginning u of an earlier suffix x. I show that u is smaller than t. Let c be the number of first letters that both suffixes share. All suffixes between them share these letters too, so `lcp[j]` ≥ c. Since t is new, it is longer than `lcp[j]`, so it has at least c + 1 letters.

- If u has at most c letters, it is a beginning of t and shorter. So u < t.
- If u is longer, both words have a letter at position c, and these letters differ. The suffix x is smaller than the suffix j, so u has the smaller letter there. So u < t.

So the rows, read one after the other, are the sorted list. Skipping whole rows and then counting inside one row finds the k-th entry. The loop can't run past the last row, because k is not larger than the size of the list.

**The 30-second version to say to the interviewer:**

> "Every substring is the beginning of a suffix. I sort the suffixes. A suffix brings only those beginnings that are longer than its LCP with the suffix before. Read in this order, the new substrings are exactly the sorted list, because each new one goes beyond the point where the suffix differs from all earlier ones. So I subtract the number of new substrings per suffix from k, until k fits. The answer has length LCP plus k."

#### Dry run

`abaab`, k = 6. The sorting needs two rounds:

| Sorted by | `sa` | Ranks of the suffixes 0–4 | Different ranks |
|---|---|---|---|
| first 2 letters (`half = 1`) | 2, 0, 3, 4, 1 | 1, 3, 0, 1, 2 | 4 |
| first 4 letters (`half = 2`) | 2, 3, 0, 4, 1 | 2, 4, 0, 1, 3 | 5: finished |

With `lcp` = 0, 1, 2, 0, 1, the walk is short:

| j | Suffix | New substrings | k before | Decision | k after |
|---|---|---|---|---|---|
| 0 | `aab` | 5 − 2 − 0 = 3 | 6 | 6 > 3: skip | 3 |
| 1 | `ab` | 5 − 3 − 1 = 1 | 3 | 3 > 1: skip | 2 |
| 2 | `abaab` | 5 − 0 − 2 = 3 | 2 | fits: print 2 + 2 = 4 letters | `abaa` |

#### Java code

```java title="Approach 3: walk along the suffix array (recommended)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;

public class Main {
    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        String s = in.readLine().trim();
        int n = s.length();
        long k = Long.parseLong(in.readLine().trim());
        int[] sa = suffixArray(s), lcp = lcpArray(s, sa);
        int j = 0;
        while (k > n - sa[j] - lcp[j]) {                    // the new substrings of this suffix are not enough
            k -= n - sa[j] - lcp[j];
            j++;
        }
        System.out.println(s.substring(sa[j], sa[j] + lcp[j] + (int) k));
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

The cast `(int) k` is safe, because k is at most n at this point.

#### Time complexity

**O(n log n)** in the worst case. This is the sorting, with at most 17 rounds for n = 100,000. The LCP array and the walk are O(n), and printing takes at most n letters.

#### Space complexity

**O(n)** for the arrays.

#### The bridge to the alternative

> "This is what I'd write. There is another way to repair Approach 2: keep the walk with the letters, but merge equal parts of the trie. Then the tree becomes a graph with at most 2n nodes, the suffix automaton."

### Alternative: Walk through the suffix automaton

#### What I say out loud

> "The automaton is the trie with equal parts merged. Each way from the start spells a different substring. For each state, I count the ways to go on from there. Then I do the same walk as in the trie."

#### Intuition

In the **suffix automaton**, substrings that end at the same places share one state. There are at most 2n states, and arrows with letters go between them. [[cses-distinct-substrings|Distinct Substrings]] builds it letter by letter and proves it. I use the same construction here.

For `abaab`, with the number of ways per state (stopping at once is also a way):

```mermaid title="The automaton of abaab with the number of ways"
flowchart LR
    S["0: 12 ways"] -->|a| A["1: 7 ways"]
    S -->|b| B["2: 4 ways"]
    A -->|b| B
    A -->|a| D["4: 2 ways"]
    B -->|a| C["3: 3 ways"]
    C -->|a| D
    D -->|b| E["5: 1 way"]
```

Notice the state 2. It is reached by `b` and by `ab`, and its 4 ways are used for both. In the trie, these were two separate subtrees with 4 nodes each. The start has 12 ways: the 11 substrings and the empty one.

#### Algorithm

1. Build the automaton.
2. Sort the states by `len`, the length of their longest string, with a counting sort. From the longest to the shortest: `ways[v]` = 1 + the sum of `ways` over all arrows of v.
3. Walk as in Approach 2, with `ways` instead of the subtree sizes.

#### Why it is correct

An arrow leads to a state with a larger `len`: if I append a letter to the longest string of v, the new string lies in the next state, so that state's longest string is longer. So there are no circles, and when v is computed, all its arrows are ready.

Each substring is spelled by exactly one way from the start. So `ways[v]` counts the different strings that begin with the letters so far, including the string itself. This is the subtree size in the trie. The walk is the same, and so is its proof.

#### Dry run

`abaab`, k = 6:

| State | Letter → state | Ways | k before | Decision | k after |
|---|---|---|---|---|---|
| 0 | a → 1 | 7 | 6 | go in, minus 1 | 5 |
| 1 | a → 4 | 2 | 5 | skip | 3 |
| 1 | b → 2 | 4 | 3 | go in, minus 1 | 2 |
| 2 | a → 3 | 3 | 2 | go in, minus 1 | 1 |
| 3 | a → 4 | 2 | 1 | go in, minus 1 | 0: print `abaa` |

The numbers are the same as in the trie, but there are 6 states instead of 12 nodes.

#### Java code

```java title="Alternative: walk through the suffix automaton"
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
        long k = Long.parseLong(in.readLine().trim());
        build(s);
        long[] ways = countWays(s.length());
        StringBuilder answer = new StringBuilder();
        int v = 0;
        while (k > 0) {
            int c = 0;
            while (next[26 * v + c] == 0 || ways[next[26 * v + c]] < k) {
                if (next[26 * v + c] != 0) k -= ways[next[26 * v + c]];
                c++;
            }
            answer.append((char) ('a' + c));
            v = next[26 * v + c];
            k--;                                            // stopping here gives the next string
        }
        System.out.println(answer);
    }

    /** ways[v] = number of ways to go on from v, where stopping at once is one of them. */
    static long[] countWays(int n) {
        int[] end = new int[n + 1], byLength = new int[states];
        for (int v = 0; v < states; v++) end[len[v]]++;
        for (int l = 1; l <= n; l++) end[l] += end[l - 1];
        for (int v = 0; v < states; v++) byLength[--end[len[v]]] = v;
        long[] ways = new long[states];
        for (int j = states - 1; j >= 0; j--) {             // an arrow always leads to a longer state
            int v = byLength[j];
            ways[v] = 1;
            for (int c = 0; c < 26; c++) if (next[26 * v + c] != 0) ways[v] += ways[next[26 * v + c]];
        }
        return ways;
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

**O(26 · n)**: building, sorting by length, 26 places per state for the ways, and at most 26 steps per letter of the answer.

#### Space complexity

**O(26 · n)**: at most 2n states. For n = 100,000, the arrows need about 21 MB.

## 5. Comparison table

n = length of the string. The alphabet has 26 letters. k doesn't appear, because skipping makes it unimportant.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Sorted set | O(n³) for random letters | O(n³ log n) | O(n³) letters |
| 2. Trie with counts | O(26 · n²) | O(26 · n²) | O(26 · n²) |
| 3. Suffix array and LCP | O(n log n) | O(n log n) | O(n) |
| Alternative: suffix automaton | O(26 · n) | O(26 · n) | O(26 · n) |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Sorted set | Follows the statement word by word | Creates everything | As a checker for small strings |
| 2. Trie with counts | Explains the skipping very well | One node per substring | For n up to about a thousand |
| 3. Suffix array and LCP | Little memory, a loop of three lines at the end | The order needs a proof | The answer in an interview |
| Alternative: suffix automaton | Letter by letter; also works for related questions | Harder to build | If you know the automaton well |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 3. If you have the suffix array and the LCP array, only a loop is missing.

**Explain it through the trie.** Many people find the skipping easier to see there. Then say that the sorted suffixes are the same trie, cut into n ways.

**Is it optimal?** In the worst case, a correct program must read essentially every letter, which is Ω(n). The automaton reaches O(n) for a fixed alphabet. On my laptop, both programs took less than 0.1 seconds for n = 100,000, so I'd choose by clarity.

**Where to stop:** after Approach 3. If there are many questions for the same string, add prefix sums, see section 10.

## 7. Interview script: code it and test it

### What I say while coding

> "k goes into a `long`. The numbers that I subtract are at most n, so they are `int`."

> "The loop continues while k is **larger** than the number of new substrings. If k is equal, the answer is the last new one of this suffix, the whole suffix."

> "The length of the answer is lcp plus k, not k. The first lcp beginnings belong to earlier rows."

### Testing out loud

**A normal case, `babaacbaab` with k = 10:** the sorted starts are 7, 3, 8, 1, 4, 9, 6, 2, 0, 5, and `lcp` is 0, 2, 1, 2, 1, 0, 1, 3, 2, 0. The first three rows have 3, 5 and 1 new substrings, so k goes 10, 7, 2, 1. The next suffix is `abaacbaab` with lcp 2. It prints 2 + 1 = 3 letters: `aba`. Correct.

**One letter, `a` with k = 1:** the first row has one new substring. It prints `a`. Correct.

**All equal, `aaa` with k = 3:** each row has one new substring. k goes 3, 2, 1. The last suffix has lcp 2, so it prints 2 + 1 letters: `aaa`. Correct.

**First and last entry, `abaab` with k = 1 and k = 11:** for k = 1, it prints the first letter of `aab`: `a`. For k = 11, the walk skips 3, 1, 3 and 1, and k = 3 is left. The suffix `baab` has lcp 1, so it prints 4 letters: `baab`. Correct.

**The border between rows, `abaab` with k = 7 and k = 8:** for k = 7, k = 3 is left at `abaab`, which has 3 new substrings. It fits exactly, and the whole suffix `abaab` is printed. For k = 8, this row is skipped too, and it prints `b`. Correct.

**Falling order, `cba` with k = 6:** the rows are `a`, `ba`, `cba` with 1, 2 and 3 new substrings. k = 3 is left for the last one. It prints `cba`. Correct.

**Official tests:** this site stores 4 CSES tests for this problem, with at most 27 letters. All programs pass them. I also compared all programs with a sorted set, for every k, on all strings over a, b up to 7 letters and over a, b, c up to 5 letters. The fast programs also ran with n = 100,000.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 3 min | Different texts, order of `ab` and `aba`, k from 1, size of k |
| Set and trie | 7 min | Skipping whole subtrees |
| Rows of new substrings | 6 min | Table for `abaab` |
| Proof of the order | 5 min | A new substring goes beyond the first difference |
| Code | 13 min | Suffix array, LCP array, loop |
| Test | 5 min | k at the border between two rows |
| Follow-ups | 6 min | Many questions, repetitions |

**Where the time should go:** into the table with the rows. It shows the counting, the order, and the formula for the length at once.

**If you get stuck:**

1. Write the sorted list for a small string and mark which suffix each entry comes from.
2. If the index at the end confuses you, test k = 1 and k = "the last one of a row" on paper.
3. If you can't build the suffix array, give the trie solution and say which part is too large.

## 9. Interviewer challenges

### About the order

#### Why are the new substrings sorted from row to row? The rows have different lengths.

**What they are testing:** the main claim of the solution.

**How to reason:** compare a new substring with anything from an earlier suffix, at the first position where the suffixes differ.

**What I say:** "A new substring of a suffix is longer than the common beginning with every earlier suffix. So it contains the letter where it differs from the earlier one, and this letter is larger. So it's larger than all beginnings of all earlier suffixes."

**Nuance:** this isn't true for the known beginnings. In the third row of `abaab`, `a` is a beginning of the suffix too, but it is smaller than `aab` from the first row.

#### Can the loop run past the end of the array?

**What they are testing:** whether you connect the guarantee with your code.

**How to reason:** what is the sum of all numbers that can be subtracted?

**What I say:** "The sum of all rows is the number of different substrings. The statement guarantees that k is not larger. So k fits at the latest in the last row."

**Nuance:** without this guarantee, I'd add `j < n` to the loop and print something agreed for "not found".

### About the other ways

#### Why do you sort the states by length in the automaton? In the trie, you used the numbers.

**What they are testing:** whether you know the order in which states are created.

**How to reason:** find an arrow that leads to a state with a smaller number.

**What I say:** "In the trie, a child is always created after its parent. In the automaton, a copy is created late, but it takes over arrows to older states. So the numbers are not in the right order. The lengths are."

**Nuance:** `abb` shows it. The copy has number 4, and its arrow leads to state 3. If I go through the states from the highest number down, state 4 is computed before state 3. So it misses the way that goes on to state 3, and the walk for k = 5 breaks.

#### Could you binary search the answer, letter by letter, in the suffix array?

**What they are testing:** whether you see other ways and their cost.

**How to reason:** each letter cuts the range of suffixes. How do I count the different substrings in a range?

**What I say:** "Yes. All substrings that begin with a fixed text belong to a range of the suffix array. With prefix sums of the new substrings, I can count a range in O(1). But I don't need it here, because the rows are already sorted. One walk is enough."

**Nuance:** if repetitions count several times, the rows are not sorted any more, and this method is the right one. That's [[cses-substring-order-ii|Substring Order II]].

## 10. Follow-up questions the interviewer might ask

**"Answer 100,000 questions with different k for the same string."**
Store the prefix sums of the new substrings per row. For each k, find the row by [[a3-binary-search|binary search]]. O(n log n) for the preparation, O(log n) per question plus the length of the answer, O(n) space.

**"Count each occurrence, so `a` appears three times for `abaa`."**
Then the first row is not a connected part of the list. Extend the answer letter by letter and count all occurrences in the range: [[cses-substring-order-ii|Substring Order II]]. O(n log n) time, O(n) space.

**"Given a substring, what is its number in the list?"**
Find the first suffix that begins with it by binary search, with O(m log n) for m letters. Its number is the prefix sum before this row plus m − `lcp[j]`. O(n) space.

**"Print the k-th largest instead."**
Compute the total D = n(n + 1)/2 − sum of `lcp`. The k-th largest is number D − k + 1. The same time and space.

**"First sort by length, then by the alphabet."**
Count the different substrings per length ([[cses-substring-distribution|Substring Distribution]]) and find the right length L. Then go through the sorted suffixes: a suffix brings a new substring of length L exactly if `lcp[j]` < L and it has at least L letters. Take the one with the remaining number. O(n log n) time, O(n) space.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Counting all beginnings of each suffix.** Without `lcp`, repetitions are counted. `babaacbaab` with k = 10 gives `aacbaab`, and `abaab` with k = 6 gives `a` (both verified).
- **Sorting by length first.** In dictionary order, `aab` stands before `b`.
- **Searching the k-th suffix.** k counts substrings. One suffix can bring thousands of them.

### Implementation mistakes

> [!MISTAKE] Printing k letters instead of lcp + k letters
> The row starts behind the known beginnings. With only k letters, `babaacbaab` with k = 10 gives `a` instead of `aba`, and `abaab` with k = 6 gives `ab` instead of `abaa` (verified). For k = 2, the result `aa` is still right, because the first row has lcp 0.

- **Writing `>=` in the loop.** Then a row that fits exactly is skipped. `abaab` with k = 3 gives `a` instead of `aab` (verified). Both examples of section 1 are still right.
- **Reading k as an `int`.** `Integer.parseInt("5000000000")` throws a `NumberFormatException` (verified).
- **Forgetting `k--` in the trie or in the automaton.** The node itself is an entry of the list. Without it, `abaab` with k = 6 ends with an `ArrayIndexOutOfBoundsException` (verified).
- **Computing `ways` in the order of the state numbers.** `abb` is right for k = 1 to 4. For k = 5, it prints a sign that is not a letter instead of `bb` (verified).
- **A recursive count in the trie or automaton.** A way can be 100,000 states long. A recursion that deep can overflow the stack.

## 12. Pattern recognition

**The pattern:** find the k-th entry of a sorted list that is too long to create. Cut the list into connected blocks whose sizes are known, skip blocks, and look closely at only one.

**Signals in the problem statement:**

- "The k-th smallest" of a very large set.
- k up to 10^10, while n is 10^5.
- The order is lexicographical, and the candidates are substrings of one string.

**Related problems in this list:**

- [[cses-distinct-substrings|Distinct Substrings]]: the size of the whole list, with the proof for the new substrings.
- [[cses-substring-order-ii|Substring Order II]]: the same question with repetitions.
- [[cses-repeating-substring|Repeating Substring]]: how the LCP array is computed.
- [[cses-finding-patterns|Finding Patterns]]: how the suffix array is built.
- [[nc-implement-trie|Implement Trie]]: the structure of Approach 2.

**Takeaway:** don't create the list. Count its blocks, skip them, and compute the one entry you need.

## 13. 60-second revision card

**Key insight:** in the order of the suffix array, each suffix brings its beginnings that are longer than its LCP value. Read one after the other, they are the sorted list of all different substrings.

**Invariant:** before the row j, the answer is the k-th entry of the list that starts with this row.

**Complexity:** O(n log n) time, O(n) space.

**Code skeleton:**

```java title="Substring Order I: skip the new substrings of each suffix"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;

public class Main {
    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        String s = in.readLine().trim();
        int n = s.length();
        long k = Long.parseLong(in.readLine().trim());
        int[] sa = suffixArray(s), lcp = lcpArray(s, sa);
        int j = 0;
        while (k > n - sa[j] - lcp[j]) {
            k -= n - sa[j] - lcp[j];
            j++;
        }
        System.out.println(s.substring(sa[j], sa[j] + lcp[j] + (int) k));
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

- k is a `long`.
- Skip while k is larger, not while it is larger or equal.
- The answer has `lcp[j] + k` letters.

**What to say in one breath:** "I sort the suffixes and compute the LCP array. The suffix at place j adds n minus sa minus lcp new substrings, and in this order they are sorted. I subtract these numbers from k until k fits. Then I print the first lcp plus k letters of that suffix."
