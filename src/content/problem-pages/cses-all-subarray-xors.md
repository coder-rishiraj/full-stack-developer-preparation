---
problemId: cses-all-subarray-xors
title: All Subarray Xors
source: cses
sourceUrl: https://cses.fi/problemset/task/3233
difficulty: hard
patterns: [bit-manipulation, prefix-sums, divide-and-conquer, transforms]
relatedLessons: [a13-xor-tricks, a13-and-or-xor, a2-prefix-suffix, a1-recursion, a1-time-complexity]
companies: []
timeToSolve: 50
---

## 1. Problem restatement

You get an array of n integers. For each subarray (a part without gaps, with at least one number), combine all its numbers with xor. Many subarrays may give the same value. Print how many different values there are, and then all of them in increasing order.

Xor compares two numbers bit by bit: a result bit is 1 if the two bits are different.

**Example 1** (the CSES example)

```text
Input            Output
4                7
5 1 5 9          1 4 5 8 9 12 13
```

There are 10 subarrays, but only 7 values. For example, 1 comes from the subarray 1 and also from 5, 1, 5. The value 0 is missing, because no subarray gives 0.

**Example 2** (an extra example)

- Input: `2`, then `2 2`
- Output: `2`, then `0 2`
- Why: each single number gives 2, and both together give 0. So here 0 belongs to the answer.

**What the problem statement guarantees**

- 1 ≤ n ≤ 2 · 10^5.
- 0 ≤ x_i ≤ 10^6.
- Time limit: 1 second (memory limit 512 MB).

## 2. Practice first: try it before reading on

If you have not solved this yet, stop here and try. This is a hard problem. The first half can be found with well-known tools. The second half needs an idea that few people find in a short time, so use the hints without a bad feeling.

**How to practise**

1. Set a timer for 50 minutes and talk out loud.
2. Write the direct solution with one mark per possible value.
3. Rewrite the task so that the array disappears: which numbers are combined with which?
4. Compare the limit for x_i with the limit for n. Which of them can be used as an array size?
5. Test with a single number, with `2 2`, and with `0`.

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> Describe a subarray by two stored values, one for each end. Then the question is: which results are possible if I combine any two of these values? How large can the values be?

> [!HINT] Hint 2: the kind of tool you need
> All values are below 2^20. Mark the stored values in an array f of 0s and 1s with 2^20 places. The number of ways to get z is the sum of f[x] · f[y] over all x, y with x xor y = z. This is a convolution, like multiplying polynomials, but with xor in place of +. There is a fast transform for it, the Walsh–Hadamard transform.

> [!HINT] Hint 3: almost the whole plan
> The transform goes through the bits. For each pair of places that differ only in this bit, with the values a and b, write a + b and a − b. Apply it to f, square every place, and apply it again. Place z now holds 2^20 times the number of ordered pairs. A place above 0 with z ≠ 0 belongs to the answer. The value 0 needs separate care: it belongs to the answer only if two stored values from different positions are equal.

**Check yourself before revealing the walkthrough**

- [ ] Example 1 gives 7 values without 0, and Example 2 gives `0 2`
- [ ] A single number 7 gives only 7
- [ ] `1000000 48575` contains the value 1048575, which is larger than 10^6
- [ ] I can say why my intermediate numbers fit into the type I use
- [ ] I can say how many steps my solution needs for n = 200,000

## 3. Interview script: understand the problem (≈4 min)

**Me:** I print the different values, not one value per subarray?

**Interviewer:** Yes, first how many there are, then the values in increasing order.

**Me:** Does an empty subarray count? It would add the value 0.

**Interviewer:** No. Look at the example.

**Me:** Right, 0 is not in the list there. So 0 is allowed only if a real subarray gives it. Let me do the example by hand, with the xor of the first i numbers.

```text
array                5     1     5     9
first i numbers  0   5     4     1     8

pairs of these five values:
0^5 = 5   0^4 = 4   0^1 = 1   0^8 = 8
5^4 = 1   5^1 = 4   5^8 = 13
4^1 = 5   4^8 = 12
1^8 = 9

different results: 1 4 5 8 9 12 13
```

**Me:** So each subarray is a pair of these values. For n = 200,000 there are 200,001 of them, and 2 · 10^10 pairs.

**Interviewer:** How many different results can there be?

**Me:** 10^6 is below 2^20, so every result is below 1,048,576. That's a small number compared to the pairs. The output is small, and so I hope for an algorithm that works on the *values* and not on the pairs.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| n ≤ 2 · 10^5 | Up to about 2 · 10^10 subarrays: too many to look at. |
| x_i ≤ 10^6 | All values are below 2^20 = 1,048,576. An array with one place per value is possible. |
| Time limit 1 s | With V = 2^20, about V · 20 ≈ 2 · 10^7 steps are fine. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| The empty subarray doesn't count | 0 needs its own test. |
| Each value is printed once, sorted | A mark per value is enough. Going through the marks gives the order. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| A result can be larger than 10^6 | The limit is for the numbers of the array. A xor can reach 2^20 − 1. |
| The output can have more than a million numbers | I build one text and print it once. |

