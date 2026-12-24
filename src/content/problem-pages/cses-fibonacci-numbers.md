---
problemId: cses-fibonacci-numbers
title: Fibonacci Numbers
source: cses
sourceUrl: https://cses.fi/problemset/task/1722
difficulty: medium
patterns: [mathematics, matrix-exponentiation, divide-and-conquer, dynamic-programming]
relatedLessons: [a11-1d-dp, a11-memoization, a2-matrix, a13-powers-of-two, a1-recursion]
companies: []
timeToSolve: 30
---

## 1. Problem restatement

The Fibonacci numbers start with F(0) = 0 and F(1) = 1. Every later number is the sum of the two numbers before it. So the sequence begins 0, 1, 1, 2, 3, 5, 8, 13, 21, 34, 55. You get one number n. Print F(n) modulo 10^9 + 7, which is the remainder after dividing by 10^9 + 7.

**Example 1** (the CSES example)

- Input: `10`
- Output: `55`
- Why: F(8) = 21 and F(9) = 34, and 21 + 34 = 55.

**Example 2** (an extra example)

- Input: `50`
- Output: `586268941`
- Why: F(50) = 12586269025. This is 12 · 1000000007 + 586268941.

**What the problem statement guarantees**

- 0 ≤ n ≤ 10^18.
- Time limit: 1 second (memory limit 512 MB).

## 2. Practice first: try it before reading on

If you have not solved this yet, stop here and try. The rule is short, and a program for small n takes two minutes. Look closely at the limit for n.

**How to practise**

1. Set a timer for 30 minutes and talk out loud.
2. Write a program for small n. How long would it run for n = 10^18?
3. Write down F(9), F(10), F(11) and also F(18), F(19), F(20). Can you make the larger ones from the smaller ones, without the numbers between them?
4. Think about how you would read n in your language.
5. Test with n = 0, 1, 2, 10 and 50.

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> One step turns the pair (F(k + 1), F(k)) into the pair (F(k + 2), F(k + 1)). The same step is done n times. If you knew one rule that does two steps at once, how would you get a rule for four steps?

> [!HINT] Hint 2: the kind of tool you need
> The step is a small table of four numbers, a 2 × 2 matrix. Doing one step after another means multiplying the matrices. And powers can be computed by repeated squaring, for matrices as well as for numbers.

> [!HINT] Hint 3: almost the whole plan
> Take M = [[1, 1], [1, 0]]. Its n-th power is [[F(n + 1), F(n)], [F(n), F(n − 1)]]. Start with `result` = [[1, 0], [0, 1]] and `square` = M. While n > 0: if n is odd, multiply `result` by `square`; then square `square` and halve n. Take remainders in every cell. The answer is `result[1][0]`. Read n as a `long`.

**Check yourself before revealing the walkthrough**

- [ ] n = 10 gives 55, and n = 50 gives 586268941
- [ ] n = 0 gives 0, n = 1 gives 1 and n = 2 gives 1
- [ ] I can say what each of the four cells means
- [ ] I can say how many matrix products n = 10^18 needs
- [ ] I can say why n must not pass through a `double`

## 3. Interview script: understand the problem (≈2 min)

**Me:** The sequence starts with F(0) = 0 and F(1) = 1, and I print F(n) modulo 10^9 + 7. How large is n?

**Interviewer:** Up to 10^18.

**Me:** Then I can't walk through all numbers. At 10^8 steps per second, 10^18 steps take more than 300 years. So I must jump.

**Interviewer:** What could a jump look like?

**Me:** Let me look at what one step needs. It only needs the last two numbers. I write the pairs down, larger number first.

```text
k              0       1       2       3       4       5
(F(k+1),F(k)) (1,0)   (1,1)   (2,1)   (3,2)   (5,3)   (8,5)
                  step    step    step    step    step
```

**Me:** From (x, y) to (x + y, x), always the same step. Two steps lead from (x, y) to (2x + y, x + y). Let me check: (2, 1) becomes (5, 3). That's right. So two steps are again a fixed rule. If I can combine rules, I can double the length of the jump each time.

**Interviewer:** That sounds good. Do the remainders cause any trouble?

