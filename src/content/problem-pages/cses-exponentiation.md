---
problemId: cses-exponentiation
title: Exponentiation
source: cses
sourceUrl: https://cses.fi/problemset/task/1095
difficulty: easy
patterns: [mathematics, divide-and-conquer, bit-manipulation, recursion]
relatedLessons: [a13-powers-of-two, a13-and-or-xor, a1-recursion, a1-time-complexity, a14-edge-cases]
companies: []
timeToSolve: 20
---

## 1. Problem restatement

You get n pairs of whole numbers a and b. For each pair, compute a^b, which is a multiplied by itself b times. This number can have billions of digits. So print only the remainder that is left when you divide it by 10^9 + 7. In this task, 0^0 counts as 1.

**Example 1** (the CSES example)

```text
Input          Output
3
3 4            81
2 8            256
123 123        921450052
```

3 · 3 · 3 · 3 = 81, and 2^8 = 256. Both are smaller than 10^9 + 7, so they stay as they are. 123^123 has 258 digits, and only its remainder is printed.

**Example 2** (an extra example)

```text
Input          Output
3
7 13           889009735
10 9           1000000000
10 10          999999937
```

7^13 = 96889010407. This is 96 · 1000000007 + 889009735, so the remainder is 889009735. 10^9 is still smaller than 10^9 + 7. 10^10 = 9 · 1000000007 + 999999937.

**What the problem statement guarantees**

- 1 ≤ n ≤ 2 · 10^5.
- 0 ≤ a, b ≤ 10^9.
- 0^0 = 1.
- Time limit: 1 second (memory limit 512 MB).

## 2. Practice first: try it before reading on

If you have not solved this yet, stop here and try. The direct loop is easy to write. The interesting part is what to do when b is a billion and there are 200,000 pairs.

**How to practise**

1. Set a timer for 20 minutes and talk out loud.
2. Write the direct solution. Count its steps for the largest input.
3. Compute 3^16 on paper with as few multiplications as you can. How many did you need?
4. Decide where in your program a number could get too large for its type.
5. Test with both examples, and with an exponent of 0.

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> Suppose somebody tells you the value of 7^6. How many more multiplications do you need for 7^12? And for 7^13?

> [!HINT] Hint 2: the kind of tool you need
> Squaring a power doubles its exponent. So b can be cut in half in each step, instead of getting smaller by one. This is called fast exponentiation or binary exponentiation. The remainder may be taken after every multiplication; the final remainder stays the same.

> [!HINT] Hint 3: almost the whole plan
> Keep two `long` variables: `result`, which starts at 1, and `square`, which starts at a. While b is greater than 0: if b is odd, multiply `result` by `square`. Then square `square`, and halve b. Take the remainder modulo 10^9 + 7 after every multiplication. When b is 0, `result` is the answer.

**Check yourself before revealing the walkthrough**

- [ ] Example 1 gives 81, 256, 921450052
- [ ] `0 0` gives 1, and `0 5` gives 0
- [ ] `1000000000 2` gives 49
- [ ] I can say why I may take remainders in between
- [ ] I can say how many multiplications an exponent of 10^9 costs

## 3. Interview script: understand the problem (≈3 min)

**Me:** I compute a^b for many pairs, and I print it modulo 10^9 + 7. So "modulo" here means the remainder after division, a number from 0 to 10^9 + 6?

**Interviewer:** Yes.

**Me:** Then I can't compute the power first and take the remainder at the end. (10^9)^(10^9) has nine billion digits.

**Interviewer:** So what do you do instead?

**Me:** I take the remainder in between, after each multiplication. I should convince myself that this is allowed. Let me try it with a small modulus, 7, and the product 10 · 12.

```text
full product, then remainder      10 · 12 = 120 = 17 · 7 + 1      -> 1
remainders first                  10 -> 3,   12 -> 5
                                  3 · 5 = 15 = 2 · 7 + 1          -> 1
```

**Me:** Same result. I'll give the reason when I need it. What about 0^0?

**Interviewer:** The statement says it is 1.

