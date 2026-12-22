---
problemId: nc-add-binary
title: Add Binary
source: neetcode
sourceUrl: https://leetcode.com/problems/add-binary/
difficulty: easy
patterns: [bit-manipulation, two-pointers, simulation]
relatedLessons: [a13-and-or-xor, a1-strings-stringbuilder, a2-two-pointers, a14-edge-cases]
companies: []
timeToSolve: 15
---

## 1. Problem restatement

You get two strings `a` and `b`. Each one is a number written in binary, so it contains only the characters `0` and `1`. Return the sum of the two numbers, again as a binary string.

**Example 1**

- Input: `a = "11"`, `b = "1"`
- Output: `"100"`
- Why: 3 + 1 = 4, and 4 is `100` in binary.

**Example 2**

- Input: `a = "1010"`, `b = "1011"`
- Output: `"10101"`
- Why: 10 + 11 = 21, and 21 is `10101` in binary.

**What the problem statement guarantees**

- 1 ≤ a.length, b.length ≤ 10^4.
- `a` and `b` contain only `0` and `1`.
- Neither string has leading zeros, except for the number zero itself, which is `"0"`.

## 2. Practice first: try it before reading on

If you have not solved this yet, stop here and try it. The first idea that comes to mind passes both examples and still fails. Look at the constraints before you write code. Everything below this section stays hidden until you ask for it.

**How to practise**

1. Set a timer for 15 minutes and talk out loud.
2. Read the largest possible length again. Which Java type can hold such a number?
3. Add `1010` and `1011` on paper, one below the other, as you learned for decimal numbers.
4. Do the same with `1111` and `1`. How long is the result?
5. Then write the code. Test it with strings of different lengths.

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> You do not need the value of the numbers. On paper you add two long numbers without ever saying how large they are. Which digits do you look at in one step?

> [!HINT] Hint 2: the kind of tool you need
> Go through both strings from the right end, with one position for each. Besides the two digits, one more small piece of information goes from step to step.

> [!HINT] Hint 3: almost the whole plan
> In each step, add the carry and the digits that still exist. The new digit is the sum modulo 2 and the new carry is the sum divided by 2. Go on while there is a digit in `a`, a digit in `b` or a carry. The digits come out from right to left, so reverse them at the end.

**Check yourself before revealing the walkthrough**

- [ ] My method returns `"10101"` for `"1010"` and `"1011"`
- [ ] It returns `"10000"` for `"1111"` and `"1"`, one digit longer than the input
- [ ] It returns `"0"` for `"0"` and `"0"`
- [ ] It works for two strings of 10,000 characters

## 3. Interview script: understand the problem (≈2 min)

**Me:** Two numbers in binary, given as strings, and I return their sum as a binary string. How long can the strings be?

**Interviewer:** Up to 10,000 characters.

**Me:** Then converting to a number type is not an option in general. A `long` has 64 bits. Ten thousand binary digits are far more than any primitive type holds.

**Interviewer:** That's the point of the problem.

**Me:** Can the strings have different lengths?

**Interviewer:** Yes.

**Me:** Leading zeros, empty strings, a minus sign?

**Interviewer:** None of these. Zero is the string `"0"`.

**Me:** And the result should not have leading zeros either, I suppose. So `"0"` plus `"0"` is `"0"` and not `"00"`.

**Interviewer:** Right.

**Me:** Let me add Example 2 on paper, from right to left. In binary, 1 + 1 is 2, which is `10`: I write 0 and carry 1.

```text
carry    1 0 1 0
         ---------
a          1 0 1 0
b          1 0 1 1
         ---------
sum      1 0 1 0 1
```

**Me:** The rightmost column gives 0 + 1 = 1. The next one 1 + 1, so 0 and a carry of 1. Then 0 + 0 + 1 = 1. Then 1 + 1 again: 0, carry 1. The last carry becomes a new digit in front.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| Lengths up to 10^4 | No primitive type can hold the numbers. I work on the characters. |
| Only `0` and `1` | A digit is `c - '0'`. No checks for other characters. |
| At least one character each | Both strings have a last digit. |
| No leading zeros in the input | The sum has none either, if I add no digit without a reason. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| The lengths can differ | One string can end earlier. Its missing digits count as 0. |
| The result has no leading zeros | I write the last carry only if it is 1. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| Both numbers are zero or positive | There is no sign in the input. |
| Library classes may be forbidden | `BigInteger` would solve it in one line. I ask, and I plan without it. |

