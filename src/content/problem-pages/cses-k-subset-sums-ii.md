---
problemId: cses-k-subset-sums-ii
title: K Subset Sums II
source: cses
sourceUrl: https://cses.fi/problemset/task/3109
difficulty: hard
patterns: [additional, heap, sorting]
relatedLessons: [a7-k-way-merge, a7-min-heap, a7-priority-queues, a9-subsets, a4-merge-lists, c1-priorityqueue]
companies: []
timeToSolve: 45
---

## 1. Problem restatement

You are given n integers, which may be negative, and a size m. Look at all subsets with exactly m elements. Each has a sum. Print the k smallest of these sums in increasing order. If several subsets have the same sum, it is printed once for each of them.

**Example 1** (the CSES example)

- Input: `5 3 9` / `-3 1 5 2 0`
- Output: `-2 -1 0 2 3 3 4 6 7`
- Why: there are 10 subsets of three elements. The smallest sum is −3 + 0 + 1 = −2, then −3 + 0 + 2 = −1, then −3 + 1 + 2 = 0. The sum 3 occurs twice, from {0, 1, 2} and from {−3, 1, 5}. Only the largest sum, 1 + 2 + 5 = 8, is not printed.

**Example 2** (an extra example)

- Input: `3 2 3` / `4 1 3`
- Output: `4 5 7`
- Why: the three pairs are 1 + 3, 1 + 4 and 3 + 4.

**What the problem statement guarantees**

- 1 ≤ m < n ≤ 2 · 10^5.
- 1 ≤ k ≤ min(C(n, m), 2 · 10^5), where C(n, m) is the number of subsets with m elements.
- −10^9 ≤ x_i ≤ 10^9.
- Input: n, m and k on the first line, the n integers on the second. Output: k integers.
- Time limit: 1 second (memory limit 512 MB).

## 2. Practice first: try it before reading on

If you have not solved this yet, stop here and try it. The program is short, but it contains one idea that is easy to get slightly wrong. Everything below this section stays hidden until you ask for it.

**How to practise**

1. Set a timer for 45 minutes and talk out loud.
2. Write the direct solution for small n. You will need it to check everything else.
3. Take `1 2 3 4` and m = 2. Which pair has the smallest sum? Which pairs could be second? Which could be third?
4. Draw all six pairs, and an arrow from each pair to those you get by a small change. Which pairs have more than one incoming arrow?
5. Remove arrows until each pair, except the first, has exactly one.

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> Sort the numbers. Which m positions give the smallest sum? What is the smallest possible change that leads to another subset of the same size, and can the sum go down when you make it?

> [!HINT] Hint 2: the kind of tool you need
> Moving one chosen element to the next free position on its right never lowers the sum. A min-heap can take subsets in order and add their successors. But the same subset is then reached in several ways, and m can be large. Look for a fixed order in which the elements have to move.

> [!HINT] Hint 3: almost the whole plan
> Let the last element walk first, as far as it should go. Then it stops forever and the one before it may start, and so on. At any time only one element is walking: those to its left are untouched, those to its right are finished. So a heap entry needs only the sum, which element walks, where it is, and the position of the finished element to its right.

**Check yourself before revealing the walkthrough**

- [ ] My program prints `-2 -1 0 2 3 3 4 6 7` for Example 1
- [ ] It is right for m = 1 and for m = n − 1
- [ ] I can say which single move leads to a given subset
- [ ] The work for one printed sum does not depend on m

## 3. Interview script: understand the problem (≈5 min)

**Me:** All subsets of exactly m elements, and I print the k smallest sums, with repeats if different subsets have the same sum?

**Interviewer:** Yes. Every subset counts once.

**Me:** In the example, sorted: −3, 0, 1, 2, 5. The smallest sum takes the first three, −2. The next one replaces the 1 by the 2, −1. Then there's a choice: −3, 1, 2 gives 0, and −3, 0, 5 gives 2. So 0 comes first.

**Interviewer:** Right. Do the negative numbers bother you?

**Me:** I don't think so. If I could choose the size freely, they would matter, because adding a negative number lowers the sum. But here the size is fixed. I can only exchange one element for another. If I exchange it for one further right in the sorted order, the sum doesn't go down, whatever the signs are.

**Interviewer:** So where is the difficulty?

**Me:** In two places. First, a subset can have 100,000 elements, and I may have to print 200,000 sums. I can't store whole subsets, not even touch every element of each one. Second, duplicates: I can reach the pair (0, 2) of positions... let me see, only from (0, 1). But (1, 3) comes from (0, 3) and from (1, 2). I need a rule that allows one of these ways only.

**Interviewer:** What's the largest sum?

**Me:** Almost 200,000 times 10^9, so 2 · 10^14. I'll use `long`. And m is smaller than n, so there is always at least one element left out?

**Interviewer:** Yes, that's guaranteed.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| 1 ≤ m < n ≤ 2 · 10^5 | A subset can have about 2 · 10^5 elements. The work per printed sum must not depend on m. |
| 1 ≤ k ≤ min(C(n, m), 2 · 10^5) | There are always enough subsets. O(k log k) fits; O(k · m) can reach 4 · 10^10. |
| −10^9 ≤ x_i ≤ 10^9 | A sum can reach ±2 · 10^14, so `long`. |
| Output in increasing order | A method that creates the sums in order needs no final sort. |
| Time limit 1 s, memory limit 512 MB | Fast input, one output string, small heap entries. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| Equal sums of different subsets are all printed | Duplicate subsets must be avoided by the way they are created, not by comparing sums. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| Two elements with the same value are different elements | For `5 5 5 5` and m = 2 there are 6 subsets, each with the sum 10. The number C(n, m) in the statement agrees. |
| The sums are printed on one line, separated by spaces | The sample output looks like this. |

