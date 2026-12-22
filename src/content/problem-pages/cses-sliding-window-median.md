---
problemId: cses-sliding-window-median
title: Sliding Window Median
source: cses
sourceUrl: https://cses.fi/problemset/task/1076
difficulty: medium
patterns: [sliding-window, ordered-set, heap, fenwick-tree]
relatedLessons: [a7-running-median, a7-two-heap-pattern, c1-treemap, c1-priorityqueue, a2-sliding-window, a12-fenwick]
companies: []
timeToSolve: 40
---

## 1. Problem restatement

You get an array of n integers and a window size k. The window covers k neighbouring elements. It starts at the left end and moves one position to the right at a time, so there are n − k + 1 windows. For each window, print its **median**: the element in the middle when the k elements are sorted.

If k is even, two elements share the middle. This problem takes the **smaller** of the two. It does not take their average.

**Example 1** (the CSES example)

- Input: `8 3` on the first line, `2 4 3 5 8 1 2 1` on the second
- Output: `3 4 5 5 2 1`
- Why: the first window is `2 4 3`. Sorted it is `2 3 4`, and the middle is 3. The last window is `1 2 1`. Sorted it is `1 1 2`, and the middle is 1.

**Example 2** (an extra example with an even k and equal values)

- Input: `5 4` / `1 9 5 3 5`
- Output: `3 5`
- Why: `1 9 5 3` sorted is `1 3 5 9`. The two middle elements are 3 and 5, and the smaller is 3. `9 5 3 5` sorted is `3 5 5 9`. Both middle elements are 5.

**What the problem statement guarantees**

- 1 ≤ k ≤ n ≤ 2 · 10^5, so there is always at least one window.
- 1 ≤ x_i ≤ 10^9. Values may repeat.
- Output: n − k + 1 values, from left to right.
- Time limit: 1 second (memory limit 512 MB).

## 2. Practice first: try it before reading on

If you have not solved this yourself yet, stop here. Finding one median is easy. The work is in finding the next one without starting again, when one element has left and another has arrived. Everything below this section stays hidden until you ask for it.

**How to practise**

1. Set a timer for 40 minutes and talk out loud.
2. Write the slowest correct program first. Check it on Example 2, where k is even.
3. Count its steps for n = 2 · 10^5 and k = 10^5.
4. Write two neighbouring windows of Example 1 in sorted order, one below the other. What changed, and what stayed?
5. Trace your final idea on `6 3` / `5 5 1 5 1 1`. Equal values are where most programs fail.

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> Cut the sorted window in two parts at the median. When one element leaves and one arrives, how many elements have to change from one part to the other?

> [!HINT] Hint 2: the kind of tool you need
> You need the largest element of the lower part and the smallest element of the upper part. You must also be able to delete an element that sits anywhere in its part. Which structure from your language's library keeps its elements in order and can do all three quickly?

> [!HINT] Hint 3: almost the whole plan
> Keep two ordered sets of positions, compared by value and then by position. The lower set holds the (k + 1) / 2 smallest elements, so its last entry is the median. For each new element: delete the position that left from whichever set has it, add the new position to the lower set, move the largest of the lower set to the upper set, and if the lower set is now one short, move the smallest of the upper set back.

**Check yourself before revealing the walkthrough**

- [ ] My program prints `3 4 5 5 2 1` for Example 1 and `3 5` for Example 2
- [ ] It prints `5 5 1 1` for `6 3` / `5 5 1 5 1 1`
- [ ] I can say how my structure deletes the element that leaves, and what that costs
- [ ] I can say what my program does when the element that leaves has equal copies in the window

## 3. Interview script: understand the problem (≈3 min)

**Me:** For every window of k neighbours I print the middle element of the sorted window. With an even k there are two middle elements. Do you want the average?

**Interviewer:** No, the smaller of the two.

**Me:** Good, then every answer is an element of the window, and there is no rounding. In sorted order, counted from 1, it is element number (k + 1) / 2, rounded down. For k = 3 that is the second, for k = 4 also the second.

**Interviewer:** Right.

**Me:** Can values repeat?

**Interviewer:** Yes, as often as you like.

**Me:** Then I must be careful when an element leaves. If the window has three 5s and one leaves, two have to stay. Let me do the example by hand. The window 2 4 3 is 2, 3, 4 in order, so 3. Then the 2 leaves and a 5 arrives: 3, 4, 5, so 4. Then the 4 leaves, which is the median itself, and an 8 arrives: 3, 5, 8, so 5.

**Interviewer:** What did you notice?

**Me:** The sorted order hardly changes from one window to the next. One element goes out, one comes in, and the median moves by at most one place among the others. Sorting again throws that away. How large are n and k?

**Interviewer:** Up to 2 · 10^5, with one second.

**Me:** So k can be 10^5 with 10^5 windows. Touching every element of every window would be 10^10 steps. I need a cost per move that grows like a logarithm of k.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| 1 ≤ k ≤ n ≤ 2 · 10^5 | The work n · k is largest near k = n/2: about 10^10. That is too much for a second, so I aim for O(n log k). |
| 1 ≤ x_i ≤ 10^9 | Values fit in an `int`. They are too large to be used as array indices without renaming them first. |
| Even k: the smaller of the two middle values | The answer is always element number (k + 1) / 2 of the sorted window. No average, no fractions, no overflow from adding. |
| Output: n − k + 1 values | Up to 2 · 10^5 numbers. I collect them in one `StringBuilder` and print once. |
| Time limit 1 s, memory limit 512 MB | Reading must be fast. Memory is not a concern. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| Values may repeat, any number of times | A set of values is not enough. Two equal elements must be two separate entries. |
| Not the average | This differs from the well-known version of the task. The answer is an element. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| The numbers are separated by spaces or line breaks | My reader takes one number at a time and does not care where the lines end. |
| I may keep the whole array in memory | It is under 1 MB. It lets me look up values by position. |

### Edge cases I will keep in mind

- k = 1: every element is its own median.
- k = n: one window, one answer. With an even k the smaller middle counts.
- All values equal: every comparison is a tie.
- Equal values on both sides of the cut, and one of them leaves: `6 3` / `5 5 1 5 1 1`.
- The largest and the smallest value next to each other: `3 2` / `1000000000 1 1000000000`.
- n = 1.

