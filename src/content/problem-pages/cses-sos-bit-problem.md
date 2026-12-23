---
problemId: cses-sos-bit-problem
title: SOS Bit Problem
source: cses
sourceUrl: https://cses.fi/problemset/task/1654
difficulty: hard
patterns: [bit-manipulation, dynamic-programming, sum-over-subsets, counting]
relatedLessons: [a13-and-or-xor, a13-bitmasking, a11-bitmask-dp, a2-prefix-suffix, a14-deriving-optimization]
companies: []
timeToSolve: 45
---

## 1. Problem restatement

You get a list of n whole numbers. Look at each number x of the list, one after another, and answer three questions about it. In each question, y goes through the whole list, and x itself is included.

1. For how many y is `x | y = x`? Here `|` is the bitwise OR.
2. For how many y is `x & y = x`? Here `&` is the bitwise AND.
3. For how many y is `x & y` not 0?

Print one line with the three counts for each x, in the order of the list.

**Example 1** (the CSES example)

- Input: `5`, then `3 7 2 9 2`
- Output: five lines: `3 2 5`, `4 1 5`, `2 4 4`, `1 1 3`, `2 4 4`
- Why, for the first element x = 3: `3 | y = 3` holds for 3, 2 and 2. `3 & y = 3` holds for 3 and 7. And `3 & y` is not 0 for all five elements.

**Example 2** (an extra example)

- Input: `5`, then `6 3 1 3 4`
- Output: five lines: `2 1 4`, `3 2 4`, `1 3 3`, `3 2 4`, `1 2 2`
- Why, for the first element x = 6: `6 | y = 6` holds for 6 and 4. `6 & y = 6` holds only for 6. And `6 & y` is not 0 for 6, 3, 3 and 4.

**What the problem statement guarantees**

- 1 ≤ n ≤ 2 · 10^5.
- 1 ≤ x_i ≤ 10^6 for each element.
- Time limit: 1 second (memory limit 512 MB).

## 2. Practice first: try it before reading on

If you have not solved this yet, stop here and try. The final program is short, but the idea in it is new for most people. The page builds it up from the beginning.

**How to practise**

1. Set a timer for 45 minutes and talk out loud.
2. Write the numbers of Example 2 in binary, below each other. Answer the three questions for x = 6 by looking at the columns.
3. Say in words what each question means for the ones and zeros.
4. Say a first solution, and count its steps for n = 200,000.
5. Look at the limit for the values. How many different values can there be?
6. Write a solution for the full limits, and test it with both examples.

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> Think of each number as the set of positions where it has a 1. Which relation between two sets does each question ask for? And can you get the third answer from a question of the first kind, asked for a different number?

> [!HINT] Hint 2: the kind of tool you need
> All values are below 2^20, which is about a million. So you can prepare an answer for every possible value, not only for those in the list. The answers for different values share most of their work. Try to build them by looking at one bit position at a time.

> [!HINT] Hint 3: almost the whole plan
> Start with an array that says how often each value is in the list. Go through the 20 bit positions. In the round for one position, every value that has a 1 there also adds the number stored for the same value with a 0 there. After all rounds, each entry is the answer to question 1. For question 2, do the same in the other direction. For question 3, flip all 20 bits of x, read the first array there, and subtract that from n.

**Check yourself before revealing the walkthrough**

- [ ] Both examples give the right lines
- [ ] A list with one element gives `1 1 1`
- [ ] For `5 5 5` every line is `3 3 3`
- [ ] For `8 7` both lines are `1 1 1`
- [ ] n = 200,000 with different values up to 1,000,000 finishes within a second

## 3. Interview script: understand the problem (≈5 min)

**Me:** Three counts for each element. Before I think about speed, I'd like to translate the conditions into plain words. Let me write Example 2 in binary, with the bit positions 2, 1, 0.

```text
value   binary   positions with a 1
  6      110      {2, 1}
  3      011      {1, 0}
  1      001      {0}
  3      011      {1, 0}
  4      100      {2}
```

**Me:** OR keeps every 1 from both numbers. If `x | y = x`, then y brought no new 1. So the positions of y are a **subset** of the positions of x. For x = 6 these are 6 and 4.

**Interviewer:** Good. And the AND?

**Me:** AND keeps only the 1s that both have. If `x & y = x`, no 1 of x was lost, so y has all of them, and maybe more. The set of y is a **superset** of the set of x. And `x & y` not 0 means that they share at least one position.

**Interviewer:** Does x count itself?

**Me:** The example must tell me. For 9, the first answer is 1, and no other element fits into 9. So yes, x is counted. And the value 2 is in the list twice: its lines are equal, and each 2 counts both.

**Interviewer:** Right. You count positions of the list, not different values.

**Me:** The third question bothers me, because "share at least one" can happen in many ways. The opposite is easier: "share none". That means that y lies completely in the positions where x has a 0. So it's again a subset question, for x with all bits flipped.

```text
x = 6                 110
flipped               001    the positions where 6 has a 0
subsets of 001        001, 000
in the list           1 is there once, 0 never
sharing nothing: 1    sharing something: 5 - 1 = 4
```

**Interviewer:** Nice. So how many questions are left?

**Me:** Two kinds: count the subsets of a set, and count the supersets of a set.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| 1 ≤ n ≤ 2 · 10^5 | Comparing all pairs is 4 · 10^10 comparisons. Too many. |
| 1 ≤ x_i ≤ 10^6 | 10^6 is below 2^20 = 1,048,576. An array with one place for each possible value is small. |
| Time limit 1 s | The target is some tens of millions of steps. |
| Memory limit 512 MB | A few arrays of 2^20 numbers are no problem: 4 MB for each `int` array. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| y may be x itself | Each of the three answers is at least 1. No special treatment. |
| Equal elements count separately | I store how often each value occurs, not only whether it occurs. |
| One line per element, in input order | Equal elements get equal lines. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| The numbers are separated by spaces or line ends | I read them with a tokenizer, so line breaks don't matter. |
| Printing 200,000 lines should be done in one piece | Printing each line on its own is slow in Java. I collect the text first. |

