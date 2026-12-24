---
problemId: cses-minimum-cost-pairs
title: Minimum Cost Pairs
source: cses
sourceUrl: https://cses.fi/problemset/task/3402
difficulty: hard
patterns: [additional, greedy, heap, linked-list, dynamic-programming]
relatedLessons: [a10-heap-greedy, a7-min-heap, a11-1d-dp, a4-singly-linked-lists, a10-local-vs-global, a1-time-complexity]
companies: []
timeToSolve: 50
---

## 1. Problem restatement

You get n numbers. You may form pairs of them. A number can be in at most one pair, and a pair (a, b) costs |a − b|. The cost of several pairs is the sum of their costs.

For each k = 1, 2, …, ⌊n/2⌋, what is the smallest possible cost of exactly k pairs? Print all these values.

**Example 1** (the CSES example)

```text
Input                 Output
8                     0 0 1 6
3 1 2 7 9 3 4 7
```

One pair: (3, 3) costs 0. Two pairs: (3, 3) and (7, 7) cost 0. Three pairs: (1, 2) is added and costs 1. Four pairs use all numbers: (1, 2), (3, 3), (4, 7), (7, 9) cost 1 + 0 + 3 + 2 = 6.

**Example 2** (an extra example)

```text
Input                 Output
4                     1 6
5 1 8 4
```

One pair: (4, 5) costs 1. Two pairs: (1, 4) and (5, 8) cost 3 + 3 = 6. The cheap pair (4, 5) is not a part of this answer. With it, the other pair would be (1, 8), and the total would be 8.

**What the problem statement guarantees**

- 2 ≤ n ≤ 2 · 10^5.
- 1 ≤ x_i ≤ 10^9.
- Time limit: 1 second (memory limit 512 MB).

## 2. Practice first: try it before reading on

If you have not solved this yet, stop here and try. One pair is easy, and so is using all numbers. The values of k in between are the difficult part, and you need all of them.

**How to practise**

1. Set a timer for 50 minutes and talk out loud.
2. Solve Example 2 by hand. Why does the best pair for k = 1 disappear for k = 2?
3. Ask which pairs can ever be useful. Many can be ruled out.
4. Write a slow solution that you trust. You will need it to check a fast one.
5. Test with equal numbers, with n = 2 and with an odd n.

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> Sort the numbers. Show that pairs of direct neighbours are enough. Then the problem is about the n − 1 gaps between neighbours: choose k gaps so that no two chosen gaps touch each other.

> [!HINT] Hint 2: the kind of tool you need
> Taking the smallest gap first is tempting, and it is right for k = 1. It fails later only in one way: the two gaps beside it would have been better together. So take the smallest gap, but keep the possibility to exchange it later. A heap gives you the smallest entry, and a linked list gives you its neighbours.

> [!HINT] Hint 3: almost the whole plan
> Take the smallest gap d with the neighbours l and r. Add d to the cost. Replace the three entries by one new entry of size l + r − d. If this entry is taken later, the total becomes l + r: the pick d was exchanged for its two neighbours, and that is one more pair. A gap at the end of the list has only one neighbour; then remove both without a new entry. After k picks, the cost is the answer for k.

**Check yourself before revealing the walkthrough**

- [ ] Example 1 gives 0 0 1 6
- [ ] Example 2 gives 1 6 and not 1 8
- [ ] n = 2 and odd n work
- [ ] Equal numbers work, with many gaps of size 0
- [ ] I can explain why the answer for k is ready before I think about k + 1

## 3. Interview script: understand the problem (≈3 min)

**Me:** The pairs can be any two numbers, not only neighbours in the array?

**Interviewer:** Any two. The order in the input has no meaning.

**Me:** Then I may sort. And I need exactly k pairs, not at most k?

**Interviewer:** Exactly k, for each k up to half of n.

**Me:** If n is odd, one number is left over at the end. May I choose which one?

**Interviewer:** Yes. Numbers without a partner cost nothing.

**Me:** Let me do Example 2 by hand. I sort and write the gaps between neighbours.

```text
sorted      1     4     5     8
gaps           3     1     3

k = 1          .    [1]    .        cost 1
k = 2         [3]    .    [3]       cost 6
```

**Me:** So the best choice for k = 2 is not the choice for k = 1 plus one more pair. That's the trap. The gap 1 blocks both gaps beside it, because they share a number with it.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| n ≤ 2 · 10^5 | A table over n and k would have about 10^10 useful entries. I need about n log n steps for all k together. |
| x_i ≤ 10^9 | All pairs of the cheapest pairing lie next to each other in sorted order. So their sum is at most 10^9 − 1. The answers would fit into `int`. |
| Print all ⌊n/2⌋ answers | A method for a single k is not enough. The best solution finds them one after the other. |
| Time limit 1 s | Up to 200,000 numbers to read and 100,000 to print: fast input, one output string. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| Any two numbers may be a pair | Sorting is allowed. |
| Exactly k pairs | A pair of cost 0 is still a pair. I can't skip one. |
| Left-over numbers are free | For small k, I choose the best places and ignore the rest. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| The numbers may repeat | The example contains 3 and 7 twice. Two equal numbers make a pair of cost 0. |
| All answers in one line, separated by spaces | That's how the example looks. |