**Me:** Good, that fits a loop that starts with 1 and doesn't multiply at all.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| b ≤ 10^9 | One loop over b is about 10^9 steps, for a single pair. |
| n ≤ 2 · 10^5 | A pair may cost a few hundred steps, not more. |
| a ≤ 10^9 | a is already smaller than 10^9 + 7. So a is its own remainder. |
| 0^0 = 1 | The empty product is 1, for every a. |
| Time limit 1 s | Up to 400,001 numbers are read, so fast input matters. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| The output is the remainder from 0 to 10^9 + 6 | I never print a negative number or the full power. |
| One line per pair, in the order of the input | I handle the pairs one after the other. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| The pairs have nothing in common | I can't rely on repeated bases or exponents. |
| b is never negative | The constraints say so. A negative exponent would need a division. |

### Edge cases I will keep in mind

- b = 0, with a > 0 and with a = 0.
- a = 0 with b > 0.
- b = 1.
- The largest base, where a product comes close to 10^18.
- The largest base with the largest exponent.

## 4. Think out loud: from first idea to best solution

> "The definition gives me a loop with b multiplications. Remainders keep the numbers small, but the loop is far too long. Then I notice that squaring doubles the exponent. So I go from b to b / 2 and not from b to b − 1. That's a short recursion. And the recursion only asks whether b is odd, so it reads the binary digits of b. I can do that in a loop."

### Approach 1: Multiply b times (too slow)

#### What I say out loud

> "I start with 1 and multiply by a, b times. After each multiplication I take the remainder, so the number stays small. It's right, but it needs up to a billion steps for one pair."

#### Intuition

First the tool that all approaches share: calculating with remainders.

**What a remainder is.** Let p = 10^9 + 7. Every whole number x ≥ 0 can be written as x = q · p + r, where r is from 0 to p − 1. This r is the **remainder** of x. In Java it is `x % p`. Two numbers with the same remainder differ by a multiple of p.

**Why remainders in between do no harm.** Take two numbers x = q · p + r and y = s · p + t, with remainders r and t. Then

```text
x · y  =  (q·p + r) · (s·p + t)
       =  q·s·p·p  +  q·t·p  +  r·s·p  +  r · t
          \____________________________/
               a multiple of p
```

So x · y and r · t differ by a multiple of p. They have the same remainder. The same works for sums: x + y and r + t differ by (q + s) · p. This gives a simple rule: **in a calculation with + and ·, any number may be replaced by its remainder, at any time.** People call this modular arithmetic.

The rule has limits. It says nothing about division, and nothing about the exponent. Both need their own ideas, on the pages [[cses-binomial-coefficients|Binomial Coefficients]] and [[cses-exponentiation-ii|Exponentiation II]].

#### Algorithm

1. `result = 1`.
2. Repeat b times: `result = result * a % MOD`.
3. `result` is the answer.

#### Why it is correct

**Invariant:** after i rounds, `result` is the remainder of a^i. At the start, i = 0 and `result` is 1 = a^0. A round multiplies by a, and by the rule above it doesn't matter that `result` is only a remainder. After b rounds it is the remainder of a^b. For b = 0 there is no round, and 1 is left, also for a = 0.

#### Dry run

a = 7, b = 13. From round 11 on, the product is larger than 10^9 + 7.

| Round | Product before the remainder | `result` |
|---|---|---|
| start | | 1 |
| 1 | 7 | 7 |
| 2 | 49 | 49 |
| 3 | 343 | 343 |
| 4 | 2401 | 2401 |
| 5 | 16807 | 16807 |
| 6 | 117649 | 117649 |
| 7 | 823543 | 823543 |
| 8 | 5764801 | 5764801 |
| 9 | 40353607 | 40353607 |
| 10 | 282475249 | 282475249 |
| 11 | 1977326743 | 977326736 |
| 12 | 6841287152 | 841287110 |
| 13 | 5889009770 | 889009735 |

The last number is the remainder of 7^13 = 96889010407 from Example 2. The program never saw that large number.

#### Java code

