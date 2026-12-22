---
problemId: nc-find-median-from-data-stream
title: Find Median From Data Stream
source: neetcode
sourceUrl: https://leetcode.com/problems/find-median-from-data-stream/
difficulty: hard
patterns: [heap, priority-queue, two-heaps, binary-search, design]
relatedLessons: [a7-running-median, a7-two-heap-pattern, a7-min-heap, a7-priority-queues, a3-binary-search, a3-counting-sort]
companies: []
timeToSolve: 40
---

## 1. Problem restatement

Numbers arrive one at a time. At any moment somebody may ask: what is the median of everything so far? Then more numbers arrive, and the question may come again.

The **median** is the middle value of the numbers in sorted order. If their count is even, there are two middle values, and the median is their mean.

Write a class `MedianFinder` with three members:

- `MedianFinder()` starts with no numbers.
- `addNum(num)` adds a number.
- `findMedian()` returns the median of all numbers added so far, as a `double`.

**Example** (the LeetCode example)

| Call | Returns | Numbers in sorted order |
|---|---|---|
| `addNum(1)` | | 1 |
| `addNum(2)` | | 1, 2 |
| `findMedian()` | `1.5` | two middle values, (1 + 2) / 2 |
| `addNum(3)` | | 1, 2, 3 |
| `findMedian()` | `2.0` | one middle value |

Nothing is ever removed. The collection only grows, and each new number can shift the middle by at most half a place.

**What the problem statement guarantees**

- −10^5 ≤ num ≤ 10^5.
- `findMedian` is called only after at least one number was added.
- At most 5 · 10^4 calls to `addNum` and `findMedian` together.
- An answer within 10^−5 of the exact one is accepted.

The statement also asks two follow-up questions: what would you change if all numbers were between 0 and 100? And if 99% of them were? Section 4 ends with an answer to both.

## 2. Practice first: try it before reading on

If you have not solved this yourself, stop here. The median itself is easy to compute once. The difficulty is keeping the answer ready while the data changes.

**How to practise**

1. Set a timer for 40 minutes and talk out loud.
2. Write the numbers 5, 2, 8, 9, 3 on paper, one after another. After each one, write down the median.
3. For each step, underline the numbers you really needed to know the median.
4. Write a correct version, then name its cost for `addNum` and for `findMedian` separately.
5. Try to find a version in which neither of the two is slow.

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> To answer the question you need one or two numbers from the middle. How much do you need to know about the order of the other numbers? Is it important whether the smallest one comes before the second smallest?

> [!HINT] Hint 2: the kind of tool you need
> Split the numbers into a smaller half and a larger half. You need the largest number of the first half and the smallest number of the second half. Which structure keeps the largest or the smallest element of a changing set at hand?

> [!HINT] Hint 3: almost the whole plan
> Use a max-heap for the smaller half and a min-heap for the larger half. For each new number: add it to the first heap, move the top of the first heap to the second one, and if the second heap is now larger, move its top back. The median is the top of the first heap, or the mean of both tops.

**Check yourself before revealing the walkthrough**

- [ ] My class returns 5, 3.5, 5, 6.5, 5 for the numbers 5, 2, 8, 9, 3
- [ ] It is right for ascending and for descending input
- [ ] The mean of −1 and 2 is 0.5, not 0
- [ ] Asking twice gives the same answer
- [ ] I can state the cost of both methods, and why a new number never ends up in the wrong half

## 3. Interview script: understand the problem (≈4 min)

**Me:** So I get numbers one by one, and questions in between. Can a number also be removed later?

**Interviewer:** No, only added.

**Me:** Good, that makes it easier. With an even count I return the mean of the two middle values, so −1 and 2 give 0.5. Is a `double` precise enough for you?

**Interviewer:** Yes. The mean of two integers is always a whole or a half number.

**Me:** Then the result is even exact. Can the same number come more than once, and does each copy count?

**Interviewer:** Yes to both.

**Me:** What should happen if somebody asks before the first number?

**Interviewer:** That won't happen.

**Me:** How are the calls mixed? If there is one question at the end, sorting once is perfect. If a question follows each number, I need something else.

**Interviewer:** Assume the worst mix. Both can be frequent.

**Me:** So neither method may be slow. Let me look at a small case: 5, 2, 8, 9, 3. After 5, the median is 5. After 2 it is 3.5, after 8 it is 5 again, after 9 it is 6.5, after 3 it is 5. To get 6.5 I needed 5 and 8, the two in the middle. I didn't need to know that 2 is the smallest or that 9 is the largest.

**Interviewer:** Keep that thought.

### Given constraints

| Constraint | How it shapes the solution |
|---|---|
| At most 5 · 10^4 calls in total | One slow method can be called about 25,000 times on 25,000 numbers. A sort per question is several billion steps. |
| −10^5 ≤ num ≤ 10^5 | The sum of two values fits in an `int`. Values can be negative, so integer division would round in a surprising direction. |
| At least one number before a question | No special answer for an empty collection. |
| Only `addNum` and `findMedian` | Nothing is removed. That is what makes heaps suitable. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| Duplicates count separately | A set would be wrong. |
| Any mix of the two calls | I judge a design by its slower method. |
| The mean of the two middle values, not one of them | Divide by `2.0`. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| All numbers fit in memory | At most 5 · 10^4 of them. For endless streams, the design would be different. |
| One thread uses the object | `addNum` changes two structures that must agree with each other. |