## 4. Think out loud: from first idea to best solution

> "Sort every window: correct and far too slow. Keep one sorted window and repair it: much better, but each repair can shift the whole window. Then I notice that I only ever read one place, the middle. So I don't need full order. I need two halves and the border between them. Two heaps give me the border, but deleting from a heap is awkward. Two ordered sets give me the border and the deletion."

### Approach 1: Sort every window (too slow)

This rung is far over the limit for large k, so I would not submit it.

#### What I say out loud

> "I copy the k elements, sort the copy, and read the middle. It follows the definition word by word, so I trust it, and I'll test the other versions against it."

#### Intuition

Sorting puts the middle element in the middle. With indices starting at 0, the smaller middle has index (k − 1) / 2, rounded down.

| k | Sorted indices | (k − 1) / 2 |
|---|---|---|
| 3 | 0 **1** 2 | 1 |
| 4 | 0 **1** 2 3 | 1 |
| 5 | 0 1 **2** 3 4 | 2 |

#### Algorithm

1. For each start from 0 to n − k, copy the k elements that begin there.
2. Sort the copy.
3. Output the element with index (k − 1) / 2.

#### Why it is correct

- **Only valid answers:** the copy holds exactly the window's elements. After sorting, (k − 1) / 2 elements stand before the answer and k / 2 behind it. That is the definition of the smaller middle.
- **Cannot miss a window:** every start from 0 to n − k is used once, in order.

#### Dry run

Example 1: `2 4 3 5 8 1 2 1`, k = 3. The answer has index 1.

| start | Window | Sorted copy | Median |
|---|---|---|---|
| 0 | 2 4 3 | 2 **3** 4 | 3 |
| 1 | 4 3 5 | 3 **4** 5 | 4 |
| 2 | 3 5 8 | 3 **5** 8 | 5 |
| 3 | 5 8 1 | 1 **5** 8 | 5 |
| 4 | 8 1 2 | 1 **2** 8 | 2 |
| 5 | 1 2 1 | 1 **1** 2 | 1 |

Look at two neighbouring rows in the third column. All but one of the elements are the same.

#### Java code

```java title="Approach 1: sort every window (only for small windows)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;
import java.util.Arrays;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = nextInt(in), k = nextInt(in);
        int[] a = new int[n];
        for (int i = 0; i < n; i++) a[i] = nextInt(in);

        StringBuilder out = new StringBuilder();
        for (int start = 0; start + k <= n; start++) {
            out.append(medianBySorting(a, start, k)).append(' ');
        }
        System.out.println(out.toString().trim());
    }

    /** The lower median of a[start..start+k-1], found by sorting a copy. */
    static int medianBySorting(int[] a, int start, int k) {
        int[] window = Arrays.copyOfRange(a, start, start + k);
        Arrays.sort(window);
        return window[(k - 1) / 2];                  // the smaller of the two middles when k is even
    }

    static int nextInt(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;                        // a double holds every value up to 10^9 exactly
    }
}
```

`StreamTokenizer` reads numbers without creating a string for each one. `Scanner` would be a risk with 2 · 10^5 numbers and a limit of one second.

#### Time complexity

**O((n − k + 1) · k log k).** There are n − k + 1 windows, and sorting k elements takes about k log k steps. For n = 2 · 10^5 and k = 10^5 that is about 10^5 · 10^5 · 17 ≈ 1.7 · 10^11 steps. At a rough 10^8 simple steps per second, that is close to half an hour.

#### Space complexity

**O(k)**: one copy of the window at a time. The input array and the output are not counted.

#### The bridge to the next approach

> "Where is the waste? The next window has k − 1 of the same elements, already in order, and I throw that order away. What if I keep the sorted copy? Then one element must go out and one must come in. In a sorted array I can find both places by binary search. So let me repair the array instead of sorting it again."

### Approach 2: One sorted array, repaired at every move (at the limit)

This rung is correct, but its time at the largest sizes is about the whole limit. I would not rely on it.

#### What I say out loud

> "I keep the window in a sorted array. For each move I find the leaving value by binary search and close the gap, then I find the place for the new value and open a gap there. The median is always at the same index. Finding is fast. Shifting is linear, but it is a plain block copy."

#### Intuition

Example 1, the move where 4 leaves and 8 arrives:

```text
index        0    1    2
           +----+----+----+
sorted     | 3  | 4  | 5  |     4 leaves
           +----+----+----+
                    <---        close the gap: 5 moves left
           +----+----+
           | 3  | 5  |          8 arrives: it belongs at index 2
           +----+----+
           +----+----+----+
           | 3  | 5  | 8  |     the median is at index 1 again: 5
           +----+----+----+
```

Notice that the median's index never changes. Only the elements around it do.

[[a3-binary-search|Binary search]] finds a value in a sorted array by halving the range again and again. If the value is there several times, it may return any of the copies. That is fine here. Equal numbers look the same in the array, so it does not matter which copy goes.

#### Algorithm

1. Sort the first k elements. Output index (k − 1) / 2.
2. For i from k to n − 1:
   - find a[i − k] in the array and shift everything behind it one place to the left;
   - find where a[i] belongs among the remaining k − 1 values and shift everything from there one place to the right;
   - write a[i] into the gap;
   - output index (k − 1) / 2.

#### Why it is correct

**Invariant:** after each move the array holds the current window's elements in sorted order.

- Taking one element out of a sorted array and closing the gap leaves it sorted.
- The new value goes behind all smaller ones and in front of all larger ones, so the array is sorted again.
- The leaving value is always found, because it entered k moves earlier and has not been removed since.

#### Dry run

Example 1, k = 3. The first window sorted is `2 3 4`, so the first output is 3.

| i | Leaves | Shifted | Without it | Arrives | Goes to index | Shifted | Array after | Median |
|---|---|---|---|---|---|---|---|---|
| 3 | 2 | 2 | 3 4 | 5 | 2 | 0 | 3 4 5 | 4 |
| 4 | 4 | 1 | 3 5 | 8 | 2 | 0 | 3 5 8 | 5 |
| 5 | 3 | 2 | 5 8 | 1 | 0 | 2 | 1 5 8 | 5 |
| 6 | 5 | 1 | 1 8 | 2 | 1 | 1 | 1 2 8 | 2 |
| 7 | 8 | 0 | 1 2 | 1 | 0 | 2 | 1 1 2 | 1 |

