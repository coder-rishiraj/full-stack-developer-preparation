---
problemId: cses-nested-ranges-check
title: Nested Ranges Check
source: cses
sourceUrl: https://cses.fi/problemset/task/2168
difficulty: medium
patterns: [sorting-searching, intervals, prefix-maximum]
relatedLessons: [a2-intervals, a3-comparator-sorting, a2-prefix-suffix, a10-sorting-greedy, a2-sorting-based]
companies: []
timeToSolve: 25
---

## 1. Problem restatement

You are given n ranges `[x, y]`. A range `[a, b]` **contains** a range `[c, d]` if `a ≤ c` and `d ≤ b`. Equal ends are allowed.

Answer two yes/no questions for every range, with 1 for yes and 0 for no:

- Does it contain at least one other range?
- Is it contained in at least one other range?

Print the answers to the first question on one line and the answers to the second question on the next line. Both lines follow the order of the input.

**Example 1** (the CSES example)

- Input: `4` / `1 6` / `2 4` / `4 8` / `3 6`
- Output: `1 0 0 0` / `0 1 0 1`
- Why: `[1, 6]` contains `[2, 4]`, and it also contains `[3, 6]`, although both end at 6. `[4, 8]` reaches further right than all others, but it starts too late to contain any of them.

**Example 2** (an extra example)

- Input: `5` / `4 9` / `1 6` / `2 4` / `4 7` / `3 6`
- Output: `1 1 0 0 0` / `0 0 1 1 1`
- Why: `[4, 9]` contains `[4, 7]`, which starts at the same point. `[1, 6]` contains `[2, 4]` and `[3, 6]`.

**What the problem statement guarantees**

- 1 ≤ n ≤ 2 · 10^5.
- 1 ≤ x < y ≤ 10^9.
- No range appears twice.

## 2. Practice first: try it before reading on

If you have not solved this problem yet, stop here and try it. Everything below this section stays hidden until you ask for it.

**How to practise**

1. Set a timer for 25 minutes and talk out loud.
2. Draw the five ranges of Example 2 as bars under each other. For each bar, find a bar that contains it.
3. Write the version that you are sure of. Say what it costs for n = 2 · 10^5.
4. Containment is two conditions. Ask yourself how you could make one of them true without testing it.
5. Test your idea on two ranges that start at the same point, in both input orders.

> [!HINT] Hint 1: a small nudge
> `a ≤ c` and `d ≤ b` are about two different ends. If you look at the ranges in a well-chosen order, one of the two conditions holds automatically for everything you have already seen.

> [!HINT] Hint 2: the kind of tool you need
> Sort by the left end. Then every earlier range starts no later than the current one, and only the right ends matter. You ask "does any earlier range reach at least this far?" One number is enough to answer that.

> [!HINT] Hint 3: almost the whole plan
> Sort by left end ascending, and on equal left ends put the longer range first. Go from left to right and keep the largest right end so far: if it is at least the current right end, the current range is contained. Go from right to left and keep the smallest right end so far: if it is at most the current right end, the current range contains another one. Store the answers under the original numbers.

**Check yourself before revealing the walkthrough**

- [ ] My program prints the two lines of both examples
- [ ] For `1 4` and `1 6` I get `0 1` / `1 0`, and for the other input order `1 0` / `0 1`
- [ ] For `3 6` and `1 6` I get `0 1` / `1 0`
- [ ] The answers are in the order of the input, not in the order of my sorting
- [ ] I can say why one number per direction is enough

## 3. Interview script: understand the problem (≈4 min)

**Me:** For each range I say whether it contains another one, and whether another one contains it. Those are two separate answers. Can both be 1 for the same range?

**Interviewer:** Yes. Think of the middle one of three ranges inside each other.

**Me:** Right. Now the borders. Does `[1, 6]` contain `[3, 6]`, although they end at the same point?

**Interviewer:** Yes. The definition uses `≤` on both sides.

**Me:** Then the same must hold for equal left ends: `[4, 9]` contains `[4, 7]`. What if two ranges are completely equal? By the definition each would contain the other.

**Interviewer:** That doesn't occur. No range appears twice.

**Me:** Good, that removes the only case in which two ranges contain each other. Is the input sorted?

**Interviewer:** No. And the output has to follow the input order.