**Me:** No. There are only additions and multiplications, and those work with remainders.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| n ≤ 10^18 | A loop over n is impossible. About log₂ n ≈ 60 rounds are fine. |
| n ≤ 10^18 | n needs a `long`, and it must be read exactly. |
| n ≥ 0 | n = 0 is allowed, and the answer is 0. |
| Time limit 1 s | One single question, so 60 rounds cost nothing worth mentioning. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| The sequence starts with F(0) = 0 | n = 10 gives 55. With another start, the answer would be the neighbour 34 or 89. |
| The output is the remainder, from 0 to 10^9 + 6 | Remainders are taken after each step. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| The input is one line with one number | I read the line and turn it into a `long`. |
| There is only one question | I don't need to prepare tables for many values of n. |

### Edge cases I will keep in mind

- n = 0, n = 1 and n = 2.
- n = 45, the first value where F(n) is larger than 10^9 + 7.
- The largest n, 10^18.
- A large n that a `double` can't hold, such as 2^53 + 1.

## 4. Think out loud: from first idea to best solution

> "The definition is a recursion, but it computes the same values again and again. A loop with two variables computes each value once. It still does one step at a time, and 10^18 steps are too many. But every step is the same rule. If I write the rule as a matrix, I can square it. So I double the length of the jump, and I need only about 60 rounds."

### Approach 1: Recursion from the definition (too slow)

#### What I say out loud

> "I write the definition as a function. For n = 0 and n = 1 it returns n. Otherwise it calls itself for n − 2 and n − 1. It's right, but it computes the same values many times."

#### Intuition

This is the statement, word for word. Look at the calls for n = 4.

```mermaid title="All calls for F(4), with the returned values"
flowchart TD
    A["F(4) = 3"] --> B["F(2) = 1"]
    A --> C["F(3) = 2"]
    B --> D["F(0) = 0"]
    B --> E["F(1) = 1"]
    C --> F["F(1) = 1"]
    C --> G["F(2) = 1"]
    G --> H["F(0) = 0"]
    G --> I["F(1) = 1"]
```

Notice that F(2) appears twice, with everything below it. F(1) appears three times. For larger n this gets out of hand.

#### Algorithm

1. If n ≤ 1, return n.
2. Otherwise return F(n − 2) + F(n − 1), modulo 10^9 + 7.

#### Why it is correct

It is correct by inspection, since it follows the definition. The arguments get smaller with each call, so every chain of calls ends at 0 or 1. The remainder of a sum doesn't change if the summands are replaced by their remainders; the reason is on the page [[cses-exponentiation|Exponentiation]].

#### Dry run

n = 4. The rows are in the order in which the calls return.

| Returning call | Computed from | Value |
|---|---|---|
| F(0) | start value | 0 |
| F(1) | start value | 1 |
| F(2) | 0 + 1 | 1 |
| F(1) | start value | 1 |
| F(0) | start value | 0 |
| F(1) | start value | 1 |
| F(2) | 0 + 1 (again) | 1 |
| F(3) | 1 + 1 | 2 |
| F(4) | 1 + 2 | 3 |

Nine calls for F(4). For n = 10 I counted 177 calls.

#### Java code

```java title="Approach 1: recursion from the definition (only for small n)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;

public class Main {
    static final long MOD = 1_000_000_007;

    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        long n = Long.parseLong(in.readLine().trim());
        System.out.println(fibonacci(n));
    }

    /** The definition, word for word. */
    static long fibonacci(long n) {
        return n <= 1 ? n : twoCalls(n);
    }

    static long twoCalls(long n) {
        return (fibonacci(n - 2) + fibonacci(n - 1)) % MOD;
    }
}
```

#### Time complexity

**O(F(n))**, which grows like 1.618^n. The number of calls is 2 · F(n + 1) − 1. I counted 2,692,537 calls for n = 30 and 331,160,281 calls for n = 40. Adding ten to n multiplies the work by about 123.

#### Space complexity

**O(n)** for the call stack: the chain n, n − 1, n − 2, … is n calls deep.

#### The bridge to the next approach

> "The recursion computes F(2) again and again. I could store the values, which is called [[a11-memoization|memoization]]. But when I compute upwards from the start, I see that each value needs only the two before it. So two variables are enough."

### Approach 2: Walk upwards with two variables (too slow)

#### What I say out loud

> "I keep two neighbours, F(i) and F(i + 1). In each round I compute their sum and move one place on. After n rounds, the first variable is F(n). That's n rounds, and n can be 10^18."

#### Intuition

A window of two numbers slides along the sequence.

```text
sequence    0   1   1   2   3   5   8  13  21  34  55
i = 0      [0   1]
i = 1          [1   1]
i = 2              [1   2]
i = 3                  [2   3]
```

Notice that nothing to the left of the window is ever needed again.