### Edge cases I will keep in mind

- One element: `1`. All three answers are 1.
- Equal elements: `5 5 5`.
- Elements without a common bit: `1 2 4`.
- One element contains the other: `7 1`.
- Values with a different number of binary digits: `8 7`. Flipping 7 must also give position 3.
- The largest value: `1000000`.
- The largest list: 200,000 elements.

## 4. Think out loud: from first idea to best solution

> "Comparing each pair is right but too slow. The values are small, so I count how often each value occurs, and ask only for the values that could fit. That's better, but there are still billions of steps, because the same small sums are added again and again for different x. So I look for partial sums that can be shared. The trick is to free the bits one at a time. First I keep all these partial sums in layers, and then I notice that one array is enough."

Some notation first, since every program below uses it. Position i is counted from the right, starting with 0.

| Expression | In words |
|---|---|
| `1 << i` | the number whose only 1 is at position i, so 2^i |
| `(m & (1 << i)) != 0` | "m has a 1 at position i" |
| `m \| (1 << i)` | m, with position i set to 1 |
| `m ^ (1 << i)` | m, with position i flipped; if it was 1, it is now 0 |

A number that is meant as a set of positions is called a **mask**. The lesson [[a13-bitmasking|Bitmasking]] practises these expressions.

### Approach 1: Compare every pair (too slow)

#### What I say out loud

> "I take the three conditions as they are written. For each x I go through the list and test each y."

#### Intuition

Here is the comparison of x = 6 with the whole list. A position is important only where one of the numbers has a 1 and the other does not.

```text
x = 6 = 110      y = 6    y = 3    y = 1    y = 3    y = 4
y                 110      011      001      011      100
x | y             110      111      111      111      110
x & y             110      010      000      010      100

x | y = x         yes      no       no       no       yes     2
x & y = x         yes      no       no       no       no      1
x & y not 0       yes      yes      no       yes      yes     4
```

Notice y = 3: it shares position 1 with 6, but it is neither a subset nor a superset. So the third answer is not the sum of the first two.

#### Algorithm

1. Read the list.
2. For each v in the list, go through all y and count the three conditions.
3. Print the counts.

#### Why it is correct

It tests the definition for each pair, including the pair of an element with itself. Nothing is left out, and nothing is tested twice.

#### Dry run

Example 2, `6 3 1 3 4`. Each row is one call of `compareWithAll`.

| v | y with `(v \| y) == v` | y with `(v & y) == v` | y with `(v & y) != 0` | Line |
|---|---|---|---|---|
| 6 | 6, 4 | 6 | 6, 3, 3, 4 | `2 1 4` |
| 3 | 3, 1, 3 | 3, 3 | 6, 3, 1, 3 | `3 2 4` |
| 1 | 1 | 3, 1, 3 | 3, 1, 3 | `1 3 3` |
| 3 | 3, 1, 3 | 3, 3 | 6, 3, 1, 3 | `3 2 4` |
| 4 | 4 | 6, 4 | 6, 4 | `1 2 2` |

There are 5 · 5 = 25 comparisons.

#### Java code

```java title="Approach 1: compare every pair (only for small n)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        in.nextToken();
        int n = (int) in.nval;
        int[] x = new int[n];
        for (int i = 0; i < n; i++) {
            in.nextToken();
            x[i] = (int) in.nval;
        }

        StringBuilder out = new StringBuilder();
        for (int v : x) out.append(compareWithAll(v, x)).append('\n');
        System.out.print(out);
    }

    static String compareWithAll(int v, int[] x) {
        int inside = 0, around = 0, shared = 0;
        for (int y : x) {                                   // y is also v itself once
            if ((v | y) == v) inside++;                     // y adds no new 1-bit
            if ((v & y) == v) around++;                     // y has all 1-bits of v
            if ((v & y) != 0) shared++;                     // at least one common 1-bit
        }
        return inside + " " + around + " " + shared;
    }
}
```

#### Time complexity

**O(n²).** The inner loop runs n times for each of the n elements. For n = 200,000 that is 4 · 10^10 pairs with three tests each. At a rough 10^8 simple steps per second, the pairs alone take about 400 seconds.

#### Space complexity

**O(n)** for the list and the output text. Beyond the input there are only three counters.

#### The bridge to the next approach

> "For each x I look at all 200,000 elements, although most of them don't fit. And if a value occurs a thousand times, I compare with it a thousand times. The values are below 2^20, so I can store how often each value occurs. Then I turn the question round. I don't ask 'which elements are subsets of x?', but 'which subsets does x have?', and look up how often each one occurs."

### Approach 2: Walk through all subsets of each value (too slow)

#### What I say out loud

> "`count[v]` is how often v is in the list. For x = 6 = 110, the subsets are 110, 100, 010 and 000. I add up their counts. For the supersets, I keep all ones of x and go through the subsets of its zero positions. For the third answer, I use the subsets of the zero positions alone. Equal elements have equal answers, so I work out each value once."

#### Intuition

A subset of a mask in this sense is called a **submask**. A mask with p ones has 2^p submasks, since each 1 can stay or become 0. There is a short way to list them all: subtract 1, then cut away everything outside the mask with `&`.

```text
mask = 110
sub  = 110
       110 - 1 = 101,  & 110  ->  100
       100 - 1 = 011,  & 110  ->  010
       010 - 1 = 001,  & 110  ->  000    the last one
```

