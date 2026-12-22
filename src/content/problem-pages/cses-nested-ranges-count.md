---
problemId: cses-nested-ranges-count
title: Nested Ranges Count
source: cses
sourceUrl: https://cses.fi/problemset/task/2169
difficulty: hard
patterns: [sorting-searching, intervals, fenwick-tree, offline-counting]
relatedLessons: [a12-fenwick, a3-merge-sort, a2-intervals, a3-lower-upper-bounds, a3-comparator-sorting]
companies: []
timeToSolve: 40
---

## 1. Problem restatement

You are given n ranges `[x, y]`. A range `[a, b]` **contains** a range `[c, d]` if `a ≤ c` and `d ≤ b`. Equal ends are allowed.

Compute two numbers for every range:

- how many other ranges it contains;
- how many other ranges contain it.

Print the first numbers of all ranges on one line and the second numbers on the next line. Both lines follow the order of the input.

**Example 1** (the CSES example)

- Input: `4` / `1 6` / `2 4` / `4 8` / `3 6`
- Output: `2 0 0 0` / `0 1 0 1`
- Why: `[1, 6]` contains `[2, 4]` and `[3, 6]`. Nothing else is nested.

**Example 2** (an extra example)

- Input: `6` / `2 9` / `1 5` / `2 7` / `4 7` / `3 5` / `4 6`
- Output: `4 1 3 1 0 0` / `0 0 1 2 3 3`
- Why: `[2, 9]` contains all others except `[1, 5]`, which starts earlier. `[4, 6]` is inside `[2, 9]`, `[2, 7]` and `[4, 7]`.

**What the problem statement guarantees**

- 1 ≤ n ≤ 2 · 10^5.
- 1 ≤ x < y ≤ 10^9.
- No range appears twice.

## 2. Practice first: try it before reading on

If you have not solved this problem yet, stop here and try it. Everything below this section stays hidden until you ask for it.

**How to practise**

1. Set a timer for 40 minutes and talk out loud.
2. Draw Example 2 and count by hand. Add up both lines of the answer: why must the sums be equal?
3. Write the version that you are sure of, and say what it costs for n = 2 · 10^5.
4. If you know the yes/no version of this problem, say which piece of information it throws away.
5. Test your idea on three ranges with the same right end, and on three with the same left end.

> [!HINT] Hint 1: a small nudge
> Put the ranges into an order in which a range can only be contained in earlier ones. Then the question "who contains me?" is only about one end of each range.

> [!HINT] Hint 2: the kind of tool you need
> After sorting by left end, you ask again and again: "how many of the right ends I have seen are at least this large?" Between two questions one more right end is added. You need a structure that can do both quickly: add a number, and count the numbers up to a limit.

> [!HINT] Hint 3: almost the whole plan
> Sort by left end ascending, and on equal left ends the longer range first. Replace the right ends by their ranks in sorted order. Go from left to right with a Fenwick tree that counts ranks: the containers of the current range are the earlier ranges whose rank is not smaller. Start again with an empty tree and go from right to left: the current range contains the later ranges whose rank is not larger.

**Check yourself before revealing the walkthrough**

- [ ] My program prints the two lines of both examples
- [ ] For `3 6`, `1 6`, `2 6` I get `0 2 1` / `2 0 1`
- [ ] For `1 4`, `1 6`, `1 5` I get `0 2 1` / `2 0 1`
- [ ] The sums of the two lines are equal
- [ ] I can say how often each range is added, and what one question costs

## 3. Interview script: understand the problem (≈5 min)

**Me:** For each range I count the others that it contains, and the others that contain it. Equal ends count as contained?

**Interviewer:** Yes. `[1, 6]` contains `[3, 6]`.

**Me:** And a range does not count itself?

**Interviewer:** Right, only other ranges.

**Me:** Can the same range appear twice?

**Interviewer:** No.

**Me:** Then two ranges never contain each other. How large can an answer get? If all ranges are nested, the outermost one contains n − 1 others, so at most 199,999. That fits in an `int`. I never add up all the answers. That sum could reach about 2 · 10^10.

**Interviewer:** Correct.

**Me:** Let me count an example by hand. I choose one with two equal left ends and with equal right ends, because that's where I expect trouble.

```text
position    1  2  3  4  5  6  7  8  9
[2, 9]         [====================]
[1, 5]      [===========]
[2, 7]         [==============]
[4, 7]               [========]
[3, 5]            [=====]
[4, 6]               [=====]
```

**Me:** `[2, 9]` contains everything that starts at 2 or later, so four ranges. `[1, 5]` contains only `[3, 5]`. `[2, 7]` contains `[4, 7]`, `[3, 5]` and `[4, 6]`. `[4, 7]` contains `[4, 6]`. The other two contain nothing. First line: `4 1 3 1 0 0`.

**Me:** For the second line I count the containers. `[2, 9]` and `[1, 5]` have none. `[2, 7]` has one, `[4, 7]` has two, `[3, 5]` has three, and `[4, 6]` has three. So `0 0 1 2 3 3`. Each nested pair appears once in each line, so both sums must be equal. Here both are 9.

**Interviewer:** That's a good check. n is up to 2 · 10^5, with one second.

**Me:** So all pairs are too slow. For the yes/no version I would sort and carry the largest right end. A maximum can't count, though. I'll need to keep more than one number.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| 1 ≤ n ≤ 2 · 10^5, time limit 1 s | All pairs are about 4 · 10^10 tests. The number of nested pairs alone can be about 2 · 10^10, so I must count without visiting each pair. |
| 1 ≤ x < y ≤ 10^9 | Right ends are too large to be array indices. Only their order matters, so ranks from 1 to n can replace them. |
| Containment uses `≤` on both sides | Equal right ends count in both directions. |
| No range appears twice | On equal left ends, the right ends differ, so there is always a longer range. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| A range does not count itself | I ask first and add the current range afterwards. |
| Each answer is at most n − 1 | `int` is enough for the answers and for the counters. |
| The output follows the input order | I sort indices and write each answer under the original index. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| A space after the last number of a line is accepted | CSES compares the numbers. The official output files also end their lines with a space. |

