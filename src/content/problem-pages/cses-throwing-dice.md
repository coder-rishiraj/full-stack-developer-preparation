---
problemId: cses-throwing-dice
title: Throwing Dice
source: cses
sourceUrl: https://cses.fi/problemset/task/1096
difficulty: medium
patterns: [mathematics, matrix-exponentiation, dp, counting]
relatedLessons: [a11-1d-dp, a11-memoization, a13-powers-of-two, a1-time-complexity]
companies: []
timeToSolve: 35
---

## 1. Problem restatement

You throw a die again and again and add up the numbers. Each throw gives a number from 1 to 6. In how many ways can you reach the sum n? The order of the throws counts: 1 + 2 and 2 + 1 are two ways. The number of throws is free. Print the count modulo 10^9 + 7, which means its remainder after a division by 10^9 + 7.

**Example 1** (the CSES example)

```text
Input     Output
8         125
```

**Example 2** (an extra example)

```text
Input     Output
4         8
```

The eight ways are `4`, `1+3`, `3+1`, `2+2`, `1+1+2`, `1+2+1`, `2+1+1` and `1+1+1+1`.

**What the problem statement guarantees**

- 1 ≤ n ≤ 10^18.
- Time limit: 1 second (memory limit 512 MB).

## 2. Practice first: try it before reading on

If you have not solved this yet, stop here and try. The counting rule is short. The difficulty is the size of n: even a loop that only counts from 1 to 10^18 would never end.

**How to practise**

1. Set a timer for 35 minutes and talk out loud.
2. Write a program that is right for n up to a million.
3. List everything this program must remember to continue with the next sum. Nothing else influences the future.
4. Ask what happens to these numbers in one step, and then in two steps at once.
5. Test with n = 1, 6, 7 and 8.

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> Look at the last throw. It was one of six numbers. What was the sum before it? This gives a rule that computes each count from only a few earlier counts. How many earlier counts do you really have to remember?

> [!HINT] Hint 2: the kind of tool you need
> One step turns six numbers into six new numbers, and the rule of the step is always the same. Each new number is a sum of old ones. So the step can be written as a 6 × 6 table. Two steps are also such a table. What do you get when you double the number of steps again and again?

> [!HINT] Hint 3: almost the whole plan
> Start with the counts for the sums 0, −1, …, −5, which are 1, 0, 0, 0, 0, 0. The step matrix has ones in the whole first row and ones directly below the diagonal. Compute its n-th power by repeated squaring, using the bits of n and taking the remainder in every product of matrices. The answer is the entry in the upper left corner.

**Check yourself before revealing the walkthrough**

- [ ] n = 8 gives 125
- [ ] n = 7 gives 63, not 64
- [ ] n is read as a `long`
- [ ] I know why no intermediate sum overflows a `long`
- [ ] I can say how many multiplications n = 10^18 needs

## 3. Interview script: understand the problem (≈3 min)

**Me:** I throw one die several times, and I want the sum to be exactly n. Is 1 + 2 different from 2 + 1?

**Interviewer:** Yes. The order of the throws matters.

**Me:** And the number of throws is up to me?

**Interviewer:** Any number of throws.

**Me:** Let me write down small values. For n = 1 there is one way. For 2 there are two: 2 and 1 + 1. For 3 there are four. It looks like doubling, so I should be careful where that ends.

```text
sum n      1    2    3    4    5    6    7    8
ways       1    2    4    8   16   32   63  125
                                        ^
                   64 would need a throw of 7, which doesn't exist
```

**Me:** So up to 6 it is a power of two, and then it is not. The limit for n is 10^18. That fits into a `long`, but I can't loop over it.

**Interviewer:** Right. That's the point of this version.

**Me:** Then the running time may depend on the number of digits of n, not on n itself.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| n ≤ 10^18 | No loop over all sums. A loop of 60 rounds is fine, because 10^18 < 2^60. |
| Each throw is 1 to 6 | A count depends on six earlier counts only. This small number makes the fast solution possible. |
| Answer modulo 10^9 + 7 | Values stay small if I take the remainder during the calculation. A product of two remainders needs a `long`. |
| Time limit 1 s | Some ten thousand steps are nothing. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| The order counts | I can sort the ways by their last throw, and nothing is counted twice. |
| Any number of throws | I don't have to store how many throws I have used. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| The sum 0 has one way: no throw | It is never asked, since n ≥ 1. But the calculation needs this start value. |
| Negative sums have no way | Then the rule works for the sums 1 to 5 without a special case. |

### Edge cases I will keep in mind

- n = 1, the smallest input.
- n = 6, the last sum that one throw can reach.
- n = 7, the first sum where the doubling ends.
- n = 32, the first sum whose real count is larger than the modulus.
- An answer of 0. One of the stored official tests, n = 2601346770, has it.
- n = 10^18.

