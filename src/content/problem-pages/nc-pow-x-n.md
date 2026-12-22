---
problemId: nc-pow-x-n
title: Pow(x n)
source: neetcode
sourceUrl: https://leetcode.com/problems/powx-n/
difficulty: medium
patterns: [math-geometry, recursion, divide-and-conquer, bit-manipulation]
relatedLessons: [a1-recursion, a1-time-complexity, a13-powers-of-two, a13-and-or-xor, a14-edge-cases]
companies: []
timeToSolve: 20
---

## 1. Problem restatement

You get a decimal number x and a whole number n. Compute x to the power n, written x^n. That is x multiplied by itself n times. If n is negative, the result is 1 divided by the positive power: x^(−n) = 1 / x^n. And x^0 is 1.

Write the calculation yourself, without `Math.pow`.

**Example 1**

- Input: `x = 2.0`, `n = 10`
- Output: `1024.0`
- Why: ten factors of 2 give 1024.

**Example 2**

- Input: `x = 2.1`, `n = 3`
- Output: `9.261`
- Why: 2.1 · 2.1 = 4.41, and 4.41 · 2.1 = 9.261.

**Example 3**

- Input: `x = 2.0`, `n = -2`
- Output: `0.25`
- Why: 2^(−2) = 1 / 2² = 1/4.

**What the problem statement guarantees**

- −100.0 < x < 100.0
- −2^31 ≤ n ≤ 2^31 − 1, and n is an integer.
- x is not zero, or n > 0. So 0 never has to be divided by.
- −10^4 ≤ x^n ≤ 10^4

## 2. Practice first: try it before reading on

If you have not solved this problem yet, stop here and try it. A first version takes two minutes. Making it fast enough for every allowed n, and right for every allowed n, is the exercise. Everything below this section stays hidden until you ask for it.

**How to practise**

1. Set a timer for 20 minutes and talk out loud.
2. Write the direct version. Count its steps for the largest n.
3. Compute 2^16 by hand with as few multiplications as you can. Then do 2^13.
4. Write the fast version. Test it with n = 13, n = 0, n = −2 and the smallest n that is allowed.

> [!HINT] Hint 1: a small nudge
> Suppose you already know that 2^8 is 256. How many more multiplications do you need for 2^16?

> [!HINT] Hint 2: the kind of tool you need
> Squaring doubles the exponent. So the power for n can be made from the power for half of n. When n is odd, one factor is left over. Each step cuts the exponent in half.

> [!HINT] Hint 3: almost the whole plan
> Handle the sign first: compute the power for the positive exponent, and take 1 divided by it at the end if n was negative. Watch the type: the smallest `int` has no positive partner. For the positive exponent, get the result for half of it with one call, square it, and multiply by x once more if the exponent is odd. The power for 0 is 1.

**Check yourself before revealing the walkthrough**

- [ ] My code gives 8192 for 2^13 and 1 for any x with n = 0
- [ ] It gives 0.0 for x = 2 and n = −2147483648, and it comes back at once
- [ ] I can say how many multiplications it needs for the largest n
- [ ] I use the result for the half twice, but compute it once

## 3. Interview script: understand the problem (≈2 min)

**Me:** I compute x to the power n. x is a decimal number, n is an `int` and may be negative. Is `Math.pow` allowed?

**Interviewer:** No. That's the method you're writing.

**Me:** What about x = 0 with a negative n? That would be a division by zero.

**Interviewer:** It doesn't occur. If x is zero, n is positive.

**Me:** How exact must the result be? With `double`, 2.1^3 isn't exactly 9.261.

**Interviewer:** Small rounding errors are fine.

**Me:** Can the result get too large?

**Interviewer:** The result stays between −10,000 and 10,000.

**Me:** The result, yes. But something in between may still overflow. With n negative, say 2^(−2000), the positive power 2^2000 is too large for a `double`. In Java it becomes `Infinity`, and 1 divided by `Infinity` is 0.0. The true value is so tiny that 0.0 is the right answer for a `double`. Good, that takes care of itself.

**Interviewer:** And the range of n?

**Me:** The full `int` range. Two things follow. First, about two billion multiplications if I do them one by one, which is too slow. Second, −2^31 is allowed, but +2^31 doesn't fit in an `int`. So I can't flip the sign in an `int`. I'll use a `long` for the positive exponent.