### Edge cases I will keep in mind

- m = 1: the output is the k smallest values.
- m = n − 1: each subset leaves out one element.
- k = 1: only the smallest sum.
- k = C(n, m): everything is printed, and the heap may be empty at the end.
- All values equal, all values negative.
- Sums above the `int` range.

## 4. Think out loud: from first idea to best solution

> "Brute force lists all C(n, m) subsets. A table over 'how many elements so far' keeps only the k smallest sums per size, O(n·m·k). To work only for printed sums, I use a heap and start with the m smallest elements. The natural move shifts one element to the right, but then each entry stores m positions, and I need a set against duplicates. If the elements walk one after the other, from right to left, each subset has one history and four numbers describe an entry: O(n log n + k log k)."

### Approach 1: Every subset of m elements, sorted (too slow)

#### What I say out loud

> "I choose the elements recursively, from left to right, collect all sums, sort them and print the first k. That's right by definition, and I'll use it as a reference for small inputs."

#### Intuition

Go through the array and decide which element is chosen first, which second, and so on, always moving to the right. This way every subset is built in one order only.

#### Algorithm

1. `choose(from, left, sum)`: `left` elements are still missing, and they have to come from the positions `from` and later.
2. If `left` is 0, record the sum.
3. Otherwise try each position i ≥ `from` as the next element, as long as enough elements remain, and call `choose(i + 1, left − 1, sum + x[i])`.
4. Sort the recorded sums and print the first k.

The calls for Example 2, `4 1 3` with m = 2:

```mermaid title="choose for 4 1 3, m = 2"
flowchart TD
  R["2 missing, sum 0"] -->|take 4| A["1 missing, sum 4"]
  R -->|take 1| B["1 missing, sum 1"]
  R --> C["take 3: cut, nothing left for the second"]
  A -->|take 1| A1["sum 5"]
  A -->|take 3| A2["sum 7"]
  B -->|take 3| B1["sum 4"]
```

Notice that every leaf is reached by one path. Nothing has to be undone on the way back, because the sum is passed as a parameter and each call has its own copy.

#### Why it is correct

- **Only valid answers:** a sum is recorded only after exactly m elements were taken, all at different positions.
- **Cannot miss one:** the elements of any subset, read from left to right, describe one path through the calls. The loop never cuts it, since a position is skipped only if too few elements would remain. As there is one path per subset, no subset is recorded twice.

#### Dry run

Example 1, `-3 1 5 2 0`, m = 3. The leaves in the order in which they are reached:

| Leaf | Subset | Sum |
|---|---|---|
| 1 | −3, 1, 5 | 3 |
| 2 | −3, 1, 2 | 0 |
| 3 | −3, 1, 0 | −2 |
| 4 | −3, 5, 2 | 4 |
| 5 | −3, 5, 0 | 2 |
| 6 | −3, 2, 0 | −1 |
| 7 | 1, 5, 2 | 8 |
| 8 | 1, 5, 0 | 6 |
| 9 | 1, 2, 0 | 3 |
| 10 | 5, 2, 0 | 7 |

Sorted: −2, −1, 0, 2, 3, 3, 4, 6, 7, 8. The first nine are printed.

#### Java code

```java title="Approach 1: all subsets of size m, sorted (only for small n)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;
import java.util.Arrays;

public class Main {
    static int[] x;
    static long[] sums;      // the sum of every subset of m elements
    static int found;

    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        in.nextToken();
        int n = (int) in.nval;
        in.nextToken();
        int m = (int) in.nval;
        in.nextToken();
        int k = (int) in.nval;
        x = new int[n];
        for (int i = 0; i < n; i++) {
            in.nextToken();
            x[i] = (int) in.nval;
        }
        sums = new long[16];
        found = 0;
        choose(0, m, 0);
        Arrays.sort(sums, 0, found);
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < k; i++) out.append(sums[i]).append(' ');
        System.out.println(out);
    }

    /** Adds `left` more elements to the subset, all from x[from..n-1]. */
    static void choose(int from, int left, long sum) {
        if (left == 0) {
            if (found == sums.length) sums = Arrays.copyOf(sums, 2 * found);
            sums[found++] = sum;
            return;
        }
        for (int i = from; i + left <= x.length; i++) {  // enough elements must remain
            choose(i + 1, left - 1, sum + x[i]);
        }
    }
}
```

#### Time complexity

Let S = C(n, m) be the number of subsets. The recursion makes C(n + 1, m) calls, which a counter confirms for Example 1: 20 calls for 10 subsets. That is (n + 1)/(n + 1 − m) calls per subset: about two for m = n/2. Sorting costs O(S log S). So the time is **O(C(n + 1, m) + S log S)**.

C(20, 10) is 184,756, which is fine. C(30, 15) is 155,117,520, which is already too much for one second with a sort.

#### Space complexity

**O(S)** for the sums, plus a recursion depth of m.

#### The bridge to the next approach

> "I keep all sums and print few. Can I drop sums early? Suppose I have looked at some of the elements, and I compare two partial subsets. That's fair only if they have the same number of elements, because then the same completions are possible for both. So I keep a separate list for each size, and in each list the k smallest sums."

### Approach 2: A table by size, k smallest sums each (too slow)

#### What I say out loud

> "best[j] is the sorted list of the k smallest sums with exactly j of the elements seen so far. A new element x either stays out, or it joins a subset of j − 1 elements. So the new best[j] is a merge of best[j] and best[j − 1] plus x, cut at k. This takes O(n·m·k). It's fine if all three numbers are small."

#### Intuition

This is the knapsack table for subset sums, with a sorted list in each cell in place of a yes or no. The number of elements is the "weight".

