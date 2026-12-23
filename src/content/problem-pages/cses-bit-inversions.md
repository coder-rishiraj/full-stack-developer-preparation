---
problemId: cses-bit-inversions
title: Bit Inversions
source: cses
sourceUrl: https://cses.fi/problemset/task/1188
difficulty: hard
patterns: [additional, segment-tree, ordered-set, range-queries, divide-and-conquer]
relatedLessons: [a12-segment-trees, a2-kadane, a13-powers-of-two, a2-intervals, a1-time-complexity]
companies: []
timeToSolve: 45
---

## 1. Problem restatement

You get a string of n bits, each 0 or 1. Then come m changes. A change names a position, and the bit at this position is inverted: 0 becomes 1, and 1 becomes 0. After each change, print the length of the longest group of neighbouring bits that are all equal. It may consist of zeros or of ones. The changes stay, so each one works on the string that the one before left behind.

**Example 1** (the CSES example)

```text
Input            String after the change    Output
001011
3
3 2 5
                 position 3:   000011      4      0000
                 position 2:   010011      2      00 or 11
                 position 5:   010001      3      000
```

**Example 2** (an extra example)

- Input: `00110111`, then `4`, then `5 4 5 1`
- Output: `6 4 3 3`
- Why: the string becomes `00111111` with six ones, then `00101111` with four ones, then `00100111` with three ones. The last change gives `10100111`, and the three ones at the end stay the longest group.

**What the problem statement guarantees**

- 1 ≤ n ≤ 2 · 10^5.
- 1 ≤ m ≤ 2 · 10^5.
- 1 ≤ x_i ≤ n for each change x_i.
- Time limit: 1 second (memory limit 512 MB).

## 2. Practice first: try it before reading on

If you have not solved this yet, stop here and try. There are at least two good solutions, and they look at the string in very different ways.

**How to practise**

1. Set a timer for 45 minutes and talk out loud.
2. Write the direct solution. Count its steps for n = m = 200,000.
3. Invert one bit in the middle of a long group. How many groups are there before and after? Do the same for a single 1 between zeros.
4. Think of the string as two halves. What must you know about each half to find the longest group of the whole string?
5. Test with both examples, with n = 1, and with changes at the first and the last position.

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> One change affects only the group that contains the position and its two neighbours. All other groups stay as they are. The difficulty is to find these groups quickly, and to know the largest length after one of them has disappeared.

> [!HINT] Hint 2: the kind of tool you need
> One way: keep the places where a new group begins in a sorted set, and count the lengths in a sorted map. Another way: a segment tree. Each node describes a block by three lengths: the group at its left end, the group at its right end, and the longest group inside.

> [!HINT] Hint 3: almost the whole plan
> In the segment tree, a leaf has the three lengths 1, 1, 1. For a parent, look at the two bits in the middle: the last bit of the left child and the first bit of the right child. If they differ, the parent takes its left end from the left child, its right end from the right child, and the larger one of the two longest groups. If they are equal, the two groups at the middle form one group. It is a candidate for the longest one. And if one child is a single group, the end group of the parent reaches over the middle. After a change, compute the nodes above the leaf again.

**Check yourself before revealing the walkthrough**

- [ ] Example 1 gives 4 2 3
- [ ] Example 2 gives 6 4 3 3
- [ ] A string of one bit always gives 1
- [ ] `11111` with the changes 1, 5, 3, 3 gives 4 3 1 3
- [ ] I can say what happens to the groups when the first bit is inverted

## 3. Interview script: understand the problem (≈4 min)

**Me:** I report the longest group of equal bits after every change. Zeros and ones both count?

**Interviewer:** Yes. In the example, the first answer is a group of zeros.

**Me:** Such a group is called a **run**. The changes stay. So the second change works on the changed string?

**Interviewer:** Right.

**Me:** Let me see what one change can do to the runs.

```text
inside a run         0 0 0 0 0    ->   0 0 1 0 0      one run becomes three
at the end of a run  0 0 0 1 1    ->   0 0 1 1 1      a border moves by one
a run of length 1    0 0 1 0 0    ->   0 0 0 0 0      three runs become one
```

**Interviewer:** So only few runs change.

**Me:** Yes, at most three disappear and at most three appear. But two things are not easy. A long run may be split, and I have to find where it begins and ends without walking over it. And if the longest run disappears, I need the second longest one. So a single variable for the maximum isn't enough.

**Interviewer:** How is the input given?

**Me:** The bit string is one word without spaces, up to 200,000 characters. I must read it as text. As a number it would lose its leading zeros, and it would be far too large.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| n, m ≤ 2 · 10^5 | n · m = 4 · 10^10 is too much. A change may cost a few hundred simple steps at the most. |
| 1 ≤ x_i ≤ n | Each change names a real position. The first and the last one have only one neighbour. |
| Time limit 1 s | The input is small, about 1.6 million characters at the most. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| Runs of zeros and runs of ones both count | I compare neighbouring bits with each other, not with 1. |
| Changes stay | I keep one structure and repair it. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| The answers may stand on one line, separated by spaces | The example prints them this way. |
| The same position may be changed several times | Nothing forbids it. The second change restores the bit. |
| No answer is wanted for the starting string | The statement says "after each change". |

