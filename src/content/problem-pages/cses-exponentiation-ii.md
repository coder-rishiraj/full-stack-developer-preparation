---
problemId: cses-exponentiation-ii
title: Exponentiation II
source: cses
sourceUrl: https://cses.fi/problemset/task/1712
difficulty: medium
patterns: [mathematics, number-theory, bit-manipulation]
relatedLessons: [a13-powers-of-two, a13-and-or-xor, a1-time-complexity, a14-edge-cases]
companies: []
timeToSolve: 25
---

## 1. Problem restatement

You get n lines, each with three whole numbers a, b and c. For each line, first compute b^c. Then raise a to that number. Print the remainder of the result when it is divided by 10^9 + 7. In this task, 0^0 counts as 1.

**Example 1** (the CSES example)

```text
Input        Output
3
3 7 1        2187
15 2 2       50625
3 4 5        763327764
```

The first line is 3^(7^1) = 3^7 = 2187. The second is 15^(2^2) = 15^4 = 50625. In the third, the exponent is 4^5 = 1024, and 3^1024 has 489 digits.

**Example 2** (an extra example)

```text
Input        Output
4
2 3 4        993282280
2 100000 2   291251492
0 0 5        1
7 0 0        7
```

The exponents are 3^4 = 81 and 100000^2 = 10^10. In the third line, the exponent is 0^5 = 0, and then 0^0 = 1. In the last line, the exponent is 0^0 = 1, and 7^1 = 7.

**What the problem statement guarantees**

- 1 ≤ n ≤ 10^5.
- 0 ≤ a, b, c ≤ 10^9.
- 0^0 = 1.
- Time limit: 1 second (memory limit 512 MB).

## 2. Practice first: try it before reading on

If you have not solved this yet, stop here and try. It helps a lot if you can already compute a^b modulo 10^9 + 7 for one large exponent b.

**How to practise**

1. Set a timer for 25 minutes and talk out loud.
2. Estimate how many digits b^c can have.
3. Write down the remainders of 3^1, 3^2, 3^3, … when divided by 7. Go on until you see something. Do the same with 2 instead of 3.
4. Ask yourself what your discovery says about very large exponents.
5. Test with both examples. Then think about every place where a zero can stand.

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> The remainders of a^1, a^2, a^3, … can take only finitely many values. What must happen sooner or later? And what does this mean for a^E if E is gigantic?

> [!HINT] Hint 2: the kind of tool you need
> For a prime number p, and a number a that is not a multiple of p, the power a^(p − 1) always has the remainder 1. This is Fermat's little theorem. The number 10^9 + 7 is a prime.

> [!HINT] Hint 3: almost the whole plan
> Because of the theorem, a block of p − 1 factors a counts as 1. So only the remainder of the exponent modulo p − 1 matters. Write one function `power(base, e, mod)` with repeated squaring. First compute `e = power(b, c, 1000000006)`. Then print `power(a, e, 1000000007)`. Check separately what happens for a = 0.

**Check yourself before revealing the walkthrough**

- [ ] Example 1 gives 2187, 50625, 763327764
- [ ] Example 2 gives 993282280, 291251492, 1, 7
- [ ] `0 5 0` and `0 7 3` both give 0
- [ ] I can say why the inner and the outer modulus are different
- [ ] I can say why a = 0 doesn't break my program

## 3. Interview script: understand the problem (≈3 min)

**Me:** The expression is a^(b^c), so the power in the exponent is computed first. It's not (a^b)^c, right?

**Interviewer:** Right. What would be the difference?

**Me:** (a^b)^c is a^(b · c). For `3 4 5`, that would be 3^20 and not 3^1024. And the output is the remainder modulo 10^9 + 7?

**Interviewer:** Yes. How large can the exponent get?

**Me:** With b = c = 10^9, it is 10 to the power of nine billion. That's a number with nine billion and one digits. I can't even store it. So I can't use the plain power function with this exponent.

**Interviewer:** Could you take the remainder of the exponent modulo 10^9 + 7?