Notice that the submasks come in falling order, and no value outside the mask appears. Subtracting 1 turns the lowest 1 into 0 and all zeros below it into ones, and `& mask` keeps only those ones that are allowed. So we land on the next smaller submask.

For the supersets of x, the ones of x are fixed, and the zero positions are free:

```text
x = 001,  zero positions 110

submask of 110      110    100    010    000
x | submask         111    101    011    001      all supersets of 001
```

#### Algorithm

1. Read the list and find its largest value. Let `bits` be the number of binary digits of it, and `full` the number with `bits` ones.
2. Fill `count`.
3. For each different value v, walk three times:
   - submasks of v: the first answer;
   - v combined with the submasks of `full ^ v`: the second answer;
   - submasks of `full ^ v`: the elements that share nothing with v. The third answer is n minus this.
4. Store the line of v, and print the stored lines in the order of the list.

`full ^ v` flips all positions of v up to the width `bits`. This number is called the **complement** of v.

#### Why it is correct

The walk visits every submask of the given mask exactly once. An element y fits the first question exactly if y is a submask of v, and all elements with this value are in `count[y]`. For the second question, a superset of v is v plus some of the zero positions, and different choices give different supersets.

For the third question: `v & y = 0` holds exactly if each 1 of y is at a zero position of v. These are the submasks of the complement. Every element shares something with v or shares nothing with v, so the two counts add up to n.

Positions from `bits` on are 0 in every element. So it is enough to look at `bits` positions.

#### Dry run

Example 2, `bits` = 3. The counts are `count[1] = 1`, `count[3] = 2`, `count[4] = 1`, `count[6] = 1`. Zeros are left out in the sums.

| v | Submasks of v | Supersets of v | Submasks of the complement | Line |
|---|---|---|---|---|
| 6 = 110 | 6, 4, 2, 0: 1 + 1 = 2 | 7, 6: 1 | 1, 0: 1, so 5 − 1 = 4 | `2 1 4` |
| 3 = 011 | 3, 2, 1, 0: 2 + 1 = 3 | 7, 3: 2 | 4, 0: 1, so 5 − 1 = 4 | `3 2 4` |
| 1 = 001 | 1, 0: 1 | 7, 5, 3, 1: 2 + 1 = 3 | 6, 4, 2, 0: 1 + 1 = 2, so 3 | `1 3 3` |
| 3 | | | stored already | `3 2 4` |
| 4 = 100 | 4, 0: 1 | 7, 6, 5, 4: 1 + 1 = 2 | 3, 2, 1, 0: 2 + 1 = 3, so 2 | `1 2 2` |

The walks have 36 steps together.

#### Java code

```java title="Approach 2: walk through all subsets of each value (only for small values)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        in.nextToken();
        int n = (int) in.nval;
        int[] x = new int[n];
        int max = 0;
        for (int i = 0; i < n; i++) {
            in.nextToken();
            x[i] = (int) in.nval;
            max = Math.max(max, x[i]);
        }
        int bits = 1;
        while ((1 << bits) <= max) bits++;                  // all values are below 2^bits
        int full = (1 << bits) - 1;                         // "bits" ones
        int[] count = new int[full + 1];                    // count[v] = how often v is in the list
        for (int v : x) count[v]++;

        String[] line = new String[full + 1];               // the finished line of each value
        StringBuilder out = new StringBuilder();
        for (int v : x) {
            if (line[v] == null) {
                int inside = overSubmasks(0, v, count);
                int around = overSubmasks(v, full ^ v, count);
                int apart = overSubmasks(0, full ^ v, count);
                line[v] = inside + " " + around + " " + (n - apart);
            }
            out.append(line[v]).append('\n');
        }
        System.out.print(out);
    }

    /** Adds up count[base | sub] for every sub that uses only 1-bits of mask. */
    static int overSubmasks(int base, int mask, int[] count) {
        int sum = 0;
        int sub = mask;
        while (true) {
            sum += count[base | sub];
            if (sub == 0) return sum;                       // 0 was the last one
            sub = (sub - 1) & mask;                         // the next smaller submask
        }
    }
}
```

#### Time complexity

**O(n + 3^B)** in the worst case, where B is the number of bits. Here B = 20.

Where does 3^B come from? Count all pairs (mask, submask). For each position there are three possibilities: 0 in both, 1 only in the mask, or 1 in both. That gives 3 · 3 · … · 3 = 3^B pairs. For B = 20 this is 3,486,784,401. Each of the three walks, taken over all values, has at most this many steps.

The list has at most 200,000 different values, so not all masks appear. I let a program choose the 200,000 values up to 10^6 that are worst for this approach. They need 5,953,296,408 steps, which is about a minute at a rough 10^8 steps per second.

Storing the finished lines is important too. Think of one element 1,000,000 and 199,999 times the value 1. Without the stored line, each 1 would start walks with 1,048,578 steps, more than 2 · 10^11 in total.

#### Space complexity

**O(2^B)** for `count`, `line` and the stored texts. `count` alone is about 4 MB.

#### The bridge to the next approach

> "Look at 7 = 111 and 6 = 110. The submasks of 7 are the submasks of 6, and the same ones again with a 1 at position 0. So when I work out 7, I repeat the complete walk of 6. I'd like to write inside(7) = inside(6) + something. That something is 'the submasks of 7 that keep position 0'. It isn't the answer for any value. It's a new kind of question: some positions may change, and others are fixed. So let me make 'which positions may change' a part of the question."

### Approach 3: Free one bit at a time, with one layer per bit

#### What I say out loud

> "inside[i][m] is the number of elements that look like m, except that in the lowest i positions, ones of m may be missing. For i = 0 nothing may change, so it's how often m occurs. For i = bits everything is free, and that's the first answer. To go from i to i + 1, I only decide about position i."

#### Intuition

