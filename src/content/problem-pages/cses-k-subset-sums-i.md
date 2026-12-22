---
problemId: cses-k-subset-sums-i
title: K Subset Sums I
source: cses
sourceUrl: https://cses.fi/problemset/task/3108
difficulty: hard
patterns: [additional, heap, sorting]
relatedLessons: [a7-k-way-merge, a7-min-heap, a7-priority-queues, a9-subsets, a4-merge-lists, c1-priorityqueue]
companies: []
timeToSolve: 45
---

## 1. Problem restatement

You are given n integers, which may be negative. Every subset of them has a sum, and the empty subset has the sum 0. That makes 2^n sums. Print the k smallest of them in increasing order. Sums that occur several times are printed several times, once for each subset.

**Example 1** (the CSES example)

- Input: `4 9` / `1 6 3 -3`
- Output: `-3 -2 0 0 1 1 3 3 4`
- Why: the smallest sum is −3, from the subset {−3}. Then −2 from {1, −3}. The sum 0 occurs twice: the empty subset and {3, −3}. The sum 1 occurs twice as well: {1} and {1, 3, −3}. The 3 comes from {3} and from {6, −3}, and the 4 from {1, 3}. A second 4, from {1, 6, −3}, would be number ten.

**Example 2** (an extra example)

- Input: `3 8` / `1 3 6`
- Output: `0 1 3 4 6 7 9 10`
- Why: k = 8 = 2^3, so all sums are printed.

**What the problem statement guarantees**

- 1 ≤ n ≤ 2 · 10^5.
- 1 ≤ k ≤ min(2^n, 2 · 10^5).
- −10^9 ≤ x_i ≤ 10^9.
- Input: n and k on the first line, the n integers on the second. Output: k integers.
- Time limit: 1 second (memory limit 512 MB).

## 2. Practice first: try it before reading on

If you have not solved this yet, stop here and try it. This is a hard problem with a short program. Most of the time goes into one question: how do you get the next sum without looking at all the others? Everything below this section stays hidden until you ask for it.

**How to practise**

1. Set a timer for 45 minutes and talk out loud.
2. Write the direct solution for small n. You will need it to check everything else.
3. Now assume that no number is negative. Write down the four smallest sums for `1 3 6` without listing all eight. What did you have to compare?
4. Go back to negative numbers. What is the smallest sum of all, and which subset has it?
5. Trace your final idea on Example 1.

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> Find the subset with the smallest sum first. Every other subset differs from it in some numbers. What does each such difference do to the sum: can it ever go down?

> [!HINT] Hint 2: the kind of tool you need
> Sort the absolute values. Now every subset is "the smallest sum plus some of these steps". Take subsets in increasing order from a min-heap. After you take one, add a few larger ones that come from it. How few are enough, if no subset may be missed?

> [!HINT] Hint 3: almost the whole plan
> Start with the smallest sum and no steps. Then keep pairs (sum, index i of the largest step used). From such a pair, go to two others: also use step i + 1, or use step i + 1 instead of step i. Take the smallest pair from the heap k − 1 times.

**Check yourself before revealing the walkthrough**

- [ ] My program prints `-3 -2 0 0 1 1 3 3 4` for Example 1, with both zeros
- [ ] I can explain why no subset is produced twice
- [ ] I can explain why no smaller sum can appear after a larger one was printed
- [ ] It works when all numbers are negative, and when all are 0

## 3. Interview script: understand the problem (≈5 min)

**Me:** I print the k smallest of all 2^n subset sums. Are these sums of subsets, or different sum values? If two subsets both give 0, do I print 0 twice?

**Interviewer:** Twice. Each subset counts.

**Me:** And the empty subset counts too, with 0. Then for the example 1, 6, 3, −3: the smallest is −3. Taking the 1 as well gives −2. Then 0 from the empty subset and 0 from 3 and −3. That matches the expected output so far.

**Interviewer:** Yes. What do you make of the sizes?

**Me:** n is up to 200,000, so listing subsets is impossible. But k is at most 200,000 too. I only need k sums, and I should do little more work than printing them. So I want a way to go from one sum to the next larger one.

**Interviewer:** What makes that hard?

**Me:** Two things. With negative numbers, adding an element can make the sum smaller, so "start with nothing and add" doesn't go upwards. And the same subset can be reached in many ways: 1 then 3, or 3 then 1. If I produce candidates carelessly, I get duplicates, and I can't remove them by comparing sums, because equal sums of different subsets have to stay.

**Interviewer:** Good. How large do the sums get?

**Me:** 200,000 times 10^9 is 2 · 10^14, in both directions. So `long` for sums.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| 1 ≤ n ≤ 2 · 10^5 | Subsets cannot be listed, except for n up to about 20. Sorting the numbers is cheap. |
| 1 ≤ k ≤ min(2^n, 2 · 10^5) | There are always enough subsets. O(k log k) fits, O(n · k) = 4 · 10^10 does not. |
| −10^9 ≤ x_i ≤ 10^9 | Negative numbers have to be handled. Sums reach ±2 · 10^14 and need `long`. |
| The empty subset counts, with sum 0 | The program must be able to print a 0 for it. |
| Output in increasing order | An algorithm that produces the sums in order needs no final sort. |
| Time limit 1 s | Up to 2 · 10^5 numbers in each direction: read fast and print once. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| Equal sums of different subsets are all printed | I must avoid duplicates of a subset, but keep duplicates of a sum. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| Two elements with the same value are different elements | For `2 2` there are four subsets, with the sums 0, 2, 2, 4. The count 2^n in the statement agrees. |
| The sums are printed on one line, separated by spaces | The sample output looks like this. |