### Edge cases I will keep in mind

- One number.
- Two numbers with an odd sum, also negative ones.
- All numbers equal.
- Ascending input, and descending input.
- The extreme values −10^5 and 10^5 next to each other.
- Asking twice in a row.
- Many numbers before the first question.

## 4. Think out loud: from first idea to best solution

Throughout, **n** is the number of numbers added so far. All approaches use the stream 5, 2, 8, 9, 3 with a question after each number. The answers are 5, 3.5, 5, 6.5, 5.

### Approach 1: Collect the numbers, sort at each question (too slow)

#### What I say out loud

> "I follow the definition. `addNum` appends to a list. `findMedian` makes a sorted copy and takes the middle. Adding is as cheap as it gets, asking is O(n log n). With a question after every number, that will be too slow."

#### Intuition

With 0-based positions in a sorted list of n numbers, the middle is easy to name:

```text
n odd, n = 5                    n even, n = 4

value   2   3   5   8   9       value   2   5   8   9
index   0   1  [2]  3   4       index   0  [1] [2]  3
               n/2                      n/2-1  n/2
```

Notice that integer division gives index `n / 2` in both cases. It is the only middle for an odd n, and the right one of two for an even n.

#### Algorithm

1. `addNum(num)`: append `num` to `seen`.
2. `findMedian()`: copy `seen` and sort the copy. If n is odd, return the element at `n / 2`. Otherwise return the mean of those at `n / 2 - 1` and `n / 2`.

#### Why it is correct

It is the definition of the median, applied to exactly the numbers added so far. The list in order of arrival is not changed by a question.

#### Dry run

| Call | `seen` | Sorted copy | n | Median |
|---|---|---|---|---|
| `addNum(5)`, `findMedian()` | 5 | 5 | 1 | index 0: 5.0 |
| `addNum(2)`, `findMedian()` | 5, 2 | 2, 5 | 2 | (2 + 5) / 2 = 3.5 |
| `addNum(8)`, `findMedian()` | 5, 2, 8 | 2, 5, 8 | 3 | index 1: 5.0 |
| `addNum(9)`, `findMedian()` | 5, 2, 8, 9 | 2, 5, 8, 9 | 4 | (5 + 8) / 2 = 6.5 |
| `addNum(3)`, `findMedian()` | 5, 2, 8, 9, 3 | 2, 3, 5, 8, 9 | 5 | index 2: 5.0 |

#### Java code

```java title="Approach 1: sort at each question (only for small inputs)"
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

class MedianFinder {
    private final List<Integer> seen = new ArrayList<>();   // in order of arrival

    public MedianFinder() {
    }

    public void addNum(int num) {
        seen.add(num);
    }

    public double findMedian() {
        List<Integer> sorted = sortedCopy();
        int n = sorted.size();
        if (n % 2 == 1) {
            return sorted.get(n / 2);
        }
        return (sorted.get(n / 2 - 1) + sorted.get(n / 2)) / 2.0;
    }

    private List<Integer> sortedCopy() {
        List<Integer> copy = new ArrayList<>(seen);
        Collections.sort(copy);
        return copy;
    }
}
```

#### Time complexity

- `addNum`: **O(1)** amortized. A rare resize of the array list is paid for by the many cheap appends.
- `findMedian`: **O(n log n)**, for the copy and the sort.

A bad mix is 25,000 numbers followed by 25,000 questions. I counted 333,660 comparisons for one sort of 25,000 random numbers. All questions together would need about 8 · 10^9, more than a minute by the rough guide of 10^8 simple steps per second.

One could keep the sorted result until the next number arrives. That repairs this mix, but not the one in which numbers and questions alternate.

#### Space complexity

**O(n)** for the numbers, and O(n) more for the copy during a question.

#### The bridge to the next approach

> "Between two questions, only one number is new, and yet I sort everything from the beginning. The old order is still valid. So I should keep the list sorted all the time and put each new number in its place. Then the median is one or two reads."

### Approach 2: Keep a sorted list, insert with binary search (moves too many numbers)

#### What I say out loud

> "The list stays sorted. For a new number, I find its position with binary search in O(log n) and insert it there. The question becomes O(1). But inserting into the middle of an array list moves everything behind it, so `addNum` is O(n)."

#### Intuition

Think of playing cards in your hand. You don't sort the hand again for each new card. You find the gap and push the card in.

```text
before          2   5   8   9          insert 3
find            2 | 5   8   9          3 belongs after the 2
make room       2   _   5   8   9      three numbers move
insert          2   3   5   8   9
```

Notice where the work is. Finding the gap took three looks. Making room moved every number that is larger than the new one.