Both lists of a merge are sorted: adding the same x to every entry keeps the order. So one [[a4-merge-lists|merge step]] is enough, and it can stop after k values.

#### Algorithm

1. `best[0] = [0]`, all other lists are empty.
2. For each element x, for j from m **down** to 1: `best[j]` = the k smallest of `best[j]` and `best[j−1] + x`.
3. Print `best[m]`.

The loop over j runs downwards so that `best[j−1]` still describes the time before x. Otherwise x could be used twice.

#### Why it is correct

**Invariant:** after some elements, `best[j]` holds the k smallest sums of j of these elements, or all of them if there are fewer than k.

Suppose a sum s of size j was cut. Then k other subsets of size j had sums at most s. Any completion that can be added to the subset of s can be added to those k as well, because it uses only later elements. So s can never lead to a sum that is needed among the first k.

#### Dry run

Example 1, m = 3, k = 9. `best[0]` is always `[0]`.

| Element x | best[1] | best[2] | best[3] |
|---|---|---|---|
| −3 | −3 | empty | empty |
| 1 | −3, 1 | −2 | empty |
| 5 | −3, 1, 5 | −2, 2, 6 | 3 |
| 2 | −3, 1, 2, 5 | −2, −1, 2, 3, 6, 7 | 0, 3, 4, 8 |
| 0 | −3, 0, 1, 2, 5 | −3, −2, −1, 1, 2, 2, 3, 5, 6 | −2, −1, 0, 2, 3, 3, 4, 6, 7 |

In the last row, both `best[2]` and `best[3]` had ten candidates and were cut to nine: the 7 is missing in one, the 8 in the other. The program prints `best[3]`.

#### Java code

```java title="Approach 2: k smallest sums per size, O(n · m · k) (only for small n · m · k)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        in.nextToken();
        int n = (int) in.nval;
        in.nextToken();
        int m = (int) in.nval;
        in.nextToken();
        int k = (int) in.nval;
        long[][] best = new long[m + 1][0];              // best[j]: smallest sums of j elements
        best[0] = new long[] {0};                        // one subset of size 0
        for (int i = 0; i < n; i++) {
            in.nextToken();
            int x = (int) in.nval;
            for (int j = Math.min(m, i + 1); j >= 1; j--) {   // downwards: best[j - 1] is still old
                best[j] = mergeSmallest(best[j], best[j - 1], x, k);
            }
        }
        StringBuilder out = new StringBuilder();
        for (long sum : best[m]) out.append(sum).append(' ');
        System.out.println(out);
    }

    /** The k smallest of: the sums in `without`, and the sums in `with`, each plus x. */
    static long[] mergeSmallest(long[] without, long[] with, int x, int k) {
        long[] merged = new long[Math.min(k, without.length + with.length)];
        int a = 0;
        int b = 0;
        for (int i = 0; i < merged.length; i++) {
            if (b == with.length || a < without.length && without[a] <= with[b] + x) {
                merged[i] = without[a++];
            } else {
                merged[i] = with[b++] + x;
            }
        }
        return merged;
    }
}
```

#### Time complexity

**O(n · m · k)**: for each of the n elements, up to m merges of at most k steps. With n = 200, m = 100 and k = 1,000 that is 2 · 10^7. At n = k = 2 · 10^5 and m = 10^5 it is 4 · 10^15.

If m is close to n, one can choose the n − m elements that are left out, and look for the largest sums among those. That helps for extreme m, but not for m = n/2.

#### Space complexity

**O(m · k)** for the lists.

#### The bridge to the next approach

> "The table computes the k smallest sums for every size and every prefix of the array, and I only print the last list. I'd like to create the printed sums directly, in order. The smallest one is easy: after sorting, it's the first m elements. From there I need small changes that never lower the sum. Exchanging an element for its right neighbour in the sorted array is the smallest change there is. So: a heap of subsets, and each popped subset pushes its neighbours."

### Approach 3: Heap of whole subsets, move any element one step (too slow)

#### What I say out loud

> "I sort the array and store a subset as its list of positions. The start is 0 to m − 1. When I pop a subset, I move each of its elements one place to the right, if that place exists and is free, and push the results. Different ways can lead to the same subset, so I remember which subsets were seen. It's correct, but each entry has m positions."

#### Intuition

Think of n places in a row and m tokens standing on them. The value of a place is the sorted number there. The sum of a subset is the sum of the values under the tokens.

```text
place   0   1   2   3   4
value  -3   0   1   2   5
start   o   o   o   .   .     sum -2
        o   o   .   o   .     sum -1   the token on 2 moved to 3
        o   .   o   o   .     sum  0   the token on 1 moved to 2
```

Moving a token to the right never lowers the sum, because the values are sorted. And moving tokens to the right, one place at a time, can produce any subset. This is a graph whose nodes are the subsets, and the heap explores it from the smallest sum upwards.

#### Algorithm

1. Sort the values. Start with the positions 0, 1, …, m − 1.
2. Take the subset with the smallest sum from the [[a7-min-heap|min-heap]] and print the sum.
3. For each of its tokens: if the place to the right exists and is free, create the subset with that token moved. If it was not seen before, mark it and push it.
4. Repeat k times.

All ten subsets of Example 1 and all possible moves, written as positions and sum:

```mermaid title="Every move of one token by one place, for 5 places and 3 tokens"
flowchart TD
  A["012: -2"] --> B["013: -1"]
  B --> C["023: 0"]
  B --> D["014: 2"]
  C --> E["123: 3"]
  C --> F["024: 3"]
  D --> F
  E --> G["124: 6"]
  F --> G
  F --> H["034: 4"]
  G --> I["134: 7"]
  H --> I
  I --> J["234: 8"]
```

Notice the subsets 024, 124 and 134: each has two incoming arrows. Without the memory of seen subsets, they would be printed more than once.