#### Algorithm

1. `current = 0`, `next = 1`.
2. Repeat n times: `sum = (current + next) % MOD`, then `current = next` and `next = sum`.
3. Print `current`.

#### Why it is correct

**Invariant:** after i rounds, `current` is F(i) and `next` is F(i + 1), as remainders. It holds at the start for i = 0. A round computes F(i) + F(i + 1) = F(i + 2) and moves both variables on by one. For n = 0 there is no round, and 0 is printed.

#### Dry run

n = 10.

| Round | `sum` | `current` | `next` |
|---|---|---|---|
| start | | 0 | 1 |
| 1 | 1 | 1 | 1 |
| 2 | 2 | 1 | 2 |
| 3 | 3 | 2 | 3 |
| 4 | 5 | 3 | 5 |
| 5 | 8 | 5 | 8 |
| 6 | 13 | 8 | 13 |
| 7 | 21 | 13 | 21 |
| 8 | 34 | 21 | 34 |
| 9 | 55 | 34 | 55 |
| 10 | 89 | 55 | 89 |

#### Java code

```java title="Approach 2: walk upwards with two variables (only for small n)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;

public class Main {
    static final long MOD = 1_000_000_007;

    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        long n = Long.parseLong(in.readLine().trim());
        System.out.println(fibonacci(n));
    }

    static long fibonacci(long n) {
        return walk(n);
    }

    /** Slides a window of two neighbours, F(i) and F(i + 1), from i = 0 to i = n. */
    static long walk(long n) {
        long current = 0, next = 1;
        for (long i = 0; i < n; i++) {
            long sum = (current + next) % MOD;
            current = next;
            next = sum;
        }
        return current;
    }
}
```

#### Time complexity

**O(n)**. For n up to about 10^8 this is fine. One of the official tests has n = 1000000008. For that, the program took 3.4 seconds on one laptop (a single run while other programs were running). For n = 10^18 it would take a billion times as long, so about a hundred years.

#### Space complexity

**O(1)**: three variables.

#### The bridge to the next approach

> "Every round does the same thing: (x, y) becomes (x + y, x). I repeat one fixed step n times. That's like multiplying by the same number n times, and there I could square to double the exponent. So I need a way to write the step down as an object, so that I can multiply the step by itself."

### Approach 3: Powers of a 2 × 2 matrix (recommended)

#### What I say out loud

> "One step turns (x, y) into (x + y, x). Each new number is a sum of multiples of the old ones, so I can write the step as a table of four numbers, a matrix. Multiplying two matrices gives the matrix for doing both steps. Then I use repeated squaring: 1 step, 2 steps, 4 steps, 8 steps. The binary digits of n say which jumps I need. That's 60 rounds at most."

#### Intuition

**A step as a table.** I write down how many times each old number goes into each new number.

```text
                        old x    old y
new x = x + y   :         1        1            M = [ 1 1 ]
new y = x       :         1        0                [ 1 0 ]
```

Such a table is called a **[[a2-matrix|matrix]]**. To apply it, go through a row: multiply each entry by the old number above it, and add up. The first row gives 1 · x + 1 · y.

**Two steps at once.** From (x, y) to (x + y, x) to (2x + y, x + y). As a table that is [2 1; 1 1], where the semicolon separates the rows. The same table comes out of a calculation with M alone. Take a row of the left matrix and a column of the right one, multiply the partners, and add up:

```text
[ 1 1 ]   [ 1 1 ]     [ 1·1 + 1·1   1·1 + 1·0 ]     [ 2 1 ]
[ 1 0 ] · [ 1 0 ]  =  [ 1·1 + 0·1   1·1 + 0·0 ]  =  [ 1 1 ]
```

This is the **matrix product**: "first do the right one, then the left one". Why row times column? A new number is a sum over the numbers in the middle, and each of those is a sum over the old numbers. So for each old number, I add up all ways through the middle.

**What is in the cells?** I apply k steps to the starting pair (F(1), F(0)) = (1, 0). The result is (F(k + 1), F(k)). With x = 1 and y = 0, only the first column counts. So the first column of M^k is F(k + 1) and F(k):

```text
M^1 = [ 1 1 ]     M^2 = [ 2 1 ]     M^4 = [ 5 3 ]     M^8 = [ 34 21 ]
      [ 1 0 ]           [ 1 1 ]           [ 3 2 ]           [ 21 13 ]

M^k = [ F(k+1)  F(k)   ]
      [ F(k)    F(k-1) ]
```