### Edge cases I will keep in mind

- k = 1: only the smallest sum.
- n = 1 with k = 2: both sums, and the program must not look for a second element.
- All numbers negative: the smallest sum uses all of them, and 0 is the largest.
- Zeros: every sum occurs several times.
- Equal values.
- Values of 10^9: sums above the `int` range.

## 4. Think out loud: from first idea to best solution

> "Brute force makes all 2^n sums and sorts them. Better: add the elements one at a time and keep only the k smallest sums, O(n·k), which is still too slow. To do work only for printed sums, I use a min-heap and grow subsets from the smallest one. If each subset may add any later element, one pop can push n children. Those children are sorted among themselves, so two moves are enough: add the next step, or replace the last step by the next. That's O(n log n + k log k)."

### Approach 1: All subset sums, sorted (too slow)

#### What I say out loud

> "I build the sums of all subsets, sort them, and print the first k. It's correct by definition. It works for about 20 elements, and I'll use it to test the others."

#### Intuition

Start with the empty subset. Each new element x doubles the list: every subset known so far exists once without x and once with x.

#### Algorithm

1. `sums = [0]`.
2. For each element x: append `s + x` for every s already in the list.
3. Sort the list and print the first k values.

#### Why it is correct

- **Only valid answers:** every entry is the sum of one particular subset.
- **Cannot miss one:** each element is either in a subset or not, and the doubling step creates both versions. So each of the 2^n subsets appears exactly once. More on this in [[a9-subsets|the lesson on subsets]].

#### Dry run

Example 1, `1 6 3 -3`, k = 9:

| Element | The list afterwards |
|---|---|
| start | 0 |
| 1 | 0, 1 |
| 6 | 0, 1, 6, 7 |
| 3 | 0, 1, 6, 7, 3, 4, 9, 10 |
| −3 | 0, 1, 6, 7, 3, 4, 9, 10, −3, −2, 3, 4, 0, 1, 6, 7 |

Sorted: −3, −2, 0, 0, 1, 1, 3, 3, 4, 4, 6, 6, 7, 7, 9, 10. The first nine are printed: `-3 -2 0 0 1 1 3 3 4`.

#### Java code

```java title="Approach 1: all subset sums, sorted, O(n · 2^n) (only for small n)"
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
        in.nextToken();
        int k = (int) in.nval;
        int[] x = new int[n];
        for (int i = 0; i < n; i++) {
            in.nextToken();
            x[i] = (int) in.nval;
        }
        long[] sums = allSums(x);
        Arrays.sort(sums);
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < k; i++) out.append(sums[i]).append(' ');
        System.out.println(out);
    }

    /** The sums of all 2^n subsets. */
    static long[] allSums(int[] x) {
        long[] sums = new long[1 << x.length];           // sums[0] = 0 is the empty subset
        for (int i = 0; i < x.length; i++) {
            int size = 1 << i;                           // sums known so far
            for (int j = 0; j < size; j++) {
                sums[size + j] = sums[j] + x[i];         // the same subset, with x[i] added
            }
        }
        return sums;
    }
}
```

#### Time complexity

**O(n · 2^n)**. Building the list takes 2^n − 1 additions. Sorting 2^n values costs O(2^n · log 2^n) = O(n · 2^n). For n = 20 these are about 10^6 values. For n = 40 it would be 10^12, and n goes up to 200,000.

#### Space complexity

**O(2^n)** for the list.

#### The bridge to the next approach

> "Most of these sums are thrown away at the end. Could I throw them away earlier? Say I have the sums of all subsets of the first few elements, and one of them has k others that are at most as large. Every new element is added to all of them or to none in the same way, so those k stay at most as large. This sum can never lead to one of the first k. So after each element I keep only the k smallest."

### Approach 2: Add one element at a time, keep the k smallest (too slow)

#### What I say out loud

> "I keep a sorted list of the k smallest sums so far. With a new element x, the candidates are the old list and the old list plus x. Both are sorted, so I merge them and stop after k values. That's O(k) per element and O(n·k) in total. Good for moderate sizes, too slow for 200,000 times 200,000."

#### Intuition

Adding the same number x to every entry of a sorted list keeps it sorted. So each element needs only one merge of two sorted lists, like the [[a4-merge-lists|merge step of merge sort]], and we can stop as soon as k values are written.

Negative numbers need no special care here. The list with x can start below the other one, and the merge does not mind.

#### Algorithm

1. `sums = [0]`.
2. For each element x: merge `sums` with `sums + x` into a new list of at most k values.
3. Print the list. Since k ≤ 2^n, it has exactly k values at the end.

#### Why it is correct

**Invariant:** after i elements, the list holds the k smallest subset sums of these i elements (or all of them, if there are fewer).

