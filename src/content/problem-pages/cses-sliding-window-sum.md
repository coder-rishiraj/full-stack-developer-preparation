---
problemId: cses-sliding-window-sum
title: Sliding Window Sum
source: cses
sourceUrl: https://cses.fi/problemset/task/3220
difficulty: easy
patterns: [sliding-window, prefix-sum]
relatedLessons: [a2-sliding-window, a2-prefix-suffix, a13-and-or-xor, a1-java-syntax-competitive, a14-deriving-optimization]
companies: []
timeToSolve: 15
---

## 1. Problem restatement

Picture a long strip of numbered tickets and a cardboard frame exactly k tickets wide. Put the frame at the left end and write down the total of the k numbers you see; slide it one ticket to the right and write down the new total; repeat until the frame reaches the right end. With n tickets you get n − k + 1 totals.

In programming terms: for every block of k **consecutive** elements of an array (a *window* of size k), compute its sum. There are n − k + 1 windows. Because n can be ten million, the program does not print every sum: it prints their **bitwise XOR** (`^` in Java and JavaScript). This is a whole program: it reads standard input and writes standard output.

The array is not in the input. Instead the input gives x, a, b, c, and the array comes from a formula (a *generator*):

- x_1 = x
- x_i = (a · x_(i−1) + b) mod c, for i = 2, 3, …, n

**Input:** the first line has n and k, the second line x, a, b and c. **Output:** one integer, the XOR of all window sums.

**Example 1**

- Input: `6 3` / `3 5 2 11`
- Output: `4`
- Why: the array is 3, 6, 10, 8, 9, 3 (for example x_2 = (5 · 3 + 2) mod 11 = 17 mod 11 = 6). The windows `3 6 10`, `6 10 8`, `10 8 9`, `8 9 3` have sums 19, 24, 27, 20. In binary: 10011, 11000, 11011, 10100. Their XOR is 00100 = 4.

**Example 2** (k = 1)

- Input: `5 1` / `3 5 2 11`
- Output: `14`
- Why: the array is 3, 6, 10, 8, 9, each window is one element, and 3 ⊕ 6 ⊕ 10 ⊕ 8 ⊕ 9 = 14.

**Example 3** (k = n, and a first value larger than c)

- Input: `4 4` / `10 0 7 8`
- Output: `31`
- Why: x_1 = 10 is taken as it is, although it is larger than c = 8; the formula only starts at x_2. Then x_2 = x_3 = x_4 = 7. The one window is the whole array: 10 + 7 + 7 + 7 = 31.

These examples are mine; the official tests are in section 7.

**What the problem statement guarantees**

- 1 ≤ k ≤ n ≤ 10^7.
- 0 ≤ x, a, b ≤ 10^9 and 1 ≤ c ≤ 10^9.
- Time limit: 1 second.

## 2. Practice first: try it before reading on

If you have not solved this yourself yet, stop here. A correct program is quick to write; the work is making it fast enough for ten million elements and choosing types that never overflow. Everything below this section stays hidden until you ask for it.

**How to practise**

1. Set a timer for 15 minutes.
2. Generate the array of Example 1 by hand.
3. Write the slowest correct program and estimate its additions at n = 10^7, k = 5 · 10^6.
4. Before choosing types, work out the largest window sum and the largest product a · x_(i−1).
5. Ask how much memory your program needs at n = 10^7, and whether it needs all of it.

> [!HINT] Hint 1: a small nudge
> Write the sum of the first window and the sum of the second window side by side. How many numbers do they share? What is the difference between the two sums?

> [!HINT] Hint 2: the kind of tool you need
> Keep one running total for the current window. When the window moves one step right, one number joins and one number leaves, so the new total costs two operations, not k. Use 64-bit integers: a sum can reach 10^7 · 10^9 = 10^16.

> [!HINT] Hint 3: almost the whole plan
> Build the first window's sum directly and start the answer at it. Then for each right end r = k, …, n − 1 (0-based): add value[r], subtract value[r − k], XOR the total into the answer. To know value[r − k], store the array (4 bytes per value is enough) or run a second copy of the generator that stays k steps behind.

**Check yourself before revealing the walkthrough**

- [ ] My program prints 4, 14 and 31 on the three examples
- [ ] I can say how many operations it performs at n = 10^7, for any k
- [ ] My types hold the largest window sum and the largest product a · x_(i−1)
- [ ] I know how much memory my program needs, and whether it could need less

## 3. Interview script: understand the problem (≈3 min)

I treat it as if an interviewer had posed it. The questions are about the generator, the output and the sizes, because those decide the types and the memory.

**Me:** So I generate n numbers, take the sum of every window of k consecutive numbers, and print the XOR of those n − k + 1 sums: one number?

**Interviewer:** Yes.

**Me:** Is x_1 itself reduced mod c? With x up to 10^9 and c as small as 1, it matters.

**Interviewer:** No. x_1 is x exactly; only later values go through the formula.

**Me:** Then every value is between 0 and 10^9, which fits an `int`. A window sum does not: up to 10^7 values of 10^9 is 10^16, and an `int` stops at about 2.1 · 10^9. A `long` goes to about 9.2 · 10^18, so the sum is a `long`. The product a · x_(i−1) is up to 10^18, so the generator runs in `long` too. The sums are non-negative and below 2^54, so their XOR is a non-negative `long` as well.

**Me:** Checking Example 1 by hand: sums 19, 24, 27, 20. 19 ⊕ 24 = 10011 ⊕ 11000 = 01011 = 11; 11 ⊕ 27 = 01011 ⊕ 11011 = 10000 = 16; 16 ⊕ 20 = 10000 ⊕ 10100 = 00100 = 4.

**Me:** With n = 10^7 and one second, anything like n · k is out: k can be n/2, which is 2.5 · 10^13 additions. I want O(n). Memory: n `int`s are 40 MB, n `long`s 80 MB. Input and output are two lines and one number, so `BufferedReader` and `println` are enough.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| 1 ≤ k ≤ n ≤ 10^7 | O(n · k) can reach 2.5 · 10^13: too slow. Aim for O(n). n `int`s are 40 MB. |
| 0 ≤ x, a, b ≤ 10^9, 1 ≤ c ≤ 10^9 | Values are in 0..10^9 (an `int`), but a · x_(i−1) reaches 10^18: generator in `long`. |
| Time limit 1 s | Even O(n) needs a small constant: about one multiply and one modulo per element. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| x_1 = x, not x mod c | The first value can exceed c. The official test `1 1` / `1 1 1 1` expects `1`; reducing x prints `0`. |
| One output number, the XOR of all window sums | Each window must still be computed, but output costs nothing. |
| Windows are exactly k consecutive elements | n − k + 1 of them: one when k = n, n when k = 1. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| The memory limit is the usual CSES 512 MB | I could not confirm it for this task. My recommended answer uses 40 MB, and Approach 3 O(1), so nothing depends on it. |
| The input has its two lines as described | My reader reads one line for n, k and one for x, a, b, c. |