Notice how fast the numbers grow: three squarings lead from F(1) to F(8).

**Which jumps?** n = 10 is 8 + 2, in binary `1010`. So M^10 = M^8 · M^2. This is the loop from [[cses-exponentiation|Exponentiation]], with matrices in place of numbers. There, `result` starts with 1. The matrix that plays this role is [1 0; 0 1]. It turns (x, y) into (x, y), so it changes nothing. It is called the **identity matrix**.

#### Algorithm

1. `result` = [1 0; 0 1], `square` = [1 1; 1 0].
2. While n > 0:
   - if n is odd, `result = result · square`;
   - `square = square · square`;
   - halve n, rounding down.
3. Print `result[1][0]`.

The product takes the remainder modulo 10^9 + 7 in each of the four cells.

#### Why it is correct

**The cells are right.** Claim: for k ≥ 1, M^k has the rows F(k + 1), F(k) and F(k), F(k − 1). For k = 1 these are 1, 1 and 1, 0. Now multiply by M from the right:

```text
[ F(k+1)  F(k)   ]   [ 1 1 ]     [ F(k+1) + F(k)    F(k+1) ]     [ F(k+2)  F(k+1) ]
[ F(k)    F(k-1) ] · [ 1 0 ]  =  [ F(k) + F(k-1)    F(k)   ]  =  [ F(k+1)  F(k)   ]
```

That is the claim for k + 1. So it holds for all k ≥ 1. For n = 0, `result` is still the identity matrix, and its cell `[1][0]` is 0 = F(0).

**Grouping is allowed.** For M^4 = M² · M² I need (X · Y) · Z = X · (Y · Z). For matrices this is true: both sides mean "do Z, then Y, then X". Written out, each cell on both sides is the sum of all products X[r][i] · Y[i][j] · Z[j][c].

**The loop is right.** Invariant: before each round, `result · square^n` is the wanted power, where n is the part that is still left. If n is odd, one factor `square` moves into `result`. Then n is even, and squaring `square` while halving n changes nothing. At n = 0, `result` is the wanted power. In general, X · Y and Y · X can differ for matrices. Here all matrices are powers of the same M, so their order doesn't matter.

**No overflow.** All cells are at most 10^9 + 6. A cell of the product adds two products, so it is at most 2 · (10^9 + 6)², about 2 · 10^18. A `long` holds up to 9.2 · 10^18.

**The 30-second version to say to the interviewer:**

> "The pair of two neighbours moves on by a fixed rule, which I write as the matrix 1 1, 1 0. Multiplying matrices means doing the rules one after the other. So the n-th power of this matrix does n steps, and F(n) is one of its cells. I compute the power by repeated squaring: the binary digits of n say which powers I multiply. That's at most 60 rounds with two products of 2 × 2 matrices, and I take remainders in each cell."

#### Dry run

n = 10, in binary `1010`.

| Round | n before | Lowest bit | `result` | New `square` | Steps in `square` |
|---|---|---|---|---|---|
| start | | | [1 0; 0 1] | [1 1; 1 0] | 1 |
| 1 | 10 (`1010`) | 0 | [1 0; 0 1] | [2 1; 1 1] | 2 |
| 2 | 5 (`101`) | 1 | [2 1; 1 1] | [5 3; 3 2] | 4 |
| 3 | 2 (`10`) | 0 | [2 1; 1 1] | [34 21; 21 13] | 8 |
| 4 | 1 (`1`) | 1 | [89 55; 55 34] | [1597 987; 987 610] | 16 |

The answer is `result[1][0]` = 55. The cells around it are F(11) = 89 and F(9) = 34. In round 4, the cell was computed as 1 · 34 + 1 · 21 = 55, a row of M^2 times a column of M^8.

#### Java code

```java title="Approach 3: powers of a 2 × 2 matrix (recommended)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;

public class Main {
    static final long MOD = 1_000_000_007;

    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        long n = Long.parseLong(in.readLine().trim());
        System.out.println(fibonacci(n));
    }

    static long fibonacci(long n) {
        long[][] result = {{1, 0}, {0, 1}};                 // zero steps: changes nothing
        long[][] square = {{1, 1}, {1, 0}};                 // one step, then 2, 4, 8, ... steps
        while (n > 0) {
            if ((n & 1) == 1) result = multiply(result, square);
            square = multiply(square, square);
            n >>= 1;
        }
        return result[1][0];                                // F(n)
    }

    /** Row times column, modulo MOD. */
    static long[][] multiply(long[][] x, long[][] y) {
        long[][] z = new long[2][2];
        for (int r = 0; r < 2; r++) {
            for (int c = 0; c < 2; c++) {
                z[r][c] = (x[r][0] * y[0][c] + x[r][1] * y[1][c]) % MOD;
            }
        }
        return z;
    }
}
```