**Me:** I don't think so. The rule for remainders is about factors, and the exponent counts factors. Let me test it with modulus 7. 2^8 = 256 has the remainder 4. The exponent 8 has the remainder 1, and 2^1 = 2. So that's wrong. I need to look at how powers repeat.

```text
powers of 2 modulo 7     2  4  1  2  4  1  2  4 ...
powers of 3 modulo 7     3  2  6  4  5  1  3  2 ...
exponent                 1  2  3  4  5  6  7  8
```

**Me:** Both rows show a 1 at exponent 6, and from there they repeat. 6 is 7 − 1. So 8 should be replaced by 8 − 6 = 2, and 2^2 = 4 is right.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| b, c ≤ 10^9 | b^c has up to 9 · 10^9 + 1 digits. I must never write it down. |
| a ≤ 10^9 | a is smaller than 10^9 + 7. So the only multiple of 10^9 + 7 among the values of a is 0. |
| 0 ≤ a, b, c and 0^0 = 1 | There are several cases with zeros. Each needs a check. |
| n ≤ 10^5, time limit 1 s | A line may cost a few hundred steps. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| The exponent is b^c, not b · c | I compute the inner power first. |
| 0^0 = 1 holds inside the exponent as well | 7^(0^0) is 7^1 = 7. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| 10^9 + 7 is a prime number | It's a well-known prime, and my argument needs it. A loop over all divisors up to 31,623 can confirm it. |
| The lines have nothing in common | I handle each of them alone. |

### Edge cases I will keep in mind

- a = 0 and the exponent is 0: this happens for b = 0 and c > 0.
- a = 0 and the exponent is positive.
- b = 0 and c = 0: the exponent is 1.
- c = 0 with b > 0: the exponent is 1.
- An exponent larger than 10^9 + 6.
- All three numbers at 10^9.

## 4. Think out loud: from first idea to best solution

> "The outer power is a normal fast power, if I have the exponent. Writing the exponent down works only for small numbers. I can avoid it by raising to the power b again and again, c times. But c can be a billion. So I need to know what a gigantic exponent really does. The powers of a repeat, and the length of the repetition divides p − 1. So the exponent can be reduced, and then two fast powers are enough."

### Approach 1: Write down the exponent (too slow)

#### What I say out loud

> "I compute b^c exactly, with `BigInteger`. Then I go through its binary digits and compute the outer power by repeated squaring. It follows the definition, but the exponent can have thirty billion binary digits."

#### Intuition

A short recap of the fast power from [[cses-exponentiation|Exponentiation]]. Squaring a power doubles its exponent. So one variable runs through a, a², a⁴, a⁸, …, and the squares that belong to a 1 in the binary form of the exponent are multiplied into the result. A remainder may be taken after every multiplication, because dropping multiples of p from a factor changes the product only by a multiple of p. Here p = 10^9 + 7.

For the exponent itself I may not take such a remainder. So I keep it in full length.

```text
2^(3^4) :   3^4 = 81 = 1010001 in binary = 64 + 16 + 1

2^81  =  2^64 · 2^16 · 2^1
```

#### Algorithm

1. Compute `exponent = b^c` as a `BigInteger`.
2. `result = 1`, `square = a`.
3. For each binary digit of the exponent, from the lowest one up: if it is 1, multiply `result` by `square`. Then square `square`. Take remainders modulo p.

#### Why it is correct

The exponent is exact, and the loop is the fast power: after k digits, `result` is a to the power of the number formed by the lowest k digits, and `square` is a^(2^k). `BigInteger` also uses 0^0 = 1. For the exponent 0 there is no digit to read, so the result stays 1.

#### Dry run

`2 3 4`. The exponent is 81, in binary `1010001`.

| Digit number | Digit | `result` | New `square` |
|---|---|---|---|
| start | | 1 | 2 |
| 0 | 1 | 2 | 4 |
| 1 | 0 | 2 | 16 |
| 2 | 0 | 2 | 256 |
| 3 | 0 | 2 | 65536 |
| 4 | 1 | 131072 | 294967268 |
| 5 | 0 | 131072 | 582344008 |
| 6 | 1 | 993282280 | 279632277 |

The output is 993282280.

#### Java code

