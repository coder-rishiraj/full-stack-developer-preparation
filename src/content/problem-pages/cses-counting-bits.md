---
problemId: cses-counting-bits
title: Counting Bits
source: cses
sourceUrl: https://cses.fi/problemset/task/1146
difficulty: medium
patterns: [bit-manipulation, math]
relatedLessons: [a13-set-bit, a13-powers-of-two, a13-and-or-xor, a1-time-complexity, a14-edge-cases]
companies: []
timeToSolve: 25
---

## 1. Problem restatement

You get one number n. Write every number from 1 to n in base 2. How many digits `1` have you written in total? Print this count.

**Example 1**

- Input: `7`
- Output: `12`
- Why: the numbers are 1, 10, 11, 100, 101, 110 and 111. They contain 1 + 1 + 2 + 1 + 2 + 2 + 3 = 12 ones.

**Example 2** (an extra example)

- Input: `6`
- Output: `9`
- Why: the same list without 111, so three ones fewer.

Note the difference to a well-known problem with the same name. There, n is small and you return a list with one count per number from 0 to n. Here, n can have 16 decimal digits, and you print only the total.

**What the problem statement guarantees**

- The input is one integer n with 1 ≤ n ≤ 10^15.
- Time limit: 1 second. Memory limit: 512 MB.

## 2. Practice first: try it before reading on

If you have not solved this problem yet, stop here and try it. The task is easy to understand and easy to solve for small n. The size of n is the exercise. Everything below this section stays hidden until you ask for it.

**How to practise**

1. Set a timer for 25 minutes and talk out loud.
2. Write a direct program for small n. You will need it to check the fast one. It should print 1, 2, 4, 5, 7, 9, 12, 13 for n = 1 to 8.
3. Write the numbers 0 to 15 in base 2, one below the other, all with four digits.
4. Look at the table for five minutes before you write code.
5. Test n = 6, 7 and 8 by hand, and then n = 10^15. The result is 24784747400675348.

> [!HINT] Hint 1: a small nudge
> You are free to count the ones in the table in any order. Reading it row by row means one step per number. In which other direction could you read it, and how many steps would that be?

> [!HINT] Hint 2: the kind of tool you need
> Look at a single column of the table from top to bottom. The last column reads 0 1 0 1 0 1. What does the column next to it read, and the one after that? How long is the part that repeats?

> [!HINT] Hint 3: almost the whole plan
> In the column of value 2^i, the pattern is 2^i zeros and then 2^i ones, over and over. Count the complete patterns among the numbers 0 to n. Each one brings 2^i ones. In the incomplete pattern at the end, the zeros come first, so subtract them from its length, but do not go below 0. Add up all columns.

**Check yourself before revealing the walkthrough**

- [ ] My program prints 9 for 6, 12 for 7 and 13 for 8
- [ ] I count the numbers from 0 to n, and I know how many these are
- [ ] It prints 24784747400675348 for 10^15, at once
- [ ] I can say why the total fits in a `long`

## 3. Interview script: understand the problem (≈2 min)

**Me:** I write all numbers from 1 to n in base 2 and count the ones, over all numbers together. One number as output?

**Interviewer:** Yes, only the total.

**Me:** How large is n?

**Interviewer:** Up to 10^15.

**Me:** Then I can't visit every number. At 10^8 steps per second, 10^15 steps take 10^7 seconds, that's about four months. I need something that depends on the number of digits. 10^15 has 50 binary digits.

**Interviewer:** Is the result a problem?

**Me:** At most 50 ones per number, so at most 50 · 10^15 = 5 · 10^16. A `long` goes up to about 9.2 · 10^18. That fits with a lot of room. An `int` is too small for n already.

**Interviewer:** Fine. Show me an example.