### Edge cases I will keep in mind

- k = n: one window, the total of the array. k = 1: the XOR of all values.
- n = 1 (so k = 1): the answer is x itself.
- x ≥ c: x_1 is not reduced. c = 1: every value after the first is 0. a = 0: every later value is b mod c.
- Large values with large k: sums near 10^16, beyond `int` and beyond what a JavaScript `Number` holds exactly.

## 4. Think out loud: from first idea to best solution

Throughout: **n** is the number of values and **k** the window size. In code the values are 0-based: `values[0]` is x_1. The window that **starts** at index s covers `values[s..s+k−1]`; there are **W = n − k + 1** windows. "The window ends at r" means r = s + k − 1.

Example 1 is the running example for every approach:

```text
index:      0    1    2    3    4    5
value:      3    6   10    8    9    3

s = 0:   [  3    6   10 ]                      sum 19
s = 1:        [  6   10    8 ]                 sum 24
s = 2:             [ 10    8    9 ]            sum 27
s = 3:                  [  8    9    3 ]       sum 20

answer = 19 XOR 24 XOR 27 XOR 20 = 4
```

XOR works bit by bit: a result bit is 1 when an odd number of inputs have a 1 there ([[a13-and-or-xor|AND, OR and XOR]] covers it). Here it only folds many results into one number that still reacts to each of them.

| Step | Sum | Binary | Answer after (binary) | Answer after |
|---|---|---|---|---|
| s = 0 | 19 | 10011 | 10011 | 19 |
| s = 1 | 24 | 11000 | 01011 | 11 |
| s = 2 | 27 | 11011 | 10000 | 16 |
| s = 3 | 20 | 10100 | 00100 | 4 |

> [!IMPORTANT] JavaScript and numbers above 2^53
> A JavaScript `Number` is a 64-bit floating-point value: it holds integers **exactly only up to 2^53 − 1** (about 9 · 10^15), and `^` on Numbers works on **32 bits**, cutting off the rest. This problem breaks both: a · x_(i−1) reaches 10^18 and a window sum 10^16. So the JavaScript programs below use `BigInt` (literals end in `n`, like `0n`) for the generator, the sums and the answer, and plain Numbers for counters and indexes. Section 11 shows the wrong outputs I got without it. A version that avoids BigInt by splitting numbers into two 32-bit halves measured slower on Node 22 (0.5–0.7 s against about 0.3 s), so BigInt is both simpler and faster here.

### Alternative: every window summed from scratch

Far too slow for the largest tests (23.5 s measured at n = 10^6, k = 5 · 10^5; the official test has ten times that n), so not a numbered approach. It is the definition turned into code.

#### What I say out loud

> "Generate the array; for each of the n − k + 1 starts, add k values and XOR the sum into the answer. Correct by definition, but (n − k + 1) · k additions is about n²/4 = 2.5 · 10^13 at k = n/2. It's my reference for testing."

#### Intuition

There are W windows; compute each exactly as the statement describes.

#### Algorithm

1. Generate `values[0..n−1]` (generator in `long`, stored as `int`).
2. `answer = 0`. For each start s from 0 to n − k: add `values[s..s+k−1]` into a `long` `sum`; `answer ^= sum`.
3. Print `answer`.

#### Why it is correct

- **Each window sum is exact:** the inner loop adds exactly its k values in a `long`, which holds up to 10^16 easily.
- **Each window is used once:** s runs over 0..n − k. XOR is associative and commutative, so XORing the sums one at a time gives the XOR of all of them.

#### Dry run

Input `6 3` / `3 5 2 11`, values 3 6 10 8 9 3.

| s | Values added | sum | answer after |
|---|---|---|---|
| 0 | 3 + 6 + 10 | 19 | 19 |
| 1 | 6 + 10 + 8 | 24 | 11 |
| 2 | 10 + 8 + 9 | 27 | 16 |
| 3 | 8 + 9 + 3 | 20 | 4 |

Prints `4`. Note the repeated work: 10 is added in three different windows.

#### Java code

```java title="Alternative: every window from scratch (too slow at n = 10^7)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.StringTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        StringTokenizer line1 = new StringTokenizer(in.readLine());
        int n = Integer.parseInt(line1.nextToken());
        int k = Integer.parseInt(line1.nextToken());
        StringTokenizer line2 = new StringTokenizer(in.readLine());
        long x = Long.parseLong(line2.nextToken());
        long a = Long.parseLong(line2.nextToken());
        long b = Long.parseLong(line2.nextToken());
        long c = Long.parseLong(line2.nextToken());
        int[] values = generate(n, x, a, b, c);
        System.out.println(xorOfWindowSumsFromScratch(values, k));
    }

    /** Adds up every window of size k from scratch and XORs the sums together. */
    static long xorOfWindowSumsFromScratch(int[] values, int k) {
        long answer = 0;
        for (int start = 0; start + k <= values.length; start++) {
            long windowSum = 0;                     // long: a sum can reach 10^16
            for (int i = start; i < start + k; i++) {
                windowSum += values[i];
            }
            answer ^= windowSum;
        }
        return answer;
    }

    /** x_1 = x, x_i = (a * x_{i-1} + b) mod c. Every value is at most 10^9, so it fits an int. */
    static int[] generate(int n, long x, long a, long b, long c) {
        int[] values = new int[n];
        long value = x;
        for (int i = 0; i < n; i++) {
            if (i > 0) {
                value = (a * value + b) % c;        // a * value <= 10^18: fits a long
            }
            values[i] = (int) value;
        }
        return values;
    }
}
```

#### JavaScript code