```java title="Approach 1: write down the exponent (only for small exponents)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;
import java.math.BigInteger;

public class Main {
    static final long MOD = 1_000_000_007;

    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in);
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < n; i++) {
            int a = read(in), b = read(in), c = read(in);
            BigInteger exponent = BigInteger.valueOf(b).pow(c);     // b^c with all its digits
            out.append(bigPower(a, exponent)).append('\n');
        }
        System.out.print(out);
    }

    /** a^e modulo MOD, reading the bits of e from the lowest one up. */
    static long bigPower(long a, BigInteger e) {
        long result = 1, square = a;
        for (int bit = 0; bit < e.bitLength(); bit++) {
            if (e.testBit(bit)) result = result * square % MOD;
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

#### Time complexity

**O(L) for the outer power**, where L is the number of binary digits of b^c, about c · log₂ b. For b = c = 10^9 that is about 3 · 10^10 digits. On top comes the computation of b^c, with products of very long numbers. This is hopeless for one line, and there are 100,000 lines.

#### Space complexity

**O(L)** for the exponent. 3 · 10^10 binary digits are about 3.7 GB, more than the memory limit. A `BigInteger` in Java can't be that long at all.

#### The bridge to the next approach

> "The number b^c is only a tool. I never print it. It's b · b · b · …, with c factors. What does a product in the exponent mean? a^(x · y) is (a^x)^y. So I don't have to multiply the b's. I can raise to the power b, and then raise the result to the power b again."

### Approach 2: Raise to the power b, c times (too slow)

#### What I say out loud

> "a^(b · b · b) is ((a^b)^b)^b. So I start with a and raise it to the power b, c times in a row. Each exponent is only b, and each result is a remainder below p. The numbers stay small, but c rounds can be a billion."

#### Intuition

```text
2^(3^4)

