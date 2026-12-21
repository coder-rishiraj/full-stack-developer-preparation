---
problemId: cses-sliding-window-or
title: Sliding Window Or
source: cses
sourceUrl: https://cses.fi/problemset/task/3405
difficulty: medium
patterns: [sliding-window, bit-manipulation, prefix-sum, stack]
relatedLessons: [a2-sliding-window, a13-and-or-xor, a13-bitmasking, a2-prefix-suffix, a5-stack, a5-queue, a5-monotonic-queue, a12-sparse-tables, a14-deriving-optimization]
companies: []
timeToSolve: 30
---

## 1. Problem restatement

You are given an array of n integers and a window size k. Slide a frame of exactly k consecutive elements from the left end to the right end, one position at a time: n − k + 1 positions. For each position, take the bitwise OR of the k elements inside the frame. Print the xor of all those window results.

The array is not in the input. The input gives x, a, b, c: the first element is x, and each next element is (a · previous + b) mod c.

**Example 1** (the CSES example)

- Input: `8 5` / `3 7 1 11`.
- The array: `[3, 0, 1, 8, 2, 4, 7, 6]`.
- The windows `[3,0,1,8,2]`, `[0,1,8,2,4]`, `[1,8,2,4,7]`, `[8,2,4,7,6]` have ORs 11, 15, 15 and 15. For the first: 3 = `0011`, 1 = `0001`, 8 = `1000`, 2 = `0010`, and their OR is `1011` = 11.
- Output: `4`, since 11 ^ 15 ^ 15 ^ 15 = 4.

**Example 2** (an extra example)

- Input: `5 2` / `1 1 1 1000`.
- The array: `[1, 2, 3, 4, 5]`.
- The windows of 2 have ORs 1|2 = 3, 2|3 = 3, 3|4 = 7, 4|5 = 5.
- Output: `2`, since 3 ^ 3 ^ 7 ^ 5 = 2.

**What the problem statement guarantees**

- 1 ≤ k ≤ n ≤ 10^7.
- 0 ≤ x, a, b ≤ 10^9 and 1 ≤ c ≤ 10^9.
- x_1 = x, and x_i = (a·x_{i−1} + b) mod c for i = 2, 3, …, n.
- Input: n and k on the first line, x, a, b, c on the second. Output: one integer.
- Time limit: 1 second.

## 2. Practice first: try it before reading on

If you have not solved this yourself yet, stop here. If you know how to slide a window for a sum, try that idea first and find exactly where it breaks; the whole problem is about what to do then. Everything below this section stays hidden until you ask for it.

**How to practise**

1. Set a timer for 30 minutes.
2. Write the direct program and estimate its work at n = 10^7, k = 5 · 10^6.
3. Try to keep "the OR of the current window" in one variable and update it as the frame moves. Find a small array where the update for the leaving element cannot be done.
4. Find a way around it whose work per element does not depend on k. Then find one that does not depend on the number of bits either.
5. Trace your final idea on Example 1.

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> If the window's OR has bit 3 set and the element leaving also has bit 3 set, you cannot tell whether bit 3 stays. What extra information would let you tell? There are two quite different answers: one looks at bits, the other at how the windows overlap.

> [!HINT] Hint 2: the kind of tool you need
> Bit view: count, for each bit position, how many elements of the window have it. Structure view: an OR of a range that never has to remove anything is easy. Cut the array into blocks of length k; every window is the end of one block followed by the start of the next. Precompute ORs from each position to the end of its block, and from the start of its block to each position.

> [!HINT] Hint 3: almost the whole plan
> Keep a buffer of k slots; element i goes into slot i mod k. Every time i reaches a multiple of k, the buffer holds the previous k elements in order; replace it in place by its suffix ORs (slot j becomes the OR of slots j..k−1). Keep `backOr`, the OR of the elements written since then. The window ending at i is `buf[slot + 1] | backOr` (or only `backOr` when slot = k − 1). Each element is in one rebuild, so the total work is O(n).

**Check yourself before revealing the walkthrough**

- [ ] My program prints `4` for Example 1 and `2` for Example 2
- [ ] I can give an array where "remove the leaving element from the running OR" fails, and say why
- [ ] I can say how much work my solution does per element, including any loop over bits
- [ ] I can explain why an inner loop over k elements still gives O(n) in total, if my solution has one

## 3. Interview script: understand the problem (≈3 min)

**Me:** Generate n values, take the OR of every window of k consecutive values, and print the xor of those n − k + 1 ORs. One number.

**Interviewer:** Yes.

**Me:** The first value is x itself, not x mod c?

**Interviewer:** Correct.

**Me:** Example 1: the array is 3, 0, 1, 8, 2, 4, 7, 6. The first window is 3 | 0 | 1 | 8 | 2 = 11. The next three all contain 4 and 7 or 8, giving 15. 11 ^ 15 ^ 15 ^ 15 = 11 ^ 15 = 4. Matches.

**Interviewer:** Limits are the same as the sum and xor versions: n up to 10^7, one second.

**Me:** Then I want O(n) with a small constant. Values are at most 10^9 < 2^30, so they have 30 bits and everything fits in an `int`; the generator needs `long` since a · x can be 10^18. Now, for a sum I'd keep a running total and subtract the element that leaves. For OR, there's no subtraction. If the window is 1, 1 and the first 1 leaves, the OR stays 1; if the window is 1, 2, removing the 1 drops bit 0. The OR value alone doesn't tell me which case I'm in.

