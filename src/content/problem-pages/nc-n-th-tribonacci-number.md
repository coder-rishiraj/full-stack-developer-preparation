---
problemId: nc-n-th-tribonacci-number
title: N-th Tribonacci Number
source: neetcode
sourceUrl: https://leetcode.com/problems/n-th-tribonacci-number/
difficulty: easy
patterns: [1d-dp, dynamic-programming, recursion, math]
relatedLessons: [a11-tabulation, a11-1d-dp, a11-memoization, a1-recursion, a1-time-complexity]
companies: []
timeToSolve: 15
---

## 1. Problem restatement

The Tribonacci numbers T0, T1, T2, … begin with 0, 1, 1. Every later number is the sum of the three numbers before it. So the sequence goes 0, 1, 1, 2, 4, 7, 13, 24, … You are given n. Return the number Tn.

**Example 1** (a LeetCode example)

- Input: `n = 4`
- Output: `4`
- Why: T3 = 0 + 1 + 1 = 2, and T4 = 1 + 1 + 2 = 4.

**Example 2** (an extra example)

- Input: `n = 5`
- Output: `7`
- Why: T5 = T2 + T3 + T4 = 1 + 2 + 4 = 7.

**What the problem statement guarantees**

- 0 ≤ n ≤ 37.
- The answer fits in a 32-bit integer, so it is at most 2^31 − 1.

## 2. Practice first: try it before reading on

If you have not solved this yet, stop here and try. The rule is given, so there is nothing to discover about it. The exercise is to turn a rule into a loop without a mistake at the beginning or at the end.

**How to practise**

1. Set a timer for 15 minutes and talk out loud.
2. Write the numbers T0 to T8 on paper. Notice which numbers you look at while you write the next one.
3. Turn the definition directly into code. Estimate its speed for n = 37.
4. Write a version that needs only a few steps.
5. Test it with n = 0, 1, 2 and 3 before anything larger.

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> When you write the sequence on paper, you never compute a number twice. Does your program do that too?

> [!HINT] Hint 2: the kind of tool you need
> Go forwards, from the small numbers to the large ones. For the next number you need the three latest ones, and nothing before them.

> [!HINT] Hint 3: almost the whole plan
> Return 0 for n = 0. Otherwise begin with three variables 0, 1, 1. For i from 3 to n: compute their sum, let each variable take over the value of its right neighbour, and put the sum into the last one. Return the last variable.

**Check yourself before revealing the walkthrough**

- [ ] n = 0 gives 0, n = 1 gives 1, n = 2 gives 1
- [ ] n = 4 gives 4, and n = 25 gives 1389537
- [ ] n = 37 gives 2082876103, without a negative number
- [ ] My loop runs exactly n − 2 times for n ≥ 2

## 3. Interview script: understand the problem (≈2 min)

**Me:** The sequence starts with T0 = 0, T1 = 1, T2 = 1. After that, each number is the sum of the three before it. The index starts at 0, so T3 is the first number that I have to compute?

**Interviewer:** Yes. T3 is 2.

**Me:** And n can be 0?

**Interviewer:** Yes, from 0 to 37.

**Me:** 37 is a strange limit. I guess it's because of `int`. Let me check. The numbers grow by a factor of about 1.84 per step. T37 should be about 2 billion then, and T38 too large.

**Interviewer:** That's right. The answer is guaranteed to fit.

**Me:** So I can return an `int`. But I should take care not to compute T38 on the way, or at least not to use it. Let me write down the first numbers.

```text
n      0   1   2   3   4   5    6    7    8
T_n    0   1   1   2   4   7   13   24   44
                   |___________|
                     2 + 4 + 7 = 13
```

**Me:** While I write, I only look at the three latest numbers. I'll come back to that.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| 0 ≤ n ≤ 37 | At most 35 rounds of a loop. n = 0, 1 and 2 are given values and need care. |
| The answer fits in a 32-bit integer | `int` is enough for the result: T37 = 2,082,876,103. T38 = 3,831,006,429 would not fit. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| The index starts at 0 | n = 4 means the fifth number of the sequence. |
| T3 is the first number to compute | The loop starts at 3 and runs up to and including n. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| The method is called for one n at a time | For very many calls I would store all 38 numbers once. |
| Speed is not the difficulty for n ≤ 37 | I should prefer a short, safe program to a clever one. |

### Edge cases I will keep in mind

- The three given values: n = 0, n = 1, n = 2.
- The first computed value: n = 3.
- The largest input: n = 37, close to the largest `int`.