Suppose a sum s was dropped earlier. Then there are k subsets with sums at most s in the list. For any later choice of elements, the same choice added to those k subsets gives k sums that are at most as large. So the subset that grew from s is not needed among the first k. The dropped entries are therefore never missed, also when later elements are negative, because both sides change by the same amount.

#### Dry run

Example 1, k = 9:

| Element x | Without x | With x | Merged, at most 9 |
|---|---|---|---|
| 1 | 0 | 1 | 0, 1 |
| 6 | 0, 1 | 6, 7 | 0, 1, 6, 7 |
| 3 | 0, 1, 6, 7 | 3, 4, 9, 10 | 0, 1, 3, 4, 6, 7, 9, 10 |
| −3 | 0, 1, 3, 4, 6, 7, 9, 10 | −3, −2, 0, 1, 3, 4, 6, 7 | −3, −2, 0, 0, 1, 1, 3, 3, 4 |

In the last row the merge stops after nine of the sixteen values.

#### Java code

```java title="Approach 2: merge with each element, keep k, O(n · k) (only for small n · k)"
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
        int k = (int) in.nval;
        long[] sums = {0};                               // the empty subset
        for (int i = 0; i < n; i++) {
            in.nextToken();
            sums = withElement(sums, (int) in.nval, k);
        }
        StringBuilder out = new StringBuilder();
        for (long sum : sums) out.append(sum).append(' ');
        System.out.println(out);
    }

    /** Merges "without x" (old) and "with x" (old, each plus x); keeps the k smallest sums. */
    static long[] withElement(long[] old, int x, int k) {
        long[] merged = new long[Math.min(k, 2 * old.length)];
        int a = 0;                                       // next sum without x
        int b = 0;                                       // next sum with x
        for (int i = 0; i < merged.length; i++) {
            if (b == old.length || a < old.length && old[a] <= old[b] + x) {
                merged[i] = old[a++];
            } else {
                merged[i] = old[b++] + x;
            }
        }
        return merged;
    }
}
```

#### Time complexity

**O(n · k)**. The list doubles until it has k entries, after about log₂ k elements. From then on every element costs a merge of k steps. At the limits that is 2 · 10^5 · 2 · 10^5 = 4 · 10^10 steps, a rough 400 seconds.

#### Space complexity

**O(k)**: the old list and the new one.

#### The bridge to the next approach

> "Can sorting rescue this? If I handle the numbers by absolute value and the next one is so large that it can't reach the first k any more, I can stop. For random values that happens early. But with 200,000 ones, the last ones still matter, so the worst case stays."

> "The real waste is that I compute k sums for every element, although I print only k sums in total. I'd like to produce the output directly: the smallest sum, then the next one, and so on, with a small amount of work for each. That's a job for a min-heap of candidates. For this I need a rule that leads from a printed subset to larger ones. 'Larger' is the difficulty, since adding a negative number goes down. So I begin at the bottom: the subset with the smallest sum."

### Approach 3: Min-heap, add any later step (too slow)

#### What I say out loud

> "The smallest sum takes all the negative numbers. From there, every change costs something: leaving out a negative number raises the sum by its absolute value, and so does taking a positive one. So I sort the absolute values and call them steps. Every subset is the smallest sum plus some set of steps. A heap gives me the smallest candidate, and from it I add each later step in turn. Correct, but one pop can push n candidates."

#### Intuition

**The shift.** Let `smallest` be the sum of all negative numbers. For Example 1 it is −3. Compare any subset with this one. For each element there are two cases:

| Element x | In the smallest subset? | Changing it | Effect on the sum |
|---|---|---|---|
| x < 0 | yes | leave it out | + \|x\| |
| x ≥ 0 | no | take it | + \|x\| |

So each element offers one **step** of size |x|, and a step never lowers the sum. Choosing a set of steps means choosing a subset of the original numbers, and each subset belongs to exactly one set of steps.

The problem is now: given numbers that are not negative, find the k smallest subset sums, and add `smallest` to each. For Example 1 the sorted steps are 1, 3, 3, 6. The step of size 3 that belongs to the −3 means "leave out the −3".

**The heap.** Since steps are not negative, a set of steps is never cheaper than the same set with one step removed. So we can grow sets from the empty one, and always continue with the cheapest set found so far. To avoid reaching {1, 3} both as "1, then 3" and as "3, then 1", steps are only added from left to right in the sorted order: a set may only grow by steps *behind* its last one.

#### Algorithm

1. Compute `smallest` and sort the steps.
2. Put (smallest, last = −1) into a [[a7-min-heap|min-heap]] ordered by sum. `last` is the index of the last step used.
3. Repeat k times: take the smallest entry and print its sum. For every index j > last, add the entry (sum + step[j], j).

#### Why it is correct

- **Only valid answers, no repeats:** a non-empty set of steps is only created from the set without its last step. That is one definite parent, so each set enters the heap at most once.
- **Cannot miss one:** starting from any set and removing its last step again and again leads back to the empty set, so every set is reachable.
- **Right order:** a child's sum is its parent's sum plus a step ≥ 0. At any moment, each set that is not printed yet is either in the heap or has an ancestor in the heap, whose sum is not larger. So the top of the heap is the smallest sum that is left.