#### Why it is correct

- **Only valid answers:** a token moves only to a free place, so there are always m different positions.
- **Cannot miss one:** take any subset other than the start. Look at its first token that is not on its starting place, say token i on a place p > i. The token before it stands on place i − 1, so place p − 1 is free, and moving token i back one place gives a valid subset. Repeating this leads to the start. Read in reverse, it is a path of allowed moves.
- **No repeats:** the set `seen` lets each subset into the heap once.
- **Right order:** moves never lower the sum, so every subset that is not printed yet has a predecessor in the heap (or is there itself) with a sum that is not larger.

#### Dry run

Example 1. Positions refer to the sorted values `-3 0 1 2 5`.

| Pop | Prints | New | Already seen | Heap size afterwards |
|---|---|---|---|---|
| 012 | −2 | 013 (−1) | | 1 |
| 013 | −1 | 023 (0), 014 (2) | | 2 |
| 023 | 0 | 123 (3), 024 (3) | | 3 |
| 014 | 2 | none | 024 | 2 |
| 024 | 3 | 124 (6), 034 (4) | | 3 |
| 123 | 3 | none | 124 | 2 |
| 034 | 4 | 134 (7) | | 2 |
| 124 | 6 | none | 134 | 1 |
| 134 | 7 | 234 (8) | | 1 |

It prints `-2 -1 0 2 3 3 4 6 7`. Twelve moves were tried for nine new subsets.

#### Java code

```java title="Approach 3: heap of whole subsets with a seen set (only for small k · m)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.PriorityQueue;
import java.util.Set;

public class Main {
    /** One subset: its sum and the sorted positions of its elements. */
    static class Choice {
        final long sum;
        final List<Integer> at;

        Choice(long sum, List<Integer> at) {
            this.sum = sum;
            this.at = at;
        }
    }

    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        in.nextToken();
        int n = (int) in.nval;
        in.nextToken();
        int m = (int) in.nval;
        in.nextToken();
        int k = (int) in.nval;
        int[] x = new int[n];
        for (int i = 0; i < n; i++) {
            in.nextToken();
            x[i] = (int) in.nval;
        }
        Arrays.sort(x);

        long smallest = 0;
        List<Integer> start = new ArrayList<>();
        for (int i = 0; i < m; i++) {
            smallest += x[i];
            start.add(i);
        }
        PriorityQueue<Choice> heap = new PriorityQueue<>((p, q) -> Long.compare(p.sum, q.sum));
        Set<List<Integer>> seen = new HashSet<>();
        heap.add(new Choice(smallest, start));
        seen.add(start);
        StringBuilder out = new StringBuilder();
        for (int printed = 0; printed < k; printed++) {
            Choice top = heap.poll();
            out.append(top.sum).append(' ');
            addAllShifts(heap, seen, top, x);
        }
        System.out.println(out);
    }

    /** Moves each element one place to the right, if that place exists and is free. */
    static void addAllShifts(PriorityQueue<Choice> heap, Set<List<Integer>> seen, Choice top, int[] x) {
        int m = top.at.size();
        for (int i = 0; i < m; i++) {
            int p = top.at.get(i);
            int wall = i + 1 < m ? top.at.get(i + 1) : x.length;
            if (p + 1 == wall) continue;
            List<Integer> moved = new ArrayList<>(top.at);
            moved.set(i, p + 1);
            if (seen.add(moved)) {                       // false if this subset was reached before
                heap.add(new Choice(top.sum - x[p] + x[p + 1], moved));
            }
        }
    }
}
```

#### Time complexity

**O(n log n + k · m² + k · m · log(k · m)) expected**, as a safe upper bound, assuming the hash codes of the lists spread well. Each of the k pops looks at m tokens, and each token that can move costs a copy of m positions and a hash of m positions.

The bound is pessimistic, since a token can move only if the place next to it is free. For the values 0 to 399 with m = 200 and k = 2,000, a counter showed 7,896 moves, about four per pop. But each of them still copies 200 positions. With m = 10^5, even four copies per pop are 8 · 10^10 steps for k = 2 · 10^5.

#### Space complexity

**O(k · m²)** as the same kind of upper bound: up to m new subsets per pop, with m positions each. Even k subsets of 10^5 positions are 2 · 10^10 numbers, far beyond 512 MB.

#### The bridge to the next approach

> "Two costs have to go: the m positions per entry, and the seen set. Both come from allowing every token to move at any time. If the subset 024 can come from 014 and from 023, I want to forbid one of the two."

> "So I fix the order of the moves. To build a target subset, I first bring the last token all the way to its place. Then the one before it, then the next. Each token walks once. For a given target, this gives exactly one sequence of moves. So there are no duplicates and I need no seen set."

> "And it helps with the size of an entry. While one token walks, everything to its left is still in the starting position, and everything to its right will never move again. I don't have to store the left part, because I know it. And I don't have to store the right part, because only its first token matters: that's where the walking token has to stop."

### Approach 4: One walking token at a time (recommended)

#### What I say out loud

> "A heap entry has four numbers: the sum, which token is walking, where it stands, and its wall, the first place it can't enter. From an entry there are at most two moves. The walking token goes one place further. Or it stops for good, and the token before it takes its first step. Every subset has exactly one history, no move lowers the sum, so k pops with two pushes each give the answer: O(n log n + k log k)."

#### Intuition

The tokens are numbered 0 to m − 1, and token e starts on place e, its **home**. A state in the middle of the process looks like this:

```text
place   0   1   2   3   4   5   6   7   8
        o   o   .   .   o   .   .   o   o
        |   |           |           |   |
        at home         walking     stopped for good
        tokens 0, 1     token 2     tokens 3, 4
                        at = 4      wall = 7
```