### Given constraints

| Constraint | How it shapes the solution |
|---|---|
| −2^31 ≤ n ≤ 2^31 − 1 | One multiplication per step means up to 2^31 ≈ 2.1 · 10^9 of them. And −n overflows for n = −2^31, so the positive exponent goes into a `long`. |
| −100 < x < 100 | x may be negative: the sign of the result depends on whether n is odd. |
| x ≠ 0 or n > 0 | No division by zero, and no 0^0 to decide about. |
| −10^4 ≤ x^n ≤ 10^4 | For a large positive n, \|x\| is close to 1 or below it. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| `Math.pow` is not allowed | I write the multiplications myself. |
| Small rounding errors are accepted | `double` is precise enough. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| A result too small for a `double` may be returned as 0.0 | Such as 2^(−2147483648). |

### Edge cases I will keep in mind

- n = 0: the result is 1.
- n = 1: the result is x.
- Negative n, such as 2^(−2).
- Negative x, with an odd and with an even n.
- n = −2^31, the value without a positive partner.
- x = 0 with a positive n.

## 4. Think out loud: from first idea to best solution

> "Directly: multiply x again and again. Right, but two billion steps in the worst case. Then I notice that squaring doubles the exponent, so I can work with half of n and square the result. That's a recursion with about 32 levels. The same idea works in a loop if I read the exponent bit by bit."

### Approach 1: Multiply n times (too slow)

#### What I say out loud

> "The definition says: multiply x by itself n times. So I start with 1 and multiply. For a negative n, I do it with the positive exponent and take 1 divided by the result. It's correct, and I'll use it to check the fast versions. But for the largest n it takes more than two billion multiplications."

#### Intuition

This is the definition written as a loop. Starting with 1 makes n = 0 come out right, because then the loop does not run.

#### Algorithm

1. `times` = the absolute value of n, as a `long`.
2. Start with 1 and multiply by x, `times` times.
3. If n is negative, return 1 divided by the product. Otherwise return the product.

#### Why it is correct

After i rounds, the product is x^i. So after `times` rounds it is the positive power. The last step is the definition of a negative exponent.

#### Dry run

x = 2, n = −3.

| Round | product |
|---|---|
| start | 1 |
| 1 | 2 |
| 2 | 4 |
| 3 | 8 |

n is negative, so the result is 1 / 8 = 0.125.

#### Java code

```java title="Approach 1: multiply n times (only for small exponents)"
class Solution {
    public double myPow(double x, int n) {
        double positive = multiply(x, Math.abs((long) n));   // |-2^31| does not fit in an int
        return n < 0 ? 1 / positive : positive;
    }

    /** x multiplied "times" times, starting from 1. */
    private static double multiply(double x, long times) {
        double product = 1;
        for (long i = 0; i < times; i++) {
            product *= x;
        }
        return product;
    }
}
```

#### Time complexity

**O(|n|)**: one multiplication per step, up to 2,147,483,648. One such run took about 2.5 seconds on my laptop (OpenJDK 17). That is for a single call, so it is too slow for a judge with many tests.

#### Space complexity

**O(1)**: one product and a counter.

#### The bridge to the next approach

> "For 2^16 I would never do sixteen steps by hand. I'd say 2, 4, 16, 256, 65536: four squarings. Each squaring doubles the exponent. The slow loop only ever adds one to it. So I should go from the half to the whole in one step."

### Approach 2: Halve the exponent, with recursion

#### What I say out loud

> "To get x to the power e, I first get x to the power e / 2, and square it. If e is odd, the division dropped one factor, so I multiply by x once more. The exponent halves with each call, so there are only about 32 calls. The important thing is to make one call and use its result twice."

#### Intuition

Write the factors in a row and fold the row in the middle.

```text
e = 6     x x x | x x x           half = x^3     x^6 = half · half

e = 13    x x x x x x | x x x x x x | x
          half = x^6                             x^13 = half · half · x
```

Both halves are the same, so one calculation is enough for them. With an odd number of factors, one is left over.

**[[a1-recursion|Recursion]]** fits here, because the half is the same question with a smaller exponent.

```mermaid title="The calls for 2^13: one call per level, and the results on the way back"
flowchart LR
    A["e = 13"] -->|"calls"| B["e = 6"]
    B -->|"calls"| C["e = 3"]
    C -->|"calls"| D["e = 1"]
    D -->|"calls"| E["e = 0"]
    E -->|"1"| D
    D -->|"2"| C
    C -->|"8"| B
    B -->|"64"| A
```