[[a3-binary-search|Binary search]] halves the range of possible positions with each look. It works because the list is sorted.

#### Algorithm

1. `addNum(num)`: search the range `[low, high)` for the first position whose value is larger than `num`. Insert `num` there.
2. `findMedian()`: read the middle one or two elements, as in Approach 1.

#### Why it is correct

**Invariant (between calls):** `sorted` holds all numbers added so far, in ascending order.

- During the search, everything before `low` is at most `num`, and everything from `high` on is larger. When both meet, that is the only place where the order stays right (equal values may trade places, which makes no difference).
- So the list is sorted again after the insertion, and the middle elements are the median by definition.

#### Dry run

| Add | Range `[low, high)`, `mid` and its value | Position | Numbers moved | `sorted` afterwards | Median |
|---|---|---|---|---|---|
| 5 | [0, 0): nothing to search | 0 | 0 | 5 | 5.0 |
| 2 | [0, 1) mid 0 is 5: go left | 0 | 1 | 2, 5 | 3.5 |
| 8 | [0, 2) mid 1 is 5: go right | 2 | 0 | 2, 5, 8 | 5.0 |
| 9 | [0, 3) mid 1 is 5: right; [2, 3) mid 2 is 8: right | 3 | 0 | 2, 5, 8, 9 | 6.5 |
| 3 | [0, 4) mid 2 is 8: left; [0, 2) mid 1 is 5: left; [0, 1) mid 0 is 2: right | 1 | 3 | 2, 3, 5, 8, 9 | 5.0 |

#### Java code

```java title="Approach 2: sorted list with binary insertion"
import java.util.ArrayList;
import java.util.List;

class MedianFinder {
    private final List<Integer> sorted = new ArrayList<>(); // always in ascending order

    public MedianFinder() {
    }

    public void addNum(int num) {
        int low = 0;
        int high = sorted.size();
        while (low < high) {               // find the first position whose value is larger than num
            int mid = (low + high) / 2;
            if (sorted.get(mid) <= num) {
                low = mid + 1;
            } else {
                high = mid;
            }
        }
        sorted.add(low, num);              // everything behind this position moves one place right
    }

    public double findMedian() {
        int n = sorted.size();
        if (n % 2 == 1) {
            return sorted.get(n / 2);
        }
        return (sorted.get(n / 2 - 1) + sorted.get(n / 2)) / 2.0;
    }
}
```

#### Time complexity

- `addNum`: **O(n)**: O(log n) for the search, and up to n moves for the insertion.
- `findMedian`: **O(1)**.

For 50,000 numbers in descending order, each one goes to the front. That is 1,249,975,000 moved elements. For random input I counted about 620 million.

This sounds worse than it runs. `ArrayList` moves the elements as one block of memory, which takes far less than one simple step per element. For the given limits, this approach is fast enough on a normal machine. Its growth is still quadratic: ten times more numbers need a hundred times more moves.

#### Space complexity

**O(n)** for the list.

#### The bridge to the next approach

> "The question is now O(1), but I pay for a complete order. Who needs it? The median looks at the middle only. Whether 2 comes before 3 in the lower half has no influence on the answer."

> "So what is the least I have to know? Split the numbers into a lower half and an upper half. I need the largest of the lower half and the smallest of the upper half. Inside the halves, any order is fine."

> "'The largest of a changing set' is a max-heap, and 'the smallest of a changing set' is a min-heap. Both take a new number in O(log n). What about a balanced tree? It keeps the full order in O(log n) too, but Java's `TreeMap` can't tell me its middle element without extra bookkeeping. The two heaps know exactly the two numbers I need."

### Approach 3: Two heaps that meet in the middle (recommended)

#### What I say out loud

> "The max-heap `low` holds the smaller half, the min-heap `high` the larger half. `low` has as many numbers as `high`, or one more. Then the median is the top of `low`, or the mean of the two tops. When a number arrives, I send it through `low`: add it there, move the top of `low` to `high`, and if `high` is now larger, move its top back. That way I never have to decide by hand which half it belongs to."

#### Intuition

A **heap** keeps one extreme of a changing set at the top. Reading it is O(1), adding and removing are O(log s) for s elements. The rest of the heap is only partly ordered, and that is why it is cheap. See the [[a7-min-heap|heap lesson]].

Put the two heaps next to each other, with their tops facing:

```text
          low (max-heap)            high (min-heap)
          smaller half              larger half

          { 2   3  [5] }            { [8]  9 }
                    ^                  ^
                    top                top

sorted:     2   3   5                  8   9
```

Notice that the two tops are neighbours in the sorted order. Everything the median can depend on is at these two places. Whether `low` stores 2 before 3 is unknown, and nobody asks.

Now the insertion. Why not compare the new number with the tops and choose a side? That works too, but it needs a rule for empty heaps and two directions of repair. The way through both heaps has one direction and no comparison in my code:

```mermaid title="addNum: every number takes the same way"
flowchart LR
    N["num"] -->|"1. add"| L["low: max-heap"]
    L -->|"2. its largest moves up"| H["high: min-heap"]
    H -->|"3. if high has more: its smallest moves back"| L
```

