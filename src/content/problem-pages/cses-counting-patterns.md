---
problemId: cses-counting-patterns
title: Counting Patterns
source: cses
sourceUrl: https://cses.fi/problemset/task/2103
difficulty: hard
patterns: [strings, aho-corasick, trie, suffix-array, bfs]
relatedLessons: [a12-trie, a12-prefix-matching, a6-bfs, a3-lower-upper-bounds, a1-time-complexity]
companies: []
timeToSolve: 45
---

## 1. Problem restatement

You get one text and k patterns. For each pattern, print at how many places of the text it starts. Occurrences may overlap, and each starting place counts.

**Example 1** (the CSES example)

```text
Input        Output
aybabtu      1
3            0
bab          2
abc
a
```

`bab` starts at one place, `abc` nowhere. The letter `a` stands at two places.

**Example 2** (an extra example)

```text
Input        Output
banana       2
5            2
ana          1
na           3
nan          2
a
ana
```

`ana` starts at the second and at the fourth letter. The two occurrences share an `a`, and both count. The last line asks for `ana` again and gets the same answer.

**What the problem statement guarantees**

- 1 ≤ n ≤ 10^5, where n is the length of the text.
- 1 ≤ k ≤ 5 · 10^5.
- All patterns together have at most 5 · 10^5 letters.
- The text and the patterns consist of the letters a–z.
- Time limit: 1 second (memory limit 512 MB).

## 2. Practice first: try it before reading on

If you have not solved this yet, stop here and try. Counting one word is a loop. Here the words can be numerous, contain each other, and repeat.

**How to practise**

1. Set a timer for 45 minutes and talk out loud.
2. Write the direct solution. How many steps does it take for 500,000 patterns with one letter?
3. Read `banana` once from left to right, with all patterns of Example 2 in your head. At each letter, say which patterns end here.
4. Which patterns end at the last letter? What do these patterns have in common?
5. Test with both examples, with equal letters, and with a pattern longer than the text.

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> At the last letter of `banana`, three of the patterns end: `ana`, `na` and `a`. Each of them is an ending of the longest one. So if you know the longest pattern that ends here, what else do you know?

> [!HINT] Hint 2: the kind of tool you need
> Put all patterns into a tree of letters, so that patterns with the same beginning share a path. Read the text and stand at the deepest node whose word ends at the current letter. For the moment when the next letter doesn't fit, each node needs a link to the longest shorter word of the tree that is an ending of its own word.

> [!HINT] Hint 3: almost the whole plan
> Build the tree. Compute the links level by level: the link of a child with letter c is where the link of its parent goes with c. Fill in the missing children in the same way, so that each node has a step for every letter. Read the text and add 1 to the counter of the node you reach. At the end, go through the nodes from the deepest to the shallowest, and add each counter to the counter of the linked node. The answer of a pattern is the counter of its node.

**Check yourself before revealing the walkthrough**

- [ ] Example 1 gives 1, 0, 2
- [ ] Example 2 gives 2, 2, 1, 3, 2
- [ ] `aa` in `aaaa` is counted three times
- [ ] A pattern that appears twice in the input gets both answers
- [ ] I can say why the work doesn't depend on the number of matches

## 3. Interview script: understand the problem (≈3 min)

**Me:** I count starting places, so overlapping occurrences all count?

**Interviewer:** Yes. `aa` appears three times in `aaaa`.

**Me:** Can one pattern be a part of another one, or come twice?

**Interviewer:** Both can happen.

**Me:** Then a single place of the text can belong to many patterns. Let me mark in Example 2 where each pattern ends.

```text
place          0  1  2  3  4  5
text           b  a  n  a  n  a

a ends at         x     x     x        3
na ends at              x     x        2
ana ends at             x     x        2
nan ends at                x           1
```

**Me:** Counting the ends is the same as counting the starts. And I see something: wherever `ana` ends, `na` and `a` end as well.

**Interviewer:** How large can the sum of all answers be?