#### Dry run

Example 1: `smallest` = −3, steps `1 3 3 6` with the indices 0 to 3. An entry is written as sum@last.

| Pop | Prints | Pushed | Heap size afterwards |
|---|---|---|---|
| −3@none | −3 | −2@0, 0@1, 0@2, 3@3 | 4 |
| −2@0 | −2 | 1@1, 1@2, 4@3 | 6 |
| 0@1 | 0 | 3@2, 6@3 | 7 |
| 0@2 | 0 | 6@3 | 7 |
| 1@1 | 1 | 4@2, 7@3 | 8 |
| 1@2 | 1 | 7@3 | 8 |
| 3@3 | 3 | nothing, index 3 is the last | 7 |
| 3@2 | 3 | 9@3 | 7 |
| 4@2 | 4 | 10@3 | 7 |

It prints `-3 -2 0 0 1 1 3 3 4`. Sixteen entries went in, nine came out, and seven were never needed.

#### Java code

```java title="Approach 3: heap, add every later step, O(n · k · log(n · k)) (only for small n · k)"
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
        int k = (int) in.nval;
        int[] step = new int[n];
        long smallest = 0;                               // the sum of all negative numbers
        for (int i = 0; i < n; i++) {
            in.nextToken();
            int x = (int) in.nval;
            if (x < 0) smallest += x;
            step[i] = Math.abs(x);
        }
        Arrays.sort(step);

        // {sum, index of the last step taken}; -1 = no step taken yet
        PriorityQueue<long[]> heap = new PriorityQueue<>((p, q) -> Long.compare(p[0], q[0]));
        heap.add(new long[] {smallest, -1});
        StringBuilder out = new StringBuilder();
        for (int printed = 0; printed < k; printed++) {
            long[] top = heap.poll();
            out.append(top[0]).append(' ');
            addEveryLaterStep(heap, top, step);
        }
        System.out.println(out);
    }

    /** One child for each step behind the last one taken: up to n - 1 pushes. */
    static void addEveryLaterStep(PriorityQueue<long[]> heap, long[] top, int[] step) {
        for (int j = (int) top[1] + 1; j < step.length; j++) {
            heap.add(new long[] {top[0] + step[j], j});
        }
    }
}
```

#### Time complexity

**O(n log n + n · k · log(n · k))** in the worst case. Each of the k pops can push up to n − 1 children, and each push costs the logarithm of the heap size. I counted for n = k = 2,000 with all values 1: after the last pop, 1,998,024 entries were still in the heap. At the limits, n · k is 4 · 10^10.

When the values differ a lot, fewer children are ever popped, but they are still pushed.

#### Space complexity

**O(n · k)** for the heap in the worst case. Here the memory fails before the time does.

#### The bridge to the next approach

> "Look at the children one pop creates: sum + step[last + 1], sum + step[last + 2], and so on. The steps are sorted, so these children are sorted too. As long as the first of them hasn't been printed, the others can't be next. I don't have to push them yet."

> "So I have many sorted lists, one list of children per printed set, and I want the smallest front. That's a k-way merge: only the front of each list is in the heap, and when a front is taken, the next element of its list follows. Two things happen, then, when I pop a set. It opens its own list of children, so I push its first child. And it was itself a member of its parent's list, so I push the next member. The next member has the same steps except the last one, which moves one place to the right."

### Approach 4: Min-heap with two moves per subset (recommended)

#### What I say out loud

> "Each heap entry is a sum and the index of its last step. When I pop an entry with last index i, I push two entries: one that also takes step i + 1, and one that takes step i + 1 instead of step i. Every non-empty set of steps is created exactly once this way, and never before a smaller one. So k pops with at most two pushes each: O(n log n + k log k)."

#### Intuition

This is Approach 3 with the pushes delayed. In [[a7-k-way-merge|a k-way merge]], the heap holds only the front element of each sorted list. Here the lists are the children of each set. For the steps 1, 3, 6 of Example 2:

```text
parent      its children, each with a later step added
no step     {1} = 1        {3} = 3        {6} = 6
{1}         {1 3} = 4      {1 6} = 7
{3}         {3 6} = 9
{1 3}       {1 3 6} = 10
```

Every row is sorted, because the added step grows from left to right. So the second entry of a row can wait until the first one is printed. The rows do not have to be stored either: the next entry can be computed from the current one, by exchanging its last step.

From a set whose last step has index i, there are two moves:

- **Extend:** also take step i + 1. The sum grows by `step[i+1]`.
- **Replace:** give back step i and take step i + 1. The sum grows by `step[i+1] − step[i]`, which is not negative, because the steps are sorted.

"Extend" opens the row of the set itself, "replace" goes one place to the right in the row it came from. For the same steps, the moves create this tree:

```mermaid title="All sets of the steps 1, 3, 6, each created once"
flowchart TD
  E["no step: 0"] --> A["1 → sum 1"]
  A -->|extend| AB["1 3 → sum 4"]
  A -->|replace| B["3 → sum 3"]
  AB -->|extend| ABC["1 3 6 → sum 10"]
  AB -->|replace| AC["1 6 → sum 7"]
  B -->|extend| BC["3 6 → sum 9"]
  B -->|replace| C["6 → sum 6"]
```

