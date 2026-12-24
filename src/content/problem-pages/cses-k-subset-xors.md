---
problemId: cses-k-subset-xors
title: K Subset Xors
source: cses
sourceUrl: https://cses.fi/problemset/task/3192
difficulty: hard
patterns: [bit-manipulation, linear-basis, gaussian-elimination, counting]
relatedLessons: [a13-xor-tricks, a13-and-or-xor, a13-powers-of-two, a9-subsets, a1-time-complexity]
companies: []
timeToSolve: 45
---

## 1. Problem restatement

You get an array of n integers and a number k. The array has 2^n selections: each number is taken or not. Each selection has a value, the xor of its numbers. The empty selection has the value 0. Imagine the sorted list of all 2^n values, with repetitions. Print its first k entries.

Xor compares two numbers bit by bit: a result bit is 1 if the two bits are different, and 0 if they are equal.

**Example 1** (the CSES example)

```text
Input            Output
4 9              0 0 3 3 5 5 6 6 8
3 5 14 8
```

There are 16 selections. The value 0 comes from the empty selection, and also from all four numbers together: 3 xor 5 = 6, 6 xor 14 = 8, 8 xor 8 = 0. So 0 stands in the output twice.

**Example 2** (an extra example)

- Input: `2 4`, then `6 5`
- Output: `0 3 5 6`
- Why: the four selections give 0, 6, 5 and 6 xor 5 = 3. In sorted order that's 0, 3, 5, 6.

**What the problem statement guarantees**

- 1 ≤ n ≤ 2 · 10^5.
- 1 ≤ k ≤ min(2^n, 2 · 10^5), so the list has at least k entries.
- 0 ≤ x_i ≤ 10^9.
- Time limit: 1 second (memory limit 512 MB).

## 2. Practice first: try it before reading on

If you have not solved this yet, stop here and try. Two separate questions are hidden here: which different values come first, and how often does each one appear?

**How to practise**

1. Set a timer for 45 minutes and talk out loud.
2. Write the sorted list of all 16 values for 3, 5, 14, 8. How often does each value appear?
3. Do the same for `4 4 4`. Do you see a rule for the repetitions?
4. How many *different* values do you need at most?
5. Test with `7` and k = 1, with `0` and k = 2, and with 200,000 equal numbers.

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> Count how often each value appears in your list for the example. It's the same number for all of them. Why? This separates the question "how often" from the question "which values".

> [!HINT] Hint 2: the kind of tool you need
> A linear basis keeps at most 30 numbers with different highest bits, which can build all values. If r numbers are kept, there are 2^r different values, and each appears 2^(n − r) times. For the order, make the basis cleaner: the highest bit of each kept number should be 0 in all other kept numbers.

> [!HINT] Hint 3: almost the whole plan
> Build the basis and reduce it fully. Start with the list [0]. Take the basis numbers from the smallest to the largest. For each number b, append v xor b for every v of the list, in the same order. The list stays sorted. Stop when it has at least k divided by 2^(n − r) entries, rounded up. Print each entry 2^(n − r) times, until k numbers are printed. Take care that this power doesn't overflow.

**Check yourself before revealing the walkthrough**

- [ ] Example 1 gives `0 0 3 3 5 5 6 6 8`
- [ ] `4 4 4` with k = 6 gives `0 0 0 0 4 4`
- [ ] 34 equal numbers 4 with k = 5 give five zeros
- [ ] I can say why the list stays sorted when it doubles
- [ ] I never build more values than about twice the number I need

## 3. Interview script: understand the problem (≈4 min)

**Me:** The list is about selections, not about different values. So a value can appear several times?

**Interviewer:** Yes. In the example, 0 appears twice.

**Me:** And equal numbers in the array are different things to choose. With `4 4`, the selections "first 4" and "second 4" both count.

**Interviewer:** Right.

**Me:** Let me write down the whole list for the example.

```text
3 = 0011    5 = 0101    14 = 1110    8 = 1000

without 8:   {}=0   3    5    3,5=6   14   3,14=13   5,14=11   3,5,14=8
with 8:       8    11   13   14       6    5         3         0

sorted:      0 0   3 3   5 5   6 6   8 8   11 11   13 13   14 14
```

**Me:** Each value appears exactly twice. The second line has the same values as the first one, in another order. The reason is that 8 can be built from 3, 5 and 14.

**Interviewer:** How large can the repetitions get?

**Me:** With 200,000 equal numbers there are only two values. Each one appears 2^199,999 times. So I can never count that exactly in an `int` or a `long`. But I print at most 200,000 numbers. So I can stop counting there.

**Interviewer:** And how many different values can there be?

**Me:** Up to 2^30. I must build only the small ones.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| n ≤ 2 · 10^5 | Only about 30 steps per number are possible, and 2^(n − r) can be a huge number. |
| k ≤ 2 · 10^5 | I need at most 200,000 different values out of up to 2^30. |
| k ≤ 2^n | The list is long enough. I never run out of values. |
| 0 ≤ x_i ≤ 10^9 | 30 bits, so at most 30 basis numbers. |
| Time limit 1 s | Output in one piece. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| Repetitions are printed | I need the number of selections per value. |
| The empty selection counts | The first number is always 0. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| The order of the input doesn't matter | A selection has no order. |
| A space after the last number is allowed | CSES ignores it. |

