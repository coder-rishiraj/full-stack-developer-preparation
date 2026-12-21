---
problemId: cses-sliding-window-sum
title: Sliding Window Sum
source: cses
sourceUrl: https://cses.fi/problemset/task/3220
difficulty: easy
patterns: [sliding-window, prefix-sum]
relatedLessons: [a2-sliding-window, a2-prefix-suffix, a1-java-syntax-competitive, a1-time-complexity, a14-brute-force-first, a13-xor-tricks]
companies: []
timeToSolve: 15
---

## 1. Problem restatement

You are given an array of n integers and a window size k. Slide a frame of exactly k consecutive elements from the left end to the right end, one position at a time: that is n − k + 1 positions. For each position, add up the k elements inside the frame. Print the bitwise xor of all those sums.

The array is not written in the input. Instead the input gives four numbers x, a, b, c, and the array is produced by a formula: the first element is x, and each next element is (a · previous + b) mod c. This keeps the input to two short lines even when n is ten million.

**Example 1** (the CSES example)

- Input: `8 5` on the first line, `3 7 1 11` on the second.
- The array: 3, then (7·3 + 1) mod 11 = 0, then (7·0 + 1) mod 11 = 1, then 8, 2, 4, 7, 6. So `[3, 0, 1, 8, 2, 4, 7, 6]`.
- The four windows of 5 are `[3,0,1,8,2]`, `[0,1,8,2,4]`, `[1,8,2,4,7]`, `[8,2,4,7,6]`, with sums 14, 15, 22, 27.
- Output: `12`, because 14 xor 15 xor 22 xor 27 = 12.

**Example 2** (an extra example: the CSES statement has only one)

- Input: `3 3` / `999999999 1 0 1000000000`.
- The array: 999999999, then (1·999999999 + 0) mod 10^9 = 999999999, and again 999999999.
- There is one window (k = n), with sum 2,999,999,997. The xor of a single number is that number.
- Output: `2999999997`.

**What the problem statement guarantees**

- 1 ≤ k ≤ n ≤ 10^7.
- 0 ≤ x, a, b ≤ 10^9 and 1 ≤ c ≤ 10^9.
- x_1 = x, and x_i = (a·x_{i−1} + b) mod c for i = 2, 3, …, n.
- Input: n and k on the first line; x, a, b, c on the second. Output: one integer, the xor of all window sums.
- Time limit: 1 second.

## 2. Practice first: try it before reading on

If you have not solved this yourself yet, stop here. The problem looks like a warm-up, and the main idea is short; the traps are in the sizes. Everything below this section stays hidden until you ask for it.

**How to practise**

1. Set a timer for 15 minutes.
2. Generate the array of Example 1 by hand and check that you get `[3, 0, 1, 8, 2, 4, 7, 6]`.
3. Write the most direct program, and estimate how many additions it does when n = 10^7 and k = 5 · 10^6.
4. Find a program whose work does not depend on k. Then ask how much memory it needs.
5. For every variable, write down the largest value it can hold, and pick its type.

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> Write two neighbouring windows one above the other. How many elements do they share? What is different between them?

> [!HINT] Hint 2: the kind of tool you need
> Either remember, for every position, the total of everything before it, so that any window is a difference of two totals; or keep one running total and update it as the frame moves, adding the element that enters and taking away the element that leaves.

> [!HINT] Hint 3: almost the whole plan
> Generate the values one by one into an `int` array. Keep `sum` (a `long`). At position i, add the new value; if i ≥ k, subtract the value at i − k; if i ≥ k − 1, xor `sum` into the answer (also a `long`). Compute the generator with `long` arithmetic, since a · x can reach 10^18.

**Check yourself before revealing the walkthrough**

- [ ] My program prints `12` for Example 1 and `2999999997` for Example 2
- [ ] Its work does not grow with k
- [ ] I know the largest possible window sum and the largest value of a · x + b, and my types hold both
- [ ] I know how much memory my program uses at n = 10^7
- [ ] My first value is x itself, not x mod c