```javascript title="Alternative: every window from scratch (too slow at n = 10^7)"
// Alternative: every window summed from scratch (far too slow at n = 10^7).
function main() {
  const numbers = require('fs').readFileSync(0, 'utf8').trim().split(/\s+/);
  const n = Number(numbers[0]);                       // counts stay ordinary Numbers
  const k = Number(numbers[1]);
  const [x, a, b, c] = numbers.slice(2, 6).map(BigInt); // a * value reaches 10^18 > 2^53: BigInt

  const values = new Int32Array(n);                   // every value is at most 10^9 < 2^31
  let value = x;
  for (let i = 0; i < n; i++) {
    if (i > 0) value = (a * value + b) % c;
    values[i] = Number(value);                        // exact: the value itself is small
  }

  let answer = 0n;
  for (let start = 0; start + k <= n; start++) {
    let windowSum = 0n;                               // BigInt: a sum can reach 10^16 > 2^53
    for (let i = start; i < start + k; i++) windowSum += BigInt(values[i]);
    answer ^= windowSum;
  }
  return answer;
}

process.stdout.write(main().toString() + '\n');
```

#### Time complexity

**O(n · k)**:

- generating: n − 1 steps of one multiply, one add, one modulo: O(n);
- the outer loop runs W = n − k + 1 times, the inner one k times: W · k additions;
- W · k = (n − k + 1) · k is about n for k = 1 or k = n, and largest near k = n/2, where it is about n²/4: 2.5 · 10^13 at n = 10^7.

Measured (Java): 23.5 s at n = 10^6, k = 5 · 10^5; the official test has 100 times as many additions.

#### Space complexity

**O(n)**: the `int` array, 40 MB at n = 10^7.

#### The bridge to the next approach

> "Windows s and s + 1 share k − 1 values that I add again each time. I want any window's sum in O(1). The standard tool for range sums is a prefix-sum array: a range sum is the difference of two prefix sums."

### Approach 1: Prefix sums

#### What I say out loud

> "prefix[i] is the sum of the first i values, prefix[0] = 0. The window starting at s is prefix[s + k] − prefix[s]. Two passes, O(n). The cost is memory: n + 1 `long`s, 80 MB."

#### Intuition

The total up to the window's end, minus the total before its start, leaves exactly the window. The [[a2-prefix-suffix|prefix sums lesson]] builds this tool from scratch.

```text
index:        0    1    2    3    4    5
value:        3    6   10    8    9    3
prefix:   0    3    9   19   27   36   39
         p0   p1   p2   p3   p4   p5   p6

window s = 1 (6 10 8) = prefix[4] - prefix[1] = 27 - 3 = 24
```

`prefix[i]` sits *between* elements: it is the total of everything to its left. That is why there are n + 1 entries.

#### Algorithm

1. `prefix[0] = 0`; for i = 1..n, generate x_i and set `prefix[i] = prefix[i − 1] + x_i`.
2. `answer = 0`; for s = 0..n − k, `answer ^= prefix[s + k] − prefix[s]`.
3. Print `answer`.

#### Why it is correct

- **Invariant of step 1:** `prefix[i]` = x_1 + … + x_i; true for i = 0 (empty sum), and each step adds exactly x_i.
- **Each window is exact:** prefix[s + k] − prefix[s] = x_(s+1) + … + x_(s+k), the window starting at index s. Every prefix is at most 10^16, so no overflow.
- **Each window is used once,** as in the brute force.

#### Dry run

Input `6 3` / `3 5 2 11`. Step 1 builds `prefix` = 0, 3, 9, 19, 27, 36, 39 from the values 3, 6, 10, 8, 9, 3. Step 2:

| s | prefix[s + 3] − prefix[s] | Window sum | answer after |
|---|---|---|---|
| 0 | 19 − 0 | 19 | 19 |
| 1 | 27 − 3 | 24 | 11 |
| 2 | 36 − 9 | 27 | 16 |
| 3 | 39 − 19 | 20 | 4 |

Prints `4`.

#### Java code

```java title="Approach 1: prefix sums (80 MB at n = 10^7)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.StringTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        StringTokenizer line1 = new StringTokenizer(in.readLine());
        int n = Integer.parseInt(line1.nextToken());
        int k = Integer.parseInt(line1.nextToken());
        StringTokenizer line2 = new StringTokenizer(in.readLine());
        long x = Long.parseLong(line2.nextToken());
        long a = Long.parseLong(line2.nextToken());
        long b = Long.parseLong(line2.nextToken());
        long c = Long.parseLong(line2.nextToken());

        // prefix[i] = x_1 + ... + x_i (the sum of the first i values); prefix[0] = 0.
        long[] prefix = new long[n + 1];            // 8 bytes * (10^7 + 1) = 80 MB at the limit
        long value = x;
        for (int i = 1; i <= n; i++) {
            if (i > 1) {
                value = (a * value + b) % c;        // a * value <= 10^18: fits a long
            }
            prefix[i] = prefix[i - 1] + value;      // up to 10^16: fits a long
        }

        long answer = 0;
        for (int start = 0; start + k <= n; start++) {
            answer ^= prefix[start + k] - prefix[start];   // sum of the window starting at start
        }
        System.out.println(answer);
    }
}
```

#### JavaScript code

`BigInt64Array` holds 64-bit integers, 8 bytes each, like Java's `long[]`; reading from it gives a `BigInt`.

```javascript title="Approach 1: prefix sums with a BigInt64Array"
// Approach 1: prefix sums.
function main() {
  const numbers = require('fs').readFileSync(0, 'utf8').trim().split(/\s+/);
  const n = Number(numbers[0]);                       // counts stay ordinary Numbers
  const k = Number(numbers[1]);
  const [x, a, b, c] = numbers.slice(2, 6).map(BigInt); // a * value reaches 10^18 > 2^53: BigInt

  // prefix[i] = sum of the first i values. 64-bit slots (8 bytes each): 80 MB at n = 10^7.
  const prefix = new BigInt64Array(n + 1);
  let value = x;
  for (let i = 1; i <= n; i++) {
    if (i > 1) value = (a * value + b) % c;
    prefix[i] = prefix[i - 1] + value;                // up to 10^16: fits 64 bits
  }

  let answer = 0n;
  for (let start = 0; start + k <= n; start++) {
    answer ^= prefix[start + k] - prefix[start];      // sum of the window starting at start
  }
  return answer;
}

process.stdout.write(main().toString() + '\n');
```

#### Time complexity