## 4. Think out loud: from first idea to best solution

> "The definition is a recursion, so I can type it in. But it computes the same numbers many times. On paper I go forwards and write a list. The program can do this too. And from the list I only need three numbers."

### Approach 1: Type in the definition (too slow for the largest n)

#### What I say out loud

> "Tn is the sum of T(n − 1), T(n − 2) and T(n − 3). The method calls itself three times and adds. For n = 0 it returns 0, and for 1 and 2 it returns 1. That's right by definition. I'm worried about the number of calls."

#### Intuition

A method that calls itself is called **recursive**. The lesson [[a1-recursion|Recursion]] explains how the calls wait for each other. Here are all calls for n = 5.

```mermaid title="All calls of ask(5)"
flowchart TD
    A["ask(5) = 7"] --> B["ask(4) = 4"]
    A --> C["ask(3) = 2, again"]
    A --> D["ask(2) = 1"]
    B --> E["ask(3) = 2"]
    B --> F["ask(2) = 1"]
    B --> G["ask(1) = 1"]
    E --> H["ask(2) = 1"]
    E --> I["ask(1) = 1"]
    E --> J["ask(0) = 0"]
    C --> K["ask(2) = 1"]
    C --> L["ask(1) = 1"]
    C --> M["ask(0) = 0"]
```

Notice that `ask(3)` is computed twice, and `ask(2)` appears four times. On paper, nobody would write T3 twice.

#### Algorithm

1. If n is 0, return 0. If n is 1 or 2, return 1.
2. Otherwise return `ask(n - 1) + ask(n - 2) + ask(n - 3)`.

#### Why it is correct

It is the definition, word for word. For n ≥ 3 all three smaller indices are at least 0. Each call has a smaller index, so the calls come to an end at 0, 1 or 2.

#### Dry run

n = 5, in the order in which the results are finished.

| Finished call | Calculation | Result |
|---|---|---|
| `ask(3)`, inside `ask(4)` | 1 + 1 + 0 | 2 |
| `ask(4)` | `ask(3)` + `ask(2)` + `ask(1)` = 2 + 1 + 1 | 4 |
| `ask(3)`, second time | 1 + 1 + 0 | 2 |
| `ask(5)` | 4 + 2 + 1 | 7 |

Together with the calls for 0, 1 and 2 there are 13 calls. It returns 7.

#### Java code

```java title="Approach 1: type in the definition (only for small n)"
class Solution {
    public int tribonacci(int n) {
        return ask(n);
    }

    private static int ask(int n) {
        if (n == 0) return 0;
        if (n <= 2) return 1;                               // T1 = T2 = 1
        return ask(n - 1) + ask(n - 2) + ask(n - 3);
    }
}
```

#### Time complexity

**About O(1.84^n)**, exponential. Each call for n ≥ 3 starts three more, so the number of calls follows nearly the same rule as the sequence itself: 1 + the calls for the three smaller indices.

I counted 128,287 calls for n = 20, and 56,843,233 for n = 30. For n = 37 the rule gives 4,047,854,365 calls. At a rough 10^8 simple steps per second, that is about 40 seconds for one answer.

#### Space complexity

**O(n)** for the call stack: `ask(n)`, `ask(n - 1)`, … down to 2 are open at the same time.

#### The bridge to the next approach

> "Four billion calls, for 38 different numbers. I could store each result when it's computed for the first time. That's called memoization, and it would work well: [[a11-memoization|the lesson]] uses it for Fibonacci numbers. But here I don't have to discover any order. The definition tells me that small indices come first. So I go straight to a list that I fill from left to right."

### Approach 2: Write the list from left to right

#### What I say out loud

> "`t[i]` is the number T_i. I put in the first three, and then fill from 3 to n. Each entry is the sum of the three before it. The answer is the last entry. For n = 0 and n = 1 the list is too short for three starting values, so I answer these first."

#### Intuition

This is what I did on paper. A table that is filled in order, from the known values to the wanted one, is the basic form of **dynamic programming**. It is called [[a11-tabulation|tabulation]]. In other problems of this kind, the hard part is to find the rule. Here the rule is a gift.

#### Algorithm

1. Return 0 for n = 0, and 1 for n = 1 and n = 2.
2. Make an array `t` with n + 1 places. Set `t[1]` and `t[2]` to 1. `t[0]` is 0 already.
3. For i from 3 to n: `t[i] = t[i - 1] + t[i - 2] + t[i - 3]`.
4. Return `t[n]`.