**Me:** For n = 6, I put the numbers below each other, with a 0 row on top: 000, 001, 010, 011, 100, 101, 110. Now I count by column. The last column has ones at 1, 3 and 5. The middle one at 2, 3 and 6. The first one at 4, 5 and 6. Three each, 9 in total.

**Interviewer:** Why did you add 0?

**Me:** It has no ones, so it changes nothing. But with 0 on top, every column starts at the beginning of its pattern. That makes the counting regular.

### Given constraints

| Constraint | How it shapes the solution |
|---|---|
| 1 ≤ n ≤ 10^15 | A loop over all numbers is impossible, and so is a table with n entries. n must be read as a `long`. |
| Only the total is printed | I may count in any order I like, for example by column. |
| Time limit 1 s, memory limit 512 MB | A loop over the 50 binary digits is far below both. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| One total, not one count per number | No table as output. This is a different task from [[nc-counting-bits\|Counting Bits]] on LeetCode, which wants the list for 0 to n with n ≤ 10^5. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| Adding the number 0 to the list is allowed for counting | 0 has no ones, so the total stays the same. |

### Edge cases I will keep in mind

- n = 1: the smallest input, answer 1.
- n = 2^k − 1, such as 7: every pattern is complete.
- n = 2^k, such as 8: a new column begins, with a single 1 in it.
- An incomplete pattern that ends within its zeros or within its ones, such as in n = 5 and n = 6.
- n = 10^15: size of the numbers in between and of the result.

## 4. Think out loud: from first idea to best solution

> "Row by row: take each number and count its ones. That's right, but there are too many rows. The table has only about 50 columns, though, and each column follows a simple rhythm. So I count by column. There's also a second way that splits the numbers at the highest power of two. I'll keep it as an alternative."

### Approach 1: Count the ones of every number (too slow)

#### What I say out loud

> "For every number from 1 to n, I count its ones and add them up. To count the ones of one number I remove the lowest 1 again and again, until nothing is left. It's exactly the definition. I need it to check the fast version on small inputs."

#### Intuition

Read the table row by row.

```text
number     4 2 1     ones in the row     total
  1        0 0 1            1               1
  2        0 1 0            1               2
  3        0 1 1            2               4
  4        1 0 0            1               5
  5        1 0 1            2               7
  6        1 1 0            2               9
```

`x & (x - 1)` removes the lowest 1 of x: subtracting 1 turns that 1 into a 0 and the zeros behind it into ones, and the AND keeps only what was there before. (See [[a13-set-bit|counting set bits]].) The number of rounds is the number of ones.

#### Algorithm

1. `total = 0`.
2. For each number from 1 to n: count its ones and add them to `total`.
3. Print `total`.

#### Why it is correct

Every number is visited once. The inner loop removes exactly one 1 per round, so it counts each 1 once.

#### Dry run

n = 6.

| number | In base 2 | Values of x in the inner loop | ones | total |
|---|---|---|---|---|
| 1 | `001` | 1 → 0 | 1 | 1 |
| 2 | `010` | 2 → 0 | 1 | 2 |
| 3 | `011` | 3 → 2 → 0 | 2 | 4 |
| 4 | `100` | 4 → 0 | 1 | 5 |
| 5 | `101` | 5 → 4 → 0 | 2 | 7 |
| 6 | `110` | 6 → 4 → 0 | 2 | 9 |

The answer is 9.

#### Java code

```java title="Approach 1: count the ones of every number (only for small n)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;

public class Main {
    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        long n = Long.parseLong(in.readLine().trim());

        long total = 0;
        for (long number = 1; number <= n; number++) {
            total += ones(number);
        }
        System.out.println(total);
    }

    /** The number of ones in x: removes the lowest 1 until x is 0. */
    static int ones(long x) {
        int count = 0;
        while (x != 0) {
            x &= x - 1;
            count++;
        }
        return count;
    }
}
```

#### Time complexity

