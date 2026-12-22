---
problemId: nc-sum-of-two-integers
title: Sum of Two Integers
source: neetcode
sourceUrl: https://leetcode.com/problems/sum-of-two-integers/
difficulty: medium
patterns: [bit-manipulation, math-geometry]
relatedLessons: [a13-and-or-xor, a13-set-bit, a13-xor-tricks, a14-edge-cases]
companies: []
timeToSolve: 20
---

## 1. Problem restatement

You get two whole numbers a and b. Either of them may be negative. Return their sum. The catch: you may not use the operators `+` and `-` anywhere in your solution.

**Example 1**

- Input: `a = 1`, `b = 2`
- Output: `3`
- Why: 1 and 2 together are 3.

**Example 2**

- Input: `a = 2`, `b = 3`
- Output: `5`
- Why: 2 and 3 together are 5.

**Example 3** (an extra example)

- Input: `a = 5`, `b = -3`
- Output: `2`
- Why: adding −3 takes 3 away from 5.

**What the problem statement guarantees**

- −1000 ≤ a ≤ 1000
- −1000 ≤ b ≤ 1000

## 2. Practice first: try it before reading on

If you have not solved this problem yet, stop here and try it. You learned to add in school, so you know a method. The exercise is to say what that method does when nobody hands you a plus sign. Everything below this section stays hidden until you ask for it.

**How to practise**

1. Set a timer for 20 minutes and talk out loud.
2. Write 13 and 11 in base 2, one below the other, and add them on paper. Watch what your hand does in each column.
3. Write down the rule for one column as a small table.
4. Turn it into code. Test 2 and 3, then 5 and −3, then −5 and 5.

> [!HINT] Hint 1: a small nudge
> Add two single binary digits. There are only four cases. In which of them is the digit below the line a 1? In which of them do you have something to carry?

> [!HINT] Hint 2: the kind of tool you need
> The two answers from hint 1 are two operators that every language has: "exactly one of them is 1" and "both are 1". They work on all columns of a number at the same time.

> [!HINT] Hint 3: almost the whole plan
> Compute the sum of every column without the carries (xor). Compute all carries (and), and move them one column to the left, where they belong. Now you have two numbers that must be added. That is the question you started with, so repeat it until there are no carries left.

**Check yourself before revealing the walkthrough**

- [ ] There is no `+`, `-`, `++`, `--` or `+=` in my code, also not in a loop header
- [ ] 5 and −3 gives 2, and −5 and 5 gives 0
- [ ] I can say why my loop always ends
- [ ] I can say why negative numbers need no extra code

## 3. Interview script: understand the problem (≈3 min)

**Me:** I add two integers without the operators plus and minus. Are `++`, `--` and `+=` forbidden too?

**Interviewer:** Yes. That's the same thing with another spelling.

**Me:** And library methods such as `Math.addExact` or `Integer.sum`?

**Interviewer:** No. They'd do the addition for you.

**Me:** So what is left is comparing, shifting, and the bit operators and, or, xor, not. How large can the numbers get?

**Interviewer:** Between −1000 and 1000.

**Me:** Then the sum is between −2000 and 2000, and it can't overflow an `int`. Negative numbers are allowed, though. I'd like to remember how they are stored before I design something for positive numbers only.

**Interviewer:** Go ahead.

**Me:** Java stores an `int` in 32 bits. The bit at the far left doesn't count +2^31, it counts −2^31. That format is called two's complement. −1 is thirty-two ones. If I add 1 to that, every column produces 0 and a carry, and the last carry falls out on the left. What stays is 0, and −1 + 1 is 0. So the normal column method works for negative numbers without any special case.

**Interviewer:** Good. Then show me the column method.

**Me:** 2 is `10` and 3 is `11`. Right column: 0 and 1 gives 1. Next column: 1 and 1 gives 0, carry 1. Next column: only the carry, 1. That's `101`, which is 5.

### Given constraints