This is **dynamic programming**: solve small questions, store them, and build larger ones from them. If this is new to you, begin with [[cses-dice-combinations|Dice Combinations]]. A question here has two parts: the number i of free positions, and the mask m.

What happens when position i becomes free?

- If m has a 0 there, a submask must have a 0 there too. Nothing changes.
- If m has a 1 there, the element has either a 1 or a 0 there. With a 1, it's counted in the old entry of m. With a 0, it's counted in the old entry of m without this 1.

Here is how the first answer for 6 = 110 is put together in Example 2.

```mermaid title="How inside[3][110] is built"
flowchart TD
    A["inside[3][110] = 2"] -->|"position 2 is 1"| B["inside[2][110] = 2"]
    A -->|"position 2 is 0"| C["inside[2][010] = 0"]
    B -->|"position 1 is 1"| D["inside[1][110] = 1"]
    B -->|"position 1 is 0"| E["inside[1][100] = 1"]
    C -->|"position 1 is 1"| F["inside[1][010] = 0"]
    C -->|"position 1 is 0"| G["inside[1][000] = 0"]
```

Notice the four boxes at the bottom: 110, 100, 010, 000. These are all submasks of 110, and each of them appears once. Position 0 of 110 is a 0, so it needs no decision, and there `inside[1][...]` is equal to the count.

The gain is in the sharing. The box `inside[2][010]` is also used for the mask 010 itself. It is worked out once.

This technique is called **sum over subsets**, or SOS for short. That is where the problem has its name from.

#### Algorithm

1. `inside[0][m]` and `around[0][m]` are the number of elements with the value m.
2. For i from 0 to bits − 1, and for each m:
   - `inside[i + 1][m] = inside[i][m]`, and if m has a 1 at position i, add `inside[i][m without it]`;
   - `around[i + 1][m] = around[i][m]`, and if m has a 0 at position i, add `around[i][m with a 1 there]`.
3. For each element v, print `inside[bits][v]`, `around[bits][v]`, and n − `inside[bits][complement of v]`.

#### Why it is correct

**What an entry means:** `inside[i][m]` counts the elements that agree with m at the positions i and above, and that are a submask of m in the positions below i.

- **i = 0:** all positions must agree, so this is the count of m.
- **From i to i + 1:** take an element that should be counted in `inside[i + 1][m]`. If m has a 0 at position i, the element has a 0 there too, so it agrees with m, and it is counted in `inside[i][m]`. If m has a 1, the element has either 1 or 0 there. It is counted in exactly one of the two old entries, never in both.
- **i = bits:** every position may lose its 1. These are all submasks of m.

For `around`, exchange the roles: ones may be added where m has a 0.

#### Dry run

Example 2. Each row is one layer of `inside`. In the bold entries, a second number was added (sometimes 0).

| i | 000 | 001 | 010 | 011 | 100 | 101 | 110 | 111 |
|---|---|---|---|---|---|---|---|---|
| 0 | 0 | 1 | 0 | 2 | 1 | 0 | 1 | 0 |
| 1, position 0 is free | 0 | **1** | 0 | **2** | 1 | **1** | 1 | **1** |
| 2, position 1 too | 0 | 1 | **0** | **3** | 1 | 1 | **2** | **2** |
| 3, position 2 too | 0 | 1 | 0 | 3 | **1** | **2** | **2** | **5** |

For example, row 2, mask 110: 1 from itself and 1 from 100 give 2. In row 3, mask 111: 2 from itself and 3 from 011 give 5, which are all elements.

The same for `around`:

| i | 000 | 001 | 010 | 011 | 100 | 101 | 110 | 111 |
|---|---|---|---|---|---|---|---|---|
| 0 | 0 | 1 | 0 | 2 | 1 | 0 | 1 | 0 |
| 1 | **1** | 1 | **2** | 2 | **1** | 0 | **1** | 0 |
| 2 | **3** | **3** | 2 | 2 | **2** | **0** | 1 | 0 |
| 3 | **5** | **3** | **3** | **2** | 2 | 0 | 1 | 0 |

The line for v = 1: `inside[3][001]` = 1, `around[3][001]` = 3, and 5 − `inside[3][110]` = 5 − 2 = 3. It prints `1 3 3`.

#### Java code

```java title="Approach 3: free one bit at a time, with one layer per bit (only for small values in the browser)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        in.nextToken();
        int n = (int) in.nval;
        int[] x = new int[n];
        int max = 0;
        for (int i = 0; i < n; i++) {
            in.nextToken();
            x[i] = (int) in.nval;
            max = Math.max(max, x[i]);
        }
        int bits = 1;
        while ((1 << bits) <= max) bits++;
        int size = 1 << bits;
        int[][] inside = new int[bits + 1][size];           // inside[i][m]: the lowest i bits may lose ones
        int[][] around = new int[bits + 1][size];           // around[i][m]: the lowest i bits may gain ones
        for (int v : x) {
            inside[0][v]++;                                 // no free bit: only the value itself
            around[0][v]++;
        }
        fillLayers(inside, around, bits, size);

        StringBuilder out = new StringBuilder();
        for (int v : x) {
            int apart = inside[bits][(size - 1) ^ v];       // no common 1-bit with v
            out.append(inside[bits][v]).append(' ').append(around[bits][v]).append(' ')
               .append(n - apart).append('\n');
        }
        System.out.print(out);
    }

    static void fillLayers(int[][] inside, int[][] around, int bits, int size) {
        for (int i = 0; i < bits; i++) {
            int bit = 1 << i;
            for (int m = 0; m < size; m++) {
                inside[i + 1][m] = inside[i][m];            // bit i as in m
                around[i + 1][m] = around[i][m];
                if ((m & bit) != 0) inside[i + 1][m] += inside[i][m ^ bit];    // bit i taken away
                else around[i + 1][m] += around[i][m | bit];                   // bit i added
            }
        }
    }
}
```