Token 2 may walk on to the places 5 and 6. Place 7 is its wall. Tokens 0 and 1 have not moved yet.

There are two moves:

- **Go further:** the walking token moves from `at` to `at + 1`, if that is below the wall. The sum changes by `x[at+1] − x[at]`.
- **Hand over:** the walking token stops at `at`. Token `who − 1` starts to walk and takes its first step at once, from its home `who − 1` to the place `who`. Its wall is `at`. The sum changes by `x[who] − x[who−1]`.

Two details matter:

- The new walker has to **step at once**. If it only got ready to walk, the subset would be the same as before, and its sum would be printed twice.
- A hand-over is possible only if the current walker has **left its home**. Otherwise the place `who` is still occupied by it. This matters only in the starting state, since every later walker has already taken a step.

With these moves, the picture from Approach 3 loses three arrows and becomes a tree:

```mermaid title="The same ten subsets, each with one history"
flowchart TD
  A["012: -2"] -->|further| B["013: -1"]
  B -->|hand over| C["023: 0"]
  B -->|further| D["014: 2"]
  C -->|hand over| E["123: 3"]
  D -->|hand over| F["024: 3"]
  F -->|hand over| G["124: 6"]
  F -->|further| H["034: 4"]
  H -->|hand over| I["134: 7"]
  I -->|further| J["234: 8"]
```

Notice 024: it is now reached only from 014. The way through 023 is closed, because there token 1 is already walking and token 2 has stopped on place 3 for good.

#### Algorithm

1. Sort the values. `smallest` = the sum of the first m.
2. Push the entry (sum = smallest, who = m − 1, at = m − 1, wall = n).
3. Repeat k times: pop the entry with the smallest sum and print it.
   - If at + 1 < wall: push (sum − x[at] + x[at+1], who, at + 1, wall).
   - If who > 0 and at > who: push (sum − x[who−1] + x[who], who − 1, who, at).

#### Why it is correct

**Only valid subsets.** The walker stays below its wall, and the wall is the place of the next stopped token (or the end of the array). A new walker steps onto the place `who`, which is free because token `who` has left it. So the tokens always stand on m different places.

**Each subset is created exactly once.** Take any subset, with its tokens on the places p_0 < p_1 < … < p_(m−1). A token's place is never left of its home, so p_e ≥ e. If token e is away from home, then token e + 1 is too: p_(e+1) ≥ p_e + 1 > e + 1. So the tokens that have moved are the last ones, without gaps.

If none has moved, this is the start. Otherwise let i be the first token that is away from home. In the state of this subset, i must be the walker, because the moved tokens have started one after the other from the right. Now ask how the last step was made:

- If p_i > i + 1, the walker came from p_i − 1, which is not its home. A hand-over always ends with the new walker on i + 1. So the last move was "go further", and the state before is the same subset with token i one place to the left.
- If p_i = i + 1 and i is not the last token, the walker has taken one step from home. This was a hand-over from token i + 1. "Go further" cannot have done it, because for that, token i would have been the walker while still at home, and that happens only in the starting state with the last token.
- If p_i = i + 1 and i is the last token, the state before is the start, and the move was "go further".

So each subset has exactly one predecessor. The predecessor has one step less in total, so going back always ends at the start. Every subset is reachable, and by one path only.

**No sum is printed too early.** Both moves replace a value by its right neighbour in the sorted order, so the sum never goes down.

**Invariant:** before each pop, every subset that has not been printed is in the heap or has an ancestor there, and an ancestor's sum is not larger. So the popped sum is the smallest one left. Since k ≤ C(n, m), there is always an entry to pop.

**The 30-second version:** "I sort and start with the m smallest. To reach a target subset, I let the last token walk to its place, then the one before it, and so on. This fixes one order of moves per subset, so nothing is produced twice and nothing is missed. Each move goes to the right neighbour in sorted order, so sums never decrease, and the smallest heap entry is always the next answer. While one token walks, the left ones are at home and the right ones are fixed, so four numbers describe the state."

#### Dry run

Example 1, sorted values `-3 0 1 2 5`, m = 3, n = 5. An entry is written as sum (who, at, wall). The column "Subset" shows the places. The program does not store them.

| Pop | Subset | Go further | Hand over | Heap sums afterwards |
|---|---|---|---|---|
| −2 (2, 2, 5) | 012 | −1 (2, 3, 5) | no: token 2 is at home | −1 |
| −1 (2, 3, 5) | 013 | 2 (2, 4, 5) | 0 (1, 2, 3) | 0, 2 |
| 0 (1, 2, 3) | 023 | no: 3 is the wall | 3 (0, 1, 2) | 2, 3 |
| 2 (2, 4, 5) | 014 | no: 5 is the wall | 3 (1, 2, 4) | 3, 3 |
| 3 (0, 1, 2) | 123 | no: 2 is the wall | no: token 0 is the first | 3 |
| 3 (1, 2, 4) | 024 | 4 (1, 3, 4) | 6 (0, 1, 2) | 4, 6 |
| 4 (1, 3, 4) | 034 | no: 4 is the wall | 7 (0, 1, 3) | 6, 7 |
| 6 (0, 1, 2) | 124 | no: 2 is the wall | no: token 0 is the first | 7 |
| 7 (0, 1, 3) | 134 | 8 (0, 2, 3) | no: token 0 is the first | 8 |

It prints `-2 -1 0 2 3 3 4 6 7`. The entry 3 (0, 1, 2) and the entry 6 (0, 1, 2) have the same last three numbers, but they are different subsets: in one of them token 2 has stopped on place 3, in the other on place 4. That difference is contained in the sum, and it has no influence on later moves.

#### Java code