### Edge cases I will keep in mind

- The smallest input: `7` with k = 1 and with k = 2.
- Only a zero: `0` with k = 2.
- Many repetitions, `4 4 4`, with a k that ends inside a group of equal values.
- No repetition: `1 2 4` with k = 8.
- Numbers that are close together: `1000000000 999999999`.
- 2^(n − r) doesn't fit into `int`: 34 times the number 4.

## 4. Think out loud: from first idea to best solution

> "Sorting all 2^n values is the direct way. If I group equal values, I need counts. Then I notice that all counts are equal, so only the different values matter. A basis gives me the smallest ones, and a cleaner basis gives them already sorted."

### Approach 1: List all selections and sort (too slow)

#### What I say out loud

> "I build the list of all values: each number doubles the list. Then I sort it and print the first k."

#### Intuition

This is the statement as a program. It works for about 20 numbers.

#### Algorithm

1. Start with the list [0].
2. For each number, append `v ^ number` for all values v in the list.
3. Sort the list, and print the first k entries.

#### Why it is correct

After each number, the list holds one entry per selection of the numbers so far. The old entries are the selections without the new number, the appended ones are those with it. Sorting keeps repetitions.

#### Dry run

Example 1:

| Number | List after it |
|---|---|
| 3 | 0, 3 |
| 5 | 0, 3, 5, 6 |
| 14 | 0, 3, 5, 6, 14, 13, 11, 8 |
| 8 | 0, 3, 5, 6, 14, 13, 11, 8, 8, 11, 13, 14, 6, 5, 3, 0 |

Sorted: 0, 0, 3, 3, 5, 5, 6, 6, 8, 8, 11, 11, 13, 13, 14, 14. The first 9 are printed.

#### Java code