| Constraint | How it shapes the solution |
|---|---|
| −1000 ≤ a, b ≤ 1000 | The sum is between −2000 and 2000, so there is no overflow. The numbers are so small that even counting step by step would be fast enough. |
| a and b may be negative | The method must work on the stored bit pattern, or it needs a case for each sign. |
| No `+` and no `-` | Also none in the loop header: `i++` is out. Loop counters must move by shifting. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| `++`, `--` and `+=` are not allowed | "Count up by one" must be built from bit operations as well. |
| Library methods that add are not allowed | I write the addition myself. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| Bit operators, shifts and comparisons are allowed | The statement forbids two operators and no others. |
| An `int` has 32 bits in two's complement | Java promises this. In Python, whole numbers have no fixed width, so the last approach would need a mask there. |

### Edge cases I will keep in mind

- One number is 0, on either side.
- One positive and one negative number: 5 and −3.
- Opposite numbers: −5 and 5 give 0. Here a carry travels through all 32 columns.
- Two negative numbers: −2 and −3.
- The largest and the smallest sum: 2000 and −2000.

## 4. Think out loud: from first idea to best solution

> "The first idea is counting: go b steps up from a. For one step I need 'plus one' without a plus, and that is already a small exercise with bits. Then I'd rather add column by column like on paper, with a carry. And then I notice that all columns can be done at once with xor and and. Only the carries need another round."

First a picture of how negative numbers are stored, because all three approaches rely on it. To keep it short it shows numbers with 4 bits. An `int` works the same way with 32.

```text
place value     -8   4   2   1

     5           0   1   0   1        4 + 1          =  5
    -1           1   1   1   1       -8 + 4 + 2 + 1  = -1
    -3           1   1   0   1       -8 + 4 + 1      = -3
    -8           1   0   0   0       -8              = -8
```

Only the leftmost place is special: it counts negative. So a number is negative exactly when its leftmost bit is 1. This is **two's complement** (see [[a13-and-or-xor|AND, OR and XOR]]).

Now put all 16 patterns in counting order. One step to the right adds 1 to the pattern:

```text
pattern   0000 0001 ... 0110 0111 | 1000 1001 ... 1110 1111 | 0000
value        0    1        6    7 |   -8   -7       -2   -1 |    0
                                  ^                         ^
                             overflow here     here the carry falls out
```

Notice the right end: after `1111` comes `0000` again, because the carry has no place to go. In values that is −1 + 1 = 0, which is correct. That is why nobody needs a second method for negative numbers.

### Approach 1: Count one step at a time

#### What I say out loud

> "If b is 3, I go up three times from a. If b is negative, I go down. Both need a 'plus one' and a 'minus one' that I must build myself. Plus one is short in binary: the ones at the right end turn to 0, and the 0 in front of them turns to 1. Minus one is the mirror image. The numbers are at most 1000, so this is at most 1000 steps."

#### Intuition

Two piles of stones. Take a stone from one pile and put it on the other. The total stays the same. When one pile is empty, the other pile is the sum.

A single step in binary looks like this:

```text
one up                       one down

   0 1 0 1 1    11              0 1 1 0 0    12
         ^ ^    ones at the           ^ ^    zeros at the
     ^          end become 0      ^          end become 1
     first 0 becomes 1            first 1 becomes 0
   0 1 1 0 0    12              0 1 0 1 1    11
```

"One up" is what you do on paper: 1 and 1 gives 0 with a carry, again and again, until the carry meets a 0. No plus sign is needed. We flip bits from the right and stop at the first 0. Flipping one bit is an xor with a number that has a single 1 (see [[a13-set-bit|setting and flipping one bit]]). Such a number is called a **mask**.

#### Algorithm

1. While b is not 0:
   - if b is positive: a goes one up and b goes one down;
   - if b is negative: a goes one down and b goes one up.
2. Return a.

`increment(x)`: start with the mask 1. While the bit of x under the mask is 1, flip it and move the mask to the left. Then flip the 0 that stopped you. `decrement(x)` does the same with 0 and 1 exchanged.

#### Why it is correct

- **The total never changes.** Every round takes 1 from one number and gives 1 to the other. So a plus b is the same before and after each round (this is called an **invariant**).
- **It ends.** b moves towards 0 by 1 in every round.
- **At the end** b is 0, so a alone is the total.

