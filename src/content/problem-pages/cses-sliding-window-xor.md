---
problemId: cses-sliding-window-xor
title: Sliding Window Xor
source: cses
sourceUrl: https://cses.fi/problemset/task/3426
difficulty: easy
patterns: [sliding-window, prefix-sum, bit-manipulation]
relatedLessons: [a2-sliding-window, a13-xor-tricks, a13-and-or-xor, a2-prefix-suffix, a1-java-syntax-competitive, a14-brute-force-first]
companies: []
timeToSolve: 15
---

## 1. Problem restatement

You are given an array of n integers and a window size k. Slide a frame of exactly k consecutive elements from the left end to the right end, one position at a time: n − k + 1 positions in all. For each position, take the bitwise xor of the k elements inside the frame. Print the xor of all those window results.

The array is not in the input. The input gives four numbers x, a, b, c: the first element is x, and each next element is (a · previous + b) mod c. That keeps the input tiny even when n is ten million.

**Example 1** (the CSES example)

- Input: `8 5` / `3 7 1 11`.
- The array: `[3, 0, 1, 8, 2, 4, 7, 6]` (3, then (7·3 + 1) mod 11 = 0, then 1, and so on).
- The windows `[3,0,1,8,2]`, `[0,1,8,2,4]`, `[1,8,2,4,7]`, `[8,2,4,7,6]` have xors 8, 15, 8 and 15.
- Output: `0`, since 8 xor 15 xor 8 xor 15 = 0 (each value appears twice and cancels).

**Example 2** (an extra example)

- Input: `5 2` / `1 1 1 1000`.
- The array: 1, then (1·1 + 1) mod 1000 = 2, then 3, 4, 5. So `[1, 2, 3, 4, 5]`.
- The windows of 2 have xors 1^2 = 3, 2^3 = 1, 3^4 = 7, 4^5 = 1.
- Output: `4`, since 3 ^ 1 ^ 7 ^ 1 = 4.

**What the problem statement guarantees**

- 1 ≤ k ≤ n ≤ 10^7.
- 0 ≤ x, a, b ≤ 10^9 and 1 ≤ c ≤ 10^9.
- x_1 = x, and x_i = (a·x_{i−1} + b) mod c for i = 2, 3, …, n.
- Input: n and k on the first line, x, a, b, c on the second. Output: one integer.
- Time limit: 1 second.

## 2. Practice first: try it before reading on

If you have not solved this yourself yet, stop here. Everything below this section stays hidden until you ask for it.

**How to practise**

1. Set a timer for 15 minutes.
2. Generate Example 2's array and its window results by hand.
3. Write the direct program and estimate its work at n = 10^7, k = 5 · 10^6.
4. Find a program whose work does not depend on k. Then look for one that does not store the array.
5. Say, for each variable, the largest value it can hold.

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> Two neighbouring windows share all but two elements. What happens to a xor if you xor the same number into it twice?

> [!HINT] Hint 2: the kind of tool you need
> Keep one value for the current window and repair it as the frame moves: one element enters, one leaves. For a sum you would subtract the leaving element. What undoes a xor?

> [!HINT] Hint 3: almost the whole plan
> Generate the values into an `int` array. Keep `window`. At position i, `window ^= v[i]`; if i ≥ k, `window ^= v[i − k]`; if i ≥ k − 1, `answer ^= window`. Use `long` for the generator, since a · x can reach 10^18. For a version without the array: count how many windows contain each position, and ask what only the parity of that count means for the final xor.

**Check yourself before revealing the walkthrough**

- [ ] My program prints `0` for Example 1 and `4` for Example 2
- [ ] Its work does not grow with k
- [ ] I can say why xoring the leaving element removes it from the window
- [ ] My generator uses `long`, and my first value is x itself, not x mod c

## 3. Interview script: understand the problem (≈2 min)

**Me:** So: generate n values, take every window of k consecutive values, compute each window's xor, and print the xor of those n − k + 1 results. One number out.

**Interviewer:** Right.

**Me:** The first value is x itself, even if x ≥ c?

**Interviewer:** Yes, x_1 = x.

