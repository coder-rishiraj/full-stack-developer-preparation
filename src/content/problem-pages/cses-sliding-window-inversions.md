---
problemId: cses-sliding-window-inversions
title: Sliding Window Inversions
source: cses
sourceUrl: https://cses.fi/problemset/task/3223
difficulty: hard
patterns: [sliding-window, fenwick-tree, inversions, coordinate-compression]
relatedLessons: [a12-fenwick, a2-sliding-window, a2-sorting-based, a3-binary-search, a3-lower-upper-bounds, a1-time-complexity]
companies: []
timeToSolve: 40
---

## 1. Problem restatement

You get an array of n integers and a window size k. Look at every group of k neighbouring values, from left to right. For each group, count the pairs in which the left value is larger than the right value. Such a pair is called an **inversion**. The two values of a pair don't have to stand next to each other. Print the n − k + 1 counts.

**Example 1** (the CSES example)

- Input: `8 3`, then `1 2 3 2 5 2 4 4`
- Output: `0 1 1 1 2 0`
- Why: the first window 1 2 3 has no inversion. The next one, 2 3 2, has the inversion (3, 2). The window 5 2 4 has two: (5, 2) and (5, 4). The last window 2 4 4 has none, since two equal values are not an inversion.

**Example 2** (an extra example)

- Input: `5 4`, then `4 4 2 3 1`
- Output: `4 5`
- Why: in 4 4 2 3, each 4 is larger than the 2 and the 3 after it. That makes 4 inversions. In 4 2 3 1, the 4 is larger than three later values, and the 2 and the 3 are both larger than the 1. That makes 5.

**What the problem statement guarantees**

- 1 ≤ k ≤ n ≤ 2 · 10^5.
- 1 ≤ x_i ≤ 10^9.
- Time limit: 1 second (memory limit 512 MB).

## 2. Practice first: try it before reading on

If you have not solved this yet, stop here and try. The problem has two separate difficulties. The first is to see what changes between two neighbouring windows. The second is to find this change fast. Solve them one after the other.

**How to practise**

1. Set a timer for 40 minutes and talk out loud.
2. Write the direct solution. How many pairs does it compare for n = 200,000 and a large k?
3. Take the windows 3 2 5 and 2 5 2 of Example 1. Write down the inversions of both. Which ones are new, and which ones are gone?
4. Describe in one sentence what you need to know about a value that leaves the window. Do the same for a value that enters.
5. Test your program with both examples, with k = 1 and with k = n.

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> Two neighbouring windows share k − 1 values. The pairs among these values don't change. So every pair that disappears contains the same value, and every pair that appears contains the same value. Which two values are these?

> [!HINT] Hint 2: the kind of tool you need
> You need a collection of the values in the window that can do three things fast: add a value, remove a value, and tell how many values are at most v. Only the order of the values matters, not their size. So you may replace them by the numbers 1, 2, 3, …

> [!HINT] Hint 3: almost the whole plan
> Replace each value by its rank among the different values. Keep a Fenwick tree that counts how often each rank occurs in the window. When the leftmost value leaves, subtract the number of smaller values in the window. When a new value enters on the right, add the number of larger values in the window. That is the number of values in the window minus the number of values that are smaller or equal.

**Check yourself before revealing the walkthrough**

- [ ] Example 1 gives 0 1 1 1 2 0, and Example 2 gives 4 5
- [ ] k = 1 prints n zeros
- [ ] Equal values never count as an inversion
- [ ] I know the largest possible answer, and which Java type can hold it
- [ ] I can say why the leaving value should be handled before the entering one

## 3. Interview script: understand the problem (≈3 min)

**Me:** For each window of k values, I count the pairs with a larger value on the left. Do the two values have to be neighbours?

**Interviewer:** No. Any two positions inside the window.

**Me:** And two equal values?

**Interviewer:** The left one has to be larger. So equal values don't count.

**Me:** How large can n and k get?

**Interviewer:** n is up to 200,000, and k can be anything from 1 to n.

**Me:** So k can be large, say 100,000. Then a solution that does k steps per window is already in trouble. And one window can have about k²/2 inversions. For k = 200,000 that's about 2 · 10^10, more than an `int` can hold.

**Interviewer:** Good that you noticed.

**Me:** Let me do two neighbouring windows by hand.

```text
position          1   2   3   4   5   6   7   8
value             1   2   3   2   5   2   4   4

old window               [3   2   5]            inversion: (3, 2)
both windows                 [2   5]            no inversion
new window                   [2   5   2]        inversion: (5, 2)
```

**Me:** The count is 1 before and 1 after, but it isn't the same pair. The pair (3, 2) went away together with the 3 on the left. The pair (5, 2) came with the 2 on the right. The part in the middle is the same in both windows.

**Interviewer:** What does that tell you?

**Me:** I don't have to count a window from scratch. I only need to know in how many inversions the leaving value takes part, and in how many the entering value takes part.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| n ≤ 2 · 10^5 | About n log n steps are fine. n · k steps are not, since n · k can be 2 · 10^10 or more. |
| 1 ≤ k ≤ n | Both extremes are allowed. For k = 1 there are no pairs, for k = n there is one window. |
| x_i ≤ 10^9 | The values fit in an `int`, but they are too large to be used as array indices. |
| Time limit 1 s | Up to 400,002 numbers have to be read, so I use fast input. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| The two values can be anywhere in the window | I need a count over the whole window, not a look at neighbours. |
| Equal values are not an inversion | "Larger" and "smaller" must be strict in both of my counts. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| The answers are printed on one line with spaces between them | The example shows it. A space at the end of the line does no harm on CSES. |
| All values are known before I start | They are in the input. I need this when I replace the values by ranks. |