Notice three things. All eight sets are there. No set has two arrows pointing to it. And along every arrow the sum stays equal or grows.

An entry needs only the sum and the index of the last step. The other steps never change again, so there is no reason to store them.

#### Algorithm

1. Compute `smallest`, take absolute values, sort them into `step`.
2. Print `smallest`: that is the set with no step.
3. Push (smallest + step[0], 0).
4. Repeat k − 1 times: pop the entry (sum, i) with the smallest sum and print the sum. If i + 1 < n, push (sum + step[i+1], i + 1) and (sum − step[i] + step[i+1], i + 1).

The empty set is handled on its own, because it has no last step that could be replaced.

#### Why it is correct

**Each non-empty set is created exactly once.** Take a set S whose largest index is i.

- If i = 0, then S is {0}, which is pushed at the start. No move creates it, since moves lead to an index of at least 1.
- If i ≥ 1 and i − 1 is in S, then S can only come from an extend move, starting at S without i. A replace move to i would have removed i − 1.
- If i ≥ 1 and i − 1 is not in S, then S can only come from a replace move, starting at S with i − 1 in place of i. An extend move to i would have kept i − 1.

So each set has exactly one parent. The parent's largest index is i − 1, one smaller. Following parents therefore always ends at {0}, and no set is out of reach.

**No sum is printed too early.** Both moves add something that is not negative. So a child is never smaller than its parent.

**Invariant:** at the start of each round, every set that has not been printed is in the heap or has an ancestor in the heap. That ancestor's sum is at most as large. So the smallest entry in the heap is a smallest sum among all sets that are left. When we pop a set, its children enter the heap, and the invariant holds again.

**Enough entries:** the heap cannot run empty before k sums are printed, because k ≤ 2^n, and by the invariant every unprinted set has an entry that leads to it.

**The 30-second version:** "The sum of all negatives is the minimum. Every other subset adds some of the absolute values to it. I sort those and grow sets by their last index: either also take the next step, or take the next one instead of the last. Looking at whether i − 1 is in a set tells me which move made it, so each set has one parent. Both moves cost at least zero, so when the heap gives me the smallest entry, nothing smaller can still appear."

#### Dry run

Example 1: `smallest` = −3, steps `1 3 3 6`. The program prints −3 and pushes −2@0. The second column shows the indices of the steps in the set. The program does not store them.

| Pop | Set | Prints | Extend pushes | Replace pushes | Heap afterwards |
|---|---|---|---|---|---|
| −2@0 | 0 | −2 | 1@1 | 0@1 | 0@1, 1@1 |
| 0@1 | 1 | 0 | 3@2 | 0@2 | 0@2, 1@1, 3@2 |
| 0@2 | 2 | 0 | 6@3 | 3@3 | 1@1, 3@2, 3@3, 6@3 |
| 1@1 | 0, 1 | 1 | 4@2 | 1@2 | 1@2, 3@2, 3@3, 4@2, 6@3 |
| 1@2 | 0, 2 | 1 | 7@3 | 4@3 | 3@2, 3@3, 4@2, 4@3, 6@3, 7@3 |
| 3@2 | 1, 2 | 3 | 9@3 | 6@3 | 3@3, 4@2, 4@3, 6@3, 6@3, 7@3, 9@3 |
| 3@3 | 3 | 3 | none | none | 4@2, 4@3, 6@3, 6@3, 7@3, 9@3 |
| 4@2 | 0, 1, 2 | 4 | 10@3 | 7@3 | 4@3, 6@3, 6@3, 7@3, 7@3, 9@3, 10@3 |

It prints `-3 -2 0 0 1 1 3 3 4`. The two zeros are different sets: one uses the first step of size 3, the other the second. In the original numbers, one is "take the 3 and keep the −3", the other "leave out the −3", the empty subset.

At first the heap holds only two or three entries, while Approach 3 had four after the first pop. Here the example is tiny. With n = 200,000 the first pop of Approach 3 pushes 200,000 entries, and this one still pushes two.

#### Java code

```java title="Approach 4: heap with extend and replace (O(n log n + k log k))"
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
        int k = (int) in.nval;
        int[] step = new int[n];
        long smallest = 0;                               // the sum of all negative numbers
        for (int i = 0; i < n; i++) {
            in.nextToken();
            int x = (int) in.nval;
            if (x < 0) smallest += x;
            step[i] = Math.abs(x);                       // at most 10^9, so it fits in an int
        }
        Arrays.sort(step);

        StringBuilder out = new StringBuilder();
        out.append(smallest);                            // no step taken
        // {sum, index of the last step taken}
        PriorityQueue<long[]> heap = new PriorityQueue<>((p, q) -> Long.compare(p[0], q[0]));
        heap.add(new long[] {smallest + step[0], 0});
        for (int printed = 1; printed < k; printed++) {
            long[] top = heap.poll();
            long sum = top[0];
            int last = (int) top[1];
            out.append(' ').append(sum);
            if (last + 1 < n) {
                heap.add(new long[] {sum + step[last + 1], last + 1});               // extend
                heap.add(new long[] {sum - step[last] + step[last + 1], last + 1});  // replace
            }
        }
        System.out.println(out);
    }
}
```

