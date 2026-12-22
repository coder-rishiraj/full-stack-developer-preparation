---
problemId: cses-maximum-subarray-sum-ii
title: Maximum Subarray Sum II
source: cses
sourceUrl: https://cses.fi/problemset/task/1644
difficulty: medium
patterns: [sorting-searching, prefix-sum, monotonic-queue, sliding-window, heap]
relatedLessons: [a2-prefix-suffix, a2-kadane, a2-sliding-window, a5-monotonic-queue, a5-deque, a7-priority-queues, a14-deriving-optimization]
companies: []
timeToSolve: 30
---

## 1. Problem restatement

You are given n integers and two lengths a ≤ b. Choose a contiguous piece of the array (a subarray) whose length is at least a and at most b, so that its sum is as large as possible. Print that sum. This is a whole program: it reads standard input and writes standard output.

**Example 1** (the CSES example)

- Input: `8 1 2` / `-1 3 -2 5 3 -5 2 2`
- Output: `8`
- Why: the piece `[5, 3]` has length 2 and sum 8. The longer piece `[3, -2, 5, 3]` has sum 9, but its length 4 is not allowed.

**Example 2** (an extra example)

- Input: `4 2 3` / `-5 -2 -3 -4`
- Output: `-5`
- Why: you must take at least 2 elements. The sums of length 2 are −7, −5 and −7, and those of length 3 are −10 and −9. The largest is −5. The single element −2 is too short, and taking nothing is not allowed.

**What the problem statement guarantees**

- 1 ≤ n ≤ 2 · 10^5.
- 1 ≤ a ≤ b ≤ n, so at least one allowed piece exists.
- −10^9 ≤ x_i ≤ 10^9.
- Input: n, a and b on the first line, the n values on the second. Output: one integer.
- Time limit: 1 second (memory limit 512 MB).

## 2. Practice first: try it before reading on

If you have not solved this yourself yet, stop here. You may know the version without length limits. Its famous short solution does not carry over, and finding out why is half of this exercise. Everything below this section stays hidden until you ask for it.

**How to practise**

1. Set a timer for 30 minutes and talk out loud.
2. Write the slowest correct program and count its steps for n = 2 · 10^5, a = 1, b = n.
3. Remove the repeated work one piece at a time. After each improvement, say what is still being repeated.
4. Decide what your program prints when every value is negative.
5. Trace your final idea on Example 1.

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> Fix the position where the piece ends. How many different starting positions are allowed? When the end moves one step to the right, how does that set of starting positions change?

> [!HINT] Hint 2: the kind of tool you need
> Write the sum of a piece as a difference of two running totals. For a fixed end, one of the two is fixed, so you want the other to be as small as possible, among a group of candidates that slides to the right. Which candidates can never be the smallest again?

> [!HINT] Hint 3: almost the whole plan
> Let P[i] be the sum of the first i values. A piece ending after position `end` has sum P[end] − P[start], with start between end − b and end − a. Keep the useful starts in a queue open at both ends. When a new start arrives, drop every start at the back whose P is at least as large. Drop the front when it is more than b behind `end`. The front is then the best start.

**Check yourself before revealing the walkthrough**

- [ ] My program prints `8` for Example 1 and `-5` for Example 2
- [ ] I can say exactly which starts are allowed for a given end, including the first few ends
- [ ] I can explain why the well-known solution without length limits gives a wrong answer here
- [ ] I know how large a sum can get, and which type holds it

## 3. Interview script: understand the problem (≈3 min)

**Me:** I get n numbers and two lengths, a and b. I want the largest sum of a contiguous subarray whose length is between a and b. Are both ends of that range included?

**Interviewer:** Yes, both a and b are allowed lengths.

**Me:** Can values be negative? And if all of them are, do I return the least bad sum, or 0 for "take nothing"?

**Interviewer:** Values go from −10^9 to 10^9. You must take at least a elements, and a is at least 1, so the answer can be negative.

**Me:** So I can't start my "best so far" at 0. Is there always an allowed subarray?

**Interviewer:** Yes, a ≤ b ≤ n.

**Me:** Let me do the example by hand: `-1 3 -2 5 3 -5 2 2` with lengths 1 to 2. The best single value is 5. The pairs sum to 2, 1, 3, 8, −2, −3, 4. So 8. Without the limit I'd take 3, −2, 5, 3 for 9, so the limit matters.

**Interviewer:** Right. How big is n?

**Me:** 2 · 10^5 in the statement. The largest sum is 2 · 10^5 · 10^9 = 2 · 10^14, so I need `long`. And trying every start with every length can reach about 2 · 10^10 pairs, too many for one second. I'm aiming for about n log n or n.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| 1 ≤ n ≤ 2 · 10^5 | Checking every (start, end) pair is up to about 2 · 10^10 steps: too slow. O(n log n) and O(n) both fit. |
| 1 ≤ a ≤ b ≤ n | An allowed piece always exists. The empty piece is never allowed. The first possible end is after a elements. |
| −10^9 ≤ x_i ≤ 10^9 | Sums reach ±2 · 10^14: use `long`. The answer can be negative. |
| Time limit 1 s | Read input with a `BufferedReader`; `Scanner` is much slower on 2 · 10^5 numbers. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| Lengths a and b themselves are allowed | The allowed starts are end − b to end − a, both included. Off-by-one errors live here. |
| All-negative input gives a negative answer | `best` starts at the smallest `long`, not at 0. |
| Only the sum is printed, not the piece | I don't need to remember positions for the output. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| Numbers may be split over lines differently from the statement | My reader takes the next token wherever it is. |
| O(n) extra memory is fine | An array of 2 · 10^5 `long`s is 1.6 MB, far below 512 MB. |