**O(n log n)**. There are n numbers, and each has at most log₂ n + 1 binary digits. More exactly, the inner loop runs once per 1, so its total number of rounds is the answer itself. For n = 10^15 these are about 2.5 · 10^16 rounds. By the rough guide of 10^8 simple operations per second, that is almost eight years.

#### Space complexity

**O(1)**: a few variables.

#### The bridge to the next approach

> "Counting faster within a row doesn't help. There are ready-made methods for that, but 10^15 rows stay 10^15 rows. A table that gets each count from a smaller number has the same problem, and it needs memory for every row. So I must not visit the rows. The table has 10^15 rows but only 50 columns. Can I know the number of ones in a column without reading it? The last column is 0 1 0 1 0 1. That's a yes for this one."

### Approach 2: Count the ones of every column (recommended)

#### What I say out loud

> "I write the numbers from 0 to n below each other. The column of value 2^i repeats a pattern: 2^i zeros, then 2^i ones. I divide the n + 1 rows by the length of the pattern. The result is the number of complete patterns, and each one contributes 2^i ones. The remainder is the incomplete pattern at the end. Its first 2^i rows are zeros, so only what goes beyond that is ones. I sum this up over about 50 columns."

#### Intuition

Read each column from left to right here, to save space. The numbers 0 to 6 are 7 rows of the table, so each column has 7 digits.

```text
number          0 1 2 3 4 5 6

value 1         0 1|0 1|0 1|0        3 patterns, then 0
                  *   *   *          ones: 3

value 2         0 0 1 1|0 0 1        1 pattern, then 0 0 1
                    * *     *        ones: 2 + 1

value 4         0 0 0 0 1 1 1        no complete pattern
                        * * *        ones: 0 + 3
```

Why these patterns? The digit of value 2 changes each time two numbers have passed, the digit of value 4 each time four have passed. It is like the display of a car's distance counter: each wheel moves slower than the one to its right.

Now the incomplete pattern. It has `rest` digits. The first 2^i of them would be zeros. So:

- if `rest` is at most 2^i, there are no ones in it;
- otherwise there are `rest − 2^i` ones.

Both cases together are `max(0, rest − 2^i)`.

#### Algorithm

1. `rows = n + 1`, because the numbers 0 to n are counted.
2. For `half` = 1, 2, 4, 8, … as long as `half ≤ n`:
   - `full = rows / (2 · half)`, rounded down, and `rest = rows % (2 · half)`;
   - add `full · half + max(0, rest − half)` to the total.
3. Print the total.

#### Why it is correct

- **Each 1 is counted once.** It stands in one row and in one column. Counting by column covers the same table as counting by row.
- **The pattern is right.** The digit of value 2^i in a number m is 1 exactly if the remainder of m divided by 2^(i+1) is at least 2^i. The remainders run through 0, 1, 2, … and start again. So we get 2^i zeros, then 2^i ones, and because the list starts at 0, it starts with a complete run of zeros.
- **No column is missing.** A column of value larger than n contains no 1.

**The 20-second version to say to the interviewer:**

> "I count by digit position instead of by number. In the position of value 2^i, the numbers from 0 on repeat 2^i zeros and 2^i ones. So I divide n + 1 by 2^(i+1). Each full block gives 2^i ones, and the rest gives whatever goes beyond its first 2^i zeros. There are 50 positions for n up to 10^15, so it's about 50 steps."

#### Dry run

n = 6, so `rows` = 7.

| half | Pattern length | full | rest | From full patterns | From the rest | total |
|---|---|---|---|---|---|---|
| 1 | 2 | 3 | 1 | 3 · 1 = 3 | max(0, 1 − 1) = 0 | 3 |
| 2 | 4 | 1 | 3 | 1 · 2 = 2 | max(0, 3 − 2) = 1 | 6 |
| 4 | 8 | 0 | 7 | 0 | max(0, 7 − 4) = 3 | 9 |

`half` = 8 is larger than 6, so the loop ends. The answer is 9, as in Approach 1.

