---
problemId: cses-sliding-window-minimum
title: Sliding Window Minimum
source: cses
sourceUrl: https://cses.fi/problemset/task/3221
difficulty: medium
patterns: [sliding-window, monotonic-queue, heap, stack]
relatedLessons: [a2-sliding-window, a5-monotonic-queue, a5-deque, a7-priority-queues, a2-prefix-suffix, a12-sparse-tables, a14-deriving-optimization]
companies: []
timeToSolve: 30
---

## 1. Problem restatement

You are given an array of n integers and a window size k. Slide a frame of exactly k consecutive elements from the left end to the right end, one position at a time: n − k + 1 positions. For each position, take the smallest element inside the frame. Print the xor of all those minimums.

The array is not in the input. The input gives x, a, b, c: the first element is x, and each next element is (a · previous + b) mod c.

**Example 1** (the CSES example)

- Input: `8 5` / `3 7 1 11`.
- The array: `[3, 0, 1, 8, 2, 4, 7, 6]`.
- The windows `[3,0,1,8,2]`, `[0,1,8,2,4]`, `[1,8,2,4,7]`, `[8,2,4,7,6]` have minimums 0, 0, 1 and 2.
- Output: `3`, since 0 ^ 0 ^ 1 ^ 2 = 3.

**Example 2** (an extra example)

- Input: `5 2` / `1 1 1 1000`.
- The array: `[1, 2, 3, 4, 5]`.
- The windows of 2 have minimums 1, 2, 3 and 4.
- Output: `4`, since 1 ^ 2 ^ 3 ^ 4 = 4.

**What the problem statement guarantees**

- 1 ≤ k ≤ n ≤ 10^7.
- 0 ≤ x, a, b ≤ 10^9 and 1 ≤ c ≤ 10^9.
- x_1 = x, and x_i = (a·x_{i−1} + b) mod c for i = 2, 3, …, n.
- Input: n and k on the first line, x, a, b, c on the second. Output: one integer.
- Time limit: 1 second (memory limit 512 MB).

## 2. Practice first: try it before reading on

If you have not solved this yourself yet, stop here. The direct method is a few lines. The work is in deciding which elements you still need to remember once a new one arrives. Everything below this section stays hidden until you ask for it.

**How to practise**

1. Set a timer for 30 minutes and talk out loud.
2. Write the direct method and count its steps for n = 10^7 and k = 5 · 10^6.
3. Keep only the current minimum. Find an array on which that saves almost nothing.
4. Find a method whose total work does not depend on k.
5. Trace your final idea on Example 1.

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> The window holds an 8, and then a 2 enters on the right. Which of the two leaves the window first? Can the 8 ever be the minimum of a later window?

> [!HINT] Hint 2: the kind of tool you need
> Delete every element that has a smaller or equal element after it. Look at what is left, from oldest to newest: what do you notice about the values? You need a list where you can remove at both ends and add at one.

> [!HINT] Hint 3: almost the whole plan
> Keep a queue of (value, position) pairs, open at both ends, with values increasing from front to back. For each new value, remove from the back every pair whose value is at least as large, then add the new pair at the back. If the front's position has left the window, remove it. Once the first window is full, the front's value is the minimum.

**Check yourself before revealing the walkthrough**

- [ ] My program prints `3` for Example 1 and `4` for Example 2
- [ ] I can explain why the elements I delete can never be needed again
- [ ] I can say what my program costs on an increasing array and on a decreasing one
- [ ] I can explain why a loop inside a loop still gives O(n) in total, if my solution has one

## 3. Interview script: understand the problem (≈3 min)

**Me:** I generate n values, take the minimum of every window of k consecutive values, and print the xor of those n − k + 1 minimums. One number, not a list?

**Interviewer:** One number.

**Me:** So the xor is only a way to keep the output small. The real task is the minimums. Is the first value x itself, or x mod c?

**Interviewer:** x itself.

**Me:** Let me check the example. The array is 3, 0, 1, 8, 2, 4, 7, 6 with k = 5. The first two windows contain the 0, so they give 0 and 0. Then the 0 leaves, and the minimum is 1. Then the 1 leaves, and it's 2. The xor is 3. That matches.

**Interviewer:** Good. n goes up to 10^7, with one second.

**Me:** Then I'm looking for O(n) with little work per element. Values are at most 10^9, so they fit in an `int`, but a · x can reach 10^18, so the generator needs `long`. One more thing I notice in the example: when the 0 left, I had to know that 1 was next, and after that 2. So remembering only the current minimum isn't enough. I need to know its successors as well.

**Interviewer:** How many successors?

**Me:** That's the question. Not all k elements: the 8 was never going to matter once the 2 arrived, because the 2 is smaller and leaves later. Let me start with the brute force and work towards that.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| 1 ≤ k ≤ n ≤ 10^7 | O(n) fits. O(n·k) does not when k is in the middle: up to about 2.5 · 10^13 steps. O(n log n) is about 2 · 10^8, close to the limit. |
| 0 ≤ x, a, b ≤ 10^9, 1 ≤ c ≤ 10^9 | Values, minimums and the answer fit in an `int` (all below 2^30). The generator needs `long`. |
| x_1 = x, x_i = (a·x_{i−1} + b) mod c | The values come one at a time, in order. The first one is not reduced. |
| Output: the xor of all minimums | One number, so output speed does not matter. |
| Time limit 1 s, memory limit 512 MB | An `int` array of n values is 40 MB, which is fine. Boxed objects for 10^7 elements are a real cost. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| One output number, the xor of the minimums | Nothing to store per window. |
| x_1 = x, not reduced | The first value may be above c. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| The input is exactly two lines | I read two lines and split them into six tokens. |