**Interviewer:** So what do you do?

**Me:** Two directions. I can keep more information per bit, such as how many elements in the window have each bit, which makes removal possible again. Or I can avoid removal altogether by precomputing ORs over pieces that never shrink. Let me start with the brute force and climb.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| 1 ≤ k ≤ n ≤ 10^7 | O(n) fits; O(n·k) does not when k is near n/2. An `int` array of n values is 40 MB. |
| 0 ≤ x, a, b ≤ 10^9, 1 ≤ c ≤ 10^9 | Values are at most 10^9 < 2^30: 30 bit positions, `int` for values, ORs and the answer. The generator needs `long`. |
| x_1 = x, x_i = (a·x_{i−1} + b) mod c | Values come in order and can be regenerated from the start; the first is not reduced. |
| Output: the xor of all window ORs | One number. |
| Time limit 1 s | The generator alone is n multiplications and remainders; the per-element overhead must stay small, a factor of 30 matters. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| One output number, the xor of the ORs | Nothing to store per window. |
| x_1 = x, not reduced | The first value may be above c. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| The input is exactly two lines | I read two lines and split them into six tokens. |
| Up to about 40 MB of `int` arrays is acceptable | The statement I have gives only the time limit. The recommended approach uses k `int`s at most. |

### Edge cases I will keep in mind

- k = 1: each value is its own window; the answer is the xor of all values.
- k = n: one window, the OR of everything.
- k = 2: windows overlap in one element; good for checking removal.
- All values 0 (x = 0, b = 0): every OR is 0.
- c = 1: every value after the first is 0, so a large first value stays in the OR for exactly the first window(s) that contain it.
- The answer can be 0 even when every OR is large (an even number of equal ORs cancel).

## 4. Think out loud: from first idea to best solution

> "Brute force: OR every window from scratch, O(n·k). The sum trick, one in and one out, fails because OR can't be undone. Fix one: count, per bit, how many window elements have it, so removal is a decrement; that's 30 operations per element. Fix two: never remove at all. Cut the array into blocks of k; any window is a suffix of one block plus a prefix of the next, and both are precomputable. Fix three: do that block precomputation on the fly, one block at a time, in a buffer of k slots: it's the two-stack queue, and it needs neither the whole array nor a loop over bits."

### Alternative: recompute every window

This rung is O(n·k), hours at the largest sizes, so it is not a numbered approach.

#### What I say out loud

> "Generate the array, OR each window's k elements, xor the result into the answer. Correct by definition, and my test reference."

#### Intuition

Each window result is a plain OR of k numbers; the only problem is the number of windows times their length.

#### Algorithm

1. Generate v[0..n−1].
2. For s from 0 to n − k: `answer ^= v[s] | … | v[s+k−1]`.
3. Print `answer`.

#### Why it is correct

- **Only valid answers:** each inner loop ORs exactly the k elements of the window starting at s.
- **Cannot miss one:** every start from 0 to n − k is used once; xor does not depend on order.

#### Dry run

Example 1: v = `[3, 0, 1, 8, 2, 4, 7, 6]`, k = 5.

| s | Window | Window OR | answer after |
|---|---|---|---|
| 0 | 3, 0, 1, 8, 2 | 11 | 11 |
| 1 | 0, 1, 8, 2, 4 | 15 | 11 ^ 15 = 4 |
| 2 | 1, 8, 2, 4, 7 | 15 | 4 ^ 15 = 11 |
| 3 | 8, 2, 4, 7, 6 | 15 | 11 ^ 15 = 4 |

Prints `4`.

#### Java code

```java title="Alternative: recompute every window (O(n·k), too slow when k is near n/2)"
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
            v[i] = (int) x;                      // every value is at most 10^9 < 2^30
            x = (a * x + b) % c;                 // a * x can reach 10^18: needs long
        }
        int answer = 0;
        for (int s = 0; s + k <= n; s++) {
            answer ^= orOf(v, s, k);
        }
        System.out.println(answer);
    }

    /** The OR of v[s..s+k-1], computed from scratch. */
    static int orOf(int[] v, int s, int k) {
        int result = 0;
        for (int j = s; j < s + k; j++) {
            result |= v[j];
        }
        return result;
    }
}
```

#### Time complexity

**O(n + (n − k + 1)·k)**: the generator, then n − k + 1 windows of k ORs. About 2.5 · 10^13 operations at n = 10^7, k = n/2, but only about n at k = 1 or k = n. Measured 0.9 s for the whole program at n = 10^5, k = 5 · 10^4 (2.5 · 10^9 ORs; median of 5 runs, OpenJDK 17 on a laptop). On the official tests it gives the right output on all ten, and it is fast on the six with k ≤ 4 or k = n, but each of the three with n = 10^7 and k = 1000 (10^10 ORs) took about 3 s, over the limit. At k = n/2 it would take hours by extrapolation.

#### Space complexity

**O(n)**: the `int` array, 40 MB at n = 10^7.

#### The bridge to the next approach

> "Every window is rebuilt from nothing. For a sum I'd keep a running total and subtract the leaving element. Here's where that breaks: the running OR loses information. In the window [1, 1] the OR is 1, and in [1, 2] it's 3; when the 1 on the left leaves, the first should stay 1 and the second should drop to 2. Bit 0 is set in both, and I can't tell whether another element still holds it. What would tell me? The number of window elements that have bit 0. If I keep that count for every bit, removal becomes a decrement, and a bit is in the OR exactly when its count is positive."

### Approach 1: Per-bit counts