### Edge cases I will keep in mind

- One range: `3 8`. Both numbers are 0.
- The same left end three times: `1 4`, `1 6`, `1 5`.
- The same right end three times: `3 6`, `1 6`, `2 6`.
- Overlapping, but nothing is nested: `1 3`, `2 4`, `3 5`.
- All inside each other: `2 8`, `3 7`, `1 9`, `4 6`.
- The largest values: `1 1000000000`, `999999999 1000000000`, `1 2`.

## 4. Think out loud: from first idea to best solution

> "All pairs first, O(n²). Then the order from the yes/no version: by left end, longer first on ties. After that, 'how many contain me' is 'how many earlier right ends are at least mine'. If I keep the earlier right ends in a sorted list, binary search gives the count. But inserting into a sorted list means moving numbers. What I need is a structure that adds and counts in O(log n). A Fenwick tree over the ranks of the right ends does that."

### Approach 1: Compare all pairs (too slow)

#### What I say out loud

> "For each ordered pair (i, j) of different ranges I test the definition. If i contains j, I add one to the first counter of i and one to the second counter of j."

#### Intuition

Every nested pair consists of one container and one contained range. One test per ordered pair finds each nested pair exactly once, and that pair raises one counter in each line. This is also why both lines have the same sum.

#### Algorithm

1. Read all ranges.
2. For every i and every j ≠ i: if `left[i] ≤ left[j]` and `right[j] ≤ right[i]`, add 1 to `contains[i]` and to `contained[j]`.
3. Print both arrays.

#### Why it is correct

Each ordered pair is tested once, with the definition from the statement. So every nested pair is counted, and nothing is counted twice.

#### Dry run

Example 2. The ranges are numbered 0 to 5 in input order.

| i | Range | Contains the ranges | contains[i] | contained after this row |
|---|---|---|---|---|
| 0 | `[2, 9]` | 2, 3, 4, 5 | 4 | 0 0 1 1 1 1 |
| 1 | `[1, 5]` | 4 | 1 | 0 0 1 1 2 1 |
| 2 | `[2, 7]` | 3, 4, 5 | 3 | 0 0 1 2 3 2 |
| 3 | `[4, 7]` | 5 | 1 | 0 0 1 2 3 3 |
| 4 | `[3, 5]` | none | 0 | 0 0 1 2 3 3 |
| 5 | `[4, 6]` | none | 0 | 0 0 1 2 3 3 |

The output is `4 1 3 1 0 0` / `0 0 1 2 3 3`.

#### Java code

All programs on this page read with a `StreamTokenizer`, because `Scanner` is slow for 4 · 10^5 numbers. It returns numbers as `double`, which is exact for values up to 10^9. The output is collected in a `StringBuilder` and printed once.

```java title="Approach 1: compare all pairs (only for small n)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        in.nextToken();
        int n = (int) in.nval;
        int[] left = new int[n], right = new int[n];
        for (int i = 0; i < n; i++) {
            in.nextToken();
            left[i] = (int) in.nval;
            in.nextToken();
            right[i] = (int) in.nval;
        }
        int[] contains = new int[n], contained = new int[n];
        for (int i = 0; i < n; i++) {
            for (int j = 0; j < n; j++) {
                if (i != j && holds(left, right, i, j)) {
                    contains[i]++;
                    contained[j]++;
                }
            }
        }
        StringBuilder out = new StringBuilder();
        append(out, contains);
        append(out, contained);
        System.out.print(out);
    }

    /** Whether range i contains range j. */
    static boolean holds(int[] left, int[] right, int i, int j) {
        return left[i] <= left[j] && right[j] <= right[i];
    }

    static void append(StringBuilder out, int[] values) {
        for (int v : values) {
            out.append(v).append(' ');
        }
        out.append('\n');
    }
}
```

#### Time complexity

**O(n²)**: n · (n − 1) tests, about 4 · 10^10 for n = 2 · 10^5. By the rough guide of 10^8 simple operations per second, that takes minutes.

#### Space complexity

**O(n)** for the ranges and the two counters per range.

#### The bridge to the next approach

> "The test has two conditions. An order by left end takes care of the first one: if I process the ranges by left end, everything before me starts no later. Then only the right ends remain, and I want to know how many of the earlier ones are at least as large as mine. Counting them one by one is the same quadratic work. But if I keep them in a sorted list, they form one block at the end of the list, and binary search finds where that block begins."

### Approach 2: Sort by left end, keep the right ends in a sorted list (too slow in the worst case)

#### What I say out loud

> "I sort by left end, longer first on ties. Going from left to right, I keep the right ends of the earlier ranges in a sorted array. With binary search I count the ones smaller than mine. The rest are my containers. Then I insert my own right end. From right to left I do the same for the later ranges and count the ones that are at most mine. The counting is fast. The inserting has to shift numbers, and that's quadratic."

#### Intuition

First the order. **If P contains Q, then P must stand before Q.**

- If P starts earlier, sorting by left end does that.
- If both start at the same point, the longer one is the container. So on equal left ends, the longer range goes first. This is the **tie-break**. The right ends can't be equal too, because no range appears twice.

And if P stands before Q, the left end of P is not larger. So P contains Q exactly if `right[P] ≥ right[Q]`. This gives two counting questions:

- **How many contain Q?** The number of *earlier* right ends that are ≥ `right[Q]`.
- **How many does Q contain?** The number of *later* right ends that are ≤ `right[Q]`.

In a sorted list, both counts are blocks:

```text
Q = [4, 6], the last range in sorted order. The five earlier right ends:

sorted list      5   5 | 7   7   9
                 < 6   | >= 6: three ranges contain Q
place            0   1   2   3   4
                         ^ binary search finds this border: 2 are smaller
contained = 5 - 2 = 3
```

Notice that the size of the list is known: before range number k (from 0), there are k earlier ranges. So the count is k minus the number of smaller ones.

#### Algorithm