### Edge cases I will keep in mind

- k = 1: each value is its own window, so the answer is the xor of all values.
- k = n: one window, the minimum of everything.
- All values equal: every minimum is that value, and ties must not break anything.
- Increasing values: the minimum leaves the window at every step.
- c = 1: every value after the first is 0.
- A first value larger than c.

## 4. Think out loud: from first idea to best solution

> "Brute force: scan every window, O(n·k). First improvement: remember where the minimum is and rescan only when it leaves. That's great on random data and no better in the worst case. A heap fixes the worst case at O(n log n). Then the key observation: an element with a smaller one after it is useless. Dropping useless elements leaves an increasing list, with the minimum at the front: a monotonic deque, O(n)."

### Approach 1: Scan every window (too slow)

This rung is O(n·k), hours at the largest sizes, so I would not submit it.

#### What I say out loud

> "Generate the array, find the minimum of each window with a loop, and xor it into the answer. It's correct by definition, and I'll test the others against it."

#### Intuition

Each window's result is the minimum of k numbers. The only trouble is the number of windows times their length.

#### Algorithm

1. Generate v[0..n−1].
2. For s from 0 to n − k: `answer ^= min(v[s], …, v[s+k−1])`.
3. Print `answer`.

#### Why it is correct

- **Only valid answers:** each inner loop looks at exactly the k elements of the window starting at s.
- **Cannot miss one:** every start from 0 to n − k is used once, and the order does not matter for xor.

#### Dry run

Example 1: v = `[3, 0, 1, 8, 2, 4, 7, 6]`, k = 5.

| s | Window | Minimum | answer after |
|---|---|---|---|
| 0 | 3, 0, 1, 8, 2 | 0 | 0 |
| 1 | 0, 1, 8, 2, 4 | 0 | 0 |
| 2 | 1, 8, 2, 4, 7 | 1 | 1 |
| 3 | 8, 2, 4, 7, 6 | 2 | 1 ^ 2 = 3 |

Prints `3`.

#### Java code

```java title="Approach 1: scan every window (O(n·k), too slow when k is near n/2)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.StringTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        StringTokenizer st = new StringTokenizer(in.readLine() + " " + in.readLine());
        int n = Integer.parseInt(st.nextToken()), k = Integer.parseInt(st.nextToken());
        long x = Long.parseLong(st.nextToken()), a = Long.parseLong(st.nextToken());
        long b = Long.parseLong(st.nextToken()), c = Long.parseLong(st.nextToken());

        int[] v = new int[n];
        for (int i = 0; i < n; i++) {
            v[i] = (int) x;                      // every value is at most 10^9
            x = (a * x + b) % c;                 // a * x can reach 10^18: needs long
        }
        int answer = 0;
        for (int s = 0; s + k <= n; s++) {
            answer ^= minOf(v, s, k);
        }
        System.out.println(answer);
    }

    /** The minimum of v[s..s+k-1], computed from scratch. */
    static int minOf(int[] v, int s, int k) {
        int min = v[s];
        for (int j = s + 1; j < s + k; j++) {
            min = Math.min(min, v[j]);
        }
        return min;
    }
}
```

#### Time complexity

**O(n + (n − k + 1) · k)**: the generator, then n − k + 1 windows of k elements. That is about 2.5 · 10^13 steps at n = 10^7 and k = n/2, but only about n at k = 1 or k = n. Measured 5.9 s at n = 10^7, k = 1000 (one run, whole program, OpenJDK 17 on a laptop), against a limit of 1 s. At k = n/2 it did not finish in 12 s, and by extrapolation it would take hours.

#### Space complexity

**O(n)**: the `int` array, 40 MB at n = 10^7. Beyond it, a few variables.

#### The bridge to the next approach

> "Two neighbouring windows share k − 1 elements, and I look at all of them again. What do I learn from one window that helps with the next? The minimum. If it is still inside the next window, the new minimum is either the same or the element that entered: one comparison. Only when the minimum itself leaves do I know nothing. So let me remember where it is, and rescan only then."

### Approach 2: Remember the minimum, rescan when it leaves (too slow)

#### What I say out loud

> "I keep the position of the current minimum. When a new element is smaller or equal, it becomes the minimum. When the minimum leaves the window, I scan the window again. On random data that is rare. On an increasing array it happens at every step, so the worst case is still O(n·k)."

#### Intuition

The position tells you when the minimum expires. As long as it has not, one comparison per step is enough.

On ties, take the newer element. It has the same value and stays in the window longer, so it puts off the next rescan.

#### Algorithm

1. Generate v. `at` = the position of the minimum of v[0..k−1]. `answer = v[at]`.
2. For i from k to n − 1 (element i enters, element i − k leaves):
   - if `at` = i − k, scan v[i−k+1..i] for the new position;
   - otherwise, if v[i] ≤ v[at], set `at = i`;
   - `answer ^= v[at]`.
3. Print `answer`.

#### Why it is correct

**Invariant:** after step i, `at` is the position of the smallest value in v[i−k+1..i], and the rightmost one if several tie.

- If the old minimum left, the scan finds the new one directly.
- If it did not leave, every other old element is at least as large as v[at]. So the minimum is v[at] or the new v[i], and the comparison picks between them.

#### Dry run

Example 1, k = 5. The first scan finds the 0 at position 1, so `answer` starts at 0.