### Edge cases I will keep in mind

- `"0"` and `"0"`: the result is one digit, `"0"`.
- `"1"` and `"0"`: one number is zero.
- `"1111"` and `"1"`: a carry runs through all digits, and the result is longer.
- `"1"` and `"111"`: the first string is the shorter one.
- Two strings with 10,000 ones.

## 4. Think out loud: from first idea to best solution

> "The short way is: convert to numbers, add, convert back. I say it, and I say why it breaks. A class for large numbers repairs it, but then the class does all the work. Adding by hand, column by column, needs no large number at all."

### Approach 1: Convert to `long` (fails for long strings)

#### What I say out loud

> "Java can read a binary string as a number, and it can write a number in binary. So: read, add, write. This works while the numbers fit into a `long`. With up to 10,000 digits they don't, so this is only a starting point."

#### Intuition

The strings are numbers, and the processor can add numbers. The conversion is the only obstacle.

#### Algorithm

1. Read `a` and `b` as `long` values in base 2.
2. Add them.
3. Write the sum as a binary string.

#### Why it is correct

Within its limits it does what the task says: the value of `a` plus the value of `b`. The limit is the type. A positive `long` has at most 63 binary digits. For 64 digits or more, `Long.parseLong` throws a `NumberFormatException`.

With exactly 63 digits something odd happens. The sum of two such numbers can be larger than the largest `long`, and the stored value is then negative. `Long.toBinaryString` prints the 64 bits without a sign, so the text is still right. I tested this with two strings of 63 ones. I would not want to depend on it in real code.

#### Dry run

`a = "1010"`, `b = "1011"`:

| Step | Value |
|---|---|
| read `a` | 10 |
| read `b` | 11 |
| add | 21 |
| write in binary | `"10101"` |

#### Java code

```java title="Approach 1: convert to long (only for small lengths, up to 63 digits)"
class Solution {
    public String addBinary(String a, String b) {
        return Long.toBinaryString(toLong(a) + toLong(b));
    }

    /** Throws a NumberFormatException if the number has more than 63 binary digits. */
    private static long toLong(String binary) {
        return Long.parseLong(binary, 2);
    }
}
```

#### Time complexity

**O(n + m)**, where n and m are the lengths of `a` and `b`. Since it works only up to 63 digits, this bound says little.

#### Space complexity

**O(n + m)** for the new string at most. The numbers themselves need O(1).

#### The bridge to the next approach

> "The idea is right and the type is too small. Java has a class for whole numbers of any size: `BigInteger`. It keeps the number in an array of `int` values and adds them with a carry from one to the next."

### Approach 2: Use `BigInteger`

#### What I say out loud

> "The same three steps, with a type that has no such limit. In a real project I might write exactly this. In an interview I ask whether it's allowed, because it hides the part you probably want to see."

#### Intuition

`BigInteger` can hold ten thousand binary digits: that is an array of 313 `int` values. Reading, adding and writing are methods of the class.

#### Algorithm

1. Create a `BigInteger` from each string, in base 2.
2. Add them.
3. Convert the sum to a string in base 2.

#### Why it is correct

Each step does what the documentation of the class promises, for numbers of any size that occurs here. `toString(2)` writes no leading zeros, and it writes `"0"` for zero.

#### Dry run

`a = "1010"`, `b = "1011"`: the values are 10 and 11, the sum is 21, and the text is `"10101"`. With two strings of 10,000 ones the result has 10,001 digits, where Approach 1 throws an exception.

#### Java code

```java title="Approach 2: BigInteger"
import java.math.BigInteger;

class Solution {
    public String addBinary(String a, String b) {
        BigInteger sum = new BigInteger(a, 2).add(new BigInteger(b, 2));
        return sum.toString(2);
    }
}
```