```java title="Approach 1: multiply b times (only for small exponents)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    static final long MOD = 1_000_000_007;

    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in);
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < n; i++) {
            int a = read(in), b = read(in);
            out.append(multiply(a, b)).append('\n');
        }
        System.out.print(out);
    }

    /** a^b modulo MOD, one factor at a time. */
    static long multiply(long a, int b) {
        long result = 1;                                    // no factor yet; this is also 0^0
        for (int i = 1; i <= b; i++) result = result * a % MOD;
        return result;
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

`StreamTokenizer` reads one number after another and is much faster than `Scanner`. It passes each number through a `double`, which holds every whole number up to 2^53 exactly. So values up to 10^9 are safe. The answers go into one `StringBuilder`, because printing line by line is slow.

#### Time complexity

**O(b)** for one pair, and **O(n · b)** in total. In the worst case that is 2 · 10^5 · 10^9 = 2 · 10^14 multiplications. At a rough 10^8 simple steps per second, this takes about 23 days.

#### Space complexity

**O(1)** for the calculation. The text to be printed needs O(n), here and in all other approaches.

#### The bridge to the next approach

> "Each round adds one to the exponent. In the table I went 7, 49, 343, one factor at a time. But when I have 7^6, I don't need six more rounds for 7^12. I can multiply 7^6 by itself. The work I repeat is building the same block of factors twice. So I should compute the half once and use it twice."

### Approach 2: Halve the exponent, with recursion

#### What I say out loud

> "To get a^b, I first get a^(b/2) with one call, and square it. If b is odd, the division dropped one factor, so I multiply by a once more. The exponent halves with each call. For a billion that's about 30 calls."

#### Intuition

Cut the row of factors into two equal halves. If b is odd, one factor is left over.

```text
b = 12     7·7·7·7·7·7 | 7·7·7·7·7·7           =  7^6 · 7^6
b = 13     7·7·7·7·7·7 | 7·7·7·7·7·7 | 7       =  7^6 · 7^6 · 7
```

Both halves have the same value, so I compute it only once. The half is again a power, and I treat it in the same way.

```mermaid title="The calls for 7^13, and what comes back"
flowchart LR
    A["b = 13 (odd)"] -->|"asks for half"| B["b = 6 (even)"]
    B --> C["b = 3 (odd)"]
    C --> D["b = 1 (odd)"]
    D --> E["b = 0: returns 1"]
    E -->|"1·1·7 = 7"| D
    D -->|"7·7·7 = 343"| C
    C -->|"343·343 = 117649"| B
    B -->|"squared, times 7"| A