`Long.parseLong` reads all digits exactly. The usual `StreamTokenizer` works with `double` and would round a large n.

#### Time complexity

**O(log n)**. There is one round per binary digit of n, with one matrix product for the square and one more for each 1. A product of two 2 × 2 matrices has 8 multiplications and 4 remainders.

- For n = 10^18 I counted 84 matrix products: 60 digits, and 24 of them are 1.
- The worst n up to 10^18 has 59 ones among 60 digits. That makes 119 products, so 952 multiplications.

This is far below any limit. For a matrix with d rows, the time is O(d³ · log n).

#### Space complexity

**O(1)**: a few 2 × 2 matrices.

#### The bridge to the next approach

> "The time is fine. But I notice that the matrix stores F(k) twice, and F(k − 1) follows from the other two. So each product computes more than it needs. If I multiply M^k by itself on paper, I can read off formulas for F(2k) and F(2k + 1), and leave out the matrix."

### Alternative: Fast doubling

#### What I say out loud

> "I keep only F(k) and F(k + 1). Two formulas give me F(2k) and F(2k + 1). I read the binary digits of n from the left. For each digit I double k, and for a 1 I also move one step on. At the end k is n."

#### Intuition

I write f = F(k) and g = F(k + 1). Then F(k − 1) = g − f, and I square the matrix by hand:

```text
[ g   f   ]   [ g   f   ]     first cell    F(2k+1) = g·g + f·f
[ f   g-f ] · [ f   g-f ]     below it      F(2k)   = f·g + (g-f)·f
                                                    = f · (2g - f)
```

The digits of n from the left build up n: each digit doubles the number so far, and a 1 adds one.

```mermaid title="How k grows to 10 (binary 1010), read from the left"
flowchart LR
    A["k = 0"] -->|"digit 1: 2k + 1"| B["k = 1"]
    B -->|"digit 0: 2k"| C["k = 2"]
    C -->|"digit 1: 2k + 1"| D["k = 5"]
    D -->|"digit 0: 2k"| E["k = 10"]
```

Notice that this order is the opposite of Approach 3. Reading from the right would not work here, because k has to be the front part of n.

#### Algorithm

1. f = 0, g = 1. These are F(0) and F(1).
2. For each binary digit of n, from the highest to the lowest:
   - `even = f · (2g − f)` and `odd = f · f + g · g`, modulo 10^9 + 7;
   - digit 0: f = `even`, g = `odd`;
   - digit 1: f = `odd`, g = `even + odd`.
3. Print f.

`Long.highestOneBit(n)` gives the value of the highest 1 in the binary form of n. For n = 0 it is 0, so the loop doesn't start.

#### Why it is correct

**The formulas** come from M^(2k) = M^k · M^k, as shown above. For k = 0, they give F(0) = 0 · (2 − 0) = 0 and F(1) = 0 + 1 = 1, which is right too.

**Invariant:** after some digits, k is the number formed by these digits, f = F(k) and g = F(k + 1). A digit 0 turns k into 2k, and the new pair is F(2k), F(2k + 1). A digit 1 turns k into 2k + 1. The new pair is F(2k + 1) and F(2k + 2) = F(2k) + F(2k + 1). After the last digit, k = n.

**The minus sign:** with remainders, 2g − f can be negative. In Java, `%` would then give a negative remainder. So I add 10^9 + 7 before I take the remainder.

#### Dry run

n = 10, in binary `1010`.

| Digit | `even` = F(2k) | `odd` = F(2k + 1) | New k | f | g |
|---|---|---|---|---|---|
| start | | | 0 | 0 | 1 |
| 1 | 0 | 1 | 1 | 1 | 1 |
| 0 | 1 | 2 | 2 | 1 | 2 |
| 1 | 3 | 5 | 5 | 5 | 8 |
| 0 | 55 | 89 | 10 | 55 | 89 |

In the last row, 5 · (2 · 8 − 5) = 55 and 5² + 8² = 89.

#### Java code