#### Time complexity

It depends on the implementation, and **the conversion costs more than the addition**. In the source of JDK 17, the constructor reads 30 binary digits at a time. For each group it multiplies the whole array of `int` values by 2^30 and adds the group. So reading n digits takes **O(n²)** steps with a small factor. For n = 10^4 that is about 333 groups times 313 values, so about 10^5 multiplications. That is still fast. Other versions may do it differently.

#### Space complexity

**O(n + m)** for the two numbers, the sum and the text.

#### The bridge to the next approach

> "It works, but look at the detour. The digits are given in binary, and I want digits in binary. In between I pack them into another form and unpack them again. On paper I never do that. I add column by column, and each column needs only two digits and the carry."

### Approach 3: Add column by column from the right (recommended)

#### What I say out loud

> "I add as on paper. Two positions start at the right ends. In each step I add the carry and the two digits, if they still exist. The sum is between 0 and 3. Its last binary digit goes into the result, and the rest is the next carry. I go on until both strings are used up and no carry is left. The digits come out in the wrong order, so I reverse at the end."

#### Intuition

One column has at most three ones: two digits and a carry. So there are four cases.

| Ones in the column | Sum in binary | Digit to write | New carry |
|---|---|---|---|
| 0 | `00` | 0 | 0 |
| 1 | `01` | 1 | 0 |
| 2 | `10` | 0 | 1 |
| 3 | `11` | 1 | 1 |

The digit is the last binary digit of the sum: `sum % 2`, or `sum & 1`. The carry is the digit before it: `sum / 2`, or `sum >> 1`. The carry is never more than 1, because three ones are the maximum.

If one string is shorter, its missing digits count as 0. Nothing has to be filled up in the strings.

```text
a = "11"           1 1
b = "1"              1        nothing here counts as 0
                 -----
                 1 0 0
                 ^
                 the last carry becomes a digit
```

#### Algorithm

1. `i` = last index of `a`, `j` = last index of `b`, `carry = 0`.
2. While `i >= 0` or `j >= 0` or `carry > 0`:
   - `sum = carry`, plus the digit at `i` if there is one, plus the digit at `j` if there is one.
   - Append `sum & 1` to the result.
   - `carry = sum >> 1`. Move `i` and `j` one place to the left.
3. Reverse the result and return it.

#### Why it is correct

**Invariant:** after k steps, the k digits written so far together with the carry (which stands for `carry · 2^k`) are the exact sum of the last k digits of `a` and `b`.

- At the start, no digits are used, and the sum and the carry are 0.
- Step k + 1 adds the next column. The value `sum` is written as `2 · (sum >> 1) + (sum & 1)`. So nothing is lost: one part stays in this column, and the other part moves to the next one with twice the worth.

When the loop ends, all digits are used and the carry is 0. So the written digits are the exact sum.

**No leading zero:** the last digit written is either a carry of 1, or the first digit of the longer string plus what came in. The first digit of a number other than zero is 1. If the last column's sum is 1 or 3, the digit is 1. If it is 2, a carry follows and writes a 1. Only for `"0"` plus `"0"` the result starts with 0, and there it is right.

**The 20-second version:** "It's the addition from school in base 2. Each column has at most three ones. I write the sum modulo two and carry the sum divided by two. A shorter number counts as zeros. The loop runs while there is a digit or a carry, so a longer result comes out by itself."

#### Dry run

`a = "1010"`, `b = "1011"`:

| Step | i, j | Digits | Carry in | sum | Digit written | Carry out | Result so far (backwards) |
|---|---|---|---|---|---|---|---|
| 1 | 3, 3 | 0 + 1 | 0 | 1 | 1 | 0 | `1` |
| 2 | 2, 2 | 1 + 1 | 0 | 2 | 0 | 1 | `10` |
| 3 | 1, 1 | 0 + 0 | 1 | 1 | 1 | 0 | `101` |
| 4 | 0, 0 | 1 + 1 | 0 | 2 | 0 | 1 | `1010` |
| 5 | −1, −1 | none | 1 | 1 | 1 | 0 | `10101` |