There is a chain and not a tree, because every call asks only once.

#### Algorithm

1. Compute `power(x, e)` with e = the absolute value of n as a `long`. If n is negative, return 1 divided by it.
2. `power(x, 0)` is 1.
3. Otherwise `half = power(x, e / 2)`. Integer division drops the remainder.
4. Return `half · half` if e is even, and `half · half · x` if e is odd.

#### Why it is correct

By induction on e. For e = 0 the result is 1, which is right. For a larger e, assume that `half` is x^(e/2), rounded down.

- If e is even, e = 2 · (e / 2), so squaring gives x^e.
- If e is odd, e = 2 · (e / 2) + 1, so squaring gives x^(e−1), and one more factor gives x^e.

Each call has a smaller exponent, so the calls reach 0.

#### Dry run

x = 2, n = 13.

| Call | half | e odd? | Returns |
|---|---|---|---|
| e = 0 | | | 1 |
| e = 1 | 1 | yes | 1 · 1 · 2 = 2 |
| e = 3 | 2 | yes | 2 · 2 · 2 = 8 |
| e = 6 | 8 | no | 8 · 8 = 64 |
| e = 13 | 64 | yes | 64 · 64 · 2 = 8192 |

The rows are in the order in which the calls return.

#### Java code

```java title="Approach 2: halve the exponent, with recursion"
class Solution {
    public double myPow(double x, int n) {
        double positive = power(x, Math.abs((long) n));   // |-2^31| does not fit in an int
        return n < 0 ? 1 / positive : positive;
    }

    /** x to the power e, for e >= 0. */
    private static double power(double x, long e) {
        if (e == 0) {
            return 1;
        }
        double half = power(x, e / 2);           // one call, used twice
        if (e % 2 == 0) {
            return half * half;
        }
        return half * half * x;                  // odd: one factor was lost in e / 2
    }
}
```

#### Time complexity

**O(log |n|)**. The exponent halves with each call, so there are at most 33 calls, with one or two multiplications each. For n = 2^31 − 1 that makes 62 multiplications instead of 2,147,483,647.

#### Space complexity

**O(log |n|)** on the call stack: up to 33 calls wait at the same time. That is no risk for a stack overflow.

#### The bridge to the next approach

> "This is fast, and I could stop here. It uses a little stack memory, and an interviewer may ask for a loop. What does the recursion do on the way back? It squares at every level, and multiplies by x where e was odd. Odd or even is the last bit of e. So the bits of the exponent decide everything. Then I can read them in a loop, from the lowest bit up."

### Approach 3: Read the exponent bit by bit (recommended)

#### What I say out loud

> "I keep x, x², x⁴, x⁸ and so on by squaring one variable. The exponent is a sum of powers of two: 13 is 8 + 4 + 1. So x^13 is x^8 · x^4 · x. I go through the bits of the exponent. Where there is a 1, I multiply the result by the current square. That's one loop with constant memory."

#### Intuition

Every whole number is a sum of different powers of two. Its binary form says which ones. Adding exponents means multiplying powers.

```text
13 in binary       1        1        0        1
stands for         8        4        2        1
square           x^8      x^4      x^2      x^1
used?            yes      yes      no       yes

x^13  =  x^8 · x^4 · x^1
```

The loop reads this picture from right to left. `square` moves from x^1 to x^2, x^4, x^8, whether the bit is 1 or not. `result` collects only the marked ones. This method is called **binary exponentiation** or fast power.

#### Algorithm

1. e = the absolute value of n as a `long`. `result = 1`, `square = x`.
2. While e > 0:
   - if the lowest bit of e is 1, `result = result · square`;
   - `square = square · square`;
   - shift e right by one bit.
3. If n is negative, return `1 / result`. Otherwise return `result`.

#### Why it is correct

**The invariant** (true before every round): `result · square^e` is the power that we want.

- **At the start,** `result` is 1, `square` is x and e is the full exponent. So it is 1 · x^e.
- **Lowest bit 0:** e is even. Squaring `square` and halving e leaves `square^e` the same.
- **Lowest bit 1:** one factor `square` moves into `result`, which leaves an even exponent. Then the same happens as before.
- **At the end,** e is 0, so `square^0` is 1, and `result` alone is the power.