#### What I say out loud

> "Values have 30 bits. I keep count[b], the number of elements in the window with bit b set. Entering element: increment the counts of its bits. Leaving element: decrement. The window's OR has bit b exactly when count[b] > 0. It's the sum trick, done separately for each bit."

#### Intuition

OR loses information because it only remembers whether a bit appeared, not how often. A count per bit position remembers how often, and counts can be decremented. So the window is described by 30 counters, each a small running sum of 0s and 1s; the OR is read off by checking which counters are non-zero. (Bit operations: [[a13-and-or-xor|AND, OR, XOR]].)

```text
window [0, 1, 8, 2, 4]           bit:   3  2  1  0
counts after 3 left, 4 entered:         1  1  1  1    -> OR = 1111 = 15
```

#### Algorithm

1. `v = new int[n]`, `count = new int[30]`, `answer = 0`.
2. For i from 0 to n − 1:
   - `v[i] = x`, advance the generator. `out = v[i − k]` if i ≥ k, else 0 (0 has no bits, so nothing is removed).
   - For each bit b in 0..29: `count[b] += bit b of v[i] − bit b of out`.
   - If i ≥ k − 1: `or` = the bits b with count[b] > 0; `answer ^= or`.
3. Print `answer`.

#### Why it is correct

**Invariant:** after step i, count[b] is the number of elements among v[max(0, i−k+1)..i] that have bit b set.

- Entering adds 1 for each of v[i]'s bits; leaving (once i ≥ k) subtracts 1 for each of v[i−k]'s bits. This is the running-sum argument, applied to each bit's 0/1 indicator.
- **The OR from the counts:** a bit is set in the OR of a set of numbers exactly when at least one of them has it, that is when its count is at least 1.
- **Coverage:** for i from k − 1 to n − 1, the counts describe the window ending at i, so every window is recorded once.

#### Dry run

Example 1, k = 5. Counts shown for bits 3, 2, 1, 0 (bits 4..29 stay 0). States printed by the code.

| i | enters | leaves | count[3] count[2] count[1] count[0] | OR | answer |
|---|---|---|---|---|---|
| 0 | 3 (`0011`) | none | 0 0 1 1 | not full | 0 |
| 1 | 0 | none | 0 0 1 1 | not full | 0 |
| 2 | 1 (`0001`) | none | 0 0 1 2 | not full | 0 |
| 3 | 8 (`1000`) | none | 1 0 1 2 | not full | 0 |
| 4 | 2 (`0010`) | none | 1 0 2 2 | `1011` = 11 | 11 |
| 5 | 4 (`0100`) | 3 (`0011`) | 1 1 1 1 | 15 | 4 |
| 6 | 7 (`0111`) | 0 | 1 2 2 2 | 15 | 11 |
| 7 | 6 (`0110`) | 1 (`0001`) | 1 3 3 1 | 15 | 4 |

At i = 5 the 3 leaves: bits 0 and 1 drop from 2 to 1, still positive, so the OR keeps them (the 1 and the 2 still hold them). Prints `4`.

#### Java code

```java title="Approach 1: per-bit counts"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.StringTokenizer;

public class Main {
    static final int BITS = 30;                  // every value is at most 10^9 < 2^30

    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        StringTokenizer st = new StringTokenizer(in.readLine() + " " + in.readLine());
        int n = Integer.parseInt(st.nextToken()), k = Integer.parseInt(st.nextToken());
        long x = Long.parseLong(st.nextToken()), a = Long.parseLong(st.nextToken());
        long b = Long.parseLong(st.nextToken()), c = Long.parseLong(st.nextToken());

        int[] v = new int[n];
        int[] count = new int[BITS];             // count[bit] = window elements with that bit set
        int answer = 0;
        for (int i = 0; i < n; i++) {
            v[i] = (int) x;
            x = (a * x + b) % c;
            int out = i >= k ? v[i - k] : 0;     // 0 has no bits: nothing leaves yet
            for (int bit = 0; bit < BITS; bit++) {
                count[bit] += ((v[i] >>> bit) & 1) - ((out >>> bit) & 1);
            }
            if (i >= k - 1) {
                int or = 0;
                for (int bit = 0; bit < BITS; bit++) {
                    or |= (count[bit] > 0 ? 1 : 0) << bit;   // see the timing note below
                }
                answer ^= or;
            }
        }
        System.out.println(answer);
    }
}
```

#### Time complexity

**O(n·B)** with B = 30 bit positions: each of the n iterations runs two loops of 30 steps, about 6 · 10^8 simple operations at n = 10^7. That is near the rough budget of 10^8 per second, but the loops are short and branch-light. Measured 0.21–0.57 s for the whole program on the nine n = 10^7 official tests (k = 1, 2, 3, 4, 1000 and n; median of 5 runs each, OpenJDK 17 on a laptop, including JVM start-up). It passes, but it is two to six times slower than the approaches below.

**A timing note.** The first version I wrote built the OR with `if (count[bit] > 0) or |= 1 << bit;`. On the k = 1 official test it took 1.06 s (one run), over the limit; the same logic written as `(count[bit] > 0 ? 1 : 0) << bit` takes about 0.3–0.4 s. My guess is that with random values the `if` is hard for the processor to predict, while the conditional expression compiles without a jump; I did not profile it, so treat that as a guess, and the lesson as "a factor of 30 leaves little margin".

#### Space complexity

