---
problemId: cses-pattern-positions
title: Pattern Positions
source: cses
sourceUrl: https://cses.fi/problemset/task/2104
difficulty: hard
patterns: [strings, aho-corasick, suffix-array, sparse-table, suffix-automaton]
relatedLessons: [a12-trie, a12-sparse-tables, a12-prefix-matching, a3-lower-upper-bounds, a1-time-complexity]
companies: []
timeToSolve: 45
---

## 1. Problem restatement

You get one text and k patterns. For each pattern, print the first place where it starts in the text. Places are counted from 1. If the pattern doesn't appear, print −1.

**Example 1** (the CSES example)

```text
Input        Output
aybabtu      3
3            -1
bab          1
abc
a
```

`bab` starts at the third letter. The letter `a` appears twice, and the first one is at place 1.

**Example 2** (an extra example)

```text
Input          Output
mississippi    3
5              4
ssi            7
si             -1
sip            3
ssp
s
```

`ssi` starts at the places 3 and 6, so the answer is 3. `ssp` doesn't appear, although `ss` and `sip` do.

**What the problem statement guarantees**

- 1 ≤ n ≤ 10^5, where n is the length of the text.
- 1 ≤ k ≤ 5 · 10^5.
- All patterns together have at most 5 · 10^5 letters.
- The text and the patterns consist of the letters a–z.
- Time limit: 1 second (memory limit 512 MB).

## 2. Practice first: try it before reading on

If you have not solved this yet, stop here and try. If you know a way to decide quickly whether a pattern appears, think about what is missing for "where first".

**How to practise**

1. Set a timer for 45 minutes and talk out loud.
2. Write the direct solution. For which patterns does it stop early, and for which ones doesn't it?
3. Take `mississippi`. For each letter, note the longest pattern of Example 2 that ends there. Can you read all answers from these notes?
4. Is the first start of a pattern also the first end? Why?
5. Test with both examples, with equal letters, and with a pattern longer than the text.

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> All occurrences of one pattern have the same length. So the one that starts first also ends first. When you read the text from left to right, you notice ends, not starts. That's enough.

> [!HINT] Hint 2: the kind of tool you need
> Put all patterns into a tree of letters with links to the longest shorter ending (the Aho-Corasick automaton). While you read the text, you are at one node per letter. Which letter should a node remember, if it is visited several times?

> [!HINT] Hint 3: almost the whole plan
> Each node remembers the first letter number at which it was visited, or 0. A visit also counts for all words on the chain of links. So at the end, go from the deepest nodes to the shallowest, and let each node hand its number to its link, which keeps the smaller one. Don't let 0 win, because it means "never". The answer of a pattern is its node's number minus the pattern length plus 1, or −1.

**Check yourself before revealing the walkthrough**

- [ ] Example 1 gives 3, −1, 1
- [ ] Example 2 gives 3, 4, 7, −1, 3
- [ ] `aa` in `aaaa` gives 1, not 2 or 3
- [ ] `c` is found in `abcd`, even if `abcx` and `bc` are patterns too
- [ ] I can say why a missing visit must not count as the number 0

## 3. Interview script: understand the problem (≈3 min)

**Me:** I print the starting place of the first occurrence, with the first letter as place 1?

**Interviewer:** Yes. And −1 if there is none.

**Me:** Let me mark in Example 2 where each pattern starts and ends.

```text
place     1  2  3  4  5  6  7  8  9 10 11
text      m  i  s  s  i  s  s  i  p  p  i

ssi            [s  s  i]                     starts 3, ends 5
                        [s  s  i]            starts 6, ends 8
si                [s  i]                     starts 4, ends 5
                           [s  i]            starts 7, ends 8
sip                        [s  i  p]         starts 7, ends 9
s               s  s     s  s                 starts 3, 4, 6, 7
```

**Me:** `ssi` and `si` end at the same letters, but they start at different ones. So if I note where a word ends, one note can serve several patterns. The start is the end minus the length plus 1.

**Interviewer:** And the first start belongs to the first end?

**Me:** Yes, for one pattern the distance between start and end is always the same.

**Interviewer:** Do you need all occurrences?

**Me:** No, only the first one. That helps in some cases: I can stop a search early. But a pattern that doesn't appear has no early stop.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| n ≤ 10^5, k ≤ 5 · 10^5 | A search over the whole text per pattern costs up to 5 · 10^10 steps. |
| Total pattern length ≤ 5 · 10^5 | About one step, or log n steps, per pattern letter is fine. |
| Letters a–z | Small tables with 26 entries per node. |
| Places are counted from 1 | Java counts from 0, so I must convert once, and only once. |
| Time limit 1 s | Fast input and one buffered output. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| Only the first place counts | I need a minimum, not a list. |
| −1 for a missing pattern | I need a separate mark for "never seen". |

