---
problemId: cses-sliding-window-or
title: Sliding Window Or
source: cses
sourceUrl: https://cses.fi/problemset/task/3405
difficulty: hard
patterns: [sliding-window, bit-manipulation, prefix-sum, stack, queue]
relatedLessons: [a2-sliding-window, a2-prefix-suffix, a13-and-or-xor, a5-stack, a5-queue, a12-sparse-tables, a14-deriving-optimization]
companies: []
timeToSolve: 35
---

## 1. Problem restatement

A formula produces a long list of n numbers. Look at every run of k consecutive numbers in the list (a **window** of size k). For each window, combine its numbers with **bitwise OR**: write each number in binary, and the result has a 1 in every bit position where at least one number of the window has a 1. Finally, combine all those window results with **bitwise XOR** (a 1 where an odd number of them have a 1) and print that single number. This is a whole program: it reads standard input and writes standard output.

A picture for the OR: think of every number as a row of 30 light switches. The OR of a window is the panel that shows which switches are on in *at least one* row of the window. The XOR at the end is only a way to squeeze all n − k + 1 window answers into one number, so the judge does not have to read millions of lines.

The list is not given directly. The input gives n, k and four numbers x, a, b, c, and the list is x_1 = x and x_i = (a · x_{i−1} + b) mod c for i = 2, …, n. Note that x_1 is x itself, not x mod c.

**Example 1**

- Input: `8 3` on the first line, `1 2 1 11` on the second.
- The formula gives 1, 3, 7, 4, 9, 8, 6, 2 (for instance x_2 = (2 · 1 + 1) mod 11 = 3, x_4 = (2 · 7 + 1) mod 11 = 4).
- Output: `3`.
- Why: the six windows of size 3 and their ORs, in 4-bit binary:

| Window | Values | In binary | OR |
|---|---|---|---|
| 1 | 1, 3, 7 | 0001, 0011, 0111 | 0111 = 7 |
| 2 | 3, 7, 4 | 0011, 0111, 0100 | 0111 = 7 |
| 3 | 7, 4, 9 | 0111, 0100, 1001 | 1111 = 15 |
| 4 | 4, 9, 8 | 0100, 1001, 1000 | 1101 = 13 |
| 5 | 9, 8, 6 | 1001, 1000, 0110 | 1111 = 15 |
| 6 | 8, 6, 2 | 1000, 0110, 0010 | 1110 = 14 |

7 XOR 7 XOR 15 XOR 13 XOR 15 XOR 14 = 3.

**Example 2**

- Input: `5 1` / `3 5 4 7`. The list is 3, 5, 1, 2, 0.
- Output: `5`. With k = 1 every window is a single number, its own OR, so the answer is 3 XOR 5 XOR 1 XOR 2 XOR 0 = 5.

**Example 3**

- Input: `5 5` / `3 5 4 7`. The same list, one window holding everything.
- Output: `7`, the OR of 3, 5, 1, 2, 0.

**What the problem statement guarantees**

- 1 ≤ k ≤ n ≤ 10^7.
- 0 ≤ x, a, b ≤ 10^9 and 1 ≤ c ≤ 10^9.
- The first line has n and k, the second line x, a, b, c. The output is one integer.
- Time limit: 1 second (memory limit 512 MB).

## 2. Practice first: try it before reading on

Stop here if you have not solved it yet. The first correct program is short; the challenge is that n is ten million, so even a small factor per number matters, and the trick that makes window sums fast does not carry over. Everything below this section stays hidden until you ask for it.

**How to practise**

1. Set a timer for 35 minutes.
2. Write the slowest program you trust, and estimate its running time for n = 10^7 and k = 5 · 10^6.
3. Try to move from one window to the next by "removing" the oldest number and "adding" the new one. Find out exactly where that breaks.
4. Before choosing types, work out the largest value of a · x_{i−1} and the largest possible OR.

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> Adding a number to an OR is easy. Taking one out is not: if the leaving number has a 1 in some bit, you cannot tell from the OR alone whether another number in the window also has that bit. What extra information would answer that question? And is there a way to arrange the work so that you never have to take anything out?

> [!HINT] Hint 2: the kind of tool you need
> Two directions work. One keeps, for each of the 30 bits, how many numbers in the window have it set. The other cuts the list into consecutive pieces of exactly k numbers: every window of size k is the end part of one piece followed by the start part of the next piece. ORs of "end parts" and "start parts" can be prepared in one sweep each.

> [!HINT] Hint 3: almost the whole plan
> Generate the list with 64-bit arithmetic. Cut it into pieces of k (positions 0..k−1, k..2k−1, …). Sweep from the right to store, for every position i, the OR from i to the end of its piece. Then sweep from the left keeping the OR from the start of the current piece to the current position e. When e ≥ k − 1, the window ending at e starts at s = e − k + 1, and its OR is (stored OR at s) | (running OR at e). XOR it into the answer.

**Check yourself before revealing the walkthrough**

- [ ] I can say why "subtract the leaving number" works for sums and XOR but not for OR
- [ ] My program prints 3, 5 and 7 for the three examples
- [ ] I know which variables need 64 bits and which fit in 32
- [ ] My program handles k = 1, k = n and k that does not divide n
- [ ] My program runs n = 10^7 within the time limit

## 3. Interview script: understand the problem (≈3 min)

I treat it as if an interviewer had posed it. The questions are about the generator, the sizes, and what exactly is printed.

**Me:** So I generate n values with x_1 = x and x_i = (a · x_{i−1} + b) mod c. For each of the n − k + 1 windows of k consecutive values I take the bitwise OR, and I print the XOR of all those ORs. One number out.

**Interviewer:** Yes.

**Me:** Is x_1 reduced mod c? The constraints let x be larger than c.

**Interviewer:** No, x_1 is x exactly. Only the later values go through the formula.

**Me:** Good, that matters: if x = 10^9 and c = 998,244,353, the first value is 10^9. Next, sizes. n is up to 10^7, so storing the values is 10^7 · 4 bytes = 40 MB per `int` array, which fits in 512 MB but not many times. And a · x_{i−1} can be 10^9 · 10^9 = 10^18. That does not fit in 32 bits, but it fits in a 64-bit `long` (up to about 9.2 · 10^18). In JavaScript it does not fit in a `Number` exactly, because a `Number` is exact only up to 2^53 − 1, about 9 · 10^15.

**Interviewer:** What about the values themselves?

**Me:** x_1 ≤ 10^9 and every later value is below c ≤ 10^9, and 10^9 < 2^30 = 1,073,741,824. So every value, every OR and the final XOR fit in 30 bits: an `int` is enough for all of them.

**Me:** Let me do a small example by hand: n = 8, k = 3, x = 1, a = 2, b = 1, c = 11 gives 1, 3, 7, 4, 9, 8, 6, 2. The window ORs are 7, 7, 15, 13, 15, 14, and their XOR is 3.

**Me:** The naive cost is k ORs per window, (n − k + 1) · k in total. With k = n/2 that is 2.5 · 10^13 operations. I need something close to a constant number of operations per value, because 10^7 values in 1 second leaves room for only a few dozen simple operations each.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| 1 ≤ k ≤ n ≤ 10^7 | O(n · k) is hopeless at k ≈ n/2. Even O(n log n) means about 2.4 · 10^8 steps; aim for O(n) with a small constant. |
| 0 ≤ x, a, b ≤ 10^9, 1 ≤ c ≤ 10^9 | a · x_{i−1} ≤ 10^18: a 64-bit `long` in Java, `BigInt` (or split multiplication) in JavaScript. Every value is < 2^30: `int` for values and ORs. |
| Output: one integer | No output-speed problem; all the time goes into generating and processing. |
| Time limit 1 s, memory 512 MB | An `int` array of 10^7 is 40 MB: a few arrays are fine, a table of 24 such arrays (960 MB) is not. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| x_1 = x, not x mod c | Store x as the first value unchanged. Reducing it changes the answer whenever x ≥ c. |
| Windows are the n − k + 1 runs of k consecutive values | With k = n there is one window; with k = 1 there are n windows of one value. |
| The XOR of the window ORs is printed, as one number | Accumulate with `^=`; no list of answers needs to be stored. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| The six numbers may be split over lines differently | My reader takes six tokens, wherever the line breaks are. |
| The judge runs Java with enough heap for two arrays of 10^7 `int`s (80 MB) | The recommended approach stores the values and one more array; the two-stack version needs much less when k is small. |

### Edge cases I will keep in mind