## 4. Think out loud: from first idea to best solution

> "The last throw gives a rule: the count for n is the sum of the six counts before it. A recursion with this rule repeats itself. A loop needs six numbers and n steps. The step is always the same, so I can write it as a matrix. Then I don't walk n steps, I double: one step, two steps, four steps, and so on."

### Approach 1: Try every last throw (too slow)

#### What I say out loud

> "I look at the last throw. If it was a 3, the throws before it have the sum n − 3. So I ask the same question for n − 1 to n − 6 and add up the answers."

#### Intuition

This rule is the base for everything on this page. Every way ends with exactly one last throw, so the six groups don't overlap:

```mermaid title="The calls for n = 3: the number is the sum that is left"
flowchart TD
    A["3"] -->|"last throw 1"| B["2"]
    A -->|"last throw 2"| C["1 (again)"]
    A -->|"last throw 3"| D["0: one way"]
    B -->|"1"| E["1"]
    B -->|"2"| F["0: one way"]
    E -->|"1"| G["0: one way"]
    C -->|"1"| H["0: one way"]
```

There are four boxes with 0, so there are four ways. Notice that the question for 1 is asked twice. For larger n, whole trees are repeated.

#### Algorithm

1. If the sum is 0, return 1.
2. For each last throw from 1 to 6 that is not larger than the sum, ask for the rest.
3. Return the total modulo 10^9 + 7.

#### Why it is correct

If the last throw is d, the throws before it have the sum n − d. And each way for n − d becomes one way for n when d is added at the end. So the group "last throw d" has exactly as many ways as n − d. Each way has one last throw, so it is in exactly one group. For the sum 0 there is one way, the empty row of throws.

Each call has a smaller sum, so the recursion ends.

#### Dry run

n = 4. Each row is a call that is not 0, in the order in which the calls end.

| Call | Asks for | Answers | Returns |
|---|---|---|---|
| ways(1), below 2 and 3 | 0 | 1 | 1 |
| ways(2), below 3 | 1, 0 | 1, 1 | 2 |
| ways(1), below 3 | 0 | 1 | 1 |
| ways(3), below 4 | 2, 1, 0 | 2, 1, 1 | 4 |
| ways(1), below 2 | 0 | 1 | 1 |
| ways(2), below 4 | 1, 0 | 1, 1 | 2 |
| ways(1), below 4 | 0 | 1 | 1 |
| ways(4) | 3, 2, 1, 0 | 4, 2, 1, 1 | 8 |

With the eight calls for 0, these are 16 calls. The sum 2 was computed twice and the sum 1 four times.

#### Java code

```java title="Approach 1: try every last throw (only for small inputs)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;

public class Main {
    static final int MOD = 1_000_000_007;

    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        long n = Long.parseLong(in.readLine().trim());
        System.out.println(ways(n));
    }

    /** Number of ordered throws with the sum n. */
    static int ways(long n) {
        if (n == 0) return 1;                               // the empty row of throws
        int total = 0;
        for (int last = 1; last <= 6 && last <= n; last++) {
            total = (total + ways(n - last)) % MOD;
        }
        return total;
    }
}
```

#### Time complexity

**O(2^n)** calls. Without the limit of 6, a call for n would start calls for all smaller sums, and there would be exactly 2^n of them. The limit makes the number a little smaller. Counted: 16 calls for n = 4, 992 for n = 10, 935,680 for n = 20 and 224,248,833 for n = 28.

The limit 10^18 is out of reach. The recursion would not even get that deep: each open call takes memory on the stack.

#### Space complexity

**O(n)** for the recursion. The longest chain of open calls takes away 1 each time.

#### The bridge to the next approach

> "The same small sums are computed again and again. If I go upwards from 0, each sum is computed once. And for the next sum, I only need the last six results."

### Approach 2: A loop with the last six counts (too slow)

#### What I say out loud

> "I compute the counts for 1, 2, 3 and so on. The next count is the sum of the last six. So I keep six numbers, and in each step the oldest one leaves."

#### Intuition

This is dynamic programming with only the needed part of the table. [[cses-dice-combinations|Dice Combinations]] is the same task with n up to 10^6, and there this is the answer. That page explains the way from the recursion to the table. Here the six numbers are what matters:

```text
sum                   s     s-1   s-2   s-3   s-4   s-5
last, for s = 6      32     16     8     4     2     1
                      \_____\_____\_____\_____\_____\____ add all: 63
last, for s = 7      63     32    16     8     4     2
```

Notice two things. The new number is the sum of all six. And the other five numbers only move one place to the right. Nothing else happens in a step, for any s.

#### Algorithm