**Me:** So if I sort, I have to remember where each range came from. Let me do an example by hand, with a shared left end and a shared right end: `[4, 9]`, `[1, 6]`, `[2, 4]`, `[4, 7]`, `[3, 6]`.

```text
position    1  2  3  4  5  6  7  8  9
[4, 9]               [==============]
[1, 6]      [==============]
[2, 4]         [=====]
[4, 7]               [========]
[3, 6]            [========]
```

**Me:** `[4, 9]` contains `[4, 7]`. `[1, 6]` contains `[2, 4]` and `[3, 6]`. `[4, 7]` is not inside `[1, 6]`, because it sticks out on the right. So the first line is `1 1 0 0 0` and the second line is `0 0 1 1 1`.

**Interviewer:** Correct. How large is the input?

**Me:** Up to 2 · 10^5 ranges in one second. Comparing all pairs is about 4 · 10^10 tests, so I'll need something better than that.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| 1 ≤ n ≤ 2 · 10^5, time limit 1 s | O(n²) is about 4 · 10^10 tests, far too slow. O(n log n) is about 3.5 · 10^6 steps. |
| 1 ≤ x < y ≤ 10^9 | All values fit in an `int`. An array with one entry per position would need 10^9 entries, so I work with the ranges and not with the positions. |
| Containment uses `≤` on both sides | Shared ends count. My comparisons need `>=` and `<=`, and equal left ends need care. |
| No range appears twice | Two different ranges never contain each other. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| A range can have a 1 in both lines | I keep two answer arrays. One "status" per range is not enough. |
| The input is in no particular order | I have to create an order myself. |
| The output follows the input order | I sort indices and store each answer under the original index. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| A space after the last number of a line is accepted | CSES compares the numbers. The official output files also end their lines with a space. |

### Edge cases I will keep in mind

- One range: `3 8`. There is no other range, so both answers are 0.
- The same left end: `1 4` and `1 6`, in this order, so that the shorter one comes first in the input.
- The same right end: `3 6` and `1 6`.
- Overlapping, but nothing is nested: `1 3`, `2 4`, `3 5`.
- All inside each other: `1 9`, `2 8`, `3 7`. The middle one gets two 1s.
- The largest values: `1 1000000000`, `999999999 1000000000`, `1 2`.

## 4. Think out loud: from first idea to best solution

> "The definition gives a check of all pairs, O(n²). It tests two conditions per pair. If I sort by the left end, one of them holds for free, and only the right ends are left to compare. Searching the right ends one by one is still quadratic in the worst case. But I only ask whether *some* earlier right end is large enough, and for that the largest one is sufficient. So: sort, then one pass in each direction."

### Approach 1: Compare all pairs (too slow)

#### What I say out loud

> "I follow the definition. For every ordered pair (i, j) of different ranges I test whether i contains j. If so, i gets a 1 in the first line and j gets a 1 in the second line. It's slow, but it is correct by inspection, so I can test the others against it."

#### Intuition

One containment answers two questions at the same time: one range contains, the other one is contained. So a single test per ordered pair fills both arrays.

#### Algorithm

1. Read all ranges.
2. For every i and every j ≠ i: if `left[i] ≤ left[j]` and `right[j] ≤ right[i]`, set `contains[i] = 1` and `contained[j] = 1`.
3. Print both arrays.

#### Why it is correct

A 1 is only written when the definition holds for two different ranges. And every ordered pair is tested, so no containment is missed.

The test `i != j` matters. A range fulfils both conditions for itself, so without the test every answer would be 1.

#### Dry run

Example 2. The ranges are numbered 0 to 4 in input order. One row per i, after the inner loop:

| i | Range | Contains | contains after | contained after |
|---|---|---|---|---|
| 0 | `[4, 9]` | range 3, `[4, 7]` | 1 0 0 0 0 | 0 0 0 1 0 |
| 1 | `[1, 6]` | range 2, `[2, 4]`, and range 4, `[3, 6]` | 1 1 0 0 0 | 0 0 1 1 1 |
| 2 | `[2, 4]` | none | 1 1 0 0 0 | 0 0 1 1 1 |
| 3 | `[4, 7]` | none | 1 1 0 0 0 | 0 0 1 1 1 |
| 4 | `[3, 6]` | none | 1 1 0 0 0 | 0 0 1 1 1 |