1. Sort the indices by left end ascending, on equal left ends by right end descending.
2. `seen` is an empty sorted list. For k from 0 to n − 1, with i the k-th range:
   - `smaller` = the number of values in `seen` below `right[i]`, by binary search;
   - `contained[i] = k − smaller`;
   - insert `right[i]` at place `smaller`.
3. Empty the list. For k from n − 1 down to 0:
   - `contains[i]` = the number of values in `seen` below `right[i] + 1`, which means at most `right[i]`;
   - insert `right[i]` at that place.
4. Print both arrays in input order.

#### Why it is correct

**Invariant of the first pass:** before range i is processed, `seen` contains exactly the right ends of all ranges before i, in sorted order. All containers of i are among those ranges, and an earlier range is a container exactly if its right end is ≥ `right[i]`. So `k − smaller` counts all containers and nothing else.

In the second pass, `seen` contains the right ends of all later ranges. Every range inside i is among them, and a later range is inside i exactly if its right end is ≤ `right[i]`.

The range itself is inserted after its question, so it does not count itself.

#### Dry run

Example 2 in sorted order: `[1, 5]`, `[2, 9]`, `[2, 7]`, `[3, 5]`, `[4, 7]`, `[4, 6]`.

First pass, from left to right:

| k | Range | seen before | Smaller than the right end | contained = k − smaller |
|---|---|---|---|---|
| 0 | `[1, 5]` | empty | 0 | 0 |
| 1 | `[2, 9]` | 5 | 1 | 0 |
| 2 | `[2, 7]` | 5, 9 | 1 | 1 |
| 3 | `[3, 5]` | 5, 7, 9 | 0, the equal 5 is not smaller | 3 |
| 4 | `[4, 7]` | 5, 5, 7, 9 | 2 | 2 |
| 5 | `[4, 6]` | 5, 5, 7, 7, 9 | 2 | 3 |

Second pass, from right to left:

| Range | seen before | At most the right end = contains |
|---|---|---|
| `[4, 6]` | empty | 0 |
| `[4, 7]` | 6 | 1 |
| `[3, 5]` | 6, 7 | 0 |
| `[2, 7]` | 5, 6, 7 | 3, the equal 7 counts |
| `[2, 9]` | 5, 6, 7, 7 | 4 |
| `[1, 5]` | 5, 6, 7, 7, 9 | 1 |

In input order: `4 1 3 1 0 0` / `0 0 1 2 3 3`.

#### Java code

```java title="Approach 2: sort by left end, sorted list of right ends (too slow in the worst case)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;
import java.util.Arrays;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        in.nextToken();
        int n = (int) in.nval;
        int[] left = new int[n], right = new int[n];
        for (int i = 0; i < n; i++) {
            in.nextToken();
            left[i] = (int) in.nval;
            in.nextToken();
            right[i] = (int) in.nval;
        }
        Integer[] order = new Integer[n];
        for (int i = 0; i < n; i++) {
            order[i] = i;
        }
        // Left end ascending; on equal left ends the longer range first.
        Arrays.sort(order, (a, b) -> left[a] != left[b]
                ? Integer.compare(left[a], left[b]) : Integer.compare(right[b], right[a]));

        int[] contains = new int[n], contained = new int[n];
        int[] seen = new int[n];                 // seen[0..size-1]: right ends met so far, ascending
        for (int k = 0; k < n; k++) {            // k earlier ranges are in the list
            int i = order[k];
            int smaller = countBelow(seen, k, right[i]);
            contained[i] = k - smaller;          // the others end at right[i] or later
            insert(seen, k, smaller, right[i]);
        }
        for (int k = n - 1; k >= 0; k--) {       // n - 1 - k later ranges are in the list
            int i = order[k];
            int size = n - 1 - k;
            contains[i] = countBelow(seen, size, right[i] + 1);          // they end at right[i] or earlier
            insert(seen, size, contains[i], right[i]);
        }
        StringBuilder out = new StringBuilder();
        append(out, contains);
        append(out, contained);
        System.out.print(out);
    }

    /** How many of list[0..size-1] are smaller than x; also the place where x would go. */
    static int countBelow(int[] list, int size, int x) {
        int lo = 0, hi = size;
        while (lo < hi) {
            int mid = (lo + hi) >>> 1;
            if (list[mid] < x) lo = mid + 1;
            else hi = mid;
        }
        return lo;
    }

    /** Opens a gap at the given place by moving everything behind it one step to the right. */
    static void insert(int[] list, int size, int at, int x) {
        System.arraycopy(list, at, list, at + 1, size - at);
        list[at] = x;
    }

    static void append(StringBuilder out, int[] values) {
        for (int v : values) {
            out.append(v).append(' ');
        }
        out.append('\n');
    }
}
```

#### Time complexity

**O(n log n + moved numbers)**. Sorting and the 2n binary searches are fast. Each insertion moves all numbers behind the new one by one place. In the worst case it goes to the front of the list every time. That happens in the first pass if all ranges are nested in each other. Then the pass moves 0 + 1 + … + (n − 1) = n(n − 1) / 2 numbers, about 2 · 10^10 for the largest n. So the worst case is **O(n²)**. If the right ends come in random order, an insertion moves about half of the list, which is also quadratic.

`System.arraycopy` moves blocks of memory, so one number costs much less than a normal step. For n around 10^4 that is at most 5 · 10^7 moved numbers per pass, which is no problem. For 2 · 10^10 moved `int`s, about 80 GB of memory traffic, I would not rely on it with a limit of one second.

#### Space complexity

**O(n)** for the indices, the list and the answers.

#### The bridge to the next approach

> "The binary search is not the problem. The array keeps all numbers in exact order without gaps, and that's more than I need. I never look at the numbers themselves. I only ask how many are below a limit. So I could keep one counter per possible value: adding is `count[value]++`, and the question is a sum over the first counters. The values go up to 10^9, but only their order matters, so I number them from 1 to n. Then adding costs O(1), but the sum costs O(n). In the sorted list it was the other way round. A Fenwick tree balances the two: O(log n) for both."

### Approach 3: Fenwick tree over the ranks of the right ends (recommended)

#### What I say out loud