**Me:** With 500,000 patterns `a` and a text of 100,000 `a`, it's 5 · 10^10. So I can't touch every match one by one. I have to count many at once.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| n ≤ 10^5, k ≤ 5 · 10^5 | One pass over the text per pattern costs up to 5 · 10^10 steps. |
| Total pattern length ≤ 5 · 10^5 | A tree with one node per pattern letter is possible. |
| Letters a–z | 26 children per node fit into a table. |
| Time limit 1 s | Input and output must be fast, with up to 500,000 answers. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| Overlapping occurrences count | After a match, I must not jump behind it. |
| Patterns can contain each other | At one place of the text, several patterns can end. |
| Patterns can repeat | I remember a node for each input line, not a line for each node. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| No pattern is empty | The empty word would have no useful answer. |
| I may read all patterns before the first answer | The input is a file. If not, I'd prepare the text instead. |

### Edge cases I will keep in mind

- A text with one letter.
- All letters equal: many overlaps.
- The same pattern twice.
- A pattern longer than the text.
- A pattern that appears only inside of a longer pattern that fails at its last letter.

## 4. Think out loud: from first idea to best solution

> "Counting each pattern alone reads the text k times. If I put the patterns into a tree, I can follow all of them at once from each place of the text. That's still slow if the walks are long. The walks from neighbouring places read the same letters. So I want one walk that never goes back."

### Approach 1: Try every place for every pattern (too slow)

#### What I say out loud

> "For each pattern, I try every place of the text, compare letter by letter, and count the places where all letters agree."

#### Intuition

This is the definition of the answer, turned into two loops.

#### Algorithm

For each pattern, go through all places where it still fits. Count the places at which all its letters agree.

#### Why it is correct

Each possible starting place is checked once, and it is counted exactly if the pattern stands there. The loop moves by one place even after a match, so overlaps are counted.

#### Dry run

Example 2, `banana`.

| Pattern | Letters that agree at place 0, 1, 2, … | Count |
|---|---|---|
| `ana` | 0, 3, 0, 3 | 2 |
| `na` | 0, 0, 2, 0, 2 | 2 |
| `nan` | 0, 0, 3, 0 | 1 |
| `a` | 0, 1, 0, 1, 0, 1 | 3 |
| `ana` | 0, 3, 0, 3 | 2 |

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
            out.append(countAll(text, pattern)).append('\n');
        }
        System.out.print(out);
    }

    /** Tries every start position and counts the hits. */
    static int countAll(String text, String pattern) {
        int m = pattern.length(), count = 0;
        for (int start = 0; start + m <= text.length(); start++) {
            int same = 0;
            while (same < m && text.charAt(start + same) == pattern.charAt(same)) same++;
            if (same == m) count++;
        }
        return count;
    }
}
```

#### Time complexity

**O(n · L)** in the worst case, where L is the total length of all patterns. For 500,000 patterns with one letter, these are 500,000 · 100,000 = 5 · 10^10 comparisons. By the rough rule of 10^8 simple steps per second, that takes minutes.

A better search for each single pattern, such as KMP, doesn't help in this case: it also reads the text once per pattern.

#### Space complexity

**O(1)** besides the text, the current pattern and the output.

#### The bridge to the next approach

> "The patterns `ana` and `a` begin with the same letter, and I compare it twice at each place. If I put all patterns into one tree, patterns with the same beginning share the work. Then I go down the tree once from each place, and I meet all patterns that start there."

### Approach 2: Walk down a tree from every place (too slow in the worst case)

#### What I say out loud

> "I build a **trie**: a tree in which each edge is a letter, and each node stands for the word on the way from the root. From each place of the text I follow the letters down until there is no child. Each node on the way is a word that starts here, so I add 1 to its counter."

#### Intuition

The trie of Example 2. The numbers are given in the order in which the nodes are created:

```text
root 0
 +-- a --> 1 "a"  -- n --> 2 "an"  -- a --> 3 "ana"
 +-- n --> 4 "n"  -- a --> 5 "na"  -- n --> 6 "nan"