### Edge cases I will keep in mind

- n = 1: the only value is the answer.
- a = b: every allowed piece has the same length.
- a = b = n: the whole array is the only choice.
- a = 1, b = n: no real limit, the classic maximum subarray problem.
- All values negative: a negative answer.
- Three values of 10^9 taken together: the sum 3 · 10^9 does not fit in an `int`.

## 4. Think out loud: from first idea to best solution

> "Brute force: every start, every allowed length, add up the elements. The adding repeats work, so use prefix sums: a sum becomes one subtraction. Then for each end I look for the smallest prefix value among the allowed starts, and that search repeats work too, because the allowed starts for neighbouring ends overlap almost completely. A heap finds the minimum in log time. A monotonic deque finds it in constant time, on average over the run."

### Approach 1: Add up every allowed piece (too slow)

This rung takes about n³/6 steps when a = 1 and b = n. That is around 10^15 at the largest n, so I would not submit it.

#### What I say out loud

> "Try every start and every length from a to b, add up the elements from scratch, and keep the largest sum. It follows the definition word for word, so I trust it, and I'll use it to test the faster versions."

#### Intuition

The definition of the answer is "the largest among these sums". Computing all of them leaves nothing to prove.

#### Algorithm

1. `best` = the smallest `long`.
2. For each start from 0 to n − 1, and each length from a to b that still fits in the array: add up the elements, and update `best`.
3. Print `best`.

#### Why it is correct

- **Only valid answers:** each sum is that of a contiguous piece with length between a and b.
- **Cannot miss one:** every start is tried with every allowed length that fits.

#### Dry run

Example 1: `-1 3 -2 5 3 -5 2 2`, a = 1, b = 2. Starts are 0-based.

| start | Sum of length 1 | Sum of length 2 | best after | Why |
|---|---|---|---|---|
| 0 | −1 | −1 + 3 = 2 | 2 | 2 beats −1 |
| 1 | 3 | 3 − 2 = 1 | 3 | 3 alone is better |
| 2 | −2 | −2 + 5 = 3 | 3 | equal to best |
| 3 | 5 | 5 + 3 = 8 | 8 | new best |
| 4 | 3 | 3 − 5 = −2 | 8 | no improvement |
| 5 | −5 | −5 + 2 = −3 | 8 | no improvement |
| 6 | 2 | 2 + 2 = 4 | 8 | no improvement |
| 7 | 2 | does not fit | 8 | the array ends |

Prints `8`.

#### Java code

```java title="Approach 1: add up every allowed piece (only for small n)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.StringTokenizer;

public class Main {
    static StringTokenizer st;
    static BufferedReader in;

    static int nextInt() throws IOException {
        while (st == null || !st.hasMoreTokens()) st = new StringTokenizer(in.readLine());
        return Integer.parseInt(st.nextToken());
    }

    public static void main(String[] args) throws IOException {
        in = new BufferedReader(new InputStreamReader(System.in));
        int n = nextInt(), a = nextInt(), b = nextInt();
        int[] x = new int[n];
        for (int i = 0; i < n; i++) x[i] = nextInt();

        long best = Long.MIN_VALUE;              // the answer can be negative
        for (int start = 0; start < n; start++) {
            for (int len = a; len <= b && start + len <= n; len++) {
                best = Math.max(best, sumFromScratch(x, start, len));
            }
        }
        System.out.println(best);
    }

    /** x[start] + ... + x[start + len - 1], added up from nothing. */
    static long sumFromScratch(int[] x, int start, int len) {
        long sum = 0;
        for (int i = start; i < start + len; i++) sum += x[i];
        return sum;
    }
}
```

#### Time complexity

Let L = b − a + 1 be the number of allowed lengths. There are at most n · L pairs of start and length, and each sum adds up to b elements: **O(n · L · b)**. With a = 1 and b = n this is about n³/6 additions, because long pieces have few starts. That is about 1.3 · 10^15 at n = 2 · 10^5. Measured: 0.7 s at n = 2,000 and 6.3 s at n = 4,000 (one run each, whole program, OpenJDK 17 on a laptop).

#### Space complexity

**O(n)** for the values. Beyond the input array, a few variables.

#### The bridge to the next approach

> "Where is the repetition? The piece from 3 to 8 and the piece from 3 to 9 share almost all their elements, and I add them up twice. What would let me get any sum without adding? A running total. If P[i] is the sum of the first i values, then the piece after position `start` up to position `end` is P[end] − P[start]: everything up to the end, minus everything before the start. One subtraction instead of a loop."