## 3. Interview script: understand the problem (≈2 min)

Treat it as if an interviewer had posed it. The questions are about the generator, the sizes of the numbers, and what exactly gets printed.

**Me:** So I build the array from the generator, take every window of k consecutive elements, sum each one, and print the xor of the n − k + 1 sums. Not the sums themselves?

**Interviewer:** Only one number, the xor. Printing ten million sums would make the output the bottleneck.

**Me:** And the first element is x as given, even if x is bigger than c? The formula only applies mod c from the second element on.

**Interviewer:** Yes, x_1 = x exactly.

**Me:** Let me check with the example: 3, then 22 mod 11 = 0, then 1, 8, 57 mod 11 = 2, 15 mod 11 = 4, 29 mod 11 = 7, 50 mod 11 = 6. The window sums are 14, 15, 22, 27 and their xor is 12. That matches.

**Interviewer:** Good. What about sizes?

**Me:** n is up to 10^7, so even reading ten million numbers would take a while; that is why the input is generated. Every value is at most 10^9, which is below 2^30, so an `int` holds a value. But a · x_{i−1} can be 10^9 · 10^9 = 10^18, so the generator needs `long`; 10^18 + 10^9 is still below 2^63 ≈ 9.2 · 10^18. A window sum can be k · 10^9 = 10^16, so the sums and the answer are `long` too. Storing all values as `int` is 40 MB, which I'd like to keep in mind.

**Interviewer:** And the time?

**Me:** One second. Summing each window from scratch is (n − k + 1) · k additions, about 2.5 · 10^13 when k is half of n. That is far too slow, so I need something whose cost doesn't depend on k.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| 1 ≤ k ≤ n ≤ 10^7 | Only about O(n) work fits in one second; anything that multiplies by k is too slow when k is around n/2. Storing n values costs 40 MB as `int`, 80 MB as `long`. |
| 0 ≤ x, a, b ≤ 10^9, 1 ≤ c ≤ 10^9 | Every value is at most 10^9 < 2^30, so it fits in an `int`. a · x + b can reach about 10^18, so the generator must use `long`. |
| x_1 = x, x_i = (a·x_{i−1} + b) mod c | The values must be produced in order; position i depends on position i − 1. The first value is not reduced mod c. |
| Output: the xor of all window sums | One number to print. The sums themselves never need to be stored. |
| Time limit 1 s | The generator alone costs n multiplications and n remainders; the rest must be a small constant per element. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| Print only the xor of the sums | No output buffer; the whole answer is one `long`. |
| x_1 = x, not x mod c | The first value can be as large as 10^9 even when c is small; do not reduce it. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| The input is exactly two lines, as in the statement | I read two lines and split them into six tokens. |
| Memory for one `int` per element (40 MB) is acceptable | The statement I have gives only the time limit. I will also show a version that stores nothing. |

### Edge cases I will keep in mind

- k = 1: every element is its own window, so the answer is the xor of all values.
- k = n: a single window, so the answer is the total sum.
- c = 1: every value after the first is 0.
- x ≥ c: the first value is larger than every later one.
- Largest values: k = n = 10^7 with values near 10^9 gives a sum near 10^16, far past the `int` range.

## 4. Think out loud: from first idea to best solution

> "The direct method sums every window from scratch. Two windows next to each other share k − 1 elements, so almost all of that work repeats. The ladder: recompute each window; remember prefix totals so a window is one subtraction; keep one running total and adjust it by one element in, one out; then, to save memory, regenerate the element that leaves instead of storing it."

### Alternative: recompute every window

This rung is O(n·k), hours at the largest sizes, so it is not a numbered approach.

#### What I say out loud

> "Generate the array, then for each start position s add up v[s..s+k−1] and xor the sum into the answer. It's correct by definition, and it's my reference for testing."

#### Intuition

There are n − k + 1 windows and each is a plain sum of k numbers. Nothing to prove; the only question is the cost.

#### Algorithm