That took 5 · 4 = 20 tests, and three of them found something.

#### Java code

The input has up to 4 · 10^5 numbers after the first one. `Scanner` is slow for that many, so all programs on this page read with a `StreamTokenizer`. It returns numbers as `double`, which is exact for values up to 10^9. The output is collected in a `StringBuilder` and printed once.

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
                    contains[i] = 1;
                    contained[j] = 1;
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

**O(n²)**: n · (n − 1) ordered pairs with one test each. For n = 2 · 10^5 that is about 4 · 10^10 tests. With the rough guide of 10^8 simple operations per second, that is several minutes. The limit is one second.

#### Space complexity

**O(n)** for the ranges and the two answer arrays. Beyond them, a few variables.

#### The bridge to the next approach

> "Each test asks two things: does i start no later, and does it end no earlier? I look for an order in which one of the two answers is known in advance. If I sort by the left end, every range before me starts no later than I do. Then, for the question 'who contains me?', I only have to look at the earlier ranges, and only at their right ends."

### Approach 2: Sort by left end, search the neighbours (too slow)

#### What I say out loud

> "I sort the indices by left end. If two ranges start at the same point, the longer one goes first. Now a range can only be contained in an earlier one, and it can only contain later ones. For each range I walk to the left until I find a right end that is large enough, and to the right until I find one that is small enough. I can stop at the first hit. In the worst case there is no hit, and then it's quadratic."

#### Intuition

After sorting, position in the list replaces the test of the left ends. For Example 2:

```text
position    1  2  3  4  5  6  7  8  9
[1, 6]      [==============]
[2, 4]         [=====]
[3, 6]            [========]
[4, 9]               [==============]
[4, 7]               [========]
```

Notice the left ends: they only move to the right from top to bottom. So a bar that contains `[3, 6]` must be above it, or start at the same point.

**The same left end.** `[4, 9]` and `[4, 7]` both start at 4. The left ends say nothing about which of them can contain the other. The right ends do: only the longer one can contain the shorter one. So the longer one has to come first. This rule is called a **tie-break**.

#### Algorithm

1. Sort the indices by left end ascending. On equal left ends, sort by right end descending.
2. For every place k in this order:
   - go through the earlier places. If one has a right end ≥ the current one, the current range is contained.
   - go through the later places. If one has a right end ≤ the current one, the current range contains it.
3. Store the answers under the original index, and print them.

#### Why it is correct

**Claim:** if range P contains range Q, then P stands before Q in the sorted order.

- P contains Q, so `left[P] ≤ left[Q]`. If it is smaller, P comes first.
- If the left ends are equal, then `right[P] ≥ right[Q]`. The right ends can't be equal too, because no range appears twice. So P is longer, and the tie-break puts it first.

**The other way round:** if P stands before Q and `right[P] ≥ right[Q]`, then P contains Q, since the order guarantees `left[P] ≤ left[Q]`.

Together: "contained in another range" means exactly "some earlier right end is at least as large". And "contains another range" means exactly "some later right end is at most as large". Those are the two searches.

#### Dry run

Example 2, sorted. The searches go outwards from the current place and stop at the first hit.

| k | Range | Earlier right ends, nearest first | Contained? | Later right ends, nearest first | Contains? |
|---|---|---|---|---|---|
| 0 | `[1, 6]` | none | 0 | 4 ≤ 6, hit | 1 |
| 1 | `[2, 4]` | 6 ≥ 4, hit | 1 | 6, 9, 7: all larger than 4 | 0 |
| 2 | `[3, 6]` | 4 is too small, 6 ≥ 6, hit | 1 | 9, 7: both larger than 6 | 0 |
| 3 | `[4, 9]` | 6, 4, 6: all smaller than 9 | 0 | 7 ≤ 9, hit | 1 |
| 4 | `[4, 7]` | 9 ≥ 7, hit | 1 | none | 0 |

Back in input order that is `1 1 0 0 0` and `0 0 1 1 1`. It took 14 comparisons of right ends, and most of them belong to the answers 0: a "no" needs a complete search.

#### Java code