Reversed: `"10101"`. This result reads the same in both directions, so it does not test the reversing. `"100"` plus `"10"` does: the digits come out as `011`, and the result is `"110"`.

#### Java code

```java title="Approach 3: column by column with a carry (O(n + m))"
class Solution {
    public String addBinary(String a, String b) {
        StringBuilder digits = new StringBuilder();     // from the last digit to the first
        int i = a.length() - 1, j = b.length() - 1;
        int carry = 0;
        while (i >= 0 || j >= 0 || carry > 0) {
            int sum = carry;
            if (i >= 0) sum += a.charAt(i--) - '0';
            if (j >= 0) sum += b.charAt(j--) - '0';
            digits.append(sum & 1);                     // the digit of this column
            carry = sum >> 1;                           // the part for the next column
        }
        return digits.reverse().toString();
    }
}
```

#### Time complexity

**O(max(n, m))**: the loop runs once per column, and once more if a carry is left. That is at most 10,001 rounds of constant work. Appending to a `StringBuilder` takes constant time on average over many calls, because it enlarges its memory in growing steps. That is how the current implementation behaves. Reversing is one more pass.

#### Space complexity

**O(max(n, m))** for the digits. The output needs that much too. Besides it, there are four `int` variables.

## 5. Comparison table

n and m are the lengths of `a` and `b`.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Convert to `long` | O(n + m), up to 63 digits | throws an exception for longer strings | O(1) besides the output |
| 2. `BigInteger` | O(n² + m²) for reading in JDK 17, with a small factor | O(n² + m²) | O(n + m) |
| 3. Column by column | O(max(n, m)) | O(max(n, m)) | O(max(n, m)) for the digits, which become the output |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. `long` | One line | Fails for more than 63 digits | Only if the lengths are known to be small |
| 2. `BigInteger` | One line, any length | Hides the algorithm, slower conversion | In real code |
| 3. Column by column | Linear, any length, works for other bases | Needs care at the ends | The answer to give |

## 6. Which solution to give, and when to stop optimizing

**The solution I recommend:** Approach 3. I say in one sentence why a `long` is not enough, and I offer `BigInteger` as the practical answer.

**Is it optimal?** Yes. In the worst case every digit can change the result, so a correct method has to read essentially all of them. The output alone has up to max(n, m) + 1 characters.

**When another is better in practice:** if the numbers are used in further calculations, keep them as `BigInteger` and convert only at the end.

**Where to stop:** here. Handling 32 columns at once with `int` blocks is possible and faster by a constant factor. For 10,000 digits nobody would notice.

## 7. Interview script: code it and test it

### What I say while coding

> "Two positions, `i` and `j`, at the right ends. They move separately, because the lengths can differ."

> "The loop condition has three parts: a digit in `a`, a digit in `b`, or a carry. With the carry in the condition I need no extra code after the loop."

> "`charAt` gives a character, so I subtract `'0'` to get 0 or 1."

> "I append and reverse at the end. Inserting at the front would move all characters in every step."

### Testing out loud

**Example 2 (normal case):** traced in section 4. It returns `"10101"`.

**Example 1:** `"11"` and `"1"`:

| Digits | Carry in | sum | Digit written | Carry out |
|---|---|---|---|---|
| 1 + 1 | 0 | 2 | 0 | 1 |
| 1, none | 1 | 2 | 0 | 1 |
| none | 1 | 1 | 1 | 0 |

Backwards `001`, so it returns `"100"`.

**`"0"` and `"0"`:** one round with sum 0. It writes `0`, the carry is 0, and the loop ends. It returns `"0"`.

**`"1"` and `"0"`:** one round with sum 1. It returns `"1"`.

**`"1111"` and `"1"`:** the first four rounds all have sum 2, so they write 0 and carry 1. The fifth round has only the carry. It returns `"10000"`.

**`"1"` and `"111"`:** the same with the shorter string first. `i` is −1 after the first round, and the digits come from `b` alone. The sums are 2, 2, 2, 1. It returns `"1000"`.

