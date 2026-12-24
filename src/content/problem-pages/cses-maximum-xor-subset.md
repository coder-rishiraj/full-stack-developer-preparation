---
problemId: cses-maximum-xor-subset
title: Maximum Xor Subset
source: cses
sourceUrl: https://cses.fi/problemset/task/3191
difficulty: medium
patterns: [bit-manipulation, linear-basis, gaussian-elimination, greedy]
relatedLessons: [a13-xor-tricks, a13-and-or-xor, a13-powers-of-two, a9-subsets, a1-time-complexity]
companies: []
timeToSolve: 40
---

## 1. Problem restatement

You get an array of n integers. Choose any of its numbers; they don't have to be neighbours. Combine the chosen numbers with xor. Print the largest result that is possible.

Xor compares two numbers bit by bit: a result bit is 1 if the two bits are different, and 0 if they are equal. So a number xor itself is 0.

**Example 1** (the CSES example)

```text
Input            Output
4                13
1 6 12 6
```

Take 1 and 12: `0001` xor `1100` = `1101`, which is 13. Adding a 6 makes it worse: 13 xor 6 = 11.

**Example 2** (an extra example)

- Input: `3`, then `9 14 7`
- Output: `14`
- Why: 14 alone is the best. The number 7 looks like something new, but 9 xor 14 = 7. So it offers nothing that the first two numbers don't offer already.

**What the problem statement guarantees**

- 1 ≤ n ≤ 2 · 10^5.
- 0 ≤ x_i ≤ 10^9.
- Time limit: 1 second (memory limit 512 MB).

## 2. Practice first: try it before reading on

If you have not solved this yet, stop here and try. Work with small numbers on paper, written in binary. The key can be discovered by watching which results appear when one more number is added.

**How to practise**

1. Set a timer for 40 minutes and talk out loud.
2. List all possible results for 1, 6, 12, 6, adding one number at a time. Count them after each number.
3. When does the number of results grow, and by how much? When does it stay the same?
4. How many numbers can really matter if all values have 30 bits?
5. Test with a single 0, with equal numbers, and with `7 6 4`.

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> Suppose that a new number is already the xor of some earlier ones. Does it allow any new result? So which numbers can you throw away?

> [!HINT] Hint 2: the kind of tool you need
> You may replace a number y by y xor x, if x stays in the collection: the possible results are the same. Use this to give each kept number a different highest bit. With 30 bits, at most 30 numbers are left. This small collection is called a linear basis (or xor basis).

> [!HINT] Hint 3: almost the whole plan
> Keep `basis[b]` for each bit b: a number whose highest 1 is at bit b, or 0. For a new x, go from bit 29 down. If x has a 1 at bit b and `basis[b]` is empty, store x there and stop. If it is taken, set x to x xor `basis[b]` and go on. For the answer, start with 0, go from the highest basis number to the lowest, and take each one if that makes the value larger.

**Check yourself before revealing the walkthrough**

- [ ] Example 1 gives 13 and Example 2 gives 14
- [ ] `7 6 4` gives 7, and `0` gives 0
- [ ] I can say why at most 30 numbers are kept
- [ ] I can explain why no result is lost when a number becomes 0
- [ ] I can prove that taking greedily from the top is right

## 3. Interview script: understand the problem (≈3 min)

**Me:** A subset is any selection, so the numbers don't have to be next to each other?

**Interviewer:** Right. And each number can be used once.

**Me:** Using it twice would cancel it anyway. May I choose nothing?

**Interviewer:** Would that change the answer?

**Me:** The empty selection gives 0, and all results are at least 0. So it never beats a real one. I can allow it, which makes things easier. Now the example, in binary.

```text
 1 = 0001
 6 = 0110
12 = 1100
 6 = 0110

12 alone       1100 = 12
12 with 6      1010 = 10     bit 1 is won, but the higher bit 2 is lost
12 with 1      1101 = 13     bit 0 is won, nothing is lost
all four       1101 = 13     the two 6s cancel
```

**Me:** So it's not about taking many numbers. Whether 6 helps depends on what I have already.

**Interviewer:** Could you decide number by number, from left to right?