#### Time complexity

**O(n + B · 2^B).** There are B layers with 2^B masks each, and one mask costs a fixed number of steps. For B = 20 that is 20 · 1,048,576 = 20,971,520 rounds of the inner loop. Compare this with almost 6 billion steps before.

#### Space complexity

**O(B · 2^B).** One table has 21 layers with 1,048,576 `int` values, which is 88,080,384 bytes, or about 88 MB. The two tables need about 176 MB. The limit of 512 MB allows this, but it is a lot for so little information.

#### The bridge to the next approach

> "To fill layer i + 1, I read only layer i. So two layers would be enough. Can I even work in one array? The danger is that I overwrite a value that I still need. In the round for position i, only masks with a 1 at position i are changed. And what do they read? Masks with a 0 at position i, and those don't change in this round. So nothing that's read has been overwritten."

### Approach 4: Free one bit at a time in one array (recommended)

#### What I say out loud

> "I start with the counts. For each position i, every mask with a 1 at position i adds the entry of the same mask with a 0 there. After all rounds, inside[m] is the number of elements that are submasks of m. For around, I go in the other direction: masks with a 0 add the entry with a 1."

#### Intuition

In one round, the masks form pairs that differ only at position i. In each pair, one number is added to the other. Here are the three rounds for `inside` in Example 2.

```text
mask          000  001  010  011  100  101  110  111
count          0    1    0    2    1    0    1    0

position 0    000 -> 001   010 -> 011   100 -> 101   110 -> 111
gives          0    1    0    2    1    1    1    1      distance 1

position 1    000 -> 010   001 -> 011   100 -> 110   101 -> 111
gives          0    1    0    3    1    1    2    2      distance 2

position 2    000 -> 100   001 -> 101   010 -> 110   011 -> 111
gives          0    1    0    3    1    2    2    5      distance 4
```

The arrows point from the entry that is read to the entry that grows. Notice that in each round a mask is either a giver or a receiver, never both. That is why one array is enough, and also why the order of the masks inside a round does not matter.

There is a nice way to think about it. You may know prefix sums from [[a2-prefix-suffix|Prefix and Suffix Sums]], and that a two-dimensional prefix sum can be made in two passes: first along the rows, then along the columns. Here each bit position is one dimension, with only the coordinates 0 and 1. So this is a prefix sum in 20 dimensions, made in 20 passes.

#### Algorithm

1. Read the list and find the largest value. `bits` is the number of its binary digits, `size` = 2^`bits`.
2. Fill `inside` with the counts, and make `around` a copy of it.
3. For each position i from 0 to `bits` − 1, and for each mask m:
   - if m has a 1 at position i: `inside[m] += inside[m without it]`;
   - otherwise: `around[m] += around[m with a 1 there]`.
4. For each element v, print `inside[v]`, `around[v]`, and n − `inside[(size - 1) ^ v]`.

#### Why it is correct

**Invariant:** after the rounds for the positions 0 to i, `inside[m]` counts the elements that are equal to m at all higher positions, and are a submask of m in the positions 0 to i.

- Before the first round, everything must be equal: this is the count.
- In the round for position i, a mask with a 1 there gets the elements that have a 0 there and otherwise fit. They were not counted in `inside[m]` before, because until now, position i had to be equal. So each element is added once.
- The entry that is read has a 0 at position i. It doesn't change in this round, so it still has the value from before the round.
- After the last round, no position has to be equal any more. `inside[m]` counts all submasks.

For `around` the same holds with ones and zeros exchanged: masks with a 0 at position i change, and they read masks with a 1.

**The third answer:** the elements that share no position with v are the submasks of its complement. All others share at least one.

**The 30-second version to say to the interviewer:**

> "I see each number as a set of bit positions. The first question asks for subsets of x, the second for supersets, and the third is n minus the subsets of the complement. All values are below 2^20, so I work out the answer for every mask. I start with the counts and allow one position after the other to differ. In the round for position i, a mask with a 1 there adds the entry of the mask with a 0 there. An element is added in exactly one way, since its differences to m are handled one by one, in a fixed order. That's 20 rounds over a million masks."

#### Dry run

Example 2. This is the state of both arrays after each round.

| After | `inside[0..7]` | `around[0..7]` | What happened |
|---|---|---|---|
| start | 0 1 0 2 1 0 1 0 | 0 1 0 2 1 0 1 0 | the counts |
| position 0 | 0 1 0 2 1 1 1 1 | 1 1 2 2 1 0 1 0 | 101 gets 1 from 100, 111 gets 1 from 110; `around`: 000 gets 1 from 001, 010 gets 2 from 011 |
| position 1 | 0 1 0 3 1 1 2 2 | 3 3 2 2 2 0 1 0 | 011 gets 1 from 001, 110 gets 1 from 100, 111 gets 1 from 101; `around`: 000 and 001 get 2, 100 gets 1 |
| position 2 | 0 1 0 3 1 2 2 5 | 5 3 3 2 2 0 1 0 | 101 gets 1 from 001, 111 gets 3 from 011; `around`: 000 gets 2 from 100, 010 gets 1 from 110 |

Then the lines are read.

| v | `inside[v]` | `around[v]` | Complement | `inside` there | Line |
|---|---|---|---|---|---|
| 6 | 2 | 1 | 1 | 1 | `2 1 4` |
| 3 | 3 | 2 | 4 | 1 | `3 2 4` |
| 1 | 1 | 3 | 6 | 2 | `1 3 3` |
| 3 | 3 | 2 | 4 | 1 | `3 2 4` |
| 4 | 1 | 2 | 3 | 3 | `1 2 2` |

#### Java code