**Two strings with 10,000 ones:** the first sum is 2, all others are 3, and the last round has only the carry. The result is 10,000 ones followed by a 0. My tests compare it with `BigInteger`.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 3 min | Length up to 10^4, no leading zeros, different lengths |
| Conversion idea | 3 min | Why `long` fails, `BigInteger` as an option |
| Paper addition | 5 min | One example with a carry, the four cases of a column |
| Code | 6 min | One loop with three conditions |
| Test | 6 min | Different lengths, a carry at the end, zero |
| Follow-ups | 17 min | Other bases, no plus operator, many numbers |
| Reserve | 5 min | |

The length limit is the first thing to say. A candidate who converts to `int` without comment loses points, even if both examples pass.

**When stuck on different lengths:** imagine zeros in front of the shorter string. In the code this is the `if (i >= 0)`: without a digit, nothing is added.

**When the code gets long:** some write three loops, one for both strings and one for each rest. Move the conditions inside a single loop instead.

## 9. Interviewer challenges

### About the idea

#### Why not convert the strings to numbers?

**What they are testing:** whether you read the constraints.

**How to reason:** compare the number of digits with the bits of the type.

**What I say:** "With `int` it fails at 32 digits, with `long` at 64: `parseLong` throws a `NumberFormatException`. Here there can be 10,000 digits. `BigInteger` can hold them. If it's allowed, it's one line, but I'd like to show the addition itself."

**Nuance:** both examples have at most four digits, so they do not show the problem.

#### Can the carry ever be 2?

**What they are testing:** whether you can bound a variable.

**How to reason:** find the largest sum of a column.

**What I say:** "No. The carry starts at 0. If the carry that comes in is at most 1, the sum is at most 1 + 1 + 1 = 3, and 3 divided by 2 is 1. So the new carry is at most 1 again. That holds for every column."

**Nuance:** with k numbers at once this changes. The carry can then grow up to k − 1.

### About the code

#### Why do you reverse at the end instead of inserting at the front?

**What they are testing:** the cost of string operations.

**How to reason:** ask what happens to the characters that are already there.

**What I say:** "`insert(0, …)` moves all characters one place to the right. For the k-th digit that's k − 1 moves, so together about n²/2. For 10,000 digits it's 50 million character moves instead of about 20,000 steps. Appending and one reverse is linear."

**Nuance:** another linear way is a `char` array with max(n, m) + 1 places, filled from the back. Then nothing is reversed, but the first place stays empty if there is no last carry, and this needs a check. See [[a1-strings-stringbuilder|strings and StringBuilder]].

#### Can you do it without `+` on the digits?

**What they are testing:** the link between addition and bit operators.

**How to reason:** read the table of the four cases as two logical rules.

**What I say:** "The digit is 1 if an odd number of the three inputs are 1. That's XOR: `x ^ y ^ carry`. The carry is 1 if at least two are 1: `(x & y) | (carry & (x ^ y))`. A processor adds with exactly these two rules, one per column."

**Nuance:** the same idea works on whole numbers instead of single columns. XOR adds without carries, AND shifted left gives the carries, and this repeats until no carry is left. That is [[nc-sum-of-two-integers|Sum of Two Integers]]. For long strings it is a bad choice: with 1,000 ones plus 1 it needed 1,001 rounds in my test, each over the whole number.

## 10. Follow-up questions the interviewer might ask

**"The digits are decimal, or in any base B."**
Replace 2 by B: the digit is `sum % B` and the carry is `sum / B`. The carry is still at most 1, because the largest sum is 2(B − 1) + 1 = 2B − 1. O(max(n, m)) time.

**"Add k binary strings."**
Add them one after another: O(k · L) time for a longest length L, plus the growth of the sum. Or add all k digits of a column at once and allow a larger carry, up to k − 1. After the last column, the carry can have several digits, and the loop writes them one by one.

**"Multiply two binary strings."**
For each 1 in `b`, add a shifted copy of `a`. O(n · m) time. [[nc-multiply-strings|Multiply Strings]] does it with decimal digits.

**"The digits arrive from left to right, as two streams of equal length."**
A later carry can change earlier digits, but only through a run of columns with sum 1. So keep back one digit and the number of ones after it. When a column has sum 0, the kept digits are final. When it has sum 2, add 1 to the kept digit and turn the ones into zeros. O(n) time, O(1) memory for a digit and a counter. I compared this with normal addition on 20,000 random pairs.