#### Java code

```java title="Approach 2: count the ones of every column (recommended)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;

public class Main {
    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        long n = Long.parseLong(in.readLine().trim());

        long rows = n + 1;                       // the numbers 0 to n
        long total = 0;
        for (long half = 1; half <= n; half *= 2) {   // the column of value 1, 2, 4, ...
            long pattern = 2 * half;             // "half" zeros, then "half" ones
            long full = rows / pattern;
            long rest = rows % pattern;
            total += full * half + Math.max(0, rest - half);
        }
        System.out.println(total);
    }
}
```

#### Time complexity

**O(log n)**: one round per binary digit of n, with a fixed number of operations. For n = 10^15 these are 50 rounds.

#### Space complexity

**O(1)**: a few `long` variables.

**Do they overflow?** The largest `half` is 2^49, and `half` becomes 2^50 before the loop ends. `full · half` is at most `rows`. The total for n = 10^15 is 24,784,747,400,675,348, about 2.5 · 10^16. The limit of `long` is about 9.2 · 10^18, more than 370 times as much.

#### The bridge to the alternative

> "50 steps are enough, and I'd stop here. There is a second way to look at the table: not by column, but in blocks of rows. The rows from 0 to 2^k − 1 form a complete block, and its ones can be counted with one formula. What comes after it is a smaller version of the same question."

### Alternative: Split at the highest power of two

This one is useful if you need the answer for the structure of n itself, for example to find the number at which a total is reached. It also carries over to "count the numbers up to n with a certain property of their digits".

#### What I say out loud

> "Let p be the largest power of two that is not above n, p = 2^k. The numbers below p use k digits in all combinations, so half of all these digits are ones. The numbers from p to n all have a leading 1. If I remove it, the numbers 0 to n − p are left. So I count the leading ones and continue with n − p."

#### Intuition

n = 6, p = 4, k = 2:

```text
0     0 0 |
1     0 1 |   all combinations of 2 digits:
2     1 0 |   4 rows · 2 digits / 2 = 4 ones
3     1 1 |
-----------
4   1 | 0 0   leading ones: 6 - 4 + 1 = 3
5   1 | 0 1   behind them stand 0, 1, 2:
6   1 | 1 0   the same question for n = 2
```

In the upper block, exchange every 0 with a 1. You get the same rows in reverse order. So there are as many ones as zeros, and that is half of all digits.

#### Algorithm

1. While n is greater than 0:
   - p is the highest power of two not above n, and k its exponent;
   - add k · p / 2 for the numbers below p;
   - add n − p + 1 for the leading ones;
   - continue with n − p.
2. Print the total.

#### Why it is correct

The numbers 0 to n fall into three parts: the rows below p, the leading ones from p on, and what stands behind these leading ones. The last part is the numbers 0 to n − p, which is the same question for a smaller n. Each round removes the highest 1 of n, so the loop ends.

#### Dry run

| n | p | k | Below p: k · p / 2 | Leading ones: n − p + 1 | total | New n |
|---|---|---|---|---|---|---|
| 6 | 4 | 2 | 4 | 3 | 7 | 2 |
| 2 | 2 | 1 | 1 | 1 | 9 | 0 |

The answer is 9.

#### Java code

```java title="Alternative: split at the highest power of two"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;

public class Main {
    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        long n = Long.parseLong(in.readLine().trim());

        long total = 0;
        while (n > 0) {
            long p = Long.highestOneBit(n);      // the largest power of two <= n
            int k = Long.numberOfTrailingZeros(p);
            total += k * (p / 2);                // 0 .. p-1: k digits, half of them ones
            n -= p;
            total += n + 1;                      // the leading ones of p .. n
        }
        System.out.println(total);
    }
}
```

For p = 1, `p / 2` is 0, and k is 0 as well. That is right: below 1 there is only the number 0.

#### Time complexity