`increment` is right because a block of ones at the right end plus 1 is that block set to zeros and a 1 in front. If x is all ones, the mask is pushed out of the `int` and becomes 0. Then the loop stops, and x has become 0. That is −1 + 1.

#### Dry run

a = 2, b = 3.

| Round | a before | b before | a one up | b one down |
|---|---|---|---|---|
| 1 | 2 (`0010`) | 3 (`0011`) | 3 (`0011`) | 2 (`0010`) |
| 2 | 3 (`0011`) | 2 (`0010`) | 4 (`0100`) | 1 (`0001`) |
| 3 | 4 (`0100`) | 1 (`0001`) | 5 (`0101`) | 0 (`0000`) |

b is 0, so the answer is 5. Look at round 2: going from 3 to 4 flips three bits. That is a carry, travelling through two columns.

With a = 3 and b = −2 the directions are exchanged: (3, −2), (2, −1), (1, 0). The answer is 1.

#### Java code

```java title="Approach 1: count one step at a time"
class Solution {
    public int getSum(int a, int b) {
        while (b != 0) {
            if (b > 0) {
                a = increment(a);                // move one unit from b to a
                b = decrement(b);
            } else {
                a = decrement(a);                // b is negative: move the other way
                b = increment(b);
            }
        }
        return a;
    }

    /** x plus 1: the ones at the right end become 0, the first 0 becomes 1. */
    private static int increment(int x) {
        int mask = 1;
        while ((x & mask) != 0) {
            x ^= mask;
            mask <<= 1;
        }
        return x ^ mask;                         // mask is 0 if x was -1: nothing left to flip
    }

    /** x minus 1: the zeros at the right end become 1, the first 1 becomes 0. */
    private static int decrement(int x) {
        int mask = 1;
        while (mask != 0 && (x & mask) == 0) {   // mask is 0 after 32 zeros: x was 0
            x ^= mask;
            mask <<= 1;
        }
        return x ^ mask;
    }
}
```

#### Time complexity

**O(|b|)** rounds, where |b| is the size of b without its sign. Each round goes one up and one down. A step can flip up to 32 bits, but long runs are rare: every second number ends in a 0, so half of all steps up flip one bit, a quarter flip two, and so on. On average that is about two flips per step. For a = b = 1000 I counted 1,000 rounds and 3,994 flips. That is nothing for a computer.

But the limits are what makes it fast. With the full `int` range it would be up to 2^31 rounds, about two billion.

#### Space complexity

**O(1)**: a few variables.

#### The bridge to the next approach

> "It's correct, and for numbers up to 1000 it's even fast. But the work grows with the value of b, not with its number of digits. Nobody adds 1000 on paper by counting. On paper I go through the columns once. The only thing that I must remember from one column to the next is the carry. A number with 32 bits has 32 columns, whatever its value is."

### Approach 2: Add column by column with a carry

#### What I say out loud

> "I do the addition from school, in base 2. In each column there are up to three digits: one from a, one from b, and the carry. The digit below the line is 1 if an odd number of them is 1. That is xor. There is a new carry if at least two of them are 1. I go through the columns with a mask that moves to the left, so I need no counter."

#### Intuition

Here is 13 + 11 the way you would write it on paper:

```text
carry       1 1 1 1 .
13            1 1 0 1
11            1 0 1 1
            ---------
sum         1 1 0 0 0        = 24
```

In the right column 1 and 1 give 0, and a 1 goes above the next column. The rule for one column has eight cases, but only the number of ones matters:

| Ones in the column | Digit below the line | Carry to the next column |
|---|---|---|
| 0 | 0 | 0 |
| 1 | 1 | 0 |
| 2 | 0 | 1 |
| 3 | 1 | 1 |

The digit is 1 for an odd number of ones. That is what `x ^ y ^ carry` computes. The carry is 1 if some pair of the three is 1 in both: `(x & y) | (x & carry) | (y & carry)`. A piece of hardware that does this for one column is called a **full adder**.

#### Algorithm

