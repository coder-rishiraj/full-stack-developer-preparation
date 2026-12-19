---
problemId: cses-sliding-window-xor
title: Sliding Window Xor
source: cses
sourceUrl: https://cses.fi/problemset/task/3426
difficulty: easy
patterns: [sliding-window, bit-manipulation, prefix-sum]
relatedLessons: [a2-sliding-window, a13-xor-tricks, a13-and-or-xor, a2-prefix-suffix, a14-deriving-optimization]
companies: []
timeToSolve: 15
---

## 1. Problem restatement

A row of n light switches, each labelled with a number. A frame k switches wide slides from the left end to the right end, one switch at a time. At each position you combine the k visible numbers with **XOR** (bitwise exclusive or, `^` in Java and JavaScript): a bit of the result is 1 when an odd number of the k numbers have a 1 in that bit. With n numbers there are n − k + 1 frame positions, so n − k + 1 results. The program prints the XOR of all those results: one number.

In programming terms: for every *window* of k consecutive elements, compute the XOR of its elements; output the XOR of the n − k + 1 window XORs. This is a whole program: it reads standard input and writes standard output.

The array is not in the input; a formula (a *generator*) produces it from four numbers x, a, b, c:

- x_1 = x
- x_i = (a · x_(i−1) + b) mod c, for i = 2, 3, …, n

**Input:** the first line has n and k, the second line x, a, b and c. **Output:** one integer.

**Example 1**

- Input: `6 3` / `3 5 2 11`
- Output: `2`
- Why: the array is 3, 6, 10, 8, 9, 3 (x_2 = (5 · 3 + 2) mod 11 = 6, and so on). The window XORs are 3 ⊕ 6 ⊕ 10 = 15, 6 ⊕ 10 ⊕ 8 = 4, 10 ⊕ 8 ⊕ 9 = 11 and 8 ⊕ 9 ⊕ 3 = 2. Then 15 ⊕ 4 = 11, 11 ⊕ 11 = 0, 0 ⊕ 2 = 2.

**Example 2** (k = 1)

- Input: `5 1` / `3 5 2 11`
- Output: `14`
- Why: the array is 3, 6, 10, 8, 9; each window is one value, so the answer is the XOR of all values, 14.

**Example 3** (k = n, and a first value larger than c)

- Input: `4 4` / `10 0 7 8`
- Output: `13`
- Why: x_1 = 10 is used as it is, although c = 8; then x_2 = x_3 = x_4 = 7. The one window gives 10 ⊕ 7 ⊕ 7 ⊕ 7. Two of the 7s cancel, leaving 10 ⊕ 7 = 1010 ⊕ 0111 = 1101 = 13.

These examples are mine; the official tests are in section 7.

**What the problem statement guarantees**

- 1 ≤ k ≤ n ≤ 10^7.
- 0 ≤ x, a, b ≤ 10^9 and 1 ≤ c ≤ 10^9.
- Time limit: 1 second.

## 2. Practice first: try it before reading on

If you have not solved this yourself yet, stop here. The point is to see what XOR shares with addition, and the one place it behaves better. Everything below this section stays hidden until you ask for it.

**How to practise**

1. Set a timer for 15 minutes.
2. Write the slowest correct program; estimate its work at n = 10^7, k = 5 · 10^6.
3. Find a way to get each window's XOR in O(1), then check how much memory it takes.
4. Bonus: look at how many windows each element belongs to. What does that tell you about the final answer?

> [!HINT] Hint 1: a small nudge
> What is v ⊕ v? And what is w ⊕ v ⊕ v, for any w? Compare the XOR of the first window with the XOR of the second window.

> [!HINT] Hint 2: the kind of tool you need
> XOR undoes itself: XORing a value in a second time removes it. So a running XOR of the current window can be updated in O(1) when the window moves, exactly like a running sum, with no subtraction and no overflow.

> [!HINT] Hint 3: almost the whole plan
> XOR the first k values; the answer starts there. For each right end r = k, …, n − 1 (0-based), XOR in value[r] and value[r − k], then XOR the window value into the answer. To know value[r − k] without storing the array, run a second copy of the generator k steps behind. (Bonus route: value i ends up in the answer once if it lies in an odd number of windows, and not at all if even.)

**Check yourself before revealing the walkthrough**

- [ ] My program prints 2, 14 and 13 on the three examples
- [ ] I can explain why "removing" a value from a XOR is the same operation as adding it
- [ ] I know which numbers need 64 bits and which fit in 32
- [ ] I can say why the same trick would fail for OR

## 3. Interview script: understand the problem (≈2 min)

I treat it as if an interviewer had posed it. Most questions match [[cses-sliding-window-sum|Sliding Window Sum]]; the new ones are about what XOR changes.

**Me:** I generate n values, XOR each window of k consecutive values, and print the XOR of those n − k + 1 results. One number?

**Interviewer:** Yes.

**Me:** Is x_1 reduced mod c?

**Interviewer:** No, x_1 is x; the formula starts at x_2.

**Me:** Then every value is between 0 and 10^9, and 10^9 is below 2^30 = 1,073,741,824. XOR never creates a bit that is not in its inputs, so every window XOR, and the answer, is below 2^30 too: an `int`, with no overflow anywhere. That is the first difference from a sum. The generator still multiplies a · x_(i−1) up to 10^18, so that part stays in `long`.

**Me:** Example 1 by hand: values 3, 6, 10, 8, 9, 3 are 0011, 0110, 1010, 1000, 1001, 0011. First window: 0011 ⊕ 0110 = 0101, ⊕ 1010 = 1111 = 15. The others give 4, 11, 2, and 15 ⊕ 4 ⊕ 11 ⊕ 2 = 2.