1. Start with the counts for the sums 0, −1, …, −5: 1, 0, 0, 0, 0, 0.
2. Repeat n times: add up the six numbers, move them one place, and store the sum in front.
3. Print the first number.

#### Why it is correct

**Invariant:** after s steps, `last[i]` is the number of ways for the sum s − i, modulo 10^9 + 7. At the start, there is one way for 0 and none for negative sums. A step uses the rule of Approach 1: the count for s is the sum of the counts for s − 1 to s − 6. For small s, the missing terms are 0, so no special case is needed.

Remainders can be taken at any time in a sum, because the parts that are cut off are multiples of 10^9 + 7. [[cses-exponentiation|Exponentiation]] explains this rule.

#### Dry run

n = 10.

| Step s | `last` after the step | What happens |
|---|---|---|
| start | 1, 0, 0, 0, 0, 0 | only the sum 0 has a way |
| 1 | 1, 1, 0, 0, 0, 0 | 1 + 0 + 0 + 0 + 0 + 0 |
| 2 | 2, 1, 1, 0, 0, 0 | 1 + 1 |
| 3 | 4, 2, 1, 1, 0, 0 | 2 + 1 + 1 |
| 4 | 8, 4, 2, 1, 1, 0 | 4 + 2 + 1 + 1 |
| 5 | 16, 8, 4, 2, 1, 1 | 8 + 4 + 2 + 1 + 1 |
| 6 | 32, 16, 8, 4, 2, 1 | the first time that all six places are used |
| 7 | 63, 32, 16, 8, 4, 2 | the 1 of the sum 0 has left: no doubling any more |
| 8 | 125, 63, 32, 16, 8, 4 | Example 1 |
| 9 | 248, 125, 63, 32, 16, 8 | |
| 10 | 492, 248, 125, 63, 32, 16 | the answer is 492 |

#### Java code

```java title="Approach 2: a loop with the last six counts (only for small inputs)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;

public class Main {
    static final long MOD = 1_000_000_007;

    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        long n = Long.parseLong(in.readLine().trim());
        long[] last = {1, 0, 0, 0, 0, 0};                   // ways(s), ways(s-1), ..., ways(s-5) for s = 0
        for (long s = 1; s <= n; s++) step(last);
        System.out.println(last[0]);
    }

    /** From the six numbers for s - 1 to the six numbers for s. */
    static void step(long[] last) {
        long next = 0;
        for (long w : last) next += w;
        for (int i = 5; i > 0; i--) last[i] = last[i - 1];  // everything gets one place older
        last[0] = next % MOD;
    }
}
```

#### Time complexity

**O(n)**: each of the n steps adds six numbers and moves five. For n = 10^9, one run took about 8 seconds on my laptop. For 10^18 it would be a billion times longer, which is more than 200 years.

#### Space complexity

**O(1)**: six numbers.

#### The bridge to the next approach

> "I can't make a single step much cheaper. So I need fewer steps. The step never changes: it always turns six numbers into six numbers by the same additions. If I could write down 'one step' as an object, I could combine it with itself to 'two steps', then to 'four steps'. After 60 doublings I'm beyond 10^18."

### Approach 3: Powers of the step matrix (recommended)

#### What I say out loud

> "I write the step as a 6 × 6 matrix. The first row is all ones, since the new count adds all six. The other rows move a number one place. Multiplying two such matrices means doing one after the other. So I compute the n-th power by squaring, and multiply the squares that belong to the one bits of n."

#### Intuition

A matrix is a table of numbers. Here row r says how the new number r is built, and column c says how often the old number c goes into it:

```text
            old:  s-1  s-2  s-3  s-4  s-5  s-6
new s              1    1    1    1    1    1      sum of all six
new s-1            1    0    0    0    0    0      the old first number
new s-2            0    1    0    0    0    0      the old second number
new s-3            0    0    1    0    0    0
new s-4            0    0    0    1    0    0
new s-5            0    0    0    0    1    0      the old s-6 is dropped
```

If T describes one step, the product T · T describes two steps. To see why, follow one old number c. It goes into some middle number i, and this goes into the new number r. The number of times over all middle numbers is the sum of T[r][i] · T[i][c]. That is exactly the rule "row times column" of matrix multiplication. [[cses-fibonacci-numbers|Fibonacci Numbers]] builds this from the beginning with 2 × 2 tables.

Now the doubling. For n = 10 = 8 + 2, I need two of the squares:

```mermaid title="n = 10 is 1010 in binary: use the tables for 2 and 8 steps"
flowchart LR
    A["1 step: bit 0, skip"] -->|"square"| B["2 steps: bit 1, use"]
    B -->|"square"| C["4 steps: bit 0, skip"]
    C -->|"square"| D["8 steps: bit 1, use"]
    B --> R["result: 2 + 8 = 10 steps"]
    D --> R
```