### Approach 2: Prefix sums, and scan the allowed starts (too slow)

#### What I say out loud

> "I compute running totals once. For each end, the piece's sum is P[end] − P[start]. P[end] is fixed, so the best start is the one with the smallest P. The length must be between a and b, so start runs from end − b to end − a. I scan those and take the minimum."

#### Intuition

Keep a running total of everything to the left of each position. This is called a [[a2-prefix-suffix|prefix sum]]. Think of a road with distance markers: to know the length of a stretch, you subtract the marker at its beginning from the marker at its end. You don't walk it again.

It also changes the question. "Find the best piece" becomes "for each end, find the **smallest prefix value** among the allowed starts".

```text
position i:   0   1   2   3   4   5   6   7   8
x:              -1   3  -2   5   3  -5   2   2
P[i]:         0  -1   2   0   5   8   3   5   7

end = 5, lengths 1 to 2:  allowed starts are 3 and 4
sum of piece = P[5] - P[start]:   8 - 0 = 8   or   8 - 5 = 3
```

Position i means "after the first i values", so there are n + 1 positions, from 0 to n.

#### Algorithm

1. `prefix[0] = 0`, `prefix[i] = prefix[i − 1] + x_i`.
2. For each end from a to n:
   - the allowed starts are max(0, end − b) to end − a;
   - `best = max(best, prefix[end] − smallest prefix among them)`.
3. Print `best`.

#### Why it is correct

- **The difference is the sum:** prefix[end] counts values 1 to end, prefix[start] counts values 1 to start. Subtracting leaves values start + 1 to end, which is a piece of length end − start.
- **Only valid answers:** start ≤ end − a gives length ≥ a, and start ≥ end − b gives length ≤ b. Start ≥ 0 keeps the piece inside the array.
- **Cannot miss one:** every allowed piece has some end ≥ a and some start in that range. For a fixed end, the smallest prefix[start] gives the largest difference, so skipping the others loses nothing.

#### Dry run

Example 1, with P as in the picture above.

| end | P[end] | Allowed starts | Their P values | Smallest | P[end] − smallest | best |
|---|---|---|---|---|---|---|
| 1 | −1 | 0..0 | 0 | 0 | −1 | −1 |
| 2 | 2 | 0..1 | 0, −1 | −1 | 3 | 3 |
| 3 | 0 | 1..2 | −1, 2 | −1 | 1 | 3 |
| 4 | 5 | 2..3 | 2, 0 | 0 | 5 | 5 |
| 5 | 8 | 3..4 | 0, 5 | 0 | 8 | 8 |
| 6 | 3 | 4..5 | 5, 8 | 5 | −2 | 8 |
| 7 | 5 | 5..6 | 8, 3 | 3 | 2 | 8 |
| 8 | 7 | 6..7 | 3, 5 | 3 | 4 | 8 |

Prints `8`. Look at the "Allowed starts" column: each row drops one start on the left and gains one on the right.

#### Java code

```java title="Approach 2: prefix sums, scan the allowed starts (too slow for large ranges)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.StringTokenizer;

public class Main {
    static StringTokenizer st;
    static BufferedReader in;

    static int nextInt() throws IOException {
        while (st == null || !st.hasMoreTokens()) st = new StringTokenizer(in.readLine());
        return Integer.parseInt(st.nextToken());
    }

    public static void main(String[] args) throws IOException {
        in = new BufferedReader(new InputStreamReader(System.in));
        int n = nextInt(), a = nextInt(), b = nextInt();
        long[] prefix = new long[n + 1];         // prefix[i] = sum of the first i values
        for (int i = 1; i <= n; i++) prefix[i] = prefix[i - 1] + nextInt();

        long best = Long.MIN_VALUE;              // the answer can be negative
        for (int end = a; end <= n; end++) {
            best = Math.max(best, prefix[end] - smallestPrefix(prefix, Math.max(0, end - b), end - a));
        }
        System.out.println(best);
    }

    /** The smallest of prefix[from..to], found by looking at all of them. */
    static long smallestPrefix(long[] prefix, int from, int to) {
        long min = prefix[from];
        for (int i = from + 1; i <= to; i++) min = Math.min(min, prefix[i]);
        return min;
    }
}
```

#### Time complexity

Building the prefix sums takes n steps. Then each of the at most n ends scans at most L = b − a + 1 starts: **O(n · L)**. With a = 1 and b = n that is about n²/2 = 2 · 10^10 comparisons. Measured 3.7 s for that case and 2.0 s for a = n/4, b = 3n/4, both at n = 2 · 10^5 (one run each): over the 1 s limit. It is fast when b − a is small.

#### Space complexity

**O(n)**: n + 1 `long`s, 1.6 MB.

#### The bridge to the next approach