### Edge cases I will keep in mind

- n = 1.
- k = 1: no pairs, so only zeros.
- k = n with a falling array: one window, with every pair an inversion.
- All values equal.
- A rising array: only zeros.
- The value that enters is equal to the one that leaves, and both are 10^9.
- The largest answer: n = k = 200,000 and falling values.

## 4. Think out loud: from first idea to best solution

> "I can count all pairs in each window. But neighbouring windows are almost the same. So I keep the count, and only correct it for one leaving and one entering value. That needs k steps per value if I scan the window. The scan answers one question: how many values in the window are smaller, or larger, than this one? A Fenwick tree over the ranks answers this in log n steps."

### Approach 1: Count every window from scratch (too slow)

#### What I say out loud

> "For each start of a window, I go through all pairs of positions inside it, and count those with a larger value on the left."

#### Intuition

This is the definition, written as code. Nothing from one window is used for the next one.

#### Algorithm

1. Read the array.
2. For each start l from 0 to n − k, go through all i < j in the window from l to l + k − 1.
3. If `x[i] > x[j]`, add 1.
4. Append the count to the output.

#### Why it is correct

Every pair of positions in the window is looked at exactly once, with the left position first. The comparison `>` is exactly the definition of an inversion, so equal values are not counted.

#### Dry run

Example 1, with k = 3. Every window has 3 pairs.

| Window | Values | Inversions found | Count | Pairs compared so far |
|---|---|---|---|---|
| positions 1–3 | 1 2 3 | none | 0 | 3 |
| positions 2–4 | 2 3 2 | (3, 2) | 1 | 6 |
| positions 3–5 | 3 2 5 | (3, 2) | 1 | 9 |
| positions 4–6 | 2 5 2 | (5, 2) | 1 | 12 |
| positions 5–7 | 5 2 4 | (5, 2), (5, 4) | 2 | 15 |
| positions 6–8 | 2 4 4 | none | 0 | 18 |

The pair (3, 2) in the second and third row is the same pair, at the positions 3 and 4. It was found twice.

#### Java code

```java title="Approach 1: count every window from scratch (only for small inputs)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in), k = read(in);
        int[] x = new int[n];
        for (int i = 0; i < n; i++) x[i] = read(in);

        StringBuilder out = new StringBuilder();
        for (int l = 0; l + k <= n; l++) {
            out.append(allPairs(x, l, l + k - 1)).append(' ');
        }
        System.out.println(out);
    }

    /** The number of inversions in x[l], ..., x[r]. */
    static long allPairs(int[] x, int l, int r) {
        long inversions = 0;
        for (int i = l; i <= r; i++) {
            for (int j = i + 1; j <= r; j++) {
                if (x[i] > x[j]) inversions++;
            }
        }
        return inversions;
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

`StreamTokenizer` reads the numbers one after another and is much faster than `Scanner`. All answers go into one `StringBuilder` and are printed at once.

#### Time complexity

**O((n − k + 1) · k²).** There are n − k + 1 windows, and each has k(k − 1)/2 pairs. The worst k is about two thirds of n. For n = 200,000 and k = 133,333, that is 592,597,036,903,704 pairs, about 6 · 10^14. At a rough 10^8 simple steps per second, it takes more than two months.

#### Space complexity

**O(1)** besides the input array and the output.

#### The bridge to the next approach

> "The same pairs are compared again in the next window. A pair stays in the window for up to k − 1 steps, and I look at it every time. When the window moves by one, only pairs with the leaving value disappear, and only pairs with the entering value appear. So I keep the count and correct it."

### Approach 2: Keep the count and scan the window (too slow)

#### What I say out loud

> "The value that leaves is the leftmost one. In a pair it was always the left partner. So it was part of one inversion for each smaller value in the window. The value that enters becomes the rightmost one. So it makes one inversion with each larger value in the window. I count both with a scan."

#### Intuition

A window that moves step by step while a result is kept is called a **[[a2-sliding-window|sliding window]]**. The question is always the same: what does one leaving value change, and what does one entering value change?

```mermaid title="One step of the window"
flowchart TD
    A["count of the old window"] --> B["leftmost value v leaves"]
    B --> C["subtract: how many of the other values are smaller than v?"]
    C --> D["k - 1 shared values remain, their pairs are untouched"]
    D --> E["new value w enters on the right"]
    E --> F["add: how many of the shared values are larger than w?"]
    F --> G["count of the new window"]