Notice that four tables replace ten steps. For 10^18, it is 60 tables instead of 10^18 steps.

#### Algorithm

1. `square` = the table for one step. `result` = the table for no step, with ones on the diagonal (this is called the **identity matrix**: every number stays as it is).
2. While n > 0: if the last bit of n is 1, multiply `result` by `square`. Then multiply `square` by itself, and halve n.
3. The six start numbers are 1, 0, 0, 0, 0, 0. So the new first number is the entry `result[0][0]`. Print it.

#### Why it is correct

**One step:** the first row computes the new count by the rule of the last throw, and the other rows copy. So applying the table T to the six counts for s − 1 gives the six counts for s.

**Many steps:** T · T is the table for two steps, as shown above. In the same way, the product of the tables for p steps and q steps is the table for p + q steps.

**Invariant of the loop:** the steps in `result`, plus (the current n) times (the steps in `square`), is always the original n. At the start it is 0 + n · 1. If n is odd, one `square` goes over to `result`. Then the steps of `square` double while n is halved, so the product stays the same. At the end n = 0, and `result` contains exactly the original number of steps.

**The last line:** the first new number is row 0 times the start numbers, which is `result[0][0]` · 1 plus five times something · 0.

**No overflow:** an entry is a sum of six products. Each factor is at most 10^9 + 6, so the sum is at most 6 · (10^9 + 6)², about 6 · 10^18. A `long` holds up to about 9.22 · 10^18. One remainder at the end of the sum is enough. With ten products it would be too large.

**The 30-second version to say to the interviewer:**

> "The count for s is the sum of the last six counts, by looking at the last throw. So six numbers are enough to go on, and one step is a fixed 6 × 6 matrix. Doing steps one after the other is multiplying matrices. I compute the n-th power by repeated squaring: about 60 squarings with 216 multiplications each. The start is 1, 0, 0, 0, 0, 0, so the answer is the upper left entry."

#### Dry run

n = 10. The table shows the first row of `square`, and the first column of `result`. This column is what the start 1, 0, 0, 0, 0, 0 has become, so you can compare it with Approach 2.

| n in the loop | Last bit | `square`: steps | First row of `square` | First column of `result` after the round |
|---|---|---|---|---|
| 10 | 0 | 1 | 1, 1, 1, 1, 1, 1 | 1, 0, 0, 0, 0, 0 (no step) |
| 5 | 1 | 2 | 2, 2, 2, 2, 2, 1 | 2, 1, 1, 0, 0, 0 (the sums 2, 1, 0, …) |
| 2 | 0 | 4 | 8, 8, 8, 7, 6, 4 | 2, 1, 1, 0, 0, 0 |
| 1 | 1 | 8 | 125, 123, 119, 111, 95, 63 | 492, 248, 125, 63, 32, 16 |

The last row holds the same six numbers as step 10 of Approach 2. The upper left entries of `square` are the counts for the sums 1, 2, 4 and 8: 1, 2, 8, 125.

Let me check one entry by hand. The first row of the table for two steps is the row 1, 1, 1, 1, 1, 1 times the one-step table. Column 0 has the entries 1, 1, 0, 0, 0, 0, which gives 2. The last column has 1, 0, 0, 0, 0, 0, which gives 1.

#### Java code

```java title="Approach 3: powers of the step matrix (recommended)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;

public class Main {
    static final long MOD = 1_000_000_007;
    static final int SIZE = 6;

    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        long n = Long.parseLong(in.readLine().trim());

        long[][] square = new long[SIZE][SIZE];             // the table for one step
        for (int i = 0; i < SIZE; i++) square[0][i] = 1;    // new value = sum of the last six
        for (int i = 1; i < SIZE; i++) square[i][i - 1] = 1;    // all others move one place
        long[][] result = new long[SIZE][SIZE];             // the table for no step
        for (int i = 0; i < SIZE; i++) result[i][i] = 1;

        while (n > 0) {
            if ((n & 1) == 1) result = multiply(result, square);
            square = multiply(square, square);
            n >>= 1;
        }
        System.out.println(result[0][0]);                   // the start is 1, 0, 0, 0, 0, 0
    }

    static long[][] multiply(long[][] x, long[][] y) {
        long[][] z = new long[SIZE][SIZE];
        for (int r = 0; r < SIZE; r++) {
            for (int c = 0; c < SIZE; c++) {
                long sum = 0;                               // six products, below 6.1 * 10^18
                for (int i = 0; i < SIZE; i++) sum += x[r][i] * y[i][c];
                z[r][c] = sum % MOD;
            }
        }
        return z;
    }
}
```