### My assumptions

| Assumption | Why I state it |
|---|---|
| Patterns may repeat and may contain each other | Nothing forbids it. I store a node for each input line. |
| No pattern is empty | The empty word has no useful place. |
| All patterns may be read before the first answer | The input is a file. For patterns that arrive one by one, I have another solution. |

### Edge cases I will keep in mind

- A text with one letter.
- All letters equal: all occurrences overlap.
- The same pattern twice.
- A pattern longer than the text, and one that is the whole text.
- A pattern that is only visited as an ending of a longer pattern.

## 4. Think out loud: from first idea to best solution

> "Searching from the left and stopping at the first hit is right, but patterns that are missing cost the whole text. If I sort the suffixes, the occurrences of a pattern form one block, and I need the smallest starting place in it. If I read the text once with an automaton over all patterns, I can note first visits. Both work. I'd take the one with the shorter code."

### Approach 1: Search each pattern from the left (too slow)

#### What I say out loud

> "For each pattern I try the places from left to right. The first place where all letters agree is the answer. If none is found, I print −1."

#### Intuition

This is how a person would do it. The first hit ends the search.

#### Algorithm

For each pattern, go through the places where it fits, from left to right. Return the first one at which all letters agree, plus 1. If there is none, return −1.

#### Why it is correct

The places are tried in increasing order. So the first match is the one with the smallest place.

#### Dry run

Example 2, `mississippi`.

| Pattern | Letters that agree at index 0, 1, 2, … | Answer |
|---|---|---|
| `ssi` | 0, 0, 3 | 2 + 1 = 3 |
| `si` | 0, 0, 1, 2 | 3 + 1 = 4 |
| `sip` | 0, 0, 1, 2, 0, 1, 3 | 6 + 1 = 7 |
| `ssp` | 0, 0, 2, 1, 0, 2, 1, 0, 0 | −1 |
| `s` | 0, 0, 1 | 2 + 1 = 3 |

#### Java code

```java title="Approach 1: search each pattern from the left (only for small inputs)"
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
            out.append(firstPlace(text, pattern)).append('\n');
        }
        System.out.print(out);
    }

    /** The first start position, counted from 1, or -1. */
    static int firstPlace(String text, String pattern) {
        int m = pattern.length();
        for (int start = 0; start + m <= text.length(); start++) {
            int same = 0;
            while (same < m && text.charAt(start + same) == pattern.charAt(same)) same++;
            if (same == m) return start + 1;
        }
        return -1;
    }
}
```

#### Time complexity

**O(n · L)** in the worst case, where L is the total length of the patterns. Patterns that appear early are cheap. But 500,000 patterns with one letter that doesn't appear need 500,000 · 100,000 = 5 · 10^10 comparisons. That's minutes by the rough rule of 10^8 simple steps per second.

`text.indexOf(pattern)` does the same job with a faster loop. It also starts from scratch for each pattern.

#### Space complexity

**O(1)** besides the text, the current pattern and the output.

#### The bridge to the next approach

> "Every missing pattern reads the whole text. If I prepare the text once, I can look patterns up. In the sorted list of all suffixes, the occurrences of a pattern stand together. Then I need the smallest starting place in a part of an array."

### Approach 2: Suffix array and range minimum

#### What I say out loud

> "The suffixes that begin with the pattern form one block in the suffix array. Two binary searches find its borders. The entries in the block are the starting places, in dictionary order and not from left to right. So I need the minimum of the block. A **sparse table** gives it in constant time."

#### Intuition

For `mississippi`:

```text
index       0   1   2   3   4   5   6   7   8   9  10
start      10   7   4   1   0   9   8   6   3   5   2
                                        [ si  ]
                                                [ssi ]
                                        [     s      ]
```

Notice the block of `s`: it holds the starts 6, 3, 5, 2. The first entry of the block is 6, but the smallest is 2, at the very end. Dictionary order says nothing about the place in the text.

Reading the whole block is not enough: for a text of equal letters and 500,000 patterns `a`, each block has 100,000 entries.

A sparse table stores the minimum of each block of length 1, 2, 4, 8, …:

```text
length 1    10  7  4  1  0  9  8  6  3  5  2
length 2     7  4  1  0  0  8  6  3  3  2
length 4     1  0  0  0  0  3  3  2
length 8     0  0  0  0
```

A range is covered by two such blocks. They may overlap, because a value that is seen twice doesn't change a minimum. [[cses-static-range-minimum-queries|Static Range Minimum Queries]] explains this table.

#### Algorithm