#### Time complexity

**O(n log n + k log k)**, in the worst case too.

- Sorting the steps: O(n log n).
- k − 1 rounds. Each has one pop and at most two pushes, and each heap operation costs O(log k), because the heap never has more than k entries.

At the limits that is about 6 · 10^5 heap operations with up to 18 levels each, around 10^7 simple steps, plus the sort. That is a rough tenth of a second.

The k numbers have to be printed and the n numbers read in any case, so O(n + k) is a lower bound for the whole program in the worst case.

#### Space complexity

**O(n + k)**: the array of steps and the heap. The heap starts with one entry and grows by at most one per round, so it holds at most k entries. The output text is not counted. It can have about 3 MB, since a sum has up to 16 characters.

## 5. Comparison table

n is the number of elements, k the number of sums to print.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. All sums, sorted | O(n · 2^n) | O(n · 2^n) | O(2^n) |
| 2. Keep the k smallest per element | O(n · k) | O(n · k), 4 · 10^10 at the limits | O(k) |
| 3. Heap, add any later step | O(n · k · log(n · k)) | O(n · k · log(n · k)) | O(n · k) |
| 4. Heap, extend and replace | O(n log n + k log k) | O(n log n + k log k), assuming the sort guarantees its part | O(n + k) |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. All sums | Correct by definition | Only for about 20 elements | Reference for tests |
| 2. Capped merge | Simple loops, no shift needed for negatives | Works through all k sums for each element | n · k up to about 10^7 |
| 3. Heap, all children | Easy to prove; shows the idea | The heap can grow to n · k entries | As a step towards Approach 4 |
| 4. Heap, two moves | Work depends on k, not on 2^n | The uniqueness argument must be understood | The answer to give |

## 6. Which solution to give, and when to stop optimizing

**The solution I recommend:** Approach 4. It is the only one here that fits the limits, and the code after the input is about fifteen lines.

**Is it optimal?** The program must read n numbers and print k numbers in sorted order. For k = n and non-negative input where all values are close together, printing the smallest sums includes sorting the values themselves. With comparisons alone, that needs about n log n steps in the worst case. So I would not look for a better bound in an interview.

**When another is better in practice:** for a small k, or for n · k up to about 10^7, Approach 2 needs no heap and no trick with absolute values, and its loops run over plain arrays. For testing, Approach 1.

**Where to stop:** at Approach 4. If the sums did not have to be sorted, there are methods that find the k smallest in O(k) after the preparation, but the output here is sorted, so they would not help.

## 7. Interview script: code it and test it

### What I say while coding

> "While reading, I add up the negative numbers. That's the smallest sum. I store the absolute value of each number as its step. An `int` is enough for a step, a sum needs `long`."

> "I print the smallest sum first and push the set that uses only step 0. n is at least 1, so step 0 exists."

> "The loop starts at 1, because one sum is already printed. Then pop, print, and push the two moves if there is a next index."

> "In the comparator I use `Long.compare` on the sums. The index doesn't matter for the order."

### Testing out loud

**Example 1 (normal case):** traced in section 4. It prints `-3 -2 0 0 1 1 3 3 4`.

**Example 2, all sums:** `3 8` / `1 3 6`. The pops are 1@0, 3@1, 4@1, 6@2, 7@2, 9@2, 10@2. The last pop leaves the heap empty, and the loop ends at the same moment. It prints `0 1 3 4 6 7 9 10`.

**k = 1:** `1 1` / `5`. It prints `0`, and the loop does not run.

**n = 1, k = 2:** `1 2` / `-5`. `smallest` = −5, step 5. It prints −5, pops 0@0 and prints 0. Index 1 does not exist, so nothing is pushed. Output: `-5 0`.

**All negative:** `2 4` / `-1 -2`.

| Pop | Prints | Heap afterwards |
|---|---|---|
| start | −3 | −2@0 |
| −2@0 | −2 | −1@1, 0@1 |
| −1@1 | −1 | 0@1 |
| 0@1 | 0 | empty |

Output: `-3 -2 -1 0`. The last one is the empty subset, with both steps taken.

**Zeros:** `2 4` / `0 0`. Every entry has the sum 0: first the empty set, then 0@0, then the two entries 0@1. Output: `0 0 0 0`, one for each of the four subsets.

**Equal values:** `3 5` / `2 2 2`. The pops are 2@0, 2@1, 2@2 and 4@1. Output: `0 2 2 2 4`. The three 2s are three different subsets.

**Large values:** `3 8` with three times 1000000000. Output: `0`, three times `1000000000`, three times `2000000000`, then `3000000000`, which is above the `int` range.

**Official tests:** the site stores one of the nine official tests, and it is Example 1. All four programs pass it. The other sizes I checked with my own tests, against the brute force and against inputs with a known answer.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 5 min | Equal sums, the empty subset, negative numbers, sizes |
| Brute force and capped merge | 6 min | Say both, give O(n·k), do not write them |
| The shift | 5 min | Smallest sum, absolute values as steps |
| Heap and two moves | 10 min | Children are sorted; extend and replace |
| Prove uniqueness | 4 min | "Is i − 1 in the set?" |
| Code | 6 min | About fifteen lines after the input |
| Test | 4 min | Example 1, n = 1, all negative |
| Follow-ups | 5 min | Fixed size, printing the subsets |