> "The bottleneck is the scan: for every end I look at up to L starts to find one minimum. But the next end's starts are the same, minus one on the left, plus one on the right. I keep forgetting what I learned. I need a structure that holds the current starts, gives me the smallest prefix fast, and copes with one arriving and one leaving. 'Give me the smallest' is what a heap does. The catch is that a heap can't easily remove an element from the middle. Do I need to? A start that is too old only hurts if it is on top. So I can leave it in, and throw it away when it reaches the top."

### Approach 3: Min-heap with lazy deletion

#### What I say out loud

> "I keep a min-heap of pairs: prefix value and position. For each end, I add the start that has become allowed, end − a. Then I look at the top. If its position is below end − b, it's too far back, so I throw it away and look again. When the top is allowed, it's the smallest allowed prefix."

#### Intuition

A [[a7-priority-queues|priority queue]] (heap) always has its smallest entry on top, and adding or removing an entry costs O(log size). Expired starts may stay buried inside it. They do no harm there, because we only ever read the top. This is called **lazy deletion**: delete something when it gets in the way, not when it expires.

An expired start never becomes allowed again, because the left edge end − b only moves right. So throwing it away is safe.

#### Algorithm

1. Compute the prefix sums.
2. For each end from a to n:
   - add (prefix[end − a], end − a) to the heap;
   - while the top's position is less than end − b, remove it;
   - `best = max(best, prefix[end] − top's prefix value)`.
3. Print `best`.

#### Why it is correct

**Invariant:** after the cleaning loop, the heap contains every allowed start for this end (and maybe some expired ones), and its top is allowed.

- **Every allowed start is in the heap.** Start s is added when end = s + a, the first moment it is allowed. It is removed only when it is below end − b, that is, expired.
- **The loop ends with a non-empty heap.** The start added at this step, end − a, is allowed because a ≤ b, so it is never removed at this step.
- **The top is the minimum over the allowed starts.** It is the smallest of everything in the heap, a group that includes all allowed starts, and it is itself allowed.

#### Dry run

Example 1. Heap entries are written `P@position` and listed in sorted order.

| end | P[end] | Added | Removed from the top (position < end − 2) | Heap after | P[end] − top | best |
|---|---|---|---|---|---|---|
| 1 | −1 | 0@0 | | 0@0 | −1 | −1 |
| 2 | 2 | −1@1 | | −1@1, 0@0 | 3 | 3 |
| 3 | 0 | 2@2 | | −1@1, 0@0, 2@2 | 1 | 3 |
| 4 | 5 | 0@3 | −1@1 | 0@0, 0@3, 2@2 | 5 | 5 |
| 5 | 8 | 5@4 | | 0@0, 0@3, 2@2, 5@4 | 8 | 8 |
| 6 | 3 | 8@5 | 0@3, 0@0, 2@2 | 5@4, 8@5 | −2 | 8 |
| 7 | 5 | 3@6 | | 3@6, 5@4, 8@5 | 2 | 8 |
| 8 | 7 | 5@7 | | 3@6, 5@4, 5@7, 8@5 | 4 | 8 |

At end = 3, position 0 has expired (0 < 1) but stays in the heap, since it is not on top. At ends 4 and 5 two entries tie at 0, one expired (position 0) and one allowed (position 3). In this run the allowed one was on top. If the expired one had been, the loop would have removed it and found the other, with the same result.

#### Java code

```java title="Approach 3: min-heap with lazy deletion"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.PriorityQueue;
import java.util.StringTokenizer;

public class Main {
    static StringTokenizer st;
    static BufferedReader in;

    static int nextInt() throws IOException {
        while (st == null || !st.hasMoreTokens()) st = new StringTokenizer(in.readLine());
        return Integer.parseInt(st.nextToken());
    }

    public static void main(String[] args) throws IOException {
        in = new BufferedReader(new InputStreamReader(System.in));
        int n = nextInt(), a = nextInt(), b = nextInt();
        long[] prefix = new long[n + 1];         // prefix[i] = sum of the first i values
        for (int i = 1; i <= n; i++) prefix[i] = prefix[i - 1] + nextInt();

        long best = Long.MIN_VALUE;              // the answer can be negative
        // Each entry is {prefix value, position}; the smallest prefix value is on top.
        PriorityQueue<long[]> heap = new PriorityQueue<>((p, q) -> Long.compare(p[0], q[0]));
        for (int end = a; end <= n; end++) {
            heap.add(new long[] {prefix[end - a], end - a});     // this start has become long enough
            while (heap.peek()[1] < end - b) heap.poll();        // this start is now too far back
            best = Math.max(best, prefix[end] - heap.peek()[0]);
        }
        System.out.println(best);
    }
}
```

The comparison uses `Long.compare`. Writing `(int) (p[0] - q[0])` would cut a difference of up to 2 · 10^14 down to 32 bits and could get the order wrong.

#### Time complexity

**O(n log n)** in the worst case. Each start is added once and removed at most once, and the heap can hold up to n entries because expired ones may stay, so each operation costs O(log n). At n = 2 · 10^5 that is at most about 2 · 2 · 10^5 · 18 ≈ 7 · 10^6 steps. Measured 0.08–0.09 s for the whole program at n = 2 · 10^5 on four inputs: random with two (a, b) ranges, all −10^9, and all 10^9 (median of 5 runs each, OpenJDK 17 on a laptop, JVM start-up included).