**O(n + B)**: the `int` array (40 MB) and 30 counters. The array could be replaced by a second generator running k steps behind, as on [[cses-sliding-window-sum|Sliding Window Sum]], for O(B).

#### The bridge to the next approach

> "The factor of 30 comes from treating each bit separately. It also wouldn't help for an operation that isn't bitwise, like gcd. Can I avoid removal entirely? An OR over a range that only grows is easy. Which ranges only grow? Cut the array into blocks of exactly k elements. A window of length k is either a whole block or the end of one block plus the beginning of the next; it never spans three blocks. 'From position i to the end of its block' and 'from the start of its block to position j' can both be precomputed with one pass each, and neither needs removal."

### Approach 2: Block prefix and suffix ORs

#### What I say out loud

> "Blocks of k: indices 0..k−1, k..2k−1, and so on. suf[i] is the OR from i to the end of i's block; pre[j] is the OR from the start of j's block to j. The window starting at s ends at j = s + k − 1, which is in the next block (or the same one if s starts a block), so the window OR is suf[s] | pre[j]. Both are one pass. I store suf in the value array itself, and since the generator can be replayed from x, I compute pre in a second pass while regenerating the values."

#### Intuition

The window [s, s + k − 1] has length k, the same as a block. If s is the start of a block, the window is that block. Otherwise it starts inside block B and ends inside block B + 1, splitting into "the tail of B from s" and "the head of B + 1 up to j". Tails and heads of blocks are prefix and suffix ORs inside a block ([[a2-prefix-suffix|prefix and suffix]] precomputation), and computing them never removes anything.

```text
k = 5        block 0          block 1
v       [3  0  1  8  2] [4  7  6]
suf     11 11 11 10  2   7  7  6      suf[i] = OR from i to the end of its block
pre      3  3  3 11 11   4  7  7      pre[j] = OR from the start of its block to j
window s = 2:   [1  8  2 | 4  7]  =  suf[2] | pre[6]  =  11 | 7  =  15
```

#### Algorithm

1. Generate the values into `suf[0..n−1]`.
2. For i from n − 2 down to 0: if i + 1 is not a block start ((i + 1) mod k ≠ 0), `suf[i] |= suf[i + 1]`.
3. Reset the generator to x. `pre = 0`. For j from 0 to n − 1:
   - Regenerate the value `val`. `pre = val` if j mod k = 0 (a block starts), else `pre |= val`.
   - If j ≥ k − 1: `answer ^= suf[j − k + 1] | pre`.
4. Print `answer`.

#### Why it is correct