**Me:** n up to 10^7 in one second: O(n · k) is out (2.5 · 10^13 at k = n/2), so I want O(n), ideally without a 40 MB array.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| 1 ≤ k ≤ n ≤ 10^7 | O(n · k) is too slow; aim for O(n). n `int`s are 40 MB. |
| 0 ≤ x, a, b ≤ 10^9, 1 ≤ c ≤ 10^9 | Values are below 2^30, so every XOR is too: `int`. The product a · x_(i−1) reaches 10^18: generator in `long`. |
| Time limit 1 s | About one multiply and one modulo per element is affordable. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| x_1 = x, not x mod c | x may be larger than c (Example 3); I never reduce it. |
| One output number | Each window still has to be accounted for, but output costs nothing. |
| Windows are exactly k consecutive elements | n − k + 1 windows. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| The memory limit is the usual CSES 512 MB | Not confirmed for this task; my recommended answer uses O(1) memory, so it does not matter. |
| The input has its two lines as described | My reader reads one line for n, k and one for x, a, b, c. |

### Edge cases I will keep in mind

- k = 1: the XOR of all values. k = n: one window, the XOR of all values again (Example 3).
- n = 1: the answer is x.
- Repeated values: equal values cancel inside a window (Example 3), and equal window results cancel in the answer (Example 1, where 11 appears twice).
- c = 1: every value after the first is 0.

## 4. Think out loud: from first idea to best solution

Throughout: **n** is the number of values, **k** the window size, **W = n − k + 1** the number of windows. In code the values are 0-based (`values[0]` is x_1); the window starting at s covers `values[s..s+k−1]`.

The running example, with each value in binary:

```text
index:        0      1      2      3      4      5
value:        3      6     10      8      9      3
binary:     0011   0110   1010   1000   1001   0011

s = 0:   [ 0011   0110   1010 ]                          XOR 1111 = 15
s = 1:          [ 0110   1010   1000 ]                   XOR 0100 =  4
s = 2:                 [ 1010   1000   1001 ]            XOR 1011 = 11
s = 3:                        [ 1000   1001   0011 ]     XOR 0010 =  2

answer = 15 XOR 4 XOR 11 XOR 2 = 2
```

Three facts about XOR carry the whole page (the [[a13-xor-tricks|XOR tricks lesson]] proves them):

- v ⊕ 0 = v, and **v ⊕ v = 0**: a value XORed in twice disappears.
- Order and grouping do not matter (it is commutative and associative).
- So XOR is its own inverse: to **remove** v from a XOR, XOR v again.

> [!NOTE] JavaScript numbers
> `^` on JavaScript Numbers works on 32-bit integers. Every value here is below 2^30, so every XOR fits and Numbers are exact: no BigInt is needed for the XOR itself. The generator is different: a · x_(i−1) reaches 10^18, beyond the 2^53 where a Number stops being exact. So the JavaScript programs run the generator in `BigInt` (literals end in `n`) and convert each value back with `Number(value)` before XORing. Mixing them without converting throws a TypeError (verified).

### Alternative: every window XORed from scratch

Far too slow for the largest tests (the same (n − k + 1) · k loop as in Sliding Window Sum, which measured 23.5 s at n = 10^6, k = 5 · 10^5), so not a numbered approach.

#### What I say out loud

> "The literal version: generate the array, XOR the k values of each window, XOR that into the answer. Correct by definition, (n − k + 1) · k operations, about 2.5 · 10^13 at k = n/2. My test oracle."

#### Intuition

Compute every window exactly as described, then combine.

#### Algorithm

1. Generate `values[0..n−1]` (generator in `long`, values stored as `int`).
2. `answer = 0`; for each start s from 0 to n − k: `w = 0`, XOR in `values[s..s+k−1]`, then `answer ^= w`.
3. Print `answer`.

#### Why it is correct

- Each window's XOR is computed from exactly its k values; each window is visited once (s = 0..n − k); XOR's order does not matter, so combining the results one at a time gives the XOR of all of them.

#### Dry run

Input `6 3` / `3 5 2 11`.

| s | Window | Window XOR | answer after |
|---|---|---|---|
| 0 | 3 6 10 | 15 | 15 |
| 1 | 6 10 8 | 4 | 11 |
| 2 | 10 8 9 | 11 | 0 |
| 3 | 8 9 3 | 2 | 2 |