#### Why it is correct

When the loop comes to i, the entries 0 to i − 1 are right. That is true at the start for i = 3. In each round the definition is used once with right values, so the new entry is right too. The loop includes n.

#### Dry run

n = 5.

| i | Added | `t` after |
|---|---|---|
| start | | `0 1 1 . . .` |
| 3 | 1 + 1 + 0 = 2 | `0 1 1 2 . .` |
| 4 | 2 + 1 + 1 = 4 | `0 1 1 2 4 .` |
| 5 | 4 + 2 + 1 = 7 | `0 1 1 2 4 7` |

It returns `t[5]` = 7.

#### Java code

```java title="Approach 2: write the list from left to right"
class Solution {
    public int tribonacci(int n) {
        if (n == 0) return 0;
        if (n <= 2) return 1;
        int[] t = new int[n + 1];                           // t[i] = T_i, t[0] = 0 already
        t[1] = 1;
        t[2] = 1;
        for (int i = 3; i <= n; i++) t[i] = t[i - 1] + t[i - 2] + t[i - 3];
        return t[n];
    }
}
```

#### Time complexity

**O(n)**: n − 2 rounds with two additions each. For n = 37 that is 35 rounds and 70 additions.

#### Space complexity

**O(n)** for the array with n + 1 numbers.

#### The bridge to the next approach

> "When I compute `t[i]`, I read three entries. The entries before them are never read again. So three variables can do the work of the array."

### Approach 3: Three variables (recommended)

#### What I say out loud

> "a, b and c are three neighbours in the sequence. At the start they are T0, T1 and T2. In each round I compute the sum. Then everything moves one place: a becomes b, b becomes c, and c becomes the sum. After the round for i, c is T_i."

#### Intuition

A window with three places slides along the sequence.

```text
sequence    0   1   1   2   4   7   13
start      [a   b   c]                       c = T2
i = 3          [a   b   c]                   c = T3
i = 4              [a   b   c]               c = T4
i = 5                  [a   b   c]           c = T5 = 7
```

Notice that c is always the newest number. So the loop stops exactly when c is Tn.

#### Algorithm

1. If n is 0, return 0.
2. `a = 0`, `b = 1`, `c = 1`.
3. For i from 3 to n: `next = a + b + c`. Then `a = b`, `b = c`, `c = next`, in this order.
4. Return `c`.

#### Why it is correct

**Invariant:** after the round for i, a, b and c are T(i − 2), T(i − 1) and T(i). Before the loop this is true with i = 2. In a round, `next` is the sum of the three values, so by definition the next number. The three assignments move the window by one.

For n = 1 and n = 2 the loop does not run, and c = 1 is the right answer for both. Only n = 0 needs its own line.

**The 20-second version to say to the interviewer:**

> "I keep the last three numbers, beginning with 0, 1, 1. In each round I add them and shift by one. After the round for i, the newest one is T_i. So after n − 2 rounds I return it. That's linear time and constant space, and for n up to 37 it's at most 35 rounds."

#### Dry run

n = 5.

| i | `next` | a | b | c |
|---|---|---|---|---|
| start | | 0 | 1 | 1 |
| 3 | 0 + 1 + 1 = 2 | 1 | 1 | 2 |
| 4 | 1 + 1 + 2 = 4 | 1 | 2 | 4 |
| 5 | 1 + 2 + 4 = 7 | 2 | 4 | 7 |

It returns c = 7.

#### Java code

```java title="Approach 3: three variables (recommended)"
class Solution {
    public int tribonacci(int n) {
        if (n == 0) return 0;
        int a = 0, b = 1, c = 1;                            // T0, T1, T2
        for (int i = 3; i <= n; i++) {
            int next = a + b + c;                           // T_i
            a = b;
            b = c;
            c = next;
        }
        return c;                                           // also right for n = 1 and n = 2
    }
}
```

#### Time complexity

**O(n)**: n − 2 rounds for n ≥ 3, with two additions and three assignments each.

#### Space complexity

**O(1)**: four numbers and the loop counter.

#### The bridge to the next approach

> "For n ≤ 37 I'm done. There is one more idea, for a different situation. Each round does the same thing to the three numbers: the same additions, the same shift. If n were huge, I could ask: can I find one step that does the work of two rounds? And then one that does four, and eight?"

### Alternative: Double the step with a matrix (for huge n, not for 37)

#### What I say out loud