```java title="Approach 4: free one bit at a time in one array (recommended)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        in.nextToken();
        int n = (int) in.nval;
        int[] x = new int[n];
        int max = 0;
        for (int i = 0; i < n; i++) {
            in.nextToken();
            x[i] = (int) in.nval;
            max = Math.max(max, x[i]);
        }
        int bits = 1;
        while ((1 << bits) <= max) bits++;                  // all values are below 2^bits
        int size = 1 << bits;

        int[] inside = new int[size];                       // at the end: values whose 1-bits are all in m
        for (int v : x) inside[v]++;
        int[] around = inside.clone();                      // at the end: values that have all 1-bits of m

        for (int i = 0; i < bits; i++) {                    // one bit after another
            int bit = 1 << i;
            for (int m = 0; m < size; m++) {
                if ((m & bit) != 0) inside[m] += inside[m ^ bit];   // m has bit i: also allow it to be 0
                else around[m] += around[m | bit];                  // m lacks bit i: also allow it to be 1
            }
        }

        StringBuilder out = new StringBuilder();
        for (int v : x) {
            int apart = inside[(size - 1) ^ v];             // values that avoid every 1-bit of v
            out.append(inside[v]).append(' ').append(around[v]).append(' ').append(n - apart).append('\n');
        }
        System.out.print(out);
    }
}
```

About the input: `StreamTokenizer` reads the numbers without making a `String` for each one. It stores them as `double`, which is exact for values this small. A `Scanner` and printing line by line would be much slower for 200,000 elements.

#### Time complexity

**O(n + B · 2^B)**, with B = 20 for the largest values. The double loop has 20 · 1,048,576 = 20,971,520 rounds, and each does exactly one addition, either in `inside` or in `around`. Reading and printing cost O(n). At a rough 10^8 simple steps per second this is well below the limit of one second.

Note that the time depends on the size of the values more than on n. For a single element 1,000,000 the loop does the same 21 million rounds.

#### Space complexity

**O(2^B)** for the two arrays: about 8 MB for B = 20. The list and the output text are O(n).

## 5. Comparison table

n = number of elements, B = number of binary digits of the largest value, at most 20. No approach depends on chance. The columns differ for Approach 2, where the number of steps depends on the values.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Compare every pair | O(n²) | O(n²) | O(1) besides the output |
| 2. Walk through all subsets | O(n + the submasks of the values that occur) | O(n + 3^B) | O(2^B) |
| 3. One layer per bit | O(n + B · 2^B) | O(n + B · 2^B) | O(B · 2^B), about 176 MB |
| 4. One array | O(n + B · 2^B) | O(n + B · 2^B) | O(2^B), about 8 MB |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Compare every pair | Right by definition; the size of the values plays no role | 4 · 10^10 pairs | For a few thousand elements, or as a reference in tests |
| 2. Walk through all subsets | Little to explain; works out only what is asked | Billions of steps for many different values | For up to about 15 bits, or for a few questions only |
| 3. One layer per bit | The meaning of each entry is written in its indices | 21 times the memory | To find and explain the idea |
| 4. One array | Short, fast, small | It needs the argument why overwriting is safe | The answer in an interview |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 4. Say the meaning of the layers from Approach 3 in one sentence first, because the invariant comes from there. Then write the version with one array.

**Is it optimal?** For these limits it is as good as needed. If answers for all 2^B masks are wanted, any program must write 2^B numbers, so only the factor B = 20 is above that. I don't know a method that is faster in practice for these sizes, and I would not claim more than that.

**When another one is better in practice:** Approach 1 if there are few elements with very large values, such as 1,000 numbers with 60 bits. An array over all masks is impossible there. Approach 2 if only a few masks are asked for.

**Where to stop:** after Approach 4. It is possible to write the loops in blocks, so that the `if` disappears. That changes nothing in the number of additions, and it makes the code harder to read.

## 7. Interview script: code it and test it

### What I say while coding

> "First the number of bits. I count up while 2^bits is not larger than the maximum. With `<=`, a maximum of 4 gives 3 bits, which is right, since 4 is 100."

> "The array has 2^bits places, not max + 1. The masks in between and above are needed as well."

> "`clone` makes a real copy. With `around = inside`, both names would mean the same array."

> "The loop over the positions is outside, the loop over the masks is inside. A position must be finished for all masks before the next one starts."

> "A mask has either a 1 or a 0 at position i. With a 1, it's a receiver in `inside`. With a 0, it's a receiver in `around`. So one `if` with an `else` handles both."

> "For the complement I use `(size - 1) ^ v`. The operator `~` would flip all 32 bits of the `int` and give a negative number."

> "No count is larger than n, so `int` is enough."

### Testing out loud

**A normal case, `6 3 1 3 4`:** this is the dry run above. For 6 I get `2 1 4`: subsets 6 and 4, superset 6, and only the 1 shares nothing. Correct.

**The CSES example, `3 7 2 9 2`:** the maximum is 9, so 4 bits. `inside[3]` = 3, `around[3]` = 2, the complement of 3 is 12, and `inside[12]` = 0. The line is `3 2 5`. For 9, `inside[9]` = 1, `around[9]` = 1, and `inside[6]` = 2 because of the two 2s. The line is `1 1 3`. Correct.

**One element, `1`:** 1 bit, two masks. `inside` stays 0, 1. `around` becomes 1, 1. The complement of 1 is 0, and `inside[0]` = 0. It prints `1 1 1`. Correct.

**Equal elements, `5 5 5`:** `inside[5]` = 3 and `around[5]` = 3. The complement is 2, with `inside[2]` = 0. All three lines are `3 3 3`. Correct.

**No common bit, `1 2 4`:** each element contains only itself. For 1, the complement is 6, and `inside[6]` = 2 (the 2 and the 4). 3 − 2 = 1. All lines are `1 1 1`. Correct.