| i | Enters | Leaves | What happens | at | Minimum | answer |
|---|---|---|---|---|---|---|
| 5 | 4 | 3 (position 0) | the minimum stays, and 4 > 0 | 1 | 0 | 0 |
| 6 | 7 | 0 (position 1) | the minimum left: rescan 1, 8, 2, 4, 7 | 2 | 1 | 1 |
| 7 | 6 | 1 (position 2) | the minimum left: rescan 8, 2, 4, 7, 6 | 4 | 2 | 3 |

Prints `3`. The two rescans both looked at 8, 2, 4 and 7.

#### Java code

```java title="Approach 2: remember the minimum, rescan when it leaves (O(n·k) worst case)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.StringTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        StringTokenizer st = new StringTokenizer(in.readLine() + " " + in.readLine());
        int n = Integer.parseInt(st.nextToken()), k = Integer.parseInt(st.nextToken());
        long x = Long.parseLong(st.nextToken()), a = Long.parseLong(st.nextToken());
        long b = Long.parseLong(st.nextToken()), c = Long.parseLong(st.nextToken());

        int[] v = new int[n];
        for (int i = 0; i < n; i++) {
            v[i] = (int) x;                      // every value is at most 10^9
            x = (a * x + b) % c;                 // a * x can reach 10^18: needs long
        }
        int at = smallestAt(v, 0, k - 1);        // position of the current window's minimum
        int answer = v[at];
        for (int i = k; i < n; i++) {            // i enters, i - k leaves
            if (at == i - k) {
                at = smallestAt(v, i - k + 1, i);   // the minimum left: look at the whole window again
            } else if (v[i] <= v[at]) {
                at = i;
            }
            answer ^= v[at];
        }
        System.out.println(answer);
    }

    /** The position of the smallest value in v[from..to]; the rightmost one if several tie. */
    static int smallestAt(int[] v, int from, int to) {
        int at = from;
        for (int i = from + 1; i <= to; i++) {
            if (v[i] <= v[at]) at = i;
        }
        return at;
    }
}
```

#### Time complexity

- **Worst case O(n·k).** On an increasing array the minimum is always the oldest element, so every step rescans k elements. The official test `10000000 1000` / `0 1 1 999999937` generates 0, 1, 2, …, and took 1.9 s (median of 5 runs, whole program), over the limit. With k near n/2 it would be about as slow as Approach 1.
- **Expected O(n) on random order.** If the values are distinct and in random order, the minimum of a window is equally likely to be at any of its k positions. So it is the oldest one with probability 1/k, and a rescan costs k: about one extra step per element on average. Measured 0.10 s on the official random-looking test with k = 1000.

The input is chosen by the judge, so I count the worst case.

#### Space complexity

**O(n)** for the values, and one position.

#### The bridge to the next approach

> "The weak spot is that I remember one element, and when it leaves I have no idea who is next. The rescan finds the runner-up, and then I forget the rest again. So I want a structure that always knows the next smallest: a heap. Removing the element that leaves is awkward, because it can be anywhere inside the heap. But I only need it gone when it would be on top. So I store positions with the values, and clean the top when it has expired."

### Approach 3: Min-heap with lazy deletion

#### What I say out loud

> "Push every element with its position. Before I read the minimum, I pop the top while its position is outside the window. Every element is pushed once and popped at most once, so it's O(n log n) whatever the input looks like."

#### Intuition

A [[a7-priority-queues|heap]] keeps its smallest entry on top and repairs itself in O(log size) after each change. Expired entries that are not on top do no harm, since only the top is read. Leaving them there until they surface is called **lazy deletion**.

One detail matters at 10^7 elements: creating a small object with two fields per element is expensive. Value and position fit together in one `long`. The value goes in the high bits, so that comparing two `long`s compares the values first. The position goes in the low 24 bits, since 10^7 < 2^24.

#### Algorithm