```java title="Approach 2: sort by left end, search the neighbours (only for small n)"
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
        for (int k = 0; k < n; k++) {
            int i = order[k];
            if (earlierReaches(order, right, k)) contained[i] = 1;
            if (laterFits(order, right, k)) contains[i] = 1;
        }
        StringBuilder out = new StringBuilder();
        append(out, contains);
        append(out, contained);
        System.out.print(out);
    }

    /** Whether a range before place k ends at the same point or further right. */
    static boolean earlierReaches(Integer[] order, int[] right, int k) {
        for (int p = k - 1; p >= 0; p--) {
            if (right[order[p]] >= right[order[k]]) return true;
        }
        return false;
    }

    /** Whether a range after place k ends at the same point or further left. */
    static boolean laterFits(Integer[] order, int[] right, int k) {
        for (int p = k + 1; p < order.length; p++) {
            if (right[order[p]] <= right[order[k]]) return true;
        }
        return false;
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

**O(n log n)** for sorting, plus the searches. In the worst case, nothing is nested and no search ends early. An example are the "stairs" `[1, 4]`, `[2, 5]`, `[3, 6]`, …, where each range starts and ends one step later. Then every range is compared with all others, n · (n − 1) comparisons, about 4 · 10^10 for the largest n. So the worst case is **O(n²)**.

If many ranges are nested, the searches often end after a few steps. But the input decides that, not I.

#### Space complexity

**O(n)** for the array of sorted indices and the answers. `Arrays.sort` on objects uses up to about n/2 more references as a buffer. That is how current JDKs implement it, not a promise of the API.

#### The bridge to the next approach

> "What do I really learn from the earlier ranges? I ask whether at least one right end is ≥ mine. I don't need to know which one. If any of them is large enough, then the largest one is. So I can replace the whole search by one number: the largest right end so far. When I move one place further, updating it takes one comparison. The other question is the mirror image: is any later right end ≤ mine? For that I keep the smallest one, coming from the right."

### Approach 3: Sort, then the largest and the smallest right end (recommended)

#### What I say out loud

> "Same order: left end ascending, longer first on a tie. One pass from left to right carries the largest right end so far. If it's at least my right end, I'm contained in something. One pass from right to left carries the smallest right end so far. If it's at most mine, I contain something. After the sort that's 2n steps."

#### Intuition

Think of the earlier ranges as people who all started before you. Did one of them get at least as far as you? You only have to ask the one who got the furthest.

A largest value over everything to the left of a position is called a **prefix maximum**. A smallest value over everything to the right is a **suffix minimum**. (See [[a2-prefix-suffix|Prefix and Suffix]].) Here neither needs an array: each pass uses only the current value, so one variable is enough.

```text
sorted range       [1, 6]   [2, 4]   [3, 6]   [4, 9]   [4, 7]
right end             6        4        6        9        7

largest before      none       6        6        6        9
  >= right end?      no       yes      yes       no      yes     contained

smallest after        4        6        7        7      none
  <= right end?      yes       no       no      yes       no     contains