> "I replace each right end by its rank in the sorted list of all right ends. A Fenwick tree counts how many ranges with each rank I have seen. For the containers, I go from left to right: k minus the number of earlier ranks below mine. Then I start with an empty tree and go from right to left: the number of later ranks up to mine. Each step is O(log n)."

#### Intuition

**Ranks.** Only comparisons between right ends matter. So the right ends 5, 5, 6, 7, 7, 9 can be replaced by 1, 1, 3, 4, 4, 6: the place where the value first appears in the sorted list, counted from 1. This is called **coordinate compression**. Equal values get equal ranks, and larger values get larger ranks. The gaps do no harm.

**The tree.** A **Fenwick tree** is an array in which each cell stores the sum of a block of counters. The block of cell c ends at c, and its length is the lowest 1-bit of c. (The lesson [[a12-fenwick|Fenwick Tree]] explains why.) With six ranks:

```text
rank           1    2    3    4    5    6
cell 1        [==]
cell 2        [=======]
cell 3                  [==]
cell 4        [=================]
cell 5                            [==]
cell 6                            [=======]
```

- **Counting ranks 1 to r:** add up cells, and each time remove the lowest 1-bit from the index. For r = 3: cell 3, then cell 2, then stop.
- **Adding one range with rank r:** increase every cell whose block contains r. Each time, add the lowest 1-bit to the index. For r = 3: cell 3, then cell 4, then 8, which is outside.

Notice that both walks touch only a few cells: at most about log₂ n, so 18 for n = 2 · 10^5.

#### Algorithm

1. Sort the indices by left end ascending, on equal left ends by right end descending.
2. Sort a copy of the right ends. The rank of a right end is the first place where it appears, plus 1.
3. Start with an empty tree. For k from 0 to n − 1, with i the k-th range:
   - `contained[i] = k − prefix(rank[i] − 1)`;
   - `add(rank[i])`.
4. Start again with an empty tree. For k from n − 1 down to 0:
   - `contains[i] = prefix(rank[i])`;
   - `add(rank[i])`.
5. Print both arrays in input order.

Look at the difference between the two questions. The first one subtracts the *smaller* ranks, so equal right ends stay in the count. The second one counts up to and including the own rank, so equal right ends are in the count too.

#### Why it is correct

The order guarantees that all containers of a range stand before it, and that everything it contains stands after it. (That is the argument from Approach 2, with the tie-break.)

**Invariant of the first pass:** before range i is processed, the tree contains one entry for each of the k earlier ranges, at the rank of its right end.

- `prefix(rank[i] − 1)` counts the earlier ranges that end before `right[i]`. Those don't contain i.
- The other `k − prefix(…)` earlier ranges start no later and end no earlier. So each of them contains i.

**Invariant of the second pass:** the tree contains one entry for each later range. `prefix(rank[i])` counts those that end at or before `right[i]`. They start no earlier, so i contains them.

Ranks keep the order of the values, including equality. So comparing ranks gives the same results as comparing right ends.

**The 20-second version to say to the interviewer:**

> "I sort by left end, longer first on ties. Then a container always stands before what it contains, and containment only depends on the right ends. From left to right, a range's containers are the earlier ranges that don't end before it. From right to left, what it contains are the later ranges that don't end after it. A Fenwick tree over the ranks of the right ends answers both in O(log n)."

#### Dry run

Example 2. The sorted right ends are 5, 5, 6, 7, 7, 9. Ranks: 5 → 1, 6 → 3, 7 → 4, 9 → 6.

First pass, from left to right. The tree is shown after adding, cells 1 to 6:

| k | Range | Rank | prefix(rank − 1): earlier ranges that end before | contained | Cells increased | Tree after |
|---|---|---|---|---|---|---|
| 0 | `[1, 5]` | 1 | 0 | 0 | 1, 2, 4 | 1 1 0 1 0 0 |
| 1 | `[2, 9]` | 6 | 1 | 1 − 1 = 0 | 6 | 1 1 0 1 0 1 |
| 2 | `[2, 7]` | 4 | 1 | 2 − 1 = 1 | 4 | 1 1 0 2 0 1 |
| 3 | `[3, 5]` | 1 | 0, the equal rank 1 is not below | 3 − 0 = 3 | 1, 2, 4 | 2 2 0 3 0 1 |
| 4 | `[4, 7]` | 4 | 2 | 4 − 2 = 2 | 4 | 2 2 0 4 0 1 |
| 5 | `[4, 6]` | 3 | 2 | 5 − 2 = 3 | 3, 4 | 2 2 1 5 0 1 |

The last question in pictures. `prefix(2)` reads cell 2, whose block covers the ranks 1 and 2:

```text
rank              1    2    3    4    5    6
earlier ranges    2    0    0    2    0    1
                 [= 2 =]  [====== 3 =======]
                 end before 6   end at 6 or later: they contain [4, 6]
```

Second pass with an empty tree, from right to left:

| Range | Rank | prefix(rank) = contains | Why |
|---|---|---|---|
| `[4, 6]` | 3 | 0 | nothing starts later |
| `[4, 7]` | 4 | 1 | `[4, 6]` |
| `[3, 5]` | 1 | 0 | both later ranges end after 5 |
| `[2, 7]` | 4 | 3 | all three later ranges, the equal end 7 included |
| `[2, 9]` | 6 | 4 | all four later ranges |
| `[1, 5]` | 1 | 1 | only `[3, 5]` ends at 5 or before |

In input order: `4 1 3 1 0 0` / `0 0 1 2 3 3`.

#### Java code