Prints `2`. Window 2's result (11) cancels the running answer (11) to 0: that is the self-inverse property at work.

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
        System.out.println(xorOfWindowXorsFromScratch(values, k));
    }

    /** XORs every window of size k from scratch, then XORs those results together. */
    static int xorOfWindowXorsFromScratch(int[] values, int k) {
        int answer = 0;
        for (int start = 0; start + k <= values.length; start++) {
            int windowXor = 0;                      // every value is below 2^30, so is any XOR
            for (int i = start; i < start + k; i++) {
                windowXor ^= values[i];
            }
            answer ^= windowXor;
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
// Alternative: every window XORed from scratch (far too slow at n = 10^7).
function main() {
  const numbers = require('fs').readFileSync(0, 'utf8').trim().split(/\s+/);
  const n = Number(numbers[0]);
  const k = Number(numbers[1]);
  const [x, a, b, c] = numbers.slice(2, 6).map(BigInt); // a * value reaches 10^18 > 2^53: BigInt

  const values = new Int32Array(n);                   // every value is at most 10^9 < 2^30
  let value = x;
  for (let i = 0; i < n; i++) {
    if (i > 0) value = (a * value + b) % c;
    values[i] = Number(value);                        // back to a Number: ^ is exact below 2^31
  }

  let answer = 0;
  for (let start = 0; start + k <= n; start++) {
    let windowXor = 0;
    for (let i = start; i < start + k; i++) windowXor ^= values[i];
    answer ^= windowXor;
  }
  return answer;
}

process.stdout.write(main() + '\n');
```

#### Time complexity

**O(n · k)**: n − 1 generator steps, then W = n − k + 1 windows of k XORs each. W · k is about n at k = 1 or k = n and about n²/4 at k = n/2: 2.5 · 10^13 for n = 10^7.

#### Space complexity

**O(n)**: the `int` array, 40 MB at n = 10^7.

#### The bridge to the next approach

> "Like with sums, neighbouring windows share k − 1 values. For range sums the tool is prefix sums. XOR has the same structure (an operation with an inverse), so prefix XORs should work the same way."

### Approach 1: Prefix XOR

#### What I say out loud

> "prefix[i] is the XOR of the first i values, prefix[0] = 0. The window starting at s is prefix[s + k] ⊕ prefix[s]: everything before the window appears in both and cancels. Two passes, O(n), and because XORs fit in 32 bits the array is `int[]`, 40 MB instead of the 80 MB that prefix sums needed."

#### Intuition

prefix[s + k] = (x_1 ⊕ … ⊕ x_s) ⊕ (window). XORing with prefix[s] = x_1 ⊕ … ⊕ x_s cancels the first part. With sums the inverse is subtraction; with XOR it is XOR. [[cses-range-xor-queries|Range Xor Queries]] uses exactly this for arbitrary ranges, and the [[a2-prefix-suffix|prefix sums lesson]] explains why it needs an invertible operation.

```text
index:        0      1      2      3      4      5
value:        3      6     10      8      9      3
prefix:   0      3      5     15      7     14     13
         p0     p1     p2     p3     p4     p5     p6

window s = 1 = prefix[4] XOR prefix[1] = 0111 XOR 0011 = 0100 = 4
```

#### Algorithm

1. `prefix[0] = 0`; for i = 1..n, generate x_i and set `prefix[i] = prefix[i − 1] ^ x_i`.
2. `answer = 0`; for s = 0..n − k: `answer ^= prefix[s + k] ^ prefix[s]`.
3. Print `answer`.

#### Why it is correct

- **Invariant:** `prefix[i]` = x_1 ⊕ … ⊕ x_i (true for i = 0, the empty XOR, and each step XORs in exactly x_i).
- **Each window is exact:** prefix[s + k] ⊕ prefix[s] contains x_1..x_s twice (they cancel) and x_(s+1)..x_(s+k) once.
- **Each window is used once.**

#### Dry run

Input `6 3` / `3 5 2 11`. Step 1 builds `prefix` = 0, 3, 5, 15, 7, 14, 13 (for example prefix[2] = 3 ⊕ 6 = 5). Step 2:

| s | prefix[s + 3] ⊕ prefix[s] | Window XOR | answer after |
|---|---|---|---|
| 0 | 15 ⊕ 0 | 15 | 15 |
| 1 | 7 ⊕ 3 | 4 | 11 |
| 2 | 14 ⊕ 5 | 11 | 0 |
| 3 | 13 ⊕ 15 | 2 | 2 |

Prints `2`.

#### Java code

```java title="Approach 1: prefix XOR (40 MB at n = 10^7)"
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

        // prefix[i] = x_1 ^ x_2 ^ ... ^ x_i (the XOR of the first i values); prefix[0] = 0.
        int[] prefix = new int[n + 1];              // 4 bytes * (10^7 + 1) = 40 MB at the limit
        long value = x;
        for (int i = 1; i <= n; i++) {
            if (i > 1) {
                value = (a * value + b) % c;        // a * value <= 10^18: fits a long
            }
            prefix[i] = prefix[i - 1] ^ (int) value;
        }

        int answer = 0;
        for (int start = 0; start + k <= n; start++) {
            answer ^= prefix[start + k] ^ prefix[start];   // XOR of the window starting at start
        }
        System.out.println(answer);
    }
}
```

#### JavaScript code

```javascript title="Approach 1: prefix XOR"
// Approach 1: prefix XOR.
function main() {
  const numbers = require('fs').readFileSync(0, 'utf8').trim().split(/\s+/);
  const n = Number(numbers[0]);
  const k = Number(numbers[1]);
  const [x, a, b, c] = numbers.slice(2, 6).map(BigInt); // a * value reaches 10^18 > 2^53: BigInt

  // prefix[i] = XOR of the first i values; prefix[0] = 0. 4 bytes each: 40 MB at n = 10^7.
  const prefix = new Int32Array(n + 1);
  let value = x;
  for (let i = 1; i <= n; i++) {
    if (i > 1) value = (a * value + b) % c;
    prefix[i] = prefix[i - 1] ^ Number(value);        // every XOR stays below 2^30
  }

  let answer = 0;
  for (let start = 0; start + k <= n; start++) {
    answer ^= prefix[start + k] ^ prefix[start];      // XOR of the window starting at start
  }
  return answer;
}

process.stdout.write(main() + '\n');
```

#### Time complexity

**O(n)**: n generator steps with one XOR each, then W ≤ n windows with two XORs each. Measured on the official test (n = 10^7, k = 5 · 10^6), whole program: Java 0.16–0.17 s, JavaScript 0.29–0.36 s.

#### Space complexity

**O(n)**: n + 1 `int`s, 40 MB at n = 10^7. Measured peak memory: 78 MB for the Java process, 87 MB for Node.

#### The bridge to the next approach

> "Window s reads prefix[s] and prefix[s + k] once and never again, so a running XOR of the current window replaces the array. To remove the value leaving the window I XOR it in again. And I don't need to store the values to know which one is leaving: the generator is deterministic, so a second copy started k steps later replays them."

### Approach 2: Rolling XOR with a second generator (recommended)

#### What I say out loud

> "One running value, `windowXor`. When the window moves right, the entering value is XORed in and the leaving value is XORed in too, which removes it, because v ⊕ v = 0. The leaving value comes from a second copy of the generator that runs k steps behind the first. O(n) time, O(1) memory, all in `int` except the generator's product."

#### Intuition

A running XOR works like a row of light switches, one per bit: XORing a value flips the switches of its 1-bits. Flipping the same switches again restores them. So adding a value and removing it are the same action.

```text
right = 3: windowXor holds 3 ^ 6 ^ 10                 = 1111 (15)
  8 enters:   1111 ^ 1000 = 0111                        (7: 3 ^ 6 ^ 10 ^ 8)
  3 leaves:   0111 ^ 0011 = 0100                        (4: 6 ^ 10 ^ 8)