```java title="Approach 4: one walking token (O(n log n + k log k))"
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
        in.nextToken();
        int m = (int) in.nval;
        in.nextToken();
        int k = (int) in.nval;
        int[] x = new int[n];
        for (int i = 0; i < n; i++) {
            in.nextToken();
            x[i] = (int) in.nval;
        }
        Arrays.sort(x);
        long smallest = 0;
        for (int i = 0; i < m; i++) smallest += x[i];

        // {sum, who, at, wall}: element `who` stands at position `at` and must stay below `wall`;
        // the elements before it are still at home (element e at position e)
        PriorityQueue<long[]> heap = new PriorityQueue<>((p, q) -> Long.compare(p[0], q[0]));
        heap.add(new long[] {smallest, m - 1, m - 1, n});
        StringBuilder out = new StringBuilder();
        for (int printed = 0; printed < k; printed++) {
            long[] top = heap.poll();
            long sum = top[0];
            int who = (int) top[1], at = (int) top[2], wall = (int) top[3];
            out.append(sum).append(' ');
            if (at + 1 < wall) {                         // the same element goes one further
                heap.add(new long[] {sum - x[at] + x[at + 1], who, at + 1, wall});
            }
            if (who > 0 && at > who) {                   // the element before it leaves its home
                heap.add(new long[] {sum - x[who - 1] + x[who], who - 1, who, at});
            }
        }
        System.out.println(out);
    }
}
```

#### Time complexity

**O(n log n + k log k)**, in the worst case too.

- Sorting: O(n log n). The first sum: O(m).
- k rounds with one pop and at most two pushes. The heap has at most k + 1 entries, so each operation costs O(log k).

At the limits that is about 6 · 10^5 heap operations with up to 18 levels, around 10^7 simple steps, plus the sort: a rough tenth of a second. The size m appears only in the first sum.

#### Space complexity

**O(n + k)**: the array and the heap. The heap starts with one entry and grows by at most one per round. An entry is an array of four `long` values, about 48 bytes on a typical 64-bit JVM, so 2 · 10^5 entries take around 10 MB. The output text is not counted.

## 5. Comparison table

n is the number of elements, m the size of the subsets, k the number of sums to print, and S = C(n, m).

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. All subsets of size m | O(C(n + 1, m) + S log S) | the same | O(S) |
| 2. Table by size | O(n · m · k) | O(n · m · k) | O(m · k) |
| 3. Heap of whole subsets | O(n log n + k · m² + k · m · log(k · m)), assuming hash codes spread well | higher if the hash codes collide | O(k · m²) as an upper bound |
| 4. One walking token | O(n log n + k log k) | O(n log n + k log k), assuming the sort guarantees its part | O(n + k) |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. All subsets | Correct by definition | Only for n up to about 20 | Reference for tests |
| 2. Table | No sorting, no uniqueness argument | Three factors multiplied | Small n, m and k; as a base for other limits per size |
| 3. Whole subsets | Natural moves; the subsets are at hand | m positions per entry and a seen set | Small m, when the subsets themselves are needed |
| 4. Walking token | Independent of m, tiny entries | The state needs a careful explanation | The answer to give |

## 6. Which solution to give, and when to stop optimizing

**The solution I recommend:** Approach 4. It is the only one here that meets the limits, and it is about twenty lines after the input.

**Is it optimal?** The program must read n numbers and print k. For m = 1 and k = n, the task is to sort the array, and with comparisons alone that needs about n log n steps in the worst case. So apart from special tricks for integers, I would not expect a better bound.

**When another is better in practice:** for m up to 5 or so, Approach 3 is easy to write and gives you the subsets themselves. For a quick check, use Approach 1.

**Where to stop:** at Approach 4. A smaller entry would be possible, by packing the three positions into one `long`, but memory is not a problem here.

## 7. Interview script: code it and test it

### What I say while coding

> "First sort. The start is the first m values, and their sum is a `long`."

> "The entry is sum, who, at, wall. I write its meaning as a comment, because the rest of the code depends on it. At the start the last token is the walker, it stands at home, and its wall is n."

> "First move: at + 1 has to be below the wall. Second move: there must be a token before the walker, and the walker must have left its home, otherwise the place isn't free."

> "In the second move the new walker's wall is `at`, the place where the old walker stopped."

### Testing out loud

**Example 1 (normal case):** traced in section 4. It prints `-2 -1 0 2 3 3 4 6 7`.

**m = 1:** `3 1 3` / `9 -4 7`, sorted `-4 7 9`. There is one token, so nobody can take over. It walks from place to place.

| Pop | Go further | Hand over |
|---|---|---|
| −4 (0, 0, 3) | 7 (0, 1, 3) | no |
| 7 (0, 1, 3) | 9 (0, 2, 3) | no |
| 9 (0, 2, 3) | no | no |

Output: `-4 7 9`, the sorted array.

**m = n − 1:** `4 3 4` / `1 2 4 8`. One place is free, and it moves from right to left.

| Pop | Subset | Go further | Hand over |
|---|---|---|---|
| 7 (2, 2, 4) | 1, 2, 4 | 11 (2, 3, 4) | no, at home |
| 11 (2, 3, 4) | 1, 2, 8 | no | 13 (1, 2, 3) |
| 13 (1, 2, 3) | 1, 4, 8 | no | 14 (0, 1, 2) |
| 14 (0, 1, 2) | 2, 4, 8 | no | no |

Output: `7 11 13 14`. This case shows why the check `at > who` is needed: in the first row, place 2 is still occupied.

**k = 1:** `2 1 1` / `3 8`. One pop, output `3`.

**k = C(n, m):** Example 1 with k = 10. After the 7, the entry 8 (0, 2, 3) is popped and pushes nothing. The heap is empty, and the loop ends. Output: `-2 -1 0 2 3 3 4 6 7 8`.