**Me:** Let me check Example 1. The array is 3, 0, 1, 8, 2, 4, 7, 6. The first window 3, 0, 1, 8, 2: 3 ^ 0 = 3, ^ 1 = 2, ^ 8 = 10, ^ 2 = 8. The windows give 8, 15, 8, 15, and those cancel in pairs to 0. Matches.

**Interviewer:** And sizes?

**Me:** n up to 10^7 and one second, so I want O(n) with a small constant. Every value is at most 10^9, below 2^30, so values fit in an `int`, and a xor of values below 2^30 is also below 2^30: the window results and the answer fit in an `int`. The generator is the place to be careful: a · x can be 10^18, so it needs `long`. Recomputing every window is (n − k + 1)·k, about 2.5 · 10^13 at k = n/2, which is far too much.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| 1 ≤ k ≤ n ≤ 10^7 | O(n) fits; anything multiplied by k does not when k is near n/2. An `int` array of n values is 40 MB. |
| 0 ≤ x, a, b ≤ 10^9, 1 ≤ c ≤ 10^9 | Values are at most 10^9 < 2^30, so values and every xor of values fit in an `int`. a · x + b can be about 10^18: the generator needs `long`. |
| x_1 = x, x_i = (a·x_{i−1} + b) mod c | Values come in order, each from the previous. The first is not reduced. |
| Output: the xor of all window xors | One number. Individual window results never need storing. |
| Time limit 1 s | The generator's multiply and remainder per element are most of the cost. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| Print one number, the xor of the window results | No output buffer needed. |
| x_1 = x, not reduced mod c | The first value may exceed c. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| The input is exactly two lines | I read two lines and split them into six tokens. |
| 40 MB for an `int` array is acceptable | The statement I have gives only the time limit; the last approach stores nothing anyway. |

### Edge cases I will keep in mind

- k = 1: every element is a window; the answer is the xor of all values.
- k = n: one window; the answer is again the xor of all values.
- c = 1: every value after the first is 0.
- x ≥ c: the first value is larger than the rest.
- Windows that cancel: as in Example 1, the answer can be 0 even though no window is 0.

## 4. Think out loud: from first idea to best solution

> "The direct method computes every window from scratch, and neighbouring windows share k − 1 elements, so almost everything repeats. The ladder: recompute each window; precompute prefix xors so a window is one xor of two of them; keep one running xor and repair it with one xor in and one xor out; then notice the final answer only depends on how many windows contain each element, which removes the array."

### Alternative: recompute every window

This rung is O(n·k), hours at the largest sizes, so it is not a numbered approach.

#### What I say out loud

> "Generate the array, xor each window's k elements from scratch, and xor the result into the answer. Correct by definition; my test reference."

#### Intuition

Each window result is a plain xor of k numbers. The only issue is how many windows there are and how long each takes.

#### Algorithm

1. Generate v[0..n−1] (generator in `long`, values stored as `int`).
2. For s from 0 to n − k: `answer ^= v[s] ^ … ^ v[s+k−1]`.
3. Print `answer`.

#### Why it is correct

- **Only valid answers:** each inner loop xors exactly the k elements of the window starting at s.
- **Cannot miss one:** s takes every start from 0 to n − k once. Xor is associative and commutative, so the order of combining does not matter.

#### Dry run

Example 1: v = `[3, 0, 1, 8, 2, 4, 7, 6]`, k = 5.

| s | Window | Window xor | answer after |
|---|---|---|---|
| 0 | 3, 0, 1, 8, 2 | 8 | 8 |
| 1 | 0, 1, 8, 2, 4 | 15 | 8 ^ 15 = 7 |
| 2 | 1, 8, 2, 4, 7 | 8 | 7 ^ 8 = 15 |
| 3 | 8, 2, 4, 7, 6 | 15 | 15 ^ 15 = 0 |