#### Space complexity

**O(n)**: the prefix sums, and up to n heap entries, each a small `long[2]` object.

#### The bridge to the next approach

> "This is fast enough to submit. Can I do better than a log? The heap keeps all starts in it, even hopeless ones. Take two starts, s1 before s2, where P[s2] ≤ P[s1]. The later one is at least as good, and it stays allowed for longer. So once s2 has arrived, s1 can never be the only best choice again. I can delete it on the spot. What remains after deleting every such start? Positions going up, and prefix values strictly going up as well. The smallest is at the front, the expired ones are at the front, and new ones come in at the back. I need a list that I can change at both ends: a deque."

### Approach 4: Prefix sums with a monotonic deque (recommended)

#### What I say out loud

> "I keep the useful starts in a deque, in order of position, with their prefix values increasing from front to back. When a new start arrives, I pop from the back every start whose prefix is at least as large: the new one beats it and lives longer. Then I push the new one. If the front is more than b behind the end, I drop it. The front is now the best start. Every start goes in once and out at most once, so it's O(n)."

#### Intuition

Think of the candidates as people waiting for a job, where a smaller prefix value means more skilled, and a later position means the person retires later. When someone arrives who is at least as skilled and retires later, everyone before them who is no better can go home. Those left in the queue get less skilled from front to back, and the best is always at the front.

A queue open at both ends is called a [[a5-deque|deque]]. One whose values are kept in order like this is a **monotonic** deque, or [[a5-monotonic-queue|monotonic queue]].

```text
Example 1, lengths 1 to 2, moving from end = 4 to end = 6

end = 4   allowed starts 2, 3    new start 3 (P = 0) removes start 2 (P = 2)
          deque: [3:0]                     best sum = 5 - 0 = 5
end = 5   allowed starts 3, 4    new start 4 (P = 5) joins at the back
          deque: [3:0  4:5]                best sum = 8 - 0 = 8
end = 6   allowed starts 4, 5    start 5 (P = 8) joins, start 3 is too old
          deque: [4:5  5:8]                best sum = 3 - 5 = -2
```

At end = 6 the reason for keeping start 4 is visible. It was not the best at end = 5, but it became the best when start 3 expired.

#### Algorithm

1. Compute the prefix sums.
2. For each end from a to n:
   - start = end − a is newly allowed. While the back of the deque has a prefix value ≥ prefix[start], pop it. Push start at the back.
   - If the front is less than end − b, remove it.
   - `best = max(best, prefix[end] − prefix[front])`.
3. Print `best`.

#### Why it is correct

Call a start **beaten** if a later allowed start has a prefix value that is no larger.

**Invariant:** after the pushes and the front check, the deque holds exactly the allowed starts that are not beaten, in increasing order of position, and their prefix values strictly increase from front to back.

- **Popping at the back loses nothing.** A popped start s1 has prefix[s1] ≥ prefix[start] and s1 < start. From now on, whenever s1 is allowed, `start` is allowed too: `start` is already long enough, and it expires later. So `start` gives a sum at least as large every time.
- **Popping only at the back is enough.** The values increase from front to back, so those ≥ prefix[start] form a group at the back. The loop stops at the first smaller one, and everything in front of it is smaller still.
- **One `if` is enough for the front.** The limit end − b moves by one per step, so at most one position expires per step, and the oldest position is at the front.
- **The front is the minimum.** The allowed start with the smallest prefix (the last one, if several tie) is not beaten, so it is in the deque. The values increase, so it is the front.
- **The deque is never empty when read.** `start` was pushed at this step, and it is allowed because a ≤ b.

The largest sum for each end is therefore examined, and every examined sum belongs to an allowed piece.

**The 25-second version to say to the interviewer:**

> "A piece's sum is a difference of two prefix sums, so for each end I need the smallest prefix among the starts between end minus b and end minus a. That's a sliding window minimum. A start is useless once a later one has a prefix that's no larger, because the later one also stays allowed longer. I drop useless starts right away, so the survivors are in increasing order and the front is the minimum. Each start enters once and leaves at most once: O(n)."

#### Dry run

Example 1. Deque entries are `position:P`, front first. States printed by the code.

| end | P[end] | New start | Popped at the back | Expired at the front | Deque after | P[end] − front | best |
|---|---|---|---|---|---|---|---|
| 1 | −1 | 0 (P = 0) | | | 0:0 | −1 | −1 |
| 2 | 2 | 1 (P = −1) | 0, since 0 ≥ −1 | | 1:−1 | 3 | 3 |
| 3 | 0 | 2 (P = 2) | | | 1:−1, 2:2 | 1 | 3 |
| 4 | 5 | 3 (P = 0) | 2, since 2 ≥ 0 | 1, since 1 < 2 | 3:0 | 5 | 5 |
| 5 | 8 | 4 (P = 5) | | | 3:0, 4:5 | 8 | 8 |
| 6 | 3 | 5 (P = 8) | | 3, since 3 < 4 | 4:5, 5:8 | −2 | 8 |
| 7 | 5 | 6 (P = 3) | 5 and 4, since 8 ≥ 3 and 5 ≥ 3 | | 6:3 | 2 | 8 |
| 8 | 7 | 7 (P = 5) | | | 6:3, 7:5 | 4 | 8 |