```

Notice that `na` has no node of its own that is separate from `nan`: it lies on the way. And the two lines with `ana` end at the same node 3. [[nc-implement-trie|Implement Trie]] introduces this structure.

#### Algorithm

1. Insert each pattern letter by letter, and create missing nodes. Store in `nodeOf` where each pattern ends.
2. For each place of the text, start at the root and follow the letters. Add 1 to the counter of each node that is reached. Stop when there is no child, or at the end of the text.
3. The answer of a pattern is the counter of its node.

The children are stored in one large array: `next[26 * v + c]` is the child of node v for letter number c. The value 0 means "none". That's safe, because the root is never a child.

#### Why it is correct

From place i, the walk visits the node of a word exactly if the text continues from i with this word. So after all walks, the counter of a node is the number of places where its word starts.

#### Dry run

Example 2.

| Start | Letters and nodes | Why it stops |
|---|---|---|
| 0 | `b` | no child of the root |
| 1 | `a` 1, `n` 2, `a` 3 | no child for `n` |
| 2 | `n` 4, `a` 5, `n` 6 | no child for `a` |
| 3 | `a` 1, `n` 2, `a` 3 | end of the text |
| 4 | `n` 4, `a` 5 | end of the text |
| 5 | `a` 1 | end of the text |

The counters of the nodes 1 to 6 are 3, 2, 2, 2, 2, 1. The patterns end at the nodes 3, 5, 6, 1, 3, so the output is 2, 2, 1, 3, 2.

#### Java code

```java title="Approach 2: walk down a tree from every place (only for small inputs)"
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

        int[] count = new int[nodes];
        for (int start = 0; start < text.length(); start++) walk(text, start, next, count);
        StringBuilder out = new StringBuilder();
        for (int node : nodeOf) out.append(count[node]).append('\n');
        System.out.print(out);
    }

    /** Follows the text from one start position down the tree, and counts each node on the way. */
    static void walk(String text, int start, int[] next, int[] count) {
        int v = 0;
        for (int p = start; p < text.length(); p++) {
            v = next[26 * v + text.charAt(p) - 'a'];
            if (v == 0) return;                             // no pattern goes on like this
            count[v]++;
        }
    }
}
```

#### Time complexity

**O(L + n · m)** in the worst case, where m is the length of the longest pattern. For short patterns this is very good. But a text of 100,000 `a` with one pattern of the same kind needs 5,000,050,000 steps, counted in a run. That took about 17 seconds on my laptop.

#### Space complexity

**O(26 · L)**: each node has 26 entries, and there are at most L + 1 nodes. For L = 500,000 these are 13 million `int` values, 52 MB.

#### The bridge to the next approach

> "Look at the walks from 1 and 2. The first one reads `ana` and stops at the next `n`. The second one starts again and reads `n`, `a`, which I have seen already. After reading `ana`, I know that the text ends with `na` here. So I could go directly to the node `na` and read on with `n`. For that, each node needs a link to the longest ending of its word that is also in the tree."

### Approach 3: Links between the nodes, one pass (recommended)

#### What I say out loud

> "I add a link to each node: to the longest shorter word in the tree that is an ending of its word. Now I read the text only once. I always stand at the longest word of the tree that ends at the current letter. If the next letter doesn't fit, I follow the link. This is the **Aho-Corasick automaton**. I count only the longest word at each letter. Afterwards I pass the counters along the links, because all shorter words that end there are on this chain."

#### Intuition

Solid arrows are the edges of the trie, dotted arrows are the links:

```mermaid title="The trie of ana, na, nan, a with its links (dotted)"
flowchart TD
    R["0: root"] -- a --> N1["1: a"]
    R -- n --> N4["4: n"]
    N1 -- n --> N2["2: an"]
    N2 -- a --> N3["3: ana"]
    N4 -- a --> N5["5: na"]
    N5 -- n --> N6["6: nan"]
    N3 -.-> N5
    N5 -.-> N1
    N6 -.-> N2
    N2 -.-> N4
    N1 -.-> R
    N4 -.-> R
```

Notice the chain of node 3: `ana` → `na` → `a` → root. These are exactly the words of the tree that are endings of `ana`. So a visit at node 3 is a match for all of them.

Reading the text looks like this:

```text
text        b     a     n     a     n     a
node        0     1     2     3     6     3
word        -     a     an    ana   nan   ana
                              ^     ^
                     no child for n at 3: its link 5 (na) has one, node 6