1. For i from 0 to n − 1:
   - add (value, i) to the heap;
   - if i ≥ k − 1: while the top's position is ≤ i − k, remove it; then `answer ^= top's value`.
2. Print `answer`.

#### Why it is correct

**Invariant:** when the minimum is read at step i, the heap contains every element of the window i−k+1..i, and its top is one of them.

- Every element is added when it arrives, and removed only after it has left the window.
- The cleaning loop stops at an element inside the window. It always finds one, since element i itself is in the heap.
- The top is the smallest entry in the whole heap. The window's elements are all in the heap, so no element of the window is smaller than the top.

#### Dry run

Example 1, k = 5. Entries are written `value@position` in sorted order.

| i | Added | Removed from the top (position ≤ i − 5) | Heap after | Minimum | answer |
|---|---|---|---|---|---|
| 0 | 3@0 | | 3@0 | window not full | 0 |
| 1 | 0@1 | | 0@1, 3@0 | window not full | 0 |
| 2 | 1@2 | | 0@1, 1@2, 3@0 | window not full | 0 |
| 3 | 8@3 | | 0@1, 1@2, 3@0, 8@3 | window not full | 0 |
| 4 | 2@4 | | 0@1, 1@2, 2@4, 3@0, 8@3 | 0 | 0 |
| 5 | 4@5 | | 0@1, 1@2, 2@4, 3@0, 4@5, 8@3 | 0 | 0 |
| 6 | 7@6 | 0@1 | 1@2, 2@4, 3@0, 4@5, 7@6, 8@3 | 1 | 1 |
| 7 | 6@7 | 1@2 | 2@4, 3@0, 4@5, 6@7, 7@6, 8@3 | 2 | 3 |

Prints `3`. The entry 3@0 left the window at i = 5 but stays in the heap to the end, because it never reaches the top.

#### Java code

```java title="Approach 3: min-heap with lazy deletion"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.PriorityQueue;
import java.util.StringTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        StringTokenizer st = new StringTokenizer(in.readLine() + " " + in.readLine());
        int n = Integer.parseInt(st.nextToken()), k = Integer.parseInt(st.nextToken());
        long x = Long.parseLong(st.nextToken()), a = Long.parseLong(st.nextToken());
        long b = Long.parseLong(st.nextToken()), c = Long.parseLong(st.nextToken());

        // An entry packs (value, position) into one long: value in the high bits, so it is compared first.
        PriorityQueue<Long> heap = new PriorityQueue<>();
        int answer = 0;
        for (int i = 0; i < n; i++) {
            heap.add(x << 24 | i);               // i < 10^7 < 2^24
            x = (a * x + b) % c;
            if (i >= k - 1) {
                while ((heap.peek() & 0xFFFFFF) <= i - k) heap.poll();   // the top has left the window
                answer ^= (int) (heap.peek() >> 24);
            }
        }
        System.out.println(answer);
    }
}
```

#### Time complexity

**O(n log n)** in the worst case: n insertions and at most n removals, on a heap that can grow to n entries because expired ones may stay. That is roughly 2 · 10^8 steps at n = 10^7. Measured 0.36–0.69 s for the whole program on five inputs with n = 10^7 (median of 3 runs each, same laptop). It passed every official test here, but the margin is thin, and a slower judge could reject it.

#### Space complexity

**O(n)**: up to n entries. `PriorityQueue<Long>` stores objects. On a typical 64-bit JVM a `Long` takes about 24 bytes and its reference 4 more, so 10^7 entries need roughly 280 MB, more than half of the memory limit.

#### The bridge to the next approach

> "The heap treats every element as a possible future minimum. In the example it still holds 8@3 at the end, although a 2 arrived right after it. Could the 8 ever be a minimum? The 2 is smaller, and it leaves later, so every later window that contains the 8 also contains the 2. The 8 was finished the moment the 2 arrived. If I delete such elements at once, then each remaining element is smaller than everything after it. So the remaining values increase from oldest to newest. The minimum is the oldest one, and I don't need a heap to find it."

### Approach 4: Monotonic deque in a ring buffer (recommended)

#### What I say out loud

> "I keep a deque of values with their positions, increasing from front to back. A new value first removes everything at the back that is at least as large, because those elements are older and not smaller. Then it goes in at the back. If the front's position is i − k or less, it has left, so I drop it. The front is the window's minimum. Every element goes in once and out at most once, so it's O(n) in total."

#### Intuition

Call an element **useless** once a later element is smaller or equal. The later one stays in the window longer, so from then on the older one can never be needed as the minimum.

Delete useless elements the moment they become useless. The survivors line up by age, and their values strictly increase. The front is the minimum. The rest are its successors in the right order, which is the information Approach 2 was missing. A queue open at both ends is a [[a5-deque|deque]], and one kept in sorted order like this is a [[a5-monotonic-queue|monotonic queue]].

```text
Example 1, k = 5, entries are value@position, front on the left