```

Notice that each cell of "largest before" comes from the cell to its left and one right end. Nothing is searched.

#### Algorithm

1. Sort the indices by left end ascending, on equal left ends by right end descending.
2. `largest` = nothing yet. For each range from left to right:
   - if `largest ≥ right`, then `contained = 1`;
   - `largest = max(largest, right)`.
3. `smallest` = nothing yet. For each range from right to left:
   - if `smallest ≤ right`, then `contains = 1`;
   - `smallest = min(smallest, right)`.
4. Print both arrays in input order.

The comparison comes before the update. Otherwise every range would be compared with itself.

#### Why it is correct

**Invariant of the first pass:** when range Q is processed, `largest` is the largest right end among all ranges before Q in the sorted order.

- **A 1 is right.** If `largest ≥ right[Q]`, some earlier range P has that right end. P starts no later than Q, because of the order. So P contains Q.
- **A 1 is never missed.** If P contains Q, then P stands before Q. That was the claim in Approach 2, and it needs the tie-break. So `largest ≥ right[P] ≥ right[Q]`, and Q gets its 1.

The second pass is the mirror image: `smallest` is the smallest right end among all ranges after the current one. A range contains something exactly if a later range ends no further right.

**The 20-second version to say to the interviewer:**

> "After sorting by left end, with the longer range first on ties, a container always stands before what it contains. So a range is contained exactly if some earlier right end is at least its own, and the largest earlier right end tells me that. In the other direction, a range contains something exactly if the smallest later right end is at most its own. Sorting is O(n log n), and the two passes are linear."

#### Dry run

Example 2. First pass, from left to right:

| Range | largest before | largest ≥ right end? | contained | largest after |
|---|---|---|---|---|
| `[1, 6]` | none | no | 0 | 6 |
| `[2, 4]` | 6 | 6 ≥ 4, yes: `[1, 6]` reaches further | 1 | 6 |
| `[3, 6]` | 6 | 6 ≥ 6, yes: equal ends count | 1 | 6 |
| `[4, 9]` | 6 | no, nobody got to 9 | 0 | 9 |
| `[4, 7]` | 9 | 9 ≥ 7, yes: the tie-break put `[4, 9]` first | 1 | 9 |

Second pass, from right to left:

| Range | smallest before | smallest ≤ right end? | contains | smallest after |
|---|---|---|---|---|
| `[4, 7]` | none | no | 0 | 7 |
| `[4, 9]` | 7 | 7 ≤ 9, yes | 1 | 7 |
| `[3, 6]` | 7 | no | 0 | 6 |
| `[2, 4]` | 6 | no | 0 | 4 |
| `[1, 6]` | 4 | 4 ≤ 6, yes | 1 | 4 |

"None" is `Integer.MIN_VALUE` in the first pass and `Integer.MAX_VALUE` in the second one. No right end can pass the comparison with them. The output is `1 1 0 0 0` / `0 0 1 1 1`.

#### Java code

```java title="Approach 3: sort, then the largest and the smallest right end (recommended)"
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
        int largest = Integer.MIN_VALUE;         // largest right end among the earlier ranges
        for (int k = 0; k < n; k++) {
            int i = order[k];
            if (largest >= right[i]) contained[i] = 1;
            largest = Math.max(largest, right[i]);
        }
        int smallest = Integer.MAX_VALUE;        // smallest right end among the later ranges
        for (int k = n - 1; k >= 0; k--) {
            int i = order[k];
            if (smallest <= right[i]) contains[i] = 1;
            smallest = Math.min(smallest, right[i]);
        }
        StringBuilder out = new StringBuilder();
        append(out, contains);
        append(out, contained);
        System.out.print(out);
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

**O(n log n)**, all of it from sorting. The two passes take n steps each. For n = 2 · 10^5, log₂ n is about 18, so sorting needs roughly 3.5 · 10^6 comparisons. That fits into one second.

#### Space complexity

**O(n)** for the sorted indices, the sort's buffer and the answers. The passes themselves need one variable each.

## 5. Comparison table

n = number of ranges. Nothing depends on chance, so expected and worst-case time differ only where the input can be kind. "Expected" for Approach 2 is also quadratic, because a judge's input can contain few nested ranges.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Compare all pairs | O(n²) | O(n²) | O(n) |
| 2. Sort by left end, search the neighbours | O(n²), less if many ranges are nested | O(n²) | O(n) |
| 3. Sort, then the largest and the smallest right end | O(n log n) | O(n log n) | O(n) |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Compare all pairs | It is the definition; needs no order and no tie-break | 4 · 10^10 tests at the limit | To test the others on small inputs |
| 2. Sort by left end, search the neighbours | One condition per comparison; can also name a container | A "no" needs a complete search | As a step in the explanation |
| 3. Sort, then the largest and the smallest right end | Two short loops after the sort | Wrong without the tie-break | The answer |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 3. State the sorted order together with its tie-break first, then the two passes.

**Is it optimal?** The passes are linear, and printing 2n answers takes that long anyway. Only the sort costs more. With comparisons, sorting needs on the order of n log n steps in the worst case. I know no way around some kind of ordering here. A radix sort, which sorts fixed-size numbers digit by digit, would make it about linear. For n = 2 · 10^5 that gains little.

**When something else is better in practice:** `Integer[]` with a comparator creates objects. Here is a variant without them. Pack each range into one `long`, `left · 2^30 + (2^30 − 1 − right)`, and sort a `long[]`. This order already contains the tie-break. The indices are lost, but no range appears twice, so a binary search finds the place of each range again. I would mention this and not write it.

**When to stop:** when both kinds of ties are tested. The time is no longer the problem.

## 7. Interview script: code it and test it

### What I say while coding