```

Notice the step from 3 to 6. The walk doesn't go back in the text. It gives up the first letter of `ana` and keeps `na`.

To avoid following several links at one letter, I fill in every missing child once: "at node 3 with letter n, go to 6". Then each letter costs one step.

#### Algorithm

1. Build the trie, as in Approach 2.
2. Go through the nodes by depth with a queue (a [[a6-bfs|breadth-first search]]). For node v and each letter c, let `detour` be the entry for c at the link of v. For the root, `detour` is the root.
   - If v has a child for c, the link of this child is `detour`. Put the child into the queue.
   - If not, write `detour` into the empty place.
3. Read the text. For each letter, make one step and add 1 to the counter of the node.
4. Go through the queue backwards, so from deep to shallow. Add the counter of each node to the counter of its link.
5. The answer of a pattern is the counter of its node.

#### Why it is correct

I call a word "known" if it is in the trie, so if it is a beginning of some pattern. If a word is known, all its beginnings are known too.

**The table is right.** Claim: after node v is processed, its entry for c is the longest known ending of the word "v, then c". The word itself counts as an ending here, and so does the empty word.

- If there is a child, the whole word is known, and nothing is longer.
- If not, the longest known ending is shorter. It has the form x + c or it is empty. Here x is a proper ending of the word of v, and x is known because x + c is. The link of v is the longest such x. So x + c is an ending of "link of v, then c", and the entry of the link gives the longest one. The link has a smaller depth, so it was processed before.

By the same argument, the link of the child is the entry of the link of v: it is the longest known ending of "v, then c" that is shorter than the word itself. For a child of the root, that is the empty word, the root.

**Invariant of the reading:** after each letter, the current node is the longest known ending of the text read so far. If the new longest known ending is x + c, then x was a known ending before this letter. So x is an ending of the old node's word, and the table entry finds x + c.

**The counting is right.** A pattern ends at the current letter exactly if it is an ending of the text read so far. It is known, so it is not longer than the word of the current node, and it is an ending of this word. All known endings of a word are on its chain of links. So each letter must count for every node on the chain of the current node. The backward pass does this: a link always leads to a smaller depth, so when a node gives its counter away, it has already received everything from deeper nodes.

**The 30-second version to say to the interviewer:**

> "I put the patterns into a trie and give each node a link to its longest proper ending in the trie. Reading the text, I'm always at the longest word of the trie that ends here, one table step per letter. All other patterns that end here are on the chain of links. I don't walk the chain each time. I count the visits per node, and at the end I add the counters along the links, from deep to shallow. That's linear in the text and the patterns, no matter how many matches there are."

#### Dry run

Example 2. First the links, by depth:

| Node taken from the queue | Children found | `detour` = link of the child | Some filled places |
|---|---|---|---|
| 0 root | 1 `a`, 4 `n` | 0, 0 | |
| 1 `a` | 2 `an` | 4: root goes with `n` to 4 | `a` → 1 |
| 4 `n` | 5 `na` | 1: root goes with `a` to 1 | `n` → 4 |
| 2 `an` | 3 `ana` | 5: node 4 goes with `a` to 5 | `n` → 4 |
| 5 `na` | 6 `nan` | 2: node 1 goes with `n` to 2 | `a` → 1 |
| 3 `ana` | none | | `a` → 1, `n` → 6 |
| 6 `nan` | none | | `a` → 3, `n` → 4 |

Reading `banana` visits 0, 1, 2, 3, 6, 3. So the counters of the nodes 1 to 6 are 1, 1, 2, 0, 0, 1. Now the backward pass:

| Node | Gives | To its link | Counter of the link after it |
|---|---|---|---|
| 6 `nan` | 1 | 2 `an` | 2 |
| 3 `ana` | 2 | 5 `na` | 2 |
| 5 `na` | 2 | 1 `a` | 3 |
| 2 `an` | 2 | 4 `n` | 2 |
| 4 `n` | 2 | 0 root | not needed |
| 1 `a` | 3 | 0 root | not needed |

The counters are now 3, 2, 2, 2, 2, 1, the same as in Approach 2. The output is 2, 2, 1, 3, 2.

#### Java code

```java title="Approach 3: links between the nodes, one pass (recommended)"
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

        int[] count = new int[nodes];
        int v = 0;
        for (int p = 0; p < text.length(); p++) {
            v = next[26 * v + text.charAt(p) - 'a'];
            count[v]++;                                     // only the longest word that ends here
        }
        for (int i = size - 1; i > 0; i--) {                // deep nodes first
            count[link[queue[i]]] += count[queue[i]];       // the shorter word ends there as well
        }
        StringBuilder out = new StringBuilder();
        for (int node : nodeOf) out.append(count[node]).append('\n');
        System.out.print(out);
    }
}
```

While the queue is processed, the table holds both kinds of entries: real children and filled places. This works because the row of a node contains only real children until the node itself is taken from the queue.

#### Time complexity

**O(26 · L + n)** in the worst case. Building the trie takes one step per pattern letter. The queue takes each of the at most L + 1 nodes once, with 26 entries: about 13 million steps for L = 500,000. Reading takes one step per text letter, and the backward pass one per node.

The number of matches doesn't appear in the formula. My laptop needed about 0.1 seconds for each of my large inputs, among them 500,000 patterns with one letter, and the two inputs with equal letters.

#### Space complexity

**O(26 · L)**: at most 52 MB for the table, plus a few arrays with one entry per node, and the stored patterns. That fits into 512 MB.

#### The bridge to the next approach

> "This is linear, so I stop here. It needs all patterns before it reads the text. If the text is fixed and the patterns come one by one, I'd prepare the text instead: sort its suffixes and count with two binary searches."

### Alternative: Two borders in the suffix array

#### What I say out loud

> "I sort all endings of the text, the suffixes, once. All suffixes that begin with a pattern form one block in this order. I search the beginning and the end of the block. The difference is the number of occurrences."

#### Intuition

For `banana`:

```text
index   start   suffix
  0       5     a          \
  1       3     ana         |  begin with a: index 0 to 2, 3 times
  2       1     anana      /
  3       0     banana
  4       4     na         \   begin with na: index 4 to 5, twice
  5       2     nana       /