There is one number of input and one of output, so the speed of reading plays no role here. I use a `BufferedReader` out of habit.

#### Time complexity

**O(6³ · log n)**. One product of matrices has 36 entries with six multiplications each, which is 216. There is one squaring per bit of n and one more product per one bit. For n = 10^18, with 60 bits and 24 ones, these are 84 products of matrices and 18,144 multiplications, counted in a run. Up to 10^18 there are at most 119 products, for example for 864,691,128,455,135,231. The time limit is no problem.

#### Space complexity

**O(6²)**: a few tables with 36 numbers.

#### The bridge to the next approach

> "For this problem I'm done. The cost 6³ comes from the matrix. With a die with 100 or 1,000 sides, that would be the bottleneck. The matrix is almost only zeros and ones, so it holds much less information than its size suggests. The question is whether I can work with six numbers instead of 36."

### Alternative: Powers of x with the rule for x^6

#### What I say out loud

> "Each count is a sum of earlier counts. So ways(n) can be written with only ways(0) to ways(5), if I know how often each one goes in. These six factors are what I compute, also by doubling. It's the same arithmetic as with polynomials where x^6 may be replaced by x^5 + x^4 + x^3 + x^2 + x + 1."

#### Intuition

Write x^s as a name for "the count for the sum s". The rule of the last throw then says:

```text
ways(6) = ways(5) + ways(4) + ways(3) + ways(2) + ways(1) + ways(0)
 x^6    =  x^5    +  x^4    +  x^3    +  x^2    +  x      +  1
```

It also holds one place higher: x^7 = x^6 + x^5 + … + x. So any power can be replaced by lower ones, until only x^0 to x^5 are left. For example, x^7 becomes 2x^5 + 2x^4 + 2x^3 + 2x^2 + 2x + 1, and indeed ways(7) = 2 · 16 + 2 · 8 + 2 · 4 + 2 · 2 + 2 · 1 + 1 = 63.

And powers can be doubled: x^10 is x^5 times x^5. This method is often called **Kitamasa's method**.

#### Algorithm

1. Start with x^0, stored as the six factors 1, 0, 0, 0, 0, 0.
2. Go through the bits of n from the highest to the lowest. Square the current power. If the bit is 1, multiply it by x.
3. After each of these, replace all powers from x^6 on. In a square, start with the highest one, x^10.
4. Multiply the six factors with ways(0) to ways(5), which are 1, 1, 2, 4, 8, 16. Print the sum.

#### Why it is correct

Take any polynomial and put the count for the sum s in the place of each x^s. This gives a number, the value of the polynomial. A replacement removes a term w · x^d and adds w · x^(d−1) + … + w · x^(d−6). The value doesn't change, because the count for d is the sum of the six counts before it. This needs d ≥ 6, which is true for all powers that are replaced.

The program starts with x^0 and builds x^n: if the bits read so far have the value e, the power is x^e. The next bit makes it 2e or 2e + 1. Between these steps, replaced and original polynomials differ by multiples of x^6 − x^5 − … − 1. Multiplying such a difference by another polynomial gives again such a multiple, and its value is 0. So replacing early is allowed. At the end, the value of the short polynomial is ways(n).

#### Dry run

n = 10, in binary 1010. The factors are in the order x^0 to x^5.

| Bit | After squaring | After times x | Stands for |
|---|---|---|---|
| 1 | 1, 0, 0, 0, 0, 0 | 0, 1, 0, 0, 0, 0 | x^1 |
| 0 | 0, 0, 1, 0, 0, 0 | | x^2 |
| 1 | 0, 0, 0, 0, 1, 0 | 0, 0, 0, 0, 0, 1 | x^5 |
| 0 | 8, 12, 14, 15, 16, 16 | | x^10 |

Then 8 · 1 + 12 · 1 + 14 · 2 + 15 · 4 + 16 · 8 + 16 · 16 = 492.

#### Java code