> "I read the ends into two arrays, `left` and `right`. Then I sort an array of indices, because the output follows the input order. It has to be `Integer[]`, since `Arrays.sort` takes a comparator only for objects."

> "The comparator is the heart of the solution. Left end ascending. If the left ends are equal, I compare `right[b]` with `right[a]`, in swapped order, so the longer range comes first. I use `Integer.compare`."

> "In the first pass I compare first and update afterwards. `largest` starts at `Integer.MIN_VALUE`, so the first range is never contained. The comparison is `>=`, because equal right ends count."

> "The second pass is the same from the other side, with the minimum. And I write to `contained[i]` with `i = order[k]`, the original number, not to `contained[k]`."

### Testing out loud

**Normal case:** Example 2, as in the tables above. `1 1 0 0 0` / `0 0 1 1 1`. Correct.

**One range:** `3 8`. `largest` and `smallest` have only their start values, so both answers are 0. Correct.

**The same left end:** `1 4`, `1 6`. The tie-break gives the order `[1, 6]`, `[1, 4]`. First pass: `[1, 4]` sees `largest` = 6, so it is contained. Second pass: `[1, 6]` sees `smallest` = 4, so it contains something. In input order: `0 1` / `1 0`. Correct.

**The same right end:** `3 6`, `1 6`. The order is `[1, 6]`, `[3, 6]`. Then 6 ≥ 6 in the first pass and 6 ≤ 6 in the second. The output is `0 1` / `1 0`. Correct.

**Nothing nested:** `1 3`, `2 4`, `3 5`. First pass: `largest` is none, 3, 4 against the right ends 3, 4, 5. Always smaller. Second pass: `smallest` is none, 5, 4 against 5, 4, 3. Always larger. All answers are 0. Correct.

**All inside each other:** `1 9`, `2 8`, `3 7`. First pass: `largest` is none, 9, 9, so the answers are 0, 1, 1. Second pass: `smallest` is none, 7, 7 for the ranges from last to first, so the answers in input order are 1, 1, 0. The middle range has two 1s. Correct.

**The largest values:** `1 1000000000`, `999999999 1000000000`, `1 2`. The order is `[1, 10^9]`, `[1, 2]`, `[999999999, 10^9]`. Both short ranges see `largest` = 10^9 and are contained. Only the long range contains something, since `smallest` is 2 when its turn comes. The output is `1 0 0` / `0 1 1`. Correct.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 4 min | Equal ends, equal ranges, input order |
| Example by hand | 4 min | A drawing with one shared left end and one shared right end |
| Slow version in words | 2 min | All pairs, 4 · 10^10 tests |
| Improve | 6 min | Sort, one condition disappears, one number replaces the search |
| Code | 9 min | Comparator, two passes, output |
| Trace | 6 min | Both ties, the middle of three nested ranges |
| Challenges and follow-ups | the rest, about 14 min | Tie-break, counting, ranges that arrive over time |

**Where the time should go:** the order and its tie-break. The passes are four lines each, and they are only right if the order is.

**If you get stuck:**

1. Solve one half only: "is this range contained in another one?" The other half is a mirror image.
2. Pretend that all left ends are different. Get the idea working, and ask afterwards what changes for equal left ends.
3. If you mix up maximum and minimum, say the question as a sentence: "Did anybody before me get at least as far?" At least as far means the furthest one counts, so it is the maximum.

## 9. Interviewer challenges

### About correctness

#### What exactly goes wrong without the tie-break?

**What they are testing:** whether you can point at the step of the proof that needs it.

**How to reason:** take two ranges with the same left end, the shorter one first, and run both passes.

**What I say:** "The proof says that a container stands before what it contains. With equal left ends that's only true if the longer range comes first. Take `1 4` and `1 6`, and sort by the left end only. The order stays `[1, 4]`, `[1, 6]`. When `[1, 6]` is processed in the first pass, 4 is too small. In the second pass, `[1, 4]` sees a 6. That's too large. The program prints only zeros, and the right answer is `0 1` / `1 0`."

**Nuance:** if the input happens to have the longer range first, the mistake stays hidden. Java's sort for objects is stable, so it keeps the input order of equal elements. Both examples in section 1 still pass, which makes this mistake easy to miss.

#### You keep only one number. Don't you lose the information about the other ranges?