Prints `8`. Eight pushes, four pops at the back, two expiries.

#### Java code

```java title="Approach 4: prefix sums with a monotonic deque (recommended)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.StringTokenizer;

public class Main {
    static StringTokenizer st;
    static BufferedReader in;

    static int nextInt() throws IOException {
        while (st == null || !st.hasMoreTokens()) st = new StringTokenizer(in.readLine());
        return Integer.parseInt(st.nextToken());
    }

    public static void main(String[] args) throws IOException {
        in = new BufferedReader(new InputStreamReader(System.in));
        int n = nextInt(), a = nextInt(), b = nextInt();
        long[] prefix = new long[n + 1];         // prefix[i] = sum of the first i values
        for (int i = 1; i <= n; i++) prefix[i] = prefix[i - 1] + nextInt();

        long best = Long.MIN_VALUE;              // the answer can be negative
        int[] deque = new int[n + 1];            // positions; their prefix values increase from head to tail
        int head = 0, tail = 0;                  // the deque is deque[head..tail-1]
        for (int end = a; end <= n; end++) {
            int start = end - a;                 // this start has become long enough
            while (head < tail && prefix[deque[tail - 1]] >= prefix[start]) tail--;
            deque[tail++] = start;
            if (deque[head] < end - b) head++;   // this start is now too far back
            best = Math.max(best, prefix[end] - prefix[deque[head]]);
        }
        System.out.println(best);
    }
}
```

The deque is a plain `int[]` with two indices. Each of the at most n starts is pushed once, so `tail` never passes the end of the array and no wrap-around is needed. An `ArrayDeque<Integer>` works too, with boxed values.

#### Time complexity

**O(n) in the worst case.** The prefix sums take n steps. In the main loop, each start is pushed once and leaves at most once, at the back or at the front. So the `while` loop runs at most n times **in total**, not per step. One single step can pop many starts, which is why we say each step is O(1) *amortized*: averaged over the whole run. That is well under 10^6 simple operations at n = 2 · 10^5.

Measured 0.08 s for the whole program on the same four inputs as Approach 3. At this size the two are nearly equal, because starting the JVM and reading the input take most of the time.

#### Space complexity

**O(n)**: n + 1 `long`s and n + 1 `int`s, about 2.4 MB. With a stream you would need only the last b + 1 prefix values, which is O(b).

## 5. Comparison table

n is the number of values, L = b − a + 1 the number of allowed lengths. Nothing here uses hashing or randomness, so expected and worst case are the same.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Add up every piece | O(n · L · b) | O(n · L · b), about 10^15 steps for a = 1, b = n | O(1) beyond the values |
| 2. Prefix sums, scan the starts | O(n · L) | O(n · L), about 2 · 10^10 steps; 3.7 s measured | O(n) |
| 3. Min-heap, lazy deletion | O(n log n) | O(n log n); 0.08–0.09 s measured | O(n) |
| 4. Monotonic deque | O(n) | O(n); 0.08 s measured | O(n) |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Every piece | Follows the definition | Hopeless beyond a few thousand values | Reference for testing |
| 2. Prefix sums and scan | Short; turns the problem into a window minimum | Too slow when b − a is large | When b − a is small |
| 3. Heap | Uses a standard structure; easy to argue | Extra log factor; keeps expired starts; an object per entry | If the deque does not come to mind |
| 4. Deque | Linear, plain arrays, few lines | The "beaten" argument must be explained | The answer to give |

## 6. Which solution to give, and when to stop optimizing

**The solution I recommend:** Approach 4. The path to it is as important as the code: prefix sums turn the problem into "smallest value in a sliding window", and that is a known task for a monotonic deque.

**Is it optimal?** In time, yes. In the worst case a correct algorithm must read essentially every value: with a = 1, any value it skipped could be 10^9 and change the answer. So there is an Ω(n) worst-case lower bound, and Approach 4 meets it.

**When another is good enough in practice:** at n = 2 · 10^5 the heap measured almost the same time. If you are unsure of the deque under pressure, write the heap, say it is O(n log n), and offer the deque as the improvement. A `TreeMap` from prefix value to count also works, and deletes expired starts exactly: O(n log L) time.

**Where to stop:** at Approach 4. A [[a12-sparse-tables|sparse table]] would also give each minimum in O(1), but it needs O(n log n) memory and preparation time to answer questions about arbitrary ranges, which this problem never asks.

## 7. Interview script: code it and test it

### What I say while coding

> "`prefix` has n + 1 entries, and prefix[0] = 0 stands for a piece that starts at the first value. Everything is `long`."

> "`best` starts at `Long.MIN_VALUE`, because the answer can be negative."

> "The loop starts at end = a. Before that, no piece is long enough."