**All equal:** `4 2 6` / `5 5 5 5`. Six pops, each with the sum 10, one for each pair of places. Output: `10 10 10 10 10 10`.

**All negative:** `3 2 3` / `-1 -2 -3`, sorted `-3 -2 -1`. The pops are −5 (1, 1, 3), −4 (1, 2, 3), −3 (0, 1, 2). Output: `-5 -4 -3`.

**Large values:** `4 3 4` with four times 1000000000. Each sum is `3000000000`, above the `int` range, and it is printed four times.

**Official tests:** the site stores one of the ten official tests, and it is Example 1. All four programs pass it. I checked larger sizes with my own tests: all small cases against a brute force, and n = k = 200,000 on inputs with a known answer.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 5 min | Equal sums, signs, how large m can be |
| Brute force and table | 5 min | Say both with their cost, do not write them |
| Sorted array and moves to the right | 5 min | The start, and why a move never lowers the sum |
| Duplicates and the walking token | 11 min | One order of moves; what an entry has to contain |
| Code | 7 min | About twenty lines after the input |
| Test | 6 min | Example 1, m = 1, m = n − 1 |
| Follow-ups | 6 min | At most m elements, printing the subsets |

The walking token is the heart of the problem. Draw the row of places before you write any code.

**When stuck on duplicates:** draw the graph for 5 places and 3 tokens, mark the subsets with two incoming arrows, and ask which arrow you would delete. A rule such as "the last token first" can be read off the drawing.

**When stuck on the size of an entry:** ask what the next move needs to know. It needs the value under the walker, the value next to it, and whether the next place is free. Nothing else.

**If time runs out:** present Approach 3 with the seen set, say that an entry costs O(m), and explain the walking rule in words. The interviewer can see that you know what is missing.

## 9. Interviewer challenges

### About the proof

#### How do you know that every subset is created exactly once?

**What they are testing:** the main proof.

**How to reason:** go backwards from a subset and show that there is one possible last move.

**What I say:** "In any subset, the tokens that left their homes are the last ones, without a gap. The leftmost of them must be the current walker. If it is more than one place from home, the last move was a step of this walker. If it's exactly one place from home, the last move was the hand-over to it, or, for the very last token, its first step from the start. In each case there's one predecessor, and it has one step less. So there's one path from the start to every subset."

**Nuance:** the proof speaks about places, not values. Subsets with equal values on different places are different, and that is what the problem wants.

#### Why does the new walker have to step immediately? A hand-over without a step would be simpler.

**What they are testing:** whether you know what a heap entry means.

**How to reason:** ask which subset the entry after such a hand-over stands for.

**What I say:** "A hand-over without a step doesn't change the subset, so the same subset would be in the heap twice, and its sum would be printed twice. With this mistake, Example 1 starts −2 −1 −1 0 0. When the step is part of the move, each entry is a new subset."

**Nuance:** the same trap exists in the version for all subset sums, where a "skip" move leaves the subset unchanged.

### About the state

#### What is the wall for? Couldn't the walker go to the end of the array?

**What they are testing:** the validity of the states.

**How to reason:** look for two tokens on one place.

**What I say:** "The places from the wall on are not free for the walker: the wall is where the next token has stopped. Without it, two tokens could stand on the same place, so one value would be counted twice. On the example, that prints 0 1 2 where 0 2 is right. The 1 is −3 + 2 + 2."

**Nuance:** the walker must not jump over the wall either. The subset behind it exists, but it has its own history, with the tokens in their normal order. Jumping would create it a second time.

#### The entries (0, 1, 2) appear twice in your trace. Isn't that a duplicate?

**What they are testing:** whether you understand what the state leaves out.

**How to reason:** ask what the missing information would be needed for.

**What I say:** "They have different sums, 3 and 6, and they are different subsets: token 2 stands on place 3 in one and on place 4 in the other. I don't store where the stopped tokens are, except the nearest one. Their values are already in the sum, and they never move again, so no later decision depends on them."

**Nuance:** if you have to print the subsets, this information is needed after all. A link to the parent entry is enough to recover it.

#### Why not use the solution for all subset sums and keep only those with m elements?

**What they are testing:** whether you check the number of pops.

**How to reason:** count how many subsets of other sizes come first.

**What I say:** "That solution creates all subsets in the order of their sums. If all values are positive and m is n/2, a huge number of smaller subsets comes before the first one with m elements. For n values equal to 1, every subset with fewer than m elements has a smaller sum. So I might pop exponentially many entries before I can print anything."

**Nuance:** adding a large constant to every value would make the size dominate the sum, but the smaller sizes still come first. The moves themselves have to keep the size fixed.

## 10. Follow-up questions the interviewer might ask

**"At most m elements, not exactly m."**
Put one starting entry per size into the same heap: for each j from 0 to m, the first j places with token j − 1 as the walker. (The entry for size 0 is printed and has no moves.) The sizes never mix, and the heap takes the smallest sum over all of them. O(n log n + (m + k) log(m + k)) time, O(n + k) space, since m < n. With all sizes from 0 to n this also solves [[cses-k-subset-sums-i|K Subset Sums I]], without the shift for negative numbers.

**"Print the subsets, not only the sums."**
Give each entry a link to its parent. Each hand-over in the chain of parents shows where a token stopped, and all tokens before the last walker are at home. The links need O(k) space. Writing down one subset costs O(m) for the output, plus the length of its chain.

**"The k largest sums of m elements."**
Negate all values, run the same program, and negate the output. Or sort in decreasing order and exchange the signs of the differences. O(n log n + k log k).