index:  0   1   2   3   4   5
value:  3   6  10   8   9   3
        ^           ^
     leaving     entering
```

The second-generator idea is the same as in [[cses-sliding-window-sum|Sliding Window Sum]], whose Approach 3 compares it with storing the array or a ring buffer. With a stored array the loop would be `w ^= values[right] ^ values[right − k]`, 40 MB.

```mermaid title="One step of the rolling XOR"
flowchart LR
    A["windowXor of the window ending at right - 1"] --> B["windowXor ^= entering"]
    B --> C["windowXor ^= leaving (cancels it)"]
    C --> D["answer ^= windowXor"]
    D --> E["advance both generators"]
    E --> F{"right + 1 < n?"}
    F -- yes --> A
    F -- no --> G(["print answer"])
```

#### Algorithm

1. `entering = x`, `leaving = x`, `windowXor = 0`.
2. k times: `windowXor ^= entering`, then advance `entering` with the formula.
3. `answer = windowXor`.
4. For `right` from k to n − 1: `windowXor ^= entering`; `windowXor ^= leaving`; `answer ^= windowXor`; advance both generators.
5. Print `answer`.

#### Why it is correct

- **Generator invariant:** at the start of the iteration for `right`, `entering` = `values[right]` and `leaving` = `values[right − k]`. After step 2, `entering` has advanced k times (it is `values[k]`) and `leaving` is `values[0]`; each iteration advances both by one.
- **Window invariant:** after the iteration for `right`, `windowXor` = XOR of `values[right − k + 1 .. right]`. The iteration XORs in `values[right]`, which joins, and `values[right − k]`, which was in the old window exactly once, so XORing it again cancels it.
- **Every window is XORed into the answer once:** the first at step 3, then one per `right`: 1 + (n − k) = W.

The 20-second version: "XOR is its own inverse, so I keep a running XOR of the window and, when it slides, XOR in both the entering and the leaving value. A second generator k steps behind supplies the leaving value, so memory is O(1); time is O(n) with at most 2n generator steps."

#### Dry run

Input `6 3` / `3 5 2 11` (values 3 6 10 8 9 3).

| Step | entering | leaving | windowXor (binary) | windowXor | answer |
|---|---|---|---|---|---|
| build, right = 0 | 3 | | 0011 | 3 | |
| build, right = 1 | 6 | | 0101 | 5 | |
| build, right = 2 | 10 | | 1111 | 15 | 15 |
| right = 3 | 8 | 3 | 1111 ^ 1000 ^ 0011 = 0100 | 4 | 11 |
| right = 4 | 9 | 6 | 0100 ^ 1001 ^ 0110 = 1011 | 11 | 0 |
| right = 5 | 3 | 10 | 1011 ^ 0011 ^ 1010 = 0010 | 2 | 2 |

Prints `2`.

#### Java code

```java title="Approach 2: rolling XOR with a second generator (recommended)"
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

        // Two copies of the generator: "entering" produces the value that joins the window,
        // "leaving" replays the same sequence from x_1 and stays exactly k values behind.
        long entering = x;                          // the value at index right
        long leaving = x;                           // the value at index right - k
        int windowXor = 0;
        for (int right = 0; right < k; right++) {   // the first window, indices 0 .. k-1
            windowXor ^= (int) entering;
            entering = (a * entering + b) % c;
        }
        int answer = windowXor;
        for (int right = k; right < n; right++) {
            windowXor ^= (int) entering;            // the new value enters
            windowXor ^= (int) leaving;             // XOR again with the old one: it cancels out
            answer ^= windowXor;
            entering = (a * entering + b) % c;      // a * value <= 10^18: fits a long
            leaving = (a * leaving + b) % c;
        }
        System.out.println(answer);
    }
}
```

#### JavaScript code

```javascript title="Approach 2: rolling XOR with a second generator"
// Approach 2: rolling XOR with two copies of the generator, O(1) memory.
function main() {
  const numbers = require('fs').readFileSync(0, 'utf8').trim().split(/\s+/);
  const n = Number(numbers[0]);
  const k = Number(numbers[1]);
  const [x, a, b, c] = numbers.slice(2, 6).map(BigInt); // a * value reaches 10^18 > 2^53: BigInt

  let entering = x;                                   // the value at index right
  let leaving = x;                                    // the value at index right - k
  let windowXor = 0;                                  // a Number: XORs stay below 2^30
  for (let right = 0; right < k; right++) {           // the first window, indices 0 .. k-1
    windowXor ^= Number(entering);
    entering = (a * entering + b) % c;
  }
  let answer = windowXor;
  for (let right = k; right < n; right++) {
    windowXor ^= Number(entering);                    // the new value enters
    windowXor ^= Number(leaving);                     // XOR again with the old one: it cancels out
    answer ^= windowXor;
    entering = (a * entering + b) % c;
    leaving = (a * leaving + b) % c;                  // the same sequence, k steps behind
  }
  return answer;
}