1. Generate v[0..n−1] with `long` arithmetic, storing each value as an `int`.
2. For s from 0 to n − k: `sum = v[s] + … + v[s+k−1]` (in a `long`), then `answer ^= sum`.
3. Print `answer`.

#### Why it is correct

- **Only valid answers:** each `sum` is the exact sum of one window, since it adds the k elements starting at s.
- **Cannot miss one:** s takes every value from 0 to n − k, so every window is summed exactly once, and xor does not depend on the order.

#### Dry run

Example 1: v = `[3, 0, 1, 8, 2, 4, 7, 6]`, k = 5.

| s | Window | sum | answer after (answer ^= sum) |
|---|---|---|---|
| 0 | 3, 0, 1, 8, 2 | 14 | 14 |
| 1 | 0, 1, 8, 2, 4 | 15 | 14 ^ 15 = 1 |
| 2 | 1, 8, 2, 4, 7 | 22 | 1 ^ 22 = 23 |
| 3 | 8, 2, 4, 7, 6 | 27 | 23 ^ 27 = 12 |

Prints `12`.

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
            v[i] = (int) x;                      // every value is at most 10^9: fits in an int
            x = (a * x + b) % c;                 // a * x can reach 10^18: needs long
        }
        long answer = 0;
        for (int s = 0; s + k <= n; s++) {
            answer ^= sumOf(v, s, k);
        }
        System.out.println(answer);
    }

    /** The sum of v[s..s+k-1], added from scratch. */
    static long sumOf(int[] v, int s, int k) {
        long sum = 0;                            // up to k * 10^9 = 10^16: needs long
        for (int j = s; j < s + k; j++) {
            sum += v[j];
        }
        return sum;
    }
}
```

#### Time complexity

**O(n + (n − k + 1)·k)**: n steps of the generator, then n − k + 1 windows of k additions each. The product (n − k + 1)·k is largest when k is about n/2: about 2.5 · 10^13 additions at n = 10^7. At k = 1 or k = n it is only about n, so this program is fast at the two extremes and hopeless in the middle. Measured: 1.9 s for the whole program at n = 10^5, k = 5 · 10^4 (2.5 · 10^9 additions; median of 5 runs, OpenJDK 17 on a laptop). The largest official test (n = 10^7, k = 5 · 10^6) is 10^4 times more work, so by extrapolation it would take hours; I did not run it.

#### Space complexity

**O(n)** auxiliary: the `int` array, 40 MB at n = 10^7.

#### The bridge to the next approach

> "The bottleneck is that each window is added up from nothing, though it shares k − 1 elements with the previous one. What would let me get any window's sum in one step? If I knew, for every position p, the total of everything before p, then a window is 'total before its end' minus 'total before its start'. That's a prefix sum."

### Approach 1: Prefix sums

#### What I say out loud

> "I'll store prefix[i] = v[0] + … + v[i−1], with prefix[0] = 0. The window starting at s is prefix[s+k] − prefix[s]. One subtraction per window."

#### Intuition

A running total of everything to the left of each position (this is called a prefix sum, see [[a2-prefix-suffix|prefix sums]]) turns every range sum into the difference of two totals: the total up to the end of the window minus the total before its start leaves exactly the window. The k additions per window are paid once, while building the totals, and shared by all windows.

#### Algorithm

1. `prefix = new long[n + 1]`, `prefix[0] = 0`.
2. For i from 0 to n − 1: `prefix[i+1] = prefix[i] + x`, then advance the generator.
3. For s from 0 to n − k: `answer ^= prefix[s+k] − prefix[s]`.
4. Print `answer`.

#### Why it is correct

- **Invariant of the array:** prefix[i] is the sum of the first i values, since each entry adds exactly one new value to the previous one.
- **Each window:** prefix[s+k] − prefix[s] = (v[0] + … + v[s+k−1]) − (v[0] + … + v[s−1]) = v[s] + … + v[s+k−1].
- **Coverage:** s takes every start from 0 to n − k, exactly as in the direct method.

#### Dry run

Example 1, k = 5.

| i | 0 | 1 | 2 | 3 | 4 | 5 | 6 | 7 | 8 |
|---|---|---|---|---|---|---|---|---|---|
| v[i] | 3 | 0 | 1 | 8 | 2 | 4 | 7 | 6 | |
| prefix[i] | 0 | 3 | 3 | 4 | 12 | 14 | 18 | 25 | 31 |

| s | prefix[s+5] − prefix[s] | answer after |
|---|---|---|
| 0 | 14 − 0 = 14 | 14 |
| 1 | 18 − 3 = 15 | 1 |
| 2 | 25 − 3 = 22 | 23 |
| 3 | 31 − 4 = 27 | 12 |

Prints `12`.

#### Java code

```java title="Approach 1: prefix sums"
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

        long[] prefix = new long[n + 1];         // prefix[i] = sum of the first i values
        for (int i = 0; i < n; i++) {
            prefix[i + 1] = prefix[i] + x;
            x = (a * x + b) % c;
        }
        long answer = 0;
        for (int s = 0; s + k <= n; s++) {
            answer ^= prefix[s + k] - prefix[s];  // the sum of v[s..s+k-1]
        }
        System.out.println(answer);
    }
}
```

#### Time complexity

**O(n)**: one loop of n generator steps and additions, then n − k + 1 subtractions. About 3 · 10^7 simple operations at n = 10^7, independent of k. Measured 0.16–0.23 s for the whole program at n = 10^7 (k = 1, k = 5 · 10^6 and k = n; median of 5 runs, including JVM start-up).

#### Space complexity

**O(n)**: n + 1 `long`s, 80 MB at n = 10^7. A `long` is needed, since prefix totals reach 10^16.

#### The bridge to the next approach

> "That's linear, but I store ten million 64-bit totals, and I only ever look at two of them per window, which move right in lockstep. I don't need random access to any range; the windows come in order. So instead of keeping every total, keep one: the current window's sum. When the frame moves, one element enters and one leaves."

### Approach 2: Running window sum (recommended)

#### What I say out loud

> "Keep `sum`, the sum of the current window. Moving right adds the new element and subtracts the one that fell off the left end, which is the element k positions back. I store the values as `int` so I can look k back. Once the first window is complete, xor `sum` into the answer after every step."

#### Intuition

Neighbouring windows differ in exactly two elements: the one that enters on the right and the one that leaves on the left. Addition can be undone by subtraction, so the old sum can be repaired into the new one in two operations, whatever k is. This is the fixed-size [[a2-sliding-window|sliding window]].

```text
window at i = 4:   [3  0  1  8  2] 4  7  6      sum = 14
window at i = 5:    3 [0  1  8  2  4] 7  6      sum = 14 + 4 - 3 = 15
                    ^ leaves      ^ enters