```java title="Alternative: powers of x with the rule for x^6"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;

public class Main {
    static final long MOD = 1_000_000_007;
    static final int SIZE = 6;

    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        long n = Long.parseLong(in.readLine().trim());

        long[] power = {1, 0, 0, 0, 0, 0};                  // x^0; power[i] belongs to x^i
        for (int bit = 63 - Long.numberOfLeadingZeros(n); bit >= 0; bit--) {
            power = square(power);                          // x^e becomes x^(2e)
            if ((n >> bit & 1) == 1) power = timesX(power); // and x^(2e + 1)
        }

        long[] ways = {1, 1, 2, 4, 8, 16};                  // ways(0) to ways(5)
        long answer = 0;
        for (int i = 0; i < SIZE; i++) answer += power[i] * ways[i];
        System.out.println(answer % MOD);
    }

    static long[] square(long[] p) {
        long[] wide = new long[2 * SIZE - 1];
        for (int i = 0; i < SIZE; i++) {
            for (int j = 0; j < SIZE; j++) wide[i + j] = (wide[i + j] + p[i] * p[j]) % MOD;
        }
        for (int d = 2 * SIZE - 2; d >= SIZE; d--) {        // x^d = x^(d-1) + ... + x^(d-6)
            for (int back = 1; back <= SIZE; back++) wide[d - back] = (wide[d - back] + wide[d]) % MOD;
        }
        return java.util.Arrays.copyOf(wide, SIZE);
    }

    static long[] timesX(long[] p) {
        long top = p[SIZE - 1];                             // becomes x^6 = x^5 + ... + 1
        long[] q = new long[SIZE];
        for (int i = 0; i < SIZE; i++) q[i] = ((i > 0 ? p[i - 1] : 0) + top) % MOD;
        return q;
    }
}
```

#### Time complexity

**O(6² · log n)**: a squaring takes 36 multiplications, and the replacement 30 additions. For n = 10^18 the squarings need 2,160 multiplications, instead of 18,144 with matrices. For this problem, both are far below a millisecond of pure arithmetic, so the gain only counts for a die with many sides.

#### Space complexity

**O(6)**: arrays with at most 11 numbers.

## 5. Comparison table

n = the wanted sum, f = the number of sides of the die (6 here). No approach depends on chance, so both time columns are the same.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Every last throw | O(2^n) | O(2^n) | O(n) |
| 2. Loop with six counts | O(f · n) | O(f · n) | O(f) |
| 3. Matrix powers | O(f³ · log n) | O(f³ · log n) | O(f²) |
| Alternative: powers of x | O(f² · log n) | O(f² · log n) | O(f) |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Every last throw | Shows the counting rule directly | Repeats the same sums | To explain the rule, never for real |
| 2. Loop with six counts | Very short, gives all counts on the way | n steps | For n up to about 10^7, or if all counts are needed |
| 3. Matrix powers | Standard code, works for every fixed linear rule | f³ per product | The answer in an interview |
| Alternative: powers of x | Fewer steps, less memory | Harder to explain and to prove | For a die with hundreds of sides |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 3. Say the loop with six numbers first, because the matrix is read off from it.

**Is it optimal?** About 18,000 multiplications for the largest n are far below the limit. The alternative needs fewer. Any method that starts with small numbers and only adds, multiplies and doubles needs a number of rounds in the order of log n, but I don't claim a proof for a lower bound of the problem.

**When another one is better in practice:** if many sums up to 10^6 are asked, the loop computes all of them once. For a single huge n, use the matrix.

**Where to stop:** after Approach 3. Mention the alternative in one sentence: "with f sides I could get f² instead of f³ by working with polynomials."

## 7. Interview script: code it and test it

### What I say while coding

> "I read n as a `long`. 10^18 doesn't fit into an `int`."

> "The table for one step: ones in row 0, and in row i a one at column i − 1. The result starts as the identity matrix, so 'no step'."

> "Now the usual loop over the bits: multiply if the last bit is one, square, shift. I use the square before I square it again."

> "In the product, six numbers below 1.0000001 · 10^18 are added. That's about 6 · 10^18 and fits into a `long`. So one remainder per entry is enough."

> "The start is 1 for the sum 0 and 0 for negative sums. So I only need the entry in the corner."

### Testing out loud

**A normal case, n = 8 (Example 1):** in binary it is 1000. The first three rounds only square. The upper left entry goes 1, 2, 8, 125. In the last round, `result` becomes this table. It prints `125`. Correct.

**n = 1:** one round, `result` is the one-step table with 1 in the corner. It prints `1`. Correct.

**n = 6:** 110 in binary. `result` takes the table for 2 steps, so its corner is 2. Then it takes the table for 4 steps, and the corner is 32. It prints `32`. Correct: up to 6, each cut between two ones may exist or not, and 2^5 = 32.

**n = 7:** 111 in binary. The corner of `result` goes 1, 4, 63, for the sums 1, 3 and 7. It prints `63`. Correct: 64 minus the one throw of 7.

**n = 32:** the real count is 1,721,441,096. The program prints `721441089`, which is 1,000,000,007 less. Correct.

**n = 2601346770:** the program prints `0`. The real count is not zero, but a multiple of 10^9 + 7. This agrees with the official test.

**n = 10^18:** the program prints `106021903`. I can't check this by hand. The polynomial method of the alternative gives the same number.