process.stdout.write(main() + '\n');
```

#### Time complexity

**O(n)**: k build steps and n − k slides, with k + 2(n − k) = 2n − k ≤ 2n generator steps and a few XORs each. Measured on the official test, whole program, over several runs: Java 0.14–0.15 s, JavaScript 0.26–0.47 s.

#### Space complexity

**O(1)**: a handful of variables. Measured: 40 MB for the Java process (the JVM's baseline), 49 MB for Node.

#### The bridge to the next approach

> "There's one more thing XOR allows that sums don't. The answer is a XOR of window XORs, which is just a XOR of values, with each value appearing once per window that contains it. Pairs cancel, so a value survives only if it is in an odd number of windows. If I can count that number in O(1), I need just one generator and no window at all."

### Approach 3: Count the windows each value is in (one generator, O(1) memory)

#### What I say out loud

> "Flatten the whole answer: it is the XOR, over all windows, of the values in each window. Value i appears once for every window that contains it. Since v ⊕ v = 0, an even number of copies vanishes and an odd number leaves one copy. So the answer is the XOR of the values that lie in an odd number of windows, and that count is a short formula in i, n and k."

#### Intuition

Count how many windows cover each index in Example 1 (n = 6, k = 3):

```text
index:          0    1    2    3    4    5
value:          3    6   10    8    9    3
s = 0:       [  x    x    x ]
s = 1:            [  x    x    x ]
s = 2:                 [  x    x    x ]
s = 3:                      [  x    x    x ]
windows:        1    2    3    3    2    1
odd?           yes  no   yes  yes  no   yes

answer = 3 ^ 10 ^ 8 ^ 3 = 2
```

The counts rise by one per index, stay flat at the top, then fall: a trapezoid. Index i is covered by the windows whose start s satisfies i − k + 1 ≤ s ≤ i (the window reaches i) and 0 ≤ s ≤ n − k (the window exists). The count of such s is the smallest of four limits:

- **i + 1**: only starts 0..i can reach i;
- **k**: only k starts are close enough;
- **n − k + 1**: there are only that many windows;
- **n − i**: only starts that leave room up to the end can reach i.

So `windows(i) = min(i + 1, k, n − k + 1, n − i)`.

#### Algorithm

1. `answer = 0`, `value = x`.
2. For i from 0 to n − 1: if i > 0, advance `value`; if `min(i + 1, k, n − k + 1, n − i)` is odd, `answer ^= value`.
3. Print `answer`.

#### Why it is correct

- **The answer as a XOR of values:** the answer is the XOR over windows of (the XOR over the window's values). Because XOR is commutative and associative, this equals the XOR of every (window, value-in-window) pair, which is each value repeated once per window containing it.
- **Cancelling:** v repeated m times XORs to v if m is odd and to 0 if m is even.
- **The count:** the starts covering index i form the range max(0, i − k + 1)..min(i, n − k), which has min(i, n − k) − max(0, i − k + 1) + 1 elements. Writing that out case by case gives exactly min(i + 1, k, n − k + 1, n − i). The test file checks this program against a brute force on 1,500 random inputs, which would catch a wrong count.

#### Dry run

Input `6 3` / `3 5 2 11`.

| i | value | i + 1 | k | n − k + 1 | n − i | windows | answer after |
|---|---|---|---|---|---|---|---|
| 0 | 3 | 1 | 3 | 4 | 6 | 1 (odd) | 3 |
| 1 | 6 | 2 | 3 | 4 | 5 | 2 | 3 |
| 2 | 10 | 3 | 3 | 4 | 4 | 3 (odd) | 9 |
| 3 | 8 | 4 | 3 | 4 | 3 | 3 (odd) | 1 |
| 4 | 9 | 5 | 3 | 4 | 2 | 2 | 1 |
| 5 | 3 | 6 | 3 | 4 | 1 | 1 (odd) | 2 |

Prints `2`.

#### Java code

```java title="Approach 3: count the windows that contain each value"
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

        int answer = 0;
        long value = x;
        for (int i = 0; i < n; i++) {
            if (i > 0) {
                value = (a * value + b) % c;        // a * value <= 10^18: fits a long
            }
            // The windows that contain index i: at most i + 1 (that many start at or before i),
            // at most k (one per position inside a window), at most n - k + 1 (all windows),
            // at most n - i (that many end at or after i). The count is the smallest of the four.
            int windows = Math.min(Math.min(i + 1, k), Math.min(n - k + 1, n - i));
            if (windows % 2 == 1) {
                answer ^= (int) value;              // an odd count leaves one copy; even cancels
            }
        }
        System.out.println(answer);
    }
}
```

#### JavaScript code

```javascript title="Approach 3: count the windows that contain each value"
// Approach 3: count the windows that contain each value; keep the values with an odd count.
function main() {
  const numbers = require('fs').readFileSync(0, 'utf8').trim().split(/\s+/);
  const n = Number(numbers[0]);
  const k = Number(numbers[1]);
  const [x, a, b, c] = numbers.slice(2, 6).map(BigInt); // a * value reaches 10^18 > 2^53: BigInt

  let answer = 0;
  let value = x;
  for (let i = 0; i < n; i++) {
    if (i > 0) value = (a * value + b) % c;
    // how many windows contain index i: the smallest of four limits (see the page)
    const windows = Math.min(i + 1, k, n - k + 1, n - i);
    if (windows % 2 === 1) answer ^= Number(value);  // an odd count leaves one copy; even cancels
  }
  return answer;
}