### Edge cases I will keep in mind

- A single number, `7`, and the single number `0`.
- Only zeros.
- Two equal neighbours, `2 2`: the value 0 appears.
- A zero in the array, `4 0`: again the value 0 appears.
- A value that can't be reached, `1 2 4`: 5 is missing.
- A result above 10^6: `1000000 48575`.

## 4. Think out loud: from first idea to best solution

> "I start with all subarrays and one mark per value. Then I use the values after each position, and equal ones melt together. The number of pairs is still the problem. So I need a method that handles all pairs at once, using the fact that there are only 2^20 possible values."

### Approach 1: Mark the value of every subarray (too slow)

#### What I say out loud

> "I fix the first position and extend to the right, with one running xor. Each value gets a mark in a boolean array. At the end I print the marked values."

#### Intuition

A mark per value removes duplicates and sorts at the same time. No hash set is needed, because the values are below 2^20.

#### Algorithm

1. Create `seen` with 2^20 places.
2. For each `first`: go to the right, keep `xor`, and set `seen[xor]`.
3. Count and print the marked values.

#### Why it is correct

The running value holds the xor of the numbers from `first` to `last`. So exactly the values of the non-empty subarrays get a mark. The empty subarray is never looked at, so 0 is marked only if a real subarray gives 0.

#### Dry run

Example 1.

| first | Values, from left to right | New marks |
|---|---|---|
| 0 | 5, 4, 1, 8 | 5, 4, 1, 8 |
| 1 | 1, 4, 13 | 13 |
| 2 | 5, 12 | 12 |
| 3 | 9 | 9 |

10 values, 7 different ones.

#### Java code