Prints `0`.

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
            answer ^= xorOf(v, s, k);
        }
        System.out.println(answer);
    }

    /** The xor of v[s..s+k-1], computed from scratch. */
    static int xorOf(int[] v, int s, int k) {
        int result = 0;
        for (int j = s; j < s + k; j++) {
            result ^= v[j];
        }
        return result;
    }
}
```

#### Time complexity

**O(n + (n − k + 1)·k)**: the generator, then n − k + 1 windows of k xors each. The product peaks near k = n/2 at about 2.5 · 10^13 operations for n = 10^7; at k = 1 or k = n it is only about n. Measured 0.9 s for the whole program at n = 10^5, k = 5 · 10^4 (2.5 · 10^9 xors; median of 5 runs, OpenJDK 17 on a laptop). The largest official test (n = 10^7, k = 5 · 10^6) is 10^4 times more work: hours by extrapolation. I did not run it.

#### Space complexity

**O(n)**: the `int` array, 40 MB at n = 10^7.

#### The bridge to the next approach

> "Every window is rebuilt from nothing. For sums I'd use prefix sums: the total before the end minus the total before the start. Does xor have a 'minus'? Yes: xor undoes itself, because y ^ y = 0. So the xor of everything before the end, xored with the xor of everything before the start, leaves exactly the window."

### Approach 1: Prefix xors

#### What I say out loud

> "prefix[i] is the xor of the first i values, prefix[0] = 0. The window starting at s is prefix[s+k] ^ prefix[s], because the first s values appear in both and cancel."

#### Intuition

A running xor of everything to the left of each position (a prefix xor, the xor version of a [[a2-prefix-suffix|prefix sum]]) works for the same reason prefix sums do, with xor as its own inverse: anything xored twice disappears ([[a13-xor-tricks|xor tricks]]). The shared part before the window is xored in twice and vanishes.

#### Algorithm

1. `prefix = new int[n + 1]`.
2. For i from 0 to n − 1: `prefix[i+1] = prefix[i] ^ x`, then advance the generator.
3. For s from 0 to n − k: `answer ^= prefix[s+k] ^ prefix[s]`.
4. Print `answer`.

#### Why it is correct

- **The array:** prefix[i] = v[0] ^ … ^ v[i−1], since each entry xors one new value into the previous one.
- **Each window:** prefix[s+k] ^ prefix[s] = (v[0] ^ … ^ v[s−1]) ^ (v[s] ^ … ^ v[s+k−1]) ^ (v[0] ^ … ^ v[s−1]). Xor is associative and commutative, and y ^ y = 0, so the two copies of v[0..s−1] cancel and the window is left.
- **Coverage:** every start s from 0 to n − k is used once.

#### Dry run

Example 1, k = 5.

| i | 0 | 1 | 2 | 3 | 4 | 5 | 6 | 7 | 8 |
|---|---|---|---|---|---|---|---|---|---|
| v[i] | 3 | 0 | 1 | 8 | 2 | 4 | 7 | 6 | |
| prefix[i] | 0 | 3 | 3 | 2 | 10 | 8 | 12 | 11 | 13 |

| s | prefix[s+5] ^ prefix[s] | answer after |
|---|---|---|
| 0 | 8 ^ 0 = 8 | 8 |
| 1 | 12 ^ 3 = 15 | 7 |
| 2 | 11 ^ 3 = 8 | 15 |
| 3 | 13 ^ 2 = 15 | 0 |

Prints `0`.

#### Java code

```java title="Approach 1: prefix xors"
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

        int[] prefix = new int[n + 1];           // prefix[i] = xor of the first i values
        for (int i = 0; i < n; i++) {
            prefix[i + 1] = prefix[i] ^ (int) x;
            x = (a * x + b) % c;
        }
        int answer = 0;
        for (int s = 0; s + k <= n; s++) {
            answer ^= prefix[s + k] ^ prefix[s];  // the xor of v[s..s+k-1]
        }
        System.out.println(answer);
    }
}
```

#### Time complexity

**O(n)**: n generator steps and xors, then n − k + 1 xors. Measured 0.14–0.25 s for the whole program at n = 10^7 (k = 1, k = 5 · 10^6, k = n; median of 5 runs, including JVM start-up).

#### Space complexity

**O(n)**: n + 1 `int`s, 40 MB at n = 10^7. Unlike prefix sums, prefix xors stay below 2^30, so `int` is enough.

#### The bridge to the next approach

> "I store n + 1 prefixes but only ever use two of them at a time, and they move right in step. The windows come in order, so one running value is enough: xor in the element that enters, and xor in the element that leaves to cancel it."

### Approach 2: Running window xor (recommended)

#### What I say out loud

> "Keep `window`, the xor of the current window. Moving right, xor in v[i]; and once i ≥ k, xor in v[i − k] as well, which removes it because it was already in. Once the first window is complete, xor `window` into the answer each step."

#### Intuition

For a sum, the leaving element is removed by subtraction. For xor, the inverse of "xor with y" is "xor with y" again, so the same operation both adds and removes. This is the fixed-size [[a2-sliding-window|sliding window]] with xor in place of +.

```text
window at i = 4:   [3  0  1  8  2] 4  7  6      window = 8
window at i = 5:    3 [0  1  8  2  4] 7  6      window = 8 ^ 4 ^ 3 = 15
                    ^ leaves      ^ enters