```

Notice that each starting place appears once in the list. So the size of the block is the number of starting places of the pattern, and overlaps are no special case.

#### Algorithm

1. Build the suffix array by doubling, exactly as on [[cses-finding-patterns|Finding Patterns]]. That page explains the method and proves it.
2. For each pattern, find the number of suffixes that are smaller than the pattern, and the number of suffixes that are smaller or begin with it. Both are binary searches.
3. Print the difference.

#### Why it is correct

In sorted order, first come the suffixes that are smaller than the pattern in its first letters, then those that begin with it, then the larger ones. The first search counts the first group, the second search counts the first two groups. What remains is the group that begins with the pattern. Each occurrence at place i belongs to exactly one suffix, the one from i.

#### Dry run

Example 2.

| Pattern | Smaller | Smaller or begins with it | Count |
|---|---|---|---|
| `ana` | 1 | 3 | 2 |
| `na` | 4 | 6 | 2 |
| `nan` | 5 | 6 | 1 |
| `a` | 0 | 3 | 3 |
| `ana` | 1 | 3 | 2 |

As one full search, here is the end of the block for `ana`: the middle suffix `banana` is larger, so hi = 3. `ana` begins with it, so lo = 2. `anana` begins with it, so lo = 3. The result is 3.

#### Java code

```java title="Alternative: two borders in the suffix array"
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
            out.append(border(text, order, pattern, true) - border(text, order, pattern, false)).append('\n');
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

**O(n log n + L log n)** in the worst case. The sort takes at most 17 rounds for n = 100,000. Each pattern needs two binary searches with at most 17 steps, and each step compares at most as many letters as the pattern has. That's at most 34 · 500,000 = 1.7 · 10^7 letter comparisons in total. My laptop needed less than 0.2 seconds for the same inputs as above.

#### Space complexity

**O(n)**: a few `int` arrays, about 2 MB.

## 5. Comparison table