```java title="Alternative: fast doubling"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;

public class Main {
    static final long MOD = 1_000_000_007;

    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        long n = Long.parseLong(in.readLine().trim());
        System.out.println(fibonacci(n));
    }

    static long fibonacci(long n) {
        long f = 0, g = 1;                                  // F(k) and F(k + 1) for k = 0
        for (long bit = Long.highestOneBit(n); bit > 0; bit >>= 1) {
            long even = f * ((2 * g - f + MOD) % MOD) % MOD;    // F(2k)
            long odd = (f * f + g * g) % MOD;                   // F(2k + 1)
            if ((n & bit) == 0) {
                f = even;                                   // k becomes 2k
                g = odd;
            } else {
                f = odd;                                    // k becomes 2k + 1
                g = (even + odd) % MOD;
            }
        }
        return f;
    }
}
```

#### Time complexity

**O(log n)**: one round per binary digit, at most 60, with three products of two remainders each. That is 180 such products at most, against 952 multiplications with the matrix. For a single question, nobody will notice the difference. It matters for very many questions, or for exact results with thousands of digits.

#### Space complexity

**O(1)**.

## 5. Comparison table

n is the index from the input. Nothing here depends on chance, so expected and worst case are the same.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Recursion from the definition (too slow) | O(1.618^n) | O(1.618^n) | O(n) call stack |
| 2. Two variables (too slow) | O(n) | O(n) | O(1) |
| 3. Powers of a 2 × 2 matrix | O(log n) | O(log n) | O(1) |
| Alternative: fast doubling | O(log n) | O(log n) | O(1) |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Recursion from the definition (too slow) | It is the definition | Useless above n ≈ 45 | To start the conversation |
| 2. Two variables (too slow) | Four lines, no idea needed | 10^18 rounds | If n is at most about 10^8 |
| 3. Powers of a 2 × 2 matrix | Works for every rule of this kind, with a larger matrix | You have to explain matrices | The answer |
| Alternative: fast doubling | Shortest and fastest | Two formulas that hold only for this sequence | If you know the formulas or can derive them quickly |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 3. You can derive it from the step (x, y) → (x + y, x), and nothing has to be learned by heart. It also survives the usual follow-up, a different rule.

**Is it optimal?** In practice, yes: about 60 rounds. Reading n takes one step per decimal digit, and that is also O(log n).

**When another one is better in practice:** for n below about 10^8, the loop with two variables is enough, and everybody understands it.

**Where to stop:** after Approach 3. Mention that the matrix stores more than it needs. Derive the doubling formulas only if there is time.

## 7. Interview script: code it and test it

### What I say while coding

> "I read n with `Long.parseLong`, since it can have 19 digits."

> "`result` starts as the identity matrix. That's the 1 of the matrices."

> "`multiply` makes a new matrix. If I wrote into one of the inputs, I'd destroy numbers that I still need."

> "One remainder per cell is enough. The sum of two products is at most 2 · 10^18, which fits in a `long`."

> "The answer is the cell below the first one. I check it with n = 1: M is 1 1, 1 0, and F(1) = 1. And with n = 0: the identity matrix has a 0 there."

### Testing out loud

**A normal case, n = 10:** the table above ends with [89 55; 55 34]. It prints 55. Correct.

**n = 0:** the loop doesn't run. The cell `[1][0]` of the identity matrix is 0. Correct.

**n = 1:** one round, `result` = [1 1; 1 0]. It prints 1. Correct.

**n = 2, `10`:** round 1 only squares, to [2 1; 1 1]. Round 2 puts this into `result`. It prints 1. Correct.

**n = 45, the first value above the modulus:** `result` ends as [836311896 134903163; 134903163 701408733]. F(45) is 1134903170, and minus 1000000007 that is 134903163. Correct. The last cell is F(44) = 701408733, which is still below the modulus.

**The largest n, 10^18:** 60 rounds, and it prints 209783453. I can't check that by hand. The fast doubling gives the same, and so does a third method in my tests.

**A large n that a `double` can't hold, 2^53 + 1 = 9007199254740993:** it prints 213333623. For the neighbour 9007199254740992 it prints 298909041. So the last digit was read correctly.

**Official tests:** the site stores all 12 CSES tests. Approach 3 and the alternative pass all of them. I ran the recursion on the 4 tests with n ≤ 3 and the loop on the 7 tests with n ≤ 1000000008. The other tests are too large for them.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 2 min | Start values, size of n, the modulus |
| Recursion and loop | 4 min | Both in words, 10^18 steps |
| The step as a matrix | 10 min | (x, y) → (x + y, x), two steps, the product |
| Repeated squaring | 5 min | Binary digits of n, identity matrix |
| Code | 7 min | `multiply` and the loop |
| Test | 5 min | n = 0, 1, 2, 10 |
| Challenges and follow-ups | 10 min | Other rules, sums, doubling |
| Reserve | 2 min | |