1. `sum = 0`, `carry = 0`, and a mask that starts at the rightmost column.
2. For each of the 32 columns:
   - take the digits x and y of a and b in this column;
   - put `x ^ y ^ carry` into `sum`;
   - compute the new carry and shift it one column to the left.
3. Return `sum`.

The mask moves with `mask <<= 1`. After the 32nd column the 1 falls out on the left, and the mask is 0. That ends the loop without any counting.

#### Why it is correct

After the first j columns, the j lowest bits of `sum` are the right digits, and `carry` holds what must go into the next column. That is true at the start, with nothing done and no carry. Each column keeps it true, because the table above is the correct sum of up to three ones.

The carry out of the last column is dropped. For the leftmost column of two's complement this is right: the statement keeps the sum within −2000 and 2000, so it fits, and the 32 bits that stay are its pattern.

#### Dry run

a = 13 (`01101`), b = 11 (`01011`). The table shows the five rightmost columns. All digits are shown in their place.

| Column (mask) | x | y | carry in | sum after | carry out |
|---|---|---|---|---|---|
| 1 | `00001` | `00001` | `00000` | `00000` | `00010` |
| 2 | `00000` | `00010` | `00010` | `00000` | `00100` |
| 4 | `00100` | `00000` | `00100` | `00000` | `01000` |
| 8 | `01000` | `01000` | `01000` | `01000` | `10000` |
| 16 | `00000` | `00000` | `10000` | `11000` | `00000` |

The other 27 columns have no ones, so nothing changes. `11000` is 24.

For a = 2 and b = 3: column 1 gives digit 1, column 2 gives digit 0 and a carry, column 4 gives digit 1 from the carry. That is `101`, or 5.

#### Java code

```java title="Approach 2: add column by column with a carry"
class Solution {
    public int getSum(int a, int b) {
        int sum = 0;
        int carry = 0;                           // stands in the column where it must be added
        for (int mask = 1; mask != 0; mask <<= 1) {   // 32 columns, then mask becomes 0
            int x = a & mask;                    // the digit of a in this column
            int y = b & mask;
            sum |= x ^ y ^ carry;                // 1 if an odd number of the three is 1
            carry = ((x & y) | (x & carry) | (y & carry)) << 1;   // at least two ones
        }
        return sum;
    }
}
```

#### Time complexity

**O(w)**, where w is the number of bits of the type. For an `int`, w is 32, so there are always 32 rounds with about ten operations each. It does not depend on the values. Since w is fixed, you may also call it O(1).

#### Space complexity

**O(1)**: five variables.

#### The bridge to the next approach

> "This is the school method, and it's fully correct. But each bit operator can handle all 32 columns in one go, and I use it for one column at a time. What stops me from doing all columns at once? Only the carry, because it comes from the column to the right. So let me do everything that doesn't depend on carries first, for all columns. Then I look at which carries I still owe."

### Approach 3: Xor for the digits, and for the carries (recommended)

#### What I say out loud

> "Xor adds every column and forgets the carries. And finds the columns with two ones, which are the carries. A carry belongs one column to the left, so I shift by one. Now the true sum is 'digits without carries' plus 'shifted carries'. That is again a sum of two numbers, so I run the same step again. Each round pushes the carries further left, so after at most 32 rounds there are none."

#### Intuition

Split the work of one addition into two parts that need no neighbours.

```text
                 1 0
                 1 1            2 and 3
               -----
a ^ b            0 1            digits, carries forgotten      1
a & b            1 0            columns with two ones
(a & b) << 1   1 0 0            each carry in its place        4
```

And 1 + 4 is still 5. Nothing got lost: a column with two ones is worth "two times its place", which is the same as a single 1 in the next column. As a formula: a + b = (a ^ b) + 2 · (a & b). The lesson [[a13-and-or-xor|AND, OR and XOR]] uses the same identity.

The new pair has the same sum, and it is easier to add. Here 1 is `001` and 4 is `100`. They have no column with two ones, so xor gives the answer: `101`.

For 13 + 11 it takes more rounds, because new carries appear:

```text
              a          b = carries      still to add
start       001101        001011          13 + 11
round 1     000110        010010           6 + 18
round 2     010100        000100          20 +  4
round 3     010000        001000          16 +  8
round 4     011000        000000          24 +  0
```