Notice that step 2 always happens and step 3 only in every second call. Step 2 repairs the order, step 3 repairs the sizes.

#### Algorithm

1. `addNum(num)`:
   - add `num` to `low`;
   - remove the largest number of `low` and add it to `high`;
   - if `high` now has more numbers than `low`, remove the smallest number of `high` and add it to `low`.
2. `findMedian()`: if `low` has more numbers than `high`, return the top of `low`. Otherwise return the mean of the two tops.

#### Why it is correct

**Two invariants (between calls):**

1. **Order:** every number in `low` is at most every number in `high`.
2. **Size:** `low` has as many numbers as `high`, or exactly one more.

If both hold, the sorted order of all numbers is "`low`, then `high`". For an odd n, `low` has (n + 1) / 2 numbers, so its largest one is the middle. For an even n, both have n / 2, and the two tops are the two middle values. So `findMedian` is right.

`addNum` keeps both:

- **Order after step 2.** Let x be the number that moves up. It is the largest of `low` including `num`, so everything left in `low` is at most x. What is left in `low` must also be at most every old number of `high`. For the old numbers of `low` that was true before. And if `num` itself stays in `low`, then x is an old number of `low`, and `num` ≤ x ≤ every old number of `high`.
- **Order after step 3.** The smallest number of `high` moves to `low`. It is at most everything left in `high`.
- **Size.** Before the call, `low` has the same size as `high`, or one more. Step 1 and step 2 together make `high` one larger. If the sizes were equal, `high` is now one larger, and step 3 moves one back: `low` has one more. If `low` had one more, the sizes are now equal, and step 3 does nothing.

**The 25-second version to say to the interviewer:**

> "The lower half is in a max-heap, the upper half in a min-heap, so the tops are the middle of the sorted order. A new number goes into the lower half first, and the largest of that half crosses over. So nothing in the lower half can be larger than anything in the upper half. If the upper half got too big, its smallest comes back. That's a constant number of heap operations, so O(log n) to add and O(1) to ask."

#### Dry run

The contents of the heaps are written in ascending order. The tops are the last number of `low` and the first number of `high`.

| Add | After step 1 | After step 2 | Step 3 | After the call | Median |
|---|---|---|---|---|---|
| 5 | low {5}, high {} | low {}, high {5} | 5 moves back | low {5}, high {} | 5.0 |
| 2 | low {2, 5}, high {} | low {2}, high {5} | sizes 1 and 1: nothing | low {2}, high {5} | (2 + 5) / 2 = 3.5 |
| 8 | low {2, 8}, high {5} | low {2}, high {5, 8} | 5 moves back | low {2, 5}, high {8} | 5.0 |
| 9 | low {2, 5, 9}, high {8} | low {2, 5}, high {8, 9} | sizes 2 and 2: nothing | low {2, 5}, high {8, 9} | (5 + 8) / 2 = 6.5 |
| 3 | low {2, 3, 5}, high {8, 9} | low {2, 3}, high {5, 8, 9} | 5 moves back | low {2, 3, 5}, high {8, 9} | 5.0 |

Look at the 8. After step 1, `low` holds 8 while `high` holds 5, so the order is broken for a moment. Step 2 moves exactly the 8, the largest one, and repairs it. Then `high` has two numbers and `low` has one, so the 5 comes back.

#### Java code

```java title="Approach 3: two heaps (recommended)"
import java.util.Collections;
import java.util.PriorityQueue;

class MedianFinder {
    private final PriorityQueue<Integer> low = new PriorityQueue<>(Collections.reverseOrder()); // smaller half, largest on top
    private final PriorityQueue<Integer> high = new PriorityQueue<>();                          // larger half, smallest on top

    public MedianFinder() {
    }

    public void addNum(int num) {
        low.add(num);
        high.add(low.poll());              // the largest of the lower half crosses over
        if (high.size() > low.size()) {
            low.add(high.poll());          // low holds as many numbers as high, or one more
        }
    }

    public double findMedian() {
        if (low.size() > high.size()) {
            return low.peek();
        }
        return (low.peek() + high.peek()) / 2.0;
    }
}
```

`Collections.reverseOrder()` turns Java's min-heap into a max-heap.

#### Time complexity

- `addNum`: **O(log n)**: three additions and removals at least, five at most, each O(log n).
- `findMedian`: **O(1)**: it reads one or two tops.

For 50,000 added numbers I counted between 2.8 and 2.9 million comparisons in total, for ascending, descending and random input. No single call needed more than 94. The sorted list moved up to 1.25 billion elements for the same input.

#### Space complexity

**O(n)**: each number is in exactly one of the heaps. In the worst case that is necessary for exact answers: as long as any number may still become the median, none can be thrown away.

#### The bridge to the next approach

> "For arbitrary numbers, this is my answer. But the statement asks what I would do if all values were between 0 and 100. Then there are only 101 different values. I don't need to store 50,000 numbers, only how often each value came. And if a few values are outside, I keep those few in sorted lists."