1. Build the suffix array by doubling, as on [[cses-finding-patterns|Finding Patterns]].
2. Build the sparse table over the starting places.
3. For each pattern, find the block: from the number of smaller suffixes to the number of suffixes that are smaller or begin with the pattern.
4. If the block is empty, print −1. Otherwise, print its minimum plus 1.

#### Why it is correct

A pattern starts at index i exactly if the suffix from i begins with it. All these suffixes are neighbours in sorted order, and the two searches find the borders of this block, as shown on [[cses-counting-patterns|Counting Patterns]]. So the block contains exactly the starting places of the pattern, and its minimum is the first one.

#### Dry run

Example 2.

| Pattern | Block (from, to) | Covered by | Minimum | Answer |
|---|---|---|---|---|
| `ssi` | 9, 11 | one block of length 2, taken twice | min(5, 2) = 2 | 3 |
| `si` | 7, 9 | one block of length 2, taken twice | min(6, 3) = 3 | 4 |
| `sip` | 7, 8 | one entry | 6 | 7 |
| `ssp` | 11, 11 | empty | | −1 |
| `s` | 7, 11 | one block of length 4, taken twice | 2 | 3 |

#### Java code

```java title="Approach 2: suffix array and range minimum"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.Arrays;

public class Main {
    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        String text = in.readLine().trim();
        int k = Integer.parseInt(in.readLine().trim());
        int n = text.length();
        int[] order = suffixArray(text);
        int levels = 32 - Integer.numberOfLeadingZeros(n);
        int[][] least = new int[levels][];                  // least[j][i] = minimum of order[i .. i + 2^j - 1]
        least[0] = order;
        for (int j = 1; j < levels; j++) {
            int half = 1 << (j - 1);
            least[j] = new int[n - 2 * half + 1];
            for (int i = 0; i < least[j].length; i++) least[j][i] = Math.min(least[j - 1][i], least[j - 1][i + half]);
        }

        StringBuilder out = new StringBuilder();
        for (int i = 0; i < k; i++) {
            String pattern = in.readLine().trim();
            int from = border(text, order, pattern, false), to = border(text, order, pattern, true);
            if (from == to) {
                out.append("-1\n");
            } else {
                int j = 31 - Integer.numberOfLeadingZeros(to - from);       // two blocks of length 2^j cover the range
                out.append(Math.min(least[j][from], least[j][to - (1 << j)]) + 1).append('\n');
            }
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

    /** Number of suffixes that are smaller than the pattern; with after = true also those that begin with it. */
    static int border(String text, int[] order, String pattern, boolean after) {
        int lo = 0, hi = order.length;
        while (lo < hi) {
            int mid = (lo + hi) / 2;
            int c = compare(text, order[mid], pattern);
            if (c < 0 || after && c == 0) lo = mid + 1;
            else hi = mid;
        }
        return lo;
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

**O(n log n + L log n)** in the worst case. The sort takes at most 17 rounds for n = 100,000, and the table has at most 17 rows. Each pattern needs two binary searches with at most 17 steps, and each step compares at most |p| letters. My laptop needed less than 0.2 seconds for each of my large inputs.

#### Space complexity

**O(n log n)** for the sparse table: at most 17 · 100,000 `int` values, about 7 MB.

#### The bridge to the next approach

> "This is fast enough, and the patterns could even come later. But it's a lot of code: doubling, two searches and a table. If I may read all patterns first, I can read the text from left to right only once. Then 'first' comes for free: the first visit is the earliest one."

### Approach 3: Aho-Corasick with first visits (recommended)

#### What I say out loud

> "I put all patterns into a trie with links to the longest shorter ending. Reading the text, I'm always at the longest word of the trie that ends here. I note the letter number only at the first visit of a node. A visit also counts for all words on its chain of links. So at the end, I pass the numbers along the links, from deep to shallow, and keep the minimum. From the end I compute the start with the length of the pattern."

#### Intuition

A **trie** is a tree in which each edge is a letter and each node is a word. The link of a node leads to the longest proper ending of its word that is also in the tree. [[cses-counting-patterns|Counting Patterns]] builds this **Aho-Corasick automaton** step by step and proves it. There, the nodes count their visits. Here, they remember the first one.

This is the tree for Example 2. "End 5" means that the first visit was at letter 5:

```mermaid title="First visits after reading mississippi, links dotted"
flowchart TD
    R["0: root"] -- s --> N1["1: s, end 3"]
    N1 -- s --> N2["2: ss, end 4"]
    N1 -- i --> N4["4: si, never"]
    N2 -- i --> N3["3: ssi, end 5"]
    N2 -- p --> N6["6: ssp, never"]
    N4 -- p --> N5["5: sip, end 9"]
    N2 -.-> N1
    N3 -.-> N4
    N1 -.-> R