**O(number of ones in n)**, which is at most O(log n). For n = 10^15 there are 20 rounds. The most are 49, for n = 2^49 − 1.

#### Space complexity

**O(1)**. Written as a recursion, it would need one call per 1 of n, so at most 50 nested calls. That is harmless too.

## 5. Comparison table

There is no randomness here, so expected and worst case are the same.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Count the ones of every number (too slow) | O(n log n) | O(n log n) | O(1) |
| 2. Count the ones of every column | O(log n) | O(log n) | O(1) |
| Alternative: split at the highest power of two | O(ones in n) | O(log n) | O(1) |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Count the ones of every number (too slow) | It is the definition | Years for the largest n | To check the fast version up to a few million |
| 2. Count the ones of every column | One formula; the columns are independent of each other | You must include 0 and handle the rest | The answer |
| Alternative: split at the highest power of two | Never needs an incomplete pattern | Two different counts per step | If you see the blocks more easily than the columns, or for related questions about digits |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 2. The picture of one column is enough to explain it, and the same formula works in every column.

**Is it optimal?** It does a fixed amount of work per binary digit of n. A program must look at essentially all digits of n in the worst case, because each of them can change the result. So the order of growth cannot be improved in this sense.

**When to stop:** when 6, 7 and 8 are right and the size of the total is checked. The alternative does fewer rounds, but between 20 and 50 rounds nobody can measure a difference.

## 7. Interview script: code it and test it

### What I say while coding

> "I read n as a `long`. `Integer.parseInt` would throw an exception for 10^15."

> "`rows` is n + 1, because I count from 0. This is the place where an off-by-one mistake would happen."

> "`half` is the value of the column. I double it instead of writing `1 << i`. That way it's a `long` from the beginning and no shift can overflow."

> "The condition is `half <= n`. For n = 8, the column of value 8 has one 1 in it, so equal must be included."

> "The rest: `Math.max(0, rest - half)`. Without the maximum, a short rest would subtract ones."

### Testing out loud

**Normal case, n = 6:** columns 3, 3, 3. Total 9. Correct.

**Smallest input, n = 1:** rows = 2. half = 1: full = 1, rest = 0, so 1. half = 2 is above n. Total 1. Correct.

**Only complete patterns, n = 7:** rows = 8. half = 1: 4 · 1 = 4. half = 2: 2 · 2 = 4. half = 4: 1 · 4 = 4. The rest is always 0. Total 12. Correct.

**A new column, n = 8:** rows = 9. The columns of value 1, 2 and 4 give 4 each, and the rest is 1, which is a zero. half = 8: full = 0, rest = 9, so 9 − 8 = 1. Total 13. Correct.

**The rest ends within the zeros, n = 5:** rows = 6. half = 1: 3. half = 2: full = 1, rest = 2, so 2 + 0. half = 4: full = 0, rest = 6, so 2. Total 7. Correct.

**Largest input, n = 10^15:** 50 rounds. The columns on the right give 500,000,000,000,000 each, which is half of n, as expected. The last column, of value 2^49, gives 437,050,046,578,689. The total is 24,784,747,400,675,348. That is about 25 ones per number, and half of 50 digits is 25. Plausible.

## 8. Time plan for the interview

For a 45-minute interview:

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 2 min | Only the total? How large is n? Does the result fit? |
| Direct version | 3 min | Say it, count the steps, drop it |
| The table | 5 min | 0 to 7 with fixed width, count by column |
| Formula | 5 min | Full patterns, then the rest |
| Code | 4 min | Approach 2 |
| Trace | 4 min | n = 6, 7, 8 |
| Challenges and follow-ups | about 15 min | Overflow, ranges, the other way to split |

**Where the time should go:** the formula for the rest. The full patterns are easy. Most mistakes happen in the last, incomplete one.

**If you get stuck:**