### Alternative: Counting for a small value range

#### What I say out loud

> "One counter per value from 0 to 100. Adding is one increment. For the median, I walk along the counters until I reach the middle position, at most 101 steps, no matter how many numbers there are. Values below 0 and above 100 go into two small sorted lists. If only 1% are outside, those lists stay short."

#### Intuition

The counters are a compressed sorted list. "Value 40 came twice" stands for two neighbouring entries 40, 40. This is the idea behind [[a3-counting-sort|counting sort]].

The stream 40, −7, 100, 250, 40 shows all three parts:

```text
sorted order    -7  |  40   40   100  |  250
index            0  |   1    2     3  |    4
stored as     below |  count[40] = 2, |  above
              [-7]  |  count[100] = 1 |  [250]
```

Notice that an index of the sorted order can be found without building the order. Skip the size of `below`, then subtract one counter after another.

#### Algorithm

1. `addNum(num)`: count it if it is between 0 and 100. Otherwise insert it into `below` or `above` at its sorted position.
2. `valueAt(index)`: if the index is inside `below`, read it there. Otherwise subtract the size of `below` and walk along the counters: if the index is smaller than the counter, this is the value; if not, subtract the counter. If all counters are passed, read from `above`.
3. `findMedian()`: `valueAt(size / 2)`, or the mean of the two middle positions.

#### Why it is correct

Every value in `below` is smaller than every counted value, and those are smaller than every value in `above`. So "`below`, then the counters in ascending order, then `above`" is the complete sorted order. `valueAt` finds the element at a position in it, and the median is defined by positions.

It is right for every input, not only for small values. Only the speed depends on how many values are outside.

#### Dry run

| Add | `below` | Counters above 0 | `above` | Middle positions | Median |
|---|---|---|---|---|---|
| 40 | | 40: 1 | | 0 → 40 | 40.0 |
| −7 | −7 | 40: 1 | | 0 → −7 and 1 → 40 | 16.5 |
| 100 | −7 | 40: 1, 100: 1 | | 1 → 40 | 40.0 |
| 250 | −7 | 40: 1, 100: 1 | 250 | 1 → 40 and 2 → 100 | 70.0 |
| 40 | −7 | 40: 2, 100: 1 | 250 | 2 → 40 | 40.0 |

In the last row, position 2 minus the one element of `below` is 1. The counter of 40 is 2, and 1 < 2, so the value is 40.

#### Java code

```java title="Alternative: counters for 0 to 100, sorted lists for the rest"
import java.util.ArrayList;
import java.util.List;

class MedianFinder {
    private static final int MAX_COMMON = 100;                 // values 0..100 get a counter each

    private final int[] count = new int[MAX_COMMON + 1];
    private final List<Integer> below = new ArrayList<>();     // values < 0, sorted
    private final List<Integer> above = new ArrayList<>();     // values > 100, sorted
    private int size = 0;

    public MedianFinder() {
    }

    public void addNum(int num) {
        size++;
        if (num < 0) {
            insertSorted(below, num);
        } else if (num > MAX_COMMON) {
            insertSorted(above, num);
        } else {
            count[num]++;
        }
    }

    public double findMedian() {
        if (size % 2 == 1) {
            return valueAt(size / 2);
        }
        return (valueAt(size / 2 - 1) + valueAt(size / 2)) / 2.0;
    }

    /** The value at this index of the sorted order: below, then the counters, then above. */
    private int valueAt(int index) {
        if (index < below.size()) {
            return below.get(index);
        }
        index -= below.size();
        for (int v = 0; v <= MAX_COMMON; v++) {
            if (index < count[v]) {
                return v;
            }
            index -= count[v];
        }
        return above.get(index);
    }

    private static void insertSorted(List<Integer> list, int num) {
        int low = 0;
        int high = list.size();
        while (low < high) {
            int mid = (low + high) / 2;
            if (list.get(mid) <= num) {
                low = mid + 1;
            } else {
                high = mid;
            }
        }
        list.add(low, num);
    }
}
```

#### Time complexity

Let V be the number of counted values (101) and r the number of values outside.

- `addNum`: **O(1)** for a counted value. O(r) for another one, because of the insertion into a sorted list.
- `findMedian`: **O(V)**, at most two walks over 101 counters.

With r = 0, no cost depends on n. With 1% outside, r is at most 500 here.

#### Space complexity

**O(V + r)**. If all values are between 0 and 100, that is 101 counters, for any length of the stream.

**When it is useful.** Ages, percentages, exam points: many numbers, few different values. For the problem as stated, with values up to 10^5 in both directions, r can be n, and then `addNum` is as slow as in Approach 2.

If 99% of the values are in the range and n is large, the median itself is always a counted value, because fewer than half of the numbers are outside. Then it is enough to *count* the values below 0 and above 100, without storing them. But then the 99% must hold at every moment at which somebody asks. If the first number of the stream is 250, it does not hold yet. So the code above keeps the lists.

## 5. Comparison table