```java title="Approach 3: Fenwick tree over the ranks of the right ends (recommended)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;
import java.util.Arrays;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        in.nextToken();
        int n = (int) in.nval;
        int[] left = new int[n], right = new int[n];
        for (int i = 0; i < n; i++) {
            in.nextToken();
            left[i] = (int) in.nval;
            in.nextToken();
            right[i] = (int) in.nval;
        }
        Integer[] order = new Integer[n];
        for (int i = 0; i < n; i++) {
            order[i] = i;
        }
        // Left end ascending; on equal left ends the longer range first.
        Arrays.sort(order, (a, b) -> left[a] != left[b]
                ? Integer.compare(left[a], left[b]) : Integer.compare(right[b], right[a]));

        // Replace every right end by its rank 1..n among the sorted right ends; equal ends share a rank.
        int[] ends = right.clone();
        Arrays.sort(ends);
        int[] rank = new int[n];
        for (int i = 0; i < n; i++) {
            rank[i] = firstAtLeast(ends, right[i]) + 1;
        }

        int[] contains = new int[n], contained = new int[n];
        int[] tree = new int[n + 1];             // counts the right ends of the earlier ranges, by rank
        for (int k = 0; k < n; k++) {
            int i = order[k];
            contained[i] = k - prefix(tree, rank[i] - 1);                // earlier, and not ending before i
            add(tree, rank[i]);
        }
        tree = new int[n + 1];                   // now the right ends of the later ranges
        for (int k = n - 1; k >= 0; k--) {
            int i = order[k];
            contains[i] = prefix(tree, rank[i]);                         // later, and not ending after i
            add(tree, rank[i]);
        }
        StringBuilder out = new StringBuilder();
        append(out, contains);
        append(out, contained);
        System.out.print(out);
    }

    /** The first position in the sorted array whose value is at least x. */
    static int firstAtLeast(int[] sorted, int x) {
        int lo = 0, hi = sorted.length;
        while (lo < hi) {
            int mid = (lo + hi) >>> 1;
            if (sorted[mid] < x) lo = mid + 1;
            else hi = mid;
        }
        return lo;
    }

    /** Records one more range whose right end has this rank. */
    static void add(int[] tree, int rank) {
        for (int c = rank; c < tree.length; c += c & -c) {
            tree[c]++;
        }
    }

    /** How many recorded right ends have a rank of at most this one. */
    static int prefix(int[] tree, int rank) {
        int sum = 0;
        for (int c = rank; c > 0; c -= c & -c) {
            sum += tree[c];
        }
        return sum;
    }

    static void append(StringBuilder out, int[] values) {
        for (int v : values) {
            out.append(v).append(' ');
        }
        out.append('\n');
    }
}
```

#### Time complexity

**O(n log n)**:

- two sorts, O(n log n) each;
- n binary searches for the ranks, O(log n) each;
- 2n questions and 2n additions in the tree. Each one visits at most ⌊log₂ n⌋ + 1 cells, which is 18 for n = 2 · 10^5.

The tree work is at most 4 · 2 · 10^5 · 18, about 1.4 · 10^7 steps. This fits into one second.

#### Space complexity

**O(n)**: indices, ranks, the sorted copy, the tree and the answers. That is a handful of arrays with 2 · 10^5 entries.

#### The bridge to the alternative

> "The first pass counts pairs in which an earlier right end is at least as large as a later one. That looks a lot like counting inversions, and inversions can also be counted while merge sort runs. So there is a way without a tree and without ranks."

### Alternative: Count while merging

This has the same complexity. It is useful if you remember merge sort better than the Fenwick tree, or as the starting point for data that is too large for memory, since merging reads its lists from front to back.

#### What I say out loud

> "After sorting by left end, I sort the list again, by right end, with merge sort. Whenever two halves are merged, all ranges in the first half stand before all ranges in the second half. While I merge by right end, I can see for each range how many of the other half end earlier or later. Every pair meets in exactly one merge, so I add up the counts."

#### Intuition

Take one merge. The first half contains earlier ranges, the second half later ones. Each half is already sorted by right end. The last merge of Example 2:

```text
earlier half   5  5  7  9        ranges [1,5] [3,5] [2,7] [2,9]
later half     6  7              ranges [4,6] [4,7]

merged order   5  5  6  7' 7  9  (6 and 7' come from the later half)
                     ^
now 7 and 9 of the earlier half are waiting: 2 containers for [4,6]
```

- When a **later** range is taken, all earlier ranges that are still waiting have a right end that is at least as large. They contain it.
- When an **earlier** range is taken, all later ranges that were already taken have a right end that is at most as large. It contains them.

On equal right ends the later range is taken first. Then the earlier one is still waiting and counts as a container, as it should.

#### Algorithm

1. Sort the indices by left end ascending, on equal left ends by right end descending.
2. Merge blocks of width 1, 2, 4, … until one block is left. In each merge, compare the right ends:
   - take the later range if its right end is ≤ the earlier one's. Add the number of waiting earlier ranges to its `contained`;
   - otherwise take the earlier range. Add the number of later ranges already taken to its `contains`.
3. Print both arrays in input order.

#### Why it is correct

Two different ranges are in the same block at the end and in different blocks at the start. So there is exactly one merge in which they come from different halves, and only that merge counts the pair.

In that merge, let P be the earlier one and Q the later one. Merging only reorders ranges inside a block, so P really stands before Q in the order of step 1. If `right[P] ≥ right[Q]`, then Q is taken first. So P is waiting when Q is taken (+1 for `contained[Q]`), and Q was already taken when P is taken (+1 for `contains[P]`). If `right[P] < right[Q]`, P is taken first and nothing is counted for the pair.

#### Dry run

Example 2, starting with `[1, 5]`, `[2, 9]`, `[2, 7]`, `[3, 5]`, `[4, 7]`, `[4, 6]`. Merges without a count are left out of the last two columns.

| Width | Earlier half | Later half | Added to contained | Added to contains |
|---|---|---|---|---|
| 1 | `[1, 5]` | `[2, 9]` | | |
| 1 | `[2, 7]` | `[3, 5]` | `[3, 5]` +1 | `[2, 7]` +1 |
| 1 | `[4, 7]` | `[4, 6]` | `[4, 6]` +1 | `[4, 7]` +1 |
| 2 | `[1, 5]`, `[2, 9]` | `[3, 5]`, `[2, 7]` | `[3, 5]` +2, `[2, 7]` +1 | `[1, 5]` +1, `[2, 9]` +2 |
| 2 | `[4, 6]`, `[4, 7]` | empty | | |
| 4 | `[3, 5]`, `[1, 5]`, `[2, 7]`, `[2, 9]` | `[4, 6]`, `[4, 7]` | `[4, 6]` +2, `[4, 7]` +2 | `[2, 7]` +2, `[2, 9]` +2 |