The loop ends, because e gets smaller in each round.

**The 20-second version to say to the interviewer:**

> "I write the exponent in binary. One variable runs through x, x squared, x to the fourth, and so on. Whenever the current bit is 1, I multiply it into the result. At every moment, result times square to the remaining exponent is the answer. When the exponent is 0, the result is complete. At most 32 rounds. For negative n I return the reciprocal, and I store the exponent in a `long`, because the smallest `int` can't be negated."

#### Dry run

x = 2, n = 13. In binary, 13 is `1101`.

| Round | e before | Lowest bit | result after | square after | e after |
|---|---|---|---|---|---|
| start | | | 1 | 2 | 13 (`1101`) |
| 1 | `1101` | 1 | 1 · 2 = 2 | 4 | 6 (`110`) |
| 2 | `110` | 0 | 2 | 16 | 3 (`11`) |
| 3 | `11` | 1 | 2 · 16 = 32 | 256 | 1 (`1`) |
| 4 | `1` | 1 | 32 · 256 = 8192 | 65536 | 0 |

Check the invariant after round 2: 2 · 16³ = 2 · 4096 = 8192. Right.

The last squaring, 65536, is never used.

#### Java code

```java title="Approach 3: read the exponent bit by bit (recommended)"
class Solution {
    public double myPow(double x, int n) {
        long e = Math.abs((long) n);             // |-2^31| does not fit in an int
        double result = 1;
        double square = x;                       // x^1, x^2, x^4, x^8, ...
        while (e > 0) {
            if ((e & 1) == 1) {
                result *= square;                // this power of two is part of the exponent
            }
            square *= square;
            e >>= 1;
        }
        return n < 0 ? 1 / result : result;
    }
}
```

#### Time complexity

**O(log |n|)**: one round per bit of the exponent, at most 32, with one or two multiplications each. For n = 2^31 − 1 there are 31 rounds and 62 multiplications.

#### Space complexity

**O(1)**: three variables.

## 5. Comparison table

|n| is the absolute value of the exponent. Nothing here depends on chance, so expected and worst case are the same.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Multiply n times (too slow) | O(\|n\|) | O(\|n\|) | O(1) |
| 2. Halve the exponent, recursion | O(log \|n\|) | O(log \|n\|) | O(log \|n\|) call stack |
| 3. Read the exponent bit by bit | O(log \|n\|) | O(log \|n\|) | O(1) |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Multiply n times (too slow) | It is the definition; good for checking the others | Two billion steps in the worst case | Only as a first sentence |
| 2. Halve the exponent, recursion | Easy to derive and to prove | A little stack memory | If you find it easier to explain; it is a full answer |
| 3. Read the exponent bit by bit | Constant memory; the same code works for modular powers and matrices | You need the invariant to explain it | The answer |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 3. Approach 2 is as good in practice. Give the one that you can explain without hesitation, and mention the other.

**Is it optimal?** With multiplications only, yes in order of growth. One multiplication can at most double the largest exponent you have reached so far. So you need at least log₂ |n| of them. For some exponents there are slightly shorter ways: x^15 takes 5 multiplications instead of the 6 useful ones here. Finding the shortest way is a hard problem of its own and not worth it here.

**In real code:** call `Math.pow`. It is tested, and it also accepts decimal exponents.

**When to stop:** when n = 13, n = 0, a negative n and n = −2^31 are traced. Nothing is left to gain after that.

## 7. Interview script: code it and test it

### What I say while coding

> "First the exponent as a `long`: `Math.abs((long) n)`. The cast has to be inside. If I take the absolute value first, it overflows before it is widened."

> "`result` starts with 1. That's also the right answer for n = 0. `square` starts with x."

> "While e is greater than 0: if the last bit is 1, multiply. Then square, then shift. The multiplication must come before the squaring, because the lowest bit belongs to x itself."

> "At the end, the reciprocal if n was negative."

### Testing out loud

**Normal case:** x = 2, n = 13. The table above: 2, 2, 32, 8192. Correct.

**n = 0:** x = 7. e is 0, so the loop does not run. `result` is 1. Correct.

**n = 1:** x = 7. One round: `result` = 7. Then e is 0. Returns 7. Correct.