```java title="Approach 1: mark the value of every subarray (only for small n)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in);
        int[] x = new int[n];
        for (int i = 0; i < n; i++) x[i] = read(in);

        boolean[] seen = new boolean[1 << 20];              // 10^6 < 2^20
        extendEachStart(x, seen);
        print(seen);
    }

    /** Marks the xor of every subarray. */
    static void extendEachStart(int[] x, boolean[] seen) {
        for (int first = 0; first < x.length; first++) {
            int xor = 0;
            for (int last = first; last < x.length; last++) {
                xor ^= x[last];
                seen[xor] = true;
            }
        }
    }

    static void print(boolean[] seen) {
        int count = 0;
        StringBuilder out = new StringBuilder();
        for (int v = 0; v < seen.length; v++) {
            if (seen[v]) {
                count++;
                out.append(v).append(' ');
            }
        }
        System.out.println(count);
        System.out.println(out);
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

#### Time complexity

**O(n² + V)**, where V = 2^20 is the number of possible values. There are n(n + 1)/2 subarrays, 20,000,100,000 for n = 200,000. That's far above the rough 10^8 simple steps per second.

#### Space complexity

**O(V)**: about 1 MB of marks. The output needs up to 7 MB of text, here and in all other approaches.

#### The bridge to the next approach

> "I found 1, 4 and 5 twice. That's not by chance: a subarray depends only on two values, one per end. If the same value appears at many positions, I repeat the same work. So let me look at the *different* values only."

### Approach 2: All pairs of different prefix values (too slow)

#### What I say out loud

> "The xor of the first i numbers is a prefix xor. A subarray is the xor of two prefix xors. I mark which prefix values exist, collect them, and combine each pair."

#### Intuition

A number xor itself is 0. So in `p[j] ^ p[i]`, the common beginning cancels, and the numbers i + 1 to j are left. The page [[cses-maximum-xor-subarray|Maximum Xor Subarray]] shows this step in detail.

Now only the set of prefix values matters. For the value 0 there is one special rule. `p ^ p = 0` is a real subarray only if the *same value* stands at two *different positions*. So I count the different values. If there are fewer than n + 1, two positions have equal values, and 0 belongs to the answer.

#### Algorithm

1. Mark all prefix values, with 0 for the empty prefix. Count the different ones.
2. Set `seen[0]` if there are fewer than n + 1 different values.
3. For each pair of different values, mark their xor.
4. Print the marked values.

#### Why it is correct

For z ≠ 0: a subarray with the value z has two ends with prefix values that differ, and this pair is tried. In the other direction, two different values come from two different positions, and the subarray between them is not empty. For z = 0, the two ends must have equal values at different positions, and this is what the count tests.

#### Dry run

Example 1. The different values are 0, 1, 4, 5, 8. That's 5 = n + 1, so 0 is not marked.

| Value | Combined with | Results | New marks |
|---|---|---|---|
| 0 | 1, 4, 5, 8 | 1, 4, 5, 8 | 1, 4, 5, 8 |
| 1 | 4, 5, 8 | 5, 4, 9 | 9 |
| 4 | 5, 8 | 1, 12 | 12 |
| 5 | 8 | 13 | 13 |

#### Java code

```java title="Approach 2: all pairs of different prefix values (only for small n)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in);
        boolean[] isPrefix = new boolean[1 << 20];          // 10^6 < 2^20
        isPrefix[0] = true;                                 // the empty prefix
        int prefix = 0, different = 1;
        for (int i = 0; i < n; i++) {
            prefix ^= read(in);
            if (!isPrefix[prefix]) different++;
            isPrefix[prefix] = true;
        }

        int[] values = new int[different];
        for (int v = 0, size = 0; v < isPrefix.length; v++) if (isPrefix[v]) values[size++] = v;

        boolean[] seen = new boolean[1 << 20];
        seen[0] = different < n + 1;                        // two prefixes are equal
        pairUp(values, seen);
        print(seen);
    }

    /** Marks the xor of every pair of different values. */
    static void pairUp(int[] values, boolean[] seen) {
        for (int i = 0; i < values.length; i++) {
            for (int j = i + 1; j < values.length; j++) seen[values[i] ^ values[j]] = true;
        }
    }

    static void print(boolean[] seen) {
        int count = 0;
        StringBuilder out = new StringBuilder();
        for (int v = 0; v < seen.length; v++) {
            if (seen[v]) {
                count++;
                out.append(v).append(' ');
            }
        }
        System.out.println(count);
        System.out.println(out);
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

#### Time complexity

**O(n + D² + V)**, where D ≤ n + 1 is the number of different prefix values. If the values repeat a lot, this is fast. In the worst case D = n + 1, and we have 2 · 10^10 pairs again. For 200,000 random numbers up to 10^6, D was 181,978. This program then took about 5.5 seconds on my laptop (one run, JDK 17).

#### Space complexity

**O(V)** for two arrays of marks, plus O(D) for the list.

#### The bridge to the next approach

> "Each pair is touched on its own. But there are only 2^20 results, so on average many pairs lead to the same one. I want to handle many pairs in one step.
>
> Let f[v] be 1 if v is a prefix value, else 0. The number of pairs with result z is the sum of f[x] · f[y] over all x ^ y = z. Can I split this? Bits are independent in a xor. So let me cut f by the highest bit: a lower half A and an upper half B. If both numbers come from the same half, the top bit of the result is 0. If they come from different halves, it's 1."

### Approach 3: Split by the highest bit, with two smaller problems

#### What I say out loud

> "I look for all pair counts of f with itself. After the cut into A and B, I would need A with A, B with B, and A with B. That's three half problems. But the sum A + B with itself and the difference A − B with itself contain the same information. That's only two."

#### Intuition

I write `A * B` for the list "number of ways to get z as x ^ y, with x from A and y from B". This is called a **xor convolution**. It behaves like a normal product: I may multiply out brackets, and `A * B = B * A`.

```text
f        = [ A | B ]           A: top bit 0,  B: top bit 1

result   = [ low | high ]
low      = A*A + B*B           the top bits are equal
high     = A*B + B*A = 2 A*B   the top bits are different

(A + B)*(A + B) = A*A + 2 A*B + B*B  =  low + high
(A - B)*(A - B) = A*A - 2 A*B + B*B  =  low - high
```

So I solve the problem for the two half-size lists `A + B` and `A - B`. Call the results P and M. Then `low = (P + M) / 2` and `high = (P - M) / 2`.

Each half is split again, until the lists have one element. There, 0 ^ 0 = 0 is the only pair, and the result is the square.

The picture shows this for the array 2, 3. Its prefix values are 0, 2, 1, so f = [1, 1, 1, 0].

```mermaid title="Splitting f = [1, 1, 1, 0]: sum to the left, difference to the right"
flowchart TD
    F["1, 1, 1, 0"] -->|"A + B"| P["2, 1"]
    F -->|"A - B"| M["0, 1"]
    P -->|"sum"| L1["3, square 9"]
    P -->|"difference"| L2["1, square 1"]
    M -->|"sum"| L3["1, square 1"]
    M -->|"difference"| L4["-1, square 1"]
```

Notice that no pair appears in this tree. The number of nodes depends on the size of f, and not on the number of prefixes.

#### Algorithm

1. Mark the prefix values in f. The size is the first power of two above all values, at most 2^20.
2. `xorSquare(f)`: for one element, return its square.
3. Otherwise build `plus = A + B` and `minus = A - B`, and solve both.
4. Put the result together: `(p + m) / 2` in the lower half, `(p - m) / 2` in the upper half.
5. A place z ≠ 0 with a result above 0 belongs to the answer. Test 0 as before.

#### Why it is correct

By induction over the size. For one element, the only pair is (0, 0). For a larger list, suppose that the two calls are right. Then P = low + high and M = low − high, by the two lines above. So P + M = 2 · low and P − M = 2 · high. Both are even, and the division is exact.

The result counts *ordered* pairs: (x, y) and (y, x) are both counted. For the question "above 0 or not" this makes no difference.

#### Dry run

The array 2, 3, so f = [1, 1, 1, 0]. The rows are in the order in which the calls end.

| Call | plus, minus | P and M from below | Result |
|---|---|---|---|
| `[2, 1]` | `[3]`, `[1]` | 9 and 1 | `[5, 4]` |
| `[0, 1]` | `[1]`, `[-1]` | 1 and 1 | `[1, 0]` |
| `[1, 1, 1, 0]` | `[2, 1]`, `[0, 1]` | `[5, 4]` and `[1, 0]` | `[3, 2, 2, 2]` |

The places 1, 2 and 3 are above 0, so these three values belong to the answer. Place 0 holds 3: each of the three prefix values paired with itself. These are no subarrays. All three prefix values are different, so 0 is not printed.

#### Java code

```java title="Approach 3: split by the highest bit, with two smaller problems"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in);
        int[] prefix = new int[n + 1];                      // prefix[0] = 0
        int bits = 0;                                       // all bits that occur in some prefix
        for (int i = 1; i <= n; i++) {
            prefix[i] = prefix[i - 1] ^ read(in);
            bits |= prefix[i];
        }
        int size = 1;
        while (size <= bits) size *= 2;                     // at most 2^20

        long[] f = new long[size];                          // f[v] = 1 if v is a prefix xor
        int different = 0;
        for (int p : prefix) {
            if (f[p] == 0) different++;
            f[p] = 1;
        }

        long[] pairs = xorSquare(f);
        boolean[] seen = new boolean[size];
        for (int v = 1; v < size; v++) seen[v] = pairs[v] > 0;
        seen[0] = different < n + 1;                        // two prefixes are equal
        print(seen);
    }

    /** result[z] = sum of f[x] * f[y] over all x, y with x ^ y = z. */
    static long[] xorSquare(long[] f) {
        if (f.length == 1) return new long[] {f[0] * f[0]};
        int half = f.length / 2;
        long[] plus = new long[half], minus = new long[half];
        for (int i = 0; i < half; i++) {
            plus[i] = f[i] + f[i + half];
            minus[i] = f[i] - f[i + half];
        }
        long[] p = xorSquare(plus), m = xorSquare(minus);
        long[] result = new long[f.length];
        for (int i = 0; i < half; i++) {
            result[i] = (p[i] + m[i]) / 2;                  // top bits equal
            result[i + half] = (p[i] - m[i]) / 2;           // top bits different
        }
        return result;
    }

    static void print(boolean[] seen) {
        int count = 0;
        StringBuilder out = new StringBuilder();
        for (int v = 0; v < seen.length; v++) {
            if (seen[v]) {
                count++;
                out.append(v).append(' ');
            }
        }
        System.out.println(count);
        System.out.println(out);
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

#### Time complexity

**O(n + V log V)**. Each call does work in proportion to its list, and makes two calls of half the size. So each of the log V = 20 levels costs O(V). For V = 2^20, that's about 2 · 10^7 steps down and 2 · 10^7 steps up. On my laptop, the program took about 0.16 seconds for the random input from above (four runs, JDK 17, with the start of the JVM).

#### Space complexity

**O(V)**. A call keeps lists of its own size, and at each moment only one call per level is active: V + V/2 + V/4 + … < 2V, times a small constant. The depth of the recursion is only 20.

#### The bridge to the next approach

> "This is fast enough. But it creates millions of small arrays. Let me look at what really happens: on the way down I replace pairs (a, b) by (a + b, a − b). At the bottom I square. On the way up I replace (p, m) by (p + m, p − m), and divide by 2. That's *the same operation* in both directions. So I can do it in place, with two calls of one loop."

### Approach 4: The same steps in place: Walsh–Hadamard transform (recommended)

#### What I say out loud

> "One function goes through the bits. For each pair of places that differ only in this bit, it writes the sum and the difference. I apply it to the marks, square each place, and apply it again. Then place z holds the size times the number of pairs. I only need to know whether it's above 0."

#### Intuition

**In place.** The sum of a and b goes to the place of a, the difference to the place of b. So the array always keeps its size, and no other memory is needed.

```text
size 4: the places as two-bit numbers

place            00     01     10     11
start             1      1      1      0
                  +------+      +------+       bit 0: (00,01) and (10,11)
after bit 0       2      0      1      1
                  +-------------+
                         +-------------+       bit 1: (00,10) and (01,11)
after bit 1       3      1      1     -1
squares           9      1      1      1
```

Notice that 3, 1, 1, −1 are the same numbers as at the bottom of the tree in Approach 3. This version starts with the lowest bit, the recursion starts with the highest. The order doesn't matter. After all bits, each place holds a sum of all start values, each with a plus or a minus sign. A minus sign is added once for each bit that is 1 in both the old and the new place. This doesn't depend on the order of the bits.

**The way back without a division.** On the way up, Approach 3 divides by 2 on each level. If I leave that out, each of the log V levels gives a factor of 2 too much. So the final numbers are V times too large. For the question "is it above 0" this is no problem.

The steps "sum and difference for each bit" are called the **Walsh–Hadamard transform**. The whole method is the xor version of multiplying polynomials with an FFT (see [[cses-apples-and-bananas|Apples and Bananas]]): transform, multiply place by place, transform back. It is easier here, because only + and − are needed. A loop over the bits of the same form is used in [[cses-sos-bit-problem|SOS Bit Problem]], with sums only.

#### Algorithm

1. Compute the prefix values, mark them in f, and count the different ones.
2. `transform(f)`: for `half` = 1, 2, 4, …: for all pairs of places i and i + `half` in the same block of 2 · `half`, replace (a, b) by (a + b, a − b).
3. Square each place.
4. `transform(f)` again.
5. For z ≠ 0: z belongs to the answer if `f[z] > 0`. For 0: if there are fewer than n + 1 different prefix values.

#### Why it is correct

**It does the same as the recursion.** Look at one bit. The step for this bit acts on the pairs of places that differ in this bit, and treats the other bits as fixed. If the steps for two bits are done one after the other, four places take part, with the values a, b, c, d. In both orders the results are a + b + c + d, a − b + c − d, a + b − c − d and a − b − c + d. So the order of the bits can be changed, and the first transform gives exactly the bottom values of Approach 3. After the squares, the second transform is the way up without the divisions. So `f[z]` = V · (number of ordered pairs with x ^ y = z).

**All numbers are exact.** They are whole numbers in `long`, so nothing is rounded. I check the size:

- After the first transform, each value is a sum of D ones with signs. So it lies between −D and D, and D ≤ 200,001.
- A square is at most 200,001² ≈ 4 · 10^10. That's too large for `int`.
- In the second transform, every value is at most the sum of all squares. This sum is the final `f[0]`, and that is V · D, since exactly D pairs have x = y. So nothing exceeds 2^20 · 200,001 ≈ 2.1 · 10^11.

**The 30-second version to say to the interviewer:**

> "Every subarray is a pair of prefix xors. I mark the prefix values in an array f with 2^20 places. The number of pairs for each result is the xor convolution of f with itself. I split by one bit: with halves A and B, the sum A + B and the difference A − B, each combined with itself, give 'low plus high' and 'low minus high'. So one problem becomes two of half the size, and each element at the end is a plain square. Done in place, it's one loop over the bits, then squares, then the same loop again. 0 is special: it counts only if two positions have the same prefix value."

#### Dry run

**The array 2, 3**, with the prefix values 0, 2, 1 and size 4:

| Step | f |
|---|---|
| Marks | 1, 1, 1, 0 |
| First transform, `half` = 1 | 2, 0, 1, 1 |
| First transform, `half` = 2 | 3, 1, 1, −1 |
| Squares | 9, 1, 1, 1 |
| Second transform, `half` = 1 | 10, 8, 2, 0 |
| Second transform, `half` = 2 | 12, 8, 8, 8 |

Divided by the size 4, that's 3, 2, 2, 2, as in Approach 3. The answer is 1, 2, 3.

**Example 1**, with the prefix values 0, 5, 4, 1, 8 and size 16:

```text
z             0  1  2  3  4  5  6  7  8  9 10 11 12 13 14 15
marks         1  1  0  0  1  1  0  0  1  0  0  0  0  0  0  0
transform     5  1  5  1  1  1  1  1  3 -1  3 -1 -1 -1 -1 -1
squares      25  1 25  1  1  1  1  1  9  1  9  1  1  1  1  1
transform    80 64  0  0 64 64  0  0 32 32  0  0 32 32  0  0
/ 16          5  4  0  0  4  4  0  0  2  2  0  0  2  2  0  0
```

The last line is only for us; the program doesn't compute it. Place 1 holds 4: the two pairs (0, 1) and (4, 5), each in both orders. The values above 0, without place 0, are 1, 4, 5, 8, 9, 12, 13.

#### Java code

```java title="Approach 4: Walsh–Hadamard transform in place (recommended)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in);
        int[] prefix = new int[n + 1];                      // prefix[0] = 0
        int bits = 0;                                       // all bits that occur in some prefix
        for (int i = 1; i <= n; i++) {
            prefix[i] = prefix[i - 1] ^ read(in);
            bits |= prefix[i];
        }
        int size = 1;
        while (size <= bits) size *= 2;                     // at most 2^20

        long[] f = new long[size];                          // f[v] = 1 if v is a prefix xor
        int different = 0;
        for (int p : prefix) {
            if (f[p] == 0) different++;
            f[p] = 1;
        }

        transform(f);
        for (int v = 0; v < size; v++) f[v] *= f[v];
        transform(f);                                       // now f[z] = size * (number of ordered pairs with xor z)

        boolean[] seen = new boolean[size];
        for (int v = 1; v < size; v++) seen[v] = f[v] > 0;
        seen[0] = different < n + 1;                        // two prefixes are equal
        print(seen);
    }

    /** Walsh-Hadamard transform in place: (a, b) becomes (a + b, a - b), for one bit after another. */
    static void transform(long[] f) {
        for (int half = 1; half < f.length; half *= 2) {
            for (int block = 0; block < f.length; block += 2 * half) {
                for (int i = block; i < block + half; i++) {
                    long a = f[i], b = f[i + half];
                    f[i] = a + b;
                    f[i + half] = a - b;
                }
            }
        }
    }

    static void print(boolean[] seen) {
        int count = 0;
        StringBuilder out = new StringBuilder();
        for (int v = 0; v < seen.length; v++) {
            if (seen[v]) {
                count++;
                out.append(v).append(' ');
            }
        }
        System.out.println(count);
        System.out.println(out);
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

#### Time complexity

**O(n + V log V)**, where V ≤ 2^20 is the size of f. One transform has 20 rounds with 2^19 pairs each, so 10,485,760 pairs. Both together have 20,971,520. On my laptop the whole program took about 0.12 seconds for the random input from above, which includes printing more than a million numbers (four runs, JDK 17).

#### Space complexity

**O(V)**: 2^20 `long` values, 8 MB, and 1 MB of marks. The prefix values need another O(n).

## 5. Comparison table

n = number of values, D ≤ n + 1 = number of different prefix values, V ≤ 2^20 = number of possible values. No approach depends on chance.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Mark every subarray | O(n² + V) | O(n² + V) | O(V) |
| 2. Pairs of different prefix values | O(n + D² + V) | O(n² + V) | O(V) |
| 3. Split by the highest bit | O(n + V log V) | O(n + V log V) | O(n + V) |
| 4. Walsh–Hadamard transform in place | O(n + V log V) | O(n + V log V) | O(n + V) |

The output is not counted.

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Mark every subarray | Short; 0 needs no special rule | 2 · 10^10 steps | For n up to about 10,000 |
| 2. Pairs of different prefix values | Fast if few values occur | 2 · 10^10 pairs in the worst case | If D is small, for example with small numbers |
| 3. Split by the highest bit | Can be derived on a whiteboard | Creates many small arrays | If you have never seen the transform |
| 4. Walsh–Hadamard transform in place | Short loop, one array | Looks like magic without the derivation | The answer to hand in |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 4, but explain it with the picture of Approach 3. An interviewer wants to hear why (a + b, a − b) appears.

**Is it optimal?** In the worst case a program must read essentially all n numbers, and it may have to print about V values. So O(n + V) is a lower bound here. The transform needs a factor of log V = 20 more. I don't claim that this factor is necessary, but it is small.

**When another one is better in practice:** if the array has few different prefix values, Approach 2 is shorter and needs no transform. If numbers can be up to 10^9, an array over all values is impossible, and the whole plan changes.

**Where to stop:** after Approach 4. A smaller size for small inputs is already in the code.

## 7. Interview script: code it and test it

### What I say while coding

> "The size must be a power of two that is larger than every prefix value. I collect all bits with `|=`, and double the size until it is above that."

> "f is a mark, not a counter. So I test whether the place is still 0 before I count a new different value."

> "The loop has three levels: the bit, the block, the place inside the block. I read a and b first, because I overwrite both."

> "After the second transform I don't divide by the size. I only ask whether the value is above 0."

> "I start the check at v = 1. Place 0 contains the pairs of a prefix with itself, so it's always above 0."

### Testing out loud

**A normal case, Example 1:** the final array is 80 64 0 0 64 64 0 0 32 32 0 0 32 32 0 0, and all 5 prefix values are different. It prints `7` and `1 4 5 8 9 12 13`. Correct.

**A single number, `7`:** the marks are at 0 and 7, the size is 8. The final array has 16 at the places 0 and 7. There are 2 = n + 1 different values, so 0 is not printed. It prints `1` and `7`. Correct.

**A single `0`:** all bits together are 0, so the size is 1. The transform has nothing to do. There is 1 different value, fewer than 2, so 0 is marked. It prints `1` and `0`. Correct.

**Only zeros, `0 0 0`:** the same, with 1 different value and n + 1 = 4. It prints `1` and `0`. Correct.

**Two equal neighbours, `2 2`:** the prefix values are 0, 2, 0. The final array is 8 0 8 0. There are 2 different values, fewer than 3. It prints `2` and `0 2`. Correct.

**A zero in the array, `4 0`:** the prefix values are 0, 4, 4. The final array has 16 at the places 0 and 4, and 2 < 3. It prints `2` and `0 4`. Correct.

**A missing value, `1 2 4`:** the prefix values are 0, 1, 3, 7. The final array is 32 16 16 16 16 0 16 16. Place 5 is 0. It prints `6` and `1 2 3 4 6 7`. Correct: 1 and 4 are not neighbours.

**A result above 10^6, `1000000 48575`:** the prefix values are 0, 1000000 and 1048575, and the size is 2^20. The places 48575, 1000000 and 1048575 are above 0. It prints these 3 values. Correct.

**Official tests:** the site stores 3 of the CSES tests, with n up to 100. All programs pass them. As this is little, I also compared them with a plain loop over all subarrays for 250 small random arrays. Approaches 3 and 4 also ran with n = 200,000 against a separate reference program.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 3 min | Different values, no empty subarray |
| Two slow solutions | 6 min | Marks, prefix pairs, the rule for 0 |
| Pair counts as a sum | 4 min | f[x] · f[y] over x ^ y = z, V = 2^20 |
| Split by a bit | 12 min | low, high, sum and difference |
| Code | 8 min | The in-place loop, squares, second call |
| Test | 5 min | The array `2 3` on paper, then `2 2` |
| Challenges and follow-ups | 5 min | Size of the numbers, order of the bits |
| Reserve | 2 min | |

**Where the time should go:** into the four lines with A and B. If you can write them, the rest is a loop.

**If you get stuck:**

1. If you don't know a transform, say: "I'd like to split the values by one bit." Write down which halves lead to which half of the result.
2. If you have three half problems, compute the cost: three calls per level are V^1.58 steps, about 3.5 · 10^9 for V = 2^20. Then ask whether two are enough.
3. If the in-place loop confuses you, write the recursive version. It has the same O(V log V).

## 9. Interviewer challenges

### About the idea

#### Why do sum and difference work, and not something else?

**What they are testing:** whether you know the reason behind the formula.

**How to reason:** for one bit, there are two "types" of numbers, 0 and 1. How do types combine? Equal types give 0, different types give 1. That's how signs behave.

**What I say:** "Replace a bit 0 by the sign +1 and a bit 1 by the sign −1. Then xor of bits is multiplication of signs. A + B means 'I ignore this bit', and A − B means 'I count with the sign of this bit'. In both views, the combined result is a plain product of two sums, and there is no xor left. From the two views I can compute the two halves again."

**Nuance:** for *and* or *or* instead of xor, other pairs are needed, for example (a, a + b). [[cses-and-subset-count|And Subset Count]] uses such a transform.

#### Why is place 0 not reliable?

**What they are testing:** the edge case that the statement hides in its example.

**How to reason:** which pairs (x, y) have x ^ y = 0? Which of them are subarrays?

**What I say:** "x ^ y = 0 means x = y. So place 0 counts each prefix value with itself, and it's always above 0. But a pair of a position with itself is the empty subarray. 0 is a real answer only if two different positions have the same value. I test it by counting different values: fewer than n + 1 means that some value repeats."

**Nuance:** there's another way. Put *counts* into f instead of marks. Then place 0 holds V times the sum of all squared counts. Subtract V · (n + 1) for the positions paired with themselves. What is left is above 0 exactly if there's a repeated value.

### About the implementation

#### Could the numbers overflow, and would you notice?

**What they are testing:** whether you compute bounds instead of hoping.

**How to reason:** follow the largest possible value through the steps.

**What I say:** "After the first transform, values are at most 200,001 in size. Squares are at most about 4 · 10^10, and at the end place 0 holds V times the number of different prefixes, at most about 2.1 · 10^11. `long` has a lot of room. With `int`, the wrong values would only show up for large inputs."

**Nuance:** I tried `int` with 200,000 random numbers up to 10^6. Instead of 1,048,576 values, the program printed 16. For a second large input it printed 200,703 instead of 262,143. All small examples were still right.

## 10. Follow-up questions the interviewer might ask

**"For each value, how many subarrays have it?"**
Put counts into f. After the second transform, divide by V. For z ≠ 0, divide by 2 as well, since both orders are counted. For z = 0, first subtract n + 1. O(n + V log V) time, O(V) space. The answers need `long`.

**"I only want the largest value."**
Then a full list isn't needed. A binary trie over the prefixes finds it in O(20 · n) time and O(20 · n) space. See [[cses-maximum-xor-subarray|Maximum Xor Subarray]].

**"What if the numbers go up to 10^9?"**
An array with 2^30 `long` places needs 8 GB. And the answer itself can have up to about a billion values, so listing them makes no sense. Ask what is needed: the maximum, or the test of one given value. One value can be tested in O(n) expected time with a hash set.

**"Two arrays: which values x ^ y are possible with x from the first and y from the second?"**
Transform both mark arrays, multiply place by place, and transform once more. O(V log V) time, O(V) space. Then 0 needs no special rule.

**"Combinations of three prefix values instead of two?"**
Take the third power of each place instead of the square. O(V log V) again, but the bound for the numbers must be checked: V · D³ can exceed `long`. A computation modulo a prime can wrongly give 0, so say this risk.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Printing 0 because `f[0]` is above 0.** Example 1 then gives 8 values, `0 1 4 5 8 9 12 13` (verified). Place 0 is always above 0.
- **Never printing 0.** Then `2 2` gives only 2. Both cases need a test.
- **Thinking that all results are at most 10^6.** `1000000 48575` gives 1048575. An array with 10^6 + 1 places is too small.
- **Seeing that n² is too slow and giving up on pairs.** The number of *results* is small. That's the sign that pairs can be handled in groups.

### Implementation mistakes

> [!MISTAKE] Overwriting a before the difference is computed
> With `f[i] = a + b; f[i + half] = f[i] - b;`, the difference becomes a + b − b = a. Example 1 then prints all values from 1 to 15 (verified). Save both values first.

- **Forgetting the squares.** Two transforms in a row give back V times the marks. Example 1 prints `1 4 5 8`, the prefix values themselves (verified).
- **Forgetting the second transform.** Example 1 prints all values from 1 to 15 (verified), because every square is above 0 there.
- **A size that is not a power of two.** With the size 13 for Example 1, the program stops with an `ArrayIndexOutOfBoundsException` (verified).
- **`int` for the squares.** For 200,000 random numbers, 16 values are printed instead of 1,048,576 (verified).
- **Forgetting the empty prefix.** For the array `2 3`, the program then prints `0 3` (verified). The values 1 and 2 need the prefix 0, and the wrong 0 comes from the count of different values.

## 12. Pattern recognition

**The pattern:** the results of all pairs under an operation are a convolution. If the values are small, a transform handles all pairs at once.

**Signals in the problem statement:**

- "All values" or "how many pairs for each value", and not one best pair.
- The number of pairs is about 10^10, but the values are below about 10^6.
- The operation works bit by bit: xor, and, or.

**Related problems in this list:**

- [[cses-maximum-xor-subarray|Maximum Xor Subarray]]: the same prefix pairs, but only the largest result.
- [[cses-apples-and-bananas|Apples and Bananas]]: pair counts for sums, with an FFT.
- [[cses-sos-bit-problem|SOS Bit Problem]]: a loop over the bits with sums only.
- [[cses-and-subset-count|And Subset Count]]: a transform for the operation *and*.
- [[cses-range-xor-queries|Range Xor Queries]]: prefix xors for given ranges.
- [[cses-number-of-subset-xors|Number of Subset Xors]]: how many values are possible if any numbers may be chosen.

**Takeaway:** if there are too many pairs but few possible results, split the *values* by one bit, and look for a way to need only two smaller problems.

## 13. 60-second revision card

**Key insight:** for halves A and B of the marks, (A + B) and (A − B) combined with themselves give low + high and low − high. So sum and difference per bit turn the xor convolution into plain squares.

**Invariant:** after the steps for some bits, each place holds a sum of all marks that agree with it in the other bits, with a minus sign for each treated bit that is 1 in both places. At the end, `f[z]` = V · (ordered pairs of prefix values with xor z).

**Complexity:** O(n + V log V) time with V = 2^20, O(V) space.

**Code skeleton** (with counts instead of marks, so that place 0 can be corrected by a subtraction):

```java title="All Subarray Xors with counts and a Walsh–Hadamard transform"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in), size = 1;
        int[] prefix = new int[n + 1];
        for (int i = 1; i <= n; i++) {
            prefix[i] = prefix[i - 1] ^ read(in);
            while (size <= prefix[i]) size *= 2;
        }
        long[] f = new long[size];
        for (int p : prefix) f[p]++;                        // here f counts, it doesn't only mark
        transform(f);
        for (int v = 0; v < size; v++) f[v] *= f[v];
        transform(f);
        f[0] -= (long) size * (n + 1);                      // take away the pairs of a prefix with itself

        int count = 0;
        StringBuilder out = new StringBuilder();
        for (int v = 0; v < size; v++) {
            if (f[v] > 0) {
                count++;
                out.append(v).append(' ');
            }
        }
        System.out.println(count);
        System.out.println(out);
    }

    static void transform(long[] f) {
        for (int half = 1; half < f.length; half *= 2) {
            for (int i = 0; i < f.length; i++) {
                if ((i & half) != 0) continue;              // i is the partner with a 0 at this bit
                long a = f[i], b = f[i + half];
                f[i] = a + b;
                f[i + half] = a - b;
            }
        }
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

**Main traps:**

- 0 belongs to the answer only if two positions have the same prefix value.
- The size is a power of two above every prefix value; results can exceed 10^6.
- Save a and b before writing.
- `long` for the squares.

**What to say in one breath:** "Subarrays are pairs of prefix xors. I mark the prefix values among 2^20 places and need the pair counts for each xor. For each bit I replace pairs (a, b) by (a + b, a − b), then I square every place, and then I do the same loop again. Every place above 0 is an answer, except place 0, which counts only if a prefix value repeats."