### Edge cases I will keep in mind

- n = 2: one gap, one answer.
- n = 3: one gap must stay out.
- All numbers equal: all answers are 0, but each number is used once.
- All gaps equal.
- The largest difference, 1 and 10^9.
- The smallest gap is in the middle, and its neighbours are needed later.

## 4. Think out loud: from first idea to best solution

> "First I try all pairings. Then I show that only neighbours in sorted order matter, which gives a table. The table is too large. So I look at what a greedy choice does wrong, and I repair it: a pick can be exchanged later. At the end, the exchange is fast with a heap and a linked list."

### Approach 1: Try all pairings (too slow)

#### What I say out loud

> "I go through the numbers. Each one stays alone or gets one of the later free numbers as a partner. At the end of each branch, I know the number of pairs and the cost."

#### Intuition

This is the statement as a program. It needs no idea about sorting, so I can trust it as a check for the faster programs.

For the numbers `5 1 8 4`, the first number has four choices:

```mermaid title="The choices for 5 in the input 5 1 8 4, with the best results below them"
flowchart TD
    A["5"] -- "alone" --> B["1 8 4 are free: best 1 pair costs 3"]
    A -- "with 1, cost 4" --> C["8 4 are free: 2 pairs cost 8"]
    A -- "with 8, cost 3" --> D["1 4 are free: 2 pairs cost 6"]
    A -- "with 4, cost 1" --> E["1 8 are free: 1 pair costs 1, 2 pairs cost 8"]
```

Notice that the branch with the cheapest first pair, (5, 4), doesn't contain the best result for two pairs.

#### Algorithm

1. `tryAll(i, pairs, cost)`: all numbers before index i are decided.
2. If i is behind the last number, compare the cost with `best[pairs]`.
3. Go on without a new partner for x[i]. This also covers the case that x[i] has a partner already.
4. If x[i] is free, pair it with each free x[j] behind it, and mark x[j] during this branch.

#### Why it is correct

In a pairing, each pair has a first member. At this member, the program tries every possible second one. So each pairing is reached exactly once, and nothing else is reached, because used numbers are skipped.

#### Dry run

Input `5 1 8 4`. The table shows the ends of all branches in the order of the program.

| Pairs | Number | Cost | `best[1]` | `best[2]` |
|---|---|---|---|---|
| none | 0 | 0 | – | – |
| (8, 4) | 1 | 4 | 4 | – |
| (1, 8) | 1 | 7 | 4 | – |
| (1, 4) | 1 | 3 | 3 | – |
| (5, 1) | 1 | 4 | 3 | – |
| (5, 1), (8, 4) | 2 | 8 | 3 | 8 |
| (5, 8) | 1 | 3 | 3 | 8 |
| (5, 8), (1, 4) | 2 | 6 | 3 | 6 |
| (5, 4) | 1 | 1 | 1 | 6 |
| (5, 4), (1, 8) | 2 | 8 | 1 | 6 |

It prints `1 6`.

#### Java code