**Negative n:** x = 2, n = −2. e = 2, binary `10`. Round 1: bit 0, `square` = 4. Round 2: bit 1, `result` = 4. n is negative, so 1 / 4 = 0.25. Correct.

**Negative x, odd n:** x = −2, n = 3. Round 1: `result` = −2, `square` = 4. Round 2: `result` = −8. Correct. **Even n:** x = −2, n = 4, binary `100`. The first two rounds only square: 4, then 16. Round 3: `result` = 16. Positive. Correct.

**Smallest n:** x = 2, n = −2147483648. e = 2147483648, a 1 followed by 31 zeros. `square` becomes `Infinity` after 10 squarings, because 2^1024 is too large for a `double`. In the last round, `result` = 1 · `Infinity`. Then 1 / `Infinity` = 0.0. The true value is closer to 0 than any `double` other than 0. Correct.

**x = 0:** n = 5. `result` = 0 in the first round, and it stays 0. Correct.

## 8. Time plan for the interview

In a 45-minute interview, plan about 20 minutes.

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 2–3 min | Range of n, negative n, zero, precision |
| Direct version | 2 min | In words, with its two billion steps |
| Find the halving | 3–4 min | 2^16 by hand, then 2^13 |
| Code | 4 min | Recursive or with bits |
| Trace | 4 min | 13, 0, −2, smallest `int` |
| Challenges | 5 min | Two calls instead of one, `long`, precision |
| The rest | about 20 min | Modulus, matrices, or another problem |

**Where the time should go:** the smallest `int`. The fast idea is well known. The overflow is what separates a careful answer from a quick one.

**If you get stuck:**

1. Compute 2^16 by hand and count your multiplications. You will square without thinking.
2. For odd exponents, use 2^13: how do you get there from 2^6?
3. If the version with bits confuses you, write the recursion. It has the same running time.
4. If a test with a negative n fails, check three things: the reciprocal, the type of the exponent, and what `%` gives for negative numbers.

## 9. Interviewer challenges

### About correctness

#### What happens for n = −2147483648?

**What they are testing:** whether you know that the `int` range is not symmetric.

**How to reason:** the largest `int` is 2147483647. So 2147483648 does not exist as an `int`.

**What I say:** "Negating it in an `int` gives the same negative number again. My loop runs while e > 0, so it wouldn't run at all, and 2 to that power would come out as 1.0 instead of 0.0. That's why I widen to `long` first and then take the absolute value."

**Nuance:** `long e = -n;` is still wrong. The negation is done in `int`, and only then is the result widened. It must be `-(long) n`, or `Math.abs((long) n)`.

#### Why do you take the reciprocal at the end and not at the beginning?

**What they are testing:** whether you have thought about rounding.

**How to reason:** compare what is rounded, and how often that error is used again.

**What I say:** "Both are correct. If I replace x by 1/x first, that value is rounded, and the small error is multiplied into every power. At the end, I round only once more. The other side is overflow: the positive power may become `Infinity`. But then the true result is so small that 0.0 is right."

**Nuance:** the difference is tiny. Rounding also builds up in the squarings, whichever way you choose. For x = 1.000000004 and n = 2147483647, this code returns 5377.26280 and `Math.pow` returns 5377.26309. The two differ in the fourth decimal place.

### About complexity

#### What if you write `power(x, e / 2) * power(x, e / 2)`?

**What they are testing:** whether you see that one repeated call destroys the gain.

**How to reason:** count the calls per level: 1, 2, 4, 8, …

**What I say:** "Then each level makes two calls, and the number of calls doubles while the exponent halves. After log n levels there are about n calls. So I'm back at O(n), and slower than the plain loop. The gain comes from using one result twice, not from the halving."

**Nuance:** I counted it for a version that splits e into two parts: 1,999,999 calls for e = 1,000,000. With one call per level there are 21.

#### Is it really O(log n)? A multiplication isn't always O(1).

**What they are testing:** whether you know what your cost model assumes.

**How to reason:** ask how large the numbers get.

**What I say:** "For `double` it is, since every value has 64 bits. With exact big integers, the numbers grow: 2^n has n bits. Then the last multiplications dominate, and the total time is much more than log n steps."

**Nuance:** with a modulus, the numbers stay small, and O(log n) holds again.

## 10. Follow-up questions the interviewer might ask