**Official tests:** Approach 3, the alternative and the skeleton pass all 12 CSES tests stored with this site. The first two approaches pass the ten tests with n ≤ 10. The two others have n above 2 · 10^9, and there the recursion overflows the stack and the loop needs too long. I also compared the fast programs with a third method on 500 random sums up to 10^18.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 3 min | Order counts, any number of throws, n up to 10^18 |
| The rule | 5 min | Last throw, small values, 63 instead of 64 |
| Loop | 5 min | Six numbers, n steps, too slow |
| Matrix | 10 min | The table for one step, why products mean "one after the other" |
| Code | 8 min | Building the table, power loop, product |
| Test | 5 min | n = 7 and n = 8, overflow bound |
| Challenges and follow-ups | 8 min | Other dice, start values, polynomial method |
| Reserve | 1 min | |

**Where the time should go:** into the sentence why a product of matrices means "one step after the other". Many candidates know the code but can't explain this.

**If you get stuck:**

1. Write the loop. Then list the variables that survive from one round to the next. These are your vector.
2. If the 6 × 6 table confuses you, use a die with only the sides 1 and 2. Then the table is 2 × 2, and the counts are Fibonacci numbers.
3. If you forget the power loop, write it for normal numbers first, as in [[cses-exponentiation|Exponentiation]]. Then replace the product by the product of matrices.

## 9. Interviewer challenges

### About the matrix

#### How do you find the matrix for such a rule?

**What they are testing:** whether you can do it for a new problem, or learned one matrix by heart.

**How to reason:** go through the new numbers one by one and say how each is made from the old ones.

**What I say:** "I write the numbers that I keep in a column, before and after a step. Each new number gives one row. The new count is the sum of all six, so its row is all ones. The other new numbers are copies, so their rows have a single one. I need as many numbers as the rule looks back, here six."

**Nuance:** each new number must be a sum of old numbers times fixed factors. A rule with a product of two counts, or with a factor that depends on s, doesn't give one fixed matrix.

#### Matrix products can't be swapped in general. Is your order of multiplication right?

**What they are testing:** whether you know which law you use.

**How to reason:** which matrices are multiplied here?

**What I say:** "In general A · B and B · A are different. Here both factors are powers of the same matrix. Two steps and then eight steps is the same as eight steps and then two. So the order doesn't matter. What I do need is that brackets don't matter, and this is true for all matrix products."

**Nuance:** as soon as two different matrices appear, for example with a special step every seventh throw, the order must follow the time.

### About the numbers

#### Why is one remainder per entry enough?

**What they are testing:** whether you compute bounds.

**How to reason:** the largest factor, the number of products, the limit of a `long`.

**What I say:** "All entries are at most 10^9 + 6. A product is at most about 1.00000001 · 10^18. I add six of them, which is about 6 · 10^18, and a `long` holds 9.22 · 10^18. So nothing overflows before the remainder."

**Nuance:** nine products still fit, ten don't. For a die with ten or more sides, take a remainder in between.

#### Why don't you use a closed formula?

**What they are testing:** whether you know the limits of floating-point numbers.

**How to reason:** a rule like this has a formula with powers of the solutions of x^6 = x^5 + … + 1. What are these numbers?

**What I say:** "The count grows by a factor of about 1.98 per step, but this factor isn't a whole number. With `double`, I'd have about 16 correct digits, and I need the last digits of a number with more than 10^17 digits. So the formula doesn't help for the remainder."

**Nuance:** it does help for the size: the count for n is roughly a constant times 1.98^n.

## 10. Follow-up questions the interviewer might ask

**"The die has f sides instead of 6."**
The matrix is f × f, with the same shape. O(f³ · log n) time and O(f²) space. For f = 1,000 that is 10^9 multiplications per product, too many. Then use the alternative with O(f² · log n) time and O(f) space.

**"The numbers on the die are 2, 3 and 7."**
The first row gets a 1 only at the places 2, 3 and 7, and the matrix is 7 × 7. Two sides with the same number give an entry 2. O(7³ · log n) time.

**"Count the ways with a sum of at most n."**
Add a seventh number: the total of all counts so far. Its row adds the old total and the six numbers of the new count. O(7³ · log n) time.

**"You may throw at most t times."**
Now the number of throws belongs to the state. The loop costs O(n · t) time and O(t) space per remembered sum. For huge n and small t, use inclusion and exclusion for each exact number of throws: choose which throws are larger than 6 and count the rest with binomial coefficients. If each binomial coefficient is computed as a product of at most t factors, that is O(t²) per number of throws, for t below the modulus. See [[cses-binomial-coefficients|Binomial Coefficients]].