1. Write the numbers 0 to 7 with three digits each. Do not leave out the leading zeros, because the columns need them.
2. Cover all columns but one, and describe it in words.
3. If the formula does not work out, count one column by hand for n = 5, 6 and 7 and compare.
4. If the columns do not help you, split at the highest power of two. That is a complete solution too.

## 9. Interviewer challenges

### About correctness

#### Why n + 1 and not n?

**What they are testing:** whether you can explain the off-by-one or found it by trying.

**How to reason:** say which numbers are the rows, and what the first row must be.

**What I say:** "The pattern starts with zeros at the number 0. So my list must start at 0, and 0 to n are n + 1 numbers. If I use n, I leave out the last number, and that's the one with the ones I'm looking for."

**Nuance:** using n gives the right answer for n − 1. For the input 7 it prints 9, which is the answer for 6. For the input 1 it prints 0.

#### How do you know that the total doesn't overflow?

**What they are testing:** whether you check the result and the values in between.

**How to reason:** find a simple upper limit instead of an exact value.

**What I say:** "10^15 is below 2^50, so each number has at most 50 digits. The total is at most 50 · 10^15, which is 5 · 10^16. A `long` holds 9 · 10^18. In between, `full * half` is at most n + 1. So nothing gets close."

**Nuance:** a Java trap is hidden here. If `total` is an `int`, then `total += …` with a `long` on the right still compiles, because `+=` converts silently. For 10^15 it would print −1331019756.

### About the code

#### There are fast methods for counting the ones of a number. Why not use them in Approach 1?

**What they are testing:** whether you improve the right part of the program.

**How to reason:** split the cost into "number of rows" and "cost per row". Ask which one is the problem.

**What I say:** "`Long.bitCount` makes each row cheap. That removes the factor 25 or so. What stays are 10^15 rows. That's about four months instead of eight years. The number of rows has to go."

**Nuance:** the same holds for a table with `ones[i] = ones[i / 2] + i % 2`. It takes constant time per number and is the right tool for [[nc-counting-bits|the LeetCode problem of the same name]]. There the output has n + 1 entries, so O(n) cannot be beaten. Here the output is one number.

#### Could you use `1 << i` for the value of the column?

**What they are testing:** the rules for shifts in Java.

**How to reason:** ask for the type of the left side, and how large i gets.

**What I say:** "Not with an `int` 1. i goes up to 49. `1 << 31` is negative, and `1 << 32` is 1 again, because Java uses only the last five bits of the distance. It must be `1L << i`."

**Nuance:** with `(1 << i) <= n` as the loop condition, the loop never ends for n ≥ 2^30, since the value starts again at 1. I tried it with n = 5 · 10^9 and stopped it after 200 rounds.

## 10. Follow-up questions the interviewer might ask

**"Count the ones for all numbers from a to b."**
Take the total up to b and subtract the total up to a − 1. The program needs no change for the argument 0: the loop does not run, and the total is 0. O(log b) time, O(1) memory.

**"How many zeros are written, without leading zeros?"**
Count all digits and subtract the ones. The number of digits: there are 2^(d−1) numbers with d digits, except for the largest d, where the list ends at n. For n = 6 these are 1 + 2 · 2 + 3 · 3 = 14 digits. 14 − 9 = 5 zeros. O(log n) time.

**"Find the smallest n for which the total is at least S."**
The total grows with n. So you can search for n with a [[a3-binary-search-on-answer|binary search on the answer]], and compute the total for each candidate. O(log² n) time.

**"The same in base 10: how often is the digit 7 written from 1 to n?"**
The columns have patterns here too. In the column of value v, the pattern has length 10 · v, and the sevens stand from position 7 · v to 8 · v − 1. So the total is `full · v` plus the part of the rest that falls into this range. The number 0 is harmless again. For the digit 0 it is harder, because leading zeros must not be counted. O(log n) time.