n = length of the text, k = number of patterns, L = total length of the patterns, m = length of the longest pattern. No approach depends on chance.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Try every place | O(n · k) for random letters | O(n · L) | O(1) |
| 2. Walk from every place | O(L + n log L) for random letters | O(L + n · m) | O(26 · L) |
| 3. Links, one pass | O(26 · L + n) | O(26 · L + n) | O(26 · L) |
| Alternative: suffix array | O(n log n + L log n) | O(n log n + L log n) | O(n) |

The input and the output are not counted.

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Try every place | No preparation, a few lines | Reads the text for each pattern | For a handful of patterns |
| 2. Walk from every place | The tree is easy to explain | Up to n²/2 steps for long patterns | If all patterns are short, such as words of a language |
| 3. Links, one pass | Linear, independent of the number of matches | The links need care, 52 MB | The answer in an interview |
| Alternative: suffix array | Patterns can come later, little memory | Longer code, a log factor | If the text is fixed and the patterns are not known yet |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 3. Develop it from Approach 2: first the trie, then the question of what is lost when a walk stops, then the links. If you know suffix arrays better, the alternative is an equally good answer here.

**Is it optimal?** For a fixed alphabet, yes, up to a constant factor. A correct program must read essentially all letters in the worst case, so Ω(n + L) is a lower bound.

**When another one is better in practice:** for a list of normal words, Approach 2 is fast, because no walk is longer than the longest word. It also needs no links, so patterns can be added at any time.

**Where to stop:** after Approach 3. If memory is a topic, mention that the 26 entries per node can be replaced by small maps, at the price of slower steps.

## 7. Interview script: code it and test it

### What I say while coding

> "One array for all children, 26 places per node. 0 means 'no child', which is safe, because the root is nobody's child."

> "I store the end node for each input line. So repeated patterns need no special treatment."

> "The queue gives me the nodes by depth. When I take node v, its link is shallower, so that row is already complete."

> "The root is special: its missing children lead to the root, and its children link to the root."

> "Reading is one line: go to the next node, add 1. Then I walk the queue backwards and add each counter to the link."

### Testing out loud

**A normal case, Example 1, `aybabtu`:** the trie has the nodes 1 `b`, 2 `ba`, 3 `bab`, 4 `a`, 5 `ab`, 6 `abc`. Reading visits 4, 0, 1, 2, 3, 0, 0. Going backwards, 3 gives 1 to 5, 2 gives 1 to 4, so `a` gets 2. The output is 1, 0, 2. Correct.

**One letter, `a` with `a`, `b`, `aa`:** reading visits node 1. The deeper node `aa` has the counter 0 and gives 0. It prints 1, 0, 0. Correct.

**All letters equal, `aaaa` with `a`, `aa`, `aaaa`, `aaaaa`:** the nodes form a chain, and reading visits 1, 2, 3, 4. Going backwards, the counters become 0, 1, 2, 3, 4 for the lengths 5, 4, 3, 2, 1. It prints 4, 3, 1, 0. Correct.

**The same pattern twice:** `ana` in Example 2. Both lines point to node 3 and print 2. Correct.

**A pattern longer than the text, `banana` with `zz`, `bananas`, `ana`:** reading goes down the path of `bananas` for six letters and never reaches its last node. The nodes 6 and 8, `bana` and `banana`, both give 1 to `ana`. It prints 0, 0, 2. Correct.

**A pattern hidden in a longer one that fails, `abcd` with `abcx`, `bc`, `c`:** reading visits `a`, `ab`, `abc` and then the root. The node `abc` gives its 1 to `bc`, and this one gives it to `c`. It prints 0, 1, 1. Correct.

**Official tests:** all programs on this page pass the 2 CSES tests stored with this site. They are tiny. So I also compared all programs with Java's own string search on about 1,500 other inputs: all short texts over `a`, `ab` and `abc`, random ones, and large shapes. Approach 3 and the alternative ran with n = 100,000 and L = 500,000, the first two with 2,000 each.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 3 min | Overlaps, repeated patterns, patterns inside patterns |
| Two slow ways | 6 min | One search per pattern, trie from every place |
| Links | 10 min | Draw the trie of Example 2, find the links by hand |
| Counting | 4 min | Only the longest word, then add along the links |
| Code | 12 min | Trie, queue, reading, backward pass |
| Test | 5 min | Example 2, equal letters |
| Challenges and follow-ups | 5 min | Order of the backward pass, suffix array |