Output: `3 4 5 5 2 1`. In row 7 the new 1 goes in front of the old 1. It could also go behind it. The array would look the same.

#### Java code

```java title="Approach 2: one sorted array, repaired by shifting (O(n · k))"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;
import java.util.Arrays;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = nextInt(in), k = nextInt(in);
        int[] a = new int[n];
        for (int i = 0; i < n; i++) a[i] = nextInt(in);

        int[] sorted = Arrays.copyOf(a, k);          // the first window, then always the current one
        Arrays.sort(sorted);
        StringBuilder out = new StringBuilder();
        out.append(sorted[(k - 1) / 2]).append(' ');
        for (int i = k; i < n; i++) {
            replace(sorted, a[i - k], a[i]);
            out.append(sorted[(k - 1) / 2]).append(' ');
        }
        System.out.println(out.toString().trim());
    }

    /** Takes one copy of `leaving` out of the sorted array and puts `entering` in, by shifting. */
    static void replace(int[] sorted, int leaving, int entering) {
        int last = sorted.length - 1;
        int gap = Arrays.binarySearch(sorted, leaving);          // any copy will do
        System.arraycopy(sorted, gap + 1, sorted, gap, last - gap);   // close the gap: last values remain
        int at = Arrays.binarySearch(sorted, 0, last, entering);
        if (at < 0) at = -at - 1;                                // not found: this is where it belongs
        System.arraycopy(sorted, at, sorted, at + 1, last - at); // open a gap
        sorted[at] = entering;
    }

    static int nextInt(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;                        // a double holds every value up to 10^9 exactly
    }
}
```

`Arrays.binarySearch` returns a negative number when the value is missing: −(insertion point) − 1. The line `at = -at - 1` turns that back into the index where the value belongs.

#### Time complexity

**O(k log k + (n − k) · k).** The first sort is k log k. Each of the n − k moves does two binary searches, O(log k), and two shifts of up to k − 1 elements each.

I counted the shifted elements for n = 2 · 10^5 and k = 10^5: about 10^10, for random values as well as for increasing ones. By the rough guide of 10^8 steps per second that would be 100 seconds. It is far faster, because `System.arraycopy` moves a whole block of memory at once. Measured: 1.0 s (median of 7 runs of the whole program, random values, OpenJDK 17 on a laptop with other work going on). So it is surprisingly quick, and still right at the limit of 1 s. For k = 1000 the same program needed about 0.1 s.

#### Space complexity

**O(k)**: the sorted array.

#### The bridge to the next approach

> "The search takes about 17 steps, the shift up to 10^5. What does the shift buy me? It keeps every element in its exact place. But I read only one place: the middle. Whether the smallest elements are in order among themselves never matters. So I could keep two groups: the smaller half, where I need only the largest, and the larger half, where I need only the smallest. 'Give me the largest of a changing group' is what a heap does. That's the running-median idea. The new difficulty is that elements also leave."

### Approach 3: Two heaps with lazy deletion

#### What I say out loud

> "A max-heap for the smaller half, a min-heap for the larger half. The top of the first one is the median. For an element that leaves, I can't dig it out of a heap cheaply. So I leave it in there, stop counting it, and throw it away when it comes to the top."

#### Intuition