**One contains the other, `7 1`:** for 7: `inside[7]` = 2, `around[7]` = 1, complement 0 with 0 elements, so `2 1 2`. For 1: `inside[1]` = 1, `around[1]` = 2, complement 6 with 0 elements, so `1 2 2`. Correct.

**Different lengths, `8 7`:** the maximum 8 needs 4 bits. The complement of 7 = 0111 is 8 = 1000, and `inside[8]` = 1. So the third answer is 2 − 1 = 1. Both lines are `1 1 1`. Correct.

**The largest value, `1000000`:** 20 bits, since 2^19 = 524,288 is not enough. The complement is 1,048,575 − 1,000,000 = 48,575, inside the array. It prints `1 1 1`. Correct.

**The largest list:** 200,000 random values and 200,000 different values pass. My tests compare 200 random lines of each with a direct count.

**Official test:** the one CSES test stored with this site has n = 100 and values up to 100. All four approaches pass it. Because it is so small, I rely on my own tests for the large sizes.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 5 min | Conditions as subset, superset, complement |
| Pairs | 2 min | 4 · 10^10 comparisons |
| Subsets of each value | 6 min | Submask walk, why 3^20 is too much |
| One bit at a time | 10 min | Meaning of the entries, two cases for position i |
| One array | 3 min | Who reads, who is changed |
| Code | 7 min | Bits, two arrays, output |
| Test | 5 min | A list with 3 bits, `8 7` |
| Challenges and follow-ups | 5 min | Loop order, updates |
| Reserve | 2 min | |

**Where the time should go:** into the sentence that says what an entry means after the round for position i. With it, the code is short and the loop order is clear.

**If you get stuck:**

1. If you can't find the shared work, take 111 and 110, write down their submasks, and look for the common part.
2. If the new kind of question is hard to see, do it with 2 bits. Fix the left bit, free the right one. Then free the left one.
3. If time gets short, write Approach 2, say how many steps it has, and explain which sums it repeats.

## 9. Interviewer challenges

### About the main loop

#### What happens if you swap the two loops?

**What they are testing:** whether you know what the invariant depends on.

**How to reason:** with the masks outside, all positions of one mask are handled at once. What is in the entries that it reads at this moment?

**What I say:** "Then a mask reads entries that are already completely finished. For 7 = 111, I'd add the finished sums of 110, 101 and 011. But 1 = 001 is a submask of both 101 and 011, so it's counted twice. I tried it with the CSES example: the element 7 gets `6 1 5` instead of `4 1 5`. With the position outside, 111 reads three entries that don't overlap."

**Nuance:** in Example 2 all lines are right even with swapped loops. The wrong entries there are 111 in `inside` and 000 in `around`, and no line reads them. A good test contains a value with at least three ones and several elements inside it.

#### You overwrite the array while you read it. Why is that safe?

**What they are testing:** whether the step from the layers to one array has a reason.

**How to reason:** list which entries change in the round for position i, and which ones are read.

**What I say:** "In `inside`, only masks with a 1 at position i change. They read masks with a 0 at position i. These two groups have nothing in common. So each value that I read is the value from before the round. For `around` it's the other way round, with the same argument."

**Nuance:** that is different from the single row of a knapsack table, where the direction of the loop is important. Here the masks of one round could be handled in any order, or even in parallel.

#### How can you be sure that no element is counted twice?

**What they are testing:** the core of the proof.

**How to reason:** follow one element y on its way to a mask m. How many ways are there?

**What I say:** "The element starts at its own place y. To get to m, it needs the ones that m has and y doesn't have. In each round it can get only the one at the current position. The rounds have a fixed order, so there's exactly one way from y to m. For example from 001 to 111: first position 1, then position 2. The other order isn't possible."

**Nuance:** the order of the positions can be any order, as long as each position has exactly one round.

### About the three answers

#### Why do you count the opposite for the third question?

**What they are testing:** whether you see which conditions can be joined.

**How to reason:** "at least one" is a long list of cases. What about "none"?

**What I say:** "Elements that share something with x can share position 1, or position 2, or both. If I add these cases up, I count some elements several times. 'None' is one single condition: all ones of y are at zero positions of x. That's a subset question for the complement, and I already have that array."

**Nuance:** the answer is not the first answer plus the second one. For x = 6 in Example 2, the element 3 shares a bit but is in neither of them.

#### Do you need the second array? Could you get the supersets from `inside`?

**What they are testing:** whether you see the symmetry between the two directions.

**How to reason:** y is a superset of x exactly if the complement of y is a subset of the complement of x.

**What I say:** "Not from the same array. But the code could be the same: I could store the elements with all bits flipped, run the subset sums on them, and read at the complement of x. That's still a second array and a second pass. So I save nothing but the `else`, and I keep the direct version."

**Nuance:** this symmetry is useful if you have only one tested method for subset sums. It is the same trick as for the third question.

## 10. Follow-up questions the interviewer might ask

**"What if elements are added while questions are asked?"**
Rebuilding the sums after each change costs 20 million steps. Split the 20 bits into an upper and a lower half of 10 bits. Keep a table `t[high][low]`: the number of elements whose upper half is exactly `high` and whose lower half is a submask of `low`. Adding an element changes at most 2^10 entries. A question for the submasks of x adds up at most 2^10 entries. So both cost O(2^(B/2)), with O(2^B) space.

**"Give the largest element that is a submask of x, not the count."**
Store the value v itself at place v, and a sign for "nothing" elsewhere. Replace each addition by a maximum. The rounds stay the same: O(n + B · 2^B) time and O(2^B) space. With a maximum, counting something twice would do no harm, so here even the swapped loops give the right result.

**"How many pairs of positions i < j have x_i & x_j = 0?"**
For each element, `inside` at its complement is the number of partners. An element is never its own partner, because no value is 0. Add up these numbers and divide by 2, in a `long`: up to about 2 · 10^10 pairs are possible. O(n + B · 2^B) time, O(2^B) space.