process.stdout.write(main() + '\n');
```

#### Time complexity

**O(n)**: exactly n − 1 generator steps (half the worst case of Approach 2) and an O(1) formula per index. Measured on the official test, whole program, over several runs: Java 0.13–0.14 s, JavaScript 0.27–0.41 s. That is only a little faster than Approach 2, not twice as fast: the generator's multiply and modulo dominate both, and the two generators of Approach 2 do not depend on each other, so the processor most likely overlaps their work.

#### Space complexity

**O(1)**. Measured: 40 MB (Java process baseline), 49 MB (Node).

## 5. Comparison table

n is the number of values, k the window size. Times: Java, whole program, official test with n = 10^7, k = 5 · 10^6. Nothing is randomized or hashed, so expected and worst case agree.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| Alt. Every window from scratch | O(n · k) | O(n²) at k ≈ n/2 | O(n), 40 MB |
| 1. Prefix XOR | O(n) | O(n); 0.16–0.17 s | O(n), 40 MB |
| 2. Rolling XOR, second generator | O(n) | O(n), ≤ 2n generator steps; 0.14–0.15 s | O(1) |
| 3. Count windows per value | O(n) | O(n), n generator steps; 0.13–0.14 s | O(1) |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| Alt. From scratch | The definition | Quadratic near k = n/2 | Baseline and test oracle |
| 1. Prefix XOR | Any range in O(1) after one pass | 40 MB | Many window sizes or arbitrary ranges on the same data |
| 2. Rolling XOR | The standard sliding window; O(1) memory; works with a stored array too | Needs the leaving value (replayed here) | The interview answer |
| 3. Count per value | One generator; no window state at all | Only works because the final combine is also XOR; an off-by-one in the formula is easy | As the follow-up insight, or when the leaving value cannot be recomputed and memory is tight |

## 6. Which solution to give, and when to stop optimizing

**The solution I recommend:** Approach 2. It is the sliding window the problem is about, it shows you understand why XOR can be "undone", it needs O(1) memory, and it transfers directly to sums, counts and other invertible summaries. If time remains, mention Approach 3 as the deeper observation: it is elegant, but it depends on the final combination being XOR too, so it does not transfer (with "print the largest window XOR", it would not work).

**When another is better:** Approach 3 when the values arrive as a stream that cannot be replayed and memory is tight: it never needs the leaving value. Approach 1 when the same data answers many window sizes.

**Is it optimal?** I know of no way to avoid generating each value (the "mod c" defeats closed forms), so O(n) time and O(1) memory is the place to stop.

## 7. Interview script: code it and test it

### What I say while coding

> "Values are below 2^30, so the XORs are `int`. Only the generator needs `long`: a · value reaches 10^18."

> "x_1 is x itself; the formula starts at the second value."

> "The answer starts at the first window's XOR, then each slide XORs one window in: n − k + 1 windows."

> "Removing the leaving value is `^=`, not `-=`. Writing `-=` would be a sum habit and wrong here."

### Testing out loud

**Example 1:** the dry-run table: 15, 4, 11, 2, answer 2.

**k = 1:** each slide XORs in the new value and the previous one, so each window XOR is a single value: Example 2 gives 14.

**k = n:** no slides; the answer is the XOR of everything. In Example 3 the three 7s leave one 7, so 10 ⊕ 7 = 13.

**n = 2, k = 1 (official `2 1` / `2 3 4 5`):** values 2 and (3 · 2 + 4) mod 5 = 0, answer 2.

**All windows equal:** `4 2` / `5 1 0 9` gives 5, 5, 5, 5; every window XOR is 0, so the answer is 0.

Outputs my programs printed (Java and JavaScript printed the same on every row, for every approach; the brute force only on rows with n ≤ 3,000):

| Input (line 1 / line 2) | What it checks | Output |
|---|---|---|
| `6 3` / `3 5 2 11` | Example 1 | 2 |
| `5 1` / `3 5 2 11` | k = 1 | 14 |
| `4 4` / `10 0 7 8` | k = n, x > c | 13 |
| `100 20` / `3 7 1 997` | official test 1 | 1019 |
| `2 1` / `2 3 4 5` | official test 3 | 2 |
| `10000000 5000000` / `333333333 7 1 999999937` | official test 2: largest n | 62874861 |
| `1 1` / `1 1 1 1` | n = 1, x = c | 1 |
| `4 2` / `5 1 0 9` | every window XOR is 0 | 0 |
| `8 3` / `4 3 1 10` | a repeating sequence 4 3 0 1 | 3 |
| `5 2` / `1000000000 5 5 1` | c = 1: 10^9, then zeros | 1000000000 |
| `10000000 10000000` / `1000000000 0 999999999 1000000000` | one window: 10^9 and 9,999,999 copies of 999,999,999 | 1023 |
| `10000000 9999999` / `7 1000000000 1000000000 999999937` | two windows | 303437435 |

The test file also runs every Java approach on 1,500 random small inputs against an independent brute force, and on more n = 10^7 inputs whose answers I computed separately. The JavaScript programs ran on the same fixed inputs plus 300 random ones.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 2 min | Generator, x_1 not reduced, sizes; note that XORs fit in an `int` |
| Ladder | 4 min | Brute force, prefix XOR, rolling XOR with self-inverse removal |
| Code | 5 min | Two generators, first window, slide loop |
| Test | 3 min | Example 1 by table, k = 1, k = n, cancellation |
| Extra | 3 min | Counting windows per value; why OR breaks the rolling trick |

If stuck, write the window values in binary one under another and watch which bits change when the window slides.

## 9. Interviewer challenges

### About XOR itself

#### Why can you remove a value with `^` instead of `-`?

**What they are testing:** whether you understand the property that makes the window work, or copied the sum template.

**How to reason:** removal needs an inverse operation. For +, it is −. For ⊕, v ⊕ v = 0, so ⊕ is its own inverse.

**What I say:** "The window XOR contains the leaving value exactly once. XORing it again turns that one copy into a pair, and a pair cancels to 0, leaving the XOR of the other values. That's also why there's no overflow: XOR never carries into higher bits, so a 30-bit input gives a 30-bit result."

**Nuance:** if you forget the removal entirely, Example 1 prints 11 instead of 2 (verified): the window just keeps growing.

#### Would the same rolling trick work for OR or AND?

**What they are testing:** whether you know the precondition, an inverse, and can show a counterexample.

**How to reason:** find two values sharing a bit; remove one of them.

**What I say:** "No. OR forgets how many values had each bit. In Example 1, the first window's OR is 3 | 6 | 10 = 15. Slide right: OR in 8, then 'remove' 3 by XOR, and I get 12 (1100). The true OR of 6, 10, 8 is 14 (1110): bit 1 belongs to both 3 and 6, and removing 3 wrongly cleared it. For OR I'd keep, for each of the 30 bits, a count of the window values that have it; the bit is set when its count is positive. That's O(30 · n), and it is [[cses-sliding-window-or|Sliding Window Or]]."

**Nuance:** sum and XOR are *groups* (every element has an inverse); OR, AND, min and max are not. The general fixes are per-bit counters for OR and AND, a monotonic deque for min and max, or a two-stack queue for any associative operation.

### About the alternatives

#### Approach 3 does half the generator work. Why not recommend it?

**What they are testing:** judgment between a clever answer and a robust one.

**How to reason:** what does each depend on, and how does each fail under a changed question?

**What I say:** "It relies on the final combination being XOR: if the question asked for the largest window XOR or the count of zero windows, I'd need every window value, which only the rolling version gives. It's also easy to get the window count off by one; using n − i − 1 instead of n − i makes Example 1 print 0 instead of 2 (I ran it). On my machine they took 0.13–0.15 s, within a few hundredths of a second of each other: the generator dominates, and Approach 2's two generators are independent, so the processor most likely overlaps them. So I'd code the rolling XOR and mention the counting idea."

**Nuance:** when the leaving value cannot be recomputed and memory is tight, Approach 3 is the only O(1)-memory option of the two.

#### What happens in JavaScript?

**What they are testing:** the number model of the language you use.

**How to reason:** separate the values that can exceed 2^53 from those that cannot.

**What I say:** "The XORs are below 2^30, so Numbers and `^` are exact. The generator isn't: a · x up to 10^18 gets rounded. A plain-Number generator still passes all three official tests (they use a = 7 or 1) but prints 680968951 instead of 818874655 on `1000 10` / `999999999 999999999 999999999 999999937`. So the generator is BigInt and each value is converted with `Number(...)` before XORing."

**Nuance:** in [[cses-sliding-window-sum|Sliding Window Sum]] the sums themselves exceed 2^53, so there the BigInt has to go all the way to the answer.

## 10. Follow-up questions the interviewer might ask

**"Print the largest window XOR instead."**
Approaches 1 and 2 still work (track the maximum instead of XORing); Approach 3 does not, since it never forms a window value.

**"Count the windows whose XOR is 0."**
Rolling XOR, counting `windowXor == 0`. O(n), O(1) memory. (Practice exercise 1 below.)

**"The XOR of all subarrays, of every length."**
Index i is in (i + 1) · (n − i) subarrays; keep the values where that is odd. O(n). (Practice exercise 2.)

**"The OR of each window."**
No inverse: per-bit counts, or another structure. That is [[cses-sliding-window-or|Sliding Window Or]].

**"The sum of each window."**
Same rolling idea with + and −, but the sums need 64 bits: [[cses-sliding-window-sum|Sliding Window Sum]].

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Assuming the rolling trick works for any operation.** It needs an inverse; OR and AND do not have one (section 9 shows the wrong value).
- **Worrying about XOR overflow.** XOR has no carries; values below 2^30 give XORs below 2^30.
- **Reducing x mod c.** The formula starts at x_2.

### Implementation mistakes

> [!MISTAKE] Forgetting to remove the leaving value
> With only `windowXor ^= entering` in the loop, the "window" becomes a prefix: Example 1 prints `11` instead of `2` (verified).

- **Starting the second generator one step ahead.** With `leaving = (a * x + b) % c` instead of `x`, it removes `values[right − k + 1]`: Example 1 prints `5` (verified).
- **An off-by-one in the window count.** `min(i + 1, k, n − k + 1, n − i − 1)` makes Example 1 print `0` instead of `2` (verified).
- **An `int` product in the generator.** a · value up to 10^18 overflows an `int`; multiply in `long`.
- **JavaScript Numbers in the generator.** Passes the official tests, but prints `680968951` instead of `818874655` on `1000 10` / `999999999 999999999 999999999 999999937` (verified).
- **Mixing BigInt and Number.** `windowXor ^= entering` with a Number window and a BigInt value throws "TypeError: Cannot mix BigInt and other types" (verified).

## 12. Pattern recognition

**The pattern:** a fixed-size sliding window over an invertible operation. Sum and XOR can both undo the leaving element, so one running value suffices. XOR adds a second tool: because every element is its own inverse, a XOR of many XORs reduces to "which elements appear an odd number of times", a counting (contribution) argument.

**Signals in the problem statement:**

- "every window of size k" with ⊕, +, or counts.
- A final combine by XOR, which invites the parity-counting shortcut.
- Values below 2^30 with XOR: no overflow, 32-bit types are enough.

**Related problems in this list:**

- [[cses-sliding-window-sum|Sliding Window Sum]]: the same windows with +, where 64-bit sums and the memory choices are the main topics.
- [[cses-sliding-window-or|Sliding Window Or]]: OR has no inverse, so the rolling update fails.
- [[cses-range-xor-queries|Range Xor Queries]]: prefix XOR for arbitrary ranges.
- [[cses-sliding-window-minimum|Sliding Window Minimum]]: another operation without an inverse, solved with a deque.
- [[nc-sliding-window-maximum|Sliding Window Maximum]]: the LeetCode version of the min/max window.

**Takeaway:** before sliding a window, ask whether the operation can undo an element. If it can (sum, XOR), keep one running value; if the final combine is XOR as well, also ask how many times each element is counted.

### Practice exercises

Each solution is a method only. I tested each against a brute force on 20,000 random arrays (small values and values up to 2^30 − 1).

**Easy: silent windows.** Count the windows of size k whose XOR is 0. For `5 1 4 5 1 4` and k = 3, every window is a rotation of 5, 1, 4 and 5 ⊕ 1 ⊕ 4 = 0, so the answer is 4.

> [!HINT] Hint
> Rolling XOR in one loop: XOR in `a[right]`, XOR in `a[right − k]` once `right ≥ k`, and test once `right ≥ k − 1`.

```java title="Easy: count windows whose XOR is 0"
static int countZeroXorWindows(int[] a, int k) {
    int windowXor = 0;
    int count = 0;
    for (int right = 0; right < a.length; right++) {
        windowXor ^= a[right];                 // a[right] enters
        if (right >= k) {
            windowXor ^= a[right - k];         // a[right - k] leaves: XOR it again
        }
        if (right >= k - 1 && windowXor == 0) {
            count++;
        }
    }
    return count;
}
```

**Medium: every length at once.** Return the XOR of the XORs of all n(n + 1)/2 subarrays. For `1 2 3` the subarray XORs are 1, 3, 0, 2, 1, 3, whose XOR is 2.

> [!HINT] Hint
> Approach 3's counting, with all lengths: a subarray containing index i starts at one of 0..i and ends at one of i..n − 1. Keep a[i] if that product is odd.

```java title="Medium: XOR of all subarray XORs"
static int xorOfAllSubarrayXors(int[] a) {
    int n = a.length;
    int answer = 0;
    for (int i = 0; i < n; i++) {
        long subarrays = (long) (i + 1) * (n - i); // starts times ends; long, it can pass 2^31
        if (subarrays % 2 == 1) {
            answer ^= a[i];
        }
    }
    return answer;
}
```

(The product is odd only when both i + 1 and n − i are odd, so for even n the answer is always 0.)

**Hard: short and bright.** Values are in 0..2^30 − 1. Find the largest XOR of a subarray whose length is at most k. For `8 1 2 12` and k = 2, the best is 2 ⊕ 12 = 14.

> [!HINT] Hint
> The subarray ending before `end` and starting at `start` has XOR prefix[end] ⊕ prefix[start], with start in [end − k, end − 1]. Keep the allowed prefix values in a binary trie (highest bit first) with a count on each node, so a prefix can be removed when it falls out of the window. For each end, walk the trie preferring the opposite bit at each level.

```java title="Hard: largest XOR of a subarray of length at most k"
static int maxXorAtMostK(int[] a, int k) {
    int n = a.length;
    int[] prefix = new int[n + 1];             // prefix[i] = a[0] ^ ... ^ a[i-1]
    for (int i = 0; i < n; i++) prefix[i + 1] = prefix[i] ^ a[i];
    // A binary trie of the allowed start prefixes, highest bit first, with a count per node
    // so that a prefix can be removed when its start falls out of the window.
    int maxNodes = (n + 1) * 30 + 1;
    int[][] child = new int[2][maxNodes];
    int[] count = new int[maxNodes];
    int[] used = {1};                          // node 0 is the root
    int best = 0;
    for (int end = 1; end <= n; end++) {       // the subarray is a[start .. end-1]
        update(child, count, used, prefix[end - 1], +1);       // start end-1 becomes allowed
        if (end - 1 - k >= 0) {
            update(child, count, used, prefix[end - 1 - k], -1); // start end-1-k: length k+1, too long
        }
        best = Math.max(best, bestPartner(child, count, prefix[end]));
    }
    return best;
}