```

Notice the box in the middle. After the leaving step, the count belongs to exactly the k − 1 shared values. This is a clean state, and both corrections are made against the same group of values.

Why "smaller" on one side and "larger" on the other? The leaving value is on the left of all others, and the left partner of an inversion is the larger one. So its partners are the smaller values. The entering value is on the right of all others, so its partners are the larger values.

#### Algorithm

1. Start with `inversions = 0` and an empty window.
2. For each position i, the value `x[i]` enters. If the window already has k values, first subtract the number of values in it that are smaller than the leftmost one.
3. Add the number of remaining values that are larger than `x[i]`.
4. If at least k values have been read, write down `inversions`.

The first k − 1 rounds fill the window. They need no extra code: nothing leaves, and the entering value is compared with what is there.

#### Why it is correct

**Invariant:** after round i, `inversions` is the number of inversions among the values that are in the window.

- **Leaving:** all pairs of the old window either contain the leftmost value or don't. Those that contain it have it on the left. So exactly the smaller values form an inversion with it. After subtracting their number, the count is right for the other values.
- **Entering:** all pairs of the new window either contain the new value or don't. Those that contain it have it on the right. So exactly the larger values form an inversion with it. After adding their number, the count is right for the new window.

An equal value is neither smaller nor larger, so it never counts.

#### Dry run

Example 1. The column "shared" shows the values that are in the window while `x[i]` enters.

| i | Leaves | Smaller values (subtract) | Shared | Enters | Larger values (add) | `inversions` | Printed |
|---|---|---|---|---|---|---|---|
| 1 | | | empty | 1 | 0 | 0 | |
| 2 | | | 1 | 2 | 0 | 0 | |
| 3 | | | 1 2 | 3 | 0 | 0 | 0 |
| 4 | 1 | 0 | 2 3 | 2 | 1, the 3 | 1 | 1 |
| 5 | 2 | 0 | 3 2 | 5 | 0 | 1 | 1 |
| 6 | 3 | 1, the 2 | 2 5 | 2 | 1, the 5 | 1 | 1 |
| 7 | 2 | 0 | 5 2 | 4 | 1, the 5 | 2 | 2 |
| 8 | 5 | 2, the 2 and the 4 | 2 4 | 4 | 0 | 0 | 0 |

In round 5, the leftmost 2 leaves, and there is another 2 in the window. It isn't smaller, so nothing is subtracted.

Both scans together looked at 23 values. For such a tiny window that is no gain over the 18 pairs of Approach 1. The gain comes with a larger k.

#### Java code

```java title="Approach 2: keep the count and scan the window (only for small inputs)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in), k = read(in);
        int[] x = new int[n];
        for (int i = 0; i < n; i++) x[i] = read(in);

        StringBuilder out = new StringBuilder();
        long inversions = 0;                                // in the current window
        for (int i = 0; i < n; i++) {                       // x[i] enters
            if (i >= k) inversions -= smallerAfter(x, i - k, i - 1);
            inversions += largerBefore(x, Math.max(0, i - k + 1), i);
            if (i >= k - 1) out.append(inversions).append(' ');
        }
        System.out.println(out);
    }

    /** How many of x[l + 1], ..., x[r] are smaller than x[l]. */
    static int smallerAfter(int[] x, int l, int r) {
        int count = 0;
        for (int j = l + 1; j <= r; j++) if (x[j] < x[l]) count++;
        return count;
    }

    /** How many of x[l], ..., x[r - 1] are larger than x[r]. */
    static int largerBefore(int[] x, int l, int r) {
        int count = 0;
        for (int j = l; j < r; j++) if (x[j] > x[r]) count++;
        return count;
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

#### Time complexity

**O(n · k).** Each round scans the window at most twice, with at most k − 1 values each time. For n = 200,000 and k = 133,333, the scans look at 26,666,466,666 values, about 2.7 · 10^10. The program took about 14 seconds for a random array of this size on one laptop, measured once. The limit is 1 second.

For a small k, this program is fast enough. With k = 100 it needs about 4 · 10^7 steps.

#### Space complexity

**O(1)** besides the input array and the output.

#### The bridge to the next approach

> "Now I do one leaving and one entering step per window, and that can't be reduced. What costs time is the scan. It answers the question: how many values in the window are smaller than v? To be fast, I need the window in a form that is sorted by value and not by position.
>
> Let me imagine an array with one place for each value, and in it how often this value is in the window. 'How many are smaller than v' is then the sum of all places before v. A value that enters or leaves changes one place. So I need sums of prefixes in an array whose entries change. That's what a Fenwick tree is made for.
>
> One obstacle is left: the values go up to 10^9. But I only compare them. So I can replace them by ranks."

### Approach 3: Fenwick tree over the ranks (recommended)

#### What I say out loud

> "First I replace each value by its rank among the different values. So the smallest one becomes 1, and equal values get the same rank. A Fenwick tree stores how often each rank is in the window. The number of values smaller than the leaving one is the sum of all ranks below it. The number of values larger than the entering one is the size of the window minus the sum of all ranks up to its own."

#### Intuition

**Ranks.** For an inversion, it only matters which value is larger. So the array 10, 500, 70 has the same inversions as 1, 3, 2. Replacing values by their place in the sorted order is called **coordinate compression**. After that, the values are at most n, and I can use them as array indices.

**The tree.** A **[[a12-fenwick|Fenwick tree]]** holds an array of numbers. It can change one entry and add up the first r entries, both in about log₂ n steps. It does so by storing sums of blocks. Cell r covers the block that ends at r, and its length is the lowest 1 bit of r, written `r & -r`. The page [[cses-dynamic-range-sum-queries|Dynamic Range Sum Queries]] builds it up from the beginning. Here I only recap the two loops:

- **Change entry r:** add the change to cell r, then go to `r + (r & -r)`, and so on. These are all cells whose block contains r.
- **Sum of the entries 1 to r:** read cell r, then go to `r - (r & -r)`, and so on, down to 0. These blocks lie side by side and cover 1 to r.

Here is the tree for Example 1 while the window is 2 3 2, after round 4. In this example, the ranks are equal to the values. There are n = 8 places, although only the ranks 1 to 5 are used.

```mermaid title="Window 2 3 2: what each cell counts, and which cell a change visits next"
flowchart LR
    A["cell 1, rank 1: 0"] --> B["cell 2, ranks 1-2: 2"]
    C["cell 3, rank 3: 1"] --> D["cell 4, ranks 1-4: 3"]
    B --> D
    E["cell 5, rank 5: 0"] --> F["cell 6, ranks 5-6: 0"]
    D --> H["cell 8, ranks 1-8: 3"]
    F --> H
    G["cell 7, rank 7: 0"] --> H
```

Notice how a value enters: for the rank 2, the cells 2, 4 and 8 get + 1. And how a question is answered: "how many values are at most 3?" reads cell 3 (which is 1) and cell 2 (which is 2). The sum is 3.

**Larger values without a second tree.** The tree counts from the small end. For the larger ones I use the opposite: all values in the window minus those that are at most `x[i]`.

```text
shared values 2 5, and a 2 enters (round 6)

rank              1   2   3   4   5
in the window     0   1   0   0   1

at most 2         [-----]                 1 value
larger than 2             [---------]     2 - 1 = 1 value
```

Notice that the 2 in the window is counted in the left part. So it isn't counted as larger, and that is what I want for equal values.

#### Algorithm

1. Read the array. Sort a copy, remove repeated values, and find the rank of each value with a binary search.
2. Create a tree with one place for each rank, all zero. Set `inversions = 0`.
3. For each position i:
   - If i ≥ k, the value at i − k leaves. Subtract `count(old - 1)`, the number of smaller values. Then take it out of the tree.
   - Now `size = min(i, k - 1)` values are in the tree. Add `size - count(rank[i])`, the number of larger values. Then put the new value into the tree.
   - If i ≥ k − 1, the window is full. Append `inversions` to the output.

#### Why it is correct

**The ranks keep all comparisons.** A larger value has a larger rank, and equal values have the same rank. So a pair is an inversion for the values exactly if it is one for the ranks.

**The corrections are those of Approach 2.** The invariant is the same, together with a second one: at the start of each step, the tree holds exactly the values of the window.

- When the leftmost value leaves, `count(old - 1)` counts the values with a strictly smaller rank. All of them are to its right.
- Then the tree holds the shared values. There are k − 1 of them, or i while the window is still filling up.
- `count(rank[i])` counts those that are smaller or equal. The rest are strictly larger, and all of them are to the left of the new value.

**The 30-second version to say to the interviewer:**

> "Neighbouring windows share k − 1 values, so I keep the count. The leaving value stood on the far left. It was in one inversion with each smaller value, so I subtract their number. The entering value stands on the far right. It makes one inversion with each larger value, so I add their number. A Fenwick tree over the ranks of the values gives both numbers in log n steps. In total it's n log n."

#### Dry run

Example 1. `rank` is 1, 2, 3, 2, 5, 2, 4, 4. The different values are 1, 2, 3, 4 and 5, so here each rank is the value itself. The column "tree" shows the cells 1 to 8 after the round.

| i | Leaves | `count(old - 1)` | Enters | `size` | `count(rank)` | Larger | `inversions` | Tree |
|---|---|---|---|---|---|---|---|---|
| 1 | | | 1 | 0 | 0 | 0 | 0 | 1 1 0 1 0 0 0 1 |
| 2 | | | 2 | 1 | 1 | 0 | 0 | 1 2 0 2 0 0 0 2 |
| 3 | | | 3 | 2 | 2 | 0 | **0** | 1 2 1 3 0 0 0 3 |
| 4 | 1 | 0 | 2 | 2 | 1 | 1 | **1** | 0 2 1 3 0 0 0 3 |
| 5 | 2 | 0 | 5 | 2 | 2 | 0 | **1** | 0 1 1 2 1 1 0 3 |
| 6 | 3 | 1 | 2 | 2 | 1 | 1 | **1** | 0 2 0 2 1 1 0 3 |
| 7 | 2 | 0 | 4 | 2 | 1 | 1 | **2** | 0 1 0 2 1 1 0 3 |
| 8 | 5 | 2 | 4 | 2 | 2 | 0 | **0** | 0 1 0 3 0 0 0 3 |

The bold numbers are printed: `0 1 1 1 2 0`.

Look at round 6. First the 3 leaves: one smaller value, so `inversions` goes from 1 to 0. Then the 2 enters: one of the two shared values is at most 2, so one is larger, and `inversions` goes back to 1.

#### Java code

```java title="Approach 3: Fenwick tree over the ranks (recommended)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;
import java.util.Arrays;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in), k = read(in);
        int[] x = new int[n];
        for (int i = 0; i < n; i++) x[i] = read(in);
        int[] rank = ranks(x);
        int[] tree = new int[n + 1];                        // Fenwick tree: how often each rank is in the window

        StringBuilder out = new StringBuilder();
        long inversions = 0;                                // in the current window
        for (int i = 0; i < n; i++) {                       // x[i] enters
            if (i >= k) {                                   // the leftmost value leaves first
                int old = rank[i - k];
                inversions -= count(tree, old - 1);         // the smaller ones, all to its right
                add(tree, old, -1);
            }
            int size = Math.min(i, k - 1);                  // values in the window now
            inversions += size - count(tree, rank[i]);      // the larger ones, all to its left
            add(tree, rank[i], 1);
            if (i >= k - 1) out.append(inversions).append(' ');
        }
        System.out.println(out);
    }

    /** Replaces each value by its place among the different values: 1 for the smallest. Equal values share a rank. */
    static int[] ranks(int[] x) {
        int[] sorted = x.clone();
        Arrays.sort(sorted);
        int different = 0;
        for (int v : sorted) {
            if (different == 0 || sorted[different - 1] != v) sorted[different++] = v;
        }
        int[] rank = new int[x.length];
        for (int i = 0; i < x.length; i++) {
            rank[i] = Arrays.binarySearch(sorted, 0, different, x[i]) + 1;
        }
        return rank;
    }

    /** One value with rank r comes (by = 1) or goes (by = -1). */
    static void add(int[] tree, int r, int by) {
        for (; r < tree.length; r += r & -r) tree[r] += by;
    }

    /** How many values in the window have a rank of at most r. */
    static int count(int[] tree, int r) {
        int sum = 0;
        for (; r > 0; r -= r & -r) sum += tree[r];
        return sum;
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

`ranks` writes the different values to the front of `sorted` and searches only in this part. `Arrays.binarySearch` returns the index of a value that is there, counted from 0. The `+ 1` is needed because a Fenwick tree has no place 0.

#### Time complexity

**O(n log n).** Sorting the copy takes O(n log n) for typical inputs. The n binary searches take O(log n) each. In the main loop, each value enters once and leaves at most once. That makes at most 4 tree operations per round, each with at most ⌊log₂ n⌋ + 1 = 18 cells for n = 200,000. So the bound is 800,000 · 18 = 14.4 million cells. For a random array with k = 100,000, I counted 5,379,111.

One remark about the sort: `Arrays.sort(int[])` is a kind of quicksort. In current versions of Java, it switches to heapsort if the splits get bad. In older ones, special inputs could make it take O(n²). That is a property of the implementation, not a promise of the documentation. If you want to be safe, shuffle the copy before sorting.

On one laptop (JDK 17, whole program with start of the JVM, measured once), the largest inputs took between 0.06 and 0.13 seconds.

#### Space complexity

**O(n)**: the array, a sorted copy, the ranks and the tree. That's four `int` arrays, 3.2 MB for n = 200,000. The output needs up to 200,000 numbers more.

#### The bridge to the next approach

> "This is the solution I'd give. Suppose I forget the Fenwick tree in the interview. What I want is the window sorted by value. The most direct form of that is a sorted array. Then a binary search finds the counts. Only the insertion is expensive, because the values behind the gap have to move. How bad is this really?"

### Alternative: Keep the window as a sorted array (too slow for a large k)

#### What I say out loud

> "I keep the k values of the window in a sorted array. A binary search tells me how many values are smaller. To remove or insert a value, I shift the part of the array behind it by one place."

#### Intuition

In a sorted array, the position of a value is already the answer to "how many are smaller?".

```text
round 8:  the 5 leaves                the 4 enters

index     0   1   2                   index     0   1
sorted    2   4   5                   sorted    2   4
                  ^                                     ^
          2 smaller values            2 values are at most 4,
          subtract 2                  0 are larger: add 0
```

Notice that no ranks are needed here. The values themselves are compared.

The shifting is done by `System.arraycopy`. It copies many neighbouring numbers at once. So it is much faster than a loop with a comparison for each value, although the number of steps is of the same order.

#### Algorithm

1. Keep the array `sorted` with `size` values.
2. If the window is full, let p be the number of values below the leaving one. Subtract p, and close the gap at place p.
3. Let p be the number of values that are at most `x[i]`. Add `size - p`, shift everything from p on to the right, and write `x[i]` to place p.
4. If the window is full, append the count.

#### Why it is correct

The array holds the values of the window in ascending order. This is true at the start, removing a value keeps it, and the new value goes behind all values that are smaller or equal. Place p is the first place of the leaving value, since exactly p values are smaller. The numbers p and `size - p` are the same ones as in Approach 3.

#### Dry run

Example 1. The array is shown after each half of the round.

| i | Leaves | p, subtract | `sorted` | Enters | p | `size - p`, add | `sorted` | `inversions` |
|---|---|---|---|---|---|---|---|---|
| 1 | | | | 1 | 0 | 0 | 1 | 0 |
| 2 | | | | 2 | 1 | 0 | 1 2 | 0 |
| 3 | | | | 3 | 2 | 0 | 1 2 3 | 0 |
| 4 | 1 | 0 | 2 3 | 2 | 1 | 1 | 2 2 3 | 1 |
| 5 | 2 | 0 | 2 3 | 5 | 2 | 0 | 2 3 5 | 1 |
| 6 | 3 | 1 | 2 5 | 2 | 1 | 1 | 2 2 5 | 1 |
| 7 | 2 | 0 | 2 5 | 4 | 1 | 1 | 2 4 5 | 2 |
| 8 | 5 | 2 | 2 4 | 4 | 2 | 0 | 2 4 4 | 0 |

The last column is the same as in Approach 3.

#### Java code

```java title="Alternative: keep the window as a sorted array"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in), k = read(in);
        int[] x = new int[n];
        for (int i = 0; i < n; i++) x[i] = read(in);

        StringBuilder out = new StringBuilder();
        int[] sorted = new int[k];                          // the values of the window in ascending order
        int size = 0;
        long inversions = 0;
        for (int i = 0; i < n; i++) {                       // x[i] enters
            if (i >= k) {                                   // the leftmost value leaves first
                int p = atMost(sorted, size, x[i - k] - 1); // values below it
                inversions -= p;
                System.arraycopy(sorted, p + 1, sorted, p, size - p - 1);
                size--;
            }
            int p = atMost(sorted, size, x[i]);             // values up to x[i]
            inversions += size - p;
            System.arraycopy(sorted, p, sorted, p + 1, size - p);
            sorted[p] = x[i];
            size++;
            if (i >= k - 1) out.append(inversions).append(' ');
        }
        System.out.println(out);
    }

    /** How many of the first size values of the sorted array are at most v. */
    static int atMost(int[] sorted, int size, int v) {
        int lo = 0, hi = size;
        while (lo < hi) {
            int mid = (lo + hi) / 2;
            if (sorted[mid] <= v) lo = mid + 1;
            else hi = mid;
        }
        return lo;
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

#### Time complexity

**O(n · k) in the worst case**, because each round can move up to about 2k numbers. The searches add only O(n log k). For large k, that is again more than 10^10 moved numbers. But moving is cheap. On one laptop, inputs with n = 200,000 and k from 100,000 to 200,000 took between 1.0 and 1.9 seconds, measured once each. That is over the limit of 1 second, but far better than the 14 seconds of Approach 2. For k up to a few thousand, this version is fast.

#### Space complexity

**O(k)** for the sorted window, besides the input array and the output.

## 5. Comparison table

n = number of values, k = size of the window. No approach uses chance or hashing. For the sort of an `int` array, see the remark in Approach 3.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Count every window from scratch | O((n − k + 1) · k²) | O((n − k + 1) · k²), up to O(n³) | O(1) |
| 2. Keep the count, scan the window | O(n · k) | O(n · k) | O(1) |
| 3. Fenwick tree over the ranks | O(n log n) | O(n log n) with a sort that guarantees it | O(n) |
| Alternative: sorted window | O(n · k) moves for random values | O(n · k) | O(k) |

The input array and the output are not counted here.

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Count every window from scratch | Is the definition itself | Up to 6 · 10^14 pairs | To test the other programs with small arrays |
| 2. Keep the count, scan the window | Short, shows the main idea | Too slow for a large k | If k is at most a few hundred |
| 3. Fenwick tree over the ranks | Fast for every k, two short loops | Needs ranks, so all values must be known first | The answer in an interview |
| Alternative: sorted window | No ranks, no tree, works on a stream | Too slow for k near 100,000 | If k is at most a few thousand, or if you forgot the tree |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 3. But don't start with the tree. Say first what a leaving and an entering value change. This step is worth more than the data structure, and the tree follows from it.

**Is it optimal?** At least the n values must be read, so nothing can be faster than O(n) in the worst case. I don't claim that n log n is the theoretical limit. In practice, reading and sorting take a good part of the time, so a faster counting method would hardly be noticed.

**When another one is better in practice:** if k is small, the sorted window is shorter to write and needs no ranks. It also works if the values arrive one by one.

**Where to stop:** after Approach 3. Mention the sorted window only if the interviewer asks what you would do without a Fenwick tree.

## 7. Interview script: code it and test it

### What I say while coding

> "I write `ranks` as a separate method. It sorts a copy, keeps each value once, and looks up every value. Equal values must get the same rank, or they would look like inversions."

> "`count(tree, r)` gives the number of values in the window with a rank of at most r. For 'smaller than' I ask for r − 1. For 'larger than' I take the size minus the answer for r."

> "One loop does everything. While i is smaller than k, nothing leaves. The first answer comes at i = k − 1."

> "The leaving value goes first. Then both corrections are made against the k − 1 shared values, and I don't have to think about a window with k + 1 values."

> "`size` is min(i, k − 1), because the window is still filling up in the first rounds."

> "`inversions` is a `long`. The tree can stay `int`, since it counts at most n values."

### Testing out loud

**A normal case, Example 1:** the first three values rise, so the count is 0. Then the 1 leaves without a change, and the 2 enters with one larger value, the 3. The count is 1. At the end, the 5 leaves and takes two inversions with it. The output is `0 1 1 1 2 0`. Correct.

**Example 2, `4 4 2 3 1` with k = 4:** the second 4 finds one value that is at most 4, so nothing is added. The 2 adds 2, the 3 adds 2 more, and the first answer is 4. Then the first 4 leaves: 2 smaller values, the count is 2. The 1 enters with 3 larger values: 5. Correct.

**n = 1, `7`:** size 0, count 0. It prints `0`. Correct.

**k = 1, `3 1 2 5 4`:** in every round after the first, the only value leaves first. Then `size` is min(i, 0) = 0, and the tree is empty. It prints `0 0 0 0 0`. Correct.

**k = n, falling, `4 3 2 1`:** the values add 0, 1, 2 and 3. It prints one number, `6`. Correct, that is 4 · 3 / 2.

**All values equal, `5 5 5 5` with k = 2:** all ranks are 1. The question for the smaller ones is `count(0)`, which is 0. For the larger ones it is 1 − 1 = 0. It prints `0 0 0`. Correct.

**Rising, `1 2 3 4 5` with k = 3:** the leaving value is always the smallest, the entering one is always the largest. It prints `0 0 0`. Correct.

**The same value leaves and enters, `1000000000 1 1000000000` with k = 2:** the ranks are 2, 1, 2. The first window gives 1. Then the large value leaves with one smaller value, the count is 0. The new large value finds nothing larger. It prints `1 0`. Correct.

**The largest answer, n = k = 200,000, falling:** it prints `19999900000`. That is 200,000 · 199,999 / 2, about nine times the largest `int`.

**Official tests:** the site stores one small official test for this problem, with n = 100 and k = 10. All programs on this page pass it. One test is little, so I also compared the programs with a plain count: on all arrays of up to 5 values from 1 to 4 with every k, and on 1,500 random arrays. Approach 3 also ran with n = 200,000 against a second method that counts in blocks of ranks, and on falling, rising and equal values.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 3 min | Any two positions, equal values, range of k, size of the answer |
| Direct solution | 2 min | One sentence and the number of pairs |
| What changes in one step | 8 min | Leaving: smaller values. Entering: larger values |
| Find the data structure | 6 min | Add, remove, count up to v; then ranks |
| Code | 10 min | Ranks, two tree loops, main loop |
| Test | 6 min | Example 1, equal values, k = 1 |
| Challenges and follow-ups | 8 min | Order of the steps, stream, other pairs |
| Reserve | 2 min | |

**Where the time should go:** into the two sentences about leaving and entering. If you mix up "smaller" and "larger" here, the best tree doesn't help.

**If you get stuck:**

1. Take two neighbouring windows and write down all their inversions. Mark what is new and what is gone. This gives you Approach 2.
2. If you don't remember the Fenwick tree, write the three operations you need on the board: add, remove, count up to v. Then offer the sorted array, which has all three.
3. Another way without a tree: keep one counter per rank and one counter per block of about √n ranks. A change touches two counters, a question reads about 2√n. That is about 900 steps per question for n = 200,000.
4. If you are not sure about the direction of a comparison, test it with the array 2 1. It has one inversion.

## 9. Interviewer challenges

### About the idea

#### Does it matter whether you remove the old value before you add the new one?

**What they are testing:** whether you know which values your counts refer to.

**How to reason:** if the new value is in the tree while the old one is being removed, which wrong pair is counted?

**What I say:** "With my formulas, yes. The old and the new value are never in the same window. If I add the new one first, then the old one is still in the tree, and `size` is one too small. And when I remove the old one afterwards, the new value may be counted as one of its smaller partners. I tried it on the first example. It printed 0 0 −1 −2 −2 −5. By removing first, I never have both in the tree."

**Nuance:** the other order can be made to work. You would use the size k instead of k − 1. Then the pair of the old and the new value is added once and subtracted once. It's correct, but harder to explain.

#### How do you make sure that equal values are not counted?

**What they are testing:** care with strict comparisons at two places.

**How to reason:** look at the leaving and at the entering step separately. In which of the two numbers do the equal values end up?

**What I say:** "When a value leaves, I ask for the ranks up to old − 1. So equal values are left out. When a value enters, I ask for the ranks up to its own rank and subtract. So equal values are on the side that is taken away. If I used rank − 1 there as well, equal values would count as larger. For four fives and k = 2, that prints 1 2 3 instead of 0 0 0."

**Nuance:** the counts even drift in that case. The entering step adds the equal pair, but the leaving step doesn't take it away again. So the error grows with every window.

### About the costs

#### Why do you need the ranks? Could the tree use the values directly?

**What they are testing:** whether you know what the size of the tree depends on.

**How to reason:** the tree has one place for each possible key. How many possible keys are there, and how many do occur?

**What I say:** "The values go up to 10^9. An `int` tree with 10^9 places would need 4 GB, and 512 MB are allowed. At most 200,000 different values occur. An inversion only depends on which value is larger. So I can use the place in the sorted order, and the tree needs at most 200,000 places."

**Nuance:** without the ranks, the program is right for both examples, because their values are smaller than n + 1. For the array 9 8, it stops with an `ArrayIndexOutOfBoundsException`. So the examples don't show this mistake.

#### Why not a `TreeMap` or a `TreeSet`?

**What they are testing:** whether you know what a library class can't do.

**How to reason:** go through the three operations. Which one is missing or slow?

**What I say:** "A `TreeMap` can add and remove in O(log n). And `headMap(v)` gives me a view of all smaller keys. But it doesn't know how many values are in that view. I would have to go through it and add up the counts, and that takes up to k steps. `headSet(v).size()` looks like one step, but in the usual implementation it also walks through the elements. So I'd be back at Approach 2."

**Nuance:** a balanced search tree that stores the size of each subtree can do it. The Java library has no such class.

## 10. Follow-up questions the interviewer might ask

**"The values arrive one by one, and you don't know the later ones."**
Then there are no ranks. The sorted window works at once, with O(k) moves per value and O(k) space. For a large k, use a search tree that stores the size of each subtree, or a tree over the value range 1 to 10^9 whose nodes are created when they are needed. Both take O(log) steps per value.

**"Count the pairs in which the left value is more than twice the right one."**
The window logic stays the same. When w enters, count the values larger than 2w. When v leaves, count the values v' with 2v' < v. Both borders are found in the sorted array with a binary search, see [[a3-lower-upper-bounds|lower and upper bounds]]. Use `long` for 2w. O(n log n) time, O(n) space.

**"I only need the inversions of the whole array."**
That is k = n, and nothing ever leaves. The same program works. Another way is [[a3-merge-sort|merge sort]]: whenever a value from the right half is taken, all values that are left in the left half are larger. O(n log n) time, O(n) space, and no ranks.

**"What is the sum of the inversions over all subarrays of any length?"**
Don't go through the subarrays. With positions from 1, the inversion at i < j lies in i · (n − j + 1) subarrays: i choices for the start and n − j + 1 for the end. So for each j, I need the sum of the positions i with a larger value. A Fenwick tree that stores positions instead of ones gives this. O(n log n) time, O(n) space. The result can be larger than a `long`, so ask about a modulus.

**"The questions are arbitrary ranges l to r, not windows of the same size."**
If all questions are known in advance, you can sort them so that both ends move little from one question to the next. This is known as Mo's algorithm. A value can now enter and leave at both ends, which gives four cases. With q questions, there are about n · √q moves of one place, each with O(log n) for the tree. O(n + q) space.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Mixing up the two directions.** The leaving value stands on the left, so its partners are the smaller ones. The entering value stands on the right, so its partners are the larger ones.
- **Thinking that only neighbours matter.** The window 5 2 4 has the inversion (5, 4), and these two are not next to each other.
- **Counting equal values.** Example 1 then becomes `0 2 2 3 4 3` instead of `0 1 1 1 2 0`, if the entering step is wrong (verified).
- **Hoping for a small k.** Any solution with k steps per window looks good on the examples. k can be 100,000.

### Implementation mistakes

> [!MISTAKE] Using `int` for the count
> The tree may use `int`, but the number of inversions may not. For n = k = 200,000 and falling values, a program with `int inversions` prints `-1474936480` instead of `19999900000` (verified). No small test shows it.

- **`count(old)` instead of `count(old - 1)` when a value leaves.** The value then counts itself. Example 1 gives `0 0 -2 -3 -4 -7` (verified). A negative count is a good sign for this kind of mistake.
- **Forgetting to take the value out of the tree.** Example 1 gives `0 0 -3 -7 -11 -21` (verified).
- **Always using k − 1 as the size.** In the first rounds, the window isn't full. Example 1 gives `3 4 4 4 5 3` (verified): each answer is 3 too large, because the first two values were compared with places that were still empty.
- **Different ranks for equal values.** If a later equal value gets a smaller rank, Example 1 gives `0 2 1 2 2 1` (verified).
- **Rank 0.** `0 & -0` is 0, so the loop in `add` would never end. The ranks must start at 1.
- **Printing each number on its own.** 200,000 calls of `System.out.print` are slow. Collect the output first.

## 12. Pattern recognition

**The pattern:** a window of fixed size with a count of pairs. Each step corrects the count for one leaving and one entering value. The correction is an **order question**, "how many are smaller than v?", which a Fenwick tree over ranks answers.

**Signals in the problem statement:**

- "In each window of k elements", with a k that can be large.
- Pairs that depend on position and on size: left and larger, before and smaller.
- The values are large, but only their order matters.
- n is about 2 · 10^5, which suggests n log n.

**Related problems in this list:**

- [[cses-dynamic-range-sum-queries|Dynamic Range Sum Queries]]: the Fenwick tree from the beginning.
- [[cses-salary-queries|Salary Queries]]: also counts values in a range with ranks, but with changes instead of a window.
- [[cses-list-removals|List Removals]]: a Fenwick tree of ones, where the k-th remaining element is searched.
- [[cses-pyramid-array|Pyramid Array]]: counts larger values on both sides of each value, and uses them for a decision.
- [[cses-nested-ranges-count|Nested Ranges Count]]: pairs of ranges with two conditions, which become an order question after sorting.
- [[cses-sliding-window-cost|Sliding Window Cost]]: the same kind of window, where a median is kept instead of a count.

**Takeaway:** for a count of pairs in a moving window, ask in how many pairs the leaving value is, and in how many the entering one. Then look for a structure that answers exactly this.

## 13. 60-second revision card

**Key insight:** the leaving value is leftmost, so it takes away one inversion for each smaller value. The entering value is rightmost, so it brings one inversion for each larger value.

**Invariant:** after each round, the tree holds the ranks of the values in the window, and `inversions` is the number of inversions among them.

**Complexity:** O(n log n) time, O(n) space.

**Code skeleton:**

```java title="Sliding Window Inversions with a Fenwick tree"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;
import java.util.Arrays;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in), k = read(in);
        int[] x = new int[n];
        for (int i = 0; i < n; i++) x[i] = read(in);
        int[] sorted = Arrays.stream(x).sorted().distinct().toArray();
        int[] tree = new int[n + 1];
        StringBuilder out = new StringBuilder();
        long inversions = 0;
        for (int i = 0; i < n; i++) {
            if (i >= k) {
                int old = Arrays.binarySearch(sorted, x[i - k]) + 1;
                inversions -= count(tree, old - 1);
                add(tree, old, -1);
            }
            int rank = Arrays.binarySearch(sorted, x[i]) + 1;
            inversions += Math.min(i, k - 1) - count(tree, rank);
            add(tree, rank, 1);
            if (i >= k - 1) out.append(inversions).append(' ');
        }
        System.out.println(out);
    }

    static void add(int[] tree, int r, int by) {
        for (; r < tree.length; r += r & -r) tree[r] += by;
    }

    static int count(int[] tree, int r) {
        int sum = 0;
        for (; r > 0; r -= r & -r) sum += tree[r];
        return sum;
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

**Main traps:**

- The answer needs a `long`.
- Smaller: `count(rank - 1)`. Larger: size minus `count(rank)`.
- Remove first, then add.
- The size is min(i, k − 1) while the window fills up.
- Ranks start at 1, and equal values share one.

**What to say in one breath:** "I keep the number of inversions while the window moves. The value on the far left leaves and takes one inversion with it for each smaller value. The new value on the far right adds one for each larger value. I replace the values by ranks, and a Fenwick tree counts how many ranks in the window are at most r. That's four tree operations per step, n log n in total. The count needs a long."