Read the right side from top to bottom: every line is 24. That is the whole idea. The sum stays the same, and the carries run out. Also look at the right end of the carry column. After round 1 it ends in at least one 0, after round 2 in at least two, after round 3 in at least three.

#### Algorithm

1. While b is not 0:
   - `carry = (a & b) << 1`;
   - `a = a ^ b`;
   - `b = carry`.
2. Return a.

#### Why it is correct

**The sum of a and b never changes** (the invariant). In a column with one 1, xor keeps the 1. In a column with two ones, xor writes 0, and the shifted carry writes a 1 one column further left, which is worth the same. A carry out of the leftmost column is lost, in the same way in which Java's own `+` loses it.

**The loop ends.** After the first round, the shift has put a 0 in the rightmost column of b. A carry can only come from a column where both numbers have a 1. So in the next round there is no carry from the rightmost column, and after the shift b ends in two zeros. After r rounds, b ends in at least r zeros. After 32 rounds, all 32 bits of b are 0.

**At the end** b is 0, so a is the sum.

**The 20-second version to say to the interviewer:**

> "Xor is the sum of each column without carries. And, shifted left by one, is all the carries in their places. Together they are worth the same as a and b, so I replace the pair and repeat. Each round adds at least one more zero to the right end of the carries. So after at most 32 rounds the carry is 0, and xor holds the sum. Negative numbers work too, because two's complement uses the same column rule."

#### Dry run

a = 2, b = 3, with 4 bits shown:

| Round | a | b | a & b | carry | new a = a ^ b | new b |
|---|---|---|---|---|---|---|
| 1 | `0010` (2) | `0011` (3) | `0010` | `0100` (4) | `0001` (1) | 4 |
| 2 | `0001` (1) | `0100` (4) | `0000` | `0000` (0) | `0101` (5) | 0 |

b is 0. The answer is 5, after 2 rounds instead of 32.

a = 13, b = 11:

| Round | a | b | carry | new a | new b |
|---|---|---|---|---|---|
| 1 | `001101` (13) | `001011` (11) | `010010` (18) | `000110` (6) | 18 |
| 2 | `000110` (6) | `010010` (18) | `000100` (4) | `010100` (20) | 4 |
| 3 | `010100` (20) | `000100` (4) | `001000` (8) | `010000` (16) | 8 |
| 4 | `010000` (16) | `001000` (8) | `000000` (0) | `011000` (24) | 0 |

The answer is 24.

#### Java code

```java title="Approach 3: xor for the digits, and for the carries (recommended)"
class Solution {
    public int getSum(int a, int b) {
        while (b != 0) {
            int carry = (a & b) << 1;            // columns with two ones, moved one to the left
            a = a ^ b;                           // every column added without its carry
            b = carry;                           // the carries are still to be added
        }
        return a;
    }
}
```

#### Time complexity

**O(w)** in the worst case, with w = 32 bits: at most 32 rounds of three operations. I ran all 4,004,001 pairs that the statement allows. The largest number of rounds was 32, for example for −1 and 1. The average was about 8.6.

It is not always faster than Approach 2. Both have the same bound. Approach 3 stops as soon as there is no carry.

#### Space complexity

**O(1)**: one extra variable.

## 5. Comparison table

|b| is the size of b without its sign, at most 1000 here. w is the number of bits, 32 for an `int`. There is no randomness, so the "expected" column shows the typical work.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Count one step at a time | O(\|b\|) | O(\|b\|) rounds, plus O(w) for a step across zero | O(1) |
| 2. Column by column | O(w), always 32 rounds | O(w) | O(1) |
| 3. Xor and carries | O(w), about 9 rounds on average over the allowed inputs | O(w), 32 rounds | O(1) |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Count one step at a time | Easy to explain; shows a carry in its smallest form | Hopeless for large numbers; needs code for both directions | As a first sentence |
| 2. Column by column | It is the method from school; easy to prove | More code; the carry needs three terms | If you cannot see Approach 3, or if the digits come one at a time |
| 3. Xor and carries | Four lines; no case for negative numbers | You must be able to say why it ends | The answer |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 3. It is short, and each line has a one-sentence reason.