### Edge cases I will keep in mind

- One bit: the answer is always 1.
- Changes at the first and at the last position.
- A string with only one run, which is split and joined again.
- Alternating bits: every run has the length 1.
- A length n that is not a power of two (important for the tree).

## 4. Think out loud: from first idea to best solution

> "Scanning the string after each change is right but slow. One change touches at most two borders between runs. So I can store the borders in a sorted set, and count how often each length occurs. That's fast enough. The other way is to cut the string into halves again and again, and to store for each block what its neighbour needs to know. Both cost O(log n) per change."

### Approach 1: Scan the string after each change (too slow)

#### What I say out loud

> "I invert the bit and walk over the string once. I count the length of the current run. If a bit is equal to the one before it, the run grows, otherwise a new run begins with the length 1. I keep the largest length."

#### Intuition

This is the definition of the question as a loop. The variable `run` describes the run that ends at the current place, much like `end` in [[a2-kadane|Kadane's algorithm]].

#### Algorithm

1. Read the string as a character array.
2. For each change: invert the bit.
3. Walk over the string. Set `run` to `run + 1` if the bit is equal to the one before it, otherwise to 1. Keep the maximum in `best`.
4. Append `best` to the output.

#### Why it is correct

After place i, `run` is the length of the longest group of equal bits that ends at i. Every run has a last place, and there `run` is its full length. So `best` is the largest length.

#### Dry run

Example 1.

| Change | String | `run` at the six places | `best` |
|---|---|---|---|
| 3 | `000011` | 1, 2, 3, 4, 1, 2 | 4 |
| 2 | `010011` | 1, 1, 1, 2, 1, 2 | 2 |
| 5 | `010001` | 1, 1, 1, 2, 3, 1 | 3 |

It prints `4 2 3`.

#### Java code

```java title="Approach 1: scan the string after each change (only for small inputs)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        BufferedReader reader = new BufferedReader(new InputStreamReader(System.in));
        char[] bit = reader.readLine().trim().toCharArray();    // a text, not a number
        StreamTokenizer in = new StreamTokenizer(reader);   // the numbers after it
        int n = bit.length, m = read(in);

        StringBuilder out = new StringBuilder();
        for (int k = 0; k < m; k++) {
            int i = read(in) - 1;                           // places from 0
            bit[i] = bit[i] == '0' ? '1' : '0';
            out.append(scan(bit, n)).append(' ');
        }
        System.out.println(out);
    }

    /** The length of the longest run of equal bits. */
    static int scan(char[] bit, int n) {
        int run = 0, best = 0;                              // run = length of the run that ends at i
        for (int i = 0; i < n; i++) {
            run = i > 0 && bit[i] == bit[i - 1] ? run + 1 : 1;
            best = Math.max(best, run);
        }
        return best;
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

The first line is read as text. After that, a `StreamTokenizer` on the same reader delivers the numbers one by one. All answers go into one `StringBuilder`, because many small prints are slow.

#### Time complexity

**O(n · m).** Each change reads all n bits. For n = m = 200,000 that is 4 · 10^10 steps. At a rough 10^8 simple steps per second, this takes several minutes.

#### Space complexity

**O(1)** besides the string. The output needs O(m), here and in all other approaches.

#### The bridge to the next approach

> "Between two changes nearly all runs are the same. So I should store the runs and not find them again. A run is fixed by where it begins and where the next one begins. So the borders are enough. When I invert a bit, only the comparison with its left neighbour and the comparison with its right neighbour change. That's two borders."

### Approach 2: A sorted set of borders and a count of the lengths

#### What I say out loud

> "I keep the places where a run begins in a `TreeSet`. Inverting bit i switches the border in front of it and the border behind it: if there was one, it's gone, and if there was none, it appears. For each switched border, two runs become one, or one becomes two. I count the lengths in a `TreeMap`. Its largest key is the answer."

#### Intuition

There is a **border** between two neighbours if their bits differ. If I invert one of the two bits, "equal" becomes "different" and the other way round. So a border is switched, whatever the bits are.

```text
places (from 0)   0   1   2   3   4   5
before            0   0 | 1 | 0 | 1   1        borders at 2, 3, 4
invert place 2          ^   ^                  switch 2 and 3
after             0   0   0   0 | 1   1        border at 4
```

Notice that the bits are not needed any more after the first scan. The borders contain everything that matters for the lengths.

A `TreeSet` keeps its elements sorted and finds the next smaller and the next larger element in O(log n) steps. That gives me both ends of a run without walking over it.

For the lengths a set is not enough. If two runs have the length 2 and one of them disappears, the other one is still there. So I store for each length how many runs have it.

```mermaid title="Switching the border at place p, between the neighbours from and to"
flowchart TD
    A{"Is p in the set?"} -->|"yes"| B["remove p"]
    A -->|"no"| C["add p"]
    B --> D["lengths p - from and to - p: one less each"]
    D --> E["length to - from: one more"]
    C --> F["length to - from: one less"]
    F --> G["lengths p - from and to - p: one more each"]
```

#### Algorithm

1. Put 0 and n into the set `starts`. They are the two ends of the string and always stay. Count one run of length n.
2. For each place p from 1 to n − 1 with different bits at p − 1 and p: `toggle(p)`.
3. `toggle(p)`: do nothing for p = 0 and p = n. Otherwise let `from` and `to` be the nearest elements below and above p. If p is in the set, remove it and join the two runs in the counts. If not, add it and split the run.
4. For a change at place i (from 0): `toggle(i)`, `toggle(i + 1)`, and print the largest key of `lengths`.

#### Why it is correct

**Invariant:** `starts` contains 0, n, and exactly the places p with different bits at p − 1 and p. `lengths` counts the distances between neighbouring elements, and these are the lengths of all runs.

Inverting bit i changes only the comparisons (i − 1, i) and (i, i + 1). Each result turns into its opposite. So the borders i and i + 1 are switched, if they exist. No other border changes.

One switch replaces two distances by their sum, or the other way round. The method does the same in `lengths`. A count that reaches 0 is removed, so the largest key belongs to a real run.

#### Dry run

Example 1. The start is `001011` with `starts` = {0, 2, 3, 4, 6}. The lengths are 1 (twice) and 2 (twice).

| Change | Switch | What happens | `starts` after | `lengths` after |
|---|---|---|---|---|
| position 3, i = 2 | 2 | there: remove, 2 + 1 = 3 | 0, 3, 4, 6 | 1×1, 1×2, 1×3 |
| | 3 | there: remove, 3 + 1 = 4 | 0, 4, 6 | 1×2, 1×4 |
| | | prints 4 | | |
| position 2, i = 1 | 1 | not there: add, 4 = 1 + 3 | 0, 1, 4, 6 | 1×1, 1×2, 1×3 |
| | 2 | not there: add, 3 = 1 + 2 | 0, 1, 2, 4, 6 | 2×1, 2×2 |
| | | prints 2 | | |
| position 5, i = 4 | 4 | there: remove, 2 + 2 = 4 | 0, 1, 2, 6 | 2×1, 1×4 |
| | 5 | not there: add, 4 = 3 + 1 | 0, 1, 2, 5, 6 | 3×1, 1×3 |
| | | prints 3 | | |

Here `2×1` means "two runs of length 1". In the last change one border goes and one comes: the border has moved by one place.

#### Java code

```java title="Approach 2: a sorted set of borders and a count of the lengths"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;
import java.util.TreeMap;
import java.util.TreeSet;

public class Main {
    public static void main(String[] args) throws IOException {
        BufferedReader reader = new BufferedReader(new InputStreamReader(System.in));
        char[] bit = reader.readLine().trim().toCharArray();    // a text, not a number
        StreamTokenizer in = new StreamTokenizer(reader);   // the numbers after it
        int n = bit.length, m = read(in);
        TreeSet<Integer> starts = new TreeSet<>();          // the places 0..n-1 where a run begins, and n
        TreeMap<Integer, Integer> lengths = new TreeMap<>();    // length of a run -> number of such runs
        starts.add(0);
        starts.add(n);
        lengths.put(n, 1);                                  // one run, as long as no border is set
        for (int i = 1; i < n; i++) if (bit[i] != bit[i - 1]) toggle(starts, lengths, i, n);

        StringBuilder out = new StringBuilder();
        for (int k = 0; k < m; k++) {
            int i = read(in) - 1;                           // places from 0
            toggle(starts, lengths, i, n);                  // the border in front of bit i
            toggle(starts, lengths, i + 1, n);              // the border behind bit i
            out.append(lengths.lastKey()).append(' ');
        }
        System.out.println(out);
    }

    /** Sets the border in front of place p, or removes it if it is there. */
    static void toggle(TreeSet<Integer> starts, TreeMap<Integer, Integer> lengths, int p, int n) {
        if (p == 0 || p == n) return;                       // the two ends of the string always stay
        int from = starts.lower(p), to = starts.higher(p);
        if (starts.remove(p)) {                             // two runs become one
            count(lengths, p - from, -1);
            count(lengths, to - p, -1);
            count(lengths, to - from, 1);
        } else {                                            // one run becomes two
            starts.add(p);
            count(lengths, to - from, -1);
            count(lengths, p - from, 1);
            count(lengths, to - p, 1);
        }
    }

    static void count(TreeMap<Integer, Integer> lengths, int length, int change) {
        int now = lengths.getOrDefault(length, 0) + change;
        if (now == 0) lengths.remove(length);               // so that lastKey() is a real run
        else lengths.put(length, now);
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

#### Time complexity

**O((n + m) log n).** A change switches at most two borders. Each switch needs two searches, one change of the set, and three updates of the counts. All of them are O(log n), since `TreeSet` and `TreeMap` are balanced search trees.

`lengths` stays small. Different lengths have a sum of at most n, and 1 + 2 + … + 632 is already larger than 200,000. So there are at most 631 different lengths.

On my laptop the program took 0.5 to 0.7 seconds with n = m = 200,000, for alternating and for random bits (four runs each with JDK 17, including the start of the JVM). That is inside the limit, but not by much.

#### Space complexity

**O(n)**: with alternating bits, the set has n + 1 elements. Each one is an object with several references, so it needs much more memory than an `int` in an array.

#### The bridge to the next approach

> "This is a correct and fast enough solution. What costs time is the work with objects: each step follows references through memory. Can I get the same with plain arrays? Let me think about it from another side. The longest run of the whole string is in the left half, in the right half, or it goes over the middle. If I store for each block what a neighbour needs to know, I can use a segment tree."

### Approach 3: Segment tree of runs (recommended)

#### What I say out loud

> "I build a binary tree over the string. Each node stores three lengths for its block: the run at the left end, the run at the right end, and the longest run. When I join two blocks, I compare the two bits in the middle. If they are equal, a run goes over the middle. After a change I join the nodes above the bit again. The root has the answer."

#### Intuition

A **segment tree** stores a summary for blocks of 1, 2, 4, 8, … neighbours. Node v has the children 2v and 2v + 1 and the parent v / 2. [[cses-dynamic-range-minimum-queries|Dynamic Range Minimum Queries]] and the lesson [[a12-segment-trees|Segment trees]] build it from the beginning. [[cses-subarray-sum-queries|Subarray Sum Queries]] has the same three cases "left, right, over the middle" for sums. Here the join also depends on two bits.

```text
the two bits in the middle differ
     left  0 0 1 1 | 0 1 1 1  right          pre 2, suf 3, best 3
                 ^   ^                       nothing goes over the middle

they are equal
     left  0 0 1 1 | 1 1 0 1  right          suf 2 + pre 2 = 4
               [-------]                     a candidate for best

they are equal, and the right block is one single run
     left  0 0 1 1 | 1 1 1 1  right          suf of the parent = 4 + 2 = 6
               [-----------]
```

The third picture is easy to forget. Normally the run at the right end of the parent is the run at the right end of the right child. But if this run fills the whole right child, and the middle bits are equal, it goes on into the left child. It is the same on the other side for `pre`.

```mermaid title="Example 2 after the first change, 00111111: pre / suf / best"
flowchart TD
    N1["1: 00111111, 2 / 6 / 6"] --> N2["2: 0011, 2 / 2 / 2"]
    N1 --> N3["3: 1111, 4 / 4 / 4"]
    N2 --> N4["4: 00, 2 / 2 / 2"]
    N2 --> N5["5: 11, 2 / 2 / 2"]
    N3 --> N6["6: 11, 2 / 2 / 2"]
    N3 --> N7["7: 11, 2 / 2 / 2"]
```

Look at the root. Both children have only runs of length 2 and 4. The run of length 6 appears because the middle bits are both 1. The leaves have the numbers 8 to 15 and are not drawn.

**Where is the middle?** If a node covers 2 · half places, its blocks begin at the multiples of 2 · half. For a place i, the block begins at `i / (2 * half) * 2 * half`, because the division rounds down. The right child begins `half` places later. That is `middle`. For i = 4 and half = 2, this is 4 / 4 · 4 + 2 = 6.

#### Algorithm

1. Take the smallest power of two that is at least n as the number of leaves. The leaf of each bit gets the lengths 1, 1, 1. Unused leaves get 0, 0, 0.
2. Join all inner nodes, level by level from the bottom up.
3. **Join:** take `pre` from the left child, `suf` from the right child, and the larger `best`. If the right child begins inside the string and the bits at `middle - 1` and `middle` are equal:
   - `suf[l] + pre[r]` is a candidate for `best`;
   - if `pre[l]` is the whole left child, `pre` becomes `half + pre[r]`;
   - if `suf[r]` is the whole right child, `suf` becomes `half + suf[l]`.
4. For a change: invert the bit, and join all nodes above its leaf. Then print `best[1]`.

#### Why it is correct

**Invariant:** each node holds the length of the run at the left end of its block, at the right end of its block, and the longest run inside, for the current string. A run is cut off at the borders of the block.

- **best:** a run inside the block lies in the left child, in the right child, or goes over the middle. The last case is only possible if the two bits in the middle are equal. Then the run is made of the run at the right end of the left child and the run at the left end of the right child. Its length is `suf[l] + pre[r]`.
- **pre:** the run at the left end stops inside the left child, or fills it completely. Only in the second case can it go on, and only if the middle bits are equal. Then it goes on for `pre[r]` places.
- **suf:** the mirror image.

**A leaf** is one bit. It is a run of length 1, whether it is 0 or 1. So the leaf does not change when the bit is inverted. Only the comparisons change, and each comparison is made at exactly one node: the comparison of the places p − 1 and p belongs to the node whose middle is p.

**Is it enough to repair the nodes above the leaf?** Bit i takes part in two comparisons, (i − 1, i) and (i, i + 1). The node that makes such a comparison contains both places. So it contains i and lies above the leaf of i.

**Unused leaves** have the length 0. They lie behind the string. If `middle` is outside the string, the right child is completely unused, and no comparison is made. The `suf` of a block that reaches beyond the string is 0. That is harmless, because no real bit follows on its right.

**The 30-second version to say to the interviewer:**

> "Each node knows the run at its left end, the run at its right end, and its longest run. For a parent I look at the two bits in the middle. If they differ, nothing goes over. If they are equal, the right-end run of the left child and the left-end run of the right child are one run. If a child consists of one run only, the end run of the parent gets longer too. A change affects two comparisons, and both are made above the changed leaf. So I repair at most 18 nodes, and the root has the answer."

#### Dry run

**Example 2.** The three numbers are pre / suf / best. "Equal" and "different" are the bits in the middle.

| Change | String | Node above the leaf | Next node | Root | Output |
|---|---|---|---|---|---|
| start | `00110111` | | | 2/3/3 | |
| 5 | `00111111` | 6: 1,1 equal → 2/2/2 | 3: equal → 4/4/4 | equal: 2/6/6 | 6 |
| 4 | `00101111` | 5: 1,0 different → 1/1/1 | 2: 0,1 different → 2/1/2 | 0,1 different: 2/4/4 | 4 |
| 5 | `00100111` | 6: 0,1 different → 1/1/1 | 3: equal → 1/3/3 | 0,0 equal: 2/3/3 | 3 |
| 1 | `10100111` | 4: 1,0 different → 1/1/1 | 2: 0,1 different → 1/1/1 | 0,0 equal: 1/3/3 | 3 |

After the third change, the root has equal bits in the middle: `0010 | 0111`. The run over the middle has the length 1 + 1 = 2. That is less than the 3 of the right child.

**Example 1**, where n = 6 and two leaves are unused. The nodes 3 and 1 end behind the string.

| Change | String | Node above the leaf | Next node | Root | Output |
|---|---|---|---|---|---|
| 3 | `000011` | 5: 2/2/2 | 2: 4/4/4 | 4/0/4 | 4 |
| 2 | `010011` | 4: 1/1/1 | 2: 1/2/2 | 1/0/2 | 2 |
| 5 | `010001` | 6: 1/1/1 | 3: 1/0/1 | 1/0/3 | 3 |

The `suf` of the root is 0 here, because the last leaf is unused. In the last row, the run of length 3 is 2 from node 2 plus 1 from node 3.

#### Java code

```java title="Approach 3: segment tree of runs (recommended)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        BufferedReader reader = new BufferedReader(new InputStreamReader(System.in));
        char[] bit = reader.readLine().trim().toCharArray();    // a text, not a number
        StreamTokenizer in = new StreamTokenizer(reader);   // the numbers after it
        int n = bit.length, m = read(in);
        int leaves = 1;
        while (leaves < n) leaves *= 2;
        int[] pre = new int[2 * leaves];                    // length of the run at the left end of the block
        int[] suf = new int[2 * leaves];                    // length of the run at the right end
        int[] best = new int[2 * leaves];                   // length of the longest run in the block
        for (int v = leaves; v < leaves + n; v++) pre[v] = suf[v] = best[v] = 1;
        for (int half = 1; half < leaves; half *= 2) {      // level by level, from the leaves up
            int first = leaves / (2 * half);                // the first node whose children have the length half
            for (int v = first; v < 2 * first; v++) join(bit, pre, suf, best, v, half, (v - first) * 2 * half + half);
        }

        StringBuilder out = new StringBuilder();
        for (int k = 0; k < m; k++) {
            int i = read(in) - 1;                           // places from 0
            bit[i] = bit[i] == '0' ? '1' : '0';             // a leaf is a run of length 1, before and after
            int v = (leaves + i) / 2;
            for (int half = 1; v >= 1; half *= 2, v /= 2) {
                join(bit, pre, suf, best, v, half, i / (2 * half) * 2 * half + half);
            }
            out.append(best[1]).append(' ');                // the root is the whole string
        }
        System.out.println(out);
    }

    /** Joins the children of v. Each has the length half, and the right one begins at place middle. */
    static void join(char[] bit, int[] pre, int[] suf, int[] best, int v, int half, int middle) {
        int l = 2 * v, r = 2 * v + 1;
        pre[v] = pre[l];
        suf[v] = suf[r];
        best[v] = Math.max(best[l], best[r]);
        if (middle < bit.length && bit[middle - 1] == bit[middle]) {    // a run goes over the middle
            best[v] = Math.max(best[v], suf[l] + pre[r]);
            if (pre[l] == half) pre[v] = half + pre[r];     // the left block is one single run
            if (suf[r] == half) suf[v] = half + suf[l];     // the right block is one single run
        }
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

#### Time complexity

**O(n + m log n).** For n = 200,000 there are 262,144 leaves. The build joins 262,143 pairs. A change joins 18 pairs, so all changes together need 3.6 · 10^6 joins of a few steps each. That is far below the rough 10^8 per second. On my laptop the program took 0.15 to 0.19 seconds for the inputs that took 0.5 to 0.7 in Approach 2.

#### Space complexity

**O(n)**: three `int` arrays with 524,288 places each, about 6.3 MB together.

## 5. Comparison table

n = length of the string, m = number of changes. No approach depends on chance.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Scan the string after each change | O(n · m) | O(n · m) | O(1) |
| 2. Sorted set of borders, count of lengths | O((n + m) log n) | O((n + m) log n) | O(n) |
| 3. Segment tree of runs | O(n + m log n) | O(n + m log n) | O(n) |

The string and the output are not counted here.

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Scan the string after each change | A few lines, hard to get wrong | 4 · 10^10 steps for the largest input | If there are few changes, and as a reference for tests |
| 2. Sorted set of borders, count of lengths | Uses classes of the library; the switch is a nice idea; knows all runs | Many objects; about four times slower in my runs | If you see it first; if you also need the run around a place |
| 3. Segment tree of runs | Three `int` arrays; can answer ranges too | The rule for the end runs is easy to forget | The answer in an interview |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 3. It is the fastest one here, and the join is a pattern that helps in many other tasks.

Approach 2 is a full answer too. If you see the switching borders first, write it. It has less index arithmetic, and it stays inside the time limit. Say in one sentence that the tree would avoid the objects.

**Is it optimal?** In the worst case a correct program has to read essentially the whole string and all changes, so O(n + m) is a lower bound. Both solutions add a logarithm per change. For these limits there is nothing to gain below that.

**When another one is better in practice:** Approach 2, if the string is very long and has only a few runs. The set then stays small, while the tree always has at least 2n nodes.

**Where to stop:** after one of the two fast solutions. Mention the other one.

## 7. Interview script: code it and test it

### What I say while coding

> "I read the first line as text. `001011` read as a number would become 1011."

> "Three arrays: `pre`, `suf` and `best`. They are lengths, so `int` is enough."

> "`join` first takes over the simple values: `pre` from the left child, `suf` from the right one, the larger `best`."

> "Then the condition: the bits at `middle - 1` and `middle` are equal. Before that I check `middle < bit.length`, because the right child may be completely behind the string."

> "Inside the condition: the candidate for `best`, and the two cases in which a child is one single run."

> "For a change, I invert the bit and go up. `half` doubles on each level, and `middle` follows from i and `half`."

> "The leaf itself needs no change. It is a run of length 1 before and after."

### Testing out loud

**A normal case, Example 1:** after the change at position 3, node 5 is 2/2/2. Node 2 has equal bits in the middle, and both children are single runs: 4/4/4. At the root the middle bits are 0 and 1, so nothing goes over. It prints 4, and then 2 and 3 as in the dry run. Correct.

**One bit, `0` with `1 1`:** there is one leaf, and it is the root. The loop does not run, because v = 1 / 2 = 0. It prints `1 1`. Correct.

**The first and the last position, `11111` with `1 5 3 3`:** the strings are `01111`, `01110`, `01010`, `01110`. For the first one, node 2 is 1/3/3, and the root adds the last 1: 3 + 1 = 4. It prints `4 3 1 3`. Correct.

**One run that is split and joined again, `00000` with `3 3`:** `00100` gives node 2 = 2/1/2 and the root 2/0/2. The second change gives node 2 = 4/4/4 and the root 5/0/5. It prints `2 5`. Correct.

**Alternating bits, `0101` with `2 3`:** at the start all nodes are 1/1/1. `0001` gives node 2 = 2/2/2 and the root 3/1/3. `0011` gives two nodes with 2/2/2 and different bits in the middle. It prints `3 2`. Correct.

**A length that is not a power of two, `1111011` with `5 5`:** there are 8 leaves, and the last one is unused. After the first change, node 3 is 3/0/3: its `pre` crosses its middle, its `suf` is 0. The root has equal middle bits and the left child is one run: 4 + 3 = 7. After the second change it is 4 again. It prints `7 4`. Correct.

**Official tests:** the site stores five CSES tests for this problem, all with n = m = 10. All programs on this page pass them. As that is little, I also ran every string up to length 9 with two changes at every place, and compared the results with a plain loop. Approaches 2 and 3 also ran with n = m = 200,000 against a separate reference program.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 4 min | Both kinds of runs, changes stay, text input |
| Scan | 3 min | The direct solution and its cost |
| What a change does | 6 min | Two borders, at most three runs; set and count |
| Tree and join | 9 min | Three numbers, two bits in the middle, single runs |
| Code | 11 min | `join`, build, change |
| Test | 5 min | Example, first and last position, n = 1 |
| Challenges and follow-ups | 5 min | Counts of lengths, unused leaves, ranges |
| Reserve | 2 min | |

**Where the time should go:** into the join. Draw the case in which one child is a single run before you write any code.

**If you get stuck:**

1. If the index of the middle doesn't work out, store the first bit, the last bit and the length in each node. Then `join` needs no position at all. It costs more memory, but it is easier to get right.
2. If the tree feels too long, change to the borders. "Inverting a bit switches two borders" leads to the code in small steps.
3. If both fail, cut the string into blocks of about √n bits with the same three numbers. After a change, scan one block again and walk over all blocks. That is about 900 steps per change.

## 9. Interviewer challenges

### About the set of borders

#### Why do you need a count for each length? Isn't a set of lengths enough?

**What they are testing:** whether you think of equal elements.

**How to reason:** take a string with two runs of the same length and destroy one of them.

**What I say:** "In `0011` both runs have the length 2. If I invert the first bit, I get `1011`. One run of length 2 is split, but `11` at the end is still there, so the answer is 2. A set would contain the 2 only once. When I remove it, it's gone, and the answer would be 1. I tried this, and it prints 1. With a count, 2 falls from two runs to one run and stays in the map."

**Nuance:** a structure in which elements may occur several times is called a multiset. Java's library has no class for it, so a map from value to count is the usual replacement.

#### What happens at the first and the last bit?

**What they are testing:** boundary cases of the switch.

**How to reason:** which comparisons does bit 0 take part in?

**What I say:** "Only one, with bit 1. The place 0 is in the set as a fixed end, not as a border that can be switched. The same holds for n. So `toggle` returns at once for these two places. Without this check, the program would look for an element below 0. There is none, and it stops with a `NullPointerException`. I tried it with `11111`."

**Nuance:** in the tree this case needs no special code. The first bit is in no comparison with a left neighbour, because no node has the middle 0.

### About the tree

#### Why don't you store the bits of the ends in the nodes?

**What they are testing:** whether you know which information is needed and where it already is.

**How to reason:** which bits does the join look at?

**What I say:** "It looks at the last bit of the left child and the first bit of the right child. Their positions are known: `middle - 1` and `middle`. The bits are in the character array, which I update first. So I can look them up there. Storing them in the nodes would mean two more arrays that have to be repaired as well."

**Nuance:** it is a matter of taste. If the tree is written with recursion, the borders of each node are known anyway. If ranges are asked, nodes that carry everything themselves are easier to combine.

#### Is it enough to know the longest run of each kind of bit?

**What they are testing:** whether you can judge other designs of a node.

**How to reason:** what does the join need, and what does the question need?

**What I say:** "The question doesn't ask which bit it is, so one `best` is enough. If I stored numbers for zeros and for ones separately, I'd have six lengths per node: prefix, suffix and best for each of the two bits. Then the join wouldn't have to compare bits, because it would treat both kinds in the same way. That's correct too, with twice the memory."

**Nuance:** with separate numbers the leaf changes when the bit is inverted, and the version can answer "longest run of ones". That is a common variation.

## 10. Follow-up questions the interviewer might ask

**"Ask for the longest run in a range a to b."**
Collect the nodes of the range from left to right and join them in this order. The join must know the bits at the seam and the lengths of the parts. O(log n) per question, O(n) space. [[cses-subarray-sum-queries-ii|Subarray Sum Queries II]] shows how to go through the nodes from left to right.

**"A change inverts a whole range of bits."**
With the borders this is easy: only the borders at both ends of the range are switched, since inside the range all bits change together. So Approach 2 needs `toggle(a)` and `toggle(b + 1)` with places from 0. O(log n) per change. The tree would need pending marks, as in [[cses-range-updates-and-sums|Range Updates and Sums]].

**"Letters instead of bits, and a change sets a letter."**
The tree stays the same: it only compares neighbours for equality. The borders need more care. A border is not switched automatically, because a different letter can still differ from both neighbours. Compare before and after the change. O(log n) per change in both.

**"Only the longest run of ones counts."**
A leaf stores 1 for the bit 1 and 0 for the bit 0. The join needs no comparison: a 0 at the middle has the length 0. The leaf must now be set at each change. O(log n) per change, O(n) space.

**"You may invert up to k bits. How long can a run become?"**
That is a question about a fixed string, and a window that contains at most k bits of the other kind solves it in O(n) time and O(1) space. [[nc-longest-repeating-character-replacement|Longest Repeating Character Replacement]] does this with letters.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Only counting ones.** The longest run in Example 1 consists of zeros. Counting ones gives `2 2 1` instead of `4 2 3` (verified).
- **Switching only one border.** A bit has two neighbours. Without `toggle(i + 1)`, Example 1 gives `3 2 3` (verified).
- **Keeping only the maximum.** When the longest run is split, nobody knows the next longest one.
- **Finding the ends of a run by walking.** With one run of 200,000 bits, each change can cost 200,000 steps again.

### Implementation mistakes

> [!MISTAKE] Forgetting that an end run can go over the middle
> If `pre` is always taken from the left child, Example 1 gives `3 2 3` instead of `4 2 3` (verified). In `000011`, node 2 does not see that its run at the left end has four places. That error hides on inputs with short runs.

- **Extending `pre` without checking that the left child is one run.** Example 1 is still right, but Example 2 gives `6 4 5 5` instead of `6 4 3 3` (verified).
- **Not comparing the bits in the middle.** Then every answer is n: Example 1 gives `6 6 6` (verified).
- **No check of `middle < bit.length`.** Example 1 stops with an `ArrayIndexOutOfBoundsException`, while strings whose length is a power of two still work (verified).
- **Reading the string as a number.** `001011` becomes 1011 with four digits, and the program stops with an `ArrayIndexOutOfBoundsException` (verified).
- **Keeping counts of 0 in the map.** `lastKey()` then returns a length that no run has any more: `6 6 6` for Example 1 (verified).

## 12. Pattern recognition

**The pattern:** a small change, and a question about the whole. Either store the borders between the groups, or store block summaries that can be joined.

**Signals in the problem statement:**

- After each change of one element, an answer for the whole sequence is wanted.
- The answer is the longest group of neighbours with a property that can be checked between neighbours.
- A change affects only the groups next to it.
- n and m are around 10^5.

**Related problems in this list:**

- [[cses-subarray-sum-queries|Subarray Sum Queries]]: the same tree with sums; the best piece can go over the middle.
- [[cses-subarray-sum-queries-ii|Subarray Sum Queries II]]: the join for ranges, from left to right.
- [[cses-traffic-lights|Traffic Lights]]: a sorted set of borders and a count of lengths, where borders are only added.
- [[cses-prefix-sum-queries|Prefix Sum Queries]]: a join in which the order matters.
- [[cses-dynamic-range-minimum-queries|Dynamic Range Minimum Queries]]: the segment tree from the beginning.

**Takeaway:** a run is fixed by its borders, and one inverted bit switches only two of them.

## 13. 60-second revision card

**Key insight:** the longest run is on the left, on the right, or it goes over the middle. The last case needs two equal bits in the middle, and then it is `suf` of the left block plus `pre` of the right block.

**Invariant:** each node holds the run at its left end, the run at its right end, and the longest run of its block, for the current string.

**Complexity:** O(n) to build level by level, O(log n) per change, O(n) space.

**Code skeleton:**

```java title="Bit Inversions with a segment tree"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        BufferedReader reader = new BufferedReader(new InputStreamReader(System.in));
        char[] bit = reader.readLine().trim().toCharArray();    // a text, not a number
        StreamTokenizer in = new StreamTokenizer(reader);   // the numbers after it
        int n = bit.length, m = read(in), leaves = 1;
        while (leaves < n) leaves *= 2;
        int[] pre = new int[2 * leaves], suf = new int[2 * leaves], best = new int[2 * leaves];
        for (int i = 0; i < n; i++) {
            pre[leaves + i] = suf[leaves + i] = best[leaves + i] = 1;
            climb(bit, pre, suf, best, leaves, i);          // n log n, a little shorter than level by level
        }
        StringBuilder out = new StringBuilder();
        while (m-- > 0) {
            int i = read(in) - 1;
            bit[i] ^= 1;                                    // '0' and '1' differ in the last bit only
            climb(bit, pre, suf, best, leaves, i);
            out.append(best[1]).append(' ');
        }
        System.out.println(out);
    }

    static void climb(char[] bit, int[] pre, int[] suf, int[] best, int leaves, int i) {
        for (int half = 1, v = (leaves + i) / 2; v >= 1; half *= 2, v /= 2) {
            int l = 2 * v, r = l + 1, middle = i / (2 * half) * 2 * half + half;
            boolean same = middle < bit.length && bit[middle - 1] == bit[middle];
            pre[v] = same && pre[l] == half ? half + pre[r] : pre[l];
            suf[v] = same && suf[r] == half ? half + suf[l] : suf[r];
            best[v] = Math.max(Math.max(best[l], best[r]), same ? suf[l] + pre[r] : 0);
        }
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

**Main traps:**

- `pre` goes over the middle only if the left child is one single run, and `suf` only if the right child is.
- Check that the middle lies inside the string.
- Read the string as text.
- With borders: two switches per change, and a count for each length.

**What to say in one breath:** "A bit takes part in two comparisons with its neighbours. A segment tree makes each comparison at one node: if the two bits in the middle are equal, the end runs of both children form one run. Each node stores left-end run, right-end run and longest run. A change repairs 18 nodes. The other way is a sorted set of run borders, where an inverted bit switches two of them, plus a count of the lengths."