```

The links of the nodes 4, 5 and 6 lead to the root. They are not drawn.

Notice node 4, `si`. The walk was never there, because `si` always appears at the end of the longer word `ssi`. The link from node 3 brings the missing number: the word `si` ends at letter 5 too. The start is 5 − 2 + 1 = 4.

The number 0 stands for "never". This is safe, because letters are counted from 1. But a plain minimum would let 0 win, so the code must check it.

#### Algorithm

1. Build the trie. Remember the node of each input line.
2. Go through the nodes by depth. Compute the links, and fill each missing child with the entry of the linked node.
3. Read the text with one step per letter. If the node has no number yet, give it the number of this letter, counted from 1.
4. Go through the nodes from deep to shallow. If a node has a number, give it to the linked node, unless that one has a smaller number.
5. For each pattern with the number `end` and length m, print `end - m + 1`, or −1 if there is no number.

#### Why it is correct

From the page about Counting Patterns I use two facts. After each letter, the current node is the longest word of the trie that ends there. And a pattern ends at this letter exactly if its node is on the chain of links that starts at the current node.

**First ends:** let e be the first letter at which pattern p ends. At this letter, the walk stands at a node v whose chain contains p. This is also the first visit of v: an earlier visit of v would be an earlier end of p. So v gets the number e. Going from deep to shallow, each node hands its number on before the linked node hands on its own. So e reaches p.

**Nothing smaller:** each number that reaches p comes from a visit of a node whose chain contains p. So p really ends at this letter, and the number is at least e.

**Never:** if p doesn't appear, no node with p on its chain is visited. Then the number stays 0.

**From end to start:** all occurrences of p have the length m. The one that ends first starts first, at e − m + 1.

**The 30-second version to say to the interviewer:**

> "Aho-Corasick over all patterns, one pass over the text. Each node keeps the first letter at which I stood there. A node also stands for its shorter endings, so afterwards I hand these numbers along the links, deepest nodes first, and keep the minimum. All occurrences of a pattern have the same length, so the first end gives the first start. A node without a number gives −1. It's linear in the text and the patterns."

#### Dry run

Example 2. The nodes 1 to 6 are `s`, `ss`, `ssi`, `si`, `sip`, `ssp`.

| Letter | 1 `m` | 2 `i` | 3 `s` | 4 `s` | 5 `i` | 6 `s` | 7 `s` | 8 `i` | 9 `p` | 10 `p` | 11 `i` |
|---|---|---|---|---|---|---|---|---|---|---|---|
| Node | 0 | 0 | 1 | 2 | 3 | 1 | 2 | 3 | 5 | 0 | 0 |
| New number? | | | 3 | 4 | 5 | no | no | no | 9 | | |

At letter 9, the walk stands at `ssi`, which has no child for `p`. The filled entry comes from its link `si`, which has one: `sip`.

Then the numbers are handed on:

| Node | Its number | Link | Number of the link before | What happens |
|---|---|---|---|---|
| 6 `ssp` | none | root | | nothing to give |
| 3 `ssi` | 5 | 4 `si` | none | `si` gets 5 |
| 5 `sip` | 9 | root | | not needed |
| 2 `ss` | 4 | 1 `s` | 3 | 3 is smaller and stays |
| 4 `si` | 5 | root | | not needed |
| 1 `s` | 3 | root | | not needed |

| Pattern | End | Length | Answer |
|---|---|---|---|
| `ssi` | 5 | 3 | 3 |
| `si` | 5 | 2 | 4 |
| `sip` | 9 | 3 | 7 |
| `ssp` | none | 3 | −1 |
| `s` | 3 | 1 | 3 |

#### Java code

```java title="Approach 3: Aho-Corasick with first visits (recommended)"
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

        int[] first = new int[nodes];                       // first place where the word of the node ends, 0 = never
        int v = 0;
        for (int p = 0; p < text.length(); p++) {
            v = next[26 * v + text.charAt(p) - 'a'];
            if (first[v] == 0) first[v] = p + 1;            // a later visit cannot be earlier
        }
        for (int i = size - 1; i > 0; i--) {                // deep nodes first
            int end = first[queue[i]], shorter = link[queue[i]];
            if (end != 0 && (first[shorter] == 0 || end < first[shorter])) first[shorter] = end;
        }
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < k; i++) {
            int end = first[nodeOf[i]];
            out.append(end == 0 ? -1 : end - patterns[i].length() + 1).append('\n');
        }
        System.out.print(out);
    }
}
```

The root gets a number as well, but no pattern ends there, so it's never read.

#### Time complexity

**O(26 · L + n)** in the worst case. The trie has at most L + 1 nodes, and the queue handles 26 entries for each: about 13 million steps for L = 500,000. The text takes n steps, and handing on takes one step per node. My laptop needed about 0.1 seconds for each large input, including the start of Java.

#### Space complexity

**O(26 · L)**: at most 500,001 nodes with 26 `int` values are 52 MB. The patterns stay in memory too, because I need their lengths.

#### The bridge to the next approach

> "This is linear, and I stop here if all patterns are known. If the patterns arrive one by one, I need a structure for the text. Approach 2 works. There is a shorter one without a search: an automaton for all substrings of the text, which remembers the first end of each of them."

### Alternative: Suffix automaton with first ends

#### What I say out loud

> "I build the smallest automaton that accepts every substring of the text. Each state stands for a group of words that end at the same letters. So one number per state, the first end, is enough. For a pattern I follow the letters from the start state. If an arrow is missing, the pattern doesn't appear."

#### Intuition

In `mississippi`, the words `si`, `ssi` and `issi` always end together, at the letters 5 and 8. They share one state. Some of the states:

```text
state   words            end at        first end
  5     s                3, 4, 6, 7       3
 11     ss, iss          4, 7             4
 13     si, ssi, issi    5, 8             5
 14     ip, sip, ssip, ... mississip      9