**O(n)**: the building loop runs n times (one generator step and one addition each), the reading loop W ≤ n times (one subtraction and one XOR each). About 2n simple steps.

Measured on the official test (n = 10^7, k = 5 · 10^6), whole program, over several runs: Java 0.17–0.28 s, JavaScript 0.25–0.30 s.

#### Space complexity

**O(n)**: n + 1 entries of 8 bytes, 80 MB at n = 10^7. Measured peak memory of the process: 116 MB (Java), 125 MB (Node).

#### The bridge to the next approach

> "Window s reads prefix[s] and prefix[s + k], and nothing reads them again. I'm paying 80 MB to remember totals I use once. Instead, keep one running sum and update it as the window moves: add what enters on the right, subtract what leaves on the left."

### Approach 2: Rolling window sum over the stored array (recommended)

#### What I say out loud

> "I generate the values into an `int` array, 40 MB, and build the first window's sum directly; the answer starts there. Then I move the right end from k to n − 1: add `values[right]`, subtract `values[right − k]`, the value that just fell off the left, and XOR the sum into the answer. O(n) time, three lines of loop."

#### Intuition

Two neighbouring windows differ in exactly two places; the k − 1 shared values stay in the sum untouched. This is the fixed-size window of the [[a2-sliding-window|sliding window lesson]].

```text
index:          0    1    2    3    4    5
value:          3    6   10    8    9    3

before:       [ 3    6   10 ]                 sum 19
after:             [ 6   10    8 ]            sum 19 - 3 + 8 = 24
                ^                ^
              leaves           enters          (right = 3, right - k = 0)
```

```mermaid title="One step of the rolling sum"
flowchart LR
    A["sum of the window ending at right - 1"] --> B["sum += values[right]"]
    B --> C["sum -= values[right - k]"]
    C --> D["answer ^= sum"]
    D --> E{"right + 1 < n?"}
    E -- yes --> A
    E -- no --> F(["print answer"])
```

#### Algorithm

1. Generate `values[0..n−1]` as `int`s.
2. `windowSum` = `values[0] + … + values[k−1]` (a `long`); `answer = windowSum`.
3. For `right` from k to n − 1: `windowSum += values[right]`; `windowSum −= values[right − k]`; `answer ^= windowSum`.
4. Print `answer`.

#### Why it is correct

- **Invariant:** after the iteration for `right`, `windowSum` = sum of `values[right − k + 1 .. right]`, the window ending at `right`. Before the loop it holds for the window ending at k − 1. Each iteration adds the one value in the new window but not the old (`values[right]`) and subtracts the one in the old but not the new (`values[right − k]`).
- **Every window is XORed once:** the first one when `answer` is initialised, then one per `right` = k..n − 1: 1 + (n − k) = W.
- **No overflow:** `windowSum` is always a real window sum, at most 10^16; `int` values added to a `long` are added in `long`.

The 20-second version: "Each window shares k − 1 values with the previous one, so I keep a running sum: add the value entering, subtract the value leaving, XOR the sum into the answer. Each window is visited once: O(n) time, 40 MB of `int`s, and a `long` sum because it can reach 10^16."

#### Dry run

Input `6 3` / `3 5 2 11`, values 3 6 10 8 9 3.

| right | Enters | Leaves | windowSum | Window | answer |
|---|---|---|---|---|---|
| (build) | 3, 6, 10 | | 19 | 3 6 10 | 19 |
| 3 | 8 | 3 | 19 + 8 − 3 = 24 | 6 10 8 | 11 |
| 4 | 9 | 6 | 24 + 9 − 6 = 27 | 10 8 9 | 16 |
| 5 | 3 | 10 | 27 + 3 − 10 = 20 | 8 9 3 | 4 |

Prints `4`.

#### Java code

```java title="Approach 2: rolling sum over the stored array (recommended)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.StringTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        StringTokenizer line1 = new StringTokenizer(in.readLine());
        int n = Integer.parseInt(line1.nextToken());
        int k = Integer.parseInt(line1.nextToken());
        StringTokenizer line2 = new StringTokenizer(in.readLine());
        long x = Long.parseLong(line2.nextToken());
        long a = Long.parseLong(line2.nextToken());
        long b = Long.parseLong(line2.nextToken());
        long c = Long.parseLong(line2.nextToken());
        int[] values = generate(n, x, a, b, c);

        long windowSum = 0;                         // long: a sum can reach 10^16
        for (int i = 0; i < k; i++) {
            windowSum += values[i];                 // the first window, built directly
        }
        long answer = windowSum;
        for (int right = k; right < n; right++) {
            windowSum += values[right];             // the new value enters on the right
            windowSum -= values[right - k];         // the oldest value leaves on the left
            answer ^= windowSum;
        }
        System.out.println(answer);
    }

    /** x_1 = x, x_i = (a * x_{i-1} + b) mod c. Every value is at most 10^9, so it fits an int. */
    static int[] generate(int n, long x, long a, long b, long c) {
        int[] values = new int[n];                  // 4 bytes * 10^7 = 40 MB at the limit
        long value = x;
        for (int i = 0; i < n; i++) {
            if (i > 0) {
                value = (a * value + b) % c;        // a * value <= 10^18: fits a long
            }
            values[i] = (int) value;
        }
        return values;
    }
}
```

#### JavaScript code

```javascript title="Approach 2: rolling sum over the stored array"
// Approach 2: rolling sum over the stored values.
function main() {
  const numbers = require('fs').readFileSync(0, 'utf8').trim().split(/\s+/);
  const n = Number(numbers[0]);                       // counts stay ordinary Numbers
  const k = Number(numbers[1]);
  const [x, a, b, c] = numbers.slice(2, 6).map(BigInt); // a * value reaches 10^18 > 2^53: BigInt

  // 64-bit slots (8 bytes each, 80 MB at n = 10^7): an Int32Array would take half the memory,
  // but converting each value between Number and BigInt in the loop measured slower.
  const values = new BigInt64Array(n);
  let value = x;
  for (let i = 0; i < n; i++) {
    if (i > 0) value = (a * value + b) % c;
    values[i] = value;
  }

  let windowSum = 0n;                                 // BigInt: a sum can reach 10^16 > 2^53
  for (let i = 0; i < k; i++) windowSum += values[i]; // the first window, built directly
  let answer = windowSum;
  for (let right = k; right < n; right++) {
    windowSum += values[right];                       // the new value enters on the right
    windowSum -= values[right - k];                   // the oldest value leaves on the left
    answer ^= windowSum;
  }
  return answer;
}

process.stdout.write(main().toString() + '\n');
```