```java title="Approach 1: try all pairings (only for small inputs)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;
import java.util.Arrays;

public class Main {
    static int[] x;
    static boolean[] used;
    static long[] best;                                     // best[k] = cheapest pairing with k pairs so far

    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in);
        x = new int[n];
        for (int i = 0; i < n; i++) x[i] = read(in);
        used = new boolean[n];
        best = new long[n / 2 + 1];
        Arrays.fill(best, Long.MAX_VALUE);
        tryAll(0, 0, 0);
        StringBuilder out = new StringBuilder();
        for (int k = 1; k <= n / 2; k++) out.append(best[k]).append(' ');
        System.out.println(out);
    }

    /** The numbers before index i are decided: paired or left out. */
    static void tryAll(int i, int pairs, long cost) {
        if (i == x.length) {
            best[pairs] = Math.min(best[pairs], cost);
            return;
        }
        tryAll(i + 1, pairs, cost);                         // x[i] gets no partner, or it has one already
        if (used[i]) return;
        for (int j = i + 1; j < x.length; j++) {
            if (used[j]) continue;
            used[j] = true;
            tryAll(i + 1, pairs + 1, cost + Math.abs(x[i] - x[j]));
            used[j] = false;
        }
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

`StreamTokenizer` reads one number after another. It is much faster than `Scanner`, which matters for the later approaches.

#### Time complexity

**Exponential.** The number of pairings grows faster than any fixed power c^n. The program makes 3,297 calls for n = 8, 44,837 for n = 10 and 713,409 for n = 12 (counted). For n = 20 it didn't finish within 6 seconds on my laptop.

#### Space complexity

**O(n)** for the marks, the results and the recursion.

#### The bridge to the next approach

> "Most of these pairings are silly. In (5, 1) and (8, 4), the two pairs overlap in the middle. Would I ever pair two numbers if another free number lies between them? No, the one in between is closer. That suggests sorting, and then only looking at neighbours."

### Approach 2: Sort, then a table over neighbours (too slow)

#### What I say out loud

> "After sorting, only pairs of direct neighbours matter. So I go from left to right. The newest number is either left out, or it is paired with the one before it. The table stores the cheapest cost for each number of pairs."

#### Intuition

Why are neighbours enough? Look at the 2k numbers that a pairing uses, in sorted order. Draw each pair as an arc:

```text
used numbers     y1      y2      y3      y4      y5      y6
gaps between         A       B       C       D       E
must be crossed      yes     no      yes     no      yes
```

Left of A there is one number. Left of C there are three, and left of E five. An odd number of points can't be paired among themselves. So at least one arc crosses A, one crosses C and one crosses E. The cost is therefore at least A + C + E, and the pairs (y1, y2), (y3, y4), (y5, y6) reach exactly that.

Now suppose an unused number z lies between y1 and y2. Then (y1, z) is at most as expensive as (y1, y2). After such exchanges, each pair consists of direct neighbours of the sorted array.

So the problem has a new form: **from the row of n − 1 gaps, choose k gaps, no two of them side by side, with the smallest sum.** Two gaps side by side would share a number.

This is a case for [[a11-1d-dp|dynamic programming]]. It looks like [[nc-house-robber|House Robber]], where no two neighbours may be taken, with the number of choices as an additional part of the state.

#### Algorithm

1. Sort. Let `now[k]` be the cheapest cost of k pairs among the first i numbers.
2. The i-th number stays alone: `last[k]`, the value for i − 1 numbers.
3. Or it is paired with the number before it: `before[k - 1] + gap`, where `before` belongs to i − 2 numbers.
4. Take the smaller value for each k ≤ i/2. Keep only three rows.
5. After the last number, the row contains all answers.

#### Why it is correct

By the argument above, a cheapest pairing of neighbours exists for each k. Its last number is alone or paired with its left neighbour. In both cases the rest is a pairing of the first i − 1 or i − 2 numbers, and it must be a cheapest one, otherwise I could replace it. The table tries both cases. An impossible number of pairs has the value `NONE`, which is too large to win.

#### Dry run

Example 1, sorted `1 2 3 3 4 7 7 9`.

| i | Number | Gap to the left | `now[0..4]` |
|---|---|---|---|
| 2 | 2 | 1 | 0, 1, –, –, – |
| 3 | 3 | 1 | 0, 1, –, –, – |
| 4 | 3 | 0 | 0, 0, 1, –, – |
| 5 | 4 | 1 | 0, 0, 1, –, – |
| 6 | 7 | 3 | 0, 0, 1, 4, – |
| 7 | 7 | 0 | 0, 0, 0, 1, – |
| 8 | 9 | 2 | 0, 0, 0, 1, 6 |

Look at i = 7 and k = 3. Without the new 7, three pairs cost 4. With the pair (7, 7), I add 0 to the value for 5 numbers and 2 pairs, which is 1. So the new value is 1.

#### Java code

```java title="Approach 2: sort, then a table over neighbours (only for small inputs)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;
import java.util.Arrays;