n = numbers so far, V = 101 counted values, r = numbers outside of that range.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Sort at each question | add O(1) amortized, ask O(n log n) | the same per question | O(n) |
| 2. Sorted list | add O(n), ask O(1) | the same | O(n) |
| 3. Two heaps | add O(log n), ask O(1) | the same, plus rare resizes of the heap arrays | O(n) |
| Alt. Counting | add O(1) in the range, ask O(V) | add O(r) outside, ask O(V) | O(V + r) |

"Space" here is what the object stores, because storing the numbers is its job.

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Sort at each question | Adding costs nothing; hard to get wrong | Repeats the whole sort | One question at the end |
| 2. Sorted list | All percentiles in O(1), not only the median | Moves up to n elements per number | Up to some ten thousand numbers, or many different ranks are asked |
| 3. Two heaps | Both operations fast for any values | Only the median; nothing can be removed easily | The interview answer |
| Alt. Counting | Independent of n; tiny memory | Only for a small range of values | The follow-ups of the statement |

## 6. Which solution to give, and when to stop optimizing

Give **Approach 3**. Name Approaches 1 and 2 in two sentences: one makes the question slow, the other one the insertion. Then derive the heaps from "I need only the two numbers in the middle".

**Is it optimal?** For algorithms that compare numbers, the pair O(log n) and O(1) cannot be improved in both parts at once. Here is the reason. With such a class you could sort n numbers. Add them, and also n very small dummy numbers. The median is now next to the smallest real number. Each further pair of very large dummy numbers moves the median one place up, so you can read off all real numbers in order. That takes a constant number of calls per number. If both methods needed fewer than about log n comparisons on average, this would be a comparison sort faster than n log n, which is impossible.

**When another one is better in practice:** for one question at the end, sort once. If you need the 95th percentile and the median and the 10th percentile, a sorted list or a tree with subtree sizes is more flexible. For a small range of values, count.

**Where to stop:** after the two heaps are tested with ascending, descending and equal numbers. The variant with a comparison in `addNum` saves some heap operations and adds cases. Mention it, do not switch.

## 7. Interview script: code it and test it

### What I say while coding

> "Two fields. `low` is a max-heap, so I give it the reversed order. `high` is a normal `PriorityQueue`. I write the size rule next to them: `low` may have one more."

> "`addNum` has three lines. Add to `low`. Move the top of `low` to `high`. If `high` is larger now, move its top back. I don't compare the number with anything, so I need no case for empty heaps."

> "After the first line, `low` is never empty, so `poll` can't return `null` there."

> "`findMedian`: if `low` is larger, its top is the answer. Otherwise the mean of both tops. I divide by 2.0, because with 2 it would be an integer division."

> "The sum of the two tops is at most 2 · 10^5, so no overflow here. For arbitrary `int` values I'd convert to `long` before adding."

### Testing out loud

I write the heaps in ascending order, `low` first.

**The official example:** add 1: {1}, {}. Add 2: `low` is {1, 2}, the 2 crosses: {1}, {2}. Median (1 + 2) / 2 = 1.5. Add 3: `low` is {1, 3}, the 3 crosses, `high` is {2, 3} and too large, the 2 comes back: {1, 2}, {3}. Median 2.0.

**One number:** add 7. It goes to `low`, to `high`, and back: {7}, {}. Median 7.0.

**Negative numbers, odd sums:** add −1, 2: {−1}, {2}, median 0.5. Add −4: {−4, −1}, {2}, median −1.0. Add −2: `low` is {−4, −2, −1}, the −1 crosses: {−4, −2}, {−1, 2}, median (−2 + −1) / 2 = −1.5.

**All equal:** add 4 four times. The sizes go 1/0, 1/1, 2/1, 2/2, and the median is 4.0 every time. Which copy moves makes no difference.

**Ascending:** add 1, 2, 3, 4. The heaps end as {1, 2}, {3, 4}. The medians are 1.0, 1.5, 2.0, 2.5. Each new number crosses to `high`, and every second time the smallest of `high` comes back.

**Descending:** add 4, 3, 2, 1. The heaps end as {1, 2}, {3, 4}. The medians are 4.0, 3.5, 3.0, 2.5. Here the new number stays in `low` and an older one crosses, except for the first number.

**Extreme values:** add −100000, 100000: median 0.0. Add 100000 again: {−100000, 100000}, {100000}, median 100000.0. Once more: {−100000, 100000}, {100000, 100000}, the median stays 100000.0.

**Asking twice:** add 1, 5: median 3.0, and 3.0 again, because `peek` removes nothing. Add 6: median 5.0, twice.

**Many numbers before the first question:** add 9, 1, 8, 2, 7, 3. The heaps are {1, 2, 3}, {7, 8, 9}. Median (3 + 7) / 2 = 5.0.

## 8. Time plan for the interview

For a 45-minute interview with this as the main question:

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 4 min | Even counts, duplicates, no removals, the mix of calls |
| Two baselines | 5 min | Sort at the question; sorted list; which method is slow in each |
| The idea | 6 min | Two halves, two tops, two invariants; a drawing |
| Code | 7 min | About 15 lines |
| Test | 7 min | 5, 2, 8, 9, 3; negative numbers; all equal |
| Follow-ups | 13 min | 0 to 100, 99%, sliding window, other percentiles |
| Buffer | 3 min | |