A [[c1-priorityqueue|heap]] (Java's `PriorityQueue`) shows its top element at once and repairs itself in O(log size) steps after an insertion or after its top is taken. Without deletions, two heaps solve the [[a7-running-median|running median]]:

- `low` holds the (k + 1) / 2 smallest elements, with the **largest** on top. That top is the median.
- `high` holds the others, with the **smallest** on top.

An element that leaves the window can be anywhere inside its heap. `PriorityQueue.remove(Object)` would look through the whole heap for it, which is linear. So use **lazy deletion**: leave the dead entry where it is. It does no harm until it reaches the top, and only then is it removed.

This works if you can recognise a dead entry. Store positions, not values. At step i, a position ≤ i − k has left the window.

Example 1 after step 4. The window is `3 5 8`, at positions 2 to 4. Entries are written `value@position`:

```text
low  (largest on top)          high (smallest on top)

   5@3   <- median                8@4
   4@1      left the window
   3@2
   2@0      left the window
```

(A heap is not sorted inside. The list is sorted here to make it readable. Only the top is certain.) `low` has four entries, but only two of them are alive: 5@3 and 3@2. So `low.size()` is the wrong number to balance by. I count the live entries of `low` separately.

#### Algorithm

Let `need = (k + 1) / 2`. For each position i:

1. If position i − k was in `low`, lower the live count of `low` by one.
2. Add i to `low`. Remove dead entries from the top of `low`. Move the top of `low` to `high`.
3. If `low` now has fewer than `need` live entries, remove dead entries from the top of `high` and move the top of `high` to `low`.
4. If the first window is complete, remove dead entries from the top of `low` and output the value on top.

#### Why it is correct

**Invariant:** after step 3, the live entries of `low` are the `need` smallest elements of the window, and the live entries of `high` are the others. (While the first window fills up, `low` takes everything until it has `need` entries.)

- **The order holds.** Step 2 sends the largest live entry of `low` up, so nothing left in `low` is larger than anything in `high`. Step 3 brings the smallest live entry of `high` down, which keeps that true.
- **The number holds.** One element leaves per step, so `low` lacks at most one entry. Step 3 fills that place.
- **Dead entries never count.** Before each read or move, the loop `dropExpired` removes them from the top.

#### Dry run

Example 1, k = 3, `need` = 2. A cross (✗) marks entries that have left the window but are still in the heap. Entries are listed in sorted order.

| i | a[i] | Leaves | Goes up | Comes down | low | high | Median |
|---|---|---|---|---|---|---|---|
| 0 | 2 | | 2@0 | 2@0 | 2@0 | | |
| 1 | 4 | | 4@1 | 4@1 | 2@0, 4@1 | | |
| 2 | 3 | | 4@1 | | 2@0, 3@2 | 4@1 | 3 |
| 3 | 5 | 2@0 | 5@3 | 4@1 | ✗2@0, 3@2, 4@1 | 5@3 | 4 |
| 4 | 8 | 4@1 | 8@4 | 5@3 | ✗2@0, 3@2, ✗4@1, 5@3 | 8@4 | 5 |
| 5 | 1 | 3@2 | 5@3 | 5@3 | 1@5, ✗2@0, ✗3@2, ✗4@1, 5@3 | 8@4 | 5 |
| 6 | 2 | 5@3 | 2@6 | 2@6 | 1@5, ✗2@0, 2@6 | 8@4 | 2 |
| 7 | 1 | 8@4 | 2@6 | | 1@5, 1@7 | 2@6, ✗8@4 | 1 |

Look at step 6. The 5@3 on top is dead now, so it goes, and then 4@1 and 3@2 come to the top one after the other and go too. In step 7, the 2@0 is on top when the median is read. Without the cleaning in step 4 of the algorithm, the output would be 2 instead of 1.

#### Java code

```java title="Approach 3: two heaps with lazy deletion"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;
import java.util.Comparator;
import java.util.PriorityQueue;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = nextInt(in), k = nextInt(in);
        int[] a = new int[n];
        for (int i = 0; i < n; i++) a[i] = nextInt(in);

        Comparator<Integer> order = Comparator.comparingInt((Integer i) -> a[i]).thenComparingInt(i -> i);
        PriorityQueue<Integer> low = new PriorityQueue<>(order.reversed());   // largest on top
        PriorityQueue<Integer> high = new PriorityQueue<>(order);             // smallest on top
        boolean[] inLow = new boolean[n];
        int need = (k + 1) / 2;                      // low must hold this many live positions
        int lowLive = 0;                             // how many it holds now

        StringBuilder out = new StringBuilder();
        for (int i = 0; i < n; i++) {
            int gone = i - k;                        // positions <= gone have left the window
            if (gone >= 0 && inLow[gone]) lowLive--;

            low.add(i);
            dropExpired(low, gone);
            int up = low.poll();                     // the largest live one of low and the new element
            high.add(up);
            if (up != i) {                           // i stays in low, up leaves it: same live count
                inLow[i] = true;
                inLow[up] = false;
            }
            if (lowLive < need) {
                dropExpired(high, gone);
                int down = high.poll();
                low.add(down);
                inLow[down] = true;
                lowLive++;
            }
            if (i >= k - 1) {
                dropExpired(low, gone);
                out.append(a[low.peek()]).append(' ');
            }
        }
        System.out.println(out.toString().trim());
    }

    /** Removes positions that have left the window, but only while they are on top. */
    static void dropExpired(PriorityQueue<Integer> heap, int gone) {
        while (!heap.isEmpty() && heap.peek() <= gone) heap.poll();
    }

    static int nextInt(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;                        // a double holds every value up to 10^9 exactly
    }
}
```

`order.reversed()` turns the min-heap order into a max-heap order. The comparator looks up `a[i]`, so the heaps hold positions but are sorted by value.

#### Time complexity

**O(n log n).** Each of the n steps adds at most three entries to the heaps, and an entry can be removed only once after it was added. So there are at most 3n additions and 3n removals in total. A position is in at most one heap at a time, so a heap never has more than n entries, and each operation costs O(log n).

It is log n and not log k, because dead entries can pile up. I counted them: with increasing values, n = 2 · 10^5 and k = 3, all 200,000 positions were still in the two heaps at the end. Measured 0.24 s at n = 2 · 10^5, k = 10^5 (same setup as before).

#### Space complexity

**O(n)** in the worst case: up to n boxed positions in the heaps, and one `boolean` per position.

#### The bridge to the next approach

> "This is fast enough. But I pay for the missing deletion with extra bookkeeping: a live count, a flag for each position, and three places where I must clean the top. Forget one, and small tests still pass. What would make this disappear? A structure that shows its largest and smallest element *and* deletes any given element. That's a balanced search tree, Java's `TreeSet`. Then each half holds exactly what it should."

### Approach 4: Two ordered sets of positions (recommended)

#### What I say out loud

> "Same two halves, but in `TreeSet`s. They hold positions, sorted by value, with the position as tie-breaker. So equal values are separate entries, and I can delete exactly the one that leaves. Every move is a few tree operations: delete, add, one up, maybe one down. O(log k) each."

#### Intuition

A [[c1-treemap|TreeSet]] keeps its entries in sorted order in a balanced tree. Adding, deleting, and finding the first or last entry all take O(log size) steps.

A `TreeSet` treats two entries as the same if its comparator returns 0. With a comparator that looks only at values, a second 5 would not be added at all. So the comparator goes on to the position when the values are equal. Two different positions never compare as equal.

Put the sorted window on a line and cut it after `need = (k + 1) / 2` entries. This is the window `3 5 8` of Example 1:

```text
        low (need = 2)      |   high
     3@2         5@3        |   8@4
                  ^         |    ^
             low.last()     |   high.first()
             = the median   |
```

Notice that, apart from the new element, only the two entries next to the cut can change sides. The diagram shows all the ways an entry can go during one move:

```mermaid title="One move of the window"
flowchart LR
    N["a[i] arrives"] -->|"always into low"| L["low: the need smallest"]
    L -->|"always: its largest"| H["high: the rest"]
    H -->|"if low is one short: its smallest"| L
    L -->|"a[i - k], if it is here"| G["out of the window"]
    H -->|"otherwise from here"| G
```

The arrow "always into low, then the largest goes up" replaces a decision. I do not have to compare the new value with anything. If it is large, it goes straight on to `high`. If it is small, it stays and pushes another one up.

#### Algorithm

For each position i:

1. If i ≥ k, delete position i − k from `low`. If it was not there, delete it from `high`.
2. Add i to `low`. Take the last entry of `low` out and add it to `high`.
3. If `low` has fewer than `need` entries, take the first entry of `high` out and add it to `low`.
4. If i ≥ k − 1, output the value of the last entry of `low`.

#### Why it is correct

**Invariant:** after step 3, `low` holds the `need` smallest elements of the window and `high` holds the rest. "Smaller" means smaller value, or equal value and earlier position. While the first window fills up, `low` holds the `need` smallest so far, or everything if there are fewer.

- **Deleting** an entry leaves every entry of `low` smaller than every entry of `high`. `low` may now be one short.
- **Adding through `low`:** the largest of `low` and the new element goes up. Whatever stays in `low` is smaller than it, and also smaller than all of the old `high`. So the order between the two sets still holds. The size of `low` has not changed.
- **Filling up:** if `low` is one short, the smallest of `high` is the right one to come down. One is enough, because only one element left.
- So `low` holds exactly the `need` smallest, and its last entry is element number (k + 1) / 2 of the sorted window: the median, and the smaller middle when k is even.

**Short spoken version (20–30 seconds):**

> "The window is cut into the (k + 1) / 2 smallest elements and the rest. Any new element passes through the lower set, and the largest one there goes up. So nothing in the lower set is ever larger than something in the upper set. If the lower set lost an element, the smallest of the upper set takes its place. So the last entry of the lower set is always the median."

#### Dry run

Example 1, k = 3, `need` = 2:

| i | a[i] | Deleted | Goes up | Comes down | low | high | Median |
|---|---|---|---|---|---|---|---|
| 0 | 2 | | 2 | 2 (low is short) | 2@0 | | |
| 1 | 4 | | 4 | 4 (low is short) | 2@0, 4@1 | | |
| 2 | 3 | | 4 | | 2@0, 3@2 | 4@1 | 3 |
| 3 | 5 | 2@0 from low | 5 | 4 | 3@2, 4@1 | 5@3 | 4 |
| 4 | 8 | 4@1 from low | 8 | 5 | 3@2, 5@3 | 8@4 | 5 |
| 5 | 1 | 3@2 from low | 5 | 5 | 1@5, 5@3 | 8@4 | 5 |
| 6 | 2 | 5@3 from low | 2 | 2 | 1@5, 2@6 | 8@4 | 2 |
| 7 | 1 | 8@4 from high | 2 | | 1@5, 1@7 | 2@6 | 1 |

Output: `3 4 5 5 2 1`. Compare the sets with the heaps of Approach 3: the medians are the same, and no dead entries are left. In step 5 the 5 goes up and comes back at once. That is the price for not comparing.

#### Java code

```java title="Approach 4: two ordered sets of positions"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;
import java.util.Comparator;
import java.util.TreeSet;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = nextInt(in), k = nextInt(in);
        int[] a = new int[n];
        for (int i = 0; i < n; i++) a[i] = nextInt(in);

        // Positions, ordered by value; equal values are ordered by position, so no two are "equal".
        Comparator<Integer> order = Comparator.comparingInt((Integer i) -> a[i]).thenComparingInt(i -> i);
        TreeSet<Integer> low = new TreeSet<>(order);     // the `need` smallest: its last is the median
        TreeSet<Integer> high = new TreeSet<>(order);    // the rest of the window
        int need = (k + 1) / 2;

        StringBuilder out = new StringBuilder();
        for (int i = 0; i < n; i++) {
            if (i >= k && !low.remove(i - k)) {          // a[i - k] leaves the half it is in
                high.remove(i - k);
            }
            low.add(i);                                  // a[i] enters through low ...
            high.add(low.pollLast());                    // ... and the largest of low moves up
            if (low.size() < need) {
                low.add(high.pollFirst());               // the smallest of high moves down
            }
            if (i >= k - 1) out.append(a[low.last()]).append(' ');
        }
        System.out.println(out.toString().trim());
    }

    static int nextInt(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;                        // a double holds every value up to 10^9 exactly
    }
}
```

`low.remove(i - k)` returns `false` when the position is not in `low`. That one call both asks and deletes.

#### Time complexity

**O(n log k)**, in the worst case too. Each of the n steps does at most seven changes: two attempts to delete, one entry in, one up (out and in), one down (out and in). Then it reads one last entry. Each set has at most k entries, so every operation costs O(log k). `TreeSet` guarantees this bound for adding and removing in its documentation.

For n = 2 · 10^5 and k = 10^5 with random values I counted 9.2 million comparisons. Measured 0.29 s for the whole program (median of 7 runs, OpenJDK 17, laptop with other work going on).

#### Space complexity

**O(k)**: the two sets together hold the window, one tree node per element. The input array has n values and is not counted.

#### The bridge to the alternative

> "This is what I would hand in. One thing is still not ideal: every element is an object in a tree. All values are known before I start, so I could rename them to 1, 2, 3, … and count in a plain array instead. That's worth knowing, because it also answers 'the 90th percentile' without changing anything."

### Alternative: Count per value in a Fenwick tree

Useful when speed matters, or when you are asked for a different rank in every window. It needs all values in advance.

#### What I say out loud

> "I replace every value by its rank among all values. Then the window is an array of counts. The median is the first rank where the running total of the counts reaches (k + 1) / 2. A Fenwick tree updates such counts and finds that rank, both in O(log n)."

#### Intuition

Example 1 has the distinct values 1, 2, 3, 4, 5, 8. They get the ranks 1 to 6. For the window `3 5 8`:

```text
rank            1    2    3    4    5    6
value           1    2    3    4    5    8
count           0    0    1    0    1    1
running total   0    0    1    1    2    3
                                    ^
                      first total >= 2: rank 5, the value 5
```

Adding up from the left would take up to m steps, where m is the number of distinct values. A [[a12-fenwick|Fenwick tree]] stores the sums of certain blocks of this array. With blocks of size 4, 2 and 1 you can skip a whole block at a time: if the block's total is still too small, the median lies behind it.

#### Algorithm

1. Sort a copy of all values and drop repetitions. The rank of a value is its place in this list, starting at 1.
2. For each i: add 1 at the rank of a[i], and if i ≥ k, subtract 1 at the rank of a[i − k].
3. If i ≥ k − 1, find element number `want = (k + 1) / 2`. Start in front of rank 1. For each block size from the largest power of two down to 1: if the next block holds fewer than `want` elements, skip it and subtract its count from `want`.
4. The answer is the value of the next rank.

#### Why it is correct

- Smaller value means smaller rank, so the order does not change by renaming.
- A block is skipped only if fewer than `want` elements lie in it. Then element number `want` is behind the block.
- After the block of size 1, no further skip is possible. So the next rank is the first one where the running total reaches the wanted number.

#### Dry run

Example 1, k = 3, `want` = 2 at the start of each search, m = 6. The block sizes are 4, 2, 1.

| i | Window | Counts of ranks 1–6 | Search | Rank | Median |
|---|---|---|---|---|---|
| 2 | 2 4 3 | 0 1 1 1 0 0 | skip ranks 1–2 (1 element), want 1 | 3 | 3 |
| 3 | 4 3 5 | 0 0 1 1 1 0 | skip 1–2 (0), skip 3 (1), want 1 | 4 | 4 |
| 4 | 3 5 8 | 0 0 1 0 1 1 | skip 1–4 (1), want 1 | 5 | 5 |
| 5 | 5 8 1 | 1 0 0 0 1 1 | skip 1–4 (1), want 1 | 5 | 5 |
| 6 | 8 1 2 | 1 1 0 0 0 1 | skip 1 (1), want 1 | 2 | 2 |
| 7 | 1 2 1 | 2 1 0 0 0 0 | no skip | 1 | 1 |

#### Java code

```java title="Alternative: ranks and a Fenwick tree"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;
import java.util.Arrays;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = nextInt(in), k = nextInt(in);
        int[] a = new int[n];
        for (int i = 0; i < n; i++) a[i] = nextInt(in);

        // Rename each value to its rank 1..m in sorted order.
        int[] sorted = a.clone();
        Arrays.sort(sorted);
        int m = 0;
        for (int i = 0; i < n; i++) {
            if (i == 0 || sorted[i] != sorted[i - 1]) sorted[m++] = sorted[i];
        }
        int[] rank = new int[n];
        for (int i = 0; i < n; i++) rank[i] = Arrays.binarySearch(sorted, 0, m, a[i]) + 1;

        int[] tree = new int[m + 1];                 // Fenwick tree: how many window elements per rank
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < n; i++) {
            change(tree, rank[i], +1);
            if (i >= k) change(tree, rank[i - k], -1);
            if (i >= k - 1) out.append(sorted[kthRank(tree, (k + 1) / 2) - 1]).append(' ');
        }
        System.out.println(out.toString().trim());
    }

    static void change(int[] tree, int r, int delta) {
        for (; r < tree.length; r += r & -r) tree[r] += delta;
    }

    /** The rank of the element that is number `want` (counted from 1) in sorted order. */
    static int kthRank(int[] tree, int want) {
        int r = 0;
        for (int step = Integer.highestOneBit(tree.length - 1); step > 0; step /= 2) {
            if (r + step < tree.length && tree[r + step] < want) {
                r += step;                           // this whole block comes before the one we want
                want -= tree[r];
            }
        }
        return r + 1;
    }

    static int nextInt(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;                        // a double holds every value up to 10^9 exactly
    }
}
```

#### Time complexity

**O(n log n)** in the worst case. Sorting and renaming take O(n log n). Each step does at most two updates and one search, each about log m steps with m ≤ n. Measured 0.15 s at n = 2 · 10^5 and k = 10^5 (same setup): about half the time of the two sets, because there are no tree nodes and no comparator calls.

#### Space complexity

**O(n)**: the sorted copy, the ranks and the tree, all plain `int` arrays.

## 5. Comparison table

n is the number of elements, k the window size.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Sort every window | O((n − k + 1) · k log k) | the same | O(k) |
| 2. Sorted array, shifting | O(k log k + (n − k) · k) | the same; about 1.0 s measured at k = n/2 | O(k) |
| 3. Two heaps, lazy deletion | O(n log n) | O(n log n) | O(n) |
| 4. Two ordered sets | O(n log k) | O(n log k) | O(k) |
| Alternative: Fenwick tree | O(n log n) | O(n log n) | O(n) |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Sort every window | Follows the definition | Hopeless for large k | To test the others; for a k of about 10 |
| 2. Sorted array | Little code, memory next to each other | n · k moves; at the limit for k near n/2 | When k is at most a few thousand |
| 3. Two heaps | Only needs a heap | Live count, flags, cleaning in three places | In a language without an ordered set |
| 4. Two ordered sets | Exact deletion, no dead entries, short proof | One tree node per element | The answer to give |
| Alternative: Fenwick tree | Fastest here; any rank, not only the median | Needs all values in advance | Fixed data, or many different ranks |

## 6. Which solution to give, and when to stop optimizing

**The solution I recommend:** Approach 4. Its invariant is one sentence, deletion is one call, and equal values need no special case.

**Is it optimal?** Up to the logarithm. Every element must be looked at in the worst case, so Ω(n) is a lower bound. For methods that only compare elements there is a stronger argument: such a method can be used to sort. Take a block of k/2 elements, with k/2 huge numbers in front of it and k/2 tiny ones behind it. While the window slides, the huge ones leave, the tiny ones arrive, and the block stays inside. So its elements become the median one after the other, from largest to smallest. For k = 4, the array `9 9 5 3 1 1` gives the medians 5, 3, 1. Sorting such a block by comparisons takes about k log k steps in the worst case, and an array of length n has room for about n / k blocks. That gives n log k, so no comparison method has a better order of growth.

**When another is better in practice:** the Fenwick tree runs in about half the time and is a good choice if you know it well. For small k, the sorted array of Approach 2 is short and fast.

**Where to stop:** at Approach 4. If the interviewer asks for more speed, describe the Fenwick tree in two sentences before writing it.

## 7. Interview script: code it and test it

### What I say while coding

> "The sets hold positions, not values. The comparator looks up the value first, and then compares positions. Without the second part, equal values would be lost."

> "`need` is (k + 1) / 2, rounded down. For k = 4 that's 2, so the last entry of `low` is the smaller middle."

> "Delete first, then add. `remove` tells me whether the position was in `low`, so I don't need to remember the side."

> "Every new element goes through `low`. That saves me the case distinction, and also the special case of an empty set."

### Testing out loud

**Example 1 (normal case):** traced in section 4. Prints `3 4 5 5 2 1`.

**Example 2, even k with equal values:** `5 4` / `1 9 5 3 5`, `need` = 2.

| i | a[i] | Deleted | Goes up | Comes down | low | high | Median |
|---|---|---|---|---|---|---|---|
| 0 | 1 | | 1 | 1 | 1@0 | | |
| 1 | 9 | | 9 | 9 | 1@0, 9@1 | | |
| 2 | 5 | | 9 | | 1@0, 5@2 | 9@1 | |
| 3 | 3 | | 5@2 | | 1@0, 3@3 | 5@2, 9@1 | 3 |
| 4 | 5 | 1@0 from low | 5@4 | 5@2 | 3@3, 5@2 | 5@4, 9@1 | 5 |

Prints `3 5`.

**Equal values on both sides of the cut:** `6 3` / `5 5 1 5 1 1`, `need` = 2.

| i | a[i] | Deleted | Goes up | Comes down | low | high | Median |
|---|---|---|---|---|---|---|---|
| 0 | 5 | | 5@0 | 5@0 | 5@0 | | |
| 1 | 5 | | 5@1 | 5@1 | 5@0, 5@1 | | |
| 2 | 1 | | 5@1 | | 1@2, 5@0 | 5@1 | 5 |
| 3 | 5 | 5@0 from low | 5@3 | 5@1 | 1@2, 5@1 | 5@3 | 5 |
| 4 | 1 | 5@1 from low | 1@4 | 1@4 | 1@2, 1@4 | 5@3 | 1 |
| 5 | 1 | 1@2 from low | 1@5 | 1@5 | 1@4, 1@5 | 5@3 | 1 |

Prints `5 5 1 1`. In step 3 there is a 5 in each set. The position says which one has to go.

**k = 1:** `3 1` / `7 3 9`. `need` = 1. Each step deletes the old element, and the new one goes up and comes back down. Prints `7 3 9`.

**k = n, even:** `4 4` / `4 1 3 2`. After the last step `low` is 1@1, 2@3 and `high` is 3@2, 4@0. Prints `2`, the smaller of 2 and 3.

**All values equal:** `5 3` / `6 6 6 6 6`. The positions decide every comparison. At the end `low` is 6@2, 6@3 and `high` is 6@4. Prints `6 6 6`.

**Smallest and largest value:** `3 2` / `1000000000 1 1000000000`. `need` = 1. `low` ends up with the 1 in both windows. Prints `1 1`.

**n = 1:** `1 1` / `42`. The element goes up and comes down. Prints `42`.

**Official tests:** every program on this page prints the expected output on all 12 official CSES tests stored with this site. They are small, with n ≤ 10. The tests for this page add inputs with n = 2 · 10^5.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 3 min | Even k, repeated values, sizes |
| Sorting and the sorted array | 5 min | Say why the shifts are the cost, and that only the middle is read |
| Two halves | 9 min | The cut, the two entries next to it, how an element leaves |
| Code | 10 min | About 20 lines after the input |
| Test | 8 min | Example 1, an even k, equal values, k = 1 |
| Follow-ups | 10 min | Average of the middles, percentiles, streams |

The step that needs time is the deletion. Do not start coding two heaps before you have said how an element leaves them. If you are stuck there, say what you are missing: "I need a heap that can delete any element." That sentence leads to a tree, or to lazy deletion.

If the order of the moves confuses you, draw the sorted window with the cut, and walk one element across it.

## 9. Interviewer challenges

### About the structure

#### Why not one ordered map from value to count?

**What they are testing:** whether you know what a library tree can and cannot tell you.

**How to reason:** ask how you would find the middle entry.

**What I say:** "A `TreeMap` with counts handles equal values well. But it can't tell me which entry is number 50,000. Java's tree doesn't store how many entries are below a node, so I'd have to walk there from one end, up to k steps. Two sets solve this by keeping the cut exactly at the median, so the answer is always at an end."

**Nuance:** a tree that stores subtree sizes can answer it. Java's library has none. The Fenwick tree over ranks plays that role here.

#### Why do you store positions and not values?

**What they are testing:** the handling of equal elements.

**How to reason:** find a window with two equal values and remove one.

**What I say:** "A set keeps one entry per different key. With values as keys, the window `1 1` would have one entry instead of two. If I drop the position from my comparator, `3 2` / `1 1 2` prints `1 2` instead of `1 1`. With positions, every element is its own entry, and I delete exactly the one that leaves."

**Nuance:** Example 2 still prints the right answer with that bug, although it has two 5s. A test with repeated values is not automatically a test of this bug.

#### Could you find the side of the leaving element by comparing it with the median?

**What they are testing:** care with ties.

**How to reason:** think of equal values in both sets, and ask which one is the oldest.

**What I say:** "If it's smaller than the median, it's in `low`, and if it's larger, it's in `high`. If it's equal, it depends on the tie-breaker. The leaving element is the oldest in the window. With my order, the earlier position comes first, so among equal values the oldest is the first one, and if any of them is in `low`, it is. So `a[i - k] <= median` would work. But it works for a subtle reason, so I prefer to ask the set."

**Nuance:** with the opposite tie-breaker, later position first, the comparison fails: `4 2` / `1 1 2 2` prints `1 1 1` instead of `1 1 2`. The version that asks the set is right with either order.

### About the cost

#### Your new element sometimes goes up and comes straight back. Isn't that wasteful?

**What they are testing:** whether you can weigh simplicity against constant factors.

**How to reason:** count the extra operations and compare with the total.

**What I say:** "Yes, it can cost up to four tree operations that a comparison would save. The order of growth stays O(log k) per move. In return, there is one path through the code, and it also works when a set is empty. At the largest size the program takes about 0.3 seconds, so I'd keep it."

**Nuance:** the version with a comparison must handle an empty `low`, for example at the start and for k = 1.

#### Why O(n log k) for the sets, but O(n log n) for the heaps?

**What they are testing:** whether you look at the real size of a structure.

**How to reason:** ask how many entries can be inside at the same time.

**What I say:** "The sets hold exactly the window, so at most k entries. The heaps also hold elements that have left and never came to the top. With increasing values the old elements are the smallest, and they stay at the bottom of the max-heap for ever. So the heaps can grow to n entries."

**Nuance:** log n and log k differ by a small factor here. The more important difference is the memory, and that the heaps need the extra bookkeeping.

## 10. Follow-up questions the interviewer might ask

**"For an even k, print the average of the two middle values."**
The two middles are the last entry of `low` and the first entry of `high`. Add them as `long`, since the sum of two large `int`s can overflow, and divide by 2.0. Still O(n log k).

**"The 90th percentile instead of the median."**
Set `need` to the wanted rank, for example 9k/10 rounded up. Nothing else changes. O(n log k) time, O(k) space.

**"The numbers arrive as a stream, and you want the median of the last k."**
Approach 4 works as it is, if you keep the last k values in a ring buffer and compare positions as `long`s. O(log k) per number, O(k) memory. The Fenwick tree does not work, since the values are not known in advance.

**"Nothing ever leaves: the median of everything so far."**
Two plain heaps without lazy deletion: [[nc-find-median-from-data-stream|Find Median from Data Stream]]. O(log n) per number, O(n) memory.

**"What does it cost to make all elements of each window equal?"**
The median is the best target, and the sums of the two sets give the cost. That is [[cses-sliding-window-cost|Sliding Window Cost]]. O(n log k).

**"All values are between 0 and 255, as in an image."**
Keep 256 counts. One move changes two of them, and the median is found by adding up at most 256 counts. O(256 · n) time, O(256) space. No tree needed.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Reporting the average, or the larger middle.** Many versions of this task want the average. Here it is the smaller middle. With index k / 2 instead of (k − 1) / 2, Example 2 prints `5 5` instead of `3 5` (verified). Example 1 is still right, since for an odd k both indices are the same.
- **Treating the median like a sum.** A sum can be updated from the old sum. The old median alone does not tell you the next one. You need its neighbours in sorted order.
- **Counting `PriorityQueue.remove(Object)` as O(log k).** The documentation says linear. With it, two heaps need O(n · k) in the worst case.

### Implementation mistakes

> [!MISTAKE] A comparator that looks only at values
> The set then drops equal values without any message. Example 1 prints `3 4 5 5 2 2` instead of `3 4 5 5 2 1` (verified). Only the last window has a repeated value, so everything before it looks right.

- **Deleting only from `low`.** Elements that leave from `high` then stay for ever. Both examples still pass. `4 2` / `2 1 3 3` prints `1 1 2` instead of `1 1 3` (verified): the old 2 comes back down from `high`.
- **`need = k / 2`.** For an odd k this is one too few. Example 1 prints `2 3 3 1 1 1` (verified), and k = 1 throws `NoSuchElementException`, because `low` stays empty.
- **Comparing with `a[p] - a[q]`.** With this problem's limits the difference stays below 10^9 and fits in an `int`, so it works here. With negative numbers it breaks: for the window `2000000000 -2000000000 5` it gives the median 2000000000 instead of 5 (verified). `Integer.compare` or `comparingInt` never has this problem.
- **In the heap version: balancing by `low.size()`.** Dead entries are counted as well. Example 1 prints `3 3 3 1 2 1` (verified).
- **In the heap version: not cleaning the top before reading.** Example 1 prints `3 4 5 5 2 2` (verified), since the dead 2@0 is on top in the last step.

## 12. Pattern recognition

**The pattern:** an element of a fixed rank (the median, a percentile, the third largest) in a set that gains and loses elements. Cut the sorted order at that rank and keep the two sides in two ordered sets. Only the entries next to the cut ever change sides.

**Signals in the problem statement:**

- "Median of each window", or "the element in the middle" of data that changes.
- Elements leave as well as arrive, so a heap alone is not enough.
- Values repeat, so you need a set that can hold equal elements (a **multiset**). In Java that means positions with a tie-breaker, or a map with counts.

**Related problems in this list:**

- [[nc-find-median-from-data-stream|Find Median from Data Stream]]: the same two halves, but nothing ever leaves.
- [[cses-sliding-window-cost|Sliding Window Cost]]: the same cut, plus the sum of each side.
- [[cses-sliding-window-minimum|Sliding Window Minimum]]: rank 1 instead of the middle. There, many elements can be forgotten, which is not possible for the median.
- [[cses-sliding-window-mode|Sliding Window Mode]]: a window answer that also needs an ordered structure with deletion.
- [[cses-traffic-lights|Traffic Lights]]: an ordered set where the neighbours of a new entry matter.

**Takeaway:** you do not need the whole order if you read only one place of it. Keep the cut at that place, and let a tree do the deletions.

## 13. 60-second revision card

**Key insight:** the median is the last entry of the lower half. When the window moves, at most the entries next to the cut change sides.

**Invariant:** `low` holds the (k + 1) / 2 smallest elements of the window, ordered by value and then position. `high` holds the rest.

**Complexity:** O(n log k) time, O(k) extra space. Two heaps with lazy deletion: O(n log n) and O(n).

**Code skeleton:**

```java title="Sliding Window Median, two ordered sets"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;
import java.util.Comparator;
import java.util.TreeSet;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = nextInt(in), k = nextInt(in);
        int[] a = new int[n];
        for (int i = 0; i < n; i++) a[i] = nextInt(in);
        Comparator<Integer> order = Comparator.comparingInt((Integer i) -> a[i]).thenComparingInt(i -> i);
        TreeSet<Integer> low = new TreeSet<>(order), high = new TreeSet<>(order);
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < n; i++) {
            if (i >= k && !low.remove(i - k)) high.remove(i - k);
            low.add(i);
            high.add(low.pollLast());
            if (low.size() < (k + 1) / 2) low.add(high.pollFirst());
            if (i >= k - 1) out.append(a[low.last()]).append(' ');
        }
        System.out.println(out.toString().trim());
    }

    static int nextInt(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;                        // a double holds every value up to 10^9 exactly
    }
}
```

**Main traps:**

- Order by value, then position. Equal values must be separate entries.
- Even k: the smaller middle, so `low` gets (k + 1) / 2 elements.
- The leaving element can be in either set.
- With heaps: count live entries, and clean the top before every use.

**What to say in one breath:** "I cut the sorted window after the (k + 1) / 2 smallest elements and keep both sides in tree sets of positions, ordered by value and then position. For each move I delete the position that left, send the new one through the lower set, move the largest of that set up, and if the lower set is one short, bring the smallest of the upper set down. The median is the last entry of the lower set. O(n log k) time, O(k) space."