```

Notice that the words of a state are endings of each other, with consecutive lengths. This is a **suffix automaton**. [[cses-distinct-substrings|Distinct Substrings]] teaches its construction. Here I only add the first ends.

#### Algorithm

1. Add the letters one by one. Each letter p creates one new state for the whole text so far, with the first end p.
2. Walk along the links from the last state, and add arrows with the new letter to the new state, until a state has such an arrow already.
3. If this arrow leads to a state that also has longer words, split that state: the copy takes the shorter words. The copy inherits the first end of the original.
4. For a pattern, follow the arrows. Print the first end minus the length plus 1, or −1 if an arrow is missing.

#### Why it is correct

I use from the other page that after each letter, the automaton contains exactly the substrings of the text so far, and that all words of one state end at the same letters.

- The words that belong to the new state are the endings of the text that did not appear before. So they end for the first time at the current letter.
- When a state is split, its words have been together up to now, with the same ends. So the first end is the same for both parts.
- Later letters can only add ends behind the current ones. So a first end never changes.

This is why no numbers have to be handed on at the end.

#### Dry run

Example 2, the questions after the text was read.

| Pattern | States (first end) | Answer |
|---|---|---|
| `ssi` | `s` → 5 (3), `s` → 11 (4), `i` → 13 (5) | 5 − 3 + 1 = 3 |
| `si` | `s` → 5 (3), `i` → 13 (5) | 5 − 2 + 1 = 4 |
| `sip` | `s` → 5 (3), `i` → 13 (5), `p` → 14 (9) | 9 − 3 + 1 = 7 |
| `ssp` | `s` → 5 (3), `s` → 11 (4), `p` → missing | −1 |
| `s` | `s` → 5 (3) | 3 − 1 + 1 = 3 |

While the text was read, six states were split. State 5, for example, was split off at the fourth letter, and its first end is 3.

#### Java code

```java title="Alternative: suffix automaton with first ends"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;

public class Main {
    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        String text = in.readLine().trim();
        int k = Integer.parseInt(in.readLine().trim());
        int n = text.length();
        int[] next = new int[26 * 2 * n];                   // next[26 * v + c], 0 = no arrow (nothing leads to the start)
        int[] link = new int[2 * n], longest = new int[2 * n], firstEnd = new int[2 * n];
        link[0] = -1;
        int states = 1, last = 0;                           // state 0 is the start, the empty word
        for (int p = 0; p < n; p++) {
            int c = text.charAt(p) - 'a', fresh = states++;
            longest[fresh] = p + 1;
            firstEnd[fresh] = p + 1;
            int v = last;
            for (; v != -1 && next[26 * v + c] == 0; v = link[v]) next[26 * v + c] = fresh;
            if (v != -1) {
                int old = next[26 * v + c];
                if (longest[old] == longest[v] + 1) {
                    link[fresh] = old;
                } else {                                    // old also has longer words: split it
                    int copy = states++;
                    longest[copy] = longest[v] + 1;
                    firstEnd[copy] = firstEnd[old];         // the shorter words were first seen there too
                    System.arraycopy(next, 26 * old, next, 26 * copy, 26);
                    link[copy] = link[old];
                    link[old] = copy;
                    link[fresh] = copy;
                    for (; v != -1 && next[26 * v + c] == old; v = link[v]) next[26 * v + c] = copy;
                }
            }
            last = fresh;
        }