2  --^3-->  2^3  --^3-->  2^9  --^3-->  2^27  --^3-->  2^81
8           512           134217728     993282280 (remainder)
^ after round 1           ^ after round 3
```

Each arrow multiplies the exponent by 3. After four arrows it is 3^4 = 81. Notice that the value on the arrow is always 3. The large exponent never appears as a number.

#### Algorithm

1. `value = a`.
2. Repeat c times: `value = power(value, b, p)`, with the fast power.
3. Print `value`.

#### Why it is correct

**Invariant:** after k rounds, `value` is the remainder of a^(b^k). At the start this is a^(b^0) = a^1. A round turns it into (a^(b^k))^b = a^(b^k · b) = a^(b^(k + 1)). Working with the remainder of the base is allowed, since a power is a product.

Zeros work too. For c = 0 there is no round, and a is left. For b = 0 and c > 0, the first round gives 1, and it stays 1.

#### Dry run

`2 3 4`:

| Round | `value` before | Raised to 3 |
|---|---|---|
| 1 | 2 | 8 |
| 2 | 8 | 512 |
| 3 | 512 | 134217728 |
| 4 | 134217728 | 993282280 |

`2 100000 2`:

| Round | `value` before | Raised to 100000 |
|---|---|---|
| 1 | 2 | 607723520 |
| 2 | 607723520 | 291251492 |

The second input has the exponent 10^10, and two rounds were enough.

#### Java code

```java title="Approach 2: raise to the power b, c times (only for small c)"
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
            int a = read(in), b = read(in), c = read(in);
            out.append(repeat(a, b, c)).append('\n');
        }
        System.out.print(out);
    }

    /** a^(b^c) modulo MOD: raise to the power b, c times in a row. */
    static long repeat(long a, int b, int c) {
        long value = a;                                     // a^(b^0)
        for (int round = 1; round <= c; round++) value = power(value, b, MOD);
        return value;
    }

    /** base^e modulo mod. */
    static long power(long base, long e, long mod) {
        long result = 1, square = base % mod;
        while (e > 0) {
            if ((e & 1) == 1) result = result * square % mod;
            square = square * square % mod;
            e >>= 1;
        }
        return result;
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

#### Time complexity

**O(c · log b)** for one line, and **O(n · c · log b)** in total. For c = 10^9 it is 10^9 rounds, each with up to 59 multiplications. That is too slow already for a single line.

#### Space complexity

**O(1)** besides the output text.

#### The bridge to the next approach

> "Now the time depends on c. I'd like to use the fast power for b^c too, since it needs only log c steps. For that, the exponent must be allowed to shrink in between. In my little table for modulus 7, all rows had a 1 at exponent 6. If that is always so, a block of p − 1 factors counts as 1, and I can throw it away."

### Approach 3: Reduce the exponent modulo p − 1 (recommended)

#### What I say out loud

> "p is a prime. Fermat's little theorem says that a^(p − 1) has the remainder 1, if a is not a multiple of p. So p − 1 factors can be dropped from the exponent, as often as I like. Only the remainder of b^c modulo p − 1 matters. That's a fast power with modulus p − 1. Then I do a second fast power with modulus p."

#### Intuition

**The powers run in a circle.** Take p = 7 and a = 3. Each step multiplies by 3 and takes the remainder.

```mermaid title="The powers of 3 modulo 7: after 6 = 7 − 1 steps, back at 1"
flowchart LR
    A["1 = 3^0"] --> B["3 = 3^1"]
    B --> C["2 = 3^2"]
    C --> D["6 = 3^3"]
    D --> E["4 = 3^4"]
    E --> F["5 = 3^5"]
    F -->|"3^6"| A
```

Only the position on the circle matters. An exponent of 81 means 81 steps. After 78 = 13 · 6 steps you are back at 1, and 3 steps are left: 3^81 has the remainder 6, like 3^3. For a = 2 the circle has only 3 places (1, 2, 4). But 6 steps are two full turns there, so 6 steps also lead back to 1.

**Why do p − 1 steps always lead back to 1?** This is **Fermat's little theorem**. Here is a short proof. Multiply all numbers from 1 to p − 1 by a, and look at the remainders. For p = 7 and a = 3:

```text
i              1    2    3    4    5    6
3 · i          3    6    9   12   15   18
remainder      3    6    2    5    1    4       the same six numbers, mixed
```

Notice that the last row contains each number from 1 to 6 once. This is no accident:

- No remainder is 0. A prime p divides a product only if it divides one of the factors. It divides neither a nor i.
- No two remainders are equal. If a · i and a · j had the same remainder, p would divide a · (i − j). It doesn't divide a, so it would divide i − j. But i − j is between −(p − 2) and p − 2, so it would be 0.

So the p − 1 products are the numbers 1 to p − 1 in another order. Multiply everything in both rows:

```text
(a·1) · (a·2) · ... · (a·(p-1))   and   1 · 2 · ... · (p-1)     same remainder

a^(p-1) · F                       and   F       (F = 1·2·...·(p-1))
```

The difference F · (a^(p − 1) − 1) is a multiple of p. F has only factors smaller than p, so p doesn't divide F. Then it divides a^(p − 1) − 1. That means a^(p − 1) has the remainder 1.

**What this does to the exponent.** Let E = b^c, and divide it by p − 1: E = k · (p − 1) + e. Then

```text
a^E  =  (a^(p-1))^k · a^e   ->   1^k · a^e  =  a^e       modulo p
```

So there are two different moduli. The base lives modulo p = 1000000007. The exponent lives modulo p − 1 = 1000000006.

#### Algorithm

1. `e = power(b, c, p − 1)`.
2. Print `power(a, e, p)`.

The function `power(base, e, mod)` is the fast power with the modulus as a parameter.

#### Why it is correct

**If a > 0:** a is at most 10^9, so it is not a multiple of p. Fermat's theorem applies, and a^E and a^e have the same remainder. The number e is the remainder of b^c modulo p − 1. The first call computes it correctly, since the rule "take remainders after each multiplication" holds for every modulus, prime or not.

**If a = 0:** the theorem doesn't apply, so I check this case by itself. The right answer is 1 if E = 0, and 0 if E > 0. The program prints 1 if e = 0, and 0 if e > 0. So I must make sure that e = 0 happens only for E = 0.

- p − 1 = 1000000006 = 2 · 500000003, and 500000003 is a prime number.
- Suppose E = b^c is positive and a multiple of p − 1. A prime that divides b^c divides b. So b is a multiple of 2 and of 500000003, and so of 1000000006.
- But b is between 1 and 10^9. That is a contradiction.

So with these limits, no special case is needed. With other limits or another modulus it can be needed; section 9 has an example.

**The exponent 0:** E = 0 happens for b = 0 and c > 0. Then e = 0, and the second call returns 1. That is right for every a, also for 0^0.

**The 30-second version to say to the interviewer:**

> "For a prime p and a not divisible by p, a^(p − 1) is 1 modulo p. The reason: multiplying the numbers 1 to p − 1 by a only mixes them, so the two products are equal, and I can cancel. So the exponent matters only modulo p − 1. I compute b^c modulo p − 1, and then a to that power modulo p. For a = 0 the theorem doesn't hold, but then the answer only depends on whether b^c is 0. And b^c can't be a positive multiple of p − 1, because b is too small for that."

#### Dry run

`2 3 4`, the inner power `power(3, 4, 1000000006)`:

| Round | Exponent before | Lowest bit | `result` | New `square` |
|---|---|---|---|---|
| start | | | 1 | 3 |
| 1 | 4 (`100`) | 0 | 1 | 9 |
| 2 | 2 (`10`) | 0 | 1 | 81 |
| 3 | 1 (`1`) | 1 | 81 | 6561 |

So e = 81. The outer power `power(2, 81, 1000000007)`:

| Round | Exponent before | Lowest bit | `result` | New `square` |
|---|---|---|---|---|
| start | | | 1 | 2 |
| 1 | 81 (`1010001`) | 1 | 2 | 4 |
| 2 | 40 (`101000`) | 0 | 2 | 16 |
| 3 | 20 (`10100`) | 0 | 2 | 256 |
| 4 | 10 (`1010`) | 0 | 2 | 65536 |
| 5 | 5 (`101`) | 1 | 131072 | 294967268 |
| 6 | 2 (`10`) | 0 | 131072 | 582344008 |
| 7 | 1 (`1`) | 1 | 993282280 | 279632277 |

Here the exponent was small, so nothing was reduced. In `2 100000 2` it is reduced:

| Round | Exponent before | Lowest bit | `result` | New `square` |
|---|---|---|---|---|
| start | | | 1 | 100000 |
| 1 | 2 (`10`) | 0 | 1 | 10^10, remainder 999999946 |
| 2 | 1 (`1`) | 1 | 999999946 | 3600 |

10^10 = 9 · 1000000006 + 999999946. So 9 · 1000000006 factors are dropped, and e = 999999946 is left. The outer power then takes 30 rounds and prints 291251492. This is the same number as in Approach 2, which never used the theorem.

#### Java code

```java title="Approach 3: reduce the exponent modulo p − 1 (recommended)"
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
            int a = read(in), b = read(in), c = read(in);
            long e = power(b, c, MOD - 1);                  // b^c, as far as the exponent of a matters
            out.append(power(a, e, MOD)).append('\n');
        }
        System.out.print(out);
    }

    /** base^e modulo mod. */
    static long power(long base, long e, long mod) {
        long result = 1, square = base % mod;
        while (e > 0) {
            if ((e & 1) == 1) result = result * square % mod;
            square = square * square % mod;
            e >>= 1;
        }
        return result;
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

#### Time complexity

**O(log c + log p)** for one line, and **O(n · (log c + log p))** in total. The inner power has at most 30 rounds, because c < 2^30. The outer one has at most 30 rounds, because e < p − 1 < 2^30. Each of them needs at most 59 multiplications, so a line costs at most 118. For 10^5 lines that is 1.18 · 10^7 multiplications with a remainder. By the rough rule of 10^8 steps per second, that is around a tenth of a second.

#### Space complexity

**O(1)** besides the output text.

## 5. Comparison table

n = number of lines, L = number of binary digits of b^c, p = 10^9 + 7. Nothing here depends on chance, so expected and worst case are the same. For Approach 1, only the outer power is counted; computing b^c comes on top.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Write down the exponent (too slow) | O(n · L) and more, L ≈ c log b | O(n · L) and more | O(L) |
| 2. Raise to the power b, c times (too slow) | O(n · c · log b) | O(n · c · log b) | O(1) |
| 3. Reduce the exponent modulo p − 1 | O(n · (log c + log p)) | O(n · (log c + log p)) | O(1) |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Write down the exponent (too slow) | Follows the definition | Up to 3 · 10^10 binary digits | For checking small cases |
| 2. Raise to the power b, c times (too slow) | Small numbers, no theorem; right for every modulus | Up to 10^9 rounds per line | If c is small, or if the modulus is unknown or not prime |
| 3. Reduce the exponent modulo p − 1 | Two short calls | Needs a prime modulus, and a look at a = 0 | The answer |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 3. Start with the size of b^c, so that it's clear why you need more than one fast power. Then show the circle for modulus 7.

**Is it optimal?** For this problem nothing is worth gaining below 118 multiplications per line. All lines have to be read anyway, so O(n) is a lower bound.

**When another one is better in practice:** if the modulus is not a prime, p − 1 is the wrong number for the exponent. For small c, Approach 2 is then the safest way. The general solution is in section 10.

**Where to stop:** after Approach 3, with the case a = 0 explained. Don't add special cases to the code that you can't justify. Each one is a chance to break 0^0.

## 7. Interview script: code it and test it

### What I say while coding

> "`power` gets the modulus as a parameter, because I need two different ones."

> "The inner call uses `MOD - 1`, the outer one uses `MOD`. I say it aloud, because these are easy to swap."

> "The products stay below about 10^18 in both calls, so `long` is enough."

> "`base % mod` at the start isn't needed for these limits. I keep it, because the function is then right for any base."

> "No special case for zeros. `power` returns 1 for the exponent 0, and I've checked that a reduced exponent of 0 is a real 0."

### Testing out loud

**A normal case, `3 4 5`:** e = 1024, which is smaller than p − 1. The outer power gives 763327764, as in the example.

**An exponent larger than p − 1, `2 100000 2`:** e = 999999946, and the output is 291251492. Approach 2 gives the same without the theorem.

**a = 0 and the exponent is 0, `0 0 5`:** the inner power has base 0 and exponent 5, so e = 0. The outer loop doesn't run. It prints 1. Correct.

**a = 0 and a positive exponent, `0 7 3`:** e = 343. The outer base is 0, so it prints 0. Correct. The same for **`0 500000003 2`**: here e is 500000003 and not 0, so it prints 0.

**b = 0 and c = 0, `7 0 0` and `0 0 0`:** e = 1 in both cases. The outputs are 7 and 0. Correct, as 0^(0^0) = 0^1 = 0.

**c = 0 with b > 0, `7 5 0` and `0 5 0`:** e = 1 again. The outputs are 7 and 0. Correct.

**All three at 10^9:** e = 736496918, and it prints 497489713. I can't check that by hand. My tests compare it with `BigInteger.modPow`.

**Official tests:** the site stores 7 of the 13 CSES tests. In five of them, all numbers are at most 10. One has the single line `140306 140306 140306`, and one is `0 0 0`. All programs on this page pass all seven. As this is little, my own tests also compare the programs with exact exponents of up to 5000 binary digits. Approach 3 also runs on 100,000 lines with large numbers.

## 8. Time plan for the interview

In a 45-minute interview, plan about 25 minutes and leave the rest for follow-ups.

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 3 min | Order of the powers, 0^0, size of b^c |
| Fast power | 4 min | Recap, one function with a modulus |
| The circle | 5 min | Remainders of powers modulo 7, the role of p − 1 |
| Reason | 5 min | Proof or a clear statement of Fermat's theorem |
| Code | 4 min | Two calls, two moduli |
| Zeros | 4 min | All cases with a = 0, b = 0, c = 0 |
| Follow-ups | 20 min | Other moduli, taller towers |

**Where the time should go:** into the step from "the powers repeat" to "modulo p − 1", and into a = 0. The code is short.

**If you get stuck:**

1. Take a tiny prime such as 5 or 7, and write the rows of powers for all bases. The column of ones is at p − 1.
2. If you remember the theorem but not the proof, say so. Then state precisely what it needs: p is prime, and a is not a multiple of p.
3. If you're not sure whether it's p or p − 1, test 2^8 modulo 7. With 8 mod 6 = 2 you get 4, which is right.

## 9. Interviewer challenges

### About the theorem and its limits

#### Why is the inner modulus p − 1 and not p?

**What they are testing:** whether you understand the two roles of the numbers.

**How to reason:** ask after how many factors the power is back at 1.

**What I say:** "The remainder modulo p is for values that are multiplied. The exponent counts steps on a circle. After p − 1 steps I'm back at 1, so only the number of steps modulo p − 1 matters. With p it goes wrong: for `2 100000 2` the program would print 633381355 instead of 291251492. I tried it. The three official example lines don't show the bug, because their exponents are smaller than p."

**Nuance:** the circle can be shorter than p − 1, for example 3 steps for 2 modulo 7. Its length always divides p − 1, so p − 1 works for every base.

#### What happens for a = 0? Fermat's theorem doesn't hold there.

**What they are testing:** whether you check the conditions of a theorem.

**How to reason:** list what is right and what the program does, both depending on the exponent.

**What I say:** "0^E is 0 for E > 0, and 1 for E = 0. My program looks at the reduced exponent e. The danger is a positive E that is reduced to 0. For that, b^c must be a multiple of 1000000006 = 2 · 500000003. Both factors are primes, so b itself must be a multiple of both. But b is at most 10^9. So it can't happen here."

**Nuance:** with the modulus 998244353 it does happen. There p − 1 = 2^23 · 7 · 17, and b = 238 = 2 · 7 · 17 with c = 23 gives a multiple of p − 1. With that modulus, my program prints 1 for `0 238 23`, but the right answer is 0 (verified). Then I'd need a special case.

#### Isn't a^(b^c) the same as (a^b)^c?

**What they are testing:** care with the notation.

**How to reason:** write the second one as one power.

**What I say:** "No. (a^b)^c is a^(b · c). For `3 4 5` that's 3^20. The program would print 486784380 and not 763327764."

**Nuance:** the first two example lines don't show this mistake. 7^1 = 7 · 1 and 2^2 = 2 · 2.

#### Which property of 10^9 + 7 do you use?

**What they are testing:** whether you know what a different modulus would change.

**How to reason:** go through the proof and mark each place that needs a prime.

**What I say:** "That it's a prime. I use twice that a prime divides a product only if it divides one of the factors. For a modulus like 10 this is false: 10 divides 4 · 5. And 2^9 modulo 10 is 2, not 1."

**Nuance:** for a modulus that is not a prime, there is a theorem of Euler with another number in place of p − 1.

## 10. Follow-up questions the interviewer might ask

**"What if the modulus m is not a prime?"**
If a and m have no common divisor, use φ(m) in place of p − 1. This is the count of numbers from 1 to m that have no common divisor with m. If a and m share a divisor, use this rule: for an exponent E ≥ φ(m), a^E has the same remainder as a^(E mod φ(m) + φ(m)). So you also have to know whether E is that large. Computing φ(m) by trial division takes O(√m), and each line stays at O(log c + log m). O(1) space. I state this theorem of Euler without a proof here.

**"What about a^(b^(c^d))?"**
The same idea once more, but with care. b^(c^d) is needed modulo p − 1, and p − 1 is not a prime. So the previous answer applies, with φ(1000000006) = 500000002. O(log d + log p) time and O(1) space.

**"What if c is as large as 10^18?"**
Nothing changes except the type of c. The inner loop has 60 rounds instead of 30. But read the number with `Long.parseLong`, since `StreamTokenizer` works with `double` and loses digits. O(log c + log p) time, O(1) space.

**"What if the exponent is a product b₁ · b₂ · … · b_k?"**
Multiply the factors modulo p − 1, and then compute one power. O(k + log p) time, O(1) space. A sum in the exponent works in the same way. The case a = 0 must be handled by itself: look whether one of the factors is 0.

**"Can you use this theorem to divide?"**
Yes. a · a^(p − 2) = a^(p − 1), and that has the remainder 1. So multiplying by a^(p − 2) undoes a multiplication by a. O(log p) time, O(1) space. This is the topic of [[cses-binomial-coefficients|Binomial Coefficients]].

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Reducing the exponent modulo p.** All three lines of Example 1 are still right, but `2 100000 2` prints `633381355` instead of 291251492 (verified). Test an exponent above p.
- **Computing (a^b)^c.** `3 4 5` prints `486784380` instead of 763327764 (verified).
- **Returning 0 whenever a = 0.** Then `0 0 5` prints 0 instead of 1 (verified).
- **Using the theorem without its conditions.** It needs a prime modulus and a base that is not a multiple of it. Here a ≤ 10^9 < p leaves only a = 0 as an exception.

### Implementation mistakes

> [!MISTAKE] Using p − 1 in both calls
> With `power(a, e, MOD - 1)` as the outer call, small results are still right: 2187 and 50625. But `3 4 5` prints `785883171` instead of 763327764 (verified).

- **Swapping b and c.** `3 7 1` prints `3` (3^(1^7)) instead of 2187 (verified). The line `15 2 2` can't show it.
- **Adding p − 1 when e is 0.** This is a well-meant repair for a = 0. Here it breaks a right program: `0 0 5` prints 0 instead of 1 (verified).
- **Computing b^c with a `long` loop.** The loop needs c steps, and the value overflows for a large c. The small examples pass (verified).

## 12. Pattern recognition

**The pattern:** a gigantic exponent matters only modulo the length of a repetition. For a prime modulus p, that length divides p − 1.

**Signals in the problem statement:**

- A power, a product or a sum stands inside an exponent.
- The modulus is a prime such as 10^9 + 7.
- The exponent is too large to write down, but easy to compute modulo something.

**Related problems in this list:**

- [[cses-exponentiation|Exponentiation]]: the fast power itself, and why remainders are allowed.
- [[cses-binomial-coefficients|Binomial Coefficients]]: Fermat's theorem used for dividing.
- [[cses-divisor-analysis|Divisor Analysis]]: the product of all divisors has a huge exponent, which is computed modulo p − 1.
- [[cses-counting-necklaces|Counting Necklaces]]: powers and a division modulo p in a counting formula.
- [[cses-fibonacci-numbers|Fibonacci Numbers]]: another sequence of remainders that runs in a circle.

**Takeaway:** values are reduced modulo p, exponents modulo p − 1. And before you use a theorem, look at the inputs that it excludes.

## 13. 60-second revision card

**Key insight:** for a prime p and a not divisible by p, a^(p − 1) has the remainder 1. So only b^c modulo p − 1 matters.

**Invariant:** in `power`, `result · square^e` keeps its remainder, where e is the exponent that is left.

**Complexity:** two fast powers per line, at most 118 multiplications. O(1) space.

**Code skeleton:**

```java title="Exponentiation II with two moduli"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    static final long MOD = 1_000_000_007;

    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        StringBuilder out = new StringBuilder();
        for (int n = read(in); n > 0; n--) {
            int a = read(in), b = read(in), c = read(in);
            out.append(power(a, power(b, c, MOD - 1), MOD)).append('\n');
        }
        System.out.print(out);
    }

    static long power(long square, long e, long mod) {
        long result = 1;
        for (; e > 0; e >>= 1) {
            if ((e & 1) == 1) result = result * square % mod;
            square = square * square % mod;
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

- Inner modulus 1000000006, outer modulus 1000000007.
- a^(b^c) is not (a^b)^c.
- 0^0 = 1, inside and outside.
- a = 0: safe here, because b^c is never a positive multiple of p − 1.

**What to say in one breath:** "The exponent b^c is too long to write down. But modulo a prime p, p − 1 equal factors multiply to 1, by Fermat's little theorem. So I compute b^c modulo p − 1 with a fast power, and then a to that number modulo p with a second one. For a = 0 the theorem doesn't hold, but b is too small for b^c to be a positive multiple of p − 1, so the zeros come out right."