**Me:** Not directly. A decision that is good for one bit changes other bits too. I'd like numbers that don't disturb each other in the high bits. I'll come back to that.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| n ≤ 2 · 10^5 | 2^n subsets are out of the question. A few dozen steps per number are fine. |
| 0 ≤ x_i ≤ 10^9 | 10^9 < 2^30, so there are only 30 bits. This small number is the key. |
| Time limit 1 s | 30 · n = 6 · 10^6 steps would be fast. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| Any selection is allowed | Prefix values, which help for contiguous parts, are useless here. |
| Each number is used at most once | A second use would cancel the first. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| The empty selection may count as 0 | It never changes the maximum. |
| The answer fits into `int` | All results are below 2^30. |

### Edge cases I will keep in mind

- A single number `5`, and a single `0`.
- Only zeros.
- Equal numbers: `9 9 9`.
- Several numbers with the same highest bit: `7 6 4`.
- One very large number, 10^9.
- An answer above 10^9: `536870912 536870911`.

## 4. Think out loud: from first idea to best solution

> "I begin with all subsets. Then I collect the possible results and watch how the collection grows. I expect many repetitions, since there are at most 2^30 results. From the way it grows I hope to learn which numbers matter."

### Approach 1: Take or skip each number (too slow)

#### What I say out loud

> "For each number I have two choices: take it or skip it. I try both, and at the end I return the xor. The maximum over all ends is the answer."

#### Intuition

Every subset is a list of n yes-or-no decisions. This is the standard recursion for subsets (see [[a9-subsets|Subsets]] and [[nc-sum-of-all-subsets-xor-total|Sum of All Subsets XOR Total]]).

The picture shows all calls for Example 2, the numbers 9, 14, 7. Each box shows the xor so far.

```mermaid title="Take or skip for 9, 14, 7: the xor so far"
flowchart TD
    R["0"] -->|skip 9| A["0"]
    R -->|take 9| B["9"]
    A -->|skip 14| C["0"]
    A -->|take 14| D["14"]
    B -->|skip 14| E["9"]
    B -->|take 14| F["7"]
    C --> C1["0"]
    C --> C2["7"]
    D --> D1["14"]
    D --> D2["9"]
    E --> E1["9"]
    E --> E2["14"]
    F --> F1["7"]
    F --> F2["0"]
```

Notice the lowest row. The eight subsets give only four values: 0, 7, 9 and 14, each of them twice. The last number brought nothing new.

#### Algorithm

1. `takeOrSkip(i, xor)`: if all numbers are decided, return `xor`.
2. Otherwise return the larger one of "skip number i" and "take number i".

#### Why it is correct

Each path from the top to the bottom is one subset, and each subset has exactly one path. The variable `xor` holds the xor of the taken numbers. So the maximum over all subsets is returned.

#### Dry run

Example 2. The ends are reached in this order, with "skip" first:

| 9 | 14 | 7 | Result | Largest so far |
|---|---|---|---|---|
| skip | skip | skip | 0 | 0 |
| skip | skip | take | 7 | 7 |
| skip | take | skip | 14 | 14 |
| skip | take | take | 9 | 14 |
| take | skip | skip | 9 | 14 |
| take | skip | take | 14 | 14 |
| take | take | skip | 7 | 14 |
| take | take | take | 0 | 14 |

#### Java code