```

#### Algorithm

1. `v = new int[n]`, `window = 0`, `answer = 0`.
2. For i from 0 to n − 1:
   - `v[i] = x`, advance the generator.
   - `window ^= v[i]`.
   - If i ≥ k: `window ^= v[i − k]`.
   - If i ≥ k − 1: `answer ^= window`.
3. Print `answer`.

#### Why it is correct

**Invariant:** after step i, `window` = v[max(0, i−k+1)] ^ … ^ v[i].

- **Before the window is full** (i < k): nothing is removed, so `window` is the xor of v[0..i].
- **After it is full** (i ≥ k): the previous `window` held v[i−k..i−1]. Xoring in v[i] adds it; xoring in v[i−k] a second time cancels its earlier copy, since y ^ y = 0. What is left is v[i−k+1..i].
- **Each window counted once:** for i from k − 1 to n − 1, `window` is the window ending at i.

#### Dry run

Example 1, k = 5 (states printed by the code).

| i | v[i] enters | leaves (v[i−5]) | window | answer |
|---|---|---|---|---|
| 0 | 3 | none | 3 | 0 |
| 1 | 0 | none | 3 | 0 |
| 2 | 1 | none | 2 | 0 |
| 3 | 8 | none | 10 | 0 |
| 4 | 2 | none | 8 | 8 (first full window) |
| 5 | 4 | 3 | 15 | 7 |
| 6 | 7 | 0 | 8 | 15 |
| 7 | 6 | 1 | 15 | 0 |

Prints `0`.

#### Java code

```java title="Approach 2: running window xor (recommended)"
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
        int window = 0, answer = 0;
        for (int i = 0; i < n; i++) {
            v[i] = (int) x;
            x = (a * x + b) % c;
            window ^= v[i];                      // v[i] enters
            if (i >= k) window ^= v[i - k];      // v[i-k] leaves: xoring it again cancels it
            if (i >= k - 1) answer ^= window;    // a full window ends at i
        }
        System.out.println(answer);
    }
}
```

#### Time complexity

**O(n)**: one loop of n iterations, each a generator step and up to three xors. Measured 0.14–0.16 s for the whole program at n = 10^7 (k = 1, k = 5 · 10^6, k = n; median of 5 runs, OpenJDK 17, including JVM start-up).

#### Space complexity

**O(n)**: the `int` array, 40 MB at n = 10^7.

#### The bridge to the next approach

> "The array is only there to read v[i − k]. Can I avoid needing it? Look at what the answer is: a xor of window xors, which is one big xor in which each value appears once per window that contains it. A value that appears an even number of times cancels; an odd number of times, it survives once. So I only need, for each position, the parity of the number of windows covering it, and that is a formula in i, n and k."

### Approach 3: Count the windows covering each element

#### What I say out loud

> "Expand the answer: it's the xor, over all windows, of all elements in the window. Element i is in every window whose start s satisfies i − k + 1 ≤ s ≤ i and 0 ≤ s ≤ n − k. That's min(i, n − k) − max(0, i − k + 1) + 1 windows. If that count is odd, v[i] is in the answer once; if even, it cancels. One pass, one generator, no array."

#### Intuition

Xor is associative and commutative, so the double xor "over windows, over elements in the window" can be regrouped as "over elements, over the windows containing it". Xoring the same value an even number of times gives 0, so only the parity of each element's window count matters.

```text
k = 5, n = 8: windows start at s = 0, 1, 2, 3
i:            0  1  2  3  4  5  6  7
windows:      1  2  3  4  4  3  2  1      (how many windows contain i)
odd?          y  .  y  .  .  y  .  y      -> answer = v[0] ^ v[2] ^ v[5] ^ v[7]
```

#### Algorithm

1. `answer = 0`.
2. For i from 0 to n − 1:
   - `val = x`, advance the generator.
   - `windows = min(i, n − k) − max(0, i − k + 1) + 1`.
   - If `windows` is odd: `answer ^= val`.
3. Print `answer`.

#### Why it is correct

- **Which windows contain i:** a window starting at s covers s..s+k−1, so it contains i exactly when s ≤ i ≤ s + k − 1, that is i − k + 1 ≤ s ≤ i. Starts must also satisfy 0 ≤ s ≤ n − k. The valid starts form the range [max(0, i−k+1), min(i, n−k)], whose size is the formula. It is at least 1 for every i, since i − k + 1 ≤ n − k and 0 ≤ i.
- **Regrouping:** the answer is the xor of v[i] once for each (window, i) pair with i in the window. Grouping the pairs by i gives v[i] xored `windows(i)` times, which is v[i] if that count is odd and 0 if it is even.

#### Dry run

Example 1, n = 8, k = 5 (states printed by the code).

| i | val | windows | Odd? | answer |
|---|---|---|---|---|
| 0 | 3 | 1 | yes | 3 |
| 1 | 0 | 2 | no | 3 |
| 2 | 1 | 3 | yes | 2 |
| 3 | 8 | 4 | no | 2 |
| 4 | 2 | 4 | no | 2 |
| 5 | 4 | 3 | yes | 6 |
| 6 | 7 | 2 | no | 6 |
| 7 | 6 | 1 | yes | 0 |

Prints `0`.

#### Java code

```java title="Approach 3: count the windows covering each element"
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

        int answer = 0;
        for (int i = 0; i < n; i++) {
            int val = (int) x;
            x = (a * x + b) % c;
            // Windows containing i start at s with max(0, i-k+1) <= s <= min(i, n-k).
            int windows = Math.min(i, n - k) - Math.max(0, i - k + 1) + 1;
            if ((windows & 1) == 1) answer ^= val;   // an even count cancels out
        }
        System.out.println(answer);
    }
}
```

#### Time complexity

**O(n)**: n iterations, each a generator step, a few comparisons and at most one xor. Measured 0.13–0.14 s for the whole program at n = 10^7 (same three inputs and method).

#### Space complexity

**O(1)**: a few variables; no array.

## 5. Comparison table

n is the number of elements, k the window size.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| Alt. Recompute every window | O(n·k) | O((n − k + 1)·k), about 2.5 · 10^13 at n = 10^7, k = n/2 | O(n) `int` (40 MB) |
| 1. Prefix xors | O(n) | O(n) | O(n) `int` (40 MB) |
| 2. Running window xor | O(n) | O(n) | O(n) `int` (40 MB) |
| 3. Count covering windows | O(n) | O(n) | O(1) |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| Alt. Recompute | Correct by definition | Hopeless when k is near n/2 | Test reference only |
| 1. Prefix xors | Any range xor in O(1) | Stores n + 1 values | Arbitrary range-xor queries |
| 2. Running xor | The standard fixed-window pattern; gives every window's xor in order | Stores the array | The default; and whenever each window's result is needed |
| 3. Count windows | No memory, one generator | Only works because the output is a xor of the window xors | This exact output, when memory matters |

## 6. Which solution to give, and when to stop optimizing

**The solution I recommend:** Approach 2, the running xor. It is the same fixed-window pattern as a running sum, with one line explaining why xor removes the leaving element, and it would still work if the problem asked for each window's xor. Then mention Approach 3 as the finishing touch for this exact output: it needs no array and shows you understand why xor cancels.

**Is it optimal?** The input is only six numbers, so the usual "must read every value" lower bound does not apply directly. The values are defined one after another by a modular recurrence, and I know of no shortcut that combines them without generating them, so one pass, O(n), is the natural target; I would not claim a proven lower bound. All three numbered approaches are one pass with a small constant, and the generator dominates their cost.

**Where to stop:** at Approach 2 or 3. Both run in about 0.15 s at the largest size, mostly the generator.

## 7. Interview script: code it and test it

### What I say while coding

> "Generator in `long`, because a · x can be 10^18. Values are below 2^30, so `int` holds the values, every window xor and the answer."

> "The same xor adds and removes. Two different thresholds: remove when i ≥ k, record when i ≥ k − 1."

### Testing out loud

**Example 1:** windows 8, 15, 8, 15 cancel in pairs: prints `0` (trace in section 4).

**Example 2, `5 2` / `1 1 1 1000`:** windows 3, 1, 7, 1, answer 4. In Approach 3's terms, the window counts are 1, 2, 2, 2, 1, so only the first and last values survive: 1 ^ 5 = 4. Prints `4`.

**k = 1:** each element is a window, so the answer is the xor of everything: on `8 1` / `3 7 1 11` that is 13. Prints `13`.

**k = n:** a single window, the xor of everything: on `8 8` / `3 7 1 11`, again 13. (With k = 1 and with k = n every element lies in exactly one window, so the two answers are always equal.)

**c = 1:** `4 2` / `5 3 9 1` gives 5, 0, 0, 0; windows 5, 0, 0; prints `5`.

**x ≥ c:** `1 1` / `5 1 0 3` prints `5`, not 2.

**Generator overflow:** `3 3` / `1000000000 1000000000 0 999999937` gives the values 10^9, 3969, 250047 and prints `999888190`; this needs `long` arithmetic in the generator.

**Official tests:** all five programs on this page print the expected output on the 3 official CSES tests stored with this site, on a real JVM; the recompute-every-window alternative was run only on the two small ones (the n = 10^7, k = 5 · 10^6 test would take hours).

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 2 min | Generator, x_1 not reduced, one output number, value sizes |
| Ladder | 3 min | Recompute → prefix xor → running xor → window-count parity |
| Code | 3 min | Running xor, two thresholds |
| Test | 3 min | Both examples, k = 1, k = n |

If stuck on removal, ask: "what do I do to a xor to undo the effect of a value?" and try it on two numbers.

## 9. Interviewer challenges

### About the operation

#### Why does xoring v[i − k] remove it rather than add it a second time?

**What they are testing:** whether you know why the trick works, not only that it does.

**How to reason:** what is y ^ y, and does the order of xors matter?

**What I say:** "Xor is associative and commutative, and y ^ y = 0 with 0 as the identity. So the window value is the xor of a multiset of elements where only the parity of each element's count matters. v[i − k] went in once when it entered; xoring it again makes its count even, which is the same as not being there."

**Nuance:** this is the same reason prefix xors work. The trick does not exist for OR or AND, which have no inverse: once a bit is set by OR, nothing can unset it. That's [[cses-sliding-window-or|Sliding Window Or]].

#### Why is everything `int` here, when the sum version needed `long`?

**What they are testing:** sizing types from the limits.

**How to reason:** what is the largest bit position a xor can produce?

**What I say:** "A xor never sets a bit that none of its inputs has. All values are at most 10^9 < 2^30, so every xor is below 2^30 and fits in an `int`. Only the generator's product a · x needs `long`."

**Nuance:** with sums, the size grows with k; with xor it does not.

### About the last approach

#### Your window-count formula: what's the count for an element in the middle?

**What they are testing:** whether the formula was derived or memorised.

**How to reason:** clamp the range of starts.

**What I say:** "Starts run from i − k + 1 to i, clamped to 0..n − k. In the middle, the count is k, or n − k + 1 if that is smaller (then the clamps meet first). Near the left end it is i + 1, near the right end n − i. So the middle elements survive when that middle count is odd and cancel when it is even."

**Nuance:** on Example 1 the counts are 1, 2, 3, 4, 4, 3, 2, 1, symmetric as expected.

## 10. Follow-up questions the interviewer might ask

**"Print every window's xor instead of combining them."**
Approach 2 with an output buffer: O(n) time, but n − k + 1 numbers of output, about 100 MB of text at n = 10^7. Approach 3 no longer applies.

**"Answer q arbitrary range-xor queries."**
Prefix xors, O(n) to build and O(1) per query: [[cses-range-xor-queries|Range Xor Queries]].

**"The window operation is OR instead of xor."**
OR has no inverse, so the running value cannot drop a leaving element. Per-bit counts or a two-stack (block) structure work: [[cses-sliding-window-or|Sliding Window Or]].

**"The window operation is sum."**
Same running technique with subtraction, and `long` sums: [[cses-sliding-window-sum|Sliding Window Sum]].

**"The xor of the xors of all subarrays, of every length."**
The same counting idea: position i (0-based) is in (i + 1)(n − i) subarrays, so v[i] survives when that product is odd. O(n) time, O(1) memory.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Thinking xor needs a "minus" operation.** It is its own inverse; xoring with the leaving element is the removal. Subtracting instead (`window -= v[i − k]`) prints `8` instead of `0` on Example 1 (verified).
- **Forgetting the right edge when counting windows.** Using `min(i + 1, k)` as the count ignores that starts stop at n − k: on Example 1 it prints `5` instead of `0` (verified).
- **Reducing x_1 mod c.** The statement says x_1 = x.

### Implementation mistakes

> [!MISTAKE] Never removing the leaving element
> Dropping the line `if (i >= k) window ^= v[i - k]` makes `window` the xor of the whole prefix. On Example 1 it prints `2` instead of `0` (verified). Keep the removal and the recording as two separate conditions.

- **Prefix-xor indices off by one.** Using `prefix[s + k − 1] ^ prefix[s]` drops the window's last element: Example 1 prints `7` (verified).
- **Off-by-one in the window-count formula.** `max(0, i − k)` instead of `max(0, i − k + 1)` counts one window too many for most i: Example 1 prints `5` (verified).
- **`int` arithmetic in the generator.** a · x overflows `int` long before 10^18.

## 12. Pattern recognition

**The pattern:** a fixed-size sliding window over an invertible operation. For xor, the inverse is xor itself, so adding and removing are the same line. A second, xor-specific pattern: a xor of many xors only depends on the parity of how often each element is used.

**Signals in the problem statement:**

- "Each window of k elements", an aggregate that can be undone.
- "Xor of all results": a hint that counting multiplicities (mod 2) may replace the simulation.
- Generated input with n up to 10^7: one pass, little memory.

**Related problems in this list:**

- [[cses-sliding-window-sum|Sliding Window Sum]]: the same window with + and −.
- [[cses-sliding-window-or|Sliding Window Or]]: the same window with an operation that cannot be undone.
- [[cses-range-xor-queries|Range Xor Queries]]: prefix xors for arbitrary ranges.
- [[nc-single-number|Single Number]]: pairs cancel under xor.
- [[cses-sliding-window-minimum|Sliding Window Minimum]]: another non-invertible window operation.

**Takeaway:** xor is its own inverse, so it slides like a sum; and when the output is a xor of xors, count how many times each element is used and keep only the odd ones.

## 13. 60-second revision card

**Key insight:** y ^ y = 0, so xoring the leaving element removes it.

**Invariant:** after step i, `window` = v[max(0, i−k+1)] ^ … ^ v[i].

**Complexity:** O(n) time; O(n) `int` memory, or O(1) with the window-count parity.

**Code skeleton:**

```java title="Sliding Window Xor, running xor"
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
        int window = 0, answer = 0;
        for (int i = 0; i < n; i++) {
            v[i] = (int) x;
            x = (a * x + b) % c;
            window ^= v[i];
            if (i >= k) window ^= v[i - k];
            if (i >= k - 1) answer ^= window;
        }
        System.out.println(answer);
    }
}
```

**Main traps:**

- Generator in `long`; x_1 not reduced.
- Remove when i ≥ k, record when i ≥ k − 1.
- The window-count formula clamps on both sides.

**What to say in one breath:** "Xor undoes itself, so it slides like a sum: xor in v[i], xor out v[i − k], record the window once it's full. O(n) time, values and xors fit in `int`. And since the answer is a xor of xors, each element only matters by the parity of how many windows contain it, min(i, n − k) − max(0, i − k + 1) + 1, which gives an O(1)-memory version."
