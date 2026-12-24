---
problemId: cses-xor-pyramid-row
title: Xor Pyramid Row
source: cses
sourceUrl: https://cses.fi/problemset/task/3195
difficulty: hard
patterns: [bit-manipulation, binary-lifting, combinatorics, mathematics]
relatedLessons: [a13-powers-of-two, a13-xor-tricks, a13-and-or-xor, a14-deriving-optimization, a14-edge-cases]
companies: []
timeToSolve: 35
---

## 1. Problem restatement

You get n numbers, the bottom row of a pyramid. Each number above the bottom row is the XOR of the two numbers below it. So each row has one number less than the row below, and the top row has one number.

You also get k. Print all numbers of the k-th row, **counted from the top**. The top itself is row 1, so row k has exactly k numbers.

XOR compares two numbers bit by bit. The result has a 1 where the bits are different. For example, 5 XOR 8 is `0101` XOR `1000` = `1101`, which is 13.

**Example 1** (the CSES example)

- Input: `8 5`, then `2 10 5 12 9 5 1 5`
- Output: `1 10 5 1 8`

The statement shows a picture. This is my own drawing for the example, with the row numbers on the left:

```text
k = 1                               9
k = 2                            15    6
k = 3                          4   11   13
k = 4                       11   15    4    9
k = 5                     1   10    5    1    8        the asked row
k = 6                  7    6   12    9    8    0
k = 7               8   15    9    5   12    4    4
k = 8            2   10    5   12    9    5    1    5  the input
```

**Example 2** (an extra example)

- Input: `7 2`, then `5 8 2 7 1 6 3`
- Output: `10 15`
- Why: the rows above the input are `13 10 5 6 7 5`, `7 15 3 1 2`, `8 12 2 3`, `4 14 1`, `10 15` and one more number at the top. The second row from the top is `10 15`.

**What the problem statement guarantees**

- 1 ≤ k ≤ n ≤ 2 · 10^5.
- 1 ≤ a_i ≤ 10^9 for each number of the bottom row.
- Time limit: 1 second (memory limit 512 MB).

## 2. Practice first: try it before reading on

If you have not solved this yet, stop here and try. The slow solution goes up row by row. There can be 199,999 rows to go up, so the question is how to do that with fewer steps.

**How to practise**

1. Set a timer for 35 minutes and talk out loud.
2. Work out how many rows lie between the bottom and row k. Check it with Example 1.
3. Write the slow program, and count its steps for n = 200,000 and k = 1.
4. Use the letters a to f for a bottom row, and write down the next two rows. What do you notice in the second one?
5. Look for a way to go up many rows at once.

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> Look at three neighbours a, b, c. The row above has a XOR b and b XOR c. What is the number above these two? Which letter is missing, and why?

> [!HINT] Hint 2: the kind of tool you need
> Going up two rows is one simple step from the old row: place i is combined with place i + 2. Do that twice, and look at what cancels. You get steps over 1, 2, 4, 8, … rows. Every number is a sum of different powers of two.

> [!HINT] Hint 3: almost the whole plan
> You have to go up n − k rows. Write n − k in binary. For each 1-bit with the value p, replace the row by the one p rows higher: each place i becomes row[i] XOR row[i + p], and the row gets p numbers shorter. Work from left to right in one array. At the end, k numbers are left. Print them.

**Check yourself before revealing the walkthrough**

- [ ] Example 1 gives `1 10 5 1 8`, and Example 2 gives `10 15`
- [ ] k = n prints the input itself
- [ ] k = 1 prints one number
- [ ] The output has exactly k numbers
- [ ] n = 200,000 finishes within a second, for every k

## 3. Interview script: understand the problem (≈4 min)

**Me:** k is counted from the top, but I start at the bottom. Let me sort out the numbers first. The bottom row has n numbers, and each step up removes one. Row k from the top has k numbers. So I have to go up n − k steps.

**Interviewer:** Check it with the example.

**Me:** n = 8 and k = 5, so three steps up. The rows then have 7, 6 and 5 numbers. The third one is `1 10 5 1 8`. That's the expected output, and it has five numbers. Good.

**Interviewer:** What are the special cases of k?

**Me:** k = n means no step at all, I print the input. k = 1 is the top, with n − 1 steps. The output has k numbers, so it can also be long.