**"Return the xor of all numbers from 1 to n instead."**
Then only the parity of each column's count matters. There is a shortcut that depends on n modulo 4, see [[a13-xor-tricks|XOR tricks]]. O(1) time.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Making each row faster.** It is the number of rows that is too large.
- **Mixing up the two problems named Counting Bits.** A solution with an array of n + 1 entries is right on LeetCode and impossible here.
- **Starting the table at 1.** Then the first pattern in each column is not complete, and the formula does not fit.
- **Testing only n = 2^k − 1.** For 7 or 15 the rest is always 0. A mistake in the rest does not show.

### Implementation mistakes

I ran each of these mistakes. The outputs are real.

> [!MISTAKE] Using n instead of n + 1 rows
> The input 6 gives 7 instead of 9, and the input 7 gives 9 instead of 12.

> [!MISTAKE] Leaving out Math.max
> The rest can be shorter than its zeros. Then `rest − half` is negative. The input 7 gives 5 instead of 12. The input 6 gives the right 9, because no rest is shorter there.

- **Writing `half < n`:** the input 8 gives 12 instead of 13. For 6 and 7 the result is right, so test a power of two.
- **Reading n with `Integer.parseInt`:** 1000000000000000 ends in a `NumberFormatException`.
- **Storing the total in an `int`:** it compiles with `+=`, and 10^15 gives −1331019756.
- **Writing `1 << i`** without the L: the loop does not end for n ≥ 2^30.

## 12. Pattern recognition

**The pattern:** count by column instead of by row. In other words: ask for each digit position how often it is 1, and sum up. For consecutive numbers, each column repeats a simple pattern.

**Signals in the problem statement:**

- n up to 10^15 or 10^18, and only one number as output: work with the digits of n.
- "Total number of digits, ones or bits over all numbers from 1 to n".
- A sum over many objects, where each object consists of independent positions.

**Related problems in this list:**

- [[nc-counting-bits|Counting Bits (LeetCode)]]: one count per number, for small n. A different task with the same name.
- [[nc-number-of-1-bits|Number of 1 Bits]]: the inner loop of Approach 1 on its own.
- [[nc-bitwise-and-of-numbers-range|Bitwise AND of Numbers Range]]: also reads consecutive numbers by column.
- [[nc-sum-of-all-subsets-xor-total|Sum of All Subsets XOR Total]]: also a total that becomes easy once you ask for each bit how often it is 1.
- [[cses-digit-queries|Digit Queries]]: numbers written one after the other in base 10, counted in blocks of equal length.

**Takeaway:** if a table has too many rows, count its columns.

## 13. 60-second revision card

**Key insight:** in the column of value 2^i, the numbers 0, 1, 2, … show 2^i zeros and then 2^i ones, again and again.

**Invariant:** after the round for a column, `total` holds all ones in this column and in the columns to its right.

**Complexity:** O(log n) time, 50 rounds for n = 10^15. O(1) memory.

**Code skeleton:**

```java title="Count ones by column"
import java.util.Scanner;

public class Main {
    public static void main(String[] args) {
        long n = new Scanner(System.in).nextLong();
        long total = 0;
        for (long half = 1; half <= n; half *= 2) {
            long full = (n + 1) / (2 * half);
            long rest = (n + 1) % (2 * half);
            total += full * half + Math.max(0, rest - half);
        }
        System.out.println(total);
    }
}
```

**Main traps:**

- n + 1 rows, because 0 is included.
- `max(0, …)` for the rest.
- `half <= n`, with the equals sign.
- `long` for n, for the column value and for the total.

**What to say in one breath:** "I count by binary position. In the position of value 2^i, the numbers from 0 on alternate between 2^i zeros and 2^i ones. n + 1 divided by 2^(i+1) gives the full blocks, each with 2^i ones. The rest contributes what goes beyond 2^i zeros. 50 positions for 10^15, and the total is below 5 · 10^16, so a `long` is enough."