**"One element from each of several lists, the k smallest sums."**
Sort each list. Start with the smallest of each list, and sort the lists by the difference between their second and first value. Then keep one active list i with an index j ≥ 1, and use three moves: raise j; go on to list i + 1 at index 1; and, if j = 1, reset list i and go on to list i + 1 at index 1. Again each combination has one parent. With N values in total: O(N log N + k log k) time, O(N + k) space.

**"n is in the millions, m and k are small."**
A token that is d places away from home has at least d smaller or equal subsets on its path. So for the first k sums, k − 1 steps are enough, and only the m + k − 1 smallest values matter. Find them with a max-heap of that size in O(n log(m + k)), then run Approach 4.

**"What if m = n were allowed?"**
Then there is one subset, and k = 1. The code already handles it: the walker stands at n − 1, its wall is n, and the first pop prints the sum of everything.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Moving any token without a rule against duplicates.** Without the seen set, Approach 3 prints `-2 -1 0 2 3 3 3 4 4` for Example 1 (verified).
- **Removing duplicates by their sum.** Different subsets can have equal sums. With a set of seen sums, Example 1 with k = 8 prints `-2 -1 0 2 3 4 6 7` instead of `-2 -1 0 2 3 3 4 6` (verified).
- **Moving only the last token.** It looks right for the first two sums. Example 1 with k = 3 then prints `-2 -1 2` instead of `-2 -1 0` (verified).
- **Shifting negative numbers as in the version without a size.** It is not needed: only differences of sorted neighbours are added, and they are never negative.
- **Storing the whole subset "because m is small in the example".** m can be 199,999.

### Implementation mistakes

> [!MISTAKE] Handing over without a step
> If the new walker only gets ready at its home, the same subset enters the heap again. Example 1 prints `-2 -1 -1 0 0 2 2 3 3` (verified).

- **Forgetting `at > who`.** The new walker then steps onto an occupied place: `-2 -1 -1 0 2 2 3 3 4` (verified).
- **Setting the wall to n after a hand-over.** Example 1 prints `-2 -1 0 1 2 3 3 4 4` (verified). The sum 1 belongs to no subset of three elements.
- **Forgetting to sort.** The first number printed for Example 1 is then `3`, the sum of the first three input values, not −2 (verified).
- **The first sum in an `int`.** With four values of 10^9 and m = 3, the program prints `-1294967296` four times (verified).
- **In the table, looping over the sizes upwards.** An element is then used several times: Example 1 prints `-3 -2 -1 0 0 1 1 2 2` (verified).

## 12. Pattern recognition

**The pattern:** produce the k smallest results in order with a min-heap, starting from the smallest result. Define moves that never lower the value and that give each result exactly one history. Fixing the order in which the parts may move removes the duplicates and shrinks the state.

**Signals in the problem statement:**

- "The k smallest" among a number of candidates that is far too large to list.
- The size is fixed, so elements can only be exchanged.
- k is small enough to print, and the other limits exclude work per element of each result.

**Related problems in this list:**

- [[cses-k-subset-sums-i|K Subset Sums I]]: all sizes allowed. Two moves on the last chosen step are enough there.
- [[nc-merge-k-sorted-lists|Merge k Sorted Lists]]: a heap of current candidates, each replaced by its successor.
- [[nc-combinations|Combinations]]: all subsets of size m when they can be listed.
- [[cses-money-sums|Money Sums]]: a table over the elements when the values are small and only the possible sums matter.

**Takeaway:** when several paths lead to the same result, do not remember the results. Fix the order of the moves so that only one path is left.

## 13. 60-second revision card

**Key insight:** build each subset from the m smallest elements by letting the last token walk to its place first, then the one before it, and so on. One order of moves means no duplicates, and only the current walker has to be stored.

**Invariant:** every subset that is not printed yet is in the heap or has an ancestor there with a sum that is not larger. In an entry, the tokens before `who` are at home, and those after it never move again.

**Complexity:** O(n log n + k log k) time, O(n + k) space, independent of m.

**Code skeleton:**

```java title="K Subset Sums II, one walking token"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;
import java.util.Arrays;
import java.util.PriorityQueue;

public class Main {
    static StreamTokenizer in;

    static int next() throws IOException {
        in.nextToken();
        return (int) in.nval;
    }

    public static void main(String[] args) throws IOException {
        in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = next(), m = next(), k = next();
        int[] x = new int[n];
        for (int i = 0; i < n; i++) x[i] = next();
        Arrays.sort(x);
        long sum = 0;
        for (int i = 0; i < m; i++) sum += x[i];
        PriorityQueue<long[]> heap = new PriorityQueue<>((p, q) -> Long.compare(p[0], q[0]));
        heap.add(new long[] {sum, m - 1, m - 1, n});     // sum, who, at, wall
        StringBuilder out = new StringBuilder();
        while (k-- > 0) {
            long[] top = heap.poll();
            sum = top[0];
            int who = (int) top[1], at = (int) top[2], wall = (int) top[3];
            out.append(sum).append(' ');
            if (at + 1 < wall) heap.add(new long[] {sum - x[at] + x[at + 1], who, at + 1, wall});
            if (who > 0 && at > who) heap.add(new long[] {sum - x[who - 1] + x[who], who - 1, who, at});
        }
        System.out.println(out);
    }
}
```

**Main traps:**

- The new walker steps at once, and only if the old one has left its home.
- Its wall is the place where the old walker stopped.
- `long` for sums; keep equal sums.
- No work per element of a subset: m can be 199,999.

**What to say in one breath:** "I sort, and start with the m smallest. Each heap entry has one walking element: those before it are still at home, those after it have stopped for good. I pop the smallest sum, print it, and push two successors: the walker goes one place further, or it stops and the element before it takes its first step. Each subset has exactly one such history, and every move goes to a larger or equal value, so the k pops give the k smallest sums in order: O(n log n + k log k)."