**"Compute x^n modulo m, with whole numbers."**
Use the same loop, and take the remainder after every multiplication. Remainders below about 3 · 10^9 can be multiplied in a `long` without overflow. O(log n) time, O(1) memory. See [[cses-exponentiation|Exponentiation]].

**"Compute the n-th Fibonacci number for a huge n."**
One step of the sequence is a multiplication with a fixed 2 × 2 matrix. So the n-th number comes from a power of that matrix, and the same loop computes it. O(log n) matrix multiplications, O(1) memory. See [[cses-fibonacci-numbers|Fibonacci Numbers]].

**"n is given as an array of decimal digits."**
Go through the digits from left to right: `result = result^10 · x^digit`. Each step takes a few multiplications. O(d) time for d digits, O(1) memory.

**"Many questions with the same x and different n."**
Store x, x², x⁴, … once: 32 values. Each question then multiplies only the ones that it needs, at most 31 multiplications. O(log N) memory for exponents up to N.

**"The exponent is a decimal number, such as x^0.5."**
Then halving does not work. Use logarithms: x^y = e^(y · ln x), for x > 0. That is what a library does, with great care for rounding. O(1) time.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Calling the halved recursion fast, whatever it does with the halves.** Two calls per level make it O(n) again.
- **Looking only at the size of the result.** The result is at most 10^4, but the positive power in between may be `Infinity`.
- **Forgetting that x can be negative or n can be 0** when making up tests.

### Implementation mistakes

Every result below comes from running the mistake.

> [!MISTAKE] Negating in an `int`
> With `int e = Math.abs(n)`, the call for x = 2 and n = −2147483648 returns 1.0. Right is 0.0. All small tests pass.

> [!MISTAKE] Squaring before multiplying
> If `square *= square` stands above the check of the bit, every used power has twice the exponent. 2^13 becomes 67,108,864, which is 2^26.

- **Forgetting the reciprocal:** 2^(−2) gives 4.0.
- **Forgetting the extra factor for odd e** in the recursion: every call returns 1.0. The factor x comes into the result only through that line.
- **Using e == 1 as the only base case:** for n = 0 the calls never stop, and the program ends with a `StackOverflowError`.
- **Checking `n % 2 == 1` with a negative n:** in Java, −3 % 2 is −1, so the check fails for every negative odd number. With a positive exponent this problem disappears.

## 12. Pattern recognition

**The pattern:** divide and conquer with one smaller problem. The result for half the size is used twice. This turns n steps into log n steps.

**Signals in the problem statement:**

- The same operation is applied n times, and n is far too large for a loop.
- The operation can be grouped freely: (a · b) · c = a · (b · c). That holds for numbers, remainders and matrices.
- A range such as −2^31 to 2^31 − 1: look for the overflow.

**Related problems in this list:**

- [[cses-exponentiation|Exponentiation]]: the same loop with a modulus.
- [[cses-fibonacci-numbers|Fibonacci Numbers]]: the same loop with matrices.
- [[nc-sqrt-x|Sqrt(x)]]: another arithmetic function in O(log x), by halving a range.
- [[cses-tower-of-hanoi|Tower of Hanoi]]: the opposite case, where two smaller calls are needed and the work doubles.

**Takeaway:** if you need the same smaller result twice, compute it once and store it. That one variable is the difference between O(n) and O(log n).

## 13. 60-second revision card

**Key insight:** squaring doubles the exponent. The bits of n say which of x, x², x⁴, x⁸, … belong to the result.

**Invariant:** `result · square^e` is always the wanted power.

**Complexity:** O(log |n|) time, at most 32 rounds. O(1) memory, or O(log |n|) for the recursion.

**Code skeleton:**

```java title="Pow(x, n) in one loop" fragment="public double myPow(double x, int n)"
long e = Math.abs((long) n);
double result = 1, square = x;
while (e > 0) {
    if ((e & 1) == 1) result *= square;
    square *= square;
    e >>= 1;
}
return n < 0 ? 1 / result : result;
```

**Main traps:**

- Widen to `long` before you negate.
- Multiply first, then square.
- In the recursion, one call and not two.
- n = 0 gives 1.

**What to say in one breath:** "I square x again and again and multiply those powers into the result where the exponent has a 1 bit. That takes at most 32 rounds instead of two billion steps. The exponent goes into a `long`, because the smallest `int` has no positive partner, and for a negative n I return the reciprocal."