**Interviewer:** How much work is the direct way?

**Me:** For k = 1 I'd build the whole pyramid, about n²/2 = 2 · 10^10 XORs. That's too slow. For k near n it's quick. So the number of steps is the problem, not the length of the row. Let me write two steps with letters:

```text
two steps up            a^c     b^d     c^e
one step up          a^b    b^c    c^d    d^e
bottom              a     b     c     d     e
```

**Me:** In the second row, the middle letter is gone each time. a^b and b^c share the b, and b XOR b is 0. So two steps are again a step of the same kind, but with the distance 2.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| 1 ≤ k ≤ n ≤ 2 · 10^5 | Up to 199,999 rows to go up, and up to 200,000 numbers to print. One pass per row is too slow, but one pass per bit of a number is fine. |
| 1 ≤ a_i ≤ 10^9 | Below 2^30. XOR creates no higher bits, so `int` is enough. |
| Time limit 1 s | Fast reading, and one single print at the end. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| Row 1 is the top, row n is the input | The number of steps is n − k, not k and not k − 1. |
| The numbers are printed from left to right in one line | The order of the array is the order of the output. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| There is only one k per input | I may destroy the input while I work. |
| The output may contain 0 and numbers above 10^9 | The limit of 10^9 is given for the input only. |

### Edge cases I will keep in mind

- One number: `1 1`, then `7`.
- k = n: `4 4`, then `8 1 2 4`.
- One step: `4 3`, then `8 1 2 4`.
- The top, k = 1: `4 1`, then `8 1 2 4`.
- The number of steps is a power of two: `5 1`, then `8 1 2 4 3`.
- All numbers equal: `5 2`, then `9 9 9 9 9`.
- A result above 10^9: `2 1`, then `1000000000 1`.
- The largest n.

## 4. Think out loud: from first idea to best solution

> "I have to go up n − k rows. One by one is too slow. I could compute each number of the target row directly from the bottom, since I know which inputs are left. But neighbours in the target row need different inputs, and there may be very many of them. The better idea is to move the whole row, but with large steps. Two steps up are one step with the distance 2, and this doubles again and again."

In the whole page, m = n − k is the number of rows to go up, and places are counted from 0.

### Approach 1: Go up row by row (too slow)

#### What I say out loud

> "I replace the row by the one above it, until only k numbers are left."

#### Intuition

The row above needs only the current row. Place i becomes `row[i] ^ row[i + 1]`. From left to right, `row[i + 1]` is still the old value when I read it, so one array is enough.

#### Algorithm

1. Read n, k and the row.
2. For the sizes n, n − 1, …, k + 1: replace the row by the next one, which has one number less.
3. Print the first k numbers.

#### Why it is correct

Each round does what the statement says. The row of size k is the k-th row from the top, because the top has size 1 and each row below has one more.

#### Dry run

Example 2, `5 8 2 7 1 6 3`, k = 2. So m = 5.

| Numbers left | Row |
|---|---|
| 7 | 5 8 2 7 1 6 3 |
| 6 | 13 10 5 6 7 5 |
| 5 | 7 15 3 1 2 |
| 4 | 8 12 2 3 |
| 3 | 4 14 1 |
| 2 | 10 15 |

It prints `10 15`, after 6 + 5 + 4 + 3 + 2 = 20 XORs.

#### Java code