        StringBuilder out = new StringBuilder();
        for (int i = 0; i < k; i++) {
            String pattern = in.readLine().trim();
            int v = 0, m = pattern.length();
            for (int p = 0; p < m; p++) {
                v = next[26 * v + pattern.charAt(p) - 'a'];
                if (v == 0) break;                          // the text does not contain this beginning
            }
            out.append(v == 0 ? -1 : firstEnd[v] - m + 1).append('\n');
        }
        System.out.print(out);
    }
}
```

#### Time complexity

**O(26 · n + L)** in the worst case. The construction makes O(n) steps in total, and each of the fewer than n copies takes 26 entries. A pattern takes one step per letter, without a log factor. About 0.1 seconds on my laptop for the same inputs.

#### Space complexity

**O(26 · n)**: at most 2n states with 26 `int` values each, about 21 MB for n = 100,000.

## 5. Comparison table

n = length of the text, k = number of patterns, L = total length of the patterns. No approach depends on chance.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Search from the left | O(n · k) for random letters | O(n · L) | O(1) |
| 2. Suffix array and minimum | O(n log n + L log n) | O(n log n + L log n) | O(n log n) |
| 3. Aho-Corasick, first visits | O(26 · L + n) | O(26 · L + n) | O(26 · L) |
| Alternative: suffix automaton | O(26 · n + L) | O(26 · n + L) | O(26 · n) |

The input and the output are not counted.

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Search from the left | One loop, or one call of `indexOf` | Each missing pattern reads the whole text | For a few patterns |
| 2. Suffix array and minimum | Patterns can come later; also gives counts and lists | The longest code on this page | If you need the suffix array anyway |
| 3. Aho-Corasick, first visits | One pass; the first visit is the earliest one | All patterns needed first | The answer in an interview |
| Alternative: suffix automaton | Patterns can come later, no log factor | The construction is hard to explain | If you know it well, or the text grows at its end |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 3. It uses one well-known structure, and the new idea fits into two sentences: note the first visit, and hand the smaller number along the links.

**Is it optimal?** For a fixed alphabet, yes, up to a constant factor. A correct program must read essentially the whole input in the worst case, so Ω(n + L) is a lower bound.

**When another one is better in practice:** if users type search words one after the other, the text must be prepared, not the patterns. Then take Approach 2 or the alternative.

**Where to stop:** after Approach 3. Mention the version for patterns that arrive later, and write it only on request.

## 7. Interview script: code it and test it

### What I say while coding

> "The trie and the links are standard. Missing children are filled, so reading is one table step per letter."

> "`first` holds the letter number counted from 1. Then 0 can mean 'never', and Java fills the array with 0 anyway."

> "While reading, I write only if the entry is still 0. The text is read from left to right, so the first number is the smallest."

> "For the links, I go through the queue backwards. I must check for 0 on both sides: a node without a number gives nothing, and a link without a number takes everything."

> "At the end I subtract the length of the pattern, not the depth of some other node. That's why I kept the patterns."

### Testing out loud

**A normal case, Example 1, `aybabtu`:** the nodes are `b`, `ba`, `bab`, `a`, `ab`, `abc`. The first visits are 3, 4, 5, 1, and none for the last two. Handing on gives `ab` the number 5, and `a` keeps 1. The answers are 5 − 3 + 1 = 3, −1 and 1. Correct.

**One letter, `a` with `a`, `b`, `aa`:** only node `a` is visited, at letter 1. It prints 1, −1, −1. Correct.

**All letters equal, `aaaa` with `a`, `aa`, `aaaa`, `aaaaa`:** the first visits are 1, 2, 3, 4 for the lengths 1 to 4. Each link has a smaller number already, so nothing changes. It prints 1, 1, 1, −1. Correct.

**The same pattern twice, `banana` with `ana`, `ana`, `zz`:** both lines point to the same node, with the number 4. It prints 2, 2, −1. Correct.

**The whole text, `banana` with `banana`, `a`, `z`:** the walk goes down the path of `banana`. `a` is never visited itself. It gets 6 from `banana`, then 4, then 2 from `ba`. It prints 1, 2, −1. Correct.

**Longer than the text, `banana` with `zz`, `bananas`, `ana`:** the last node of `bananas` has no number. `ana` gets 6 and then 4. It prints −1, −1, 2. Correct.

**Only visited inside of a longer pattern, `abcd` with `abcx`, `bc`, `c`:** `abc` is visited at letter 3. It hands 3 to `bc`, and `bc` hands it to `c`. It prints −1, 2, 3. Correct.

**Official tests:** this site has only one stored CSES test for this problem, with three patterns. All programs on this page pass it. So I also compared all programs with Java's `indexOf` on about 1,500 other inputs: all short texts over `a`, `ab` and `abc`, random ones, and large shapes. All except Approach 1 ran with n = 100,000 and L = 500,000. Approach 1 got at most 2,000 of each.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 3 min | Counting from 1, −1, only the first place |
| Slow way | 3 min | Why missing patterns are the bad case |
| Suffix array idea | 5 min | One block, minimum instead of the first entry |
| Automaton | 10 min | Trie, links, longest word that ends here |
| First visits | 5 min | End instead of start, handing on, the special 0 |
| Code | 12 min | Trie, queue, reading, backward pass |
| Test | 4 min | Example 2 with `si`, equal letters |
| Challenges and follow-ups | 3 min | Patterns that arrive later |

**Where the time should go:** into the automaton. If you have solved Counting Patterns before, say so, and spend the time on the minimum and the meaning of 0.

**If you get stuck:**

1. If the links don't come, keep the trie and walk down from every place, from left to right. Note the first start in each node. This is correct, but slow for long patterns.
2. If you are unsure about ends and starts, write both under the text for `ssi` and `si`, as in section 3.
3. If you prefer the suffix array, give Approach 2. For the minimum, a segment tree also works.

## 9. Interviewer challenges

### About the numbers

#### Why do you store the end and not the start?

**What they are testing:** whether you see what a node stands for.

**How to reason:** ask what is the same for all words on a chain.

**What I say:** "All words on one chain end at the same letter, but they start at different ones. If I stored the start of `ssi`, which is 3, and handed it to `si`, it would be wrong, since `si` starts at 4. The end is the same for both. The length of the pattern is only used when I print."

**Nuance:** you could store starts and add the difference of the depths when you hand them on. That's correct too, with one more array for the depths.

#### Can a later visit of a longer word bring a smaller number to a shorter word?

**What they are testing:** whether you understand why a minimum is needed, and not only "copy if empty".

**How to reason:** a node can receive from several nodes, and it can have its own visit.

**What I say:** "The number itself is never changed by a later visit, because I write only the first one. But the shorter word can be visited late itself and early as an ending of a longer word. So I need the smaller one of both. In `mississippi`, it's the other way round: `s` has 3 of its own, and `ss` offers 4. Then the 3 must stay."

**Nuance:** if I always overwrite the number of the link, Example 2 prints 4 instead of 3 for `s`.

### About the alternatives

#### In the suffix array, why isn't the first suffix of the block the first occurrence?

**What they are testing:** whether you keep two orders apart.

**How to reason:** what is the list sorted by?

**What I say:** "It is sorted alphabetically by what follows the pattern. For `si`, the block has `sippi` from index 6 and then `sissippi` from index 3. The first in the alphabet is the later one in the text. So I need the minimum of the starting places."

**Nuance:** for "does it appear" and "how often", the order inside of the block doesn't matter. That's why the two easier problems need no table.

#### In the suffix automaton, why does the copy take the first end of the original?

**What they are testing:** whether you can explain the one line that is new.

**How to reason:** what did the words of the copy have in common with the original before this letter?

**What I say:** "Before this letter, the words of both states ended at exactly the same letters. So their first ends were equal, and the current letter is only one more end for the shorter words."

**Nuance:** with the current letter instead, the program prints 6, 7, 7, −1, 4 for Example 2 instead of 3, 4, 7, −1, 3. I ran it.

## 10. Follow-up questions the interviewer might ask

**"Print the last place instead of the first."**
Write the number at every visit, so the last one wins, and hand on the maximum. Then 0 needs no special case. O(26 · L + n) time, the same space.

**"Print the first place and the number of occurrences."**
Keep two numbers per node: the minimum of the ends and the sum of the visits. Both are handed on in the same backward pass. O(26 · L + n) time.

**"Each pattern comes with a place l, and you want the first occurrence that starts at l or behind it."**
With the suffix array: find the smallest entry that is at least l in the block. If all questions are known, sort them and use a tree, O((n + k) log n + L log n). Online, a persistent segment tree works, with O(n log n) space. [[cses-range-queries-and-copies|Range Queries and Copies]] explains persistence.

**"The text grows at its end, and patterns come in between."**
The suffix automaton takes one letter at a time, O(1) amortized steps for a fixed alphabet. First ends never change. A pattern takes O(|p|). O(26 · n) space.

**"Which pattern appears first in the text?"**
Compute all first places and take the smallest one. For equal starts, ask for a rule, for example the longest pattern. O(26 · L + n) time.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Taking the first entry of the block in the suffix array.** Example 2 prints 6, 7, 7, −1, 7 (verified). The array is in dictionary order.
- **Forgetting the words inside of longer words.** Without handing on, `si` in Example 2 gets −1, although it appears twice (verified). Example 1 is still right.
- **Storing starts and handing them on unchanged.** Words on the same chain share the end, not the start.
- **Calling `indexOf` for each pattern because it stops early.** It doesn't stop early for patterns that are missing.

### Implementation mistakes

> [!MISTAKE] Letting 0 win the minimum
> With `Math.min(first[shorter], end)`, "never" looks like the earliest place. Example 2 prints −1 for `si`, and `aaaa` with the pattern `aa` gives −1 (verified). Example 1 is still right.

- **Overwriting the number at each visit.** That gives the last place. Example 2 prints 6, 7, 7, −1, 6 (verified).
- **Handing on without a comparison.** `s` in Example 2 gets 4 instead of 3 (verified).
- **Handing on from shallow to deep.** Example 2 is still right. For `abcd` with `abcx`, `bc`, `c`, the pattern `c` gets −1 instead of 3 (verified). It needs a chain of three words.
- **Printing the end.** Example 1 prints 5 for `bab` (verified). For patterns with one letter, the mistake is invisible.
- **Counting from 0 while reading.** Then a word that ends at the first letter has the number 0, which means "never".

## 12. Pattern recognition

**The pattern:** collect one value per state of an automaton, then combine the values along the links. Sum for "how often", minimum for "where first", "or" for "at all".

**Signals in the problem statement:**

- Many patterns, one text, and a limit on the total length.
- "First" or "last" place, so a minimum or a maximum and no list.
- The answer −1 for missing patterns, which are the slow case of a direct search.

**Related problems in this list:**

- [[cses-counting-patterns|Counting Patterns]]: the same automaton with sums. It teaches the links.
- [[cses-finding-patterns|Finding Patterns]]: YES or NO. It teaches the suffix array.
- [[cses-static-range-minimum-queries|Static Range Minimum Queries]]: the table for the minimum of a block.
- [[cses-distinct-substrings|Distinct Substrings]]: teaches the suffix automaton.
- [[cses-string-matching|String Matching]]: one pattern in one text.

**Takeaway:** store what a whole chain has in common. Here it is the end, and each pattern gets its own start from its length.

## 13. 60-second revision card

**Key insight:** all words on a chain of links end at the same letter. The first end of a pattern is the smallest first visit among the nodes whose chain contains it.

**Invariant:** when a node hands its number on, it already holds the first end of its word.

**Complexity:** O(26 · L + n) time, O(26 · L) space.

**Code skeleton:**

```java title="Pattern Positions with Aho-Corasick"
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

        int[] next = new int[26 * (letters + 1)];
        int[] nodeOf = new int[k];
        int nodes = 1;
        for (int i = 0; i < k; i++) {
            int v = 0;
            for (int p = 0; p < patterns[i].length(); p++) {
                int slot = 26 * v + patterns[i].charAt(p) - 'a';
                if (next[slot] == 0) next[slot] = nodes++;
                v = next[slot];
            }
            nodeOf[i] = v;
        }

        int[] queue = new int[nodes], link = new int[nodes];
        int size = 1;
        for (int head = 0; head < size; head++) {
            int v = queue[head];
            for (int c = 0; c < 26; c++) {
                int child = next[26 * v + c];
                int detour = v == 0 ? 0 : next[26 * link[v] + c];
                if (child == 0) {
                    next[26 * v + c] = detour;
                } else {
                    link[child] = detour;
                    queue[size++] = child;
                }
            }
        }

        int[] first = new int[nodes];
        int v = 0;
        for (int p = 0; p < text.length(); p++) {
            v = next[26 * v + text.charAt(p) - 'a'];
            if (first[v] == 0) first[v] = p + 1;
        }
        for (int i = size - 1; i > 0; i--) {
            int end = first[queue[i]], shorter = link[queue[i]];
            if (end != 0 && (first[shorter] == 0 || end < first[shorter])) first[shorter] = end;
        }
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < k; i++) {
            int end = first[nodeOf[i]];
            out.append(end == 0 ? -1 : end - patterns[i].length() + 1).append('\n');
        }
        System.out.print(out);
    }
}
```

**Main traps:**

- 0 means "never" and must not win the minimum.
- Write only at the first visit.
- Hand on from deep to shallow.
- Start = end − length + 1, with the length of the pattern itself.

**What to say in one breath:** "I build Aho-Corasick over all patterns and read the text once. Each node keeps the first letter at which I stood there. Shorter words end there too, so I hand the numbers along the links, deepest first, keeping the minimum and ignoring nodes that were never visited. All occurrences of a pattern have the same length, so the first end minus the length plus one is the first start."