**"What if the values have 60 bits?"**
Then an array over all masks is impossible. In general I'd fall back to comparing pairs, O(n²) time and O(1) extra space, which works for some ten thousand elements. If only 20 of the 60 positions are ever used, I renumber these positions and use the solution from above.

**"Can you get the original counts back from `inside`?"**
Yes. Go through the positions again, and subtract where you added: `inside[m] -= inside[m ^ bit]` for masks with a 1 at this position. O(B · 2^B) time and no extra space. This way back is the main idea of [[cses-and-subset-count|And Subset Count]].

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Confusing the two directions.** `x | y = x` means that y is inside x, and `x & y = x` that y is around x. Check with one pair: 6 and 4 give `6 | 4 = 6`, so 4 is inside 6.
- **Computing the third answer as the sum of the first two.** An element can share a bit with x without being inside or around it. Also, x itself would be counted twice.
- **Subtracting the first two answers from n.** That gives negative numbers: the third line of the CSES example would be `2 4 -1` instead of `2 4 4` (verified).
- **Adding finished sums of smaller masks.** The submasks of 110 and 101 overlap in 100 and 000. Only sums that differ at one fixed position can be added without overlap.
- **Thinking of 2^20 as "too large".** It's about a million. For a limit of 10^6 on the values, always ask whether an array over all values helps.

### Implementation mistakes

> [!MISTAKE] The mask loop outside, the bit loop inside
> The program compiles and is right for many small inputs. For the CSES example it prints `6 1 5` for the element 7 instead of `4 1 5`, and `2 3 4` for the element 2 instead of `2 4 4` (verified). The loop over the bit positions must be the outer one.

- **Using `~v` for the complement.** For the CSES example the program stops with an `ArrayIndexOutOfBoundsException` for index −4 (verified).
- **An array with max + 1 places.** For the CSES example, index 10 is out of bounds for length 10 (verified). The size must be a power of two.
- **`(1 << bits) < max` when counting the bits.** For the list `4 4` this gives 2 bits, and the program stops at index 4 (verified).
- **Writing `around = inside` without `clone`.** Then both directions work on one array. The first line of the CSES example becomes `14 14 -2` (verified).
- **Leaving the submask walk before 0 is handled.** For the supersets, the submask 0 stands for x itself. The first line becomes `3 1 5` instead of `3 2 5` (verified). The first and the third answer stay right only because no element is 0.
- **Printing each line with `System.out.println`.** That is 200,000 separate writes. Collect the output first.

## 12. Pattern recognition

**The pattern:** sum over subsets. For every mask, combine the values of all its submasks (or supersets), one bit position after the other, in B · 2^B steps instead of 3^B.

**Signals in the problem statement:**

- Conditions such as `x | y = x`, `x & y = x` or `x & y = 0` between many pairs.
- Values up to about 10^6, or at most about 20 different features per element.
- The question is asked for every element, or for every mask.
- You catch yourself walking through all submasks of all masks.

**Related problems in this list:**

- [[cses-and-subset-count|And Subset Count]]: superset counts, a calculation in the middle, and then the way back.
- [[cses-elevator-rides|Elevator Rides]]: also an array over all masks, but there each mask is a set of people and looks at sets with one person less.
- [[cses-counting-coprime-pairs|Counting Coprime Pairs]]: also counts pairs that share nothing, with prime factors in place of bits.
- [[cses-hamming-distance|Hamming Distance]]: another question about all pairs of bit patterns, where comparing the pairs is fast enough.
- [[nc-counting-bits|Counting Bits]]: a first example of an entry that is built from the same number with one bit less.

**Takeaway:** if many overlapping sums are needed, don't free everything at once. Free one dimension at a time, and each element is counted once.

## 13. 60-second revision card

**Key insight:** numbers are sets of bit positions. The three answers are the subsets of x, the supersets of x, and n minus the subsets of the complement of x.

**Invariant:** after the round for position i, `inside[m]` counts the elements that equal m above position i and are submasks of m from position i down.

**Complexity:** O(n + B · 2^B) time and O(2^B) space, with B = 20: about 21 million steps and 8 MB.

**Code skeleton:**

```java title="SOS Bit Problem with subset and superset sums"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        in.nextToken();
        int[] x = new int[(int) in.nval];
        int max = 0;
        for (int i = 0; i < x.length; i++) {
            in.nextToken();
            x[i] = (int) in.nval;
            max = Math.max(max, x[i]);
        }
        int bits = 1;
        while ((1 << bits) <= max) bits++;
        int size = 1 << bits;
        int[] inside = new int[size];
        for (int v : x) inside[v]++;
        int[] around = inside.clone();
        for (int i = 0; i < bits; i++) {
            for (int m = 0; m < size; m++) {
                if ((m & (1 << i)) != 0) inside[m] += inside[m ^ (1 << i)];
                else around[m] += around[m | (1 << i)];
            }
        }
        StringBuilder out = new StringBuilder();
        for (int v : x) {
            out.append(inside[v]).append(' ').append(around[v]).append(' ')
               .append(x.length - inside[(size - 1) ^ v]).append('\n');
        }
        System.out.print(out);
    }
}
```

**Main traps:**

- Bit loop outside, mask loop inside.
- Array size 2^bits, not max + 1.
- Complement with `(size - 1) ^ v`, never `~v`.
- x counts itself, and equal elements count separately.

**What to say in one breath:** "Each number is a set of bits. I count how often each value occurs. Then, for each of the 20 positions, masks with a 1 add the entry with a 0 there, which gives the subset counts, and masks with a 0 add the entry with a 1, which gives the superset counts. The third answer is n minus the subset count of the flipped x. That's 21 million steps."