/** Adds (delta = +1) or removes (delta = -1) one copy of value from the trie. */
static void update(int[][] child, int[] count, int[] used, int value, int delta) {
    int node = 0;
    for (int bit = 29; bit >= 0; bit--) {
        int b = (value >> bit) & 1;
        if (child[b][node] == 0) child[b][node] = used[0]++;
        node = child[b][node];
        count[node] += delta;
    }
}

/** The largest value ^ p over the values p stored in the trie (it is never empty here). */
static int bestPartner(int[][] child, int[] count, int value) {
    int node = 0;
    int result = 0;
    for (int bit = 29; bit >= 0; bit--) {
        int want = ((value >> bit) & 1) ^ 1;   // the opposite bit makes this bit of the XOR 1
        int next = child[want][node];
        if (next != 0 && count[next] > 0) {
            result |= 1 << bit;
            node = next;
        } else {
            node = child[want ^ 1][node];
        }
    }
    return result;
}
```

Each end inserts one prefix, removes at most one and queries once, each in 30 steps: O(30 · n) time and O(30 · n) memory. Choosing the opposite bit greedily from the top is right because a 1 in a higher bit outweighs all lower bits together.

## 13. 60-second revision card

**Key insight:** XOR is its own inverse (v ⊕ v = 0), so a window's XOR slides in O(1): XOR in the entering value and XOR in the leaving one.

**Invariant:** after processing `right`, `windowXor` = XOR of `values[right − k + 1 .. right]`; `entering` and `leaving` are k positions apart.

**Complexity:** O(n) time, O(1) memory with a second generator; prefix XOR 40 MB.

**Code skeleton:**

```java title="Sliding Window Xor, rolling XOR"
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

        // Two copies of the generator: "entering" produces the value that joins the window,
        // "leaving" replays the same sequence from x_1 and stays exactly k values behind.
        long entering = x;                          // the value at index right
        long leaving = x;                           // the value at index right - k
        int windowXor = 0;
        for (int right = 0; right < k; right++) {   // the first window, indices 0 .. k-1
            windowXor ^= (int) entering;
            entering = (a * entering + b) % c;
        }
        int answer = windowXor;
        for (int right = k; right < n; right++) {
            windowXor ^= (int) entering;            // the new value enters
            windowXor ^= (int) leaving;             // XOR again with the old one: it cancels out
            answer ^= windowXor;
            entering = (a * entering + b) % c;      // a * value <= 10^18: fits a long
            leaving = (a * leaving + b) % c;
        }
        System.out.println(answer);
    }
}
```

**Main traps:**

- Remove with `^=`, not `-=`, and do not forget to remove.
- Generator product in `long` (BigInt in JavaScript); the XORs themselves fit in 30 bits.
- x_1 = x, not x mod c; n − k + 1 windows.
- The rolling trick fails for OR and AND (no inverse).

**What to say in one breath:** "XOR cancels itself, so I keep a running XOR of the window and XOR in both the entering and the leaving value, with the leaving value replayed by a second generator k steps behind: O(n) time, O(1) memory, no overflow. And since the answer is itself a XOR, only values lying in an odd number of windows survive, which gives a one-generator version too."