> "The start that becomes allowed is end − a, not end − 1. That delay is how the minimum length is enforced."

> "Pop at the back while the prefix there is at least as large, push, then check the front once against end − b."

### Testing out loud

**Example 1 (normal case):** traced in section 4. Prints `8`.

**Example 2, all negative:** a = 2, b = 3, P = 0, −5, −7, −10, −14.

| end | New start | Popped | Deque after | P[end] − front | best |
|---|---|---|---|---|---|
| 2 | 0 (P = 0) | | 0:0 | −7 | −7 |
| 3 | 1 (P = −5) | 0 | 1:−5 | −5 | −5 |
| 4 | 2 (P = −7) | 1 | 2:−7 | −7 | −5 |

Prints `-5`.

**n = 1:** `1 1 1` / `-21919`. One end, one start: −21919 − 0. Prints `-21919`.

**a = b = 1:** `5 1 1` / `-1 3 -2 5 3`. Each end has one allowed start, so the candidates are the values themselves: −1, 3, −2, 5, 3. Prints `5`.

**a = b = n:** `4 4 4` / `1 2 3 4`. Only end = 4, with start 0. Prints `10`.

**a = 1, b = n:** `5 1 5` / `1 2 3 4 5`. The prefix values increase, so nothing is popped, and nothing expires. The front stays at start 0, giving 1, 3, 6, 10, 15. Prints `15`.

**Large values:** `3 3 3` / three times `1000000000`. Prints `3000000000`, which needs a `long`.

**Official tests:** all four programs pass the 12 official CSES tests stored with this site, on a real JVM. Those tests are small (n ≤ 10). The large cases are covered by this page's own tests, up to n = 2 · 10^5, against an independent method.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 3 min | Both limits included, negative answers, `long` |
| Brute force and prefix sums | 6 min | "Best piece" becomes "smallest prefix among the allowed starts" |
| Window minimum | 8 min | Heap first, then the "beaten start" argument for the deque |
| Code | 10 min | About 20 lines plus input |
| Test | 8 min | Example 1, all negative, a = b = n |
| Follow-ups | 10 min | No upper limit, no lower limit, report the piece |

Most of the thinking time belongs to the second and third rows. When stuck, fix the end of the piece and write down the allowed starts for two neighbouring ends. Seeing how little the list changes suggests what to keep.

## 9. Interviewer challenges

### About the idea

#### Kadane's algorithm solves maximum subarray in O(n). Why not use it with a length check?

**What they are testing:** whether you know why a famous algorithm works, not only that it does.