Spend the most time on the two moves. When they are right, the code follows directly.

**When stuck on negative numbers:** solve the problem for non-negative numbers first and say so. The shift can be added afterwards with two lines.

**When stuck on duplicates:** write down all sets of three steps and draw an arrow from each set to the one it should come from. Every set needs exactly one incoming arrow. The rule usually becomes visible in the drawing.

**If the two moves do not come:** present Approach 3 with its proof and say what is wrong with it: too many children per pop. That is a correct solution with a named bottleneck, and the interviewer can help from there.

## 9. Interviewer challenges

### About the idea

#### Why can you work with absolute values? The input has negative numbers.

**What they are testing:** whether the shift is an exact translation.

**How to reason:** compare each subset with the subset of all negative numbers, element by element.

**What I say:** "The smallest sum takes every negative number and nothing else. Any other subset differs from it in some elements. If it leaves out a negative x, the sum goes up by |x|. If it takes a positive x, the sum goes up by |x| as well. So each subset corresponds to exactly one set of steps, and its sum is the minimum plus those steps. The order of the sums stays the same."

**Nuance:** a zero can be counted on either side. Its step is 0, and it creates two subsets with equal sums, which is right.

#### How do you know that no subset appears twice, and none is missing?

**What they are testing:** the central proof.

**How to reason:** go backwards from a finished set to its only possible parent.

**What I say:** "Take a set with largest index i. If i − 1 is also in the set, the last move was an extend, because a replace would have removed i − 1. If i − 1 isn't in it, the last move was a replace. So there is exactly one parent, and its largest index is i − 1. After i such steps back I'm at the set {0}. So each set has exactly one way to be created."

**Nuance:** this is about indices, not values. With two equal steps, the sets {1} and {2} have the same sum and are still different, and both must be printed.

#### Why not "take the next step" and "skip the next step"? That is the usual way to list subsets.

**What they are testing:** whether you see what a heap entry has to stand for.

**How to reason:** look at which subset a "skip" entry represents.

**What I say:** "After a skip, the set hasn't changed. The entry stands for the same subset as its parent, with the same sum. If I print every entry I pop, that subset is printed again. On the example, this version prints −3 −2 −2 −2 −2 1 1 1 1. The replace move avoids that, because each entry is a new subset."

**Nuance:** you could print only entries that were created by a take move. Then there can be long chains of skips between two printed sums, for example with many large equal values, and the number of pops is no longer bounded by k.

### About the order of the output

#### Could the heap ever print a sum too early?

**What they are testing:** the order argument, and where sorting is needed.

**How to reason:** find the moment at which a smaller sum could appear later.

**What I say:** "Only if a child could be smaller than its parent. Extend adds a step that is at least 0. Replace adds step[i+1] − step[i], and that is at least 0 because the steps are sorted. So everything that will ever come out of the entries in the heap is at least as large as the smallest entry now."

**Nuance:** both conditions are needed. Without the sorting, Example 1 comes out as −3 −2 3 0 0 3 4 1 1.

#### Is `Long.compare` really necessary, or would `(int) (p[0] - q[0])` do?

**What they are testing:** care with comparators.

**How to reason:** ask how far apart two entries of the heap can be.

**What I say:** "I use `Long.compare`, because it is correct without any argument. The cast is a known trap: a difference above 2^31 changes its sign."

**Nuance:** in this program the cast would happen to work. Every push adds at most 10^9 to a sum that was the minimum at that time, so two entries in the heap never differ by more than 10^9. I would not rely on that, since a change of the limits would break it silently.

## 10. Follow-up questions the interviewer might ask

**"Only subsets with exactly m elements."**
Extending changes the size, so other moves are needed. This is [[cses-k-subset-sums-ii|K Subset Sums II]]: O(n log n + k log k) again.

**"Print the subsets, not only the sums."**
Store with each entry a link to its parent and the kind of move. To write down a set, follow the links: at an extend, note the parent's last index as well; at a replace, forget it. O(largest index) per printed set, plus O(k) space for the links.

**"The k largest sums."**
Negate all numbers, run the same program, and negate the output. O(n log n + k log k). Or start at the sum of all positive numbers and subtract the steps.

**"k is not known in advance. The caller asks for the next sum again and again."**
The heap already works that way: `next()` pops one entry and pushes two. The t-th call costs O(log t), and the memory grows by at most one entry per call.

**"Only the k-th sum, with very little memory."**
Search for the value with binary search. For a limit T, count the sets of steps with a sum of at most T by walking through the sorted steps, and stop at k. Each count takes O(k) steps, so the total is O(n log n + k log R), where R is the sum of all steps. Beyond the steps, the memory is the depth of the walk. That depth can reach k when many steps are 0, so the walk needs its own stack.

**"Different sums only, no repeats."**
Skip a popped sum that equals the last printed one. This is correct, but the number of pops is no longer limited by k: with n zeros, all 2^n sets have the same sum. For small values, a table of reachable sums is the better tool, as in [[cses-money-sums|Money Sums]].