#### Time complexity

**O(n)**: n − 1 generator steps, k additions for the first window, and n − k slides of three operations each: at most about 4n operations whatever k is. Each value is touched once when it enters and once when it leaves.

Measured on the official test, whole program, over several runs: Java 0.16–0.22 s, JavaScript 0.30–0.37 s.

#### Space complexity

**O(n)**: 4 bytes per value, 40 MB at n = 10^7. Measured: 79 MB for the Java process, about 40 MB of which is the JVM itself. The JavaScript version stores a `BigInt64Array` (80 MB, 125 MB measured): an `Int32Array` would halve that, but converting each value to BigInt inside the loop measured slower (0.4–0.7 s).

#### The bridge to the next approach

> "At step `right` I read only `values[right]` and `values[right − k]`; anything older is dead weight. The usual fix is a ring buffer of the last k values, but k can be n, so that is still 40 MB. Here there's a better trick: the leaving value is just what the generator produced k steps ago. A second copy of the generator, started k steps later, produces exactly the leaving values, in order. No array at all."

### Approach 3: Rolling sum with a second generator, O(1) memory

#### What I say out loud

> "Two copies of the same generator. `entering` produces the value joining on the right. `leaving` also starts at x_1 but only starts moving once the first window is built, so it always holds the value k positions behind: the one falling off the left. Same update as before, O(1) memory, at most 2n generator steps."

#### Intuition

The generator is deterministic, so "remember the value from k steps ago" can become "recompute it": two cursors on the same sequence, k apart, moving together.

```text
right = 3:                      right = 4:
index:  0   1   2   3   4   5   index:  0   1   2   3   4   5
value:  3   6  10   8   9   3   value:  3   6  10   8   9   3
        ^           ^                       ^           ^
     leaving     entering                leaving     entering
```

This is the one design choice in the problem:

| Way to know values[right − k] | Extra memory | Extra time | Works when |
|---|---|---|---|
| Store the whole array (Approach 2) | 4n bytes, 40 MB | none | always |
| Ring buffer of the last k values | 4k bytes, up to 40 MB | none | always, even for input that cannot be replayed |
| Second generator k steps behind | O(1) | up to n − k more generator steps | the values can be recomputed cheaply |

#### Algorithm

1. `entering = x`, `leaving = x`, `windowSum = 0`.
2. k times: `windowSum += entering`, then advance `entering`.
3. `answer = windowSum`.
4. For `right` from k to n − 1: `windowSum += entering − leaving`; `answer ^= windowSum`; advance both.
5. Print `answer`.

#### Why it is correct

- **Invariant:** at the start of the iteration for `right`, `entering` = `values[right]` and `leaving` = `values[right − k]`. After step 2, `entering` has advanced k times from x_1 (so it is `values[k]`) and `leaving` is `values[0]`: true for `right = k`. Each iteration advances both by one.
- With that invariant, step 4 is exactly Approach 2's update, so the same argument applies.
- The final iteration advances both once more; those values are never used.

#### Dry run

Input `6 3` / `3 5 2 11` (values 3 6 10 8 9 3).

| Step | entering (used) | leaving (used) | windowSum | answer |
|---|---|---|---|---|
| build, right = 0 | 3 | | 3 | |
| build, right = 1 | 6 | | 9 | |
| build, right = 2 | 10 | | 19 | 19 |
| right = 3 | 8 | 3 | 24 | 11 |
| right = 4 | 9 | 6 | 27 | 16 |
| right = 5 | 3 | 10 | 20 | 4 |

After the last row the generators advance to 6 and 8, unused. Prints `4`.

#### Java code

```java title="Approach 3: rolling sum with a second generator"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.StringTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        StringTokenizer line1 = new StringTokenizer(in.readLine());
        int n = Integer.parseInt(line1.nextToken());
        int k = Integer.parseInt(line1.nextToken());
        StringTokenizer line2 = new StringTokenizer(in.readLine());
        long x = Long.parseLong(line2.nextToken());
        long a = Long.parseLong(line2.nextToken());
        long b = Long.parseLong(line2.nextToken());
        long c = Long.parseLong(line2.nextToken());

        // Two copies of the generator. "entering" walks ahead and produces the value that
        // joins the window; "leaving" starts over from x_1 and stays exactly k values behind.
        long entering = x;                          // the value at index right
        long leaving = x;                           // the value at index right - k
        long windowSum = 0;                         // long: a sum can reach 10^16
        for (int right = 0; right < k; right++) {   // the first window, indices 0 .. k-1
            windowSum += entering;
            entering = (a * entering + b) % c;
        }
        long answer = windowSum;
        for (int right = k; right < n; right++) {
            windowSum += entering - leaving;        // values[right] enters, values[right-k] leaves
            answer ^= windowSum;
            entering = (a * entering + b) % c;      // a * value <= 10^18: fits a long
            leaving = (a * leaving + b) % c;        // replays the same sequence, k steps later
        }
        System.out.println(answer);
    }
}
```

#### JavaScript code

```javascript title="Approach 3: rolling sum with a second generator"
// Approach 3: rolling sum with two copies of the generator, O(1) memory.
function main() {
  const numbers = require('fs').readFileSync(0, 'utf8').trim().split(/\s+/);
  const n = Number(numbers[0]);                       // counts stay ordinary Numbers
  const k = Number(numbers[1]);
  const [x, a, b, c] = numbers.slice(2, 6).map(BigInt); // a * value reaches 10^18 > 2^53: BigInt

  let entering = x;                                   // the value at index right
  let leaving = x;                                    // the value at index right - k
  let windowSum = 0n;                                 // BigInt: a sum can reach 10^16 > 2^53
  for (let right = 0; right < k; right++) {           // the first window, indices 0 .. k-1
    windowSum += entering;
    entering = (a * entering + b) % c;
  }
  let answer = windowSum;
  for (let right = k; right < n; right++) {
    windowSum += entering - leaving;                  // values[right] enters, values[right-k] leaves
    answer ^= windowSum;
    entering = (a * entering + b) % c;
    leaving = (a * leaving + b) % c;                  // the same sequence, k steps behind
  }
  return answer;
}

process.stdout.write(main().toString() + '\n');
```