> "One round changes (c, b, a) into (a + b + c, c, b). Such a change can be written as a 3 × 3 table of numbers, a **matrix**. If I multiply the matrix by itself, I get the matrix for two rounds. Again, and I have four rounds. With these doubled steps I can build any n in about log₂ n steps. For n = 37 this is more work than the loop, and I'd say so."

#### Intuition

Each row of the matrix says how one new number is made from the old ones.

```text
                 old c  old b  old a
new c = T(i+1)     1      1      1        the sum of all three
new b = T(i)       1      0      0        the old c
new a = T(i-1)     0      1      0        the old b
```

Multiplying two such matrices means "do the first change, then the second". So the matrix M does one round, M · M does two, and M^n does n rounds. The start is (c, b, a) = (T2, T1, T0). After n rounds, the last number is Tn. So the last row of M^n is enough.

The power is computed like the power of a number in [[nc-pow-x-n|Pow(x, n)]]: write n as a sum of powers of two, and multiply the matching matrices. 5 = 4 + 1, so M^5 = M^4 · M.

#### Algorithm

1. `step` = the matrix M, `total` = the matrix that changes nothing (ones on the diagonal).
2. While `left` (at the start n) is greater than 0: if `left` is odd, multiply `total` by `step`. Then multiply `step` by itself, and halve `left`.
3. The start is (1, 1, 0). So Tn is the last row of `total`, first entry plus second entry.

#### Why it is correct

- **One step is right:** the three rows are the three assignments of Approach 3.
- **Doubling is right:** matrix multiplication is associative, so M^4 can be built as (M²)².
- **Invariant:** `total` · `step`^`left` is always M^n. If `left` is odd, one `step` moves into `total`. Squaring `step` and halving `left` keep the product the same. At the end `left` is 0, so `total` is M^n.
- **n = 0:** the loop does not run. The last row is (0, 0, 1), and the result is 0. No special case is needed.

#### Dry run

n = 5. Rows are separated by a slash.

| `left` | Odd? | `total` after | `step` after |
|---|---|---|---|
| 5 | yes, take M | `1 1 1 / 1 0 0 / 0 1 0` | M²: `2 2 1 / 1 1 1 / 1 0 0` |
| 2 | no | unchanged | M⁴: `7 6 4 / 4 3 2 / 2 2 1` |
| 1 | yes, take M⁴ | M⁵: `13 11 7 / 7 6 4 / 4 3 2` | M⁸, not used |

The last row of `total` is 4 3 2. The result is 4 · 1 + 3 · 1 + 2 · 0 = 7.

#### Java code

```java title="Alternative: double the step with a matrix"
class Solution {
    public int tribonacci(int n) {
        long[][] step = {{1, 1, 1}, {1, 0, 0}, {0, 1, 0}};  // (c, b, a) -> (a + b + c, c, b)
        long[][] total = {{1, 0, 0}, {0, 1, 0}, {0, 0, 1}}; // zero steps: nothing changes
        for (int left = n; left > 0; left /= 2) {
            if (left % 2 == 1) total = multiply(total, step);
            step = multiply(step, step);                    // twice as many steps at once
        }
        // The start is (T2, T1, T0) = (1, 1, 0). The last row gives T_n.
        return (int) (total[2][0] + total[2][1]);
    }

    private static long[][] multiply(long[][] p, long[][] q) {
        long[][] r = new long[3][3];
        for (int i = 0; i < 3; i++) {
            for (int j = 0; j < 3; j++) {
                for (int k = 0; k < 3; k++) r[i][j] += p[i][k] * q[k][j];
            }
        }
        return r;
    }
}
```

#### Time complexity

**O(3³ · log n)**, or O(log n) for the fixed size 3. The loop halves `left`, so it runs about log₂ n times, with one or two matrix products of 27 multiplications each.

An honest comparison for n = 37: I counted 9 matrix products, so 243 multiplications. The loop of Approach 3 needs 70 additions. So the matrix **loses** for every n that is allowed here.

#### Space complexity

**O(1)**: a few 3 × 3 matrices, whatever n is.

Note on the number range: the program squares `step` once more than necessary. For n ≤ 37 the largest entry in any `step` is 53,560,898,629,395,777, which fits in a `long` but not in an `int`. For much larger n even `long` overflows. Then the problem has to ask for a result modulo some number.

## 5. Comparison table