**Where the time should go:** into the step from "the same rule n times" to "a power". After that, the code is the well-known loop.

**If you get stuck:**

1. Write the pairs (F(k + 1), F(k)) in a row, and describe one step in words. Then describe two steps.
2. If you forget how to multiply matrices, derive it: put the step x' = x + y, y' = x into itself, and read off the four numbers.
3. If you don't find the jump at all, write the loop with two variables. It is a correct solution for small n. Say for which n it works.

## 9. Interviewer challenges

### About the matrix

#### Why is the matrix product "row times column"?

**What they are testing:** whether the matrix is more than a recipe for you.

**How to reason:** do two rules one after the other, and collect the terms.

**What I say:** "Say the first rule makes u and v from x and y, and the second rule makes a new number from u and v. For the share of x in the result, I go through both middle numbers: the share of x in u times the share of u in the result, plus the same through v. That's one row of the second rule times one column of the first."

**Nuance:** the same reading works for paths in a graph: from start to middle, and from middle to end. [[cses-graph-paths-i|Graph Paths I]] uses this.

#### Can the `long` overflow in `multiply`?

**What they are testing:** whether you know the bound.

**How to reason:** the largest cell squared, times the number of summands.

**What I say:** "The cells are at most 10^9 + 6, so a product is about 10^18. I add two of them before the remainder. That's about 2 · 10^18, and a `long` holds up to 9.2 · 10^18. So with up to nine summands, one remainder per cell is enough."

**Nuance:** with a 10 × 10 matrix and this modulus, ten products can exceed the limit. Then take a remainder in between.

#### Do you compute too much, since the matrix is symmetric?

**What they are testing:** whether you can improve a solution by looking at its data.

**How to reason:** which of the four cells follow from the others?

**What I say:** "Yes. The two cells beside the diagonal are equal, and the last one is the first minus the second. So two numbers are enough. If I square the matrix with letters, I get F(2k) = F(k) · (2 · F(k + 1) − F(k)) and F(2k + 1) = F(k)² + F(k + 1)². That needs three products per round instead of up to sixteen."

**Nuance:** in the first formula there is a minus sign, so a remainder can become negative. Without the correction, the first wrong output is for n = 88: it prints −334512466 instead of 665487541. I tried all n up to there.

#### Don't the remainders repeat at some point? Could you use that?

**What they are testing:** whether you see the finite number of states.

**How to reason:** a pair of remainders determines everything that follows, and there are finitely many pairs.

**What I say:** "Yes, they must repeat. For this modulus, my program prints 0 for n = 2000000016 and 1 for n = 2000000017. That's the starting pair, so from there the sequence starts again. I could replace n by n modulo 2000000016. But a loop over two billion values is still too slow for one second, so I need the matrix anyway."

**Nuance:** this length belongs to this modulus only. For a small modulus m, the repetition starts after at most m² steps, because there are only m² pairs. Then the loop with two variables is a real alternative.

## 10. Follow-up questions the interviewer might ask

**"What if the rule is F(n) = p · F(n − 1) + q · F(n − 2), with other start values?"**
Use the matrix [p q; 1 0]. Compute its n-th power and apply it to the pair (F(1), F(0)). O(log n) time, O(1) space. Now a single cell isn't enough in general: the answer is `[1][0] · F(1) + [1][1] · F(0)`.

**"What if a value depends on the last d values?"**
Use a d × d matrix. The first row holds the factors of the rule, and the other rows move the values on by one place. O(d³ · log n) time, O(d²) space. [[cses-throwing-dice|Throwing Dice]] does this with d = 6.

**"Give me the sum F(0) + F(1) + … + F(n)."**
It is F(n + 2) − 1. Reason: F(k) = F(k + 2) − F(k + 1), so in the sum everything cancels except F(n + 2) and F(1). O(log n) time, O(1) space. Add the modulus before taking the remainder, because F(n + 2) can have the remainder 0.

**"There are 10^5 questions with different n."**
Compute the 60 squares of M once and store them. For each question, start with the pair (1, 0) and multiply it by the stored matrices for the ones of n. A matrix times a pair needs 4 multiplications instead of 8. O(log n) per question, O(log n) space.