**Is it optimal?** For a fixed width of 32 bits all of this is constant time, so there is no better order of growth to look for. There are circuits that find all carries in about log₂ 32 = 5 steps (see the follow-ups). They need more code and are not expected here.

**In real code:** write `a + b`. The processor does it in one instruction. This problem is about whether you know what that instruction does.

**When to stop:** when you have traced one pair with a negative number and said why the loop ends. If you give only the four lines, expect the question "why does it stop?".

## 7. Interview script: code it and test it

### What I say while coding

> "The loop runs while b is not 0. I write `b != 0` and not `b > 0`, because b may be negative, at the start and also later as a carry."

> "First I save the carry: a and b, shifted left by one. I need a variable for it, because the next line changes a."

> "Then a becomes a xor b, and b becomes the carry."

> "There's no plus and no minus, also not hidden in a loop header."

### Testing out loud

**Normal case, a = 2, b = 3:** carry = `0100`, a = `0001`, b = `0100`. Round 2: carry = 0, a = `0101`. Result 5. Correct.

**One number is 0, a = 7, b = 0:** the loop does not run. Result 7. The other way round, a = 0, b = 7: carry = 0, a = 7, b = 0. One round, result 7. Correct.

**Mixed signs, a = 5, b = −3:** the last 8 of the 32 bits:

| Round | a | b | new a | new b |
|---|---|---|---|---|
| 1 | `…00000101` (5) | `…11111101` (−3) | `…11111000` (−8) | `…00001010` (10) |
| 2 | `…11111000` (−8) | `…00001010` (10) | `…11110010` (−14) | `…00010000` (16) |
| 3 | `…11110010` (−14) | `…00010000` (16) | `…11100010` (−30) | `…00100000` (32) |

Check the sum in each row: 5 − 3, −8 + 10, −14 + 16, −30 + 32. Always 2. From here on, the single 1 in b moves one place to the left per round and clears one of the leading ones of a. After round 30 it has fallen out, b is 0 and a is 2. Correct.

**Opposite numbers, a = −5, b = 5:** round 1 gives a = −2 and b = 2, then −4 and 4, −8 and 8, and so on. After round 32, both are 0. Result 0. This is the longest possible run.

**Two negative numbers, a = −2, b = −3:** `…1110` and `…1101`. Xor is `…0011` (3), the carry is `…1000` (−8). Round 2: xor is `…1011` (−5), no more carries. Result −5. Correct.

**Largest and smallest sum:** 1000 and 1000 are equal, so xor is 0 and the carry is 2000. Round 2 gives 2000. In the same way −1000 and −1000 gives −2000 after 2 rounds. Correct.

## 8. Time plan for the interview

The code is four lines. In a 45-minute interview, plan about 20 minutes for this question, most of it for explaining.

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 3 min | Which operators are forbidden? Negative numbers? How are they stored? |
| Paper example | 3 min | 2 + 3 or 13 + 11 in columns |
| Column method | 4 min | Digit is xor, carry is "at least two ones" |
| All columns at once | 4 min | Why the pair keeps its sum, why the loop ends |
| Code | 2 min | Approach 3 |
| Trace | 4 min | 2 + 3, then 5 + (−3) |
| The rest | about 25 min | Follow-ups, or the next problem |

**Where the time should go:** the argument that the loop ends, and one trace with a negative number.

**If you get stuck:**

1. Write the four cases of adding two bits in a table. Read the two result columns: one is xor, the other is and.
2. If you do not see how to do all columns at once, code Approach 2. It is a complete answer.
3. If negative numbers confuse you, use 4 bits and check −1 + 1 by hand: `1111` and `0001`.
4. If the loop seems endless, look only at the rightmost 1 of b and follow it for three rounds.

## 9. Interviewer challenges

### About correctness

#### Why does the loop always end?

**What they are testing:** whether you know the reason or only remember the code.

**How to reason:** find something that moves in one direction in every round. Look at the right end of b.