```java title="Approach 1: list all selections and sort (only for small n)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;
import java.util.Arrays;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in), k = read(in);
        int[] x = new int[n];
        for (int i = 0; i < n; i++) x[i] = read(in);

        int[] all = allSubsets(x);
        Arrays.sort(all);
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < k; i++) out.append(all[i]).append(' ');
        System.out.println(out);
    }

    /** The xors of all 2^n subsets. */
    static int[] allSubsets(int[] x) {
        int[] xors = new int[1 << x.length];                // xors[0] = 0: the empty subset
        int size = 1;
        for (int number : x) {
            for (int i = 0; i < size; i++) xors[size + i] = xors[i] ^ number;
            size *= 2;
        }
        return xors;
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

#### Time complexity

**O(2^n · n)**: the list has 2^n entries, and sorting costs a factor of log(2^n) = n. At n = 30 it's over.

#### Space complexity

**O(2^n)**.

#### The bridge to the next approach

> "Equal values are stored many times. If I store each value once, together with its count, the list can be much shorter."

### Approach 2: Count the selections per value (too slow)

#### What I say out loud

> "I use a sorted map from value to number of selections. Each number builds a new map: skip it or take it. Counts above k are cut to k, since I never print more."

#### Intuition

The limit on the counts is needed: they grow like 2^n. Cutting is safe, because a value with at least k selections fills the whole output from its position on, and any count from k upwards gives the same output.

```text
numbers so far    value: count
3                 0:1  3:1
3, 5              0:1  3:1  5:1  6:1
3, 5, 14          0:1  3:1  5:1  6:1  8:1  11:1  13:1  14:1
3, 5, 14, 8       0:2  3:2  5:2  6:2  8:2  11:2  13:2  14:2
```

Notice that all counts in a line are equal, always. And a new number either doubles the number of values, or it doubles all counts.

#### Algorithm

1. Start with the map {0: 1}.
2. For each number: for each entry (v, c), add c to the counts of v and of `v ^ number` in a new map. Cut all counts to k.
3. Go through the last map in order and print each value as often as its count says, until k numbers are printed.

#### Why it is correct

The map holds, for each value, the number of selections of the numbers so far (or at least k, if it was cut). A selection of the longer list with the value w either skips the number and had w before, or takes it and had `w ^ number` before. If one of the two counts was cut, the sum is at least k and stays correct in the sense "at least k".

#### Dry run

Example 1: the picture above shows the map after each number. In the last map, the first five entries are printed with counts 2, 2, 2, 2, and only one of the two 8s, because then k = 9 is reached.

| Value | Count | Printed so far |
|---|---|---|
| 0 | 2 | 0 0 |
| 3 | 2 | 0 0 3 3 |
| 5 | 2 | 0 0 3 3 5 5 |
| 6 | 2 | 0 0 3 3 5 5 6 6 |
| 8 | 2, one is used | 0 0 3 3 5 5 6 6 8 |

#### Java code

```java title="Approach 2: count the selections per value (only for small inputs)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;
import java.util.Map;
import java.util.TreeMap;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in), k = read(in);
        int[] x = new int[n];
        for (int i = 0; i < n; i++) x[i] = read(in);

        StringBuilder out = new StringBuilder();
        int printed = 0;
        for (Map.Entry<Integer, Integer> e : countSubsets(x, k).entrySet()) {
            for (int c = 0; c < e.getValue() && printed < k; c++, printed++) out.append(e.getKey()).append(' ');
            if (printed == k) break;
        }
        System.out.println(out);
    }

    /** Different subset xor -> number of subsets that give it, but never more than cap. */
    static Map<Integer, Integer> countSubsets(int[] x, int cap) {
        Map<Integer, Integer> counts = new TreeMap<>();
        counts.put(0, 1);                                   // the empty subset
        for (int number : x) {
            Map<Integer, Integer> next = new TreeMap<>();
            for (Map.Entry<Integer, Integer> e : counts.entrySet()) {
                next.merge(e.getKey(), e.getValue(), Integer::sum);             // skip the number
                next.merge(e.getKey() ^ number, e.getValue(), Integer::sum);    // take it
            }
            next.replaceAll((value, count) -> Math.min(count, cap));
            counts = next;
        }
        return counts;
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

#### Time complexity

**O(n · A · log A)**, where A ≤ 2^30 is the number of different values. If A is small, this is fine, but 30 independent numbers are enough to make it impossible.

#### Space complexity

**O(A)** map entries.

#### The bridge to the next approach

> "Two observations help. First, all counts are equal. If I know the number of different values, I know the count. Second, I need only the k smallest values, but the map builds all of them. Can I build the small ones alone? A value is small if its high bits are 0. So I want to avoid numbers with high bits. In a basis, each number has its own highest bit. Then I can leave out the ones with high bits."

### Approach 3: Use only the low basis numbers, then sort

#### What I say out loud

> "I build a linear basis: at most 30 numbers with different highest bits and the same possible values. With r basis numbers, there are 2^r values, and each appears 2^(n − r) times. The smallest values use only the basis numbers with the lowest highest bits. I take as many of them as I need, build their combinations, and sort."

#### Intuition

**The basis** is explained on [[cses-maximum-xor-subset|Maximum Xor Subset]]. In short: a new number is reduced from its highest bit down by the kept numbers. If something is left, it is stored under its highest bit. The kept numbers can build exactly the same values as all input numbers.

**How often?** [[cses-number-of-subset-xors|Number of Subset Xors]] shows both facts: there are 2^r different values, and each belongs to 2^(n − r) selections. Here, n − r is the number of input numbers that became 0. Each of them doubles all counts.

**Which values are small?** Example 1 gives the basis 3, 5, 14, with the highest bits 1, 2 and 3.

```text
use only    3            0  3                      all below 2^2 = 4
use         3, 5         0  3  5  6                all below 2^3 = 8
use         3, 5, 14     ... and 8  11  13  14     all at least 2^3 = 8
```

Notice the border. A value that uses 14 has a 1 at bit 3, since no other basis number has this bit. A value without 14 has a 0 there. So everything without 14 is smaller than everything with 14.

#### Algorithm

1. Build the basis and count its numbers, r.
2. `copies` = 2^(n − r), cut to k. `needed` = k / `copies`, rounded up.
3. Start with [0]. Take the basis numbers from the lowest highest bit upwards. For each one, double the list with `v ^ basis[b]`. Stop as soon as the list has at least `needed` values.
4. Sort the list. Entry number i of the output is `values[i / copies]`.

#### Why it is correct

**The list holds the smallest values.** Let b be the highest bit of the first basis number that was not used. Each value in the list is built from numbers below 2^b, so it is below 2^b. Every other value uses at least one number from b upwards. Take the largest highest bit among the used ones, say h ≥ b. No other used number has a 1 there: the used numbers with lower highest bits can't. So the value has a 1 at bit h and is at least 2^h ≥ 2^b. All missing values are larger than all listed ones.

**The list is long enough.** The guarantee k ≤ 2^n gives `needed` ≤ 2^r. So the basis numbers suffice to reach `needed`.

**The counts are right.** Each different value fills `copies` places of the sorted list. If the real count was cut to k, only the value 0 is needed, and it fills everything.

#### Dry run

Example 1, k = 9:

| Step | State |
|---|---|
| Basis: 3, 5 and 14 are stored; 8 ^ 14 = 6, 6 ^ 5 = 3, 3 ^ 3 = 0 | bit 1: 3, bit 2: 5, bit 3: 14 |
| Counts | r = 3, `copies` = 2^(4−3) = 2, `needed` = 5 |
| Use 3 | 0, 3 |
| Use 5 | 0, 3, 5, 6 (4 values: not enough) |
| Use 14 | 0, 3, 5, 6, 14, 13, 11, 8 |
| Sort | 0, 3, 5, 6, 8, 11, 13, 14 |
| Print the places 0 to 8, each value twice | 0 0 3 3 5 5 6 6 8 |

#### Java code

```java title="Approach 3: use only the low basis numbers, then sort"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;
import java.util.Arrays;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in), k = read(in);
        int[] basis = new int[30];                          // basis[b]: a number with highest bit b, or 0
        int rank = 0;
        for (int i = 0; i < n; i++) if (insert(basis, read(in))) rank++;

        int copies = n - rank >= 18 ? k : Math.min(k, 1 << (n - rank));     // 2^18 > 200,000 >= k
        int needed = (k + copies - 1) / copies;             // so many different values

        int[] values = new int[2 * needed];                 // values[0] = 0
        int size = 1;
        for (int b = 0; b < 30 && size < needed; b++) {     // small highest bits first
            if (basis[b] == 0) continue;
            for (int i = 0; i < size; i++) values[size + i] = values[i] ^ basis[b];
            size *= 2;
        }
        Arrays.sort(values, 0, size);

        StringBuilder out = new StringBuilder();
        for (int i = 0; i < k; i++) out.append(values[i / copies]).append(' ');
        System.out.println(out);
    }

    /** True if x is not a subset xor of the earlier numbers. Then the basis gets one more number. */
    static boolean insert(int[] basis, int x) {
        for (int b = basis.length - 1; b >= 0; b--) {
            if ((x >> b & 1) == 0) continue;
            if (basis[b] == 0) {
                basis[b] = x;
                return true;
            }
            x ^= basis[b];                                  // bit b becomes 0
        }
        return false;                                       // x became 0
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

#### Time complexity

**O(n · B + k log k)** with B = 30 bits. The basis costs at most 30 steps per number. The list has fewer than 2 · `needed` ≤ 2k values, because it doubles only while it is too short. Sorting them costs O(k log k).

#### Space complexity

**O(B + k)**: the basis and the list. The output needs O(k) as well.

#### The bridge to the next approach

> "This is fast enough. But why do I have to sort? Up to 0, 3, 5, 6 the list was sorted by itself. Then came 14, 13, 11, 8, in falling order. The number 14 = 1110 disturbs the bits 1 and 2, in which the old values differ. If the new basis number had zeros at these bits, it would only add the new high bit, and the order would stay."

### Approach 4: Reduce the basis, and the list stays sorted (recommended)

#### What I say out loud

> "I clean the basis: the highest bit of each basis number is removed from all other basis numbers. Then the values can be built in increasing order. Each step appends a copy of the list with a new basis number, and the copy is sorted, too."

#### Intuition

Call the highest bits of the basis numbers **pivot bits**. In Example 1 they are 1, 2 and 3.

```text
pivot bits      3 2 1                     3 2 1
14              1 1 1 0     ^ 3, ^ 5      1 0 0 0  =  8
 5              0 1 0 1     ------->      0 1 0 1  =  5
 3              0 0 1 1                   0 0 1 1  =  3
```

After the cleaning, each pivot column has exactly one 1. (The last column is no pivot bit, so it may have several.) The possible values are still the same, because replacing y by `y ^ x` never changes them, if x stays.

Now each pivot bit of a value tells directly whether its basis number is used. And the values are sorted by their pivot bits alone:

```mermaid title="Each reduced basis number appends a sorted copy"
flowchart LR
    A["0"] -->|"use 3"| B["0, 3"]
    B -->|"use 5"| C["0, 3, 5, 6"]
    C -->|"use 8"| D["0, 3, 5, 6, 8, 11, 13, 14"]
```

Notice the last step. 8 ^ 0, 8 ^ 3, 8 ^ 5, 8 ^ 6 is 8, 11, 13, 14: the same order as before, moved up. With the old number 14, it was 14, 13, 11, 8.

#### Algorithm

1. Build the basis; compute r, `copies` and `needed` as in Approach 3.
2. `reduce`: for each pivot bit b from low to high, and each lower pivot bit c: if `basis[b]` has a 1 at bit c, xor `basis[c]` to it.
3. Build the list from the lowest basis number upwards: append `values[i] ^ basis[b]` for i = 0, 1, 2, … in this order.
4. Print `values[i / copies]` for i = 0 to k − 1.

#### Why it is correct

**The reduction works.** Look at `basis[b]`, when all lower numbers are already reduced. To xor `basis[c]` clears bit c. It changes no other pivot bit below b, because the reduced `basis[c]` has zeros at all of them. So after the loop, all lower pivot bits of `basis[b]` are 0. Higher pivot bits are 0 anyway, since b is its highest bit.

**Two values are ordered by their pivot bits.** Let u and v be different values, and let b be the highest bit in which they differ. `u ^ v` is a value too, and b is its highest bit. The highest bit of a non-zero value is always a pivot bit. So the decision between u and v falls at a pivot bit. If I read the pivot bits of a value as a binary number, this number sorts the values.

**The list is in this order.** In the list, place m uses exactly the basis numbers that are given by the binary digits of m. That's how the doubling works: the new half has one more digit at the front. And with a reduced basis, "number j is used" is the same as "pivot bit j is 1". So the pivot bits of `values[m]` are the digits of m, and the values increase with m.

That the list contains the *smallest* values was shown in Approach 3.

**The 30-second version to say to the interviewer:**

> "With r basis numbers there are 2^r different values, and each one comes from 2^(n − r) selections. So I need the smallest k / 2^(n − r) different values. I reduce the basis so that each highest bit appears in only one basis number. Then a value's position is given by which basis numbers it uses, read as a binary number. So I start with 0, take the basis numbers from small to large, and append a copy of the list with the new number. The list is sorted all the time, and I stop when it's long enough."

#### Dry run

Example 1, k = 9. The basis is 3, 5, 14, with r = 3, `copies` = 2 and `needed` = 5.

| Step | What happens | Result |
|---|---|---|
| Reduce 5 | bit 1 of `0101` is 0 | 5 stays |
| Reduce 14, bit 1 | `1110` ^ `0011` | 13 = `1101` |
| Reduce 14, bit 2 | `1101` ^ `0101` | 8 = `1000` |
| List, use 3 | | 0, 3 |
| List, use 5 | 4 < 5 values, go on | 0, 3, 5, 6 |
| List, use 8 | 8 ≥ 5 values, stop | 0, 3, 5, 6, 8, 11, 13, 14 |
| Output | places 0 to 8, divided by 2 | 0 0 3 3 5 5 6 6 8 |

Example 2, `6 5` with k = 4: 6 is stored at bit 2, and 5 ^ 6 = 3 at bit 1. Reducing gives 6 ^ 3 = 5. The list grows from 0 to 0, 3 to 0, 3, 5, 6.

#### Java code

```java title="Approach 4: reduce the basis, and the list stays sorted (recommended)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in), k = read(in);
        int[] basis = new int[30];                          // basis[b]: a number with highest bit b, or 0
        int rank = 0;
        for (int i = 0; i < n; i++) if (insert(basis, read(in))) rank++;

        int copies = n - rank >= 18 ? k : Math.min(k, 1 << (n - rank));     // 2^18 > 200,000 >= k
        int needed = (k + copies - 1) / copies;             // so many different values

        reduce(basis);
        int[] values = new int[2 * needed];                 // sorted all the time; values[0] = 0
        int size = 1;
        for (int b = 0; b < 30 && size < needed; b++) {     // small highest bits first
            if (basis[b] == 0) continue;
            for (int i = 0; i < size; i++) values[size + i] = values[i] ^ basis[b];
            size *= 2;
        }

        StringBuilder out = new StringBuilder();
        for (int i = 0; i < k; i++) out.append(values[i / copies]).append(' ');
        System.out.println(out);
    }

    /** True if x is not a subset xor of the earlier numbers. Then the basis gets one more number. */
    static boolean insert(int[] basis, int x) {
        for (int b = basis.length - 1; b >= 0; b--) {
            if ((x >> b & 1) == 0) continue;
            if (basis[b] == 0) {
                basis[b] = x;
                return true;
            }
            x ^= basis[b];                                  // bit b becomes 0
        }
        return false;                                       // x became 0
    }

    /** Afterwards the highest bit of each basis number is 0 in all other basis numbers. */
    static void reduce(int[] basis) {
        for (int b = 0; b < basis.length; b++) {
            for (int c = 0; c < b; c++) {
                if (basis[c] != 0 && (basis[b] >> c & 1) == 1) basis[b] ^= basis[c];
            }
        }
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

#### Time complexity

**O(n · B + B² + k)** with B = 30: the basis, the reduction with at most 435 pairs, and a list with fewer than 2k values. For n = k = 200,000 that's at most 6,000,000 steps for the basis and 400,000 for the list. On my laptop the whole program took about 0.09 seconds for random numbers, the same as Approach 3 (three runs, JDK 17, with the start of the JVM). So the gain is not speed. The gain is that the order is understood.

#### Space complexity

**O(B + k)** for the basis and the list. The input isn't stored.

#### The bridge to the next approach

> "The proof says more than I used. The digits of m tell which basis numbers the m-th value contains. So I can compute the m-th value directly, without the list. This helps if somebody asks for one place far away."

### Alternative: Compute the value at a given place

#### What I say out loud

> "The m-th different value has the digits of m at its pivot bits. I go from the highest pivot down. If the bit isn't what I want, I xor the basis number. This even works without reducing the basis."

#### Intuition

It's like choosing the digits of a number from left to right. At each pivot bit, exactly one basis number is left that can change it. So I can set each pivot bit as I like.

```text
place 4 of the different values, basis 3, 5, 14 (not reduced)
digits of 4:   1 0 0   for the pivot bits 3, 2, 1

bit 3:  wanted 1, is 0   ->  0 ^ 14 = 14 = 1110
bit 2:  wanted 0, is 1   ->  14 ^ 5 = 11 = 1011
bit 1:  wanted 0, is 1   ->  11 ^ 3 =  8 = 1000      the value is 8
```

#### Algorithm

1. Build the basis as before, without reducing it.
2. `valueAt(index)`: go through the pivot bits from the highest to the lowest. The highest one belongs to the digit r − 1 of `index`, the next to r − 2, and so on.
3. If the pivot bit of the value differs from the digit, xor the basis number.
4. Output place i has the index i / 2^(n − r). If n − r ≥ 18, the index is 0, since i < 200,000 < 2^18.

#### Why it is correct

When a pivot bit is set, later basis numbers don't change it, because their highest bits are lower. So at the end, all pivot bits are the digits of `index`. There's only one value with these pivot bits: two such values would have a xor whose highest bit is not a pivot bit, and so the xor is 0. As the values are sorted by their pivot bits, this is the value with exactly `index` smaller ones.

#### Dry run

Example 1, basis 3, 5, 14 (pivot bits 1, 2, 3), n − r = 1:

| Output places | index | bit 3 | bit 2 | bit 1 | Value |
|---|---|---|---|---|---|
| 0, 1 | 0 | 0 | 0 | 0 | 0 |
| 2, 3 | 1 | 0 | 0 | 3 | 3 |
| 4, 5 | 2 | 0 | 5 | 5 | 5 |
| 6, 7 | 3 | 0 | 5 | 6 | 6 |
| 8 | 4 | 14 | 11 | 8 | 8 |

The columns show the value after the decision at this bit.

#### Java code

```java title="Alternative: compute the value at a given place"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in), k = read(in);
        int[] basis = new int[30];                          // basis[b]: a number with highest bit b, or 0
        int rank = 0;
        for (int i = 0; i < n; i++) if (insert(basis, read(in))) rank++;

        StringBuilder out = new StringBuilder();
        for (int i = 0; i < k; i++) {
            int index = n - rank >= 18 ? 0 : i >> (n - rank);       // each value fills 2^(n - rank) places
            out.append(valueAt(basis, rank, index)).append(' ');
        }
        System.out.println(out);
    }

    /** The different subset xor with exactly index smaller ones. */
    static int valueAt(int[] basis, int rank, int index) {
        int value = 0, place = rank;
        for (int b = 29; b >= 0; b--) {
            if (basis[b] == 0) continue;
            place--;                                        // this bit of index decides bit b of the value
            if ((value >> b & 1) != (index >> place & 1)) value ^= basis[b];
        }
        return value;
    }

    /** True if x is not a subset xor of the earlier numbers. Then the basis gets one more number. */
    static boolean insert(int[] basis, int x) {
        for (int b = basis.length - 1; b >= 0; b--) {
            if ((x >> b & 1) == 0) continue;
            if (basis[b] == 0) {
                basis[b] = x;
                return true;
            }
            x ^= basis[b];                                  // bit b becomes 0
        }
        return false;                                       // x became 0
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

#### Time complexity

**O((n + k) · B)**: at most 30 steps per output number. For n = k = 200,000 that's 12,000,000 steps, about 0.1 seconds on my laptop.

#### Space complexity

**O(B)** besides the output.

## 5. Comparison table

n = number of values, k = number of outputs, B = 30 = number of bits, A ≤ 2^30 = number of different values. No approach depends on chance.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. List all and sort | O(2^n · n) | O(2^n · n) | O(2^n) |
| 2. Count per value | O(n · A log A) | O(n · A log A) | O(A) |
| 3. Low basis numbers, then sort | O(n · B + k log k) | O(n · B + k log k) | O(B + k) |
| 4. Reduced basis, sorted list | O(n · B + B² + k) | O(n · B + B² + k) | O(B + k) |
| Alternative: value at a place | O((n + k) · B) | O((n + k) · B) | O(B) |

The output text with k numbers is not counted.

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. List all and sort | Nothing to prove | n up to about 20 | To check other programs |
| 2. Count per value | Shows that all counts are equal | All values are built | If the numbers have few bits |
| 3. Low basis numbers, then sort | Needs no reduced basis | One more proof about the small values, and a sort | If you don't trust your reduction |
| 4. Reduced basis, sorted list | Short loop, values come in order | The reduction needs a reason | The answer in an interview |
| Alternative: value at a place | No list; reaches far places | A little harder to get right | If single places are asked |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 4. If the reduction is not clear to you in the interview, give Approach 3. It's a complete and fast solution.

**Is it optimal?** In the worst case, a program must read essentially all n numbers and print k numbers. So O(n + k) is a lower bound. The factor of 30 for the basis is small.

**When another one is better in practice:** for questions about single places, such as "what is entry number 10^12?", take the alternative.

**Where to stop:** after Approach 4. Spend the rest of the time on the overflow of 2^(n − r).

## 7. Interview script: code it and test it

### What I say while coding

> "`insert` tells me whether a number was new. So I count the rank r while reading."

> "2^(n − r) can be a huge number. In Java, `1 << 33` is 2 and not 2^33. So I check first: from 18 on, the power is larger than any k, and I take k."

> "`needed` is k divided by `copies`, rounded up. So I write `(k + copies - 1) / copies`."

> "The array has 2 · `needed` places. The list doubles only while it is shorter than `needed`, so it never gets longer than that."

> "In the output, place i belongs to the different value number i / `copies`."

### Testing out loud

**A normal case, Example 1:** the reduced basis is 3, 5, 8, and the list is 0, 3, 5, 6, 8, … It prints `0 0 3 3 5 5 6 6 8`. Correct.

**The smallest input, `7` with k = 1:** r = 1, `copies` = 1, `needed` = 1. The list stays [0]. It prints 0. With k = 2, `needed` is 2, and it prints `0 7`. Correct.

**Only a zero, `0` with k = 2:** r = 0, `copies` = 2, `needed` = 1. It prints `0 0`: the empty selection and the zero. Correct.

**Many repetitions, `4 4 4`:** r = 1, and `copies` = 4. With k = 8 it prints `0 0 0 0 4 4 4 4`. With k = 6, `needed` is 2, and it prints `0 0 0 0 4 4`. Correct.

**No repetition, `1 2 4` with k = 8:** r = 3, `copies` = 1. It prints `0 1 2 3 4 5 6 7`. Correct.

**Close numbers, `1000000000 999999999` with k = 4:** 10^9 is stored at bit 29, and 1023 at bit 9. Reducing 10^9 gives 999999999. The list is 0, 1023, 999999999, 1000000000. Correct.

**A large power, 34 times the number 4 with k = 5:** r = 1 and n − r = 33 ≥ 18. So `copies` = 5 and `needed` = 1. It prints `0 0 0 0 0`. Correct.

**Official tests:** the site stores 2 small CSES tests, with n = 4 and n = 10. All programs pass them. As this is little, I also compared all programs with the sorted list of all selections for 1,400 small random inputs, as far as they can run them. Approaches 3 and 4 and the alternative ran with n = k = 200,000 against a separate reference program.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 3 min | Repetitions, empty selection |
| List and counts | 5 min | All counts are equal |
| Basis and rank | 8 min | 2^r values, 2^(n − r) times each |
| Order of the values | 9 min | Pivot bits, reduced basis, doubling list |
| Code | 9 min | Insert, reduce, list, output |
| Test | 5 min | Example 1, `4 4 4`, the large power |
| Challenges and follow-ups | 4 min | Proof of the order |
| Reserve | 2 min | |

**Where the time should go:** into the picture with 14 before and 8 after the reduction. It explains why the list stays sorted.

**If you get stuck:**

1. If you don't see the counts, list a small example such as `4 4 4` or `3 5 14 8` completely.
2. If the order is unclear, use Approach 3: take the low basis numbers and sort. Say that you'd like to avoid the sort and come back to it later.
3. If the reduction fails in a test, print the basis in binary. Each pivot column must have a single 1.

## 9. Interviewer challenges

### About the idea

#### Why does every value appear equally often?

**What they are testing:** the fact on which the whole count rests.

**How to reason:** each input number either joined the basis or became 0. What does a number that became 0 do to the counts?

**What I say:** "Fix the choice for the n − r numbers that did not join the basis, in any way. Their xor is some value w. Now I want the total v. So the basis members must give `v ^ w`, and exactly one selection of them does that. So for each of the 2^(n − r) choices there's exactly one completion. That's 2^(n − r) selections for every v."

**Nuance:** here "basis members" means the original input numbers that were stored in a reduced form. They are independent as well, since they can build the same 2^r values.

#### Do I need the k smallest numbers of the array for this?

**What they are testing:** whether you mix this up with the problem for sums.

**How to reason:** for sums, small numbers give small sums. Is this true for xor?

**What I say:** "No. With xor, two large numbers can give a very small value: 1000000000 and 999999999 give 1023. So I can't decide by the size of an input number. After building the basis the size matters: the basis numbers have different highest bits, and the low ones give the small values."

**Nuance:** for sums, a heap over the sorted numbers works, as in [[cses-k-subset-sums-i|K Subset Sums I]]. That method relies on the fact that adding a number never makes a sum smaller.

### About the implementation

#### What exactly happens if you forget the check for the large power?

**What they are testing:** whether you know the shift rules of Java.

**How to reason:** for an `int`, only the lowest five bits of the shift distance are used. What are 1 << 31, 1 << 32 and 1 << 33?

**What I say:** "1 << 31 is negative, 1 << 32 is 1, and 1 << 33 is 2. For 34 equal numbers 4 and k = 5, n − r is 33, and I would print each value only twice: 0 0 4 4 0. The right answer is five zeros."

**Nuance:** I ran it, and this is the output. With 40 numbers 4, the result is right by luck: n − r is 39, and 1 << 39 is 128, which is still more than k = 5.

## 10. Follow-up questions the interviewer might ask

**"Print only entry number K of the sorted list, with K up to 10^18."**
Use the alternative: the index is K / 2^(n − r), counted from 0, and it's 0 if n − r ≥ 60. O(n · B) for the basis, O(B) for the entry, O(B) space.

**"Print the k largest values."**
The place m from the end of the different values is 2^r − 1 − m. Compute these places with the alternative, or start with the largest value and xor the entries of the list to it: with a reduced basis, `max ^ values[m]` is the m-th largest. O(n · B + k) time.

**"How many selections have a value of at most X?"**
Go through the bits from the top and keep the one value that agrees with X so far. At a pivot bit where X has a 1, all values with a 0 there are smaller: add 2^(number of lower pivots). At any other bit the value is fixed. If it differs from X there, stop: all values that are left are smaller, or none is. Then multiply by 2^(n − r), as a big number or modulo a prime. O(B) after the basis.

**"Sums instead of xors."**
There's no basis then. Sort the numbers and use a heap that creates the next candidates. O(n log n + k log k). See [[cses-k-subset-sums-i|K Subset Sums I]] and [[cses-k-subset-sums-ii|K Subset Sums II]].

**"Print each different value once."**
Leave out the counts: print the first k places of the list. Then k must be at most 2^r. O(n · B + k) time.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Printing each different value once.** For Example 1 that starts with `0 3 5 6 8 11 13 14` (verified). The task counts selections.
- **Taking the smallest input numbers.** Small values can come from large numbers.
- **Building the list from the highest basis number down.** Example 1 then gives `0 0 8 8 5 5 13 13 3` (verified). The small values use the *low* basis numbers.
- **Trusting that the basis is reduced after inserting.** It has different highest bits, but lower pivot bits can still be 1, like in 14 = `1110`.

### Implementation mistakes

> [!MISTAKE] Forgetting to reduce the basis
> Without `reduce(basis)`, Example 1 ends with `6 6 14` instead of `6 6 8`, and Example 2 gives `0 3 6 5` (verified).

- **`1 << (n - rank)` without a limit.** 34 numbers 4 with k = 5 give `0 0 4 4 0` instead of five zeros (verified). With 32 numbers, the power is negative and the program stops with an exception (verified).
- **In the alternative: `if (digit == 1) value ^= basis[b]`.** This ignores what the bit is already. Example 1 ends with 14 instead of 8 (verified).
- **Rounding `needed` down.** For k = 9 and `copies` = 2, five different values are needed, not four.
- **Building all 2^r values.** With r = 30 that's a billion. Stop as soon as the list is long enough.

## 12. Pattern recognition

**The pattern:** a reduced linear basis turns "the m-th smallest xor" into the binary digits of m.

**Signals in the problem statement:**

- "k smallest" or "k-th" together with the xor of any selection.
- Repetitions count, and n is far too large for exact counts.
- The numbers have about 30 bits.

**Related problems in this list:**

- [[cses-maximum-xor-subset|Maximum Xor Subset]]: teaches the basis; the last entry of the sorted list.
- [[cses-number-of-subset-xors|Number of Subset Xors]]: the number of different entries.
- [[cses-square-subsets|Square Subsets]]: how often the value 0 appears, for vectors of primes.
- [[cses-k-subset-sums-i|K Subset Sums I]]: the same question for sums, with a heap.
- [[cses-system-of-linear-equations|System of Linear Equations]]: the reduced form for normal numbers.

**Takeaway:** separate "which values" from "how often". The reduced basis answers the first, and the rank answers the second.

## 13. 60-second revision card

**Key insight:** each of the 2^r different values appears 2^(n − r) times. With a reduced basis, value number m uses the basis numbers given by the binary digits of m.

**Invariant:** the list is always sorted, and it holds the smallest different values.

**Complexity:** O(30 · n + k) time, O(30 + k) space.

**Code skeleton** (this version keeps the basis reduced after each number):

```java title="K Subset Xors with a basis that is always reduced"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in), k = read(in), rank = 0;
        int[] basis = new int[30];
        for (int i = 0; i < n; i++) {
            int x = read(in);
            for (int b = 29; b >= 0; b--) if ((x >> b & 1) == 1) x ^= basis[b];     // full reduction
            if (x == 0) continue;
            int top = 31 - Integer.numberOfLeadingZeros(x);
            for (int b = top + 1; b < 30; b++) if ((basis[b] >> top & 1) == 1) basis[b] ^= x;
            basis[top] = x;                                 // the basis stays reduced
            rank++;
        }
        int shift = Math.min(18, n - rank);                 // each value fills 2^shift places
        int[] values = new int[2 * ((k - 1 >> shift) + 1)];
        int size = 1;
        for (int b = 0; b < 30 && size <= k - 1 >> shift; b++) {
            if (basis[b] == 0) continue;
            for (int i = 0; i < size; i++) values[size + i] = values[i] ^ basis[b];
            size *= 2;
        }
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < k; i++) out.append(values[i >> shift]).append(' ');
        System.out.println(out);
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

**Main traps:**

- Repetitions: 2^(n − r) per value, cut at k.
- Never shift an `int` by 31 or more.
- Reduce the basis, or sort the list.
- Start with the lowest basis number, and stop when enough values are there.

**What to say in one breath:** "I build a basis with r numbers. There are 2^r different values, each 2^(n − r) times. I clean the basis so that each highest bit appears in one number only. Then I start with 0, take the basis numbers from low to high, and append the list xor the new number. It stays sorted. I stop when I have enough values and print each one 2^(n − r) times."