The totals: `[2, 9]` contains 2 + 2 = 4 and `[2, 7]` contains 1 + 2 = 3. `[3, 5]` is contained in 1 + 2 = 3 ranges. The output is `4 1 3 1 0 0` / `0 0 1 2 3 3`.

#### Java code

```java title="Alternative: count while merging"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;
import java.util.Arrays;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        in.nextToken();
        int n = (int) in.nval;
        int[] left = new int[n], right = new int[n];
        for (int i = 0; i < n; i++) {
            in.nextToken();
            left[i] = (int) in.nval;
            in.nextToken();
            right[i] = (int) in.nval;
        }
        Integer[] order = new Integer[n];
        for (int i = 0; i < n; i++) {
            order[i] = i;
        }
        // Left end ascending; on equal left ends the longer range first.
        Arrays.sort(order, (a, b) -> left[a] != left[b]
                ? Integer.compare(left[a], left[b]) : Integer.compare(right[b], right[a]));

        int[] list = new int[n];                 // indices of ranges; each finished block is sorted by right end
        for (int k = 0; k < n; k++) {
            list[k] = order[k];
        }
        int[] contains = new int[n], contained = new int[n];
        int[] merged = new int[n];
        for (int width = 1; width < n; width *= 2) {
            for (int from = 0; from < n; from += 2 * width) {
                int mid = Math.min(from + width, n), to = Math.min(from + 2 * width, n);
                merge(list, merged, from, mid, to, right, contains, contained);
            }
            int[] swap = list;
            list = merged;
            merged = swap;
        }
        StringBuilder out = new StringBuilder();
        append(out, contains);
        append(out, contained);
        System.out.print(out);
    }

    /** Merges list[from..mid-1] (earlier ranges) with list[mid..to-1] (later ones) by right end, and counts. */
    static void merge(int[] list, int[] merged, int from, int mid, int to,
                      int[] right, int[] contains, int[] contained) {
        int a = from, b = mid;
        for (int at = from; at < to; at++) {
            if (b < to && (a == mid || right[list[b]] <= right[list[a]])) {      // on a tie the later range first
                contained[list[b]] += mid - a;   // the earlier ranges still waiting end no sooner
                merged[at] = list[b++];
            } else {
                contains[list[a]] += b - mid;    // the later ranges already taken end no later
                merged[at] = list[a++];
            }
        }
    }

    static void append(StringBuilder out, int[] values) {
        for (int v : values) {
            out.append(v).append(' ');
        }
        out.append('\n');
    }
}
```

#### Time complexity

**O(n log n)**: the first sort, and then ⌈log₂ n⌉ rounds of merging with n steps each. For n = 2 · 10^5 that is 18 rounds, about 3.6 · 10^6 steps.

#### Space complexity

**O(n)** for the two lists of indices and the answers.

## 5. Comparison table

n = number of ranges. Nothing depends on chance. "Expected" for Approach 2 means right ends in random order.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Compare all pairs | O(n²) | O(n²) | O(n) |
| 2. Sort by left end, sorted list of right ends | O(n²), in cheap block moves | O(n²), in cheap block moves | O(n) |
| 3. Fenwick tree over the ranks of the right ends | O(n log n) | O(n log n) | O(n) |
| Alternative: count while merging | O(n log n) | O(n log n) | O(n) |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Compare all pairs | It is the definition | 4 · 10^10 tests at the limit | To test the others on small inputs |
| 2. Sort by left end, sorted list of right ends | Easy to write and to check; no ranks | Up to 2 · 10^10 moved numbers | For n up to a few 10^4 |
| 3. Fenwick tree over the ranks of the right ends | Two loops of two lines; both questions look alike | You have to know the tree, and need ranks | The answer |
| Alternative: count while merging | No tree, no ranks, reads memory in order | The tie rule is hidden in the merge; all ranges must be there from the start | If merge sort is what you know best |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 3. Present the order with its tie-break first, then the two counting questions, and only then the tree. The tree is a tool. The interviewer wants to hear how you came to the questions that it answers.

If you can't remember the Fenwick tree, say so and write Approach 2 or the alternative. A [[a12-segment-trees|segment tree]] with sums also works, with more code.

**Is it optimal?** O(n log n) is what is normally expected. The first line alone contains a problem like counting inversions per element, and with comparisons that needs on the order of n log n steps. I would not look for anything faster in an interview.

**When something else is better in practice:** for a few thousand ranges, the sorted list is shorter and fast enough. Java's `TreeSet` looks like a candidate too, but it can't tell how many elements are below a value without walking through them.

**When to stop:** when three ranges with the same left end and three with the same right end give the right counts.

## 7. Interview script: code it and test it

### What I say while coding

> "I sort indices, by left end ascending. On equal left ends I compare `right[b]` with `right[a]`, so the longer range comes first."

> "For the ranks I sort a copy of the right ends. The rank is the first place where the value appears, plus one, because the tree starts at index 1. I write that binary search myself. `Arrays.binarySearch` may return any of several equal positions, and then equal right ends could get different ranks."

> "`add` climbs with `c += c & -c`, and `prefix` descends with `c -= c & -c`. `prefix(0)` is 0 on its own, since the loop doesn't start."

> "In the first pass I count the earlier ranges that end strictly before mine, so I ask for `rank − 1`, and subtract from k. In the second pass I ask for `rank`, with equal ends included. Between the passes I need a new tree."

### Testing out loud

**Normal case:** Example 2, as in the tables above. Both lines have the sum 9. Correct.

**One range:** `3 8`. First pass: k = 0 and `prefix(0)` = 0, so 0. Second pass: the tree is empty, so 0. Correct.

**The same left end:** `1 4`, `1 6`, `1 5`. The order is `[1, 6]`, `[1, 5]`, `[1, 4]`, with the ranks 3, 2, 1. No earlier rank is ever smaller, so `contained` is 0, 1, 2 in this order. From right to left, `prefix` gives 0 for `[1, 4]`, 1 for `[1, 5]` and 2 for `[1, 6]`. In input order: `0 2 1` / `2 0 1`. Correct.