**What I say:** "The new b is an and, shifted left by one. So it ends in a 0. In the next round, that column can't produce a carry, because a carry needs a 1 in both numbers. After the shift, b ends in two zeros. Each round adds one more zero at least. After 32 rounds all 32 bits are zero."

**Nuance:** "b gets smaller" is the wrong argument. For a = −5 and b = 5, b is 5, 2, 4, 8, 16 and so on. As a value it grows. What grows for sure is the number of zeros at its right end.

#### Where do you handle negative numbers?

**What they are testing:** whether you understand two's complement, or were lucky.

**How to reason:** say what the leftmost bit is worth, and what happens to the last carry.

**What I say:** "Nowhere, and that's correct. In two's complement the leftmost bit counts −2^31. The other columns follow the normal rule. A carry out of the leftmost column would be worth 2^32, and dropping it changes nothing modulo 2^32. The true sum fits into 32 bits, so the pattern that stays is the right one."

**Nuance:** this also means that the method behaves like Java's `+` on overflow. For the largest `int` and 1 it returns −2,147,483,648, the same as `+`. The limits of this problem never lead there.

#### Would the same code work in Python?

**What they are testing:** whether you know which part of your argument depends on the language.

**How to reason:** the proof uses "after 32 rounds all bits are gone". Ask what happens without a fixed width.

**What I say:** "Not for mixed signs. Python's whole numbers have no last column on the left. A negative number behaves as if it had endlessly many ones there. For −1 and 1 the carry would move left forever. I'd cut both numbers to 32 bits with a mask in each round, and at the end turn patterns with a leading 1 back into negative numbers."

**Nuance:** I checked this argument in Java by doing the same with `long`: −1 and 1 then take 64 rounds instead of 32. The number of rounds is given by the width of the type.

### About the code

#### Is `<<` not a multiplication by two, so an addition in disguise?

**What they are testing:** whether you can defend your reading of the rules calmly.

**How to reason:** separate what an operator means as a number from what it does with bits.

**What I say:** "In value, yes, it doubles the number. But it only moves bits to another place. No column is added to another one. The statement forbids `+` and `-`. If shifting were also forbidden, I'd have to ask what is left."

**Nuance:** `a * 2` would follow the letter of the rule too, but a multiplication contains additions. Tricks such as `a - (-b)`, a `StringBuilder` whose length is measured, or a library method are not what the question wants to see.

## 10. Follow-up questions the interviewer might ask

**"Now subtract, also without + and −."**
a − b is a plus the negative of b. The negative of b is `~b` plus 1: flip all bits, then one up. So it is `getSum(a, getSum(~b, 1))`. For 5 and 3: `~3` is −4, one up is −3, and 5 plus −3 is 2. Two calls, O(w) time, O(1) memory.

**"Multiply two numbers with it."**
Go through the bits of b. For every 1 at position i, add `a << i` to the result with `getSum`. That is up to 32 additions of up to 32 rounds each: O(w²) time, O(1) memory. It is the paper method for multiplication in base 2.

**"Tell me when the sum overflows."**
An overflow is only possible if both numbers have the same sign. It happened if the result has the other sign. In bits: `((a ^ sum) & (b ^ sum)) < 0`. O(1) after the sum.

**"The numbers have a million bits each and come as strings."**
Then no operator covers all columns, and Approach 2 is the right base: one pass from the right with a carry, O(n) time. That is [[nc-add-binary|Add Binary]]. The loop of Approach 3 could need n rounds over n bits in the worst case, O(n²).

**"Can you need fewer than 32 rounds in the worst case?"**
Yes. A block of columns passes a carry on if every column in it has exactly one 1. Compute this for blocks of 1 column, then 2, 4, 8 and 16. After 5 steps you know all carries. This is called a carry-lookahead or prefix adder, and it takes O(log w) steps. Processors use ideas of this kind.