n = the index of the wanted number. No approach depends on chance.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Type in the definition | O(1.84^n) | O(1.84^n) | O(n) call stack |
| 2. Write the list | O(n) | O(n) | O(n) |
| 3. Three variables | O(n) | O(n) | O(1) |
| Alternative: matrix | O(log n) | O(log n) | O(1) |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Type in the definition | Reads like the problem statement | 4 billion calls for n = 37 | Only as a first sentence |
| 2. Write the list | Easy to check; has all numbers up to n | Short lists need special cases | If many of the numbers are needed |
| 3. Three variables | Short, fast, constant memory | The order of the assignments matters | The answer |
| Alternative: matrix | Works for n = 10^18 with a modulus | More code; slower than the loop for n ≤ 37 | If n is huge |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 3. Mention the recursion in one sentence, and say why you don't write it.

**Is it optimal?** For n ≤ 37 nothing practical is gained by more. In theory, the matrix needs fewer steps for large n. Counting only the growth rate, O(log n) beats O(n). But with 27 multiplications per product, it does not pay off at this size.

**When another one is better in practice:** if the method is called millions of times, compute all 38 numbers once and store them. Then each call is one array access.

**Where to stop:** when n = 0, 1, 2, 3 and 37 are checked. Say one sentence about the matrix if you are asked for a faster method. Don't write it without being asked.

## 7. Interview script: code it and test it

### What I say while coding

> "n = 0 is the only input where the answer isn't in c at the start. So it gets its own line."

> "a, b, c are T0, T1, T2. The loop starts at 3, because T3 is the first number I compute, and it includes n."

> "I store the sum in `next` first. If I changed c directly, the old value of c would be missing for b."

### Testing out loud

**A normal case, n = 5:** `next` is 2, 4, 7. It returns 7. Correct.

**n = 0:** the first line returns 0. Correct.

**n = 1:** the loop starts at 3 and does not run. c is 1. Correct.

**n = 2:** again no round. c is 1. Correct.

**n = 3:** one round, 0 + 1 + 1 = 2. It returns 2. Correct.

**n = 37:** 35 rounds. It returns 2082876103, which is below 2,147,483,647. The program never computes T38, so nothing overflows. Correct.

There are only 38 possible inputs. My tests run every one of them and compare with exact numbers.

## 8. Time plan for the interview

This is a warm-up. It will not fill 45 minutes, and a second question usually follows.

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 2 min | Index from 0, range of n, `int` |
| Recursion and its cost | 4 min | Repeated calls, growth |
| Loop | 5 min | Three variables, invariant |
| Test | 4 min | n = 0, 1, 2, 3, 37 |
| Questions about it | 10 min | Overflow, huge n, many calls |
| Second problem | 20 min | Often a similar one without a given rule |

**Where the time should go:** into the small values. Whoever fails here fails at n = 0, 1 or 2.

**If you get stuck:**

1. Write the list version. It is hard to get wrong, and it can be shortened later.
2. If the result is shifted by one, write c next to i for the first two rounds.
3. If you forget the matrix, remember the question: "how do I do two rounds at once?"

## 9. Interviewer challenges

### About the range and the method

#### Why is the limit 37? What would happen for 38?

**What they are testing:** whether you connect limits with data types.

**How to reason:** how large is the largest `int`, and how fast do the numbers grow?

**What I say:** "T37 is 2,082,876,103. The largest `int` is 2,147,483,647, so it fits with little room. T38 is 3,831,006,429. In an `int` it would wrap around and become negative. With `long` I could go further, but the result type of the method would have to change."

**Nuance:** Java does not report an overflow of `int`. `Math.addExact` does: it throws an `ArithmeticException`.

#### Can you get rid of the special case for n = 0?

**What they are testing:** whether you can move a loop without breaking it.

**How to reason:** which variable is right for n = 0? What must happen in every round so that it stays right?

**What I say:** "Yes. I run the round n times and return a instead of c. At the start a is T0, and after n rounds a is Tn. But then c runs ahead: for n = 37 it would be T39, which doesn't fit in an `int`. In Java the result in a is still right, because a only takes over older values. I ran it, and a is 2082876103, while b and c are negative. I still prefer the version that never overflows."

**Nuance:** in C or C++ an overflow of a signed number is undefined behaviour, so there the shorter version would really be wrong.

#### Isn't the matrix method always better, because log n is smaller than n?

**What they are testing:** whether you can read a growth rate with common sense.

**How to reason:** count the real operations for the largest allowed n.

**What I say:** "Not for small n. For n = 37, I count 243 multiplications for the matrix and 70 additions for the loop. Big O hides the factor 27. For n = 10^18 the loop would never finish, and the matrix needs about 60 squarings. So it depends on n, and here n is small."