**"The numbers are linked lists, the last digit first."**
Then the order is already right, and nothing has to be reversed. The loop is the same. This is [[nc-add-two-numbers|Add Two Numbers]].

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Converting to `int` or `long`.** `Integer.parseInt` throws a `NumberFormatException` for 32 ones, and `Long.parseLong` for 64 ones (verified).
- **Adding from the left.** The first characters of two strings of different lengths do not have the same worth. Columns must be aligned at the right end.
- **Thinking that the result is as long as the longer input.** It can have one digit more.
- **Testing only with results that read the same in both directions.** `"10101"` hides a missing `reverse()`.

### Implementation mistakes

> [!MISTAKE] Forgetting the last carry
> With the condition `i >= 0 || j >= 0` and nothing after the loop, `"1111"` + `"1"` returns `"0000"` (verified). Put `carry > 0` into the condition.

- **`&&` instead of `||`.** The loop then stops when the shorter string ends. `"1111"` + `"1"` returns `"10"` when the last carry is appended (verified). Example 2 still passes, because its strings have equal lengths.
- **No `- '0'`.** The characters have the values 48 and 49. `"11"` + `"1"` returns `"11000100"` (verified).
- **`append('0' + sum % 2)`.** This is an `int`, so the text `48` or `49` is appended. `"11"` + `"1"` returns `"948484"` (verified). Append `sum % 2`, or cast to `char`.
- **No `reverse()`.** `"100"` + `"10"` returns `"011"` (verified).
- **Never setting the carry back to 0.** With only `if (sum > 1) carry = 1;` and the last carry written after the loop, Example 2 returns `"11101"` (verified). With `carry > 0` in the condition, such a loop never ends.

## 12. Pattern recognition

**The pattern:** addition by hand. Two positions move from right to left, one small carry goes along, and the loop condition covers "a digit is left or a carry is left".

**Signals in the problem statement:**

- Numbers are given as strings, arrays or lists of digits.
- The length is far beyond 64 bits.
- The result can be one digit longer.
- The inputs can have different lengths.

**Related problems in this list:**

- [[nc-plus-one|Plus One]]: the same carry, with an array of decimal digits and 1 as the second number.
- [[nc-add-two-numbers|Add Two Numbers]]: the same loop on linked lists.
- [[nc-multiply-strings|Multiply Strings]]: many columns and many carries.
- [[nc-sum-of-two-integers|Sum of Two Integers]]: the same addition with bit operators on whole numbers.
- [[nc-merge-strings-alternately|Merge Strings Alternately]]: two positions in two strings of different lengths.

**Takeaway:** if a number is too large for a type, work on its digits. One column at a time needs only the digits and a carry.

## 13. 60-second revision card

**Key insight:** a column has at most three ones, so the carry is 0 or 1. Digit: sum modulo 2. Carry: sum divided by 2.

**Invariant:** after k steps, the written digits plus the carry are the exact sum of the last k digits.

**Complexity:** O(max(n, m)) time, and the same space for the output.

**Code skeleton:**

```java title="Add Binary: one loop with a carry" fragment="public String addBinary(String a, String b)"
StringBuilder digits = new StringBuilder();
int i = a.length() - 1, j = b.length() - 1, carry = 0;
while (i >= 0 || j >= 0 || carry > 0) {
    int sum = carry;
    if (i >= 0) sum += a.charAt(i--) - '0';
    if (j >= 0) sum += b.charAt(j--) - '0';
    digits.append(sum & 1);
    carry = sum >> 1;
}
return digits.reverse().toString();
```

**Main traps:**

- The strings are too long for `long`.
- `||` with three parts, including the carry.
- `- '0'` for the digit value.
- Reverse at the end.

**What to say in one breath:** "The numbers are too long for any primitive type, so I add as on paper. From the right, I add two digits and the carry, write the sum modulo two and carry the sum divided by two. I go on while a digit or a carry is left, and reverse the digits at the end."