i = 3   8 arrives          0@1  1@2  8@3
i = 4   2 arrives          0@1  1@2  2@4        8 is useless: 2 is smaller and leaves later
i = 5   4 arrives          0@1  1@2  2@4  4@5
i = 6   7 arrives          1@2  2@4  4@5  7@6   0@1 has left the window, 1 is next in line
```

**The ring buffer.** The deque never holds more than k + 1 elements, so it does not need an array of n. A ring buffer is an array whose end is joined to its beginning: index `tail & mask` wraps around by itself when the size is a power of two and `mask` is the size minus 1. The size here is the smallest power of two above k. This also means the values don't have to be stored anywhere else.

#### Algorithm

1. Create `value` and `position` arrays with a power-of-two size above k. `head = tail = 0`, `answer = 0`.
2. For i from 0 to n − 1, with `val` the next generated value:
   - while the deque is not empty and its back value is ≥ `val`, remove the back;
   - add (`val`, i) at the back;
   - if the front's position is ≤ i − k, remove the front;
   - if i ≥ k − 1, `answer ^= front value`.
3. Print `answer`.

#### Why it is correct

**Invariant:** after step i, the deque holds exactly the elements of the window ending at i that have no smaller or equal element after them, oldest first. Their values strictly increase from front to back.

- **Removing at the back loses nothing.** A removed element is older than element i and not smaller. Every later window that contains it also contains element i, so the minimum's value is the same without it.
- **The loop removes all useless elements.** The values increase from front to back, so those ≥ `val` form a group at the back. The loop stops at the first smaller one, and everything before it is smaller too.
- **One `if` is enough at the front.** The window moves by one, so only position i − k expires at step i. Positions increase from front to back, so if it is still in the deque, it is at the front.
- **The front is the minimum.** Take the window's minimum, and its last occurrence if several tie. Nothing after it is smaller or equal, so it is in the deque. The values increase, so it is the front.
- **The deque is never empty when read:** element i was added in this step, and it is inside the window.
- **The ring never overflows.** Before the new element is added, the deque holds elements of the previous window only: at most k. After adding there are at most k + 1, and the size is larger than k.

Every i from k − 1 to n − 1 contributes the minimum of one window, so each window is counted once.

**The 20-second version to say to the interviewer:**

> "An older element that is not smaller than a newer one can never be the minimum again, because the newer one stays in the window longer. So I remove such elements from the back as each new value arrives. What's left increases from front to back, and the front is the minimum. I drop the front when its position leaves the window. Each element is added once and removed at most once, so it's O(n) time and O(k) memory."

#### Dry run

Example 1, k = 5. Entries are `value@position`, front first. States printed by the code.

| i | val | Removed at the back (≥ val) | Expired at the front (≤ i − 5) | Deque after | Minimum | answer |
|---|---|---|---|---|---|---|
| 0 | 3 | | | 3@0 | window not full | 0 |
| 1 | 0 | 3@0 | | 0@1 | window not full | 0 |
| 2 | 1 | | | 0@1, 1@2 | window not full | 0 |
| 3 | 8 | | | 0@1, 1@2, 8@3 | window not full | 0 |
| 4 | 2 | 8@3 | | 0@1, 1@2, 2@4 | 0 | 0 |
| 5 | 4 | | | 0@1, 1@2, 2@4, 4@5 | 0 | 0 |
| 6 | 7 | | 0@1 | 1@2, 2@4, 4@5, 7@6 | 1 | 1 |
| 7 | 6 | 7@6 | 1@2 | 2@4, 4@5, 6@7 | 2 | 3 |

Prints `3`. At i = 6 the minimum leaves, and its successor is already waiting behind it. Approach 2 had to rescan there.

#### Java code

```java title="Approach 4: monotonic deque in a ring buffer (recommended)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.StringTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        StringTokenizer st = new StringTokenizer(in.readLine() + " " + in.readLine());
        int n = Integer.parseInt(st.nextToken()), k = Integer.parseInt(st.nextToken());
        long x = Long.parseLong(st.nextToken()), a = Long.parseLong(st.nextToken());
        long b = Long.parseLong(st.nextToken()), c = Long.parseLong(st.nextToken());

        int size = Integer.highestOneBit(k) << 1;    // a power of two above k, so "& mask" wraps around
        int mask = size - 1;
        int[] value = new int[size], position = new int[size];
        int head = 0, tail = 0;                  // the deque is head..tail-1; values increase
        int answer = 0;
        for (int i = 0; i < n; i++) {
            int val = (int) x;                   // every value is at most 10^9
            x = (a * x + b) % c;                 // a * x can reach 10^18: needs long
            while (tail > head && value[(tail - 1) & mask] >= val) tail--;   // useless from now on
            value[tail & mask] = val;
            position[tail & mask] = i;
            tail++;
            if (position[head & mask] <= i - k) head++;                      // has left the window
            if (i >= k - 1) answer ^= value[head & mask];
        }
        System.out.println(answer);
    }
}
```

`head` and `tail` only ever grow, up to n ≤ 10^7, so they fit in an `int`. The deque's length is `tail - head`. In an interview, `ArrayDeque<Integer>` of positions plus an array of values shows the same idea with less index work, at the price of boxed objects.

#### Time complexity

**O(n) in the worst case, O(1) amortized per element.** Each element is added once and removed at most once, at the back or at the front. So the `while` loop runs at most n times over the whole program, although one step alone can remove up to k elements. "Amortized" means averaged over the run in this way. At n = 10^7 that is a few times 10^7 simple operations. Measured 0.08–0.13 s for the whole program on five inputs with n = 10^7: increasing, decreasing and random-looking values, with k = 1000 and k = n/2 (median of 5 runs each, OpenJDK 17 on a laptop, JVM start-up included).

#### Space complexity

**O(k)**: two `int` arrays with fewer than 2k + 1 slots each. In the worst case, k = 10^7, they have 2^24 slots each, about 134 MB together. For small k they are tiny.

#### The bridge to the next approach

> "The time is optimal up to the constant, so there is no next step on the ladder. There is a different route to the same O(n), though. The deque uses the fact that values can be compared. If the operation were gcd or OR, 'useless' would have no meaning. A method that never removes anything would cover those too."

### Alternative: two stacks in a ring buffer

This is the method recommended on the [[cses-sliding-window-or|Sliding Window Or]] page, with `min` in place of `|`. It has the same cost as the deque. It wins when the operation is not min or max, and it is worth knowing as a second O(n) answer.

#### What I say out loud

> "A minimum over a range that only grows is easy. So I cut the array into blocks of k. Every window is the end of one block plus the beginning of the next. For the finished block I store suffix minimums, and for the current block I keep one running minimum. The window's minimum is the smaller of the two."

#### Intuition

A window of length k never touches more than two neighbouring blocks of length k. Its part in the older block is a **suffix** (it runs to the end of that block). Its part in the newer block is a **prefix** (it starts at the beginning). Both can be computed without ever removing an element. (See [[a2-prefix-suffix|prefix and suffix]] arrays.)

```text
k = 5        older block           current block
v          [ 3  0  1  8  2 ]     [ 4  7  6 ]
suffix min   0  0  1  2  2         running min after 4, 7:  4