The code is short, so the time goes into the invariants and into the follow-ups. The statement itself contains two of them, and an interviewer will ask at least one.

**If you are stuck at the sorted list:** cover its left and right parts with your hands, so that only the middle is visible. Everything below your hands may be in any order. Now ask what must be true about the hidden numbers so that the visible ones stay right.

**If you get lost in the cases of `addNum`:** drop all comparisons. Use the fixed way "into `low`, over to `high`, back if needed". Then test it with three numbers.

**If time is short:** write the sorted list with `Collections.binarySearch`. It is correct, it takes five minutes, and for 5 · 10^4 calls it is fast enough. Then describe the heaps.

## 9. Interviewer challenges

### About correctness

#### Why move the number through `low`, when it may belong to `high` anyway?

**What they are testing:** whether you understand the three lines or learned them by heart.

**How to reason:** ask what could be wrong after adding directly to the smaller heap.

**What I say:** "If I put the number directly into the heap that needs one more, the halves may get mixed up. With 5, 2, 8, the heaps would be {5, 8} and {2}, and the median would come out as 8. By sending it through `low`, I let the heap decide: the largest of the lower half crosses, and that is either the new number or the old top."

**Nuance:** the other correct way is to compare first: if `num` is at most the top of `low`, it belongs there, otherwise to `high`. Then repair the sizes in whichever direction is needed. It saves heap operations and has more cases.

#### Which half does a number go to if it equals the median?

**What they are testing:** whether duplicates break your invariant.

**How to reason:** read the order invariant again. It says "at most", not "smaller".

**What I say:** "Either half is fine. Equal numbers may be on both sides, and the sorted order `low` then `high` is still right. The sizes decide where the copies end up."

**Nuance:** this is also why a set would be wrong. The numbers 1, 1, 9 have the median 1. Without the duplicate it would be 5.

### About complexity

#### Is O(1) for `findMedian` worth it, when `addNum` costs O(log n)?

**What they are testing:** whether you think about the mix of calls.

**How to reason:** put the three designs next to each other and look at the slower method of each.

**What I say:** "It's about the slower one of the two. Sorting makes the question expensive, the sorted list makes the insertion expensive. With heaps the worst is O(log n), about 16 levels for 50,000 numbers. For unknown mixes I want no weak side. If there were a million numbers per question, I would store them unsorted and use quickselect, which finds the middle in O(n) on average."

**Nuance:** [[a3-quickselect|quickselect]] has a worst case of O(n²) with unlucky pivots. A random pivot makes that unlikely, not impossible.

#### Why not a `TreeMap` with counts?

**What they are testing:** whether you know what a balanced tree can and cannot do.

**How to reason:** adding is easy. How do you find the element at position n / 2?

**What I say:** "A `TreeMap` from value to count adds in O(log n). But it has no method for 'the element at position i', so I would have to walk through it. I could remember the current median and move one step to the neighbour when a number arrives. That works, and it even allows removals, but it needs care with the counts. The heaps are shorter."

**Nuance:** a tree that stores the size of each subtree answers any position in O(log n). Java's library has none, so I would have to write it, or use a [[a12-fenwick|Fenwick tree]] over the value range.

## 10. Follow-up questions the interviewer might ask

**"All numbers are between 0 and 100."**
101 counters. `addNum` is O(1), `findMedian` walks over at most 101 counters, so it is O(1) with respect to n. Memory does not grow with the stream, as long as the counters don't overflow. See the alternative in section 4.

**"99% of the numbers are between 0 and 100."**
The same counters, plus something for the rest. If 99% is a firm promise for every moment at which somebody asks, the median is always inside the range. Then two more counters are enough, one for "below 0" and one for "above 100". If the promise holds only roughly, keep the outside numbers in sorted lists or in heaps, as in the alternative.

**"The median of the last k numbers only."**
Now numbers must leave. A heap can't remove an element from its middle quickly. Either mark old numbers as deleted and remove them when they reach the top, or use two balanced trees. Both take O(log k) per step, amortized for the first one. That is [[cses-sliding-window-median|Sliding Window Median]].

**"Give me the 95th percentile, not the median."**
The same two heaps with other sizes: `low` holds 95% of the numbers. After each number, move tops across until the sizes fit again. The target size grows by at most one per number, so a constant number of moves is enough: O(log n) to add, O(1) to ask. Each percentile needs its own pair of heaps.

**"The stream never ends and does not fit into memory."**
An exact median is not possible with little memory in general. Give an approximation. A random sample of fixed size s, kept by reservoir sampling, takes O(1) per number, and the median of the sample is close to the real one with high probability. Special summaries such as the t-digest are more precise for the same memory.