```java title="All carries in five steps" fragment="public int getSum(int a, int b)"
int makes = a & b;                               // the block creates a carry by itself
int passes = a ^ b;                              // the block hands an incoming carry on
for (int size = 1; size < 32; size <<= 1) {
    makes |= passes & (makes << size);
    passes &= passes << size;
}
return a ^ b ^ (makes << 1);
```

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Stopping after one round.** Combining xor and the shifted carries with `|` gives 5 for 2 and 3, so it looks finished. For 3 and 1 it gives 2 instead of 4, because the carry meets another 1. Choose a test with a longer chain of carries.
- **Splitting into cases by sign.** It is not needed, and each case is a new chance for a mistake.
- **Arguing that b gets smaller.** It often gets larger. Count the zeros at its right end.
- **Hiding a plus in the loop header.** `for (int i = 0; i < 32; i++)` breaks the rule. Move a mask with `<<=`.

### Implementation mistakes

I ran each of these mistakes. The outputs are real.

> [!MISTAKE] Looping while b > 0
> For a = 5 and b = −3 the loop never starts, and the result is 5 instead of 2. For a = −3 and b = 5 it stops when the carry reaches the leftmost bit and turns negative. The result is −2147483646 instead of 2.

> [!MISTAKE] Changing a before the carry is computed
> `a = a ^ b; b = (a & b) << 1;` uses the new a for the carry. For 2 and 3 the result is −1 instead of 5. Save the carry first.

- **Forgetting the shift** (`carry = a & b`): 2 and 3 gives 3. The carry is added in the column that it came from.
- **Forgetting the old carry in Approach 2** (`carry = (x & y) << 1`): 3 and 1 gives 0 instead of 4. The second column has one 1 from a and one from the carry, and that must carry on.
- **Using only 11 columns in Approach 2** because 2000 needs 11 bits: 2 and 3 works, but 2 and −3 gives 2047 instead of −1. A negative number has ones up to the 32nd column.
- **Writing `mask > 0` in Approach 2:** the mask for the leftmost column is negative, so that column is skipped. 2 and −3 gives 2147483647 instead of −1.
- **Leaving out `mask != 0` in `decrement`:** 0 has no 1 that could stop the loop. The mask becomes 0, `x & 0` is always 0, and the loop runs forever. It happens for 1 and −2, when a passes 0.

## 12. Pattern recognition

**The pattern:** split an operation into the part that treats all bits on their own (xor) and the part that connects neighbours (the carry). Do both for the whole number, and repeat until nothing is left to connect.

**Signals in the problem statement:**

- An arithmetic operator is forbidden. Then think of what it does with single digits.
- "Exactly one of the two" points to xor, "both" points to and.
- A fixed number of bits: a loop that moves something to the left by one place per round ends after at most 32 rounds.

**Related problems in this list:**

- [[nc-add-binary|Add Binary]]: the column method with a carry, for numbers of any length.
- [[nc-single-number|Single Number]]: also uses xor as "adding without carries".
- [[nc-number-of-1-bits|Number of 1 Bits]]: removes one 1 per round. Here every round removes at least one possible place for a carry.
- [[nc-plus-one|Plus One]]: "one up" in base 10. The nines at the end become 0, like the ones in Approach 1.

**Takeaway:** a + b is (a ^ b) plus twice (a & b). Xor adds, and tells you what was forgotten.

## 13. 60-second revision card

**Key insight:** xor is the sum without carries. And, shifted left by one, is the carries. Add these two in the same way until there is no carry.

**Invariant:** a plus b is the same after every round. After r rounds, b ends in at least r zeros.

**Complexity:** O(w) time with w = 32 bits, so at most 32 rounds. O(1) memory.

**Code skeleton:**

```java title="Add without plus" fragment="public int getSum(int a, int b)"
while (b != 0) {
    int carry = (a & b) << 1;
    a ^= b;
    b = carry;
}
return a;
```

**Main traps:**

- `b != 0`, not `b > 0`.
- Compute the carry before you change a.
- Do not forget the shift.
- No `i++` in a loop header.

**What to say in one breath:** "Xor adds each column without the carry, and `(a & b) << 1` puts every carry into its place. The pair keeps its sum, so I repeat with the new pair. The carries get one more zero at the right end in each round, so after at most 32 rounds they are gone. Two's complement makes negative numbers work without extra code."