**What they are testing:** whether you can justify forgetting something.

**How to reason:** ask what the question needs. It is an "is there any" question about a comparison.

**What I say:** "I lose information, but none that I need. The question is whether any earlier right end is at least mine. If one is, then the maximum is too, and the maximum belongs to a real range. If the maximum is too small, all are too small. So the maximum answers exactly this question."

**Nuance:** it does not answer "how many". For that I need all earlier right ends. [[cses-nested-ranges-count|Nested Ranges Count]] is about that step.

#### Can't you fill both answers in one pass?

**What they are testing:** whether you understand what is known at which time.

**How to reason:** in the pass from left to right, ask which ranges the program has already seen.

**What I say:** "In the pass from left to right I know the earlier ranges, and those are the possible containers. What the current range contains comes later. When a contained range shows up, I could mark its container, but `largest` gives me one container and not all of them. For `[1, 10]`, `[2, 9]`, `[3, 4]` the range `[3, 4]` would mark `[1, 10]`, and `[2, 9]` would get nothing."

**Nuance:** one could build the suffix minimums first and then answer both questions in one loop. That is the same work with an extra array.

### About complexity

#### Where do the n log n steps come from, and can you avoid them?

**What they are testing:** whether you know the expensive part of your own program.

**How to reason:** go through the code from top to bottom and write the cost next to each loop.

**What I say:** "Reading, the two passes and the output are linear. Only the sort is O(n log n). If the ranges came sorted, the whole thing would be O(n). I could also use a radix sort, because the values have at most 30 bits. For 200,000 ranges the comparison sort is fast enough."

**Nuance:** in Java, a good part of the real cost of this sort is the indirect access: each comparison reads two `Integer` objects and up to four array entries. That is a constant factor.

## 10. Follow-up questions the interviewer might ask

**"Count the ranges instead of answering yes or no."**
The maximum is not enough any more. I need to know how many earlier right ends are at least as large as mine. A [[a12-fenwick|Fenwick tree]] over the sorted right ends answers that in O(log n). O(n log n) time, O(n) space.

**"For each contained range, name one that contains it."**
Remember the index together with `largest`. When a range is contained, that index is an answer. The mirror image names one contained range. O(n log n) time, O(n) space.

**"Containment should be strict: `a < c` and `d < b`."**
Then ranges with the same left end must not see each other. Process each group of equal left ends in two steps: first compare all of them with `largest`, then update `largest` with all of them. The comparisons become strict. The tie-break is no longer needed. O(n log n) time.

**"The same range can appear several times."**
Equal ranges contain each other, so each of them gets a 1 in both lines. In the sorted order they stand next to each other. A comparison with both neighbours finds them. The two passes handle everything else. O(n log n) time.

**"The ranges arrive one by one. Is the new one contained in an earlier one?"**
Keep only the ranges that no other range contains. Sorted by left end, their right ends increase too. Store them in a `TreeMap` from left end to right end. `floorEntry(left)` gives the last one that starts no later, and it has the largest right end of all those. Compare that one. When a range is added, delete the following entries that it contains. Each range is deleted at most once, so it is O(log n) per range over the whole run. (See [[c1-treemap|TreeMap]].)

**"Remove as few ranges as possible so that nothing is nested."**
In the same sorted order, the ranges that stay must have strictly increasing right ends. So look for the [[nc-longest-increasing-subsequence|longest increasing subsequence]] of the right ends. The tie-break prevents two ranges with the same left end from both staying. O(n log n) time.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Looking only at the direct neighbour in the sorted order.** The container can be further away. For `1 10`, `2 3`, `4 9`, `5 6`, the range `[4, 9]` stands directly after `[2, 3]`, but `[1, 10]` contains it.
- **Sorting by length.** A longer range can contain a shorter one, but length says nothing about the position. Both conditions would still have to be tested.
- **Expecting the two lines to be opposites.** A range can have a 1 in both lines, or a 0 in both.

### Implementation mistakes

Every result below comes from running the mistake.

> [!MISTAKE] Sorting by the left end only
> For `1 4`, `1 6` the program prints `0 0` / `0 0` instead of `0 1` / `1 0`. Both examples in section 1 still pass.