- **suf:** going right to left, suf[i] ORs in suf[i + 1] only while i + 1 is in the same block, so suf[i] = OR of v[i..end of i's block].
- **pre:** going left to right, `pre` restarts at each block start, so at step j it is OR of v[start of j's block..j].
- **Each window:** let s = j − k + 1. If s is a block start, j is the end of the same block: suf[s] is the whole block and pre is the whole block, so suf[s] | pre is the window. Otherwise write s = B·k + r with 0 < r < k: s is inside block B, and j = s + k − 1 = (B + 1)·k + (r − 1) is inside block B + 1, since 0 ≤ r − 1 < k. Then suf[s] covers s..end of B, pre covers start of B + 1..j, and together they cover exactly s..j. OR-ing a value twice does no harm, so overlaps would not matter either.
- **Replaying the generator:** the second pass starts from x with the same formula, so it produces the same values in the same order.

#### Dry run

Example 1, k = 5. After step 2, suf = `[11, 11, 11, 10, 2, 7, 7, 6]` (blocks [3,0,1,8,2] and [4,7,6]). The second pass, printed by the code:

| j | val | pre | s = j − 4 | suf[s] | window OR | answer |
|---|---|---|---|---|---|---|
| 0 | 3 | 3 (block start) | | | | 0 |
| 1 | 0 | 3 | | | | 0 |
| 2 | 1 | 3 | | | | 0 |
| 3 | 8 | 11 | | | | 0 |
| 4 | 2 | 11 | 0 | 11 | 11 | 11 |
| 5 | 4 | 4 (block start) | 1 | 11 | 15 | 4 |
| 6 | 7 | 7 | 2 | 11 | 15 | 11 |
| 7 | 6 | 7 | 3 | 10 | 15 | 4 |

Prints `4`.

#### Java code

```java title="Approach 2: block prefix and suffix ORs"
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

        long first = x;
        int[] suf = new int[n];                  // first the values, then suf[i] = OR of v[i..end of i's block]
        for (int i = 0; i < n; i++) {
            suf[i] = (int) x;
            x = (a * x + b) % c;
        }
        for (int i = n - 2; i >= 0; i--) {
            if ((i + 1) % k != 0) suf[i] |= suf[i + 1];   // i + 1 is in the same block
        }

        x = first;                               // replay the generator for the prefix pass
        int pre = 0, answer = 0;                 // pre = OR of v[start of j's block..j]
        for (int j = 0; j < n; j++) {
            int val = (int) x;
            x = (a * x + b) % c;
            pre = (j % k == 0) ? val : pre | val;
            if (j >= k - 1) answer ^= suf[j - k + 1] | pre;
        }
        System.out.println(answer);
    }
}
```

#### Time complexity

**O(n)** in the worst case: two generator passes and one backward pass, each n steps of constant work. No loop over bits, and no amortization. Measured 0.13–0.15 s for the whole program on the nine n = 10^7 official tests (same method).

#### Space complexity

**O(n)**: one `int` array, 40 MB. Replaying the generator saves a second array for the values.

#### The bridge to the next approach

> "This needs the whole array, because the suffix pass runs backwards from the end, and it generates every value twice. But look at what the window actually uses at step j: suffixes of the previous block, and the prefix of the current block. The previous block is finished when the current one starts. So I could compute the previous block's suffixes at that moment, in a buffer of k slots, and the current block's prefix as a running OR. That's one pass, k slots, and it is exactly a queue built from two stacks."

### Approach 3: Two stacks in a ring buffer (recommended)

#### What I say out loud

> "A queue can be built from two stacks, and a stack can carry the OR of everything below it, since pushing never needs removal. New elements go on the back stack, where I keep their running OR. When the front stack is empty and I need to pop, I move everything from the back to the front, storing at each position the OR of it and everything that came after it. For a fixed window that move happens every k steps, on exactly the last k elements, so both stacks fit in one array of k slots: element i lives in slot i mod k. When slot 0 comes round again, I turn the buffer into suffix ORs in place, and reset the back OR."

#### Intuition

A stack never has to "un-OR": popping the top reveals the value stored underneath, which was computed before the top was pushed. A queue removes from the other end, which is the problem. The two-stack queue ([[a5-stack|stacks]], [[a5-queue|queues]]) fixes this: elements enter a back stack; when the front is empty, the back is reversed into the front, and from then on removing the oldest element is a pop. Each stack carries its aggregate, so the queue's OR is front-aggregate | back-aggregate.

In a sliding window of fixed size k, after every k steps the front stack has been emptied and the back stack holds exactly the last k elements, so the reversal always moves k elements. With a ring buffer of k slots, those k elements are already sitting in slots 0..k−1 in order; turning them into suffix ORs in place is the reversal. This is Approach 2's block suffix, computed at the moment the block is complete.

```text
k = 5, after the rebuild at i = 5 and writing v[5] = 4 into slot 0:
slot:       0     1    2    3    4
buf:      [ 4 | 11 | 11 | 10 |  2 ]
            ^back  ^---- front: suffix ORs of v[1..4] ----^
window v[1..5] = buf[1] | backOr = 11 | 4 = 15
```

#### Algorithm

1. `buf = new int[k]`, `backOr = 0`, `slot = 0`, `answer = 0`.
2. For i from 0 to n − 1:
   - `val` = the next value.
   - If slot = 0 and i > 0: for j from k − 2 down to 0, `buf[j] |= buf[j + 1]` (suffix ORs of the last k elements); `backOr = 0`.
   - `buf[slot] = val`, `backOr |= val`.
   - If i ≥ k − 1: `front = buf[slot + 1]` if slot + 1 < k, else 0. `answer ^= front | backOr`.
   - `slot = (slot + 1) mod k`.
3. Print `answer`.

#### Why it is correct

**Invariant**, at the moment of recording at step i ≥ k − 1, with s = slot = i mod k:

- slots 0..s hold the raw values v[i − s..i], written since the last rebuild, and `backOr` is their OR;
- slots s + 1..k − 1 hold, for each slot j, the OR of v from slot j's element of the previous block to the end of that block, that is v[i − s − k + j..i − s − 1].

**Why it holds:** at a rebuild (slot 0, i > 0), slots 0..k − 1 hold the raw values of the k elements immediately before i, in order, because each slot was overwritten exactly once since the previous rebuild. The loop from k − 2 down to 0 turns slot j into the OR of slots j..k − 1. After that, writes go into slots 0, 1, 2, …, and each write replaces the suffix value of the element that has left the window.

**The window from the invariant:** the window ending at i is v[i − k + 1..i]. Its part in the current block, v[i − s..i], is `backOr`. Its part in the previous block, v[i − k + 1..i − s − 1], starts at slot s + 1 of that block, so it is buf[s + 1], or empty when s = k − 1. The OR of the two parts is the window's OR.

**Before the first rebuild** (i < k): slot = i, so at i = k − 1 the front is empty and `backOr` is the OR of v[0..k−1], the first window.

**The 20-second version to say to the interviewer:**

> "OR can't be undone, so I never undo it. I keep the window as a queue made of two stacks, both in one buffer of k slots: the new elements with their running OR, and the older elements of the window stored as suffix ORs, which I build in one backward pass every time the buffer has filled with a fresh block of k. The window is the front's suffix OR at the first slot still in the window, ORed with the back's running OR. Each element is in one rebuild, so it's O(n), with k ints of memory."

#### Dry run

Example 1, k = 5 (states printed by the code).

| i | val | slot | Rebuild? | buf after writing | backOr | front = buf[slot+1] | window OR | answer |
|---|---|---|---|---|---|---|---|---|
| 0 | 3 | 0 | no (i = 0) | [3, 0, 0, 0, 0] | 3 | | not full | 0 |
| 1 | 0 | 1 | | [3, 0, 0, 0, 0] | 3 | | not full | 0 |
| 2 | 1 | 2 | | [3, 0, 1, 0, 0] | 3 | | not full | 0 |
| 3 | 8 | 3 | | [3, 0, 1, 8, 0] | 11 | | not full | 0 |
| 4 | 2 | 4 | | [3, 0, 1, 8, 2] | 11 | none (slot = k − 1) | 11 | 11 |
| 5 | 4 | 0 | yes: [3,0,1,8,2] → [11, 11, 11, 10, 2] | [4, 11, 11, 10, 2] | 4 | 11 | 15 | 4 |
| 6 | 7 | 1 | | [4, 7, 11, 10, 2] | 7 | 11 | 15 | 11 |
| 7 | 6 | 2 | | [4, 7, 6, 10, 2] | 7 | 10 | 15 | 4 |

At i = 7 the window is v[3..7] = 8, 2, 4, 7, 6: buf[3] = 10 is 8 | 2 from the previous block, and `backOr` = 4 | 7 | 6 = 7. Prints `4`.

#### Java code

```java title="Approach 3: two stacks in a ring buffer (recommended)"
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
        int backOr = 0;                          // OR of the elements written since the last rebuild
        int slot = 0, answer = 0;
        for (int i = 0; i < n; i++) {
            int val = (int) x;
            x = (a * x + b) % c;
            if (slot == 0 && i > 0) {
                // The buffer holds the last k elements in order: turn it into suffix ORs.
                for (int j = k - 2; j >= 0; j--) buf[j] |= buf[j + 1];
                backOr = 0;
            }
            buf[slot] = val;                     // replaces the element that has left the window
            backOr |= val;
            if (i >= k - 1) {
                int front = slot + 1 < k ? buf[slot + 1] : 0;   // older part of the window
                answer ^= front | backOr;
            }
            if (++slot == k) slot = 0;
        }
        System.out.println(answer);
    }
}
```

#### Time complexity

**O(n) in the worst case, O(1) amortized per element.** The main loop runs n times with constant work, plus the rebuilds: one every k steps, each k − 1 ORs, so at most about n ORs in total. A single step can cost O(k) (the step that rebuilds), so the per-step bound is amortized, but the total O(n) is guaranteed. Measured 0.08–0.10 s for the whole program on the nine n = 10^7 official tests (median of 5 runs each, OpenJDK 17, including JVM start-up), the fastest on this page.

#### Space complexity

**O(k)**: one `int` buffer of k slots, at most 40 MB when k = n = 10^7, and much less for small windows. Nothing else grows with n.

## 5. Comparison table

n is the number of elements, k the window size, B = 30 the number of bit positions.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| Alt. Recompute every window | O(n·k) | O((n − k + 1)·k), about 2.5 · 10^13 at n = 10^7, k = n/2 | O(n) |
| 1. Per-bit counts | O(n·B) | O(n·B), about 6 · 10^8 steps; 0.21–0.57 s measured | O(n + B), or O(B) with a second generator |
| 2. Block prefix/suffix | O(n) | O(n); 0.13–0.15 s measured | O(n) |
| 3. Two stacks in a ring buffer | O(n) | O(n) total (O(k) for a single rebuild step); 0.08–0.10 s measured | O(k) |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| Alt. Recompute | Correct by definition; fine when k is tiny | Hopeless for middle k | Test reference |
| 1. Per-bit counts | The sum trick reused; supports AND as well (bit set when count = k); easy to explain | 30× work per element; only for bitwise operations | When you want the most obvious correct idea, or the window size changes |
| 2. Block prefix/suffix | Straight-line loops, no amortization, any associative operation | Needs the whole array; offline | When the array is in memory anyway, or for range queries of fixed length |
| 3. Two-stack ring buffer | One pass, O(k) memory, any associative operation, fastest measured | The invariant takes care to state | The answer to give: OR, AND, gcd, min, max over a fixed window |

## 6. Which solution to give, and when to stop optimizing

**The solution I recommend:** Approach 3, the two-stack queue in a ring buffer. It is O(n) with no factor of 30, uses only k slots, makes one pass, and works for any associative operation (OR, AND, gcd, min, max, even matrix products), not only bitwise ones. Its code is about 15 lines. The cost is that the invariant needs to be stated carefully, so practise the 20-second version.

**When another is better in practice:** if the interviewer cares most about seeing a correct idea quickly, the per-bit counts are the most natural first fix, and they passed every official test in at most 0.57 s in my measurements, though with less margin than the others. Approach 2 is the easiest to prove; it is what to reach for if you get stuck on the ring-buffer indices, since it is the same idea done offline.

**Is it optimal?** The input is six numbers, so "read every value" is not a lower bound here; but I know of no way to combine the ORs of a modular recurrence without generating it, so one O(n) pass is the natural target. Approach 3 is one pass with a small constant. I would not claim a proven lower bound.

**Where to stop:** at Approach 3. A sparse table ([[a12-sparse-tables|sparse tables]]) also answers each window in O(1), but needs O(n log n) memory, about 24 levels of 40 MB at n = 10^7, which is far more than the problem needs.

## 7. Interview script: code it and test it

### What I say while coding

> "Values fit in `int`, ORs and the answer too; the generator is `long`."

> "Element i goes in slot i mod k; I keep `slot` as a counter instead of computing `%` every step."

> "Rebuild before writing: at slot 0, the buffer still holds the previous k values in order. After the rebuild I overwrite slot 0, which held the element that has left."

> "The front part is buf[slot + 1], not buf[slot]: slot itself now holds the new element."

### Testing out loud

**Example 1 (normal case):** traced in section 4: ORs 11, 15, 15, 15, prints `4`.

**Example 2, k = 2:** values 1..5. Rebuilds happen at i = 2 and i = 4. At i = 2: buf [1, 2] becomes [3, 2], then slot 0 gets 3: window = buf[1] | 3 = 2 | 3 = 3. At i = 3: slot 1 gets 4, front empty, window = backOr = 3 | 4 = 7. At i = 4: buf [3, 4] → [7, 4], slot 0 gets 5: window = buf[1] | 5 = 4 | 5 = 5. With the first window 3, the ORs are 3, 3, 7, 5; prints `2`.

**k = 1:** the rebuild loop is empty (k − 2 < 0), front is always empty (slot + 1 = 1 = k), so each window is `backOr` = the value itself: on `8 1` / `3 7 1 11` it prints 3 ^ 0 ^ 1 ^ 8 ^ 2 ^ 4 ^ 7 ^ 6 = `13`.

**k = n:** no rebuild ever happens (slot reaches 0 again only at i = n), and the only window is recorded at i = n − 1 as `backOr`, the OR of everything: on `8 8` / `3 7 1 11` that is `15`.

**All zeros:** `6 3` / `0 5 0 7` gives six 0s; prints `0`.

**c = 1:** `4 2` / `5 3 9 1` gives 5, 0, 0, 0; ORs 5, 0, 0; prints `5`.

**Official tests:** all five programs on this page (four rungs and the revision card) print the expected output on all 10 official CSES tests stored with this site, on a real JVM. The recompute-every-window alternative also gets them right, but takes about 3 s on each of the three tests with k = 1000. The official tests include k = 1, 2, 3, 4, 1000 and k = n at n = 10^7, a first value of 10^9 with c below it, and a constant sequence.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 3 min | Generator, x_1, value bits (30), one output number |
| Brute force and why the sum trick fails | 3 min | The [1, 1] versus [1, 2] example |
| Ladder | 7 min | Per-bit counts → blocks → two stacks in a buffer, with costs |
| Code | 10 min | The ring buffer; or per-bit counts if time is short |
| Test | 7 min | Example 1, k = 2, k = 1, k = n |
| Follow-ups | rest | AND, gcd, variable windows |

When stuck on removal, stop trying to remove: ask which ranges can be computed without ever removing anything (prefixes and suffixes), and how a window could be split into such ranges.

## 9. Interviewer challenges

### About the idea

#### Why can't you keep a running OR and remove the leaving element?

**What they are testing:** whether you understand what makes the sum trick work.

**How to reason:** an operation can be slid by add-and-remove only if it has an inverse.

**What I say:** "Removal needs an inverse: for +, it's −; for xor, xor itself. OR has none, because it forgets how many elements set each bit. Windows [1, 1] and [1, 2] both have bit 0 set, and after the left 1 leaves the answers are 1 and 2. The running OR is 1 in one case and 3 in the other, but 'remove 1' would need to clear bit 0 in the second case and not in the first, and the OR value alone can't tell. Xoring it out or clearing its bits gives the wrong answer: on Example 1 both print `6` instead of `4`; I checked."

**Nuance:** an operation that is associative but not invertible is exactly the case for the two-stack queue (or a monotonic deque when the operation is min or max).

#### Isn't per-bit counting also O(n)? 30 is a constant.

**What they are testing:** whether you can discuss constant factors honestly.

**How to reason:** say what the constant is and what it costs at this size.

**What I say:** "Formally it's O(n·B) with B = 30, the number of bits, which depends on the value range; for 64-bit values it would be 64. At n = 10^7 that's about 6 · 10^8 steps instead of 10^7. It ran in 0.2–0.6 s here, so it passes, but it's several times slower than the two-stack version, and it only works for bitwise operations."

**Nuance:** with 30 times the work, small details decide whether it passes. A version that looped only over the set bits of each value, fewer operations on paper, took 1.36 s on the k = 1 official test (one run), and the `if` version described under Approach 1's timing note took 1.06 s.

### About the recommended approach

#### There's a loop over k inside the loop over n. Why isn't it O(n·k)?

**What they are testing:** amortized analysis.

**How to reason:** count how often the inner loop runs, not how long it can be.

**What I say:** "The rebuild runs only when slot returns to 0, which is every k steps, and costs k − 1 ORs. Over n steps that's at most n / k rebuilds of k each, about n ORs in total. So the whole program is O(n); a single step can cost O(k), which is the amortization."

**Nuance:** if a latency bound per step mattered (a real-time stream), you could spread each rebuild over the next k steps, or use Approach 1, whose per-step cost is always O(B).

#### Why is it safe to overwrite buf[slot] right after the rebuild?

**What they are testing:** whether you know which slot holds what.

**How to reason:** which element did slot s hold, and is it still in the window?

**What I say:** "Before the write, slot s holds the suffix OR starting at element i − k, the element that has left the window. Nothing later reads it: the front part of the window starts at slot s + 1. So I can overwrite it with v[i]. Reading buf[slot] instead of buf[slot + 1] after the write is a real bug: on Example 2 it prints `0` instead of `2`."

**Nuance:** the same argument is why the rebuild must happen before the write at slot 0, and why `backOr` must be reset there: forgetting the reset also prints `0` on Example 2.

#### Why not a sparse table or a segment tree?

**What they are testing:** whether you know the general range-query tools and their costs.

**How to reason:** the windows are all the same length and come in order; general tools pay for generality.

**What I say:** "A sparse table answers any range OR in O(1) after O(n log n) preprocessing, but at n = 10^7 that's about 24 levels of 40 MB each. A segment tree is O(n) memory but O(log k) per window. Both solve harder problems than this one; a fixed-length window in order only needs the block decomposition."

**Nuance:** OR is idempotent (y | y = y), which is why a sparse table can answer with two overlapping blocks; Approach 2 uses the same freedom.

## 10. Follow-up questions the interviewer might ask

**"AND instead of OR."**
Approach 3 with `&` and the identity `-1` (all bits set) for the empty front: O(n). Per-bit counts work too: a bit is in the AND when its count equals k.

**"gcd, or minimum, instead of OR."**
Any associative operation works in Approach 3 (gcd costs O(log V) per combine, V the value range). For min and max a monotonic deque is the classic answer: [[cses-sliding-window-minimum|Sliding Window Minimum]], [[nc-sliding-window-maximum|Sliding Window Maximum]].

**"The window size changes: push and pop arbitrarily, and ask for the OR of what is inside."**
The general two-stack queue with aggregates, O(1) amortized per operation; the fixed-size ring buffer no longer applies. Per-bit counts also handle it directly.

**"Only memory O(1) allowed."**
Per-bit counts with a second generator k steps behind: O(n·B) time, O(B) memory. Or keep, for each bit, the last position where it appeared; the window has the bit when that position is inside the window: O(B) per window. Neither is O(n).

**"Report every window's OR."**
Same algorithm, printing each `front | backOr` with a buffered writer: O(n) time, n − k + 1 lines of output.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Sliding OR like a sum.** Removing with xor (`or ^= v[i − k]`) or by clearing bits (`or &= ~v[i − k]`) both print `6` instead of `4` on Example 1 (verified): the leaving element's bits may still be held by others.
- **Calling per-bit counting "O(n)" without the 30.** It is O(n·B); say what B is.
- **Calling the ring buffer "O(1) per step".** It is O(1) amortized; one step in k costs O(k).

### Implementation mistakes

> [!MISTAKE] Reading the front at the slot written last
> After `buf[slot] = val`, slot holds the new element. The older part of the window starts at slot + 1. Using `buf[slot]` prints `0` instead of `2` on Example 2 (verified).

- **Not resetting `backOr` at a rebuild.** The old block's values stay in it: Example 2 prints `0` instead of `2` (verified).
- **Rebuilding after the write instead of before.** The new value would be folded into the suffixes of the old block.
- **Reading `buf[slot + 1]` when slot = k − 1.** Out of bounds; the front is empty there.
- **An `if` inside the 30-step loop.** Correct, but it measured 1.06 s on the k = 1 official test; see Approach 1's timing note.
- **Too few bits in the counts.** Values reach 10^9, which needs bits 0..29.
- **`int` generator arithmetic.** a · x overflows long before 10^18.

## 12. Pattern recognition

**The pattern:** a fixed-size sliding window over an associative operation without an inverse. Either add information that makes removal possible (counts per bit), or avoid removal: split windows into a suffix of one block and a prefix of the next, which online becomes the two-stack queue.

**Signals in the problem statement:**

- "Each window of k", with an operation like OR, AND, gcd, min, max.
- The sum trick almost works but needs a "minus" that does not exist.
- Large n and a fixed window length: block decomposition fits exactly.

**Related problems in this list:**

- [[cses-sliding-window-sum|Sliding Window Sum]] and [[cses-sliding-window-xor|Sliding Window Xor]]: the invertible cases, where one running value is enough.
- [[cses-sliding-window-minimum|Sliding Window Minimum]] and [[nc-sliding-window-maximum|Sliding Window Maximum]]: non-invertible min and max, usually solved with a monotonic deque; the latter's page also shows the block prefix/suffix trick.
- [[nc-min-stack|Min Stack]]: a stack that carries its aggregate, the building block of the two-stack queue.
- [[nc-implement-queue-using-stacks|Implement Queue using Stacks]]: the two-stack queue itself.

**Takeaway:** when the window operation cannot be undone, stop undoing it: store prefix and suffix aggregates of blocks of length k (or, online, a two-stack queue), and every window is the combination of two of them.

## 13. 60-second revision card

**Key insight:** OR has no inverse. A length-k window is a suffix of one k-block plus a prefix of the next; keep the previous block as suffix ORs (rebuilt in place every k steps) and the current block as a running OR.

**Invariant:** at step i with slot s = i mod k, slots 0..s are raw values of the current block with OR `backOr`, and buf[s + 1] is the OR of the window's elements in the previous block.

**Complexity:** O(n) total time (O(1) amortized per step), O(k) memory. Per-bit counts: O(n·30).

**Code skeleton:**

```java title="Sliding Window Or, two stacks in a ring buffer"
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
        int[] buf = new int[k];
        int backOr = 0, slot = 0, answer = 0;
        for (int i = 0; i < n; i++) {
            int val = (int) x;
            x = (a * x + b) % c;
            if (slot == 0 && i > 0) {
                for (int j = k - 2; j >= 0; j--) buf[j] |= buf[j + 1];
                backOr = 0;
            }
            buf[slot] = val;
            backOr |= val;
            if (i >= k - 1) answer ^= (slot + 1 < k ? buf[slot + 1] : 0) | backOr;
            if (++slot == k) slot = 0;
        }
        System.out.println(answer);
    }
}
```

**Main traps:**

- Rebuild (and reset `backOr`) before writing slot 0.
- Front is buf[slot + 1], empty when slot = k − 1.
- Generator in `long`; x_1 not reduced.

**What to say in one breath:** "OR can't be undone, so the sum trick fails; per-bit counts fix that at 30 operations per element. Better: never remove. A window of length k is a suffix of one k-block plus a prefix of the next, so I keep the last k values in a ring buffer, turn them into suffix ORs in place each time a block completes, and keep a running OR of the current block. The window is buf[slot + 1] | backOr. Each element is rebuilt once: O(n) total, k ints of memory, and it works for any associative operation."