- k = 1: every window is one value; the answer is the XOR of all values.
- k = n: one window; the answer is the OR of all values.
- k does not divide n: the last block of values is shorter than k.
- c = 1: every value after the first is 0.
- x ≥ c: the first value is larger than all the others.
- Values with bit 29 set (between 2^29 = 536,870,912 and 10^9): the highest bit that can occur.
- n = 10^7: speed and memory.

## 4. Think out loud: from first idea to best solution

Throughout: **n** is the number of values, **k** the window size, and **v[0..n−1]** the values (v[i] is x_{i+1}). The window starting at s is **W(s) = v[s..s + k − 1]**, for s = 0..n − k, and **OR(W)** is the OR of its values. Every approach computes OR(W(s)) for every s and XORs them; they differ in how much work each window costs. Every value is below 2^30, so there are at most **30 bits** to think about. The window vocabulary (fixed window, what enters, what leaves) is the one from [[a2-sliding-window|the sliding window lesson]], and OR, AND and XOR are reviewed in [[a13-and-or-xor|AND, OR and XOR]].

### Alternative: OR every window from scratch

Far too slow for the large tests (4.2 s measured for one official test with k = 1,000, and k = n/2 would need about 2.5 · 10^13 steps), so it is not a numbered approach. It is the definition and the place to start.

#### What I say out loud

> "Generate the values into an array. For each start s, OR the k values of the window and XOR the result into the answer. That is the definition, so it is correct, but it costs k operations per window: n · k in the worst case."

#### Intuition

Each window is looked at on its own, with no memory of the previous one.

```text
values:  1   3   7   4   9   8   6   2
        [1   3   7]                        OR = 7    (3 ORs)
            [3   7   4]                    OR = 7    (3 ORs, 2 of them repeated)
                [7   4   9]                OR = 15
                    ...
```

#### Algorithm

1. Read n, k, x, a, b, c. Generate v[0..n−1] with 64-bit arithmetic.
2. `answer = 0`.
3. For each start s from 0 to n − k: `windowOr = 0`; for i from s to s + k − 1, `windowOr |= v[i]`; then `answer ^= windowOr`.
4. Print `answer`.

#### Why it is correct

- **Each window is computed exactly:** the inner loop ORs precisely the k values v[s..s + k − 1], and OR does not depend on the order.
- **No window is missed or repeated:** s runs over 0..n − k, which is every window once.
- **The generator is exact:** a · x_{i−1} + b ≤ 10^18 + 10^9 fits a `long`, so the mod is taken of the true value.

#### Dry run

Input `8 3` / `1 2 1 11`, values 1 3 7 4 9 8 6 2.

| s | Window | windowOr | answer after |
|---|---|---|---|
| 0 | 1, 3, 7 | 7 | 7 |
| 1 | 3, 7, 4 | 7 | 0 |
| 2 | 7, 4, 9 | 15 | 15 |
| 3 | 4, 9, 8 | 13 | 2 |
| 4 | 9, 8, 6 | 15 | 13 |
| 5 | 8, 6, 2 | 14 | 3 |

Prints `3`.

#### Java code

```java title="Alternative: every window from scratch (too slow for large k)"
import java.io.IOException;
import java.util.StringTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        // The input is six numbers; read it all and split it into tokens, whatever the line breaks.
        StringTokenizer st = new StringTokenizer(new String(System.in.readAllBytes()));
        int n = Integer.parseInt(st.nextToken());
        int k = Integer.parseInt(st.nextToken());
        long x = Long.parseLong(st.nextToken());
        long a = Long.parseLong(st.nextToken());
        long b = Long.parseLong(st.nextToken());
        long c = Long.parseLong(st.nextToken());
        int[] values = generate(n, x, a, b, c);
        System.out.println(xorOfWindowOrsFromScratch(values, k));
    }

    /** x_1 = x, x_i = (a * x_{i-1} + b) mod c. Every value is at most 10^9 < 2^30, so it fits an int. */
    static int[] generate(int n, long x, long a, long b, long c) {
        int[] values = new int[n];
        values[0] = (int) x;
        for (int i = 1; i < n; i++) {
            x = (a * x + b) % c;                   // a * x <= 10^18 fits a long
            values[i] = (int) x;
        }
        return values;
    }

    /** ORs the k values of every window from scratch. */
    static int xorOfWindowOrsFromScratch(int[] values, int k) {
        int answer = 0;
        for (int start = 0; start + k <= values.length; start++) {
            int windowOr = 0;
            for (int i = start; i < start + k; i++) {
                windowOr |= values[i];
            }
            answer ^= windowOr;
        }
        return answer;
    }
}
```

#### JavaScript code

`BigInt` is used for the generator because a · x can reach 10^18, beyond 2^53 − 1, where a JavaScript `Number` stops being exact. The values themselves are below 2^30, so they go into an `Int32Array` and the ORs use ordinary 32-bit bitwise operators.

```javascript title="Alternative: every window from scratch (Node.js)"
// Alternative: OR every window from scratch. O(n * k): too slow for the large tests.
const data = require('fs').readFileSync(0, 'utf8').trim().split(/\s+/);
const n = Number(data[0]);
const k = Number(data[1]);
const values = generate(n, BigInt(data[2]), BigInt(data[3]), BigInt(data[4]), BigInt(data[5]));

let answer = 0;
for (let start = 0; start + k <= n; start++) {
  let windowOr = 0;
  for (let i = start; i < start + k; i++) windowOr |= values[i];
  answer ^= windowOr;
}
process.stdout.write(answer + '\n');

// x_1 = x, x_i = (a * x_{i-1} + b) mod c. a * x can reach 10^18 > 2^53, so the
// recurrence runs on BigInt; every value itself is at most 10^9 and fits an Int32Array.
function generate(n, x, a, b, c) {
  const values = new Int32Array(n);
  values[0] = Number(x);
  for (let i = 1; i < n; i++) {
    x = (a * x + b) % c;
    values[i] = Number(x);
  }
  return values;
}
```

#### Time complexity

**O(n + (n − k + 1) · k)**, which is **O(n · k)** in the worst case:

- generating the values: n − 1 steps of one multiplication and one mod, O(n);
- the outer loop runs n − k + 1 times, and the inner loop k times per run, so (n − k + 1) · k ORs. This is largest at k ≈ n/2: about n²/4 = 2.5 · 10^13 at n = 10^7.

Measured on my machine: 4.2 s in Java and 13.7 s in JavaScript on the official test with n = 10^7 and k = 1,000 (10^10 ORs). The official test with k = n takes 0.2 s, because there is only one window.

#### Space complexity

**O(n)**: one `int` array of n values, 40 MB at n = 10^7.

#### The bridge to the next approach

> "Neighbouring windows share k − 1 values. For a window sum I would subtract the value that leaves and add the one that enters. Let me check whether OR allows the same move."

### Alternative: the rolling update from window sums (does not work here)

For sums ([[cses-sliding-window-sum|Sliding Window Sum]]) and for XOR ([[cses-sliding-window-xor|Sliding Window Xor]]) the next window comes from the previous one in O(1): subtract (or XOR out) the leaving value, add (or XOR in) the entering one. That works because both operations can be **undone**: subtraction undoes addition, and XOR undoes itself (y XOR y = 0). In algebra words, they have an **inverse**.

OR has no inverse. Adding a value with `|=` only turns bits on; once a bit is on, the OR has forgotten *how many* values turned it on. When the leaving value has a bit set, the bit should stay on if another value in the window also has it, and turn off otherwise, and the OR alone cannot say which.

The two "undo" moves people try both fail on Example 1:

```text
window 1 = [1, 3, 7]  OR = 0111
1 leaves  (0001)  ->  try  OR & ~leaving = 0111 & 1110 = 0110
4 enters  (0100)  ->       0110 | 0100   = 0110 = 6
true OR of [3, 7, 4] = 0111 = 7      (3 = 0011 still has bit 0)
```