> [!MISTAKE] The tie-break the wrong way round, shorter range first
> Example 1 has no equal left ends and still passes. Example 2 gives `0 1 0 0 0` / `0 0 1 0 1` instead of `1 1 0 0 0` / `0 0 1 1 1`: the pair `[4, 9]` and `[4, 7]` is missed.

> [!MISTAKE] `>` and `<` instead of `>=` and `<=`
> Example 1 gives `0 1 0 0` in the second line instead of `0 1 0 1`. `[3, 6]` ends at the same point as `[1, 6]` and is not recognized.

- **Updating before comparing:** every range is compared with itself, and both lines contain only 1s. The same happens in Approach 1 without `i != j`.
- **Keeping the last right end instead of the largest:** `1 10`, `2 3`, `4 9`, `5 6` gives `0 1 0 1` in the second line instead of `0 1 1 1`.
- **Writing to `contained[k]` instead of `contained[order[k]]`:** the answers are in sorted order. Example 1 gives `0 1 1 0` in the second line.

## 12. Pattern recognition

**The pattern:** two conditions per pair. Sort by one of them, so that position in the list replaces it. Then summarize what you have passed in one number.

**Signals in the problem statement:**

- Pairs are compared by two values at the same time, here the left and the right end.
- The question is "is there any", not "how many" or "which ones".
- n is too large for all pairs, and the values are too large for an array over all positions.

**Related problems in this list:**

- [[cses-nested-ranges-count|Nested Ranges Count]]: the same order, but the maximum is replaced by a structure that can count.
- [[nc-merge-intervals|Merge Intervals]]: sort by start and carry the largest end. There the question is overlap and not containment.
- [[nc-non-overlapping-intervals|Non-overlapping Intervals]]: one sort and one remembered end.
- [[nc-car-fleet|Car Fleet]]: sort by position, then carry the largest arrival time.
- [[cses-room-allocation|Room Allocation]]: ranges again, and the answer must be printed in input order.

The lesson [[a2-intervals|Intervals]] has the other standard questions about ranges. [[a3-comparator-sorting|Sorting with Comparators]] covers orders with two keys.

**Takeaway:** when a pair has to fulfil two conditions, let the sorting take care of one. Then check what happens on ties, because that is where the sorted order stops telling you anything.

## 13. 60-second revision card

**Key insight:** after sorting by left end, with the longer range first on ties, a container always stands before what it contains. Then only the right ends matter, and the largest or smallest one is enough.

**Invariant:** in the first pass, `largest` is the largest right end of all earlier ranges. In the second pass, `smallest` is the smallest right end of all later ranges.

**Complexity:** O(n log n) time for the sort, O(n) for the passes, O(n) space.

**Code skeleton:**

```java title="Nested ranges: one order, two passes"
import java.util.Arrays;
import java.util.Scanner;

public class Main {
    public static void main(String[] args) {
        Scanner in = new Scanner(System.in);     // short, but slow: use fast input at the judge
        int n = in.nextInt();
        int[][] r = new int[n][];
        for (int i = 0; i < n; i++) r[i] = new int[] {in.nextInt(), in.nextInt(), i};
        Arrays.sort(r, (a, b) -> a[0] != b[0] ? Integer.compare(a[0], b[0]) : Integer.compare(b[1], a[1]));
        int[] contains = new int[n], contained = new int[n];
        int largest = 0, smallest = Integer.MAX_VALUE;
        for (int k = 0; k < n; k++) {
            if (largest >= r[k][1]) contained[r[k][2]] = 1;
            largest = Math.max(largest, r[k][1]);
        }
        for (int k = n - 1; k >= 0; k--) {
            if (smallest <= r[k][1]) contains[r[k][2]] = 1;
            smallest = Math.min(smallest, r[k][1]);
        }
        StringBuilder out = new StringBuilder();
        for (int v : contains) out.append(v).append(' ');
        out.append('\n');
        for (int v : contained) out.append(v).append(' ');
        System.out.println(out);
    }
}
```

**Main traps:**

- Equal left ends: the longer range first.
- Equal right ends count: `>=` and `<=`.
- Compare first, then update.
- Answers go to the original index.

**What to say in one breath:** "I sort by left end, longer first on ties, so a container always comes before what it contains. From left to right I carry the largest right end: if it's at least mine, I'm contained. From right to left I carry the smallest: if it's at most mine, I contain something. O(n log n)."