**"The numbers are spread over several machines."**
The median of medians is not the median of everything. One way: search the value range with a binary search. For a guess v, each machine reports how many of its numbers are at most v. That takes about log₂(range) rounds, 18 for values from −10^5 to 10^5. With counters for a small range, the machines send their counters once, and you add them up.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Balancing only the sizes.** Two halves of equal size are useless if a large number sits in the lower one. The order invariant comes first.
- **Expecting a heap to be sorted.** Only the top has a known place. Reading "the middle" of the internal array of one single heap gives some number, not the median.
- **Using one heap.** With one min-heap, you would have to remove half of the numbers to see the middle, for each question.
- **Updating the median from the old median alone.** From "the median is 5 and an 8 arrives" you can't compute the new one. You need the neighbours of the middle.

### Implementation mistakes

Each wrong result below comes from making that change in Approach 3 and running it on 5, 2, 8, 9, 3 with a question after each number. The right answers are 5, 3.5, 5, 6.5, 5.

> [!MISTAKE] Adding directly to the smaller heap
> The answers are 5, 3.5, **8, 5, 8**. The first two are right, so a test with two numbers does not show it.

> [!MISTAKE] Two min-heaps
> Without `reverseOrder()`, the answers are 5, 3.5, **2, 5, 2**. The top of `low` is then its smallest number.

> [!MISTAKE] Integer division
> `(low.peek() + high.peek()) / 2` gives 5, **3**, 5, **6**, 5. For −1 and 2 it gives 0 instead of 0.5.

> [!MISTAKE] Moving back too often
> With `high.size() >= low.size()`, `low` gets two numbers more than `high` for even counts. The answers are 5, **5**, 5, **8**, 5.

> [!MISTAKE] Repairing the sizes in one direction only
> With "compare `num` with the top of `low`, then choose a heap", the sizes can be wrong in both directions. If you only move from `high` to `low`, descending input piles up in `low`: for 4, 3, 2, 1 every answer is 4.

- **Leaving out step 3.** The first number stays in `high`, `low` is empty, and `findMedian` throws a `NullPointerException`.
- **Comparing with `low.peek()` while `low` is empty.** It returns `null`, and the first `addNum` throws a `NullPointerException`.
- **Adding two large `int` values.** Outside of the limits of this problem, `2147483647` and `2147483645` give a median of −2.0, because the sum overflows before the division. Convert one of them to `long` first.

## 12. Pattern recognition

**The pattern:** two heaps, split by size. The smaller half in a max-heap, the larger half in a min-heap, and the answer at the border. The [[a7-running-median|running median lesson]] and the [[a7-two-heap-pattern|two-heap lesson]] show more uses.

**Signals in the problem statement:**

- "Median", "middle" or a fixed percentile of a collection that grows.
- Questions and updates are mixed, so sorting once does not help.
- The answer depends on a border between small and large, not on the complete order.

**Related problems in this list:**

- [[cses-sliding-window-median|Sliding Window Median]]: the same split, but numbers also leave.
- [[cses-sliding-window-cost|Sliding Window Cost]]: the median of a window plus the sums of both halves.
- [[nc-kth-largest-element-in-stream|Kth Largest Element in a Stream]]: one heap is enough, because the border is at a fixed rank from the top.
- [[nc-ipo|IPO]]: two heaps as well, but split by a condition and not by size.
- [[nc-median-of-two-sorted-arrays|Median of Two Sorted Arrays]]: the same border between two halves, found by binary search in fixed data.
- [[cses-stick-lengths|Stick Lengths]]: why the median is often the number you want.

**Takeaway:** ask which part of the order the answer depends on. If it is one border, keep the two sides in heaps whose tops face each other, and let the rest be unordered.

## 13. 60-second revision card

**Key insight:** the median depends only on the largest number of the lower half and the smallest number of the upper half. Two heaps keep exactly these two on top.

**Invariants:** every number in `low` is at most every number in `high`; `low` has as many numbers as `high`, or one more.

**Complexity:** `addNum` O(log n), `findMedian` O(1), O(n) space.

**Code skeleton:**

```java title="Median from a data stream, core"
import java.util.Collections;
import java.util.PriorityQueue;

class MedianFinder {
    private final PriorityQueue<Integer> low = new PriorityQueue<>(Collections.reverseOrder());
    private final PriorityQueue<Integer> high = new PriorityQueue<>();

    public MedianFinder() {}

    public void addNum(int num) {
        low.add(num);
        high.add(low.poll());
        if (high.size() > low.size()) low.add(high.poll());
    }

    public double findMedian() {
        return low.size() > high.size() ? low.peek() : (low.peek() + high.peek()) / 2.0;
    }
}
```

**Main traps:**

- Send each number through `low`, do not add it directly to the smaller heap.
- `low` needs the reversed order.
- Divide by `2.0`.
- Move back only if `high` is strictly larger.
- With arbitrary `int` values, add as `long`.

**What to say in one breath:** "A max-heap holds the smaller half, a min-heap the larger half, and the first one may have one number more. A new number goes into the first heap, the largest of it moves to the second, and if that one is too big, its smallest moves back. The median is the first top or the mean of both: O(log n) to add, O(1) to ask."