```java title="Approach 1: go up row by row (only for small n)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in), k = read(in);
        int[] row = new int[n];
        for (int i = 0; i < n; i++) row[i] = read(in);
        climb(row, k);

        StringBuilder out = new StringBuilder();
        for (int i = 0; i < k; i++) out.append(row[i]).append(' ');
        System.out.println(out);
    }

    /** Goes up row by row until k numbers are left. */
    static void climb(int[] row, int k) {
        for (int size = row.length; size > k; size--) {
            for (int i = 0; i + 1 < size; i++) row[i] ^= row[i + 1];
        }
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

`StreamTokenizer` reads the numbers fast, and the output goes into one `StringBuilder`.

#### Time complexity

**O(m · n)**, with m = n − k. The exact number of XORs is (n(n − 1) − k(k − 1)) / 2. For n = 200,000 and k = 1 that is 19,999,900,000. This simple loop runs very fast on my laptop, but it still took between 3.6 and 4.3 seconds (three runs, JDK 17).

#### Space complexity

**O(1)** besides the row. The text for the output needs O(k), here and in the other approaches.

#### The bridge to the next approach

> "All the rows in between are thrown away. So let me skip them. If I know which bottom numbers are left in one number of the target row, I can compute it directly."

### Approach 2: Compute each number from the bottom (too slow)

#### What I say out loud

> "The number m steps above place i is a XOR of bottom numbers a[i + d]. A distance d is used exactly if every 1-bit of d is also a 1-bit of m. I walk through these d for each of the k places."

#### Intuition

The rule comes from the top of the pyramid. The number at place i, m rows up, depends only on the places i to i + m. These places form a small pyramid of their own, and the number is its peak. [[cses-xor-pyramid-peak|Xor Pyramid Peak]] shows which of them don't cancel: the distances d that are **submasks** of m. That means d has a 1 only where m has a 1.

```text
m = 3 = 11      d = 0, 1, 2, 3        row 5 of Example 1:

place 0    a[0] ^ a[1] ^ a[2] ^ a[3]        =  2 ^ 10 ^ 5 ^ 12  =   1
place 1           a[1] ^ a[2] ^ a[3] ^ a[4] = 10 ^ 5 ^ 12 ^ 9   =  10


m = 5 = 101     d = 0, 1, 4, 5        row 2 of Example 2:

place 0    a[0] ^ a[1]  ^  a[4] ^ a[5]      =  5 ^ 8 ^ 1 ^ 6    =  10
place 1    a[1] ^ a[2]  ^  a[5] ^ a[6]      =  8 ^ 2 ^ 6 ^ 3    =  15
```

Notice that both places use the same pattern of distances. It is only moved by one.

To list the submasks, start with d = m and repeat `d = (d - 1) & m` until d is 0.

#### Algorithm

1. Read n, k and a. Let m = n − k.
2. For each place i from 0 to k − 1: walk through all submasks d of m, and combine a[i + d] with XOR.
3. Print the results.

#### Why it is correct

Row by row, the number at height m above place i is built only from a[i], …, a[i + m], with the same rule as a pyramid of m + 1 numbers. So it is the peak of that pyramid. By the rule for the peak, exactly the distances that are submasks of m are left. All places stay inside the array, since i + d ≤ (k − 1) + (n − k) = n − 1.

#### Dry run

Example 2, m = 5 = `101`.

| i | d | a[i + d] | `xor` step by step |
|---|---|---|---|
| 0 | 5, 4, 1, 0 | 6, 1, 8, 5 | 6, 7, 15, 10 |
| 1 | 5, 4, 1, 0 | 3, 6, 2, 8 | 3, 5, 7, 15 |

It prints `10 15`.

#### Java code

```java title="Approach 2: compute each number from the bottom (only for small inputs)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in), k = read(in);
        int[] a = new int[n];
        for (int i = 0; i < n; i++) a[i] = read(in);

        StringBuilder out = new StringBuilder();
        for (int i = 0; i < k; i++) out.append(above(a, i, n - k)).append(' ');
        System.out.println(out);
    }

    /** The number that lies "steps" rows above the bottom, at place i of its row. */
    static int above(int[] a, int i, int steps) {
        int xor = 0;
        for (int d = steps; ; d = (d - 1) & steps) {        // all distances d made of 1-bits of steps
            xor ^= a[i + d];
            if (d == 0) return xor;
        }
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

#### Time complexity

**O(k · 2^p)**, where p is the number of ones in the binary form of m = n − k.

This depends on m in a strange way. For k = 1 and n = 200,000, m has 11 ones, so there are only 2,048 steps in total. But for k = 68,929, m is 131,071, which has 17 ones. Then there are 68,929 · 131,072 = 9,034,661,888 steps. I checked all k with a program, and this is the worst one for n = 200,000. It took more than 8 seconds on my laptop.

#### Space complexity

**O(1)** besides the input and the output.

#### The bridge to the next approach

> "Neighbours in the row repeat each other's work. In the example with m = 5, the pair a[1] ^ a[2] is one unit, and a[5] ^ a[6] is another. These pairs are the numbers one row higher. So I could make that row first: one pass for the distance 1. In it, I need only the distance 4: a second pass. That's two passes, instead of a walk for each place."

### Approach 3: Jump over 1, 2, 4, 8, … rows (recommended)

#### What I say out loud

> "If I go up 2 rows, the middle number cancels, and place i becomes row[i] XOR row[i + 2]. Two of these jumps give distance 4, and so on. So a jump over p rows costs one pass, if p is a power of two. I write n − k in binary and make one jump for each 1-bit. That's at most 18 passes."

#### Intuition

**Doubling a jump.** Suppose that I can already jump over p rows, and that place i becomes x[i] ^ x[i + p]. What do two such jumps do?

```text
start               x[i]          x[i+p]          x[i+2p]
                        \        /      \        /
after p rows         x[i]^x[i+p]    x[i+p]^x[i+2p]
                                \  /
after 2p rows               x[i]^x[i+2p]
```

The number in the middle is in both parts, so it disappears. The jump over 2p rows has the same form, with the distance 2p. It begins with p = 1, the rule of the pyramid. So it works for 1, 2, 4, 8, ….

**Split the way.** Example 2 needs 5 = 1 + 4 steps, so two jumps:

```mermaid title="Example 2: 5 rows up are a jump over 1 row and a jump over 4 rows"
flowchart BT
    A["input, 7 numbers: 5 8 2 7 1 6 3"] -->|"1 row up: row[i] ^ row[i + 1]"| B["6 numbers: 13 10 5 6 7 5"]
    B -->|"4 rows up: row[i] ^ row[i + 4]"| C["2 numbers: 10 15"]
```

Look at the lengths: 7, then 6, then 2. A jump over p rows makes the row p numbers shorter. The three rows between `13 10 5 6 7 5` and `10 15` are never built.

This idea has a relative on trees. There you store the ancestor 1, 2, 4, 8, … steps above, and it is called binary lifting. See [[cses-company-queries-i|Company Queries I]]. Here nothing has to be stored, since there is only one distance to go.

#### Algorithm

1. Read n, k and the row. Let `steps` = n − k, and `size` = n.
2. For `jump` = 1, 2, 4, … while `jump` ≤ `steps`: if this bit is 0 in `steps`, skip it. Otherwise:
   - `size -= jump`;
   - for i from 0 to `size` − 1: `row[i] ^= row[i + jump]`.
3. Print the first k numbers.

#### Why it is correct

**One jump is right.** Claim: for p = 1, 2, 4, …, the number p rows above place i is x[i] ^ x[i + p]. For p = 1 this is the statement. If it's true for p, then two jumps give (x[i] ^ x[i + p]) ^ (x[i + p] ^ x[i + 2p]) = x[i] ^ x[i + 2p]. So it's true for 2p.

**Invariant:** after each jump, the first `size` places hold a complete row of the pyramid, and `size` is its length. A row that is p rows higher has p numbers less, so `size -= jump` is right. At the end, the jumps add up to n − k rows. So `size` is k, and this is the row with k numbers.

**One array is enough.** Place i reads place i + `jump`, which lies further to the right. Going from left to right, that place has not been changed yet. And i + `jump` is always inside the old row, because i is smaller than the new size.

**The order of the jumps doesn't matter.** Each jump goes up by its own number of rows, from whatever row I am in.

**The 30-second version to say to the interviewer:**

> "Row k from the top is n − k rows above the bottom. Going up two rows combines the places i and i + 2, because the middle one cancels. By doubling, a jump over 2^t rows combines i and i + 2^t. I write n − k as a sum of powers of two and make one pass over the array for each of them. Each pass makes the row shorter by the length of the jump. That's at most 18 passes, O(n log n) in total, in place."

#### Dry run

Example 2: n = 7, k = 2, `steps` = 5 = `101`.

| `jump` | Bit set in `steps`? | `size` | Row afterwards |
|---|---|---|---|
| start | | 7 | 5 8 2 7 1 6 3 |
| 1 | yes | 6 | 13 10 5 6 7 5 |
| 2 | no, skipped | 6 | unchanged |
| 4 | yes | 2 | 10 15 |

In the last jump: 13 ^ 7 = 10 and 10 ^ 5 = 15. It prints `10 15`, after 6 + 2 = 8 XORs instead of 20.

Example 1: `steps` = 3 = `11`.

| `jump` | Bit set in `steps`? | `size` | Row afterwards |
|---|---|---|---|
| start | | 8 | 2 10 5 12 9 5 1 5 |
| 1 | yes | 7 | 8 15 9 5 12 4 4 |
| 2 | yes | 5 | 1 10 5 1 8 |

Compare with the drawing in section 1: these are the rows k = 8, k = 7 and k = 5. The row k = 6 was skipped.

#### Java code

```java title="Approach 3: jump over 1, 2, 4, … rows (recommended)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in), k = read(in);
        int[] row = new int[n];
        for (int i = 0; i < n; i++) row[i] = read(in);
        int steps = n - k, size = n;
        for (int jump = 1; jump <= steps; jump *= 2) {
            if ((steps & jump) == 0) continue;
            size -= jump;                                   // so many numbers has the row after this jump
            for (int i = 0; i < size; i++) row[i] ^= row[i + jump];     // row[i + jump] is still the old one
        }

        StringBuilder out = new StringBuilder();
        for (int i = 0; i < k; i++) out.append(row[i]).append(' ');
        System.out.println(out);
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

#### Time complexity

**O(n log n).** There is one pass for each 1-bit of n − k, at most 17 for n ≤ 200,000, and a pass has fewer than n steps. I counted the XORs for all k with n = 200,000. The largest number is 3,137,875, for k = 68,929. The whole program took about 0.08 seconds on my laptop, with the start of the JVM.

#### Space complexity

**O(1)** besides the row and the text for the output.

## 5. Comparison table

n is the number of values, m = n − k the number of rows to go up, and p the number of ones in the binary form of m. No approach depends on chance.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Row by row | O(n + m · n) | O(n²) | O(1) |
| 2. Each number from the bottom | O(n + k · 2^p) | O(n²) | O(1) |
| 3. Jumps over 1, 2, 4, … rows | O(n + p · n) | O(n log n) | O(1) |

2^p is at most m + 1, so k · 2^p is never more than about n²/4. That is where the O(n²) of Approach 2 comes from. The row and the output text are not counted.

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Row by row | Shortest idea, hard to get wrong | 2 · 10^10 steps for k = 1 | If m is small, or as a test program |
| 2. Each number from the bottom | Reads only the inputs it needs | Very slow if m has many ones | If a single number of the row is asked |
| 3. Jumps | One short loop, fast for every k | You must see the cancelling | The answer in an interview |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 3. Start with "how many rows do I go up", because a mistake there ruins everything else. Then show the cancelling with three letters, and double.

**Is it optimal?** For k = 1 and n = 131,072 every input matters, so in the worst case all n numbers must be read. O(n) is a lower bound, and this solution has a factor of at most 17 above it. I don't claim that nothing faster exists. For this limit there is nothing left to gain.

**When another one is better in practice:** for a single number of the row, use the walk of Approach 2 or a small pyramid on the places i to i + m.

**Where to stop:** after Approach 3. You can skip Approach 2 in an interview, if you see the jumps at once.

## 7. Interview script: code it and test it

### What I say while coding

> "`steps` is n − k. I say it once more with the example: 8 − 5 = 3."

> "I reduce `size` before the loop. The new row has `jump` numbers less, and then `i + jump` never leaves the old row."

> "I go from left to right, because place i reads a place further to the right."

> "The loop condition is `jump <= steps`. For k = n, `steps` is 0, so there is no jump and the input is printed."

### Testing out loud

**A normal case, Example 2:** 5 steps are 1 + 4. The row goes from 7 to 6 to 2 numbers. It prints `10 15`. Correct.

**Example 1:** 3 steps are 1 + 2. The sizes are 8, 7, 5. It prints `1 10 5 1 8`. Correct.

**One number, `1 1` with `7`:** 0 steps. It prints `7`. Correct.

**k = n, `4 4` with `8 1 2 4`:** 0 steps again. It prints `8 1 2 4`. Correct.

**One step, `4 3` with `8 1 2 4`:** one jump over 1 row. It prints `9 3 6`. Correct.

**The top, `4 1` with `8 1 2 4`:** 3 steps are 1 + 2. The row becomes `9 3 6` and then `15`. It prints `15`. Correct.

**Steps are a power of two, `5 1` with `8 1 2 4 3`:** 4 steps are one jump over 4 rows: 8 ^ 3. It prints `11`. Correct.

**All equal, `5 2` with `9 9 9 9 9`:** after the first jump there are four zeros, after the second one two zeros. It prints `0 0`. Correct.

**A result above 10^9, `2 1` with `1000000000 1`:** it prints `1000000001`. Correct.

**The largest input:** for n = 200,000 I ran k = 1 and k = 68,929, the two extremes from above. All three programs printed the same numbers. Only the third one was fast for both.

**Official tests:** the site stores three CSES tests for this problem, with n = 8, 8 and 1000. All programs on this page pass them. I also compared them with a stored pyramid for every n up to 40 and every k.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 4 min | k from the top, n − k steps up, length k |
| Slow way | 3 min | Row by row, cost for k = 1 |
| Jumps | 9 min | Three letters, the middle cancels, doubling |
| Code | 6 min | One loop over the bits, one over the row |
| Test | 6 min | k = n, k = 1, 5 steps |
| Challenges and follow-ups | 14 min | Order of the loops, single numbers, sums |
| Reserve | 3 min | |

**Where the time should go:** into the step from "two rows" to "2^t rows". Write the proof with x[i], x[i + p], x[i + 2p] on the board.

**If you get stuck:**

1. Write two rows above a, b, c, d, e. The missing middle letters are the whole idea.
2. If you see distance 2 but not the general rule, ask what two jumps of distance 2 do.
3. If you can't find the jumps, solve the case k = 1 first. It asks for one number, and the pattern for small n is easier to see.

## 9. Interviewer challenges

### About the idea

#### Going up 3 rows: why not combine the places i and i + 3?

**What they are testing:** whether you know for which distances the short form is true.

**How to reason:** write out three rows for a, b, c, d.

**What I say:** "After two rows I have a ^ c and b ^ d. One more row gives a ^ b ^ c ^ d, so all four are there. The cancelling needs two equal jumps, one after the other. That gives only powers of two. So 3 rows are a jump over 1 and a jump over 2."

**Nuance:** in terms of Pascal's triangle, only the rows 1, 2, 4, 8, … have exactly two odd numbers, at their two ends.

#### Does it matter which jump comes first?

**What they are testing:** whether you know what stays true after each jump.

**How to reason:** after any jump, the array holds a real row of the pyramid.

**What I say:** "No, the result is the same. I could start with the largest jump. Then the row gets short early, and the passes after it are cheaper. With the smallest jump first, the first passes are long. Both are below 18 passes over the row."

**Nuance:** the largest jump first saves some work, but it needs the highest bit of `steps` first. For this limit it is not worth the extra line.

### About the code

#### Why don't the values that you overwrite cause a problem?

**What they are testing:** care with changes in place.

**How to reason:** compare the place that is read with the direction of the loop.

**What I say:** "Place i reads place i + jump. The loop runs to the right, so place i + jump gets its new value later, if it gets one at all. When I read it, it's still old. If I ran the loop from right to left, I would read new values. For Example 2 that prints `8 12` instead of `10 15`."

**Nuance:** in [[cses-xor-pyramid-diagonal|Xor Pyramid Diagonal]] the direction doesn't matter, because readers and writers are different places there.

#### How would you test a program like this without the official tests?

**What they are testing:** whether you can build your own safety net.

**How to reason:** there is a slow program that follows the statement word by word.

**What I say:** "I'd run the slow program and the fast one on random rows, for each n up to 40 and every k. The errors I expect are in the number of steps and in the length of the row, and both already show up for small n."

**Nuance:** a fixed test with n = 8 is not enough. For k = 1 and n = 8 all bits of `steps` are 1, so a program that forgets to skip a zero bit still passes.

## 10. Follow-up questions the interviewer might ask

**"I want only the top."**
Then even one pass is enough, with a bit test per place: O(n) time, O(1) space. See [[cses-xor-pyramid-peak|Xor Pyramid Peak]].

**"I want one single number: the i-th number of row k."**
It is the peak of the pyramid on the m + 1 places from i on. Walk through the submasks of m = n − k: 2^(number of ones in m) steps, or O(m) with a bit test per place. O(1) extra space.

**"There are q different values of k for the same bottom row."**
Each one costs O(n log n), and the output alone has k numbers per question. Keep a copy of the bottom row, which is O(n) space. If the k are sorted from large to small, continue from the row of the previous one, since its distance may have fewer ones.

**"The upper number is the sum of the two lower ones, modulo 10^9 + 7."**
Nothing cancels, so the jumps don't work. The number at place i is the sum of C(m, d) · a[i + d]. This is a convolution: O(n log n) time with FFT methods and O(n) space. See [[cses-signal-processing|Signal Processing]].

**"Can you go down again, from row k to the bottom?"**
Not from this row alone. A row of k numbers doesn't determine a row of k + 1 numbers. If you also know the first number of the lower row, you get the others one by one, since next = above XOR current. With the first number of every row, that is O(m · n) time and O(n) space.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Counting k from the bottom.** With `steps = k - 1`, Example 1 gives `11 15 4 9 9` instead of `1 10 5 1 8` (verified). The first four numbers are the row k = 4, and the last one is left over from an older row.
- **Using k as the number of steps.** `steps = k` gives `7 15` for Example 2 instead of `10 15` (verified).
- **Using the short form for every distance.** row[i] ^ row[i + 3] is not the row three steps higher.

### Implementation mistakes

> [!MISTAKE] Forgetting to skip the zero bits
> Without the line with `continue`, Example 2 gives `8 12` instead of `10 15` (verified): the program goes up 7 rows. Example 1 is still right, since 3 = `11` has no zero bit.

- **Making the row only one shorter.** With `size -= 1`, Example 2 stops with an `ArrayIndexOutOfBoundsException` (verified). Example 1 still prints the right answer, by luck.
- **Running the loop from right to left.** Example 1 gives `4 14 13 5 12` (verified).
- **Combining neighbours in every pass.** With `row[i + 1]` instead of `row[i + jump]`, Example 2 gives `7 15` (verified).
- **Printing the whole array.** Only the first k numbers belong to the row. The rest is old data.

## 12. Pattern recognition

**The pattern:** a step is repeated many times. If two equal steps make a larger step of the same form, split the number of steps into powers of two.

**Signals in the problem statement:**

- The same rule is applied m times, and m is large.
- Only the final state is asked.
- Applying the rule twice gives a rule of the same kind.
- The states in between are not needed.

**Related problems in this list:**

- [[cses-xor-pyramid-peak|Xor Pyramid Peak]]: the row with k = 1, solved with one bit test per place.
- [[cses-xor-pyramid-diagonal|Xor Pyramid Diagonal]]: the left edge of all rows.
- [[cses-exponentiation|Exponentiation]]: the same splitting into powers of two, for a product.
- [[cses-company-queries-i|Company Queries I]]: jumps over 1, 2, 4, … levels in a tree.
- [[cses-planets-queries-i|Planets Queries I]]: the same jumps with teleporters, up to 10^9 steps.
- [[cses-sliding-window-xor|Sliding Window Xor]]: another row of XORs in which old numbers must cancel.

**Takeaway:** if one step is easy but there are too many of them, ask what two steps do together. If it's again an easy step, you need only log m of them.

## 13. 60-second revision card

**Key insight:** going up p rows, for p = 1, 2, 4, …, turns place i into row[i] ^ row[i + p], because everything between cancels.

**Invariant:** after each jump, the first `size` places are one complete row of the pyramid.

**Complexity:** O(n log n) time, O(1) extra space.

**Code skeleton:**

```java title="Xor Pyramid Row with jumps"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in), k = read(in);
        int[] row = new int[n];
        for (int i = 0; i < n; i++) row[i] = read(in);
        int size = n;
        for (int jump = 1; jump <= n - k; jump *= 2) {
            if (((n - k) & jump) == 0) continue;
            size -= jump;
            for (int i = 0; i < size; i++) row[i] ^= row[i + jump];
        }

        StringBuilder out = new StringBuilder();
        for (int i = 0; i < k; i++) out.append(row[i]).append(' ');
        System.out.println(out);
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

**Main traps:**

- n − k steps up, since k is counted from the top.
- Skip the zero bits.
- Reduce the size by the length of the jump.
- Loop from left to right.

**What to say in one breath:** "Row k from the top is n − k rows above the bottom. Two rows up, the middle number cancels, so place i combines with i + 2. By doubling, this works for every power of two. I split n − k into its binary parts, make one pass for each, and the row gets shorter by the length of each jump. At the end, k numbers are left."