**Where the time should go:** into the drawing with the links. Find two or three of them by hand first, then ask how the link of a child follows from its parent.

**If you get stuck:**

1. Say the solution for one pattern: KMP. The links are the same idea, with a tree instead of a single word.
2. If you can't get the filled table right, keep the plain trie. While reading, follow links until there is a child. That is also linear for the reading, and easier to explain.
3. If the links don't come at all, offer the suffix array with a comparison sort. It counts correctly with two binary searches.

## 9. Interviewer challenges

### About the counting

#### Why don't you follow the chain of links at every letter and count directly?

**What they are testing:** whether you see the hidden cost of many matches.

**How to reason:** how long can a chain be?

**What I say:** "It would be correct, but slow. For a text of 100,000 `a` and one pattern of the same kind, the chain at letter i has i nodes. That's 5 · 10^9 steps, the same as in Approach 2. With the counters, each link is used once at the end. The counter carries all visits together."

**Nuance:** you can shorten the chains by linking directly to the next complete pattern. Then a chain has at most as many nodes as there are different pattern lengths, at most 999 here. That is still up to about 10^8 steps.

#### Why must the last pass go from deep to shallow?

**What they are testing:** whether you can justify an order.

**How to reason:** when is a counter complete?

**What I say:** "A node must have received everything before it gives its counter away. It receives only from nodes whose link points to it, and those are deeper. The queue holds the nodes by increasing depth, so I read it backwards."

**Nuance:** a recursive walk over the tree of links would also work, but this tree can be 500,000 levels deep, so the Java stack would probably overflow. The queue exists already.

### About alternatives

#### The number of nodes is up to 500,001. Is a table with 26 entries per node not too much?

**What they are testing:** whether you compute memory.

**How to reason:** nodes times letters times 4 bytes.

**What I say:** "It is 500,001 · 26 · 4 bytes, about 52 MB. The limit is 512 MB. For a large alphabet, such as Unicode, I'd store only real children in a map, and follow the links while reading."

**Nuance:** following links while reading is still linear in the text: each letter makes the depth larger by at most 1, and each link makes it smaller by at least 1.

#### Could you count with hashing, one pass per pattern length?

**What they are testing:** whether you can judge a simpler tool.

**How to reason:** how many different lengths can there be?

**What I say:** "Yes. The lengths are different numbers with a sum of at most 500,000, so there are at most 999 of them. For each length, I move a window over the text and look up its hash in a map with counters. That's up to 10^8 lookups. It's a good solution if there are few lengths, but too close to one second in the worst case."

**Nuance:** [[cses-finding-patterns|Finding Patterns]] has this program for YES and NO. There, the loop could stop early when all patterns were found. For counting, it can't.

## 10. Follow-up questions the interviewer might ask

**"Return the total number of matches of all patterns."**
Give each node a weight: the number of patterns that end on its chain. Compute it from shallow to deep, weight of the link plus own patterns. While reading, add the weight of the current node. O(26 · L + n) time, and the sum needs `long`: it can reach 5 · 10^10.

**"The text is a stream that never ends. Report when a pattern ends."**
Aho-Corasick needs only the current node, not the old text. Link each node to the next complete pattern on its chain, and report along these links. O(1) per letter plus O(1) per reported match, O(26 · L) space.

**"Print the first position of each pattern instead of the count."**
Keep the same automaton. Store the first visit per node, and take minimums along the links instead of sums. See [[cses-pattern-positions|Pattern Positions]]. O(26 · L + n) time.

**"Occurrences of the same pattern must not overlap."**
For one pattern, take each match greedily from the left. For many patterns, remember for each pattern where its last counted match ended. Then every match must be looked at, which can cost n steps for each different pattern length: O(26 · L + n · √L + k) with links to the next complete pattern.