public class Main {
    static final long NONE = Long.MAX_VALUE / 2;            // "impossible", and adding a gap doesn't overflow

    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in);
        int[] x = new int[n];
        for (int i = 0; i < n; i++) x[i] = read(in);
        Arrays.sort(x);
        long[] best = table(x);
        StringBuilder out = new StringBuilder();
        for (int k = 1; k <= n / 2; k++) out.append(best[k]).append(' ');
        System.out.println(out);
    }

    /** result[k] = cheapest way to take k neighbour pairs from the sorted numbers. */
    static long[] table(int[] x) {
        int n = x.length;
        long[] before = new long[n / 2 + 1], last = new long[n / 2 + 1], now = new long[n / 2 + 1];
        Arrays.fill(before, NONE);                          // the first i - 2 numbers
        Arrays.fill(last, NONE);                            // the first i - 1 numbers
        before[0] = last[0] = 0;
        for (int i = 2; i <= n; i++) {
            Arrays.fill(now, NONE);
            now[0] = 0;
            int gap = x[i - 1] - x[i - 2];
            for (int k = 1; k <= i / 2; k++) now[k] = Math.min(last[k], before[k - 1] + gap);
            long[] free = before;                           // the three rows change their roles
            before = last;
            last = now;
            now = free;
        }
        return last;
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

#### Time complexity

**O(n²).** Row i has i/2 entries, so there are about n²/4 steps. For n = 200,000 that is 10^10. By the rough rule of 10^8 simple steps per second, this is far above one second. For n = 20,000 it needed about 0.2 seconds on my laptop.

#### Space complexity

**O(n)**: three rows with n/2 + 1 entries, and the numbers.

#### The bridge to the next approach

> "The table answers a question for each prefix, but I only need the last row. Can I go directly from the answer for k to the answer for k + 1?
>
> For k = 1, I take the smallest gap. For Example 2, that's the 1 in `3 1 3`. For k = 2, this choice is wrong. But it's wrong in a special way: the better choice takes both gaps beside it. Could it also be better to take exactly one of the two neighbours? No, then I'd exchange this neighbour for the smallest gap.
>
> So only one correction is ever needed around the pick: drop it, and take its two neighbours. This changes the cost by l + r − d, and it gives one more pair. That sounds like another gap that I can choose later."

### Approach 3: Take the smallest gap, but allow an exchange (too slow)

#### What I say out loud

> "I take the smallest gap d and add it to the cost. Then I replace d and its neighbours l and r by one entry: l + r − d. Taking this entry later means that I give d back and take l and r. If the smallest gap is at an end of the row, no exchange is possible. Then I remove it together with its only neighbour."

#### Intuition

A greedy method that can take back a decision is often called **greedy with undo** (or regret greedy). The undo is hidden in the data: it is an ordinary entry of the row.

Example 1, sorted `1 2 3 3 4 7 7 9`:

```text
gaps      1   1   0   1   3   0   2        take 0              cost 0
              \   |   /                    1 + 1 - 0 = 2
gaps      1       2       3   0   2        take 0              cost 0
                          \   |   /        3 + 2 - 0 = 5
gaps      1       2           5            take 1 (at the end) cost 1
          \_______/                        remove 1 and 2
gaps                          5            take 5              cost 6
```

Notice the last step. Taking 5 means: give the pair (7, 7) back, and take the gaps 3 and 2. These are the pairs (4, 7) and (7, 9). The number of pairs goes from 3 to 4, and the cost from 1 to 1 + 5 = 6.

Notice also that the new entry has the right neighbours. Its left neighbour touches l and its right neighbour touches r. If the new entry is taken, l and r are used, so these neighbours are blocked. If it isn't taken, only d is used, and they are free.

#### Algorithm

1. Sort and compute the n − 1 gaps.
2. Repeat ⌊n/2⌋ times:
   1. Find the smallest gap d and add it to the cost. Write the cost to the output.
   2. If d has two neighbours l and r, replace the three entries by l + r − d.
   3. Otherwise remove d and its neighbour, if it has one.

#### Why it is correct

Let best(k, row) be the smallest sum of k entries of the row, no two side by side. Let d be a smallest entry of the row.

**Claim: some best choice contains d, or it contains both neighbours of d.** Take any best choice with k ≥ 1 entries.

- It contains neither d nor a neighbour of d. Then exchange any chosen entry for d. That's allowed, because nothing beside d is chosen, and the sum doesn't grow.
- It contains exactly one neighbour of d. Exchange this neighbour for d. The sum doesn't grow. The other neighbour is not chosen, so d fits.
- Otherwise, the claim is true already.

**So the smaller row is enough.** If d has two neighbours, let row' be the row with the entry m = l + r − d instead of l, d, r. Each choice from the claim matches a choice of k − 1 entries of row':

| Choice in the old row | Choice in row' | Sums |
|---|---|---|
| d and k − 1 others | the same k − 1 others, without m | d + sum' |
| l, r and k − 2 others | m and the same k − 2 others | l + r + others = d + m + others |

The rules about neighbours agree in both rows, as shown above. So best(k, row) = d + best(k − 1, row'). If d is at an end, it has at most one neighbour, and the claim says that d itself is in a best choice. Its neighbour is then blocked. Without both, the same equation holds.

**The order is the same for each k.** The new row doesn't depend on k. So the same first pick is right for all k ≥ 1, the same second pick for all k ≥ 2, and so on. After k picks, the cost is best(k). That's why one run gives all answers.

There are always enough entries. A row with s entries allows ⌈s/2⌉ choices. Each pick lowers s by 2, or from 1 to 0. For s = n − 1, this gives ⌊n/2⌋ picks.

#### Dry run

Example 1.

| k | Row of gaps | Smallest | Cost | What happens |
|---|---|---|---|---|
| 1 | 1, 1, 0, 1, 3, 0, 2 | 0 (third) | 0 | 1 + 1 − 0 = 2 replaces three entries |
| 2 | 1, 2, 3, 0, 2 | 0 (fourth) | 0 | 3 + 2 − 0 = 5 replaces three entries |
| 3 | 1, 2, 5 | 1 (first) | 1 | At the left end: remove 1 and 2 |
| 4 | 5 | 5 | 6 | The only entry |

It prints `0 0 1 6`.

#### Java code

```java title="Approach 3: take the smallest gap, with an exchange (only for small inputs)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;
import java.util.Arrays;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in);
        int[] x = new int[n];
        for (int i = 0; i < n; i++) x[i] = read(in);
        Arrays.sort(x);
        int size = n - 1;
        long[] gap = new long[size];
        for (int i = 0; i < size; i++) gap[i] = x[i + 1] - x[i];

        long cost = 0;
        StringBuilder out = new StringBuilder();
        for (int k = 1; k <= n / 2; k++) {
            int i = smallest(gap, size);
            cost += gap[i];
            out.append(cost).append(' ');
            if (i == 0 || i == size - 1) {                  // at an end: the pick is final
                int from = i == 0 ? 0 : Math.max(0, size - 2);
                remove(gap, size, from, Math.min(2, size));
            } else {                                        // one entry for "swap the pick for its neighbours"
                gap[i - 1] = gap[i - 1] + gap[i + 1] - gap[i];
                remove(gap, size, i, 2);
            }
            size -= 2;
        }
        System.out.println(out);
    }

    static int smallest(long[] gap, int size) {
        int at = 0;
        for (int i = 1; i < size; i++) if (gap[i] < gap[at]) at = i;
        return at;
    }

    /** Removes count entries, starting at index from. */
    static void remove(long[] gap, int size, int from, int count) {
        System.arraycopy(gap, from + count, gap, from, size - from - count);
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

#### Time complexity

**O(n²).** Each of the n/2 rounds looks at all entries that are left, together about n²/4, and moves entries in the array. That's again about 10^10 steps for the largest input. For n = 20,000 it took about 0.1 seconds on my laptop.

#### Space complexity

**O(n)** for the gaps.

#### The bridge to the next approach

> "The rule is right now. Only two operations are slow. Finding the smallest entry takes a scan; a heap does this in log n. Removing entries from the array moves everything behind them; in a linked list, I change four links. The heap has one weakness: I can't remove the neighbours from its middle. But I can mark them and skip them when they come out."

### Approach 4: Heap and linked list (recommended)

#### What I say out loud

> "The gaps stay in a doubly linked list, stored in arrays. A heap holds each gap with its index. I poll the smallest one. If it's marked as gone, I skip it. Otherwise I pay it, mark its two neighbours, and reuse its index for the new entry."

#### Intuition

There are two views of the same entries:

```mermaid title="Example 1 after the first pick: the entries 2 and 4 are gone, entry 3 has the new value"
flowchart LR
    W["wall 0"] <--> A["entry 1: 1"]
    A <--> C["entry 3: 2"]
    C <--> E["entry 5: 3"]
    E <--> F["entry 6: 0"]
    F <--> G["entry 7: 2"]
    G <--> V["wall 8"]
```

The [[a4-singly-linked-lists|linked list]] in the picture knows who is beside whom. The [[a7-min-heap|min-heap]] knows who is the smallest. At this moment, the heap still contains the old entries 2 and 4. Nobody looks for them. When one of them comes to the top, the mark `gone` tells me to skip it. This is called **lazy deletion**.

Can an entry with an old value be mistaken for a valid one? The value of index i only changes when i was polled. So its old heap entry has left the heap before the new one goes in. Each index that isn't gone has exactly one heap entry, with the current value.

The indices 0 and n are **walls**. They mark the two ends, so that `prev` and `next` always exist.

#### Algorithm

1. Sort. Entry i (1 ≤ i < n) is the gap between the sorted numbers i − 1 and i. Link the entries, and put all of them into the heap.
2. Repeat ⌊n/2⌋ times:
   1. Poll until the entry i is not gone. Add its gap to the cost and write the cost.
   2. Mark both neighbours `left` and `right` as gone.
   3. If both are real entries: give i the value `gap[left] + gap[right] - gap[i]`, link it to the entries behind them, and add it to the heap.
   4. If one of them is a wall: mark i as gone too, and connect what is left.

I store a heap entry in one `long`: the gap in the high bits, the index in the low 18 bits. Then the usual order of numbers compares the gaps first.

#### Why it is correct

It is the method of Approach 3 with other data structures. The list always holds the current row, and the heap holds each entry of this row once, plus entries that are marked. So the first unmarked entry is a smallest one. The proof there works for any smallest entry, so the order among equal gaps doesn't matter.

A merged value is never negative. All entries are at least d, so l + r − d ≥ d. This also shows that the picks never get smaller: each additional pair costs at least as much as the one before.

**The 30-second version to say to the interviewer:**

> "After sorting, only neighbours are paired, so I choose k gaps that don't touch. Some best choice contains the smallest gap, or both gaps beside it. Otherwise I could swap the smallest one in. So I take the smallest gap d and replace the three entries by l + r − d, which stands for this exchange. The rest is the same problem with k − 1. The heap finds the smallest gap, and the list finds its neighbours."

#### Dry run

Example 1. The list shows `index:gap`.

| k | List | Skipped in the heap | Pick | Neighbours | Cost | New entry |
|---|---|---|---|---|---|---|
| 1 | 1:1 2:1 3:0 4:1 5:3 6:0 7:2 | – | 3, gap 0 | 2 and 4 | 0 | 3:2 |
| 2 | 1:1 3:2 5:3 6:0 7:2 | – | 6, gap 0 | 5 and 7 | 0 | 6:5 |
| 3 | 1:1 3:2 6:5 | – | 1, gap 1 | wall and 3 | 1 | none, 1 is gone |
| 4 | 6:5 | 2, 4, 3, 7, 5 | 6, gap 5 | wall and wall | 6 | none |

In round 4, the heap still holds five entries that are gone. They all come out before the last valid one.

#### Java code

```java title="Approach 4: heap and linked list (recommended)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;
import java.util.Arrays;
import java.util.PriorityQueue;

public class Main {
    static final int BITS = 18;                             // 2^18 = 262,144 is larger than every index

    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in);
        int[] x = new int[n];
        for (int i = 0; i < n; i++) x[i] = read(in);
        Arrays.sort(x);

        long[] gap = new long[n + 1];                       // entries 1..n-1; 0 and n are the walls
        int[] prev = new int[n + 1], next = new int[n + 1];
        boolean[] gone = new boolean[n + 1];
        PriorityQueue<Long> heap = new PriorityQueue<>();   // the gap in the high bits, its index in the low bits
        for (int i = 1; i < n; i++) {
            gap[i] = x[i] - x[i - 1];
            prev[i] = i - 1;
            next[i] = i + 1;
            heap.add(gap[i] << BITS | i);
        }

        long cost = 0;
        StringBuilder out = new StringBuilder();
        for (int k = 1; k <= n / 2; k++) {
            int i = index(heap.poll());
            while (gone[i]) i = index(heap.poll());         // skip entries that were merged or removed
            cost += gap[i];
            out.append(cost).append(' ');

            int left = prev[i], right = next[i];
            gone[left] = gone[right] = true;
            int before = left == 0 ? 0 : prev[left], after = right == n ? n : next[right];
            if (left != 0 && right != n) {                  // one entry for "swap the pick for its neighbours"
                gap[i] = gap[left] + gap[right] - gap[i];
                heap.add(gap[i] << BITS | i);
                prev[i] = before;
                next[i] = after;
                next[before] = prev[after] = i;
            } else {                                        // next to a wall: the pick is final
                gone[i] = true;
                next[before] = after;
                prev[after] = before;
            }
        }
        System.out.println(out);
    }

    static int index(long entry) {
        return (int) (entry & ((1 << BITS) - 1));
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

The shift `gap[i] << BITS` is safe because `gap` is a `long` array. A gap is below 2^30, so the packed number is below 2^48.

#### Time complexity

**O(n log n)** in the worst case. Sorting needs O(n log n). The heap receives n − 1 entries at the start and at most one per round, so fewer than 3n/2 in total. Each one is added once and polled at most once, for O(log n). All other steps of a round are a fixed number of assignments.

For n = 200,000 random numbers, a counted run made 299,987 polls. The whole program took about 0.2 seconds on my laptop with JDK 17.

#### Space complexity

**O(n)**: the arrays for gaps, links and marks, and the heap. `PriorityQueue<Long>` stores objects, so it needs more memory than an array of `long`, but only a few megabytes here.

## 5. Comparison table

n = number of numbers. No approach depends on chance, so expected and worst-case time are the same.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. All pairings | exponential | exponential | O(n) |
| 2. Table over neighbours | O(n²) | O(n²) | O(n) |
| 3. Exchange, with a scan | O(n²) | O(n²) | O(n) |
| 4. Exchange, with heap and list | O(n log n) | O(n log n) | O(n) |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. All pairings | Needs no proof | Only for about 12 numbers | To check the others |
| 2. Table over neighbours | Easy to prove once neighbours are shown to be enough | 10^10 steps for the largest n | For n up to some ten thousand, or if you don't trust the greedy method |
| 3. Exchange, with a scan | Shows the idea in a few lines | Still about n²/4 looks | As a step in the explanation |
| 4. Exchange, with heap and list | Fast, and gives all k in one run | The links need care | The answer in an interview |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 4. Say the table of Approach 2 first. It shows that you understood the structure, and it's a good plan B.

**Is it optimal?** In the worst case, a correct program must look at essentially all numbers and print n/2 answers, so Ω(n) is a lower bound. Approach 4 is a log factor above it. I don't know a faster method for general numbers than sorting first.

**When another one is better in practice:** if only one fixed small k is needed, the table with k columns takes O(n · k) and is hard to get wrong.

**Where to stop:** after Approach 4. If time is short, write Approach 3 and say how the heap and the list would replace the scan and the array.

## 7. Interview script: code it and test it

### What I say while coding

> "I use 1 to n − 1 for the gaps. Then 0 and n are free, and I use them as walls. Without walls, I'd need checks for missing neighbours everywhere."

> "I read `prev[left]` and `next[right]` before I change any link. The case of a wall needs care, because a wall has nothing behind it."

> "Both neighbours are marked in every case. Even at an end, the one real neighbour must go, since it shares a number with my pick."

> "The merged entry keeps the index of the pick. That's safe, because its old heap entry was polled a moment ago."

### Testing out loud

**A normal case, Example 1:** the picks are the gaps 0, 0, 1 and the merged 5. The costs are 0, 0, 1, 6. Correct.

**The exchange, `5 1 8 4`:** the gaps are 3, 1, 3. The pick is 1. The new entry is 3 + 3 − 1 = 5, with walls on both sides. The second pick makes 6. It prints `1 6`. Correct.

**The smallest input, `1 2`:** one entry between two walls. It prints `1`. Correct.

**An odd number, `1 4 2`:** the gaps are 1 and 2. The first pick is entry 1 at the left wall, and entry 2 is marked. It prints `1`. Correct.

**All equal, `5 5 5 5 5`:** the gaps are 0, 0, 0, 0. The first pick is entry 1, which removes entry 2. The second pick is entry 3. It prints `0 0`. Correct.

**All gaps equal, `30 10 20 40`:** entry 1 is picked with cost 10, and entry 2 goes with it. Entry 3 is picked next. It prints `10 20`. Correct.

**The largest difference, `1 1000000000`:** it prints `999999999`. Correct.

**A small gap in the middle, `1 1000000000 500000000 500000001`:** the gaps are 499999999, 1, 499999999. After the pick 1, the new entry is 999999997. It prints `1 999999998`. Correct.

**Official tests:** all programs pass the three stored CSES tests, except that Approach 1 is too slow for the third one with 20 numbers. I also compared the programs with a check over all subsets on 2,500 random small inputs, and Approach 4 with a second fast method up to n = 200,000.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 3 min | Any two numbers, exactly k pairs, all k |
| Neighbours are enough | 6 min | Sort, crossing argument, new form with gaps |
| Table | 5 min | Transition, and why n²/4 is too much |
| Exchange idea | 9 min | `3 1 3`, the claim, the merged entry, the ends |
| Code | 12 min | Links, heap, marks |
| Test | 5 min | Examples 1 and 2, n = 2 |
| Challenges and follow-ups | 5 min | Proof, printing the pairs |

**Where the time should go:** into the exchange. If you can explain what the entry l + r − d stands for, the code follows from it.

**If you get stuck:**

1. Write the table. It is a correct answer for smaller inputs, and you can say what makes it slow.
2. Compare the best choices for k = 1, 2, 3 on a row such as `3 1 3 2 4`. Look at what changes from one k to the next.
3. If the links confuse you, write the version with an array first.

## 9. Interviewer challenges

### About the proof

#### Why can't the best choice contain exactly one neighbour of the smallest gap?

**What they are testing:** whether you know the heart of the proof, or only remember the trick.

**How to reason:** compare this choice with the one that uses the smallest gap instead.

**What I say:** "It can, but then there is another choice that is at least as good. Say l is chosen, and d and r are not. I drop l and take d. Now d has no chosen neighbour, because l is out and r wasn't chosen. The sum changes by d − l, which is at most 0. So I never need to consider this case."

**Nuance:** the claim is about some best choice, not about all of them. With equal gaps, a best choice may contain only l. The cost is the same.

#### Why is the answer for k ready after k picks? You decided the first pick without knowing k.

**What they are testing:** whether you see that a proof for one k is not enough.

**How to reason:** look at what the first step depends on.

**What I say:** "The claim holds for each k ≥ 1 with the same smallest gap d. And the new row is the same for each k. So best(k) = d + best of the new row with k − 1, for all k at once. By repeating it, the first k picks belong to every larger answer. What changes with k is only the meaning of the picks: a later pick can exchange an earlier one."

**Nuance:** the chosen pairs for k + 1 don't contain the pairs for k in general. Only the picks do. Example 2 shows it.

### About the code

#### Your heap contains deleted entries. Doesn't that hurt the running time?

**What they are testing:** whether you count over the whole run, and not per step.

**How to reason:** each poll removes an entry forever. How many entries are ever added?

**What I say:** "One round can skip many entries. In Example 1, the last round skips five. But fewer than 3n/2 entries are ever added, and each is polled at most once. So the total is O(n log n)."

**Nuance:** a `TreeSet` with entries of gap and index allows real removal. Then no marks are needed, but two more removals per round are.

#### What if your merged value were wrong for an entry that is already merged?

**What they are testing:** whether you believe that merging works more than once.

**How to reason:** say what an entry stands for after several merges.

**What I say:** "The proof never asks where the numbers in the row come from. After a merge, I have a shorter row with the same rule: no two side by side. So the same step is allowed again. An entry that was merged several times stands for a longer stretch of gaps. Taking it exchanges the gaps chosen inside this stretch for the ones in between."

**Nuance:** the stretch always has an odd number of gaps. The chosen ones are at the second, fourth, … place before the exchange, and at the first, third, … place after it.

## 10. Follow-up questions the interviewer might ask

**"Print the pairs for one given k, not only the cost."**
Store for each entry the first and the last original gap of its stretch. Stop after k picks. For each entry that was picked last in its stretch, choose the first, third, … gap of the stretch. O(n log n) time, O(n) space.

**"Only one k is needed, and n is 10^6."**
The method still works, but there is another way: give each pair a fixed bonus, and choose any number of gaps with a table of O(n). A larger bonus gives more pairs. Binary search for the bonus that gives k pairs. It works because each additional pair costs at least as much as the one before. O(n log V) after sorting, where V is the range of the values, and O(1) extra space for the table.

**"Find the largest cost of k pairs instead."**
Sort and pair the smallest number with the largest one, the second smallest with the second largest, and so on. The cost for k is the sum of the k largest numbers minus the sum of the k smallest. O(n log n) time for all k.

**"The gaps form a circle."**
Then there are no walls, and the first and last gap are neighbours. The same exchange argument works as long as the pick has two different neighbours. Rows with at most three entries are handled directly. O(n log n) time, O(n) space.

**"The numbers arrive one after the other, and I want the answers for all numbers so far."**
A new number splits one gap into two, and the merges can change everywhere. I'd recompute, which is O(n log n) per number. For small k, the best k pairs only need the smallest gaps: at most 3k − 2 of them, because each chosen gap blocks at most two others.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Taking the smallest gaps without an exchange.** For the sorted numbers `1 4 5 8 108 158`, this gives 1 and then 51. The right answer for two pairs is 6 (verified). For three pairs, no gap is left, although 56 is possible.
- **Pairing in the order of the input.** The order has no meaning. Sort first.
- **Merging at the ends too.** A gap at the end has only one neighbour. An exchange would need two.
- **Thinking that the best pairs for k are part of the best pairs for k + 1.** Example 2 disproves it.

### Implementation mistakes

> [!MISTAKE] Leaving the only neighbour of an end gap in the list
> The pick and its neighbour share a number. For `1 2 4 7`, such a program prints `1 3` instead of `1 4`: it uses the number 2 twice (verified).

- **Forgetting to skip entries that are gone.** Then a blocked gap is taken. Example 1 prints `0 0 1 2` instead of `0 0 1 6` (verified).
- **Adding l + r instead of l + r − d.** The cost of d was paid already. Example 2 prints `1 7` instead of `1 6` (verified).
- **Shifting an `int`.** With `int[] gap`, the expression `gap[i] << 18` overflows before it becomes a `long`. For `1 1000000000 500000000 500000001`, the program prints `499999999 999999998` instead of `1 999999998` (verified). Small numbers hide this bug.
- **Forgetting to sort.** Example 2 prints `-4 -8` (verified).

## 12. Pattern recognition

**The pattern:** choose k things that must not touch, with the best total, for all k. Take the best one, and leave an entry that stands for "exchange it for its two neighbours".

**Signals in the problem statement:**

- "For each k" or "exactly k", with a large n and k.
- A choice blocks its direct neighbours, and nothing else.
- The simple greedy choice is wrong by one local exchange.
- A table over n and k is easy but too large.

**Related problems in this list:**

- [[nc-house-robber|House Robber]]: choose places that don't touch, without counting them.
- [[cses-stick-divisions|Stick Divisions]]: also joins small entries with a heap.
- [[cses-programmers-and-artists|Programmers and Artists]]: a greedy choice for two groups that may be exchanged later.
- [[nc-ipo|IPO]]: k picks in a row, each one the best at its moment.
- [[cses-subarray-squares|Subarray Squares]]: another problem with exactly k parts, solved by a faster table.

**Takeaway:** if a greedy choice can be wrong in only one way, add this way as a new option and stay greedy.

## 13. 60-second revision card

**Key insight:** sort. Choose k gaps that don't touch. Some best choice contains the smallest gap d, or both of its neighbours l and r. So take d and replace the three entries by l + r − d.

**Invariant:** after k picks, the cost is the answer for k, and the list is the row for all further picks.

**Complexity:** O(n log n) time, O(n) space, for all k together.

**Code skeleton:**

```java title="Minimum Cost Pairs with heap and linked list"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;
import java.util.Arrays;
import java.util.PriorityQueue;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        in.nextToken();
        int n = (int) in.nval;
        int[] x = new int[n], prev = new int[n + 1], next = new int[n + 1];
        for (int i = 0; i < n; i++) {
            in.nextToken();
            x[i] = (int) in.nval;
        }
        Arrays.sort(x);
        long[] gap = new long[n + 1];
        boolean[] gone = new boolean[n + 1];
        PriorityQueue<long[]> heap = new PriorityQueue<>((p, q) -> Long.compare(p[0], q[0]));
        for (int i = 0; i <= n; i++) {
            gap[i] = i == 0 || i == n ? 1L << 40 : x[i] - x[i - 1];     // a wall is a very large gap
            prev[i] = Math.max(0, i - 1);
            next[i] = Math.min(n, i + 1);
            heap.add(new long[] {gap[i], i});
        }
        long cost = 0;
        StringBuilder out = new StringBuilder();
        for (int k = 1; k <= n / 2; k++) {
            int i = (int) heap.poll()[1];
            while (gone[i]) i = (int) heap.poll()[1];
            cost += gap[i];
            out.append(cost).append(' ');
            int left = prev[i], right = next[i];
            gap[i] = gap[left] + gap[right] - gap[i];
            heap.add(new long[] {gap[i], i});
            gone[left] = gone[right] = true;
            prev[i] = prev[left];
            next[i] = next[right];
            next[prev[i]] = i;
            prev[next[i]] = i;
        }
        System.out.println(out);
    }
}
```

The skeleton uses a trick to save the special case at the ends: a wall is a gap of size 2^40. An entry merged with a wall is at least as large, so it becomes a new wall. It is never picked, because k gaps without a wall always exist for k ≤ n/2, and they cost less than 10^9.

**Main traps:**

- Mark both neighbours, also at an end.
- Skip entries that are gone.
- Subtract d in the merged value.
- Shift only a `long`.

**What to say in one breath:** "I sort and look at the gaps. Pairs are neighbours, so I choose gaps that don't touch. I take the smallest gap and put l + r − d in place of the three entries, which means I may exchange it later. A heap finds the smallest entry, a linked list finds the neighbours, and after k picks the cost is the answer for k. n log n for all k."