**"There are 10^5 questions with different n."**
Compute the 60 squares once. For each question, multiply only a row of six numbers by the squares that belong to the one bits: 36 multiplications each, so at most about 2,200 per question. O(6² · log n) per question and O(6² · log n) space for the squares.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Stopping at "it is 2^(n−1)".** This is true up to n = 6. For n = 7 it gives 64 instead of 63.
- **Counting ways without their order.** If the loop over the six sides is outside and the loop over the sums inside, 1 + 2 and 2 + 1 are one way. For n = 8 this gives `20` instead of 125 (verified).
- **Setting the count for the sum 0 to 0.** Then every sum of six numbers is 0, and the program always prints `0` (verified).
- **Taking 0 as the sign for "not computed yet".** In a solution that stores results, 0 can be a real answer, as n = 2601346770 shows. Use −1.

### Implementation mistakes

> [!MISTAKE] Squaring before the bit is used
> If `square` is squared first and then multiplied into `result`, the program computes the count for 2n. For n = 8 it prints `29970`, and for n = 10 it prints `463968`, which is the answer for 20 (verified).

- **Reading n as an `int`.** For n = 10^18, `Integer.parseInt` throws a `NumberFormatException` (verified).
- **Starting `result` with zeros.** Then every product is zero, and the program prints `0` for every n (verified).
- **Printing the sum of the first row.** The start vector is 1, 0, 0, 0, 0, 0 and not all ones. For n = 8 this prints `636` (verified).
- **Forgetting the remainder in the product.** n = 8 is still right. n = 32 gives `1721441096`, which is not reduced, and n = 10^18 gives a number that has overflowed many times (verified).
- **Writing the ones on the diagonal instead of below it.** Then nothing moves, and the program prints `1` for n = 8 (verified).
- **In the alternative: replacing the lowest power first.** x^6 must come after x^10 to x^7, because these add to it. Going upwards, n = 10 gives `24` instead of 492 (verified).

## 12. Pattern recognition

**The pattern:** a rule computes the next value from a fixed number of earlier values, always in the same way, and n is huge. Write one step as a matrix and compute its power by squaring. This is called **matrix exponentiation**.

**Signals in the problem statement:**

- n up to 10^18, but only one number to print.
- A dynamic programming solution with a small state that doesn't depend on n.
- "Print the answer modulo 10^9 + 7".
- The same choices in every step.

**Related problems in this list:**

- [[cses-dice-combinations|Dice Combinations]]: the same count for n up to 10^6, where the loop is enough.
- [[cses-fibonacci-numbers|Fibonacci Numbers]]: the smallest case, with a 2 × 2 matrix built from zero.
- [[nc-n-th-tribonacci-number|N-th Tribonacci Number]]: a rule with three earlier values.
- [[cses-graph-paths-i|Graph Paths I]]: the matrix is a graph there, and its powers count paths.
- [[cses-counting-lcm-arrays|Counting LCM Arrays]]: a small matrix hidden in a counting problem.

**Takeaway:** if the step never changes, don't walk. Turn the step into a table and double it.

## 13. 60-second revision card

**Key insight:** the count for s is the sum of the six counts before it. Six numbers and one fixed step: the step is a 6 × 6 matrix, and n steps are its n-th power.

**Invariant:** steps in `result` + n · steps in `square` = the original n.

**Complexity:** O(6³ · log n) time, O(6²) space.

**Code skeleton:**

```java title="Throwing Dice with matrix powers"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;

public class Main {
    static final long MOD = 1_000_000_007;

    public static void main(String[] args) throws IOException {
        long n = Long.parseLong(new BufferedReader(new InputStreamReader(System.in)).readLine().trim());
        long[][] square = new long[6][6], result = new long[6][6];
        for (int i = 0; i < 6; i++) {
            result[i][i] = 1;                               // no step
            square[0][i] = 1;                               // one step: sum of six ...
            if (i > 0) square[i][i - 1] = 1;                // ... and move the others
        }
        for (; n > 0; n >>= 1) {
            if ((n & 1) == 1) result = multiply(result, square);
            square = multiply(square, square);
        }
        System.out.println(result[0][0]);
    }

    static long[][] multiply(long[][] x, long[][] y) {
        long[][] z = new long[6][6];
        for (int r = 0; r < 6; r++) {
            for (int c = 0; c < 6; c++) {
                for (int i = 0; i < 6; i++) z[r][c] += x[r][i] * y[i][c];
                z[r][c] %= MOD;
            }
        }
        return z;
    }
}
```

**Main traps:**

- Read n as a `long`.
- One way for the sum 0, no way for negative sums.
- Use the current square before you square it.
- Six products fit into a `long`, ten don't.

**What to say in one breath:** "By the last throw, each count is the sum of the six counts before it. One step turns six numbers into six numbers, always in the same way, so it is a matrix: ones in the first row, and ones below the diagonal to move the others. The n-th power by repeated squaring takes about 60 rounds. The start is one way for the sum zero, so the answer is the upper left entry."