**"n is in the millions, and k is small."**
A set in the output never uses the step with index k − 1 or higher in sorted order, unless a set with an equal sum could take its place: the empty set and the k − 1 single smaller steps all come first. So the k − 1 smallest absolute values are enough. A max-heap of that size finds them in O(n log k), without sorting everything.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Starting from the empty subset although there are negative numbers.** Using the raw values, sorted, with no shift prints `0 -3 -2 0 1 1 3 3 4` for Example 1 (verified): the smallest sum comes second.
- **Shifting without taking absolute values.** The program then steps downwards: `-3 -6 -5 -3 -2 -2 0 0 1` (verified). The sum −6 does not exist.
- **Removing repeated sums.** A set of seen sums drops real answers: Example 1 with k = 7 prints `-3 -2 0 1 3 4 6` instead of `-3 -2 0 0 1 1 3` (verified).
- **Only one of the two moves.** With extend alone, the first three sums of Example 2 come out as `0 1 4` instead of `0 1 3` (verified). With replace alone, `4 5` / `1 3 3 6` prints `0 1 3 3 6` instead of `0 1 3 3 4` (verified).
- **Pushing all later steps and calling it O(k log k).** The number of pushes is what counts, and it can be n per pop.

### Implementation mistakes

> [!MISTAKE] "Skip" as a second move
> Pushing the unchanged sum with the next index prints the same subset several times: Example 2 gives `0 1 1 1 4 4 7 10` instead of `0 1 3 4 6 7 9 10` (verified).

- **Not sorting the steps.** Example 1 prints `-3 -2 3 0 0 3 4 1 1` (verified).
- **Forgetting the check `last + 1 < n`.** Already `1 2` / `-5` ends with an `ArrayIndexOutOfBoundsException` (verified).
- **Sums in an `int`.** With three values of 10^9, the sixth of the eight numbers printed is `-1294967296`, and 3000000000 is missing (verified).
- **Forgetting the empty subset.** It has no last step, so it does not come out of the moves and has to be printed separately.
- **Printing with one `println` per number.** k is up to 2 · 10^5. Collect the output in a `StringBuilder` and print once.

## 12. Pattern recognition

**The pattern:** produce the k smallest results out of far too many, in order, with a min-heap. Define a parent for each result so that parents are never larger and each result has exactly one. Then popping a result and pushing its few children is enough.

**Signals in the problem statement:**

- "The k smallest" of a set that is much too large to list, with k small enough to print.
- Each result is built from sorted ingredients, so there is a natural next larger one.
- Equal values count separately, so results must be told apart by how they are built.

**Related problems in this list:**

- [[cses-k-subset-sums-ii|K Subset Sums II]]: the same frame for subsets of a fixed size, with different moves.
- [[nc-merge-k-sorted-lists|Merge k Sorted Lists]]: the heap of list fronts from which the two moves are derived.
- [[nc-subsets|Subsets]]: all subsets when n is small.
- [[cses-meet-in-the-middle|Meet in the Middle]]: subset sums for n up to 40 with a given target, not the k smallest.
- [[cses-k-subset-xors|K Subset Xors]]: the k smallest results again, but with xor, where sums and steps do not help and linear algebra does.

**Takeaway:** if a heap needs too many children per pop, sort the children. Then push only the first child and the next sibling.

## 13. 60-second revision card

**Key insight:** every subset sum is the sum of all negatives plus some of the absolute values. Over the sorted absolute values, each set is reached by exactly one chain of "also take the next" and "take the next instead of the last".

**Invariant:** every set that is not printed yet is in the heap or has an ancestor there with a sum that is not larger. So the smallest entry is the next answer.

**Complexity:** O(n log n + k log k) time, O(n + k) space.

**Code skeleton:**

```java title="K Subset Sums I, extend and replace"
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
        int k = (int) in.nval;
        long[] step = new long[n];
        long smallest = 0;
        for (int i = 0; i < n; i++) {
            in.nextToken();
            step[i] = Math.abs((long) in.nval);
            if (in.nval < 0) smallest -= step[i];
        }
        Arrays.sort(step);
        StringBuilder out = new StringBuilder().append(smallest);
        PriorityQueue<long[]> heap = new PriorityQueue<>((p, q) -> Long.compare(p[0], q[0]));
        heap.add(new long[] {smallest + step[0], 0});
        while (--k > 0) {
            long[] top = heap.poll();
            int next = (int) top[1] + 1;
            out.append(' ').append(top[0]);
            if (next == n) continue;
            heap.add(new long[] {top[0] + step[next], next});
            heap.add(new long[] {top[0] - step[next - 1] + step[next], next});
        }
        System.out.println(out);
    }
}
```

**Main traps:**

- Shift by the sum of the negatives, then work with sorted absolute values.
- Print the empty set of steps separately, then start with step 0.
- Two moves: extend and replace, never "skip".
- `long` for sums, and keep equal sums.

**What to say in one breath:** "The smallest sum takes all negative numbers, and every other subset adds some of the absolute values to it. I sort those, and keep a min-heap of pairs: the sum and the index of the last value used. When I pop a pair, I print it and push two others, with the next value added or with the next value in place of the last one. Each subset has exactly one parent, and no move lowers the sum, so the output is sorted and complete: O(n log n + k log k)."