```

#### Algorithm

1. `v = new int[n]`, `sum = 0`, `answer = 0`.
2. For i from 0 to n − 1:
   - `v[i] = x`, advance the generator.
   - `sum += v[i]`.
   - If i ≥ k: `sum −= v[i − k]` (that element has left the window).
   - If i ≥ k − 1: `answer ^= sum` (a full window ends at i).
3. Print `answer`.

#### Why it is correct

**Invariant:** after step i, `sum` is the sum of the last min(i + 1, k) values, that is v[max(0, i−k+1)..i].

- **Before the window is full** (i < k): nothing is subtracted, so `sum` is v[0] + … + v[i].
- **After it is full** (i ≥ k): the previous `sum` covered v[i−k..i−1]; adding v[i] and subtracting v[i−k] leaves v[i−k+1..i], which is exactly k elements.
- **Each window is xored once:** for i from k − 1 to n − 1, `sum` is the window ending at i; these are the n − k + 1 windows, each once.

#### Dry run

Example 1, k = 5. (Taken from running the code with a print in the loop.)

| i | v[i] enters | leaves (v[i−5]) | sum | Full window? | answer |
|---|---|---|---|---|---|
| 0 | 3 | none (i < 5) | 3 | no | 0 |
| 1 | 0 | none | 3 | no | 0 |
| 2 | 1 | none | 4 | no | 0 |
| 3 | 8 | none | 12 | no | 0 |
| 4 | 2 | none | 14 | yes, i = k − 1 | 14 |
| 5 | 4 | 3 | 15 | yes | 14 ^ 15 = 1 |
| 6 | 7 | 0 | 22 | yes | 1 ^ 22 = 23 |
| 7 | 6 | 1 | 27 | yes | 23 ^ 27 = 12 |

Prints `12`.

#### Java code

```java title="Approach 2: running window sum (recommended)"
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

        int[] v = new int[n];                    // kept so the leaving element can be read k steps later
        long sum = 0, answer = 0;
        for (int i = 0; i < n; i++) {
            v[i] = (int) x;
            x = (a * x + b) % c;
            sum += v[i];                         // v[i] enters the window
            if (i >= k) sum -= v[i - k];         // v[i-k] leaves it
            if (i >= k - 1) answer ^= sum;       // a full window ends at i
        }
        System.out.println(answer);
    }
}
```

#### Time complexity

**O(n)**: one loop of n iterations, each a generator step plus at most one addition, one subtraction and one xor. Measured 0.16–0.20 s for the whole program at n = 10^7 (k = 1, k = 5 · 10^6, k = n; median of 5 runs, OpenJDK 17, including JVM start-up). The generator's `%` on `long` is the most expensive operation in the loop.

#### Space complexity

**O(n)**: one `int` per value, 40 MB at n = 10^7, half of Approach 1.

#### The bridge to the next approach

> "The only reason I store the array is to read v[i − k] when it leaves. But I don't need to remember it: the generator is deterministic. A second copy of the generator, started at x and advanced only once the window is full, produces exactly the element that is leaving, in order. That removes the array."

### Approach 3: Two generators, no array

#### What I say out loud

> "Run two copies of the generator. `lead` produces the value entering the window. `trail` starts at x too, but only steps once i ≥ k; at that moment it holds v[i − k], the value leaving. Same running sum, O(1) memory."

#### Intuition

The values that leave the window are the same sequence as the values that enter it, delayed by k steps. A sequence that can be generated can be generated twice, so the "memory" of the last k values can be replaced by a second generator that runs k steps behind.

```text
lead :  3  0  1  8  2  4  7  6      (enters at i = 0, 1, 2, ...)
trail:                 3  0  1      (leaves at i = 5, 6, 7: the lead sequence delayed by k = 5)
```

#### Algorithm

1. `lead = x`, `trail = x`, `sum = 0`, `answer = 0`.
2. For i from 0 to n − 1:
   - `sum += lead`, then advance `lead`.
   - If i ≥ k: `sum −= trail`, then advance `trail`.
   - If i ≥ k − 1: `answer ^= sum`.
3. Print `answer`.

#### Why it is correct

**Invariant:** at the start of iteration i, `lead` is v[i], and, when i ≥ k, `trail` is v[i − k].

- `lead` starts at v[0] and advances once per iteration, so it is v[i] at iteration i.
- `trail` starts at v[0] and advances only in iterations k, k + 1, …; at iteration i ≥ k it has advanced i − k times, so it is v[i − k].

With this, the loop does the same additions and subtractions as Approach 2, so the same invariant for `sum` holds.

#### Dry run

Example 1, k = 5 (from running the code with a print in the loop).

| i | lead adds | trail subtracts | sum | trail after | answer |
|---|---|---|---|---|---|
| 0 | 3 | no (i < 5) | 3 | 3 | 0 |
| 1 | 0 | no | 3 | 3 | 0 |
| 2 | 1 | no | 4 | 3 | 0 |
| 3 | 8 | no | 12 | 3 | 0 |
| 4 | 2 | no | 14 | 3 | 14 |
| 5 | 4 | 3 | 15 | 0 | 1 |
| 6 | 7 | 0 | 22 | 1 | 23 |
| 7 | 6 | 1 | 27 | 8 | 12 |

Prints `12`.

#### Java code

```java title="Approach 3: two generators, no array"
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

        long lead = x, trail = x;                // lead = v[i]; trail = v[i - k] once i >= k
        long sum = 0, answer = 0;
        for (int i = 0; i < n; i++) {
            sum += lead;
            lead = (a * lead + b) % c;
            if (i >= k) {
                sum -= trail;
                trail = (a * trail + b) % c;
            }
            if (i >= k - 1) answer ^= sum;
        }
        System.out.println(answer);
    }
}
```

#### Time complexity

**O(n)**: n iterations, each with one or two generator steps (two once i ≥ k), so at most 2n multiplications and remainders. Measured 0.14–0.15 s for the whole program at n = 10^7 (same three inputs and method as above). Doing up to twice the generator work did not make it slower here than Approach 2, which writes and reads a 40 MB array; that is a measurement on one machine, not a rule.

#### Space complexity

**O(1)**: a handful of `long` variables.

## 5. Comparison table

n is the number of elements, k the window size.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| Alt. Recompute every window | O(n·k) | O((n − k + 1)·k), about 2.5 · 10^13 at n = 10^7, k = n/2 | O(n) `int` (40 MB) |
| 1. Prefix sums | O(n) | O(n) | O(n) `long` (80 MB) |
| 2. Running window sum | O(n) | O(n) | O(n) `int` (40 MB) |
| 3. Two generators | O(n) | O(n) | O(1) |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| Alt. Recompute | Correct by definition | Hopeless when k is near n/2 | As a test reference only |
| 1. Prefix sums | Answers any range sum, not only windows of size k | Twice the memory of Approach 2 | When the queries are arbitrary ranges, not a sliding frame |
| 2. Running sum | The standard fixed-window pattern; short; works on any input array | Stores the array | The default answer, and what to write first in an interview |
| 3. Two generators | No memory at all | Only works because the input can be regenerated | When the input is a generator and memory is tight |

## 6. Which solution to give, and when to stop optimizing

**The solution I recommend:** Approach 2, the running window sum. It is the pattern every fixed-window problem uses, it is O(n), and its correctness fits in one sentence. Mention Approach 3 as the memory refinement: it is equally short and needs no array, but it depends on this problem's generator, and an interviewer will mostly want to see that you know the general pattern.

**Is it optimal?** The usual argument ("a correct algorithm must read every input value") does not apply directly, because the input is only six numbers. The values are defined one after another by the recurrence, and I know of no shortcut that produces the window sums of a general modular recurrence without generating the values, so O(n), one pass over the sequence, is the natural target. I would not claim a proven lower bound. Approaches 1 to 3 reach O(n) with a small constant, and the generator itself is most of their cost.

**Where to stop:** after Approach 2 or 3. All three linear programs run in well under the time limit, dominated by the generator itself. There is nothing to gain from more cleverness.

## 7. Interview script: code it and test it

### What I say while coding

> "Generator in `long`: a · x can be 10^18. I store the value as `int`, since it's at most 10^9."

> "`sum` and `answer` are `long`: a window can sum to 10^16."

> "Two conditions, two different thresholds: subtract when i ≥ k, because that's when an element first leaves; xor when i ≥ k − 1, because that's when the first window is complete."

> "Input is two lines; I join them and tokenize. There's no big input to read, so the cost is all in the loop."

### Testing out loud

**Example 1 (normal case):** the trace in section 4 gives sums 14, 15, 22, 27 and prints `12`.

**k = 1:** every iteration with i ≥ 1 adds v[i] and subtracts v[i − 1], so `sum` is v[i], and the answer is the xor of all values. On `8 1` / `3 7 1 11`: 3 ^ 0 ^ 1 ^ 8 ^ 2 ^ 4 ^ 7 ^ 6 = 13. The program prints `13`.

**k = n:** nothing is ever subtracted, and only i = n − 1 xors: the answer is the total. On Example 1 with k = 8: 3 + 0 + 1 + 8 + 2 + 4 + 7 + 6 = 31; the program prints `31`.

**c = 1:** `4 2` / `5 3 9 1` gives values 5, 0, 0, 0; windows 5, 0, 0; answer 5 ^ 0 ^ 0 = 5. Printed `5`.

**x ≥ c:** `1 1` / `5 1 0 3`: a single value, 5 (not 5 mod 3 = 2). Printed `5`.

**Overflow (Example 2):** `3 3` / `999999999 1 0 1000000000`: the sum 2,999,999,997 is above 2^31 − 1 ≈ 2.147 · 10^9; with a `long` the program prints `2999999997`.

**Official tests:** all four programs on this page print the expected output on the 3 official CSES tests stored with this site, run on a real JVM; the recompute-every-window alternative was run only on the two small ones (its run on the n = 10^7, k = 5 · 10^6 test would take hours). The tests for this page add k = 1 and k = n at n = 10^7 with the largest values.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 2 min | The generator (x_1 not reduced), the output is one xor, the value sizes and types |
| Ladder | 2 min | Recompute → prefix sums → running sum, with costs; mention the two generators |
| Code | 4 min | Generator, the two thresholds, `long` everywhere it matters |
| Test | 3 min | Example, k = 1, k = n, overflow |

If stuck, write two neighbouring windows under each other and circle what changed.

## 9. Interviewer challenges

### About the types and the operation

#### Why is `sum` a `long` and the array an `int[]`?

**What they are testing:** whether you sized every variable from the limits.

**How to reason:** take the largest value each variable can reach.

**What I say:** "A value is at most 10^9, below 2^31 − 1, so `int` is enough and halves the memory. A window sum can be 10^7 · 10^9 = 10^16, so it needs `long`. The generator's a · x can be 10^18, which also needs `long`; 10^18 + 10^9 is still below 9.2 · 10^18. With an `int` sum, Example 2 prints `-1294967299` instead of `2999999997`; I checked."

**Nuance:** in Java, `int` arithmetic wraps around silently; there is no exception. That is why overflow bugs pass small tests.

#### Your answer xors sums. Could you also xor-combine first and sum later, or something cheaper?

**What they are testing:** whether you understand that xor and + do not mix.

**How to reason:** is xor of sums equal to anything simpler?

**What I say:** "No. Xor is not linear over addition, so I can't push it inside the sums: 1 + 1 = 2 but 1 xor 1 = 0. The sums have to be formed one by one; the xor only combines them at the end. The CSES problem uses the xor only to keep the output to one number."

**Nuance:** if the operation inside the window were xor too, the whole thing collapses, because then each value's contribution only depends on how many windows contain it. That is [[cses-sliding-window-xor|Sliding Window Xor]].

### About memory

#### Can you do it without the array?

**What they are testing:** whether you see that the generator is replayable.

**How to reason:** what do I need from the past? Only v[i − k], and those come in generator order.

**What I say:** "Yes: a second generator k steps behind produces each leaving value at the right moment. That's Approach 3, O(1) memory. It costs a second multiply and remainder per step, which measured no slower here."

**Nuance:** this works because the input is a formula. For a real input stream, keeping the last k values in a circular buffer of size k is the general O(k) solution.

## 10. Follow-up questions the interviewer might ask

**"The values come from a stream and you must output each window's sum as soon as it is complete, using little memory."**
Keep a circular buffer of the last k values and the running sum: O(1) time per value, O(k) memory.

**"Answer q arbitrary range sums, not only windows of size k."**
Prefix sums (Approach 1): O(n) to build, O(1) per query. That is [[cses-static-range-sum-queries|Static Range Sum Queries]].

**"Instead of the sum, the minimum of each window."**
The minimum cannot be undone like a sum, since removing an element does not tell you the new minimum. A monotonic deque gives O(n) in total: [[cses-sliding-window-minimum|Sliding Window Minimum]] and [[nc-sliding-window-maximum|Sliding Window Maximum]].

**"The window size is not fixed: find the shortest window whose sum is at least a target (values positive)."**
A variable-size window with two pointers, O(n): [[nc-minimum-size-subarray-sum|Minimum Size Subarray Sum]].

**"Count subarrays of any length with sum exactly x."**
With positive values, two pointers: [[cses-subarray-sums-i|Subarray Sums I]]. With negative values, prefix sums and a hash map: [[cses-subarray-sums-ii|Subarray Sums II]].

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Underestimating the brute force because k is "only a parameter".** The cost is (n − k + 1)·k, small at k = 1 and k = n but about 2.5 · 10^13 at k = n/2. Testing only k = 1 hides it.
- **Thinking xor of sums can be simplified.** Xor and addition do not distribute over each other; each sum has to be computed.
- **Assuming the first value is reduced mod c.** The statement says x_1 = x. Reducing it changes the answer: `1 1` / `5 1 0 3` prints `2` instead of `5` (verified).

### Implementation mistakes

> [!MISTAKE] Generator arithmetic in `int`
> With `int a, x, b, c`, the product a · x overflows before the `%`. On `3 3` / `1000000000 1000000000 0 999999937` the correct output is `1000254016`; the `int` version prints `48618945` (verified). Read a, b, c, x as `long`.

- **An `int` window sum.** Example 2 prints `-1294967299` instead of `2999999997` (verified).
- **One threshold for both conditions.** Xoring only when i ≥ k skips the first window: Example 1 prints `2` (15 ^ 22 ^ 27) instead of `12` (verified).
- **Printing every sum.** Ten million lines is both wrong (the statement asks for one number) and slow.

## 12. Pattern recognition

**The pattern:** a fixed-size sliding window over an operation that can be undone. When the operation has an inverse (addition has subtraction, xor is its own inverse), the new window's result is the old result plus the entering element minus the leaving one: O(1) per step.

**Signals in the problem statement:**

- "Each window of k elements, from left to right."
- An aggregate (sum, count, xor) that can be undone.
- n so large that only O(n) fits, and k as large as n.

**Related problems in this list:**

- [[cses-sliding-window-xor|Sliding Window Xor]]: the same window with xor, which is its own inverse.
- [[cses-sliding-window-or|Sliding Window Or]]: the same window with an operation that cannot be undone, which needs a different trick.
- [[cses-sliding-window-minimum|Sliding Window Minimum]]: another operation without an inverse, solved with a monotonic deque.
- [[cses-static-range-sum-queries|Static Range Sum Queries]]: prefix sums for arbitrary ranges.
- [[nc-minimum-size-subarray-sum|Minimum Size Subarray Sum]]: a window whose size changes.

**Takeaway:** for a fixed window, ask first "can I undo the operation?". If yes, a running total with one add and one remove per step is the whole solution.

## 13. 60-second revision card

**Key insight:** consecutive windows share k − 1 elements; add the one that enters, subtract the one that leaves.

**Invariant:** after step i, `sum` = v[max(0, i−k+1)..i].

**Complexity:** O(n) time; O(n) `int` memory, or O(1) with a second generator k steps behind.

**Code skeleton:**

```java title="Sliding Window Sum, running sum"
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
        long sum = 0, answer = 0;
        for (int i = 0; i < n; i++) {
            v[i] = (int) x;
            x = (a * x + b) % c;
            sum += v[i];
            if (i >= k) sum -= v[i - k];
            if (i >= k - 1) answer ^= sum;
        }
        System.out.println(answer);
    }
}
```

**Main traps:**

- Generator in `long` (a · x up to 10^18); `sum` and `answer` in `long` (up to 10^16).
- Subtract when i ≥ k, xor when i ≥ k − 1.
- x_1 = x, not x mod c.

**What to say in one breath:** "Neighbouring windows differ by one element in and one out, and a sum can be undone, so I keep a running sum: add v[i], subtract v[i − k] once i ≥ k, xor the sum into the answer once i ≥ k − 1. O(n) time; the values fit in an `int` array, the sums need `long`; and since the input is a generator, a second generator k steps behind removes the array entirely."