**"How many texts of length n contain none of the patterns?"**
Count walks of length n in the automaton that avoid all nodes whose chain contains a pattern. That's a table over length and node, O(26 · n · L) time and O(L) space. [[cses-required-substring|Required Substring]] does this for a single pattern.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Counting only the node that is reached.** `ana` also contains `na` and `a`. Without the backward pass, Example 2 prints 2, 0, 1, 1, 2 (verified).
- **Jumping behind a match.** Then `ana` in `banana` is counted once instead of twice (verified). Example 1 is still right.
- **Believing that a link leads to a complete pattern.** It leads to a word of the trie, which may be only the beginning of a pattern, such as `an`.
- **Thinking of the number of matches as harmless.** It can be 5 · 10^10. A solution that handles matches one by one is too slow.

### Implementation mistakes

> [!MISTAKE] Passing the counters from shallow to deep
> A node then gives its counter away before it is complete. Example 2 prints 2, 2, 1, 1, 2 instead of 2, 2, 1, 3, 2 (verified). Example 1 is still right, so test with a chain of three words.

- **Forgetting that the root is special.** Without the case `v == 0`, the children of the root link to themselves and count twice. Example 1 prints 2, 0, 2, and Example 2 prints 2, 0, 0, 4, 2 (verified).
- **Leaving missing children at 0.** Then the walk falls back to the root and forgets too much. In Example 2, `nan` gets 0 instead of 1 (verified). `aaaa` doesn't show it.
- **Storing one pattern number per node.** With the second `ana`, the first one is lost: the first line prints 0 (verified). Store the node for each line.
- **Computing the links while inserting.** A link can lead to a node that is created by a later pattern. First insert everything, then compute the links by depth.
- **Using `int` for the sum of all answers.** Each single answer is at most n. The total is not.

## 12. Pattern recognition

**The pattern:** many words, one pass over a text. A trie shares the beginnings, links share the endings. Results are collected at the longest match and passed on to all shorter ones.

**Signals in the problem statement:**

- A list of words with a limit on the total length.
- The words may overlap and contain each other.
- Counting, not listing: there can be too many matches to touch.
- All words are known before the text is read.

**Related problems in this list:**

- [[cses-finding-patterns|Finding Patterns]]: the same input with YES and NO, solved with the suffix array.
- [[cses-pattern-positions|Pattern Positions]]: minimums along the links instead of sums.
- [[cses-string-matching|String Matching]]: one pattern. Its prefix function is the link for a single word.
- [[cses-word-combinations|Word Combinations]]: a trie and walks from every place.
- [[cses-required-substring|Required Substring]]: the automaton of one pattern in a counting table.

**Takeaway:** if one event counts for a whole chain, note it once at the top of the chain and add it up at the end.

## 13. 60-second revision card

**Key insight:** all patterns that end at a letter are endings of the longest known word that ends there. So one node per letter is enough, and the links know the rest.

**Invariant:** after each letter, the current node is the longest word of the trie that is an ending of the text read so far.

**Complexity:** O(26 · L + n) time, O(26 · L) space, independent of the number of matches.

**Code skeleton:**

```java title="Counting Patterns with Aho-Corasick"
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

        int[] count = new int[nodes];
        int v = 0;
        for (int p = 0; p < text.length(); p++) {
            v = next[26 * v + text.charAt(p) - 'a'];
            count[v]++;
        }
        for (int i = size - 1; i > 0; i--) {
            count[link[queue[i]]] += count[queue[i]];
        }
        StringBuilder out = new StringBuilder();
        for (int node : nodeOf) out.append(count[node]).append('\n');
        System.out.print(out);
    }
}
```

**Main traps:**

- Insert all patterns before you compute links.
- The root's children link to the root.
- Fill in the missing children.
- Add the counters from deep to shallow.
- One node per input line, because patterns repeat.

**What to say in one breath:** "All patterns go into a trie. Each node links to its longest proper ending in the trie, computed by depth, and missing children are filled through the links. Reading the text takes one step per letter, and I count the visits. A visit also counts for every node on the chain of links, so at the end I add the counters along the links, deepest first. The answer is the counter at the pattern's node."