**The same right end:** `3 6`, `1 6`, `2 6`. The order is `[1, 6]`, `[2, 6]`, `[3, 6]`. All ranks are 1, so `prefix(0)` = 0 and `contained` is 0, 1, 2. From right to left, `prefix(1)` gives 0, 1, 2. In input order: `0 2 1` / `2 0 1`. Correct.

**Nothing nested:** `1 3`, `2 4`, `3 5`, with the ranks 1, 2, 3. First pass: 0 − 0, 1 − 1, 2 − 2, always 0. Second pass: the later ranks are always larger, so 0. Correct.

**All inside each other:** `2 8`, `3 7`, `1 9`, `4 6`. The order is `[1, 9]`, `[2, 8]`, `[3, 7]`, `[4, 6]`, with the ranks 4, 3, 2, 1. `contained` is 0, 1, 2, 3, and from right to left `contains` is 0, 1, 2, 3. In input order: `2 1 3 0` / `1 2 0 3`. Correct.

**The largest values:** `1 1000000000`, `999999999 1000000000`, `1 2`. The order is `[1, 10^9]`, `[1, 2]`, `[999999999, 10^9]`, with the ranks 2, 1, 2. The long range contains both others, and they contain nothing. The output is `2 0 0` / `0 1 1`. Correct.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 4 min | Equal ends, no duplicates, size of the answers |
| Example by hand | 5 min | A drawing with both kinds of ties; the two sums are equal |
| Slow version in words | 2 min | All pairs, and why visiting each nested pair is already too much |
| Improve | 8 min | The order, the two counting questions, sorted list, Fenwick tree |
| Code | 12 min | Comparator, ranks, `add` and `prefix`, two passes |
| Trace | 7 min | Three equal left ends, three equal right ends |
| Challenges and follow-ups | the rest, about 7 min | Equal ends, merge sort, updates |

**Where the time should go:** turning the problem into "count the earlier values that are at least mine". Once you have that sentence, the rest is a known tool.

**If you get stuck:**

1. Solve the yes/no question first: is a range contained in any other? A maximum answers it. Then ask what the maximum can't tell you.
2. Use the sorted list and say that inserting is the weak point. You then have a correct solution, and you know which operation has to get faster.
3. If you can't remember the tree, group the counters into blocks of about √n, about 450. Adding changes two counters, and a question reads at most about 900. That is around 4 · 10^8 steps in total, much better than 4 · 10^10, and you can derive it on the spot.

## 9. Interviewer challenges

### About correctness

#### How do you treat equal right ends, and where is that in the code?

**What they are testing:** whether `rank − 1` and `rank` are a decision or an accident.

**How to reason:** write down what must be counted: earlier with `≥`, later with `≤`. Then turn each one into a prefix question.

**What I say:** "Equal right ends count in both questions. For the containers I need the earlier right ends that are at least mine. The tree counts from below, so I count the strictly smaller ones, `prefix(rank − 1)`, and subtract them from k. For the other question I need the later ones that are at most mine, and that's `prefix(rank)`. If I used `prefix(rank)` in both, `3 6`, `1 6`, `2 6` would give `0 0 0` in the second line, not `2 0 1`."

**Nuance:** this needs equal right ends to have equal ranks. If each one gets its own rank, 1 to n without repetition, Example 1 gives `1 0 0 0` / `0 1 0 0`, and the pair `[1, 6]` and `[3, 6]` is missing.

#### And equal left ends? The tree never looks at them.

**What they are testing:** whether you see that this case was decided in the sort.

**How to reason:** find the sentence in the proof that uses the left ends.

**What I say:** "The passes assume that a container stands before what it contains. With equal left ends, the sort has to make that true, so the longer range goes first. If I sort only by the left end, `1 4`, `1 6`, `1 5` keep the order of the input. Then I get `0 1 0` / `0 0 1`. Only the pair that happens to be in the right order is found."

**Nuance:** Examples 1 and 2 don't show this mistake. In Example 2, `[2, 9]` stands before `[2, 7]` in the input already.

### About complexity

#### The number of nested pairs can be 2 · 10^10. How can you count them in 10^7 steps?

**What they are testing:** the difference between listing and counting.

**How to reason:** ask how much one step of the program contributes to the answer.

**What I say:** "I never touch the pairs one by one. One cell of the tree stands for a whole block of ranks. So one question adds up at most 18 block sums, and each of those can stand for thousands of ranges. If the task was to print the pairs, no algorithm could be faster than the number of pairs."

**Nuance:** the same idea is behind counting inversions. There can be n(n − 1) / 2 of them, and they are still counted in O(n log n).

#### Why a Fenwick tree and not a balanced search tree?

**What they are testing:** whether you choose tools by the operations that you need.

**How to reason:** list the operations: add a value, count values up to a limit. Then compare what each structure offers.

**What I say:** "A balanced tree that stores the size of each subtree could do it. Java's `TreeMap` and `TreeSet` don't expose that. `headSet(x).size()` walks through the elements, so it's linear. All ranges are known in advance, so I can compute ranks, and with ranks a Fenwick tree is an array and two short loops."

**Nuance:** if the ranges arrived one by one, the ranks wouldn't be known. Then a tree with subtree sizes would be the better choice.

## 10. Follow-up questions the interviewer might ask

**"I only need yes or no."**
Then the tree is too much. The largest earlier right end and the smallest later right end are enough, see [[cses-nested-ranges-check|Nested Ranges Check]]. O(n log n) time for the sort, O(n) for the rest.

**"I only need the total number of nested pairs."**
One pass is enough: add up `contained`. The sum can reach about 2 · 10^10, so it needs a `long`. O(n log n) time, O(n) space.

**"Count the ranges that overlap a given range."**
Count the ones that don't. Those end before it starts, or start after it ends. With all left ends and all right ends in two sorted arrays, two binary searches per range give both counts. No tree is needed. O(n log n) time, O(n) space.