**Nuance:** for huge n the exact numbers get very long, about 0.88 · n bits. So huge n only makes sense together with a modulus.

## 10. Follow-up questions the interviewer might ask

**"What if the method is called a million times?"**
Fill a static array with all 38 numbers once. After that, each call reads one entry. O(1) time per call, O(38) space.

**"Compute Tn modulo 10^9 + 7 for n up to 10^18."**
Use the matrix, and reduce each entry after every multiplication and addition. O(27 · log n) time, O(1) space. [[cses-fibonacci-numbers|Fibonacci Numbers]] is this problem with a 2 × 2 matrix.

**"What if each number is the sum of the last k numbers?"**
Keep the last k numbers in a ring buffer, and their sum in a variable. For the next number: take the sum, then add the new number and subtract the oldest one. O(n) time, O(k) space.

**"What do these numbers count?"**
T(n + 1) is the number of ways to climb n stairs with steps of 1, 2 or 3. The last step leaves n − 1, n − 2 or n − 3 stairs, so the same rule holds. For n = 3 that is T4 = 4: 1 + 1 + 1, 1 + 2, 2 + 1, 3. The version with steps of 1 or 2 is [[nc-climbing-stairs|Climbing Stairs]].

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Trusting that n = 37 is small enough for any method.** The plain recursion needs four billion calls for it.
- **Beginning with 1, 1, 1 or 0, 0, 1.** Other sources define the sequence differently. Use the start values from this statement: 0, 1, 1.
- **Offering the matrix as the best answer.** For this range it is longer and does more work.

### Implementation mistakes

> [!MISTAKE] Overwriting a value that is still needed
> With `a = b; b = c; c = a + b + c;` the sum uses values that have been shifted already. n = 5 gives `17` instead of `7` (verified). Compute the sum first.

- **Starting the loop at 2.** One round too many: n = 5 gives `13`, which is T6 (verified).
- **Writing `i < n`.** One round too few: n = 5 gives `4`, which is T4 (verified).
- **Setting `t[2] = 1` without a check.** For n = 1 the array has two places, and the program stops with an `ArrayIndexOutOfBoundsException` (verified).
- **Forgetting n = 0.** Approach 3 without its first line returns 1 for it.

## 12. Pattern recognition

**The pattern:** a linear recurrence. Each number is a fixed sum of a fixed number of predecessors. A loop with a small window computes it. The lesson [[a11-1d-dp|1D Dynamic Programming]] shows what to do when the rule is not given.

**Signals in the problem statement:**

- The rule is written down: "Tn+3 = Tn + Tn+1 + Tn+2".
- The number of predecessors does not depend on n.
- A very large n (10^9 and more) together with a modulus points to the matrix.

**Related problems in this list:**

- [[nc-climbing-stairs|Climbing Stairs]]: two predecessors, and you must find the rule yourself.
- [[cses-dice-combinations|Dice Combinations]]: six predecessors. That page explains the whole way from recursion to table.
- [[nc-min-cost-climbing-stairs|Min Cost Climbing Stairs]]: a minimum instead of a sum.
- [[cses-fibonacci-numbers|Fibonacci Numbers]]: the matrix method is really needed.

**Takeaway:** if a rule looks back a fixed number of places, keep exactly that many variables. And check the first values one by one.

## 13. 60-second revision card

**Key insight:** go forwards with the last three numbers, instead of backwards with three calls.

**Invariant:** after the round for i, a, b and c are T(i − 2), T(i − 1) and T(i).

**Complexity:** O(n) time, O(1) space. With a matrix O(log n) time, which pays off only for large n.

**Code skeleton:**

```java fragment="public int tribonacci(int n)" title="N-th Tribonacci Number"
if (n == 0) return 0;
int a = 0, b = 1, c = 1;
for (int i = 3; i <= n; i++) {
    int next = a + b + c;
    a = b;
    b = c;
    c = next;
}
return c;
```

**Main traps:**

- n = 0 returns 0.
- The loop runs from 3 to n, both included.
- Compute the sum before shifting.
- T38 does not fit in an `int`.

**What to say in one breath:** "The definition is a recursion, but it computes the same numbers again and again. So I go forwards: I start with 0, 1, 1, add the three, shift by one, and repeat until I'm at n. That's linear time and three variables. For a huge n with a modulus, I'd use powers of a 3 by 3 matrix."