**How to reason:** [[a2-kadane|Kadane's algorithm]] keeps one number: the best sum ending here. Ask whether one number is enough when lengths are limited.

**What I say:** "Kadane remembers only the best start for the current end. With an upper limit, that start can expire, and then I need the second best, which Kadane has thrown away. On Example 1 plain Kadane gives 9, from a piece of length 4. If I patch it by dropping the leftmost element when the piece gets longer than b, `3 1 2` / `2 -1 3` gives 2 instead of 3: it keeps the −1 it should have dropped too. I ran both."

**Nuance:** with only a minimum length and no maximum, one number is enough again, because starts never expire. See the follow-ups.

#### Why can you throw away a start that is still allowed?

**What they are testing:** the central argument of the deque.

**How to reason:** compare two starts on both things that matter: value and lifetime.

**What I say:** "I only drop s1 when a later start s2 has a prefix that's no larger. For any end where s1 is allowed, s2 is allowed as well, and gives a sum that's at least as big. So the answer never depends on s1 alone."

**Nuance:** the opposite is not true. A later start with a *larger* prefix must be kept, because it may become the best after the earlier one expires. In Example 1 that is start 4, which takes over at end = 6.

### About the recommended approach

#### There is a `while` loop inside the `for` loop. Isn't that O(n²)?

**What they are testing:** amortized analysis.

**How to reason:** count the pops over the whole run instead of in one step.

**What I say:** "Each turn of the `while` removes one start, and each start is pushed once. So there are at most n pops in the entire run. One step can be expensive, but only because earlier steps were cheap."

**Nuance:** if each single step had to be fast, for example in a real-time system, the heap's O(log n) amortized cost would not give a strict per-step guarantee either, because its cleaning loop can also remove many entries at once.

#### Should the comparison at the back be `>=` or `>`?

**What they are testing:** care with ties.

**How to reason:** with equal prefix values, does keeping both change the minimum?

**What I say:** "Both are correct. With `>=`, the older of two equal starts is dropped, and the newer one gives the same sum and lives longer. With `>`, both stay, and the front is still the minimum. I use `>=` because the deque stays shorter."

**Nuance:** if the problem asked for the shortest best piece, or the longest, the choice would matter.

## 10. Follow-up questions the interviewer might ask

**"Only a minimum length a, no maximum."**
Starts never expire, so keep one variable: the smallest prefix among positions 0 to end − a. O(n) time, and no deque.

**"Only a maximum length b."**
That is a = 1. The same code works unchanged.

**"Print the piece as well as its sum."**
When `best` improves, store `deque[head]` and `end`. The piece is the values from position start + 1 to end (1-based). Still O(n).

**"The values arrive as a stream, and I want the best sum so far after each value."**
The algorithm already moves from left to right. Keep the last b + 1 prefix values in a ring buffer: O(1) amortized time per value, O(b) memory.

**"Find the shortest piece with sum at least K instead."**
Prefix sums with a monotonic deque again, but the front is popped as soon as it gives a sum ≥ K, since later ends can only make that piece longer. O(n), and it works with negative values.

**"Largest average instead of largest sum, with length at least a."**
Binary search on the average m: subtract m from every value, and ask whether some piece of length ≥ a has a sum ≥ 0. O(n) per check, and the number of checks depends on the precision you need. See [[a3-binary-search-on-answer|binary search on the answer]].

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Using Kadane's algorithm and ignoring the limits.** It prints `9` for Example 1 instead of `8` (verified).
- **Patching Kadane by dropping one element when the piece is too long.** It prints `2` instead of `3` for `3 1 2` / `2 -1 3` (verified).
- **Keeping only the current minimum.** When it expires, you need the next one, and you no longer have it.
- **Throwing away later starts with a larger prefix.** They are the ones that take over when the front expires.

### Implementation mistakes

> [!MISTAKE] Adding the wrong start
> The start that becomes allowed at `end` is end − a. Adding end − 1 ignores the minimum length: Example 2 then prints `-2`, the single best element, instead of `-5` (verified).

- **Starting `best` at 0.** Example 2 prints `0` (verified).
- **`int` prefix sums.** Three values of 10^9 with a = b = 3 print `-1294967296` instead of `3000000000` (verified).
- **Forgetting to remove expired starts.** Example 1 prints `9` instead of `8` (verified).
- **Removing the front when it is `<= end - b`.** Length b is then never used: `4 1 2` / `1 2 3 4` prints `4` instead of `7` (verified).
- **Popping at the back in the wrong direction (`<=`).** The deque then keeps the largest prefixes: Example 1 prints `3` (verified).
- **Storing prefix values without positions.** You can then no longer tell when the front expires.

## 12. Pattern recognition

**The pattern:** prefix sums turn "best subarray" into "best partner for each end". A limit on the length turns the possible partners into a sliding window. A monotonic deque gives the minimum (or maximum) of a sliding window in O(1) amortized time.

**Signals in the problem statement:**

- "Contiguous subarray" and "sum", with negative values allowed.
- A length "between a and b", or "at most k apart".
- For each position you need the smallest or largest of a recent group of values.

**Related problems in this list:**

- [[cses-sliding-window-minimum|Sliding Window Minimum]]: the deque on its own, without prefix sums.
- [[nc-sliding-window-maximum|Sliding Window Maximum]]: the same structure with the order reversed.
- [[cses-nearest-smaller-values|Nearest Smaller Values]]: the same "beaten by a later value" argument with a stack, where nothing expires.
- [[cses-subarray-sums-ii|Subarray Sums II]]: prefix sums where the partner is looked up in a hash map.

**Takeaway:** fix the end, write the sum as P[end] − P[start], and ask which starts are allowed. If they form a sliding window, keep only the starts that no later start beats.

## 13. 60-second revision card

**Key insight:** sum = P[end] − P[start]. For each end, take the smallest P over starts from end − b to end − a: a sliding window minimum.

**Invariant:** the deque holds the allowed starts that no later start beats. Positions and prefix values both increase from front to back, so the front is the best start.

**Complexity:** O(n) time, O(n) memory. With a heap: O(n log n).

**Code skeleton:**

```java title="Maximum Subarray Sum II, monotonic deque"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    static StreamTokenizer in = null;

    static int nextInt() throws IOException {
        in.nextToken();
        return (int) in.nval;                    // exact: every token fits in an int
    }

    public static void main(String[] args) throws IOException {
        in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = nextInt(), a = nextInt(), b = nextInt();
        long[] prefix = new long[n + 1];
        for (int i = 1; i <= n; i++) prefix[i] = prefix[i - 1] + nextInt();
        long best = Long.MIN_VALUE;
        int[] deque = new int[n + 1];
        int head = 0, tail = 0;
        for (int end = a; end <= n; end++) {
            while (head < tail && prefix[deque[tail - 1]] >= prefix[end - a]) tail--;
            deque[tail++] = end - a;
            if (deque[head] < end - b) head++;
            best = Math.max(best, prefix[end] - prefix[deque[head]]);
        }
        System.out.println(best);
    }
}
```

**Main traps:**

- The new start is end − a, and it expires when it is < end − b.
- `best` starts at `Long.MIN_VALUE`; prefix sums are `long`.
- Kadane's algorithm does not handle the maximum length.

**What to say in one breath:** "A piece's sum is P[end] minus P[start], and the length limits allow the starts from end minus b to end minus a. So for each end I need the smallest prefix in a window that slides by one. A start is useless once a later start has a prefix that's no larger, so I pop those from the back of a deque, drop the front when it's too old, and read the front. Every start enters once and leaves at most once: O(n)."