```java title="Approach 1: take or skip each number (only for small n)"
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

        System.out.println(takeOrSkip(x, 0, 0));
    }

    /** The largest xor if the numbers before i are decided and gave xor. */
    static int takeOrSkip(int[] x, int i, int xor) {
        if (i == x.length) return xor;
        return Math.max(takeOrSkip(x, i + 1, xor), takeOrSkip(x, i + 1, xor ^ x[i]));
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

#### Time complexity

**O(2^n)**. There are 2^(n+1) − 1 calls: 15 for three numbers. At n = 30 that's already more than 2 · 10^9.

#### Space complexity

**O(n)** for the recursion, which is n calls deep.

#### The bridge to the next approach

> "Different subsets often give the same value. After some numbers, only the value matters for the rest, not the way to it. So I should keep each possible value once."

### Approach 2: Collect all possible values (too slow)

#### What I say out loud

> "I keep a set of all results that are possible with the numbers so far. A new number x adds the value `v ^ x` for each old v."

#### Intuition

This is like [[cses-money-sums|Money Sums]], with xor in place of plus. Look at how the set grows in Example 1:

```text
start      { 0 }                                          1 value
add  1     { 0, 1 }                                       2 values
add  6     { 0, 1, 6, 7 }                                 4 values
add 12     { 0, 1, 6, 7, 10, 11, 12, 13 }                 8 values
add  6     { 0, 1, 6, 7, 10, 11, 12, 13 }                 8 values
```

Notice: the set doubles, or it stays exactly the same. I'll use this observation soon.

#### Algorithm

1. Start with the set {0}.
2. For each number: build a new set with all old values v and all `v ^ number`.
3. Return the largest value.

#### Why it is correct

**Invariant:** after each step, the set holds exactly the xors of all subsets of the numbers so far. A subset of the longer list either skips the new number (an old value) or takes it (an old value xor the number).

#### Dry run

Example 1 is in the picture above. The largest value of the last set is 13. For Example 2 the sets are {0, 9}, {0, 7, 9, 14} and again {0, 7, 9, 14}, and the largest value is 14.

| Number | Old values | New values from "take" | Size |
|---|---|---|---|
| 9 | 0 | 9 | 2 |
| 14 | 0, 9 | 14, 7 | 4 |
| 7 | 0, 7, 9, 14 | 7, 0, 14, 9: all known | 4 |

#### Java code

```java title="Approach 2: collect all possible values (only for small inputs)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;
import java.util.HashSet;
import java.util.Set;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in);
        int[] x = new int[n];
        for (int i = 0; i < n; i++) x[i] = read(in);

        int best = 0;
        for (int value : reachable(x)) best = Math.max(best, value);
        System.out.println(best);
    }

    /** All different subset xors. */
    static Set<Integer> reachable(int[] x) {
        Set<Integer> values = new HashSet<>();
        values.add(0);                                      // the empty subset
        for (int number : x) {
            Set<Integer> next = new HashSet<>(values);      // skip the number
            for (int value : values) next.add(value ^ number);      // take it
            values = next;
        }
        return values;
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

#### Time complexity

**O(n · S) expected**, where S is the largest size of the set, assuming that hash codes spread well. S is at most 2^n and at most 2^30 ≈ 10^9. For numbers with up to 30 bits, the set gets too large after about 25 different numbers.

#### Space complexity

**O(S)**. With 10^9 values, that's far more than 512 MB.

#### The bridge to the next approach

> "The set doubles, or it doesn't change. Why? If the new number x is in the set already, it's the xor of some earlier numbers. Then `v ^ x` is again a xor of earlier numbers, so nothing is new. If x is not in the set, then no `v ^ x` is in it either: otherwise x would be v combined with that value, and so x would be in the set. So all of them are new, and the size doubles.
>
> The size never exceeds 2^30. So it doubles at most 30 times! Out of 200,000 numbers, at most 30 matter. I only have to find out *which* ones, without building the set. The question is: is x the xor of some kept numbers? That would be easy to answer if the kept numbers had a nice form."

### Approach 3: A linear basis (recommended)

#### What I say out loud

> "I keep at most 30 numbers, and each of them has a different highest bit. To test a new number, I remove its highest bits one after another with the kept numbers. If it becomes 0, it was nothing new. If a highest bit is left that nobody has, I keep the rest. For the answer, I go from the highest kept number down and take it if the value grows."

#### Intuition

**What may be changed.** If x is in my collection, I may replace another number y by `y ^ x`. The possible results stay the same: who needs y takes `y ^ x` together with x. All values that can be built from a collection are called its **span**. So this exchange never changes the span.

**The nice form.** I want different highest bits. If two numbers have the same highest bit, their xor doesn't have this bit any more. So I replace one of them by the xor, and its highest bit is lower.

```text
 9 = 1001      highest bit 3
14 = 1110      highest bit 3, the same: replace 14 by 14 ^ 9
 7 = 0111      highest bit 2

{9, 14} and {9, 7} have the same span: 0, 7, 9, 14
```

A collection with different highest bits is a **linear basis**. The word comes from linear algebra, where the same steps are called Gaussian elimination. [[cses-system-of-linear-equations|System of Linear Equations]] uses them for normal numbers. With xor the steps are easier: there is only one non-zero digit, so there's nothing to divide.

**Testing a new number.** Look at its highest 1 bit, say bit b.

- Nobody in the basis has the highest bit b: then the number is new. Store it.
- `basis[b]` exists: then xor it in. Bit b becomes 0, and the test goes on with a smaller number. If nothing is left, the number was already in the span.

```mermaid title="Inserting x into the basis"
flowchart TD
    S["x"] --> Q{"x = 0?"}
    Q -->|yes| Z["nothing new: x was in the span"]
    Q -->|no| B["b = highest 1 bit of x"]
    B --> T{"basis[b] empty?"}
    T -->|yes| K["basis[b] = x, done"]
    T -->|no| X["x = x ^ basis[b]"]
    X --> Q
```

Notice that the loop makes x smaller in each round, since its highest bit disappears. So at most 30 rounds are possible.

**The largest value.** Now each bit position has at most one basis number with this highest bit. Go from the top. At bit b, `basis[b]` is the last chance to change bit b, because all later ones are lower. So the decision is easy: if bit b of the value is 0, take the number, and the bit becomes 1. If it's 1 already, leave it.

#### Algorithm

1. Create `basis` with 30 zeros.
2. For each number x, go through the bits b from 29 to 0:
   - If x has a 0 at bit b, go on.
   - If `basis[b]` is 0, store x there and stop.
   - Otherwise `x ^= basis[b]`.
3. Start with `best = 0`. For b from 29 to 0: `best = max(best, best ^ basis[b])`.
4. Print `best`.

The maximum in step 3 does what I described. Taking `basis[b]` changes bit b and nothing above it. So the value grows exactly if bit b was 0. If `basis[b]` is 0, nothing changes.

#### Why it is correct

**The span is right.** Invariant: after each number, the span of the basis is the set of all subset xors of the numbers so far. Inserting x changes it to x ^ (some basis numbers). Call the rest r.

- If r = 0, then x is a xor of basis numbers. So x is in the span already, and the set of results doesn't change.
- If r ≠ 0, r is stored. The new span contains r and all old basis numbers, and so also x. In the other direction, r is x combined with old basis numbers, so everything new can be built with x. Both spans are equal.

**The form is right.** A number is stored at place b only if b is its highest bit: all higher ones were removed or were 0 before. So at most one number per bit is kept, at most 30 in total.

**The greedy choice is right.** Suppose that `best` agrees with the largest possible value on all bits above b. The basis numbers above b are decided; changing one of them would change a higher bit. Now look at bit b.

- If `basis[b]` exists, I can choose the bit freely, and 1 is better than 0. It's worth 2^b, and all lower bits together are worth only 2^b − 1.
- If it doesn't exist, no remaining number changes bit b. It has the same value for all choices that are left.

So `best` also agrees on bit b. After bit 0 it's the largest value.

**The 30-second version to say to the interviewer:**

> "If I replace y by y xor x and keep x, the possible results don't change. I use this to keep numbers with different highest bits, so at most 30. A new number is reduced by them from the top. If it becomes 0, it was a xor of earlier ones and can be ignored. For the maximum I go from the highest bit down. Each kept number is the only one left that can change its highest bit, so I take it exactly if this bit is 0 in my value. A high bit is worth more than all lower ones, so this is optimal."

#### Dry run

**Example 1**, 1, 6, 12, 6:

| Number | What happens | basis after it (bits 3, 2, 1, 0) |
|---|---|---|
| 1 = `0001` | highest bit 0, empty: store 1 | –, –, –, 1 |
| 6 = `0110` | highest bit 2, empty: store 6 | –, 6, –, 1 |
| 12 = `1100` | highest bit 3, empty: store 12 | 12, 6, –, 1 |
| 6 = `0110` | bit 2 is taken by 6: 6 ^ 6 = 0 | 12, 6, –, 1 |

| b | `best` before | with `basis[b]` | Decision | `best` after |
|---|---|---|---|---|
| 3 | 0 | 0 ^ 12 = 12 | take | 12 = `1100` |
| 2 | 12 | 12 ^ 6 = 10 | leave, bit 2 is already 1 | 12 |
| 1 | 12 | no basis number | | 12 |
| 0 | 12 | 12 ^ 1 = 13 | take | 13 = `1101` |

**Example 2**, 9, 14, 7:

| Number | What happens | basis after it (bits 3, 2, 1, 0) |
|---|---|---|
| 9 = `1001` | highest bit 3, empty: store 9 | 9, –, –, – |
| 14 = `1110` | bit 3 is taken: 14 ^ 9 = 7. Highest bit 2, empty: store 7 | 9, 7, –, – |
| 7 = `0111` | bit 2 is taken: 7 ^ 7 = 0 | 9, 7, –, – |

The answer: 0 → 9 → 9 ^ 7 = 14. Notice that 7 stands for "9 and 14 together". So 9 with 7 means 14 alone.

#### Java code

```java title="Approach 3: a linear basis (recommended)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in);
        int[] basis = new int[30];                          // basis[b]: a number with highest bit b, or 0
        for (int i = 0; i < n; i++) insert(basis, read(in));

        int best = 0;
        for (int b = 29; b >= 0; b--) best = Math.max(best, best ^ basis[b]);
        System.out.println(best);
    }

    /** Reduces x with the basis. If something is left, it becomes a new basis number. */
    static void insert(int[] basis, int x) {
        for (int b = basis.length - 1; b >= 0; b--) {
            if ((x >> b & 1) == 0) continue;
            if (basis[b] == 0) {
                basis[b] = x;
                return;
            }
            x ^= basis[b];                                  // bit b becomes 0
        }
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

#### Time complexity

**O(n · B)** with B = 30 bits. Each number goes through at most 30 bits. For n = 200,000 that's at most 6,000,000 steps. For random numbers up to 10^9, I counted 2,982,014 xor operations: about half of the bits are 1. The whole program took about 0.07 seconds on my laptop (three runs, JDK 17, with the start of the JVM).

#### Space complexity

**O(B)**: 30 numbers. The input doesn't have to be stored.

#### The bridge to the next approach

> "This is what I'd write. It handles the numbers one by one. If all numbers are in memory anyway, the same idea can be done bit by bit over the whole array. That's the classic form of the elimination, and it gives the answer without a greedy step."

### Alternative: Elimination over the whole array

#### What I say out loud

> "For each bit from the top, I look for a number that has it. I put it to the front and remove this bit from *all* other numbers. At the end, I xor everything that's left at the front."

#### Intuition

This is Gauss–Jordan elimination with xor. Each number is a row of bits, and each bit is a column. The chosen row is called the **pivot** row.

```text
start         bit 3, pivot 12      bit 2, pivot 6       bit 0, pivot 1
 1 = 0001     12 = 1100            10 = 1010            10 = 1010
 6 = 0110      6 = 0110             6 = 0110             6 = 0110
12 = 1100      1 = 0001             1 = 0001             1 = 0001
 6 = 0110      6 = 0110             0 = 0000             0 = 0000
```

Notice the pivot bits 3, 2 and 0 at the end. In each of these columns, exactly one row has a 1. (Bit 1 has two, but it is not a pivot bit.) So taking all three rows switches on all three pivot bits: 10 ^ 6 ^ 1 = 13.

#### Algorithm

1. `rank` = 0. For b from 29 to 0, look for a row from `rank` on that has bit b. If there's none, go to the next bit.
2. Swap it to the place `rank`.
3. Xor it to every other row with bit b, above and below. Then `rank++`.
4. The answer is the xor of the first `rank` rows.

#### Why it is correct

The steps swap rows or replace y by y ^ x, so the span stays the same. At the end, all rows after the first `rank` are 0.

Let u be the xor of all remaining rows, and v another value in the span. Then v leaves out some rows. Let b be the highest pivot bit of the rows left out. `u ^ v` is the xor of exactly these rows, and its highest bit is b. So u and v agree above b. At bit b, u has a 1, because only one row has this bit and u contains it. So u > v.

#### Dry run

Example 1:

| b | Pivot | Rows after the step | rank |
|---|---|---|---|
| 3 | 12 | 12, 6, 1, 6 | 1 |
| 2 | 6 | 10, 6, 1, 0 | 2 |
| 1 | none from row 2 on | 10, 6, 1, 0 | 2 |
| 0 | 1 | 10, 6, 1, 0 | 3 |

The xor of the first three rows is 13. For Example 2, the rows are 9, 7, 7 after bit 3, and 9, 7, 0 after bit 2. The answer is 9 ^ 7 = 14.

#### Java code

```java title="Alternative: elimination over the whole array"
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

        int rank = 0;                                       // rows 0 .. rank - 1 are finished
        for (int b = 29; b >= 0 && rank < n; b--) {
            int row = rank;
            while (row < n && (x[row] >> b & 1) == 0) row++;
            if (row == n) continue;                         // nobody left has bit b
            int pivot = x[row];
            x[row] = x[rank];
            x[rank] = pivot;
            for (int i = 0; i < n; i++) {
                if (i != rank && (x[i] >> b & 1) == 1) x[i] ^= pivot;
            }
            rank++;
        }
        int best = 0;
        for (int i = 0; i < rank; i++) best ^= x[i];
        System.out.println(best);
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

#### Time complexity

**O(n · B)**: for each of the 30 bits, one pass over all rows. That's up to 6,000,000 row tests for finding and as many for removing. It took about 0.1 seconds on my laptop for the same random input.

#### Space complexity

**O(1)** besides the array, but the array is stored and changed.

## 5. Comparison table

n = number of values, B = 30 = number of bits, S ≤ min(2^n, 2^B) = number of different results.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Take or skip | O(2^n) | O(2^n) | O(n) |
| 2. Collect all values | O(n · S), if hash codes spread well | More with many hash collisions | O(S) |
| 3. Linear basis | O(n · B) | O(n · B) | O(B) |
| Alternative: whole array | O(n · B) | O(n · B) | O(1) |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Take or skip | Very short | Exponential | To check other programs |
| 2. Collect all values | Shows the doubling | Up to 10^9 values | For numbers with at most about 16 bits |
| 3. Linear basis | Numbers can arrive one by one; 30 values of memory | Needs the idea of the span | The answer in an interview |
| Alternative: whole array | Reduced rows; no greedy step at the end | Needs and changes the whole array | If the rows are wanted in reduced form |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 3. Tell the story of the doubling set first. It explains why 30 numbers are enough, and that is the surprising part.

**Is it optimal?** In the worst case a correct program must look at essentially all n numbers. The basis needs at most 30 steps for each of them, so there is little to gain.

**When another one is better in practice:** if several questions need reduced rows, for example the k-th smallest result, the reduced form is better. [[cses-k-subset-xors|K Subset Xors]] shows this.

**Where to stop:** after the basis and the greedy proof.

## 7. Interview script: code it and test it

### What I say while coding

> "`basis[b]` is a number whose highest 1 is at bit b. 0 means that the place is empty. A 0 can never be a real basis number, so there's no confusion."

> "I go from bit 29 down. When I reach bit b, all higher bits of x are 0 already. So a 1 at b is the highest one."

> "After storing I must stop. The number has found its place."

> "For the answer I write `max(best, best ^ basis[b])`. The highest bit in which the two values differ is b. So the maximum prefers the one with a 1 at b."

### Testing out loud

**A normal case, Example 1:** the basis is 12, 6, 1. The value goes 12, stays 12, then 13. It prints 13. Correct.

**A single number, `5`:** it is stored at bit 2. It prints 5. Correct.

**A single `0`, and `0 0`:** no bit is 1, so nothing is stored. `best` stays 0. Correct.

**Equal numbers, `9 9 9`:** the first 9 is stored at bit 3. The others become 9 ^ 9 = 0. It prints 9. Correct.

**The same highest bit, `7 6 4`:** 7 is stored at bit 2. Then 6 ^ 7 = 1 is stored at bit 0, and 4 ^ 7 = 3 is stored at bit 1. For the answer: take 7. With 3 it would be 4, so leave it. With 1 it would be 6, so leave it. It prints 7. Correct.

**One very large number, `1000000000`:** it is stored at bit 29 and printed. Correct.

**An answer above 10^9, `536870912 536870911`:** they are stored at the bits 29 and 28. The value becomes 536870912 and then 1073741823. Correct.

**Official tests:** the site stores 4 of the CSES tests, with n up to 1000. Approach 3 and the alternative pass all of them. Approaches 1 and 2 pass the three small ones; I didn't run them on the one with n = 1000. Approach 3 and the alternative also ran with n = 200,000 against a separate reference program.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 2 min | Any selection, 30 bits |
| All subsets, then the set | 7 min | Doubling or no change, at most 30 times |
| The basis | 12 min | Exchange rule, different highest bits, one example |
| Code | 7 min | Insert, greedy maximum |
| Test | 5 min | Example 1, `7 6 4`, zero |
| Challenges and follow-ups | 10 min | Proof of the span, proof of the greedy step |
| Reserve | 2 min | |

**Where the time should go:** into one example on paper in which a number becomes 0, and one in which it changes and is then stored.

**If you get stuck:**

1. Build the set of results for three numbers by hand. The doubling tells you that few numbers matter.
2. If you don't know how to test "is x in the span", ask: which kept number could remove the highest bit of x? If each highest bit appears once, there's only one candidate.
3. If the greedy step at the end feels unsafe, write `7 6 4` with its basis 7, 3, 1 and list all 8 values.

## 9. Interviewer challenges

### About the idea

#### You store a changed number. Why is that allowed?

**What they are testing:** whether you understand the span, or only copy the steps.

**How to reason:** show that everything built with the changed number can be built with the original ones, and the other way round.

**What I say:** "What I store is r = x ^ (some basis numbers). If somebody needs x, they take r and the same basis numbers. If somebody uses r, that's x with these basis numbers, and the basis numbers are built from input numbers. If an input number appears twice this way, it cancels. So the possible results are the same."

**Nuance:** the basis alone doesn't tell you *which* input numbers build a result. If that's needed, store with each basis number the set of input numbers that it stands for.

#### Why can't I sort the numbers and take each one if the value grows?

**What they are testing:** whether you see what the basis adds to the greedy step.

**How to reason:** the greedy proof needs different highest bits. Look for input numbers that violate this.

**What I say:** "Take 12, 8 and 5. In falling order: 12, then 12 ^ 8 = 4 is smaller, then 12 ^ 5 = 9 is smaller. That gives 12. But 8 ^ 5 = 13. The numbers 12 and 8 share the highest bit, and so the first choice isn't free. In the basis, 8 is replaced by 8 ^ 12 = 4, and then the greedy step finds 13."

**Nuance:** on Example 1 the wrong version prints the right 13. I ran both programs on `12 8 5` to be sure: 12 against 13.

### About the implementation

#### Does the basis depend on the order of the numbers?

**What they are testing:** the difference between a representation and what it represents.

**How to reason:** try 9, 14 and then 14, 9. Compare the stored numbers and the span.

**What I say:** "The stored numbers do. With 9 first, I store 9 and 7. With 14 first, I store 14 and 7. The span is the same, and so are the occupied places: the places are the highest bits that occur in the span. So the number of basis numbers and the answer don't depend on the order."

**Nuance:** if I also remove each highest bit from all other basis numbers, the form becomes unique. This reduced form is used in [[cses-k-subset-xors|K Subset Xors]].

## 10. Follow-up questions the interviewer might ask

**"How many different results are there?"**
2^r, where r is the number of basis numbers. O(n · B) time, O(B) space. See [[cses-number-of-subset-xors|Number of Subset Xors]].

**"Can the value T be reached?"**
Reduce T with the basis, as if it were inserted. It can be reached exactly if it becomes 0. O(B) per question after O(n · B) preparation.

**"What's the smallest result that is not 0?"**
The smallest basis number, if you count results of the span. A value in the span whose highest bit is the lowest occupied one must be that basis number itself. O(B). If the question is about non-empty subsets, 0 may also be possible: when r < n.

**"Print the numbers that you chose."**
Keep the original number of each stored one, and for each basis number a bit mask over these at most 30 originals. Xor the masks along with the numbers. O(n · B) time, O(B) space.

**"The largest subset xor for a range l to r of the array, many questions."**
A segment tree with one basis per node: O(B²) to join two of them, so O(B² log n) per question and O(n · B) space. There are faster methods that prefer the latest positions in the basis.

**"What if the numbers have 5000 bits?"**
The same steps work on arrays of `long`. Time O(n · r · B / 64) for the xor operations, where r is the size of the basis. [[cses-square-subsets|Square Subsets]] does this with one bit per prime number.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Taking the *or* of all numbers.** Example 1 has the or 15, but 13 is the maximum (verified). The bits can't be chosen independently.
- **Greedy on the original numbers.** `12 8 5` in falling order gives 12 instead of 13 (verified).
- **Mixing it up with subarrays.** For contiguous parts you need prefix values and a trie: [[cses-maximum-xor-subarray|Maximum Xor Subarray]].
- **Thinking that a larger basis needs more memory for larger n.** It never has more than 30 numbers, whatever n is.

### Implementation mistakes

> [!MISTAKE] Taking all basis numbers without the maximum
> `best ^= basis[b]` for each b gives 11 instead of 13 for Example 1 (verified). This is only right if the basis is fully reduced, as in the alternative.

- **Greedy from the lowest bit up.** Example 1 gives 11 as well (verified). A later, higher number can destroy what was won before.
- **Storing the original number instead of the reduced one.** For `3 10 14`, the program prints 10 instead of 14 (verified): a number is stored at a place that isn't its highest bit.
- **Throwing the number away when its highest bit is taken.** `3 10 14` gives 10 again (verified). The rest after the xor can still be new.
- **In the alternative: removing the bit only from the rows below.** Then the xor of all rows is wrong: 11 for Example 1 (verified).

## 12. Pattern recognition

**The pattern:** replace a large collection of numbers by at most 30 numbers with the same span and different highest bits.

**Signals in the problem statement:**

- "xor" together with "subset" or "any selection".
- n is large, but the numbers have few bits.
- A question about which values are possible, how many there are, or the largest one.

**Related problems in this list:**

- [[cses-number-of-subset-xors|Number of Subset Xors]]: counts the span instead of taking its maximum.
- [[cses-k-subset-xors|K Subset Xors]]: lists the span in increasing order.
- [[cses-square-subsets|Square Subsets]]: the bits are prime numbers.
- [[cses-system-of-linear-equations|System of Linear Equations]]: the same elimination with normal numbers.
- [[cses-maximum-xor-subarray|Maximum Xor Subarray]]: contiguous parts, solved with a trie.
- [[nc-sum-of-all-subsets-xor-total|Sum of All Subsets XOR Total]]: adds up all subset xors.

**Takeaway:** xor with a kept number changes nothing about what is possible. Use this to give each kept number its own highest bit.

## 13. 60-second revision card

**Key insight:** the set of results doubles or stays the same with each number. So at most 30 numbers matter.

**Invariant:** the basis has the same span as all numbers so far, and `basis[b]` has its highest 1 at bit b.

**Complexity:** O(30 · n) time, O(30) space.

**Code skeleton:**

```java title="Maximum Xor Subset with a linear basis"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in);
        int[] basis = new int[30];
        while (n-- > 0) {
            int x = read(in);
            for (int b = 29; b >= 0 && x != 0; b--) {
                if ((x >> b & 1) == 0) continue;
                if (basis[b] == 0) {
                    basis[b] = x;
                    break;
                }
                x ^= basis[b];
            }
        }
        int best = 0;
        for (int b = 29; b >= 0; b--) best = Math.max(best, best ^ basis[b]);
        System.out.println(best);
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

**Main traps:**

- From the highest bit down, both for inserting and for the answer.
- Store the reduced number, not the original.
- Stop after storing.
- Use the maximum at the end; don't take every basis number.

**What to say in one breath:** "Replacing y by y xor x, with x kept, doesn't change what can be built. So I reduce each new number from the top bit with the numbers I keep. If it becomes 0, it's useless. Otherwise I store the rest under its highest bit. At most 30 numbers stay. For the maximum I go from the top and take a number whenever it makes the value larger."