**"I want the exact number, without a modulus."**
F(n) has about 0.209 · n decimal digits. So take `BigInteger` and the doubling formulas. The last products cost the most, since the numbers double their length in each round. The output alone needs O(n) time and space.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Reading "n ≤ 10^18" as "use `long` and loop".** The type is right, but the loop needs about a hundred years.
- **Storing the values of the recursion and stopping there.** Memoization brings the calls down to about 2n. For 10^18 that is no help, and the recursion is n calls deep.
- **Multiplying matrices cell by cell.** The cell `[1][1]` of M is 0, and `[1][0]` of the identity matrix is 0. With this kind of product, my program prints `0` for every n that I tried (verified).
- **Applying the doubling to the digits from the right.** Then k is not the front part of n. For n = 10 it gives `5` instead of 55 (verified).

### Implementation mistakes

> [!MISTAKE] Reading n through a `double`
> With `Double.parseDouble`, and also with `StreamTokenizer`, large values are rounded. For n = 9007199254740993 the program prints `298909041` instead of `213333623` (verified with `parseDouble`). All small tests pass.

- **Printing the wrong cell.** `result[0][0]` is F(n + 1). n = 10 gives `89`, and n = 0 gives `1` (verified).
- **Starting `result` with ones everywhere.** This is not the matrix that changes nothing. n = 10 gives `144` (verified).
- **Writing the product into one of its inputs.** Then later cells use values that are already overwritten. n = 10 gives `237824` (verified).
- **Casting n to `int`.** For n = 10^18, the cast gives a negative number, the loop doesn't run, and the output is `0` (verified).
- **Forgetting that 2g − f can be negative.** The doubling then prints `-334512466` for n = 88 (verified).

## 12. Pattern recognition

**The pattern:** if one step is always the same rule, made of sums and fixed factors, write it as a matrix and compute its n-th power.

**Signals in the problem statement:**

- Each value is a fixed combination of a few earlier values.
- The index or the number of steps goes up to 10^18.
- The number of values you have to remember per step is small.
- The answer is wanted modulo a number.

**Related problems in this list:**

- [[cses-exponentiation|Exponentiation]]: the same loop with numbers.
- [[nc-climbing-stairs|Climbing Stairs]]: the Fibonacci rule in a counting problem, with small n.
- [[nc-n-th-tribonacci-number|N-th Tribonacci Number]]: three earlier values, so a 3 × 3 matrix.
- [[cses-throwing-dice|Throwing Dice]]: six earlier values and n up to 10^18.
- [[cses-graph-paths-i|Graph Paths I]]: the matrix is the graph itself.
- [[cses-counting-lcm-arrays|Counting LCM Arrays]]: two states per position, so a 2 × 2 matrix.

**Takeaway:** the same step n times is a power. And a power needs only about log₂ n squarings, for numbers and for matrices.

## 13. 60-second revision card

**Key insight:** (F(k + 1), F(k)) moves on by the matrix M = [1 1; 1 0]. So F(n) is a cell of M^n.

**Invariant:** `result · square^n` is the wanted power, where n is the part that is still left.

**Complexity:** O(log n) time, at most 119 products of 2 × 2 matrices. O(1) space.

**Code skeleton:**

```java title="Fibonacci numbers with matrix powers"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;

public class Main {
    static final long MOD = 1_000_000_007;

    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        long n = Long.parseLong(in.readLine().trim());
        System.out.println(fibonacci(n));
    }

    static long fibonacci(long n) {
        long[][] result = {{1, 0}, {0, 1}}, square = {{1, 1}, {1, 0}};
        for (; n > 0; n >>= 1) {
            if ((n & 1) == 1) result = multiply(result, square);
            square = multiply(square, square);
        }
        return result[1][0];
    }

    static long[][] multiply(long[][] x, long[][] y) {
        long[][] z = new long[2][2];
        for (int r = 0; r < 2; r++)
            for (int c = 0; c < 2; c++) z[r][c] = (x[r][0] * y[0][c] + x[r][1] * y[1][c]) % MOD;
        return z;
    }
}
```

**Main traps:**

- Start with the identity matrix, and print `[1][0]`.
- Read n with `Long.parseLong`.
- `multiply` returns a new matrix.
- n = 0 gives 0.

**What to say in one breath:** "Each step turns the pair x, y into x + y, x. That's a 2 × 2 matrix, and n steps are its n-th power. I square the matrix again and again, and multiply those powers that belong to the ones in the binary form of n. After at most 60 rounds, F(n) is in the cell below the first one."