**"Now each range has a weight, and I want the sum of the weights inside."**
Add the weight to the tree instead of 1. The cells become `long`. Everything else stays the same: O(n log n) time, O(n) space.

**"Ranges are added and removed over time, and questions come in between."**
If all operations are known in advance, the ranks can still be computed. Containment is then a condition on two values, left and right, that change over time. A two-dimensional structure, for example a Fenwick tree whose cells contain search trees, needs about O(log² n) per operation. I would only sketch it.

**"The same range can appear several times."**
Equal ranges contain each other. In the sorted order they stand next to each other. The passes count each such pair in one direction only: a range counts equal ones before it as containers, and equal ones after it as contained. So for a group of g equal ranges, set `contained` of all to the value of the last one, and `contains` of all to the value of the first one. O(n log n) time.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Trying to repair the maximum.** The largest right end says that a container exists. Counters for "how often the maximum was seen" don't help, since containers can have different right ends.
- **Thinking that the second line follows from the first.** The two sums are equal, but the single values are not related in a simple way.
- **Compressing the left ends too.** Harmless, but useless: after sorting they are never compared again.

### Implementation mistakes

Every result below comes from running the mistake.

> [!MISTAKE] The same prefix question in both passes
> With `prefix(rank)` in the first pass, Example 1 gives `0 1 0 0` in the second line instead of `0 1 0 1`. Equal right ends are not counted as containers.

> [!MISTAKE] No new tree for the second pass
> The entries of the first pass are still there. Example 1 gives `5 1 4 3` in the first line instead of `2 0 0 0`.

> [!MISTAKE] Sorting by the left end only
> `1 4`, `1 6`, `1 5` gives `0 1 0` / `0 0 1` instead of `0 2 1` / `2 0 1`.

- **Different ranks for equal right ends:** Example 2 gives `4 0 2 1 0 0` in the first line instead of `4 1 3 1 0 0`.
- **In the merge, taking the earlier range first on a tie:** for `3 6`, `1 6`, `2 6` all counts are 0.
- **Ranks that start at 0:** in `add`, `0 & -0` is 0, so the index never changes and the loop never ends.

## 12. Pattern recognition

**The pattern:** count pairs that fulfil two conditions. Sort by the first one and process in that order. Keep the second values in a structure that can add and count.

**Signals in the problem statement:**

- "For each element, how many others are … and …", with two comparisons.
- The number of pairs can be quadratic, but only the counts are asked for.
- All data is known in advance, so you may choose the order in which you process it. This is called **offline** processing.

**Related problems in this list:**

- [[cses-nested-ranges-check|Nested Ranges Check]]: the yes/no version, with one number instead of the tree.
- [[cses-permutation-inversions|Permutation Inversions]]: the purest form of "earlier and larger", with one total count.
- [[cses-salary-queries|Salary Queries]]: the same tree over ranks, with values that change.
- [[cses-sliding-window-inversions|Sliding Window Inversions]]: values are also removed from the tree.
- [[cses-forest-queries-ii|Forest Queries II]]: a Fenwick tree in two dimensions, for the case in which you can't sort one condition away.

The lesson [[a3-merge-sort|Merge Sort]] covers counting during a merge.

**Takeaway:** a sort can take care of one condition, and a counting structure can take care of the second. Decide on ties once in the sort and once in the counting question.

## 13. 60-second revision card

**Key insight:** sorted by left end, longer first on ties, containers stand before what they contain. Then "how many contain me" is "how many earlier right ends are at least mine".

**Invariant:** at each question, the tree contains exactly the ranks of the ranges on one side of the current one.

**Complexity:** O(n log n) time, O(n) space.

**Code skeleton:**

```java title="Nested ranges: count with a Fenwick tree over ranks"
import java.util.Arrays;
import java.util.Scanner;

public class Main {
    public static void main(String[] args) {
        Scanner in = new Scanner(System.in);     // short, but slow: use fast input at the judge
        int n = in.nextInt();
        int[][] r = new int[n][];
        int[] ends = new int[n], contains = new int[n], contained = new int[n], tree = new int[n + 1];
        for (int i = 0; i < n; i++) {
            r[i] = new int[] {in.nextInt(), in.nextInt(), i};
            ends[i] = r[i][1];
        }
        Arrays.sort(r, (a, b) -> a[0] != b[0] ? Integer.compare(a[0], b[0]) : Integer.compare(b[1], a[1]));
        Arrays.sort(ends);
        for (int k = 0; k < n; k++) {
            contained[r[k][2]] = k - prefix(tree, rank(ends, r[k][1]) - 1);
            add(tree, rank(ends, r[k][1]));
        }
        tree = new int[n + 1];
        for (int k = n - 1; k >= 0; k--) {
            contains[r[k][2]] = prefix(tree, rank(ends, r[k][1]));
            add(tree, rank(ends, r[k][1]));
        }
        StringBuilder out = new StringBuilder();
        for (int v : contains) out.append(v).append(' ');
        out.append('\n');
        for (int v : contained) out.append(v).append(' ');
        System.out.println(out);
    }

    static int rank(int[] sorted, int x) {
        int lo = 0, hi = sorted.length;
        while (lo < hi) {
            int mid = (lo + hi) >>> 1;
            if (sorted[mid] < x) lo = mid + 1;
            else hi = mid;
        }
        return lo + 1;
    }

    static void add(int[] tree, int c) {
        for (; c < tree.length; c += c & -c) tree[c]++;
    }

    static int prefix(int[] tree, int c) {
        int sum = 0;
        for (; c > 0; c -= c & -c) sum += tree[c];
        return sum;
    }
}
```

**Main traps:**

- Equal left ends: the longer range first.
- Equal right ends: `prefix(rank − 1)` for the containers, `prefix(rank)` for the contained ones, and equal values share a rank.
- A new tree for the second pass.
- Ranks start at 1.

**What to say in one breath:** "I sort by left end, longer first on ties, and replace the right ends by ranks. From left to right, a Fenwick tree tells me how many earlier ranges end before me, and all other earlier ones contain me. From right to left, it tells me how many later ranges end no later than me, and those are inside me. O(n log n)."