window 1 8 2 | 4 7   =   min( suffix min at the 1,  running min )   =   min(1, 4)   =   1
```

The k values of the older block sit in a buffer of k slots. When the next block begins, one backward pass turns them into suffix minimums in place. It is called "two stacks" because it is a queue built from two stacks: the current block is the stack where elements arrive, and the backward pass turns it over into the stack they leave from.

#### Algorithm

1. `buf = new int[k]`, `backMin` = the largest `int`, `slot = 0`.
2. For i from 0 to n − 1, with `val` the next value:
   - if slot = 0 and i > 0: for j from k − 2 down to 0, `buf[j] = min(buf[j], buf[j + 1])`, and reset `backMin`;
   - `buf[slot] = val`, `backMin = min(backMin, val)`;
   - if i ≥ k − 1: the window's minimum is min(`buf[slot + 1]`, `backMin`), or only `backMin` when slot = k − 1;
   - advance `slot`, returning to 0 after k − 1.
3. Print `answer`.

#### Why it is correct

At step i, let s = i mod k.

- **Current block:** slots 0..s hold v[i−s..i], and `backMin` is their minimum, since it was reset when the block began.
- **Older block:** slot s + 1 has not been overwritten since the backward pass. It holds the minimum of v[i−k+1..i−s−1], from the first element still in the window to the end of the older block.
- **Together** these two ranges are exactly the window i−k+1..i. When s = k − 1 the window is the current block alone, and the older part is empty.

#### Dry run

Example 1, k = 5. States printed by the code.

| i | val | slot | buf after | backMin | buf[slot + 1] | Minimum | answer |
|---|---|---|---|---|---|---|---|
| 0 | 3 | 0 | 3, 0, 0, 0, 0 | 3 | | window not full | 0 |
| 1 | 0 | 1 | 3, 0, 0, 0, 0 | 0 | | window not full | 0 |
| 2 | 1 | 2 | 3, 0, 1, 0, 0 | 0 | | window not full | 0 |
| 3 | 8 | 3 | 3, 0, 1, 8, 0 | 0 | | window not full | 0 |
| 4 | 2 | 4 | 3, 0, 1, 8, 2 | 0 | none (slot = k − 1) | 0 | 0 |
| 5 | 4 | 0 | 4, 0, 1, 2, 2 | 4 | 0 | 0 | 0 |
| 6 | 7 | 1 | 4, 7, 1, 2, 2 | 4 | 1 | 1 | 1 |
| 7 | 6 | 2 | 4, 7, 6, 2, 2 | 4 | 2 | 2 | 3 |

At i = 5 the backward pass turned 3, 0, 1, 8, 2 into 0, 0, 1, 2, 2, and then slot 0 was overwritten by the 4. Prints `3`.

#### Java code

```java title="Alternative: two stacks in a ring buffer"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.StringTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        StringTokenizer st = new StringTokenizer(in.readLine() + " " + in.readLine());
        int n = Integer.parseInt(st.nextToken()), k = Integer.parseInt(st.nextToken());
        long x = Long.parseLong(st.nextToken()), a = Long.parseLong(st.nextToken());
        long b = Long.parseLong(st.nextToken()), c = Long.parseLong(st.nextToken());

        int[] buf = new int[k];                  // element i lives in slot i % k
        int backMin = Integer.MAX_VALUE;         // minimum of the elements written since the last rebuild
        int slot = 0, answer = 0;
        for (int i = 0; i < n; i++) {
            int val = (int) x;
            x = (a * x + b) % c;
            if (slot == 0 && i > 0) {
                // The buffer holds the last k elements in order: turn it into suffix minimums.
                for (int j = k - 2; j >= 0; j--) buf[j] = Math.min(buf[j], buf[j + 1]);
                backMin = Integer.MAX_VALUE;
            }
            buf[slot] = val;                     // replaces the element that has left the window
            backMin = Math.min(backMin, val);
            if (i >= k - 1) {
                int front = slot + 1 < k ? buf[slot + 1] : Integer.MAX_VALUE;   // older part of the window
                answer ^= Math.min(front, backMin);
            }
            if (++slot == k) slot = 0;
        }
        System.out.println(answer);
    }
}
```

#### Time complexity

**O(n) in the worst case, O(1) amortized per element.** The backward pass costs k − 1 steps and runs once every k elements, so all passes together take at most about n steps. Measured 0.09–0.10 s on the same five inputs as Approach 4: no meaningful difference between the two here.

#### Space complexity

**O(k)**: one `int` array of k slots, at most 40 MB.

## 5. Comparison table

n is the number of elements, k the window size.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Scan every window | O(n·k) | O((n − k + 1)·k), about 2.5 · 10^13 steps at k = n/2 | O(n) |
| 2. Rescan when the minimum leaves | O(n) if the order is random | O(n·k), on increasing values | O(n) |
| 3. Min-heap, lazy deletion | O(n log n) | O(n log n); 0.36–0.69 s measured | O(n), as objects |
| 4. Monotonic deque | O(n) | O(n) in total, up to O(k) for one step; 0.08–0.13 s measured | O(k) |
| Alternative: two stacks | O(n) | O(n) in total, O(k) for one step in k; 0.09–0.10 s measured | O(k) |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Scan | Follows the definition | Hopeless for middle k | Reference for testing, or tiny k |
| 2. Rescan | Very short; fast on random data | One increasing array ruins it | When the data is known to be random |
| 3. Heap | Safe worst case with a standard structure | Memory-hungry; thin time margin at 10^7 | At n around 10^5, if the deque does not come to mind |
| 4. Deque | Linear, one pass, O(k) memory | Needs the "useless element" argument | The answer to give |
| Alternative: two stacks | Works for any associative operation (OR, gcd, min) | The buffer's meaning is harder to explain | When the operation is not min or max |

## 6. Which solution to give, and when to stop optimizing

**The solution I recommend:** Approach 4. It is linear on every input, needs one pass and O(k) memory, and rests on one sentence: an older element that is not smaller than a newer one is useless.

**Is it optimal?** For an array you have to read, yes: in the worst case a correct algorithm must inspect essentially every element, because any unread one could be the smallest. That gives an Ω(n) worst-case lower bound. Here the input is only six numbers, so that argument does not apply directly. I know of no way to skip generating the values, but I would not claim a proof.

**When another is better in practice:** for gcd, OR or AND over a window, use the two-stack version, since those operations have no notion of a useless element. For n around 10^5, the heap is a safe choice if you are more confident with it.

**Where to stop:** at Approach 4. A full [[a12-sparse-tables|sparse table]] answers any range minimum in O(1), but it would need about 24 arrays of up to 10^7 `int`s, close to 1 GB, which is over the memory limit.

## 7. Interview script: code it and test it

### What I say while coding

> "The generator runs in `long`; the values I store are `int`s."

> "I store the value and the position. The value is for comparing, the position is for knowing when it leaves."

> "First clean the back, then add, then check the front, then read. If I read before checking the front, I could use an element that has already left."

> "The ring's size is a power of two above k, because right after adding there can be k + 1 elements."

### Testing out loud

**Example 1 (normal case):** traced in section 4. Prints `3`.

**Example 2, increasing values, k = 2:** nothing is ever removed at the back, and the front expires at every step from i = 2.

| i | val | Expired | Deque after | answer |
|---|---|---|---|---|
| 0 | 1 | | 1@0 | 0 |
| 1 | 2 | | 1@0, 2@1 | 1 |
| 2 | 3 | 1@0 | 2@1, 3@2 | 1 ^ 2 = 3 |
| 3 | 4 | 2@1 | 3@2, 4@3 | 3 ^ 3 = 0 |
| 4 | 5 | 3@2 | 4@3, 5@4 | 0 ^ 4 = 4 |

Prints `4`.

**k = 1:** `8 1` / `3 7 1 11`. After each step the deque holds only the new element, so the answer is the xor of all values, `13`.

**k = n:** `8 8` / `3 7 1 11`. Nothing expires, and the one window is read at i = 7. Its minimum is `0`.

**All values equal:** `4 2` / `4 1 0 10` gives 4, 4, 4, 4. Each new 4 removes the previous one, so the deque always holds one element. Three windows give 4 ^ 4 ^ 4 = `4`.

**c = 1:** `4 2` / `5 3 9 1` gives 5, 0, 0, 0. Every window's minimum is 0. Prints `0`.

**First value above c:** `1 1` / `5 1 0 3` prints `5`, not 5 mod 3 = 2.

**Official tests:** Approach 3, Approach 4 and the alternative print the expected output on all 7 official CSES tests stored with this site, within the time limit on my laptop. Approach 2 is also correct on all 7, but too slow on the increasing one. Approach 1 is correct on the six it finished; I stopped it after 12 s on the test with k = n/2.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 3 min | Generator, x_1, one output number, limits |
| Brute force and rescan | 5 min | Why one remembered minimum is not enough: increasing values |
| Heap | 4 min | O(n log n) with lazy deletion, as a safe fallback |
| Deque | 8 min | The useless-element argument and the invariant |
| Code | 8 min | About 15 lines after the input |
| Test | 7 min | Example 1, increasing values, k = 1, equal values |
| Follow-ups | 10 min | Maximum, other operations, streams |

Spend the most time on the deque argument, because the code follows from it. When stuck, write down a window by hand and cross out every element that can no longer become a minimum.

## 9. Interviewer challenges

### About the idea

#### Why is it safe to delete an element that is still in the window?

**What they are testing:** the argument the whole method rests on.

**How to reason:** compare the two elements by value and by the time they leave.

**What I say:** "I only delete an element when a newer one is smaller or equal. The newer one stays in the window at least as long as the older one does. So in every later window that contains the older one, the newer one is there too, and it's no larger. The minimum's value never depends on the deleted element."

**Nuance:** larger elements that arrive *later* must stay. In Example 1 the 4 at position 5 is behind the 2, and it would become the minimum if the 2 expired first.

#### Why isn't remembering the minimum and the second minimum enough?

**What they are testing:** whether you see that the number of successors has no fixed limit.

**How to reason:** look for an input that uses up any fixed number of remembered elements.

**What I say:** "On an increasing array, each element becomes the minimum in turn. With two remembered values, both are used up after two steps, and I have to rescan. An increasing window of k elements needs all k of them, and that's why the deque can grow to k."

**Nuance:** on random data the deque is short on average: the expected number of survivors in a window of k distinct values in random order is 1 + 1/2 + … + 1/k, about ln k.

### About the recommended approach

#### One step can remove k elements. How can you say O(1)?

**What they are testing:** amortized analysis.

**How to reason:** count removals over the whole run.

**What I say:** "I say O(1) amortized. Every removal needs an earlier insertion, and there are n insertions. So there are at most n removals in total, and the whole program is O(n). A single step can still cost O(k)."

**Nuance:** for a strict limit per step, a balanced tree such as `TreeMap` with counts gives O(log k) worst case for every step, but it is slower overall.

#### Why store positions? Couldn't you compare the front's value with the leaving value?

**What they are testing:** whether you can judge a common variant, including its behaviour on ties.

**How to reason:** the deque may have already dropped the leaving element, and there may be equal values.

**What I say:** "You can, with care. If the deque keeps equal values, so it pops only while the back is strictly larger, then 'remove the front if it equals the leaving value' works. With my `>=` it would be wrong: for the values 4, 4 and k = 1, the first 4 is already gone when the second arrives, and the test would then remove the second one. Positions avoid the question."

**Nuance:** the value variant also needs the leaving value itself, so you would keep the last k values somewhere, which costs the same memory as positions.

## 10. Follow-up questions the interviewer might ask

**"Maximum instead of minimum."**
Turn the comparison around: remove from the back while the value there is ≤ the new one. O(n). See [[nc-sliding-window-maximum|Sliding Window Maximum]].

**"Maximum minus minimum of each window."**
Two deques, one for each. O(n) time, O(k) memory.

**"The longest window in which maximum minus minimum is at most a limit."**
The same two deques, but the left edge moves only while the limit is broken. O(n).

**"The OR or the gcd of each window."**
The deque does not apply. Use the two-stack alternative with that operation. For OR see [[cses-sliding-window-or|Sliding Window Or]].

**"The median of each window."**
The middle element can come from anywhere, so nothing is useless. Use two balanced halves, with heaps and lazy deletion or with trees: O(n log k).

**"The best sum of a subarray with length between a and b."**
A sliding window minimum over prefix sums: [[cses-maximum-subarray-sum-ii|Maximum Subarray Sum II]]. O(n).

**"Many queries (l, r) with different lengths, in any order."**
A sparse table: O(n log n) to prepare, O(1) per query.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Keeping only the current minimum.** When it leaves, the next one is unknown. Rescanning is correct, but costs O(n·k) on increasing values.
- **Treating the minimum like a sum.** A sum can subtract the element that leaves. A minimum cannot be undone.
- **Counting the inner loop as O(k) per element.** The removals add up to at most n over the whole run.

### Implementation mistakes

> [!MISTAKE] Forgetting that the front can expire
> Without the front check, an old minimum stays forever. Example 1 then prints `0` instead of `3` (verified). Example 2 happens to print the right `4` even with this bug, because the ring overflows and overwrites the front, so one passing test proves little.

- **Expiring one step late (`< i - k`).** The window then has k + 1 elements: Example 2 prints `1` instead of `4` (verified).
- **Comparing the wrong way at the back (`<=`).** That keeps the maximum: Example 1 prints `0`, from 8 ^ 8 ^ 8 ^ 8 (verified).
- **Recording before the first window is full.** Without `i >= k - 1`, Example 1 prints `0` instead of `3` (verified).
- **A ring that is too small.** With a size of 4 for k = 5, new elements overwrite live ones: Example 1 prints `1` (verified).
- **`int` arithmetic in the generator.** `4 2` / `333333333 7 1 999999937` prints `714508037` instead of `333334458` (verified). Both examples still pass, since their numbers are small.
- **In the two-stack version, not resetting `backMin` at a new block.** Example 1 prints `0` (verified).

## 12. Pattern recognition

**The pattern:** a minimum or maximum over a sliding window. Drop every element that a newer one makes useless, and the rest form a sorted queue with the answer at the front: a monotonic deque.

**Signals in the problem statement:**

- "The minimum (or maximum) of each window of k elements".
- "The best of the last k values" inside a larger calculation, such as a dynamic programming step.
- An operation that cannot be undone when an element leaves, on values that can be compared.

**Related problems in this list:**

- [[nc-sliding-window-maximum|Sliding Window Maximum]]: the same problem with the order reversed and all results returned.
- [[cses-maximum-subarray-sum-ii|Maximum Subarray Sum II]]: this window minimum, applied to prefix sums.
- [[cses-sliding-window-or|Sliding Window Or]]: an operation without useless elements, solved with two stacks.
- [[cses-nearest-smaller-values|Nearest Smaller Values]]: the same back-popping rule on a stack, without expiry.

**Takeaway:** when a newer element is at least as good and stays longer, forget the older one. What you have left is already sorted.

## 13. 60-second revision card

**Key insight:** an older element that is not smaller than a newer one can never be a window minimum again. Delete it at once.

**Invariant:** the deque holds the window's elements that have no smaller or equal element after them. Positions and values increase from front to back, so the front is the minimum.

**Complexity:** O(n) time in total, O(k) memory. Heap: O(n log n) time, O(n) memory.

**Code skeleton:**

```java title="Sliding Window Minimum, monotonic deque in a ring buffer"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.StringTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        StringTokenizer st = new StringTokenizer(in.readLine() + " " + in.readLine());
        int n = Integer.parseInt(st.nextToken()), k = Integer.parseInt(st.nextToken());
        long x = Long.parseLong(st.nextToken()), a = Long.parseLong(st.nextToken());
        long b = Long.parseLong(st.nextToken()), c = Long.parseLong(st.nextToken());
        int mask = (Integer.highestOneBit(k) << 1) - 1;
        int[] value = new int[mask + 1], position = new int[mask + 1];
        int head = 0, tail = 0, answer = 0;
        for (int i = 0; i < n; i++, x = (a * x + b) % c) {
            while (tail > head && value[(tail - 1) & mask] >= x) tail--;
            value[tail & mask] = (int) x;
            position[tail++ & mask] = i;
            if (position[head & mask] <= i - k) head++;
            if (i >= k - 1) answer ^= value[head & mask];
        }
        System.out.println(answer);
    }
}
```

**Main traps:**

- Remove at the back while value ≥ new; expire the front when its position is ≤ i − k.
- The ring's size must be above k.
- Generator in `long`; x_1 not reduced; record only from i = k − 1.

**What to say in one breath:** "When a new value arrives, every older value that is at least as large becomes useless, because the new one is no larger and stays longer. I pop those from the back of a deque, add the new value with its position, and drop the front if it has left the window. The deque increases from front to back, so the front is the minimum. Each element enters once and leaves at most once: O(n) time, O(k) memory."