```

Notice that this is a chain, not a tree: every call makes only one further call. The labels on the way back show what each call computes from the value it gets.

#### Algorithm

1. If b = 0, return 1.
2. `half = power(a, b / 2)`, where the division rounds down.
3. `result = half * half % MOD`.
4. If b is odd, `result = result * a % MOD`.
5. Return `result`.

#### Why it is correct

For b = 0 the answer is 1. For b > 0, assume that the call for the smaller number b / 2 is right. If b = 2h, then a^h · a^h = a^(2h) = a^b. If b = 2h + 1, then a^h · a^h · a = a^(2h + 1) = a^b. So the call for b is right too. The exponent gets smaller with each call, so the recursion ends at 0.

#### Dry run

a = 7, b = 13. The calls go down first; the values are computed on the way back, so read the table from the top as the order of the returns.

| Call | `half` | `half * half` | After `% MOD` | b odd? | Returned value |
|---|---|---|---|---|---|
| b = 0 | | | | | 1 |
| b = 1 | 1 | 1 | 1 | yes, · 7 | 7 |
| b = 3 | 7 | 49 | 49 | yes, · 7 | 343 |
| b = 6 | 343 | 117649 | 117649 | no | 117649 |
| b = 13 | 117649 | 13841287201 | 841287110 | yes, · 7 = 5889009770 | 889009735 |

Five calls and not 13 rounds. Look at the last line: 841287110 is the same number that Approach 1 had after round 12.

#### Java code

```java title="Approach 2: halve the exponent, with recursion"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    static final long MOD = 1_000_000_007;

    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in);
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < n; i++) {
            int a = read(in), b = read(in);
            out.append(power(a, b)).append('\n');
        }
        System.out.print(out);
    }

    /** a^b modulo MOD. */
    static long power(long a, int b) {
        if (b == 0) return 1;
        long half = power(a, b / 2);                        // one call, used twice
        long result = half * half % MOD;
        if (b % 2 == 1) result = result * a % MOD;          // b / 2 dropped one factor
        return result;
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

#### Time complexity

**O(log b)** for one pair, and **O(n log b)** in total. Each call halves b, so for b = 10^9 there are 31 calls, the one for b = 0 included. Each call makes one or two multiplications. In total that is at most about 60 for a pair and 1.2 · 10^7 for all pairs, which fits well into one second by the rough rule.

#### Space complexity

**O(log b)** for the call stack, at most 31 calls deep. That is harmless.

#### The bridge to the next approach

> "This is fast enough, and I could hand it in. What does the recursion really need to know about b? Only whether 13, 6, 3 and 1 are odd. These are the binary digits of 13. If I read them directly, I need no calls and no stack."

### Approach 3: Read the binary digits of the exponent (recommended)

#### What I say out loud

> "I run through a, a squared, a to the fourth, and so on, by squaring one variable. The exponent is a sum of powers of two, for example 13 = 8 + 4 + 1. So a^13 = a^8 · a^4 · a. I go through the bits of b from the right. For each 1, I multiply the current square into the result."

#### Intuition

Every whole number is a sum of different [[a13-powers-of-two|powers of two]]. Its binary form says which ones.

```text
13 in binary       1         1         0         1
stands for         8         4         2         1
square            7^8       7^4       7^2       7^1
used?             yes       yes       no        yes

7^13  =  7^8 · 7^4 · 7^1
```

The loop reads this picture from right to left. Notice that `square` moves on in each column, whether the digit is 1 or not. `result` collects only the marked powers.

The method is called **binary exponentiation**. The page [[nc-pow-x-n|Pow(x, n)]] uses it for decimal numbers. There, the difficulty is a negative exponent. Here, it is the size of the products.

**How large does a product get?** Both factors are remainders, so at most 10^9 + 6. The product is at most (10^9 + 6)², which is about 1.000000012 · 10^18. A `long` holds up to about 9.22 · 10^18. So the product fits, if I take the remainder before the next multiplication. An `int` ends at about 2.1 · 10^9, so it is too small.

#### Algorithm

1. `result = 1`, `square = a`.
2. While b > 0:
   - if the lowest bit of b is 1, set `result = result * square % MOD`;
   - set `square = square * square % MOD`;
   - shift b right by one bit, which halves it and rounds down.
3. `result` is the answer.

The test `(b & 1) == 1` looks at the lowest bit only. `b >>= 1` drops that bit. (More on this in [[a13-and-or-xor|AND, OR, XOR]].)

#### Why it is correct

**Invariant:** before each round, `result · square^b` has the same remainder as the power that we want. Here b is the value that is still left.

- **At the start,** `result` is 1, `square` is a, and b is the full exponent. So it is 1 · a^b.
- **If b is even,** b = 2h, then `square^(2h)` = `(square²)^h`. Squaring `square` and halving b changes nothing.
- **If b is odd,** b = 2h + 1, then one factor `square` moves into `result`. The even part 2h is left, and it is treated as before.
- **Remainders** may be taken after each multiplication, by the rule from Approach 1.
- **At the end,** b is 0. `square^0` is 1, so `result` alone is the answer.

The loop ends, because b gets smaller in each round.

**The 20-second version to say to the interviewer:**

> "Result times square to the power of the remaining b is always the answer. When b is odd, I move one square into the result. Then b is even, so I can square the base and halve the exponent. When b is 0, the result is complete. I take the remainder after every multiplication. That's allowed, because dropping multiples of p from the factors changes the product only by multiples of p."

#### Dry run

a = 7, b = 13, in binary `1101`.

| Round | b before | Lowest bit | `result` | New `square` | b after |
|---|---|---|---|---|---|
| start | | | 1 | 7 | 13 (`1101`) |
| 1 | `1101` | 1 | 1 · 7 = 7 | 49 | 6 (`110`) |
| 2 | `110` | 0 | 7 | 2401 | 3 (`11`) |
| 3 | `11` | 1 | 7 · 2401 = 16807 | 5764801 | 1 (`1`) |
| 4 | `1` | 1 | 16807 · 5764801 = 96889010407, remainder 889009735 | 930336977 | 0 |

Check the invariant after round 2: 7 · 2401³ is 7^1 · 7^12 = 7^13. Right. The last `square` is never used.

#### Java code

```java title="Approach 3: read the binary digits of the exponent (recommended)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    static final long MOD = 1_000_000_007;

    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in);
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < n; i++) {
            int a = read(in), b = read(in);
            out.append(power(a, b)).append('\n');
        }
        System.out.print(out);
    }

    /** a^b modulo MOD. */
    static long power(long a, int b) {
        long result = 1, square = a;                        // square runs through a, a^2, a^4, a^8, ...
        while (b > 0) {
            if ((b & 1) == 1) result = result * square % MOD;
            square = square * square % MOD;
            b >>= 1;
        }
        return result;
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

The first `square` is a itself. It needs no remainder, because a ≤ 10^9 is smaller than 10^9 + 7.

#### Time complexity

**O(log b)** for one pair, and **O(n log b)** in total. There is one round per binary digit of b, with one multiplication for the square and one more if the digit is 1.

- For b = 10^9 I counted 43 multiplications: 30 digits, and 13 of them are 1.
- The most expensive exponent is 939,524,095. It has 30 digits, and 29 of them are 1. That makes 59 multiplications. (30 ones would be 2^30 − 1, which is larger than 10^9.)

So all pairs together need at most 2 · 10^5 · 59 = 1.18 · 10^7 multiplications with a remainder. By the rough rule of 10^8 steps per second, that is around a tenth of a second.

#### Space complexity

**O(1)**: three variables per pair.

## 5. Comparison table

n = number of pairs, b = the exponent (the largest one, for the totals). Nothing here depends on chance, so expected and worst case are the same.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Multiply b times (too slow) | O(n · b) | O(n · b) | O(1) |
| 2. Halve the exponent, recursion | O(n log b) | O(n log b) | O(log b) call stack |
| 3. Read the binary digits | O(n log b) | O(n log b) | O(1) |

The output text is not counted here.

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Multiply b times (too slow) | It is the definition; good for checking the others | Up to 10^9 steps for one pair | Only as a first sentence |
| 2. Halve the exponent, recursion | Easy to derive and to prove | A little stack memory | If you find it easier to explain; it is a full answer |
| 3. Read the binary digits | No stack; the same loop works for matrices | You need the invariant to explain it | The answer |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 3. Approach 2 has the same order of growth and is a full answer too. Take the one that you can explain without hesitation.

**Is it optimal?** With multiplications only, yes in order of growth. One multiplication can at most double the largest exponent reached so far, so at least log₂ b of them are needed. For some exponents there are slightly shorter ways, but finding the shortest one is a hard problem of its own.

**In real code:** Java has `BigInteger.modPow`. It also handles moduli that don't fit in a `long`. For numbers of this size, the loop with `long` avoids creating many objects.

**Where to stop:** after Approach 3. The time is far below the limit, and reading the input is a good part of it.

## 7. Interview script: code it and test it

### What I say while coding

> "The modulus is a named constant of type `long`. Then each product is calculated in `long` too."

> "`result` starts at 1. That covers the exponent 0, and also 0^0."

> "First the check of the bit, then the squaring. In the first round, `square` must still be a."

> "The remainder comes after every single multiplication. Two remainders multiplied fit in a `long`. Three don't."

> "I write `result = result * square % MOD`. In Java, `*` and `%` have the same rank and are read from left to right. So it's the product first and then the remainder."

### Testing out loud

**A normal case, `7 13`:** `result` goes 7, 7, 16807, 889009735. That is the remainder of 96889010407. Correct.

**b = 0, `5 0`:** the loop doesn't run. It prints 1. Correct.

**Both zero, `0 0`:** the loop doesn't run either. It prints 1, as the statement wants.

**a = 0, `0 5`:** `square` is 0. In round 1 the bit is 1, so `result` becomes 0 and stays 0. Correct.

**b = 1, `5 1`:** one round, `result` = 5. Then b is 0. Correct.

**The largest base, `1000000000 2`:** round 1: the bit is 0. The square is 10^18, which fits in a `long`, and its remainder is 49. Round 2: `result` = 49. I can check this by hand: 10^9 is p − 7, so its square has the same remainder as (−7)² = 49. Correct.

**The largest input, `1000000000 1000000000`:** 30 rounds, and it prints 312556845. I can't check that by hand. My tests compare it with `BigInteger.modPow`.

**Official tests:** the site stores one CSES test for this problem. It has all 10,201 pairs with a and b up to 100. All programs on this page pass it. As the exponents there are small, I also ran Approaches 2 and 3 on 200,000 pairs with the most expensive exponent.

## 8. Time plan for the interview

This is a short problem. In a 45-minute interview, plan about 20 minutes and leave the rest for follow-ups.

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 3 min | Remainder, 0^0, sizes |
| Direct loop | 2 min | State it, count 2 · 10^14 steps |
| Remainders | 3 min | Why they may be taken in between |
| Halving | 5 min | The idea, odd exponents, number of steps |
| Code | 4 min | The loop, `long`, order of the lines |
| Test | 3 min | 7^13, 0^0, the largest base |
| Follow-ups | 25 min | Powers in the exponent, division, matrices |

**Where the time should go:** into the two reasons, why remainders are allowed and why the loop is right. The code has about ten lines.

**If you get stuck:**

1. Compute 3^16 by hand: 9, 81, 6561, … You will square without thinking about it. Then try 3^13.
2. If the loop version confuses you, write the recursion. It follows directly from "half, squared, and one more if odd".
3. If a result looks wrong, print `result` and `square` for a small power such as 7^13 and compare them with the real powers of 7.

## 9. Interviewer challenges

### About remainders and costs

#### Why are you allowed to take the remainder after every multiplication?

**What they are testing:** whether you know the reason and not only the habit.

**How to reason:** write each factor as a multiple of p plus its remainder, and multiply out.

**What I say:** "If I replace a factor by its remainder, I subtract a multiple of p from it. The product then changes by that multiple times the other factor. That's again a multiple of p. So the remainder of the product stays the same. In my loop I use this once per multiplication."

**Nuance:** it holds for sums and differences too. It doesn't hold for division: 14 / 2 = 7, but modulo 10 the 14 becomes 4, and 4 / 2 = 2.

#### Could you reduce the exponent modulo p as well?

**What they are testing:** whether you apply a rule outside its limits.

**How to reason:** try it with a small modulus.

**What I say:** "No. Take modulo 7. 2^8 is 256, and its remainder is 4. The exponent 8 has the remainder 1, and 2^1 is 2. The exponent counts factors. It isn't a factor itself, so the rule doesn't speak about it. Here b is smaller than p anyway, so there is nothing to reduce."

**Nuance:** there is a rule for exponents, but with p − 1. For a prime p, the exponent may be reduced modulo p − 1 if a is not a multiple of p. Here 8 modulo 6 is 2, and 2^2 = 4 is right. The proof is on the page [[cses-exponentiation-ii|Exponentiation II]].

#### When would `long` be too small?

**What they are testing:** whether you computed the bound or hope for the best.

**How to reason:** the largest product is (m − 1)² for a modulus m.

**What I say:** "The largest product must be at most 2^63 − 1. So the modulus may be up to about 3.03 · 10^9. My modulus is 10^9 + 7, and the largest product is about 10^18. For a modulus near 10^18, I need a product with 128 bits. I'd use `Math.multiplyHigh` or `BigInteger`."

**Nuance:** the remainder must be taken after *each* multiplication. In a line like `x * y * z % MOD` the product of three remainders is computed first, and it overflows.

#### How many multiplications does your loop make, exactly?

**What they are testing:** whether "log b" is more than a phrase for you.

**How to reason:** one squaring per binary digit, plus one multiplication per 1.

**What I say:** "The number of binary digits plus the number of ones. For 13, `1101`, that's 4 + 3 = 7. For b up to 10^9 it's at most 59."

**Nuance:** two of them do nothing useful: the first multiplication by 1 and the last squaring. An extra check could save the last squaring, but it isn't worth another branch.

## 10. Follow-up questions the interviewer might ask

**"What if the exponent is itself a power, a^(b^c)?"**
Compute b^c modulo p − 1, and then the outer power modulo p. O(log b + log c) or fewer than 120 multiplications, O(1) space. The reason is a theorem of Fermat, proved on the page [[cses-exponentiation-ii|Exponentiation II]].

**"What if the exponent is negative?"**
a^(−b) means 1 divided by a^b. Modulo a prime p, dividing by x is multiplying by x^(p − 2), if x is not a multiple of p. So this is one more fast power. O(log b + log p) time, O(1) space. The page [[cses-binomial-coefficients|Binomial Coefficients]] explains this inverse.

**"All pairs have the same base a. Can you be faster?"**
Yes. Write b = 32768 · h + l with l < 32768. Store a^0, …, a^32767 in one table and the powers of a^32768 in a second one. For b up to 10^9, h is at most 30,517. The preparation takes 32,768 + 30,518 entries, and then each pair needs one multiplication. O(√b) time and space for the tables, O(1) per pair.

**"I want the sum a^0 + a^1 + … + a^(b − 1)."**
Halve again. Let S(b) be this sum. The second half of the terms is a^h times the first half, so S(2h) = S(h) · (1 + a^h). For an odd length, S(2h + 1) = S(2h) + a^(2h). O(log b) time if the power is computed along the way. This needs no division, so it also works for a = 1.

**"What else can you put into this loop besides numbers?"**
Everything with a multiplication for which (x · y) · z = x · (y · z). The most useful case is a matrix, a small table of numbers. With it you get the n-th Fibonacci number in O(log n) steps: [[cses-fibonacci-numbers|Fibonacci Numbers]].

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Taking the remainder only at the end.** With `result = result * a` in the loop and one `% MOD` after it, Example 1 prints `81 256 522397166` (verified). The first two are right, because these powers fit in a `long`. The third has overflowed many times.
- **Using `Math.pow`.** `(long) Math.pow(a, b) % MOD` prints `291172003` for 123^123 instead of 921450052 (verified). A `double` has only about 16 exact digits, and the conversion to `long` cuts the value off at the largest `long`.
- **Reducing the exponent modulo p.** The exponent is a count of factors. It has its own rule, with p − 1.
- **Making a special case that breaks 0^0.** With `if (a == 0) return 0` in the first line, `0 0` prints 0 instead of 1 (verified). The loop needs no special case at all.

### Implementation mistakes

> [!MISTAKE] Multiplying in `int`
> With `int` variables, 7^13 gives `-895237394` instead of 889009735, and 123^123 gives `-171489987` (verified). The small powers 81 and 256 are still right, so small tests don't show it.

- **Squaring before the check of the bit.** 3^4 becomes `6561`, which is 3^8 (verified). Every power that is used has twice the exponent it should have.
- **Writing `result *= square % MOD`.** This takes the remainder of `square` only, and `result` keeps growing. 7^13 prints `96889010407`, and 123^123 prints a negative number (verified).
- **Forgetting the extra factor for odd exponents.** In the recursion, every answer becomes `1` (verified), because the first factor enters only through the odd case b = 1.
- **Stopping the loop at `b > 1`.** The highest bit is then ignored. 3^4 gives `1` (verified).
- **Calling the recursion twice.** `power(a, b / 2) * power(a, b / 2)` gives the right value, but each call then makes two calls. For b = 10^9 that is 2^31 − 1 calls and not 31.

## 12. Pattern recognition

**The pattern:** repeat an operation b times in O(log b) steps, by doubling the number of repetitions and combining the doublings that b needs.

**Signals in the problem statement:**

- An exponent or a number of steps up to 10^9 or 10^18.
- The same operation is applied again and again.
- "Modulo 10^9 + 7".
- The steps may be grouped in any way: (x · y) · z = x · (y · z).

**Related problems in this list:**

- [[nc-pow-x-n|Pow(x, n)]]: the same loop for decimal numbers, with negative exponents.
- [[cses-exponentiation-ii|Exponentiation II]]: a power in the exponent.
- [[cses-binomial-coefficients|Binomial Coefficients]]: uses a power to divide modulo a prime.
- [[cses-fibonacci-numbers|Fibonacci Numbers]]: the same loop with 2 × 2 matrices.
- [[cses-throwing-dice|Throwing Dice]]: the same loop with 6 × 6 matrices.
- [[cses-graph-paths-i|Graph Paths I]]: powers of the table of edges count paths.

**Takeaway:** if you know the result of h repetitions, you get 2h repetitions with one step. So a huge count costs only as many steps as it has binary digits.

## 13. 60-second revision card

**Key insight:** squaring doubles the exponent. The binary digits of b say which squares to multiply.

**Invariant:** `result · square^b` is the wanted power, where b is the exponent that is still left.

**Complexity:** O(log b) per pair, at most 59 multiplications for b ≤ 10^9. O(1) space.

**Code skeleton:**

```java title="Exponentiation with the binary digits of b"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    static final long MOD = 1_000_000_007;

    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        StringBuilder out = new StringBuilder();
        for (int n = read(in); n > 0; n--) out.append(power(read(in), read(in))).append('\n');
        System.out.print(out);
    }

    static long power(long square, int b) {
        long result = 1;
        for (; b > 0; b >>= 1) {
            if ((b & 1) == 1) result = result * square % MOD;
            square = square * square % MOD;
        }
        return result;
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

**Main traps:**

- `long` for the products, and a remainder after every multiplication.
- Check the bit first, then square.
- `result` starts at 1, and there is no special case for 0^0.
- Don't reduce the exponent modulo p.

**What to say in one breath:** "Multiplying b times is too slow, but squaring doubles the exponent. So I run through a, a squared, a to the fourth, and multiply those into the result where b has a 1 in binary. After every multiplication I take the remainder, which changes nothing modulo p. That's at most 59 multiplications for an exponent up to a billion."