- `windowOr &= ~leaving` (clear the leaving value's bits) prints window ORs 7 6 13 8 14 6 and a final answer of `12` instead of `3`. On the first official test (n = 100, k = 20) it prints `577` instead of `1023` (I ran both).
- `windowOr ^= leaving` (pretend OR is XOR) prints `625` on that official test (I ran it).

> "So OR cannot be undone with only the OR in hand. Two ways out: keep more information so that removal becomes possible, or arrange the computation so I never remove anything. The first is the natural next step: count, for each bit, how many window values have it."

### Alternative: one counter per bit

This works and uses almost no memory, but it measured 0.27 s to 1.95 s per official test in Java (and up to 3.8 s in JavaScript), so it is too slow to rely on at n = 10^7 and is not a numbered approach.

#### What I say out loud

> "The OR has bit j on exactly when at least one window value has bit j. So I keep count[j], the number of window values with bit j set, for the 30 bits. Adding a value increments the counts of its set bits; removing one decrements them. Bit j of the OR is on when count[j] > 0. That makes removal possible. And I don't even need the array: the leaving value is v[i − k], which a second copy of the generator, started k steps later, produces on time."

#### Intuition

Counts can be undone where a single OR bit cannot: a count goes up and down, and "is it still above zero?" answers the question the OR could not.

```text
step i = 3: 4 enters, 1 leaves                bit:  3  2  1  0
counts before (window 1, 3, 7)                      0  1  2  3
+ 4 = 0100                                          0  2  2  3
- 1 = 0001                                          0  2  2  2
OR = bits with count > 0                            0  1  1  1   = 7
```

#### Algorithm

1. `count[0..29] = 0`, `windowOr = 0`, `answer = 0`. Two generator states, `entering` and `leaving`, both start at x.
2. For i from 0 to n − 1:
   - if i > 0, advance `entering` one step; it now holds v[i];
   - for each set bit j of v[i]: `count[j]++`; if it became 1, turn bit j of `windowOr` on;
   - if i ≥ k: for each set bit j of `leaving` (which holds v[i − k]): `count[j]--`; if it became 0, turn bit j off; then advance `leaving` one step;
   - if i ≥ k − 1, `answer ^= windowOr`.
3. Print `answer`.

#### Why it is correct

- **Invariant:** after step i, `count[j]` is the number of values among the last min(i + 1, k) values with bit j set, and bit j of `windowOr` is on exactly when `count[j] > 0`. Adding v[i] keeps it, and once i ≥ k removing v[i − k] restores "the last k values".
- **The leaving generator is on time:** it starts at v[0] and advances once per removal, so at the r-th removal (r = 0, 1, …) it holds v[r] = v[i − k], since the first removal happens at i = k.
- **So** at every i ≥ k − 1, `windowOr` is exactly OR(W(i − k + 1)), and each window is XORed in once.

#### Dry run

Input `8 3` / `1 2 1 11`. Counts are shown for bits 3, 2, 1, 0.

| i | Enters | Leaves | Counts (bits 3 2 1 0) | windowOr | answer |
|---|---|---|---|---|---|
| 0 | 1 = 0001 | | 0 0 0 1 | 0001 | |
| 1 | 3 = 0011 | | 0 0 1 2 | 0011 | |
| 2 | 7 = 0111 | | 0 1 2 3 | 0111 = 7 | 7 |
| 3 | 4 = 0100 | 1 = 0001 | 0 2 2 2 | 0111 = 7 | 0 |
| 4 | 9 = 1001 | 3 = 0011 | 1 2 1 2 | 1111 = 15 | 15 |
| 5 | 8 = 1000 | 7 = 0111 | 2 1 0 1 | 1101 = 13 | 2 |
| 6 | 6 = 0110 | 4 = 0100 | 2 1 1 1 | 1111 = 15 | 13 |
| 7 | 2 = 0010 | 9 = 1001 | 1 1 2 0 | 1110 = 14 | 3 |

Prints `3`. At i = 3 the count of bit 0 drops from 3 to 2, not to 0, so the bit stays on: exactly the case the rolling update got wrong.

#### Java code

```java title="Alternative: one counter per bit (correct, too slow on some large tests)"
import java.io.IOException;
import java.util.StringTokenizer;

public class Main {
    static final int BITS = 30;                    // every value is at most 10^9 < 2^30

    public static void main(String[] args) throws IOException {
        // The input is six numbers; read it all and split it into tokens, whatever the line breaks.
        StringTokenizer st = new StringTokenizer(new String(System.in.readAllBytes()));
        int n = Integer.parseInt(st.nextToken());
        int k = Integer.parseInt(st.nextToken());
        long x = Long.parseLong(st.nextToken());
        long a = Long.parseLong(st.nextToken());
        long b = Long.parseLong(st.nextToken());
        long c = Long.parseLong(st.nextToken());
        System.out.println(xorOfWindowOrsByBitCounts(n, k, x, a, b, c));
    }

    /**
     * Keeps, for every bit, how many values in the window have it set. The value that leaves
     * comes from a second copy of the generator that runs k steps behind, so no array is stored.
     */
    static int xorOfWindowOrsByBitCounts(int n, int k, long x, long a, long b, long c) {
        int[] count = new int[BITS];
        int windowOr = 0;                          // bit j is set exactly when count[j] > 0
        long entering = x;                         // v[i], the value that enters at step i
        long leaving = x;                          // v[i - k], the value that leaves at step i (once i >= k)
        int answer = 0;
        for (int i = 0; i < n; i++) {
            if (i > 0) entering = (a * entering + b) % c;
            for (int v = (int) entering; v != 0; v &= v - 1) {   // visit only the set bits
                int bit = Integer.numberOfTrailingZeros(v);
                if (count[bit]++ == 0) windowOr |= 1 << bit;
            }
            if (i >= k) {                          // k + 1 values are counted: drop the oldest
                for (int v = (int) leaving; v != 0; v &= v - 1) {
                    int bit = Integer.numberOfTrailingZeros(v);
                    if (--count[bit] == 0) windowOr &= ~(1 << bit);
                }
                leaving = (a * leaving + b) % c;
            }
            if (i >= k - 1) answer ^= windowOr;    // the window ending at i is complete
        }
        return answer;
    }
}
```

#### JavaScript code

`Math.clz32(v & -v)` finds the lowest set bit: `v & -v` keeps only that bit, and `31 − clz32` turns it into its index.

```javascript title="Alternative: one counter per bit (Node.js)"
// Alternative: one counter per bit, the leaving value from a generator k steps behind.
const data = require('fs').readFileSync(0, 'utf8').trim().split(/\s+/);
const n = Number(data[0]);
const k = Number(data[1]);
const x = BigInt(data[2]);
const a = BigInt(data[3]);
const b = BigInt(data[4]);
const c = BigInt(data[5]);

const count = new Int32Array(30);     // count[j]: values in the window with bit j set
let windowOr = 0;                     // bit j is set exactly when count[j] > 0
let entering = x;                     // BigInt: a * x can reach 10^18 > 2^53
let leaving = x;
let answer = 0;
for (let i = 0; i < n; i++) {
  if (i > 0) entering = (a * entering + b) % c;
  for (let v = Number(entering); v !== 0; v &= v - 1) {   // visit only the set bits
    const bit = 31 - Math.clz32(v & -v);                    // index of the lowest set bit
    if (count[bit]++ === 0) windowOr |= 1 << bit;
  }
  if (i >= k) {                                             // drop the value that left
    for (let v = Number(leaving); v !== 0; v &= v - 1) {
      const bit = 31 - Math.clz32(v & -v);
      if (--count[bit] === 0) windowOr &= ~(1 << bit);
    }
    leaving = (a * leaving + b) % c;
  }
  if (i >= k - 1) answer ^= windowOr;
}
process.stdout.write(answer + '\n');
```

#### Time complexity

**O(30 · n) = O(n · B)**, where B = 30 is the number of bits:

- two generator steps per value: O(n);
- each value is added once and removed once, and each visits only its set bits, at most 30: at most 60 counter updates per value;
- the XOR into the answer: O(1) per window.

The constant is what hurts. Random 30-bit values have about 15 set bits each, so this is about 3 · 10^8 counter updates at n = 10^7, each with an unpredictable branch ("did the count just become 0?"). Measured on the nine official tests with n = 10^7 (best of three runs, JDK 21 and Node 22 on my machine): 0.27 s to 1.95 s in Java (the k = 1 test is the slowest), 0.58 s to 3.8 s in JavaScript. A branch-free version that touches all 30 bits every step measured 0.39 s to 1.1 s in Java (single runs): more even, still not safely under 1 s.

#### Space complexity

**O(B) = O(1)**: 30 counters and two generator states; no array of values at all. This is the most memory-frugal correct approach on the page.

#### The bridge to the next approach

> "Counting makes removal possible, but it costs 30 bit operations per value. The other way out is to never remove anything. If I only ever OR values together, each OR is one instruction. Can I prepare, ahead of time, ORs of pieces that fit together into every window?"

### Approach 1: Blocks of size k, with suffix ORs and prefix ORs (recommended)

#### What I say out loud

> "Cut the array into blocks of exactly k values: positions 0 to k − 1, then k to 2k − 1, and so on. A window has length k, so it can't contain a whole block plus more; it's either exactly one block, or the tail of one block followed by the head of the next. So if I know, for every position, the OR from there to the end of its block (a suffix OR) and the OR from the start of its block to there (a prefix OR), every window is one suffix OR OR-ed with one prefix OR. Both are one sweep each. No removal ever happens. O(n) time, two arrays."

#### Intuition

Never undo anything: build the window's OR from two pieces that were computed by only adding values.

```text
index:     0   1   2 | 3   4   5 | 6   7
values:    1   3   7 | 4   9   8 | 6   2
blocks:   [ block 0 ] [ block 1 ] [block 2 (short)]

window s = 2 (values 7 4 9):
               [7] |[4   9]
                ^       ^
      suffixOr[2] = 7   prefixOr at 4 = 4 | 9 = 13
      OR = 7 | 13 = 15
```

A window W(s) runs from s to e = s + k − 1. Let s be in block B, which spans positions Bk to Bk + k − 1. Then:

- if s = Bk (the window starts a block), e = Bk + k − 1 is the last position of the same block, and the window *is* block B;
- otherwise s > Bk, so e > Bk + k − 1, and e lies in block B + 1 (it cannot go further, since e = s + k − 1 ≤ (Bk + k − 1) + k − 1 < (B + 2)k). The window is "from s to the end of block B" followed by "from the start of block B + 1 to e".

#### Algorithm

1. Generate v[0..n−1].
2. Suffix sweep, i from n − 1 down to 0: if i is the last position of its block (`i % k == k − 1`) or the last position of the array (`i == n − 1`), `suffixOr[i] = v[i]`; otherwise `suffixOr[i] = v[i] | suffixOr[i + 1]`.
3. Prefix sweep, e from 0 to n − 1, with one running variable: if e is the first position of its block (`e % k == 0`), `prefixOr = v[e]`; otherwise `prefixOr |= v[e]`.
4. In the same sweep, when e ≥ k − 1: s = e − k + 1, `answer ^= suffixOr[s] | prefixOr`.
5. Print `answer`.

#### Why it is correct

- **suffixOr[s] is the OR of v[s .. end of s's block]:** the right-to-left sweep restarts at each block's last position (or at n − 1 for the short final block) and then only ORs in values of the same block.
- **prefixOr at e is the OR of v[start of e's block .. e]:** the left-to-right sweep restarts at each block's first position.
- **Case 1, s starts a block:** suffixOr[s] and prefixOr at e are both the OR of the whole block, which is the window. Their OR is the same value, because y | y = y (OR is *idempotent*).
- **Case 2, s inside a block:** the two pieces are disjoint and together cover exactly v[s..e], so OR-ing them gives OR(W(s)) (OR is associative and order does not matter).
- **Every window is handled once:** each e from k − 1 to n − 1 is the end of exactly one window.

The 20-second version: "A window of length k touches at most two consecutive blocks of length k: the tail of one and the head of the next. I precompute the OR of every block tail from right to left and keep a running OR of the current block head from left to right, and each window's OR is one tail OR one head. No value is ever removed, so OR's lack of an inverse doesn't matter. O(n) time."

#### Dry run

Input `8 3` / `1 2 1 11`, values 1 3 7 | 4 9 8 | 6 2.

The suffix sweep, right to left:

| i | v[i] | Last of its block? | suffixOr[i] |
|---|---|---|---|
| 7 | 2 | yes (i = n − 1) | 2 |
| 6 | 6 | no | 6 \| 2 = 6 |
| 5 | 8 | yes (5 % 3 = 2) | 8 |
| 4 | 9 | no | 9 \| 8 = 9 |
| 3 | 4 | no | 4 \| 9 = 13 |
| 2 | 7 | yes | 7 |
| 1 | 3 | no | 3 \| 7 = 7 |
| 0 | 1 | no | 1 \| 7 = 7 |

The prefix sweep, left to right:

| e | v[e] | First of its block? | prefixOr | s = e − 2 | suffixOr[s] | Window OR | answer |
|---|---|---|---|---|---|---|---|
| 0 | 1 | yes | 1 | | | | 0 |
| 1 | 3 | no | 3 | | | | 0 |
| 2 | 7 | no | 7 | 0 | 7 | 7 | 7 |
| 3 | 4 | yes | 4 | 1 | 7 | 7 | 0 |
| 4 | 9 | no | 13 | 2 | 7 | 15 | 15 |
| 5 | 8 | no | 13 | 3 | 13 | 13 | 2 |
| 6 | 6 | yes | 6 | 4 | 9 | 15 | 13 |
| 7 | 2 | no | 6 | 5 | 8 | 14 | 3 |

Prints `3`. Rows e = 2 and e = 5 are Case 1 (the window is a whole block); the others are Case 2.

#### Java code

```java title="Approach 1: blocks with suffix and prefix ORs (recommended)"
import java.io.IOException;
import java.util.StringTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        // The input is six numbers; read it all and split it into tokens, whatever the line breaks.
        StringTokenizer st = new StringTokenizer(new String(System.in.readAllBytes()));
        int n = Integer.parseInt(st.nextToken());
        int k = Integer.parseInt(st.nextToken());
        long x = Long.parseLong(st.nextToken());
        long a = Long.parseLong(st.nextToken());
        long b = Long.parseLong(st.nextToken());
        long c = Long.parseLong(st.nextToken());
        int[] values = generate(n, x, a, b, c);
        System.out.println(xorOfWindowOrsByBlocks(values, k));
    }

    /** x_1 = x, x_i = (a * x_{i-1} + b) mod c. Every value is at most 10^9 < 2^30, so it fits an int. */
    static int[] generate(int n, long x, long a, long b, long c) {
        int[] values = new int[n];
        values[0] = (int) x;
        for (int i = 1; i < n; i++) {
            x = (a * x + b) % c;
            values[i] = (int) x;
        }
        return values;
    }

    /**
     * Cuts the array into blocks of k values. A window of length k touches at most two blocks:
     * a tail of one block and a head of the next, so its OR is suffixOr[start] | prefixOr[end].
     */
    static int xorOfWindowOrsByBlocks(int[] values, int k) {
        int n = values.length;
        int[] suffixOr = new int[n];               // OR of values[i .. last index of i's block]
        for (int i = n - 1; i >= 0; i--) {
            boolean lastOfBlock = (i % k == k - 1) || (i == n - 1);
            suffixOr[i] = lastOfBlock ? values[i] : values[i] | suffixOr[i + 1];
        }
        int answer = 0;
        int prefixOr = 0;                          // OR of values[first index of end's block .. end]
        for (int end = 0; end < n; end++) {
            prefixOr = (end % k == 0) ? values[end] : prefixOr | values[end];
            if (end >= k - 1) {
                int start = end - k + 1;
                answer ^= suffixOr[start] | prefixOr;
            }
        }
        return answer;
    }
}
```

#### JavaScript code

```javascript title="Approach 1: blocks with suffix and prefix ORs (Node.js)"
// Approach 1: blocks of k values, suffix ORs and a running prefix OR.
const data = require('fs').readFileSync(0, 'utf8').trim().split(/\s+/);
const n = Number(data[0]);
const k = Number(data[1]);
const values = generate(n, BigInt(data[2]), BigInt(data[3]), BigInt(data[4]), BigInt(data[5]));

// suffixOr[i] = OR of values[i .. last index of i's block]
const suffixOr = new Int32Array(n);
for (let i = n - 1; i >= 0; i--) {
  const lastOfBlock = i % k === k - 1 || i === n - 1;
  suffixOr[i] = lastOfBlock ? values[i] : values[i] | suffixOr[i + 1];
}
let answer = 0;
let prefixOr = 0;                     // OR of values[first index of end's block .. end]
for (let end = 0; end < n; end++) {
  prefixOr = end % k === 0 ? values[end] : prefixOr | values[end];
  if (end >= k - 1) answer ^= suffixOr[end - k + 1] | prefixOr;
}
process.stdout.write(answer + '\n');

// x_1 = x, x_i = (a * x_{i-1} + b) mod c. a * x can reach 10^18 > 2^53, so the
// recurrence runs on BigInt; every value itself is at most 10^9 and fits an Int32Array.
function generate(n, x, a, b, c) {
  const values = new Int32Array(n);
  values[0] = Number(x);
  for (let i = 1; i < n; i++) {
    x = (a * x + b) % c;
    values[i] = Number(x);
  }
  return values;
}
```

#### Time complexity

**O(n)**, with a small constant:

- generating: n − 1 steps of one 64-bit multiply and one mod;
- the suffix sweep: n steps, each one `%`, one comparison and at most one OR;
- the prefix sweep: n steps, each one `%`, one OR, and for n − k + 1 of them one more OR and one XOR.

So about 3n simple steps plus the generator, with no data-dependent branches inside a step except the block boundary test. Measured on the nine official tests with n = 10^7 (best of three runs): 0.20 s to 0.23 s in Java and 0.28 s to 0.32 s in JavaScript for the whole program, start-up included. In JavaScript most of that time is the `BigInt` generator.

Can it be faster than O(n)? Any approach that reads the windows' values has to generate all n of them, which is already O(n). I don't claim a formal lower bound, since the values come from a formula and structure such as a short period could in principle be exploited, but nothing like that is needed here: generating the values is the floor this approach reaches.

#### Space complexity

**O(n)**: two `int` arrays, `values` and `suffixOr`, so 80 MB at n = 10^7. It can be cut to one array: compute the suffix ORs in place over a copy of the values, and get v[e] for the prefix sweep by running the generator a second time (it is cheap). I keep two arrays on the page because the code is easier to check.

#### The bridge to the next approach

> "This stores all n values, 80 MB with the suffix array. But at any moment I only need the current block's suffix ORs and the running prefix OR: that's O(k) memory. In fact what I built is a well-known structure: a queue made of two stacks, where each stack remembers the OR of what it holds. Let me build it explicitly; it uses O(k) memory, consumes values as they are generated, and also works when the window size changes."

### Approach 2: A queue made of two stacks that remember their ORs

#### What I say out loud

> "The window is a queue: values enter at the back and leave from the front. A stack can carry an aggregate cheaply (the same trick as [[nc-min-stack|Min Stack]]): if every entry stores the OR of itself and everything below it, the top entry knows the OR of the whole stack, and popping needs no undo, because the entry below already knows its own answer. A queue can be built from two stacks: push onto 'back'; pop from 'front'; when front is empty, move everything from back to front, which reverses the order so the oldest value ends up on top. The window's OR is front's OR | back's OR. Every value is pushed once, moved once and popped once: O(n) amortized, and only O(k) memory."

#### Intuition

A stack never needs to *undo* its aggregate: when the top entry is popped, the entry below still holds the OR of itself and everything under it. The trick is to make the window's removals happen at the top of a stack.

```text
back  (new values go on top; only its total OR is needed)
front (old values; each entry stores the OR of itself and everything below it)

i = 3: the window 1 3 7 is full and front is empty, so refill (back held 1, 3, 7):

  front                         back
  top -> [1]  stored OR = 7      (empty)  backOr = 0
         [3]  stored OR = 3 | 7 = 7
         [7]  stored OR = 7
pop 1, push 4:
  top -> [3]  stored OR = 7      [4]      backOr = 4
         [7]  stored OR = 7
  window OR = 7 | 4 = 7
```

```mermaid title="One step of the two-stack window"
flowchart TD
  A["next value v arrives"] --> B{"is the window full?"}
  B -- "no" --> E["push v on back, backOr |= v"]
  B -- "yes" --> C{"is front empty?"}
  C -- "yes" --> D["move back onto front, newest first, storing running ORs"]
  C -- "no" --> F["pop front: drop the oldest value"]
  D --> F
  F --> E
  E --> G["window OR = front top OR | backOr"]
```

With a fixed window size, a refill happens exactly when the window's oldest value is the first value of a block of k: the front stack's stored ORs are then precisely the suffix ORs of Approach 1, and `backOr` is its prefix OR. The two approaches do the same ORs; this one throws each block away when it is used up.

#### Algorithm

1. `back` (array of k values), `backSize = 0`, `backOr = 0`; `frontOr` (array of k), `frontSize = 0`; `answer = 0`.
2. For i from 0 to n − 1, with `value` = v[i] from the generator:
   - if i ≥ k (the window already holds k values): if `frontSize == 0`, refill: for t from `backSize − 1` down to 0, `running |= back[t]` and push `running` onto `frontOr`; then empty back. Pop front: `frontSize--`.
   - push `value` onto back: `back[backSize++] = value`, `backOr |= value`.
   - if i ≥ k − 1: `answer ^= (frontSize > 0 ? frontOr[frontSize − 1] : 0) | backOr`.
3. Print `answer`.

#### Why it is correct

- **Queue order:** values enter back in arrival order. A refill takes them newest first, so the oldest lands on top of front, and front pops oldest first. Front is only refilled when empty, so every value in front is older than every value in back. Together they always hold exactly the window, oldest at front's top.
- **Front's invariant:** `frontOr[t]` is the OR of entry t and all entries below it (all newer than it within front). The refill builds it that way, and popping the top leaves the entries below unchanged and still correct. So `frontOr[top]` is the OR of everything in front.
- **Back's invariant:** `backOr` is the OR of everything in back, since back only grows between refills, and a refill empties it and resets `backOr` to 0.
- **So** the window's OR is `frontOr[top] | backOr`, with an empty stack contributing 0.

#### Dry run

Input `8 3` / `1 2 1 11`. Front is listed bottom to top as (value: stored OR); the top is the oldest value.

| i | Value | Step | Front, bottom → top | back | backOr | Window OR | answer |
|---|---|---|---|---|---|---|---|
| 0 | 1 | push | (empty) | 1 | 1 | | |
| 1 | 3 | push | (empty) | 1 3 | 3 | | |
| 2 | 7 | push | (empty) | 1 3 7 | 7 | 0 \| 7 = 7 | 7 |
| 3 | 4 | refill, pop 1, push | 7:7, 3:7 | 4 | 4 | 7 \| 4 = 7 | 0 |
| 4 | 9 | pop 3, push | 7:7 | 4 9 | 13 | 7 \| 13 = 15 | 15 |
| 5 | 8 | pop 7, push | (empty) | 4 9 8 | 13 | 0 \| 13 = 13 | 2 |
| 6 | 6 | refill, pop 4, push | 8:8, 9:9 | 6 | 6 | 9 \| 6 = 15 | 13 |
| 7 | 2 | pop 9, push | 8:8 | 6 2 | 6 | 8 \| 6 = 14 | 3 |

Prints `3`. The refill at i = 6 produced stored ORs 8, 9, 13 (for 8, 9 and 4): the suffix ORs of block 1 in Approach 1's table.

#### Java code

```java title="Approach 2: queue of two stacks with stored ORs"
import java.io.IOException;
import java.util.StringTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        // The input is six numbers; read it all and split it into tokens, whatever the line breaks.
        StringTokenizer st = new StringTokenizer(new String(System.in.readAllBytes()));
        int n = Integer.parseInt(st.nextToken());
        int k = Integer.parseInt(st.nextToken());
        long x = Long.parseLong(st.nextToken());
        long a = Long.parseLong(st.nextToken());
        long b = Long.parseLong(st.nextToken());
        long c = Long.parseLong(st.nextToken());
        System.out.println(xorOfWindowOrsByTwoStacks(n, k, x, a, b, c));
    }

    /**
     * The window is a queue made of two stacks. New values are pushed on "back", which only needs
     * its running OR. Old values are popped from "front", where every entry stores the OR of itself
     * and all entries pushed onto front before it. When front is empty, back is moved over at once.
     */
    static int xorOfWindowOrsByTwoStacks(int n, int k, long x, long a, long b, long c) {
        int[] back = new int[k];                   // the newest values, oldest of them at index 0
        int backSize = 0;
        int backOr = 0;                            // OR of everything in back
        int[] frontOr = new int[k];                // frontOr[t]: OR of front entry t and the entries below it
        int frontSize = 0;                         // the top entry, frontSize - 1, is the oldest value
        int answer = 0;
        long value = x;
        for (int i = 0; i < n; i++) {
            if (i > 0) value = (a * value + b) % c;    // x_{i+1}; a * value <= 10^18 fits a long
            if (i >= k) {                          // the window is full: drop its oldest value first
                if (frontSize == 0) {              // refill front from back, newest value first,
                    int running = 0;               // so that the oldest value ends up on top
                    for (int t = backSize - 1; t >= 0; t--) {
                        running |= back[t];
                        frontOr[frontSize++] = running;
                    }
                    backSize = 0;
                    backOr = 0;
                }
                frontSize--;                       // pop the oldest value
            }
            back[backSize++] = (int) value;        // push the new value
            backOr |= (int) value;
            if (i >= k - 1) {                      // the window ending at i is complete
                int frontPart = frontSize > 0 ? frontOr[frontSize - 1] : 0;
                answer ^= frontPart | backOr;
            }
        }
        return answer;
    }
}
```

#### JavaScript code

```javascript title="Approach 2: queue of two stacks with stored ORs (Node.js)"
// Approach 2: a queue made of two stacks, each keeping ORs; memory O(k).
const data = require('fs').readFileSync(0, 'utf8').trim().split(/\s+/);
const n = Number(data[0]);
const k = Number(data[1]);
const a = BigInt(data[3]);
const b = BigInt(data[4]);
const c = BigInt(data[5]);

const back = new Int32Array(k);       // newest values, oldest of them at index 0
let backSize = 0;
let backOr = 0;                       // OR of everything in back
const frontOr = new Int32Array(k);    // frontOr[t]: OR of front entry t and every entry below it
let frontSize = 0;                    // the top, frontSize - 1, is the oldest value in the window
let answer = 0;
let value = BigInt(data[2]);          // BigInt: a * value can reach 10^18 > 2^53
for (let i = 0; i < n; i++) {
  if (i > 0) value = (a * value + b) % c;
  if (i >= k) {                       // remove the oldest value before adding the new one
    if (frontSize === 0) {            // refill front from back, newest first
      let running = 0;
      for (let t = backSize - 1; t >= 0; t--) {
        running |= back[t];
        frontOr[frontSize++] = running;
      }
      backSize = 0;
      backOr = 0;
    }
    frontSize--;
  }
  const v = Number(value);
  back[backSize++] = v;
  backOr |= v;
  if (i >= k - 1) answer ^= backOr | (frontSize > 0 ? frontOr[frontSize - 1] : 0);
}
process.stdout.write(answer + '\n');
```

#### Time complexity

**O(n) amortized**, O(k) worst case for a single step. Line by line:

- the generator: one step per value, O(n);
- each value is pushed onto back once (O(1)), moved to front in exactly one refill (one OR and one store), and popped from front once (O(1));
- so all refills together cost at most n ORs, even though one refill costs up to k. Spread over the steps, that is O(1) per step: this is what *amortized* means. With a fixed k the refills happen every k steps and each moves exactly k values.

Measured on the nine official tests with n = 10^7 (best of three runs): 0.13 s to 0.17 s in Java and 0.28 s to 0.30 s in JavaScript, start-up included. It is a little faster than Approach 1 in Java, probably because it touches less memory: its arrays have k entries, not n.

#### Space complexity

**O(k)**: two `int` arrays of k entries, 8 KB for k = 1,000 and 80 MB at the extreme k = n = 10^7. No array of n values is ever built, because values are consumed as the generator produces them.

## 5. Comparison table

n is the number of values, k the window size, B = 30 the number of bits.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| Alt. Every window from scratch | O(n · k) | O(n · k): 4.2 s at n = 10^7, k = 1,000 | O(n), one array (40 MB) |
| Alt. Rolling update with `&~` or `^` | (wrong: OR has no inverse) | | |
| Alt. One counter per bit | O(n · B) | O(n · B): 0.27–1.95 s in Java on official tests | O(B), no array |
| 1. Blocks with suffix and prefix ORs | O(n) | O(n): 0.20–0.23 s in Java | O(n), two arrays (80 MB) |
| 2. Two-stack queue with stored ORs | O(n) amortized | O(n) in total; one step can cost O(k) | O(k), two arrays of k |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| Alt. From scratch | The definition; a test oracle | Quadratic in the worst case | Small inputs, and to check the others |
| Alt. Rolling update | One line | Wrong | Never for OR; it is the right tool for sum and XOR |
| Alt. Bit counters | O(1) memory; handles removals of single values in any order | 30 updates per value; slow at 10^7 | When memory is tiny and n is moderate, or when you also need "how many values have bit j" |
| 1. Blocks | Two plain loops, easy to prove, branch-light | Stores n values (or regenerates them) | Fixed window over an array: the interview answer |
| 2. Two stacks | O(k) memory, works on a stream, works for windows that grow and shrink | A refill loop inside the main loop; amortized reasoning | Streams, memory limits, variable windows, any associative operation |

A **sparse table** (precomputed ORs of all power-of-two lengths) would answer any window in O(1), but it needs ⌊log₂ n⌋ + 1 = 24 arrays of n `int`s at n = 10^7, about 960 MB: over the 512 MB limit and slower to build than the whole of Approach 1. Section 9 discusses it.

## 6. Which solution to give, and when to stop optimizing

**The solution I recommend:** Approach 1, blocks with suffix and prefix ORs. It is two short loops, its correctness argument fits in two sentences ("a window of length k is a block tail plus the next block head"), and it runs in about 0.2 s in Java at n = 10^7. State the memory (two arrays, 80 MB) and that it fits.

**When the other one is better:** Approach 2 if the interviewer limits memory, gives the values as a stream, or makes the window size vary. It is the same set of ORs organised as a queue, and it is the version that generalises to "sliding window aggregation" for any associative operation. If you have time after Approach 1, mentioning that the block technique *is* the two-stack queue is a strong signal.

**Is it optimal?** Both are O(n), the cost of generating the values in the first place. A program could in principle exploit the formula (for example a short period when c is small), but that is not what the problem is testing, and it would not help in the worst case of a long period. Stop here. The remaining risks are the 64-bit multiplication, not reducing x_1, and the short last block.

## 7. Interview script: code it and test it

### What I say while coding

> "The generator runs in `long`: a · x can be 10^18. The values are below 2^30, so I store them as `int`; ORs and the XOR stay in `int` too."

> "The first value is x itself. I don't take it mod c."

> "In the suffix sweep, a position restarts the OR if it is the last of its block, `i % k == k − 1`, *or* the last of the array, `i == n − 1`. The second test is for the final block when k doesn't divide n."

> "The prefix OR restarts at `e % k == 0`. Then the window ending at e starts at e − k + 1, and its OR is the suffix at the start OR the prefix at the end."

> "In JavaScript I use `BigInt` for the recurrence only, and convert each value to a `Number` once, because bitwise operators on `Number`s work on 32-bit integers and the values fit."

### Testing out loud

**Example 1, `8 3` / `1 2 1 11`:** the tables above give 3.

**k = 1, `5 1` / `3 5 4 7`:** every e is a block start (e % 1 = 0), so prefixOr = v[e]; every position is a block end, so suffixOr[s] = v[s]; window OR = v[s]. The answer is the XOR of all values, 5.

**k = n, `5 5` / `3 5 4 7`:** only e = 4 makes a window, with s = 0, a block start: suffixOr[0] = prefixOr = 7.

**Short last block:** Example 1 has n = 8, k = 3, so block 2 has two values; suffixOr[7] restarts because i = n − 1.

**x ≥ c:** `1 1` / `1000000000 1000000000 1000000000 1` must print 1000000000: the single value is x itself, not x mod 1 = 0.

**Overflow:** `2 1` / `999999999 999999999 0 1000000000` has values 999999999 and (999999999² mod 10^9) = 1, so it must print 999999998. A JavaScript version that multiplies `Number`s prints 999999999 (the product 999999998000000001 needs 60 bits and is rounded), and a Java version with an `int` generator prints −647757824 on the official test `10000000 1` / `1000000000 1000000000 1000000000 998244353` instead of 860642281 (I ran both).

These are the outputs my programs printed (Java Approaches 1 and 2 and their JavaScript versions all printed the same):

| Input | Printed |
|---|---|
| `8 3` / `1 2 1 11` | `3` |
| `5 1` / `3 5 4 7` | `5` |
| `5 5` / `3 5 4 7` | `7` |
| `1 1` / `1000000000 1000000000 1000000000 1` | `1000000000` |
| `4 2` / `5 3 9 1` (c = 1: values 5 0 0 0) | `5` |
| `5 2` / `7 0 3 10` (a = 0: values 7 3 3 3 3) | `4` |
| `2 1` / `999999999 999999999 0 1000000000` | `999999998` |
| `100 20` / `3 7 1 997` (official) | `1023` |
| `10000000 1000` / `0 1 1 999983` (official) | `1000447` |
| `10000000 10000000` / `333333333 7 1 999999937` (official) | `1073741823` |
| `10000000 3` / `1000000000 1000000000 1000000000 998244353` (official) | `466742355` |
| `10000000 1` / `536870911 1 0 1000000000` (official) | `0` |

**Official tests:** every program on this page prints the expected answer on all 10 official CSES tests stored with this site (nine of them have n = 10^7), in Java and in JavaScript. The from-scratch alternative was run on the large ones only where it finishes in reasonable time: in Java for k ≤ 3, k = n and one k = 1,000 test (4.2 s), in JavaScript for k ≤ 4, k = n and the same k = 1,000 test (13.7 s). The page's test file adds 2,000 random small inputs checked against an independent `BigInteger` reference, and five more inputs at n = 10^7 checked against an independent method.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 3 min | Generator, x_1 not reduced, 64-bit product, values < 2^30, one number out |
| Brute force | 3 min | OR each window; cost n · k |
| Why rolling fails | 3 min | OR has no inverse; the `&~` counterexample |
| Bit counters | 4 min | Correct, O(30 n); say it is borderline at 10^7 |
| Blocks | 7 min | The "tail + head" picture, the two sweeps, both cases of the proof |
| Code | 10 min | Generator, suffix sweep, prefix sweep |
| Test | 5 min | Example, k = 1, k = n, short last block, overflow |
| Two stacks (if time) | 5 min | Same ORs, O(k) memory, streaming |

If stuck after the rolling update fails, draw the array, mark blocks of k, and draw three or four windows under it: each one crosses at most one block boundary.

## 9. Interviewer challenges

### About the idea

#### Why can't you update the OR in O(1) like a sum?

**What they are testing:** whether you know *why* the rolling trick works for sums, not just that it does.

**How to reason:** the rolling update needs a way to undo the leaving value's contribution. That is an inverse operation.

**What I say:** "Sum has subtraction and XOR is its own inverse, so the leaving value can be taken back out. OR only turns bits on and forgets how many values turned each bit on. With window 1, 3, 7, OR = 0111; when 1 leaves, bit 0 should stay on because 3 has it, but `OR & ~1` turns it off and gives 6 instead of 7. On official test 1 that mistake prints 577 instead of 1023."

**Nuance:** you can *make* OR invertible by keeping more state, which is exactly the per-bit counter approach: counts have subtraction. The same idea gives a sliding window AND (count the zeros per bit instead).

#### Why does a window touch at most two blocks?

**What they are testing:** the core of the correctness argument, including the boundary cases.

**How to reason:** blocks and windows have the same length k.

**What I say:** "If the window starts at s in block B, which ends at Bk + k − 1, the window ends at s + k − 1 ≤ Bk + 2k − 2, which is still inside block B + 1. If s is exactly Bk, the window is block B itself. So it is one tail plus one head, or one whole block. For the whole-block case both pieces equal the whole block, and OR-ing a value with itself changes nothing."

**Nuance:** that last step uses idempotency (y | y = y). For an operation like addition, Case 1 would count the block twice, and you would use only `suffix[s]` when s starts a block. The block layout works for any associative operation once that case is handled.

### About complexity and memory

#### Why not a sparse table? It answers any range OR in O(1).

**What they are testing:** whether you check memory before reaching for a heavy structure.

**How to reason:** a sparse table ([[a12-sparse-tables|sparse tables]]) stores, for every power of two 2^j ≤ n, the OR of every run of 2^j values. A window of length k is covered by two overlapping runs of length 2^p, where 2^p is the largest power of two ≤ k; overlap is fine because OR is idempotent.

**What I say:** "At n = 10^7 a full table has ⌊log₂ n⌋ + 1 = 24 levels of 10^7 `int`s, about 960 MB: over the 512 MB limit, and building it is 24 passes over the data. Since every query has the same length k, I only need the level p = ⌊log₂ k⌋, and that one level can be built in place in one array, doubling p times: O(n log k) time, O(n) memory. I measured that variant at 0.2 to 0.5 s; it works, but Approach 1 is simpler and O(n)."

**Nuance:** the sparse table wins when the queries have *different* lengths: many windows of varying size over the same array. Then the 2-stack queue and the blocks no longer apply directly, and O(1) per query after O(n log n) preprocessing is the standard answer, memory permitting.

#### The two-stack refill loop can take k steps. Why is it O(n)?

**What they are testing:** amortized analysis.

**How to reason:** follow one value through its life instead of one step through time.

**What I say:** "A single step can cost k, when it triggers a refill. But each value is moved by a refill exactly once in its life: it enters back once, moves to front once, leaves front once. So the total work of all refills is at most n moves, and the whole run is O(n). Per step that's O(1) on average, O(k) at worst."

**Nuance:** for a hard real-time system where one slow step is unacceptable, there are de-amortized versions that spread the refill over several steps. With a fixed k here, the refills are perfectly regular: one every k steps.

#### Does everything fit in an `int`? And in JavaScript?

**What they are testing:** overflow reasoning from the constraints, not by habit.

**How to reason:** bound each quantity separately.

**What I say:** "Values are at most 10^9 < 2^30, so ORs and the XOR are below 2^30: `int`. The product a · x_{i−1} is up to 10^18: `long` in Java. In JavaScript a `Number` is exact only up to 2^53 − 1 ≈ 9 · 10^15, so I compute the recurrence with `BigInt`, or by splitting x into two 15-bit halves so every partial product stays below 2^53. `BigInt` measured faster for me, about 0.3 s for 10^7 steps against 0.36 to 0.5 s for split versions."

**Nuance:** the official tests happen to use a = 1, a = 7 or a = 10^9, and for those the `Number` arithmetic is still exact: 10^9 = 2^9 · 1,953,125, so a · x is 2^9 times a number below 2^51, which a double stores exactly. So a `Number` version passes all ten official tests and is still wrong. The page's test `2 1` / `999999999 999999999 0 1000000000` catches it.

## 10. Follow-up questions the interviewer might ask

**"Now the AND of every window, or the GCD, or the minimum."**
All are associative and idempotent, so Approach 1 works unchanged with `&`, `gcd` or `min` in place of `|`. O(n) for AND and min, O(n log V) for GCD (V the largest value), because each gcd costs O(log V). For min and max, a monotonic deque ([[cses-sliding-window-minimum|Sliding Window Minimum]]) is the usual alternative.

**"The window size changes: find the shortest subarray whose OR is at least T."**
A larger window never has a smaller OR, so two pointers work: grow the right end, and while the OR is at least T, record the length and drop the left value. Dropping needs removal, so use the two-stack queue (or the per-bit counters). O(n) amortized. The hard practice exercise below is exactly this.

**"Answer q queries, each asking for the OR of an arbitrary range [l, r]."**
Ranges of different lengths: build a sparse table, O(n log n) time and memory, then O(1) per query; or a segment tree with O(n) memory and O(log n) per query. At n = 10^7 only the segment tree (or a sparse table over blocks) fits in memory.

**"The values arrive as a stream and you have 1 MB of memory."**
The two-stack queue needs 2k `int`s, so it fits if k is up to about 125,000. For larger k, the per-bit counters need only O(1) memory but must see each leaving value again; with a generator that is possible (a second generator k steps behind), with a true stream it is not, and some O(k) state is unavoidable for exact answers.

**"Print every window's OR instead of the XOR."**
The algorithm is the same; the cost moves to output: n − k + 1 numbers, up to 10^7 lines, so build the output in one buffer and write it once.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Rolling the OR like a sum.** `OR &= ~leaving` or `OR ^= leaving` look plausible and are wrong; the official 100-value test prints 577 or 625 instead of 1023 (verified).
- **Building a full sparse table at n = 10^7.** About 960 MB of `int`s, over the 512 MB limit.
- **Calling the bit-counter approach "O(n), done".** It is O(30 n), and at 10^7 that constant decided it: up to 1.95 s measured in Java.
- **Forgetting the whole-block case in the proof.** It is correct only because y | y = y; for a non-idempotent operation the same code double counts.

### Implementation mistakes

> [!MISTAKE] Multiplying in 32 bits (or in JavaScript `Number`s)
> a · x_{i−1} reaches 10^18. With `int` arithmetic in Java the official test `10000000 1` / `1000000000 1000000000 1000000000 998244353` prints −647757824 instead of 860642281. In JavaScript with plain `Number`s, `2 1` / `999999999 999999999 0 1000000000` prints 999999999 instead of 999999998 (both verified). Use `long` in Java and `BigInt` (or split multiplication) in JavaScript.

- **Reducing x_1 mod c.** On the official test above (x = 10^9 > c) the answer becomes 147609622 instead of 860642281 (verified).
- **Missing the short last block.** Without the `i == n − 1` restart, `suffixOr[n − 1]` reads `suffixOr[n]`, past the end of the array, whenever k does not divide n.
- **Off-by-one in the window start.** The window ending at e starts at e − k + 1, and the first complete window ends at e = k − 1.
- **Reading with `Scanner` or generating with `BigInteger` in Java.** Not needed for six input numbers, but `BigInteger` in the 10^7-step generator is many times slower than `long`.

## 12. Pattern recognition

**The pattern:** sliding window aggregation for an operation with no inverse. When the window's summary can be built by combining values (it is associative) but cannot be "un-combined", either keep enough state to make removal possible (counts per bit), or never remove: split into blocks of the window size and combine a suffix with a prefix, which is the same as a queue built from two stacks that store running aggregates.

**Signals in the problem statement:**

- A fixed-size window and an operation such as OR, AND, GCD, min or max.
- A huge n (10^6 to 10^7) where O(n log n) memory or time is too much.
- The sum or XOR version of the same problem exists and is "easy": the difference is the inverse.

**Related problems in this list:**

- [[cses-sliding-window-sum|Sliding Window Sum]]: the same generator and window; addition has an inverse, so a rolling update works.
- [[cses-sliding-window-xor|Sliding Window Xor]]: XOR is its own inverse; rolling works again.
- [[cses-sliding-window-minimum|Sliding Window Minimum]]: no inverse either; a monotonic deque or the same block technique.
- [[nc-sliding-window-maximum|Sliding Window Maximum]]: the LeetCode-style maximum version, usually solved with a monotonic deque.
- [[nc-implement-queue-using-stacks|Implement Queue using Stacks]]: the two-stack queue on its own, without aggregates.
- [[nc-min-stack|Min Stack]]: a stack whose entries store an aggregate of everything below them, the building block of Approach 2.
- [[cses-range-xor-queries|Range Xor Queries]]: ranges of any length with an invertible operation, answered with prefix XORs.

**Takeaway:** before rolling a window, ask whether the operation can be undone. If it cannot, combine a block suffix with a block prefix, or keep a queue of two aggregate stacks.

### Practice exercises

**Easy: window AND.** Given an int array `a` and a window size k (1 ≤ k ≤ n), return an array with the bitwise AND of every window of k consecutive elements, in order. For `a = [7, 6, 14, 12, 4]`, k = 2, the answer is `[6, 6, 12, 4]`.

> [!HINT] Hint
> AND is associative and idempotent, and it cannot be undone either. The block layout from Approach 1 carries over symbol for symbol.

```java title="Practice (easy): window AND with blocks"
static int[] windowAnds(int[] a, int k) {
    int n = a.length;
    int[] suffixAnd = new int[n];                // AND of a[i .. end of i's block]
    for (int i = n - 1; i >= 0; i--) {
        boolean lastOfBlock = i % k == k - 1 || i == n - 1;
        suffixAnd[i] = lastOfBlock ? a[i] : a[i] & suffixAnd[i + 1];
    }
    int[] result = new int[n - k + 1];
    int prefixAnd = 0;                           // AND of a[start of end's block .. end]
    for (int end = 0; end < n; end++) {
        prefixAnd = end % k == 0 ? a[end] : prefixAnd & a[end];
        if (end >= k - 1) result[end - k + 1] = suffixAnd[end - k + 1] & prefixAnd;
    }
    return result;
}
```

**Medium: largest window GCD.** Given positive `long` values and a window size k, return the largest GCD of any window of k consecutive values. For `[12, 18, 24, 9, 27]` and k = 2 the window GCDs are 6, 6, 3, 9, so the answer is 9.

> [!HINT] Hint
> gcd is associative, and gcd(y, y) = y. Replace `|` with a gcd function; the running time picks up a factor of O(log V) for each gcd.

```java title="Practice (medium): largest window GCD with blocks"
static long largestWindowGcd(long[] a, int k) {
    int n = a.length;
    long[] suffixGcd = new long[n];
    for (int i = n - 1; i >= 0; i--) {
        boolean lastOfBlock = i % k == k - 1 || i == n - 1;
        suffixGcd[i] = lastOfBlock ? a[i] : gcd(a[i], suffixGcd[i + 1]);
    }
    long best = 0;
    long prefixGcd = 0;
    for (int end = 0; end < n; end++) {
        prefixGcd = end % k == 0 ? a[end] : gcd(prefixGcd, a[end]);
        if (end >= k - 1) best = Math.max(best, gcd(suffixGcd[end - k + 1], prefixGcd));
    }
    return best;
}

static long gcd(long x, long y) {
    while (y != 0) {
        long t = x % y;
        x = y;
        y = t;
    }
    return x;
}
```

**Hard: shortest subarray with a large OR.** Given non-negative ints `a` and a target T, return the length of the shortest subarray whose OR is at least T, or −1 if none exists. For `[1, 2, 4, 1, 8]` and T = 12 the answer is 3 (`4, 1, 8` has OR 13); for `[1, 2]` and T = 4 it is −1.

> [!HINT] Hint
> Extending a subarray never lowers its OR, so the two-pointer pattern applies: move the right end forward, and while the window is good, record it and drop the left value. Dropping needs a removable OR, so keep the window as the two-stack queue of Approach 2. Each value is pushed, moved and popped once.

```java title="Practice (hard): shortest subarray with OR at least T"
static int shortestOrAtLeast(int[] a, int target) {
    int n = a.length;
    int[] back = new int[n];                     // values pushed since the last refill
    int backSize = 0;
    int backOr = 0;
    int[] frontOr = new int[n];                  // frontOr[t]: OR of front entry t and those below it
    int frontSize = 0;
    int best = Integer.MAX_VALUE;
    int left = 0;
    for (int right = 0; right < n; right++) {
        back[backSize++] = a[right];
        backOr |= a[right];
        // While the window a[left..right] is good, record it and drop its oldest value.
        while (left <= right && ((frontSize > 0 ? frontOr[frontSize - 1] : 0) | backOr) >= target) {
            best = Math.min(best, right - left + 1);
            if (frontSize == 0) {                // refill front from back, newest first
                int running = 0;
                for (int t = backSize - 1; t >= 0; t--) {
                    running |= back[t];
                    frontOr[frontSize++] = running;
                }
                backSize = 0;
                backOr = 0;
            }
            frontSize--;
            left++;
        }
    }
    return best == Integer.MAX_VALUE ? -1 : best;
}
```

All three solutions were checked against brute force on 20,000 random small inputs each.

## 13. 60-second revision card

**Key insight:** OR cannot be undone, so never remove: a window of length k is the tail of one block of k plus the head of the next, so OR(window) = suffixOr[s] | prefixOr[e].

**Invariant:** suffixOr[i] = OR of v[i .. end of i's block]; the running prefixOr = OR of v[start of e's block .. e]; window [s, e] with e = s + k − 1.

**Complexity:** O(n) time, two arrays (80 MB at 10^7). Two-stack queue: O(n) amortized, O(k) memory. Bit counters: O(30 n), O(1) memory, too slow here.

**Code skeleton:**

```java title="Sliding Window Or, blocks of size k"
import java.io.IOException;
import java.util.StringTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        StringTokenizer st = new StringTokenizer(new String(System.in.readAllBytes()));
        int n = Integer.parseInt(st.nextToken());
        int k = Integer.parseInt(st.nextToken());
        long x = Long.parseLong(st.nextToken());
        long a = Long.parseLong(st.nextToken());
        long b = Long.parseLong(st.nextToken());
        long c = Long.parseLong(st.nextToken());
        int[] v = new int[n];
        v[0] = (int) x;                                  // x_1 = x, not reduced
        for (int i = 1; i < n; i++) {
            x = (a * x + b) % c;                         // long: a * x <= 10^18
            v[i] = (int) x;
        }
        int[] suffixOr = new int[n];
        for (int i = n - 1; i >= 0; i--) {
            suffixOr[i] = (i % k == k - 1 || i == n - 1) ? v[i] : v[i] | suffixOr[i + 1];
        }
        int answer = 0;
        int prefixOr = 0;
        for (int e = 0; e < n; e++) {
            prefixOr = (e % k == 0) ? v[e] : prefixOr | v[e];
            if (e >= k - 1) answer ^= suffixOr[e - k + 1] | prefixOr;
        }
        System.out.println(answer);
    }
}
```

**Main traps:**

- `long` (or `BigInt`) for a · x; `int` is enough for values and ORs.
- x_1 is x, not x mod c.
- Restart the suffix at `i == n − 1` too (short last block).
- No rolling update: OR has no inverse.

**What to say in one breath:** "OR has no inverse, so I don't roll it. I cut the array into blocks of k; each window is a block tail plus the next block head, so with suffix ORs inside each block and a running prefix OR, each window costs one OR: O(n) time. The same ORs as a queue of two stacks use O(k) memory and work on a stream."