#### Time complexity

**O(n)**: k build steps plus n − k slides, with k + 2(n − k) = 2n − k ≤ 2n generator steps in total. The generator (a multiply and a modulo) is the most expensive operation here, so this does up to twice Approach 2's arithmetic, but it never touches a large array.

Measured on the official test, whole program, over several runs: Java 0.13–0.14 s, JavaScript 0.24–0.30 s. In Java it is the fastest version: skipping 40 MB of memory traffic outweighs the extra arithmetic.

#### Space complexity

**O(1)**: five numbers. Measured: 40 MB for the Java process (the JVM's own baseline), 49 MB for Node.

## 5. Comparison table

n is the number of values, k the window size. Times are Java, whole program, on the official test with n = 10^7, k = 5 · 10^6. Nothing here is randomized or hashed, so expected and worst case agree.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| Alt. Every window from scratch | O(n · k) | O(n²) at k ≈ n/2; 23.5 s already at n = 10^6 | O(n), 40 MB |
| 1. Prefix sums | O(n) | O(n); 0.17–0.28 s | O(n), 80 MB |
| 2. Rolling sum, stored array | O(n) | O(n); 0.16–0.22 s | O(n), 40 MB |
| 3. Rolling sum, second generator | O(n) | O(n), ≤ 2n generator steps; 0.13–0.14 s | O(1) |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| Alt. From scratch | The definition | Quadratic near k = n/2 | Baseline, and test oracle |
| 1. Prefix sums | Any window, any k, in O(1) after one pass | Most memory | Many queries with different window sizes |
| 2. Rolling sum, array | Simplest O(n); works for any array | Stores n values | The standard interview answer |
| 3. Second generator | O(1) memory; fastest measured | Needs input that can be recomputed | Tight memory, or "can you avoid the array?" |

## 6. Which solution to give, and when to stop optimizing

**The solution I recommend:** Approach 2. It is the fixed-size sliding window in its plainest form, it works for any array (not just this generator), and at about 0.2 s and 40 MB it is far within the limits. After coding it I would add one sentence: "the leaving value can also be regenerated by a second generator k steps behind, which makes memory O(1)."

**When another is better:** Approach 3 when memory is tight or the interviewer asks for O(1) extra space; it is also a fine submission, the fastest measured. Approach 1 when the same data must answer many window sizes (section 10).

**Is it optimal?** I know of no way to avoid generating every value: the "mod c" in each step breaks the algebra that could give a closed form for sums of the sequence, and no interviewer expects one. So O(n) time with O(1) memory is where to stop. The remaining risks are types (`long` sum and product; BigInt in JavaScript) and counting the windows correctly.

## 7. Interview script: code it and test it

### What I say while coding

> "Values are at most 10^9, so `int[]`; the generator multiplies in `long` because a · value can be 10^18."

> "x_1 is x itself, so I only apply the formula when `i > 0`."

> "The first window is built before the loop and `answer` starts at its sum, not at 0, so it is counted exactly once."

> "`right` goes from k to n − 1, removing `values[right − k]`: that's n − k slides plus the first window, n − k + 1 windows."

### Testing out loud

**Example 1:** the dry-run table: 19, 24, 27, 20, XOR 4.

**k = 1 (`5 1` / `3 5 2 11`):** each slide adds one value and removes the previous one, so each "sum" is a single value: 14.

**k = n (`4 4` / `10 0 7 8`):** the slide loop never runs; the answer is the first window, 31. x_1 = 10 stays 10 although c = 8.

**n = 1 (official `1 1` / `1 1 1 1`):** the formula is never applied, so it prints 1; reducing x mod c would print 0.

**Sums above 2^53:** with n = k = 10^7, x = 10^9, a = 0, b = 999,999,999, c = 10^9, the only window sum is 9,999,999,990,000,001, which checks the Java `long` and the JavaScript BigInt.

Outputs my programs printed (Java and JavaScript printed the same on every row, for every approach; the brute force only on rows with n ≤ 3,000):

| Input (line 1 / line 2) | What it checks | Output |
|---|---|---|
| `6 3` / `3 5 2 11` | Example 1 | 4 |
| `5 1` / `3 5 2 11` | k = 1 | 14 |
| `4 4` / `10 0 7 8` | k = n, x > c | 31 |
| `100 20` / `3 7 1 997` | official test 1 | 13949 |
| `1 1` / `1 1 1 1` | official test 3: n = 1, x = c | 1 |
| `10000000 5000000` / `333333333 7 1 999999937` | official test 2: largest n | 2499395541124307 |
| `8 3` / `4 3 1 10` | a repeating sequence 4 3 0 1 | 13 |
| `5 2` / `1000000000 5 5 1` | c = 1: 10^9, then zeros | 1000000000 |
| `3 2` / `7 0 0 5` | a = b = 0: 7, 0, 0 | 7 |
| `10000000 10000000` / `1000000000 0 999999999 1000000000` | one window above 2^53 | 9999999990000001 |
| `10000000 9500000` / `999999999 1 999999999 1000000000` | many sums near 9.45 · 10^15 | 9449940459939664 |

The test file also runs every Java approach on 1,500 random small inputs against an independent brute force, and on more n = 10^7 inputs whose answers I computed separately with exact integers. The JavaScript programs ran on the same fixed inputs plus 300 random ones.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 3 min | x_1 not reduced, one output number, sizes and types |
| Ladder | 4 min | Brute force and its n²/4 cost, prefix sums, rolling sum, memory |
| Code | 5 min | Generator in `long`, `int[]`, first window, slide loop |
| Test | 3 min | Example 1 by table, k = 1, k = n, n = 1 with x ≥ c |
| Extra | 2 min | O(1) memory with a second generator; BigInt if asked about JavaScript |

If stuck, draw two neighbouring windows one above the other and circle what changes.

## 9. Interviewer challenges

### About types and limits

#### Why `long` for the sum? The values fit in an `int`.

**What they are testing:** whether you compute bounds instead of guessing.

**How to reason:** a sum's bound is (number of terms) × (largest term).

**What I say:** "One value is at most 10^9, but a window has up to 10^7 of them: 10^16, millions of times `Integer.MAX_VALUE`. With an `int` sum the official n = 10^7 test prints −547240749 instead of 2499395541124307; I ran it. The generator has the same issue, since a · value reaches 10^18."

**Nuance:** `long` holds about 9.2 · 10^18, plenty. The XOR of non-negative numbers below 2^54 is non-negative and below 2^54, so the answer never looks negative.

#### Would your code work in JavaScript as written?

**What they are testing:** knowledge of the language's number model, a classic source of silent wrong answers.

**How to reason:** a Number is a double (exact integers only up to 2^53 − 1), and `^` converts to 32 bits.

**What I say:** "Not with plain Numbers. Sums above 2^53 get rounded: on the one-big-window test a Number sum prints 9999999990992800 instead of 9999999990000001. `^` on Numbers keeps 32 bits: −547240749 on the official big test. And a · value up to 10^18 is rounded too; that one is sneaky, because the official tests use a = 7 or 1 and pass. So I use BigInt for the generator, the sum and the answer."

**Nuance:** BigInt and Number do not mix: `bigSum += someNumber` throws a TypeError, so each conversion is explicit (`BigInt(v)`, `Number(v)`).

### About memory and design

#### Your prefix-sum version uses 80 MB. Can you do better?

**What they are testing:** whether you can see which stored data is read again.

**How to reason:** for each stored entry, find the last time it is read.

**What I say:** "Each prefix entry is read once, so a running sum replaces the array: 40 MB for the values instead. And values[right − k] is read once, k steps after it was produced, so the last k values would do: a ring buffer. Since the values come from a formula, I don't need even that: a second generator started k steps later produces the leaving values. O(1) memory for up to n − k extra generator steps."

**Nuance:** that last trick needs input you can replay. For a real stream (sensor readings, packets) the ring buffer of size k is the answer.

#### Why does the problem ask for the XOR instead of printing every sum?

**What they are testing:** whether you understand the constraints, not just the words.

**How to reason:** count the bytes.

**What I say:** "Ten million sums of up to 17 digits is about 170 MB of output, and the array itself would be about 100 MB of input. The test would measure I/O, not the algorithm. The generator shrinks the input and the XOR folds every sum into one number the judge can compare."

**Nuance:** XOR is not a perfect fingerprint: two wrong sums can cancel out. That is why my own tests also compare against a brute force on many random inputs.

## 10. Follow-up questions the interviewer might ask

**"Return the largest window sum instead."**
Replace `answer ^= windowSum` with `best = max(best, windowSum)`, starting from the first window. Same O(n).

**"The values arrive from a stream and cannot be regenerated."**
A ring buffer: `buffer[i % k]` holds value i; the old value in a slot, just before it is overwritten, is the one leaving. O(n) time, O(k) memory, and with arbitrary data each value has to be remembered somewhere until it leaves.

**"Answer q queries, each with its own window size k_j."**
Build the prefix array once (O(n)); each query is then n − k_j + 1 subtractions with no regeneration. A query for a single range is O(1): that is [[cses-static-range-sum-queries|Static Range Sum Queries]].

**"Compute the minimum of each window instead."**
A minimum cannot be "subtracted" when its element leaves. A deque of indices with increasing values gives O(n): [[cses-sliding-window-minimum|Sliding Window Minimum]].

**"Compute the XOR, or the OR, of each window."**
XOR is undone by XORing again: [[cses-sliding-window-xor|Sliding Window Xor]]. OR cannot be undone (a bit set by two values stays set when one leaves), so it needs another state: [[cses-sliding-window-or|Sliding Window Or]].

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Judging the brute force by an easy k.** (n − k + 1) · k is about n at k = 1 or k = n, but n²/4 at k = n/2, which is what the official large test uses.
- **Bounding a sum by its largest value.** One value fits an `int`; 10^7 of them do not.
- **Reducing x mod c.** The formula starts at x_2.

### Implementation mistakes

> [!MISTAKE] An `int` window sum
> `int windowSum` overflows past 2^31 − 1: the official n = 10^7 test prints `-547240749` instead of `2499395541124307` (verified). Use `long`.

- **An `int` product in the generator.** `(int) a * (int) value` wraps around: the official big test prints `-9683390891626` (verified).
- **Reducing x mod c.** `long value = x % c` makes the official `1 1` / `1 1 1 1` print `0` instead of `1` (verified).
- **Missing the last window.** `for (s = 0; s + k < n; s++)` skips s = n − k: Example 1 prints `16` instead of `4` (verified).
- **Not counting the first window.** Starting `answer` at 0 and XORing only inside the slide loop: Example 1 prints `23` instead of `4` (verified).
- **JavaScript Numbers for the sums.** On the one-window test, a Number sum prints `9999999990992800` instead of `9999999990000001`; `^` on Number sums prints `-547240749` on the official big test (both verified).
- **JavaScript Numbers in the generator.** `(a * prev + b) % c` rounds once a · prev passes 2^53. It passes all three official tests, but `1000 10` / `999999999 999999999 999999999 999999937` prints `1846581203` instead of `541821905` (verified).
- **Mixing BigInt and Number.** Adding a Number to a BigInt sum throws "TypeError: Cannot mix BigInt and other types" (verified).

## 12. Pattern recognition

**The pattern:** a fixed-size sliding window with an invertible summary. If the summary (here a sum) can be updated by "add what enters, undo what leaves", each move is O(1) and all windows cost O(n). Prefix sums are the stored version of the same idea.

**Signals in the problem statement:**

- "every window of size k", "each block of k consecutive elements", "moving average".
- A summary with an inverse: sum (subtract), XOR (XOR again), counts (decrement).
- Large n with k up to n, which rules out O(n · k).

**Related problems in this list:**

- [[cses-sliding-window-xor|Sliding Window Xor]]: the same windows with XOR, which is its own inverse.
- [[cses-sliding-window-or|Sliding Window Or]]: OR has no inverse, so the leaving value needs different handling.
- [[cses-sliding-window-minimum|Sliding Window Minimum]]: no inverse either; a monotonic deque replaces subtraction.
- [[cses-static-range-sum-queries|Static Range Sum Queries]]: arbitrary ranges instead of a sliding one, by prefix sums.
- [[nc-minimum-size-subarray-sum|Minimum Size Subarray Sum]]: a window whose size changes with a condition.

**Takeaway:** for a fixed window, ask "what enters and what leaves?". If the summary can undo the leaving element, keep one running value; then ask what you really need to remember about the past.

### Practice exercises

Each solution is a method only. I tested each one against a brute force on 20,000 random arrays, with small values and with values up to ±10^9.

**Easy: busy windows.** Given integers (possibly negative) and k, count the windows of size k whose sum is at least t. For `4 -1 2 7 -3 5`, k = 3, t = 8: the sums are 5, 8, 6, 9, so the answer is 2.

> [!HINT] Hint
> One loop: add `a[right]`, subtract `a[right − k]` once `right ≥ k`, and test the sum once `right ≥ k − 1`.

```java title="Easy: count windows with sum at least t"
static int countWindowsAtLeast(int[] a, int k, long t) {
    long windowSum = 0;
    int count = 0;
    for (int right = 0; right < a.length; right++) {
        windowSum += a[right];                 // a[right] enters
        if (right >= k) {
            windowSum -= a[right - k];         // a[right - k] leaves
        }
        if (right >= k - 1 && windowSum >= t) { // a full window ends at right
            count++;
        }
    }
    return count;
}
```

**Medium: two shifts.** Each hour has a profit (possibly negative). Choose two non-overlapping shifts of exactly k consecutive hours with the largest total profit (n ≥ 2k). For `4 -1 2 7 -3 5` and k = 2, the window sums are 3, 1, 9, 4, 2 and the best pair is 3 + 9 = 12.

> [!HINT] Hint
> Compute all window sums with a rolling sum. Sweep the second shift's start from k upwards; the first shift can be any window starting at least k positions earlier, so keep the best of those seen so far.

```java title="Medium: two non-overlapping windows"
static long bestTwoWindows(int[] a, int k) {
    int windows = a.length - k + 1;
    long[] windowSum = new long[windows];      // windowSum[s] = a[s] + ... + a[s+k-1]
    long sum = 0;
    for (int i = 0; i < a.length; i++) {
        sum += a[i];
        if (i >= k) sum -= a[i - k];
        if (i >= k - 1) windowSum[i - k + 1] = sum;
    }
    long bestFirst = Long.MIN_VALUE;           // best window that ends before the second starts
    long best = Long.MIN_VALUE;
    for (int second = k; second < windows; second++) {
        bestFirst = Math.max(bestFirst, windowSum[second - k]); // the first may start at second - k
        best = Math.max(best, bestFirst + windowSum[second]);
    }
    return best;
}
```

**Hard: flexible window.** Find the largest sum of a contiguous block whose length is between lo and hi (1 ≤ lo ≤ hi ≤ n); values may be negative. For `4 -1 2 7 -3 5`, lo = 2, hi = 3, the answer is 9 (`2 7`, or `7 -3 5`).

> [!HINT] Hint
> A block ending before index `end` sums to prefix[end] − prefix[start], with start in [end − hi, end − lo]. For each end you need the smallest prefix[start] in a range that slides right by one: a sliding window minimum, kept in a deque of starts with increasing prefix values.

```java title="Hard: best block with length between lo and hi"
static long bestWindowBetween(int[] a, int lo, int hi) {
    int n = a.length;
    long[] prefix = new long[n + 1];           // prefix[i] = a[0] + ... + a[i-1]
    for (int i = 0; i < n; i++) prefix[i + 1] = prefix[i] + a[i];
    int[] deque = new int[n + 1];              // start indices, prefix values increasing
    int head = 0, tail = 0;
    long best = Long.MIN_VALUE;
    for (int end = lo; end <= n; end++) {      // the block is a[start .. end-1]
        int newest = end - lo;                 // this start just became allowed
        while (tail > head && prefix[deque[tail - 1]] >= prefix[newest]) tail--;
        deque[tail++] = newest;
        if (deque[head] < end - hi) head++;    // the oldest start is now too far back
        best = Math.max(best, prefix[end] - prefix[deque[head]]);
    }
    return best;
}
```

A start whose prefix is at least a newer start's can never be the minimum again (the newer one is no larger and stays allowed longer), so it is dropped. Each start enters and leaves the deque once: O(n). Only one start becomes too old per step, so checking the front once is enough.

## 13. 60-second revision card

**Key insight:** neighbouring windows share k − 1 values. Add the one that enters, subtract the one that leaves.

**Invariant:** after processing `right`, `windowSum` = sum of `values[right − k + 1 .. right]`, and `answer` = XOR of the sums of all windows ending at k − 1 … right.

**Complexity:** O(n) time; 40 MB with the stored `int[]`, O(1) with a second generator; prefix sums 80 MB.

**Code skeleton:**

```java title="Sliding Window Sum, rolling sum"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.StringTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        StringTokenizer line1 = new StringTokenizer(in.readLine());
        int n = Integer.parseInt(line1.nextToken());
        int k = Integer.parseInt(line1.nextToken());
        StringTokenizer line2 = new StringTokenizer(in.readLine());
        long x = Long.parseLong(line2.nextToken());
        long a = Long.parseLong(line2.nextToken());
        long b = Long.parseLong(line2.nextToken());
        long c = Long.parseLong(line2.nextToken());
        int[] values = generate(n, x, a, b, c);

        long windowSum = 0;                         // long: a sum can reach 10^16
        for (int i = 0; i < k; i++) {
            windowSum += values[i];                 // the first window, built directly
        }
        long answer = windowSum;
        for (int right = k; right < n; right++) {
            windowSum += values[right];             // the new value enters on the right
            windowSum -= values[right - k];         // the oldest value leaves on the left
            answer ^= windowSum;
        }
        System.out.println(answer);
    }

    /** x_1 = x, x_i = (a * x_{i-1} + b) mod c. Every value is at most 10^9, so it fits an int. */
    static int[] generate(int n, long x, long a, long b, long c) {
        int[] values = new int[n];                  // 4 bytes * 10^7 = 40 MB at the limit
        long value = x;
        for (int i = 0; i < n; i++) {
            if (i > 0) {
                value = (a * value + b) % c;        // a * value <= 10^18: fits a long
            }
            values[i] = (int) value;
        }
        return values;
    }
}
```

**Main traps:**

- `long` for the sum (10^16) and the generator product (10^18); BigInt in JavaScript.
- x_1 = x, not x mod c.
- n − k + 1 windows: count the first, do not miss the last.

**What to say in one breath:** "Each window shares k − 1 values with the previous one, so I keep a running `long` sum, add the entering value, subtract the leaving one and XOR every sum into the answer: O(n) time, 40 MB for the values, or O(1) memory if a second generator replays the leaving values k steps behind."
