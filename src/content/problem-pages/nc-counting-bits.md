---
problemId: nc-counting-bits
title: Counting Bits
source: neetcode
sourceUrl: https://leetcode.com/problems/counting-bits/
difficulty: easy
patterns: [bit-manipulation, dynamic-programming]
relatedLessons: [a13-set-bit, a13-and-or-xor, a13-powers-of-two, a14-deriving-optimization]
companies: []
timeToSolve: 15
---

## 1. Problem restatement

You get an integer `n`. Return an array of length n + 1. The entry at index i is the number of ones in the binary form of i, for every i from 0 to n. You may not use a built-in function that counts the ones for you.

**Example 1**

- Input: `n = 2`
- Output: `[0, 1, 1]`
- Why: 0 is `0`, 1 is `1` and 2 is `10` in binary. They have 0, 1 and 1 ones.

**Example 2**

- Input: `n = 5`
- Output: `[0, 1, 1, 2, 1, 2]`
- Why: 3 is `11`, 4 is `100` and 5 is `101`.

**What the problem statement guarantees**

- 0 ≤ n ≤ 10^5.
- Built-in functions for the count are not wanted.
- Follow-up in the statement: O(n log n) is easy to find. Can you do it in O(n), maybe in a single pass?

## 2. Practice first: try it before reading on

If you have not solved this yet, stop here and try it. A direct solution is quick to write and fast enough. The interesting part is the linear solution from the follow-up. Everything below this section stays hidden until you ask for it.

**How to practise**

1. Set a timer for 15 minutes and talk out loud.
2. Write the numbers 0 to 15 in binary, one below the other, with aligned columns. Put the number of ones next to each.
3. Write the direct solution first. How many steps does it need for one number?
4. Now cover the last digit of a number in your list with a finger. Which number do you see?
5. Use this to fill the array with a constant amount of work per entry.

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> You do not have one number, you have all numbers from 0 to n. When you reach i, you know the answers for all smaller numbers. Is one of them almost the same as i in binary?

> [!HINT] Hint 2: the kind of tool you need
> Remove the last binary digit of i. The rest is a smaller number, and its answer is already in your array. What is still missing?

> [!HINT] Hint 3: almost the whole plan
> `i >> 1` is i without its last binary digit, and `i & 1` is that digit. So the answer for i is the answer for `i >> 1` plus `i & 1`. Fill the array from 1 upwards, starting with a 0 at index 0.

**Check yourself before revealing the walkthrough**

- [ ] My method returns `[0, 1, 1, 2, 1, 2]` for n = 5
- [ ] It returns `[0]` for n = 0, an array of length 1
- [ ] Each entry costs a constant number of steps
- [ ] I can say why the entry I read is always filled already

## 3. Interview script: understand the problem (≈2 min)

**Me:** For every i from 0 to n, I count the ones in its binary form. Both ends are included, so the array has n + 1 entries?

**Interviewer:** Yes.

**Me:** So for n = 0 I return an array with one entry, and that is 0, because 0 has no ones.

**Interviewer:** Correct.

**Me:** I may not call `Integer.bitCount`. Are the normal bit operators fine?

**Interviewer:** Sure, operators are fine. I don't want a library call that solves the problem.

**Me:** And how large is n?

**Interviewer:** Up to 10^5.

**Me:** So a number has at most 17 binary digits, because 2^17 is 131,072. Even counting digit by digit is under two million steps. Speed is not a problem then. Do you want the linear solution anyway?

**Interviewer:** Start with the simple one. Then I'd like to see linear time.

**Me:** Let me write a few by hand.

```text
i    binary   ones
0     000      0
1     001      1
2     010      1
3     011      2
4     100      1
5     101      2
```

**Me:** So for n = 5 the answer is `[0, 1, 1, 2, 1, 2]`.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| 0 ≤ n ≤ 10^5 | At most 17 binary digits per number. All values are non-negative, so signs play no role. |
| n can be 0 | The array has length 1, and a loop from 1 does nothing. |
| No built-in count | I write the count myself. `Integer.bitCount` is out. |
| Follow-up: O(n) | A constant number of steps per entry, so no loop over the digits. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| Both 0 and n are included | Array length n + 1, loop condition `i <= n`. |
| Operators such as `&` and `>>` are allowed | I can take a number apart directly. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| The result array does not count as extra memory | It is the required output. |
| Every value fits in an `int` | n is at most 10^5. |

### Edge cases I will keep in mind

- n = 0: the answer is `[0]`.
- n = 1: the smallest case in which the loop runs.
- n is a power of two, such as 8: the last entry falls back to 1.
- n is one less than a power of two, such as 7: the last number consists of ones only.
- The largest n, 10^5.

## 4. Think out loud: from first idea to best solution

> "First I treat each number alone and count its ones. I can do that digit by digit, or by jumping from one to the next. In both cases I forget the answer for i − 1 and all others when I go to i. The linear solution must reuse them. So I look for a smaller number that differs from i in only one place."

### Approach 1: Count each number digit by digit

#### What I say out loud

> "For each i I look at the last binary digit, add it to the count, and shift the number to the right. I stop when nothing is left. One number has at most 17 digits here, so this is O(n log n)."

#### Intuition

The last binary digit tells you whether a number is odd. `x & 1` gives this digit. `x >> 1` removes it, and all other digits move one place to the right. This is what `x % 2` and `x / 2` do as well.

```text
x = 13    1101    last digit 1
x >> 1     110    last digit 0
x >> 1      11    last digit 1
x >> 1       1    last digit 1
x >> 1       0    stop: three ones
```

#### Algorithm

1. For each i from 0 to n, copy i to `x` and set `count = 0`.
2. While `x` is greater than 0, add `x & 1` to `count` and shift `x` right by one.
3. Store `count` at index i.

#### Why it is correct

Each step looks at one digit and removes it. When `x` is 0, there are only zeros left, and they add nothing. So every one is counted once.

#### Dry run

n = 5, `x` in binary at the start of each step:

| i | x step by step | Digits added | ans[i] |
|---|---|---|---|
| 0 | `0` | none, the loop does not run | 0 |
| 1 | `1` | 1 | 1 |
| 2 | `10`, `1` | 0 + 1 | 1 |
| 3 | `11`, `1` | 1 + 1 | 2 |
| 4 | `100`, `10`, `1` | 0 + 0 + 1 | 1 |
| 5 | `101`, `10`, `1` | 1 + 0 + 1 | 2 |

Look at the rows for 2 and 5. From the second step on, the row for 5 is the row for 2.

#### Java code

```java title="Approach 1: digit by digit for every number (O(n log n))"
class Solution {
    public int[] countBits(int n) {
        int[] ans = new int[n + 1];
        for (int i = 0; i <= n; i++) {
            int x = i;                  // work on a copy: i is the loop counter
            int count = 0;
            while (x > 0) {
                count += x & 1;         // the last binary digit
                x >>= 1;                // remove it
            }
            ans[i] = count;
        }
        return ans;
    }
}
```

#### Time complexity

**O(n log n)**. A number i ≥ 1 has ⌊log₂ i⌋ + 1 binary digits, and the inner loop runs once per digit. For n = 10^5 that adds up to 1,568,946 steps, which I counted in a run. At a rough 10^8 simple operations per second this is a small fraction of a second.

#### Space complexity

**O(1)** besides the result array.

#### The bridge to the next approach

> "Half of the digits are zeros on average, and I look at all of them. For 100000 in binary I walk past five zeros to find a single one. Can I jump directly from one to the next?"

### Approach 2: Remove the lowest one until nothing is left

#### What I say out loud

> "The expression `x & (x - 1)` removes the lowest one of x and changes nothing else. So I repeat it until x is 0 and count the repetitions. The loop runs once per one instead of once per digit."

#### Intuition

Subtract 1 from a binary number and look at its end. The lowest one becomes 0, and the zeros after it become ones. Everything before it stays.

```text
x          1 0 1 0 0      20
x - 1      1 0 0 1 1      19
           ---------
x & (x-1)  1 0 0 0 0      16
               ^
               the lowest one of x is gone
```

From the lowest one to the right end, `x` and `x - 1` have different digits in every column. AND gives 0 there. On the left they are equal, and AND keeps them. This is known as Kernighan's method; see [[a13-set-bit|setting and clearing bits]].

#### Algorithm

1. For each i, copy i to `x` and set `count = 0`.
2. While `x` is not 0: `x = x & (x - 1)`, and `count++`.
3. Store `count`.

#### Why it is correct

Each repetition removes exactly one 1 and adds none. The loop ends when no 1 is left. So the number of repetitions is the number of ones.

#### Dry run

n = 5:

| i | x step by step | Repetitions | ans[i] |
|---|---|---|---|
| 0 | `0` | none | 0 |
| 1 | `1` → `0` | 1 | 1 |
| 2 | `10` → `0` | 1 | 1 |
| 3 | `11` → `10` → `0` | 2 | 2 |
| 4 | `100` → `0` | 1, instead of 3 digits | 1 |
| 5 | `101` → `100` → `0` | 2 | 2 |

#### Java code

```java title="Approach 2: jump from one to the next (O(n log n))"
class Solution {
    public int[] countBits(int n) {
        int[] ans = new int[n + 1];
        for (int i = 0; i <= n; i++) {
            int count = 0;
            for (int x = i; x != 0; x &= x - 1) {   // removes the lowest one of x
                count++;
            }
            ans[i] = count;
        }
        return ans;
    }
}
```

#### Time complexity

**O(n log n)**. The steps for i are the number of ones in i. That is up to about log₂ n, and about half of it on average. For n = 10^5 the total is 815,030 steps, against 1,568,946 before. That is a constant factor, not a better growth.

#### Space complexity

**O(1)** besides the result.

#### The bridge to the next approach

> "Both versions start from zero for each number. But look at 5, after one step: `101` becomes `100`, which is 4. I have counted the ones of 4 a moment ago. In the first approach, 5 becomes `10` after one step, which is 2. Its answer is in the array too. So after one step I can stop and look up the rest."

### Approach 3: Reuse the answer for i without its last digit (recommended)

#### What I say out loud

> "I take the last binary digit away. What remains is i shifted right by one, which is a smaller number. Its answer is already in my array. I add the digit I took away. So each entry costs one lookup and one addition, and the whole method is linear."

#### Intuition

Write i as "all digits except the last" and "the last digit". Only these two parts can contain ones.

```text
i = 13      1 1 0 | 1
            i >> 1 = 6      i & 1 = 1
            ones(6) = 2     + 1            = 3 ones

i = 12      1 1 0 | 0
            i >> 1 = 6      i & 1 = 0
            ones(6) = 2     + 0            = 2 ones
```

Storing answers of smaller problems and building larger ones from them is called **dynamic programming**. Here one stored answer is enough for each new one.

The picture shows which entry each number reads:

```mermaid title="Which smaller number each i looks up (i >> 1)"
flowchart TD
  N0["0: 0 ones"] -->|"+1"| N1["1: 1 one"]
  N1 -->|"+0"| N2["2 = 10: 1 one"]
  N1 -->|"+1"| N3["3 = 11: 2 ones"]
  N2 -->|"+0"| N4["4 = 100: 1 one"]
  N2 -->|"+1"| N5["5 = 101: 2 ones"]
  N3 -->|"+0"| N6["6 = 110: 2 ones"]
  N3 -->|"+1"| N7["7 = 111: 3 ones"]
```

Notice that each number writes one digit after the number above it. A 0 adds nothing, and a 1 adds one. Every arrow goes from a smaller to a larger number, so filling the array from left to right is a valid order.

#### Algorithm

1. Create `ans` with length n + 1. In Java all entries are 0, so `ans[0]` is right already.
2. For i from 1 to n: `ans[i] = ans[i >> 1] + (i & 1)`.
3. Return `ans`.

#### Why it is correct

The proof goes from small to large numbers.

- **Start:** `ans[0] = 0` is right, because 0 has no ones.
- **Step:** take i ≥ 1 and assume all entries before i are right. The digits of i are the digits of `i >> 1`, followed by the digit `i & 1`. So the ones of i are the ones of `i >> 1` plus this digit. And `i >> 1` is smaller than i for every i ≥ 1, so its entry is filled and right.

So every entry is right. **Invariant:** before step i, the entries 0 to i − 1 hold the correct counts.

**The 20-second version:** "Removing the last binary digit of i gives i / 2, a smaller number. I already know how many ones it has. I add 1 if the removed digit was a 1. I go from small to large, so the entry I need is always there."

#### Dry run

n = 5:

| i | Binary | i >> 1 | ans[i >> 1] | i & 1 | ans[i] | ans after the step |
|---|---|---|---|---|---|---|
| start | | | | | | `[0, 0, 0, 0, 0, 0]` |
| 1 | `1` | 0 | 0 | 1 | 1 | `[0, 1, 0, 0, 0, 0]` |
| 2 | `10` | 1 | 1 | 0 | 1 | `[0, 1, 1, 0, 0, 0]` |
| 3 | `11` | 1 | 1 | 1 | 2 | `[0, 1, 1, 2, 0, 0]` |
| 4 | `100` | 2 | 1 | 0 | 1 | `[0, 1, 1, 2, 1, 0]` |
| 5 | `101` | 2 | 1 | 1 | 2 | `[0, 1, 1, 2, 1, 2]` |

#### Java code

```java title="Approach 3: look up i without its last digit (O(n))"
class Solution {
    public int[] countBits(int n) {
        int[] ans = new int[n + 1];             // ans[0] = 0
        for (int i = 1; i <= n; i++) {
            ans[i] = ans[i >> 1] + (i & 1);     // the parentheses around i & 1 are needed
        }
        return ans;
    }
}
```

#### Time complexity

**O(n)**: n steps with one shift, one AND, one lookup and one addition each. For n = 10^5 that is 10^5 steps, about 16 times fewer than in Approach 1.

#### Space complexity

**O(1)** besides the result. The array that remembers the answers is the output itself.

#### The bridge to the next approach

> "Approach 1 gave me a table through `i >> 1`. Approach 2 has its own first step, `i & (i - 1)`. The same trick must work there."

### Alternative: Reuse the answer for i without its lowest one

#### What I say out loud

> "I remove the lowest one of i. The result is smaller, so its answer is known, and i has exactly one more. The formula is `ans[i & (i - 1)] + 1`. It's as good as the other one. I'd choose it if we have talked about removing the lowest one before."

#### Intuition

This is Approach 2, stopped after one repetition. The rest of the repetitions was counted before.

```text
i = 12           1 1 0 0
i & (i - 1) = 8  1 0 0 0      ones(8) = 1
ones(12) = ones(8) + 1 = 2
```

#### Algorithm

1. `ans[0] = 0`.
2. For i from 1 to n: `ans[i] = ans[i & (i - 1)] + 1`.

#### Why it is correct

For i ≥ 1 there is a lowest one. Removing it gives a number that is smaller than i and has exactly one 1 less. Its entry is filled, because the array is filled from small to large.

#### Dry run

n = 5:

| i | Binary | i & (i − 1) | ans there | ans[i] |
|---|---|---|---|---|
| 1 | `1` | 0 | 0 | 1 |
| 2 | `10` | 0 | 0 | 1 |
| 3 | `11` | 2 | 1 | 2 |
| 4 | `100` | 0 | 0 | 1 |
| 5 | `101` | 4 | 1 | 2 |

Notice that all powers of two read entry 0. They have a single 1.

#### Java code

```java title="Alternative: look up i without its lowest one (O(n))"
class Solution {
    public int[] countBits(int n) {
        int[] ans = new int[n + 1];             // ans[0] = 0
        for (int i = 1; i <= n; i++) {          // start at 1: the number 0 has no lowest one
            ans[i] = ans[i & (i - 1)] + 1;
        }
        return ans;
    }
}
```

#### Time complexity

**O(n)**: n steps of constant work.

#### Space complexity

**O(1)** besides the result.

## 5. Comparison table

n is the largest number to count.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Digit by digit | O(n log n) | O(n log n) | O(1) |
| 2. Jump from one to the next | O(n log n), about half the steps | O(n log n) | O(1) |
| 3. Look up `i >> 1` | O(n) | O(n) | O(1) |
| Alternative: look up `i & (i - 1)` | O(n) | O(n) | O(1) |

The result array of n + 1 entries is the output and is not counted.

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Digit by digit | Easy, each number stands alone | Repeats the same work | As a first version, or if you need a few single numbers |
| 2. Jump from one to the next | Fewer steps | Still repeats work | For a single number |
| 3. Look up `i >> 1` | Linear, one line, easy to explain | Needs all smaller answers | The answer to give |
| Alternative: `i & (i - 1)` | Linear, always + 1 | The expression needs an explanation | If Approach 2 was discussed before |

## 6. Which solution to give, and when to stop optimizing

**The solution I recommend:** Approach 3. I would describe Approach 1 in two sentences, name its cost, and then write the table.

**Is it optimal?** Yes. The output has n + 1 entries, and writing them takes at least that many steps. So O(n) cannot be improved.

**When another is better in practice:** in real code I would call `Integer.bitCount(i)`. It is short, and the Java runtime can replace it with one processor instruction where the hardware has it. The statement excludes it here.

**Where to stop:** at O(n). Do not try to save the shift or the AND.

## 7. Interview script: code it and test it

### What I say while coding

> "The array has n + 1 entries, because n itself is included. Java fills it with zeros, so entry 0 is done."

> "The loop starts at 1 and goes up to and including n."

> "`i >> 1` is i without its last binary digit. `i & 1` is that digit. I put parentheses around it, because plus binds stronger than AND in Java."

### Testing out loud

**n = 5 (normal case):** traced in section 4: `[0, 1, 1, 2, 1, 2]`. This is Example 2, and its first three entries are Example 1.

**n = 0:** the array has length 1. The loop condition `1 <= 0` fails at once. It returns `[0]`.

**n = 1:** i = 1 reads `ans[0]` = 0 and adds 1. It returns `[0, 1]`.

**A power of two, n = 8:**

| i | Binary | i >> 1 | ans[i >> 1] | i & 1 | ans[i] |
|---|---|---|---|---|---|
| 6 | `110` | 3 | 2 | 0 | 2 |
| 7 | `111` | 3 | 2 | 1 | 3 |
| 8 | `1000` | 4 | 1 | 0 | 1 |

It returns `[0, 1, 1, 2, 1, 2, 2, 3, 1]`. The count falls from 3 to 1 at the end.

**One less than a power of two, n = 7:** the same rows without the last one. Entry 7 is 3, because all three digits are ones.

**The largest input, n = 10^5:** the loop makes 100,000 steps and reads only entries up to 50,000. The largest entry is 16, for i = 65,535, which is sixteen ones.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 2 min | Both ends included, no built-in count, n = 0 |
| First solution | 5 min | Digit by digit, cost n log n |
| Find the reuse | 8 min | Table of binary numbers, remove the last digit |
| Code | 3 min | One loop |
| Test | 4 min | n = 5, n = 0, n = 8 |
| Follow-ups | 18 min | Why the order works, other formulas, large n |
| Reserve | 5 min | |

Ask early whether the interviewer wants the linear solution at once. The follow-up is part of the statement, so expect the question.

**When stuck on O(n):** write the first 16 numbers in binary, one below the other. Cover the last column. You see 0, 0, 1, 1, 2, 2, 3, 3 and so on. That is the lookup.

**When you see the pattern "second half is first half plus one" instead:** use it. Entries 4 to 7 are entries 0 to 3 plus 1. The formula is `ans[i] = ans[i - p] + 1`, where p is the largest power of two that is not larger than i. It needs one more variable for p, and it is linear too.

## 9. Interviewer challenges

### About the idea

#### Why is the entry you read always finished?

**What they are testing:** whether you think about the order of a table.

**How to reason:** compare i with the index you read.

**What I say:** "I read index `i >> 1`, which is i divided by two, rounded down. For every i from 1 on, that is smaller than i. I fill the array from left to right, so it is done. For i = 0 it would be 0 itself, but I start at 1."

**Nuance:** for the version with `i & (i - 1)` the argument is similar: removing a 1 makes the number smaller. Index 0 is special in both, because it has no digit to remove.

#### Approach 2 is called faster in many places. Is it linear?

**What they are testing:** whether you separate a constant factor from growth.

**How to reason:** ask how many ones the numbers have on average.

**What I say:** "No. Numbers up to n have about half of log n ones on average. So the total is about n times log n divided by two. For n = 100,000 I counted 815,030 steps, and 1,568,946 for the digit version. That's a factor of two. To reach O(n) I have to stop starting from zero for each number."

**Nuance:** for a single number with few ones, removing the lowest one is much better than walking over all digits. That is [[nc-number-of-1-bits|Number of 1 Bits]].

#### Is this dynamic programming?

**What they are testing:** the concept behind the trick.

**How to reason:** name the smaller problem, the formula and the order.

**What I say:** "Yes, a small one. The smaller problem is the number without its last digit. The formula is the stored answer plus that digit. The order is from small to large."

**Nuance:** there is no choice to make, no maximum or minimum over several options. Each entry depends on exactly one other entry.

### About the code

#### What happens without the parentheses around `i & 1`?

**What they are testing:** knowledge of operator precedence.

**How to reason:** plus binds stronger than `&`, so the addition happens first.

**What I say:** "Then Java reads it as `(ans[i >> 1] + i) & 1`. That is only the last digit of a sum, so every entry is 0 or 1. For n = 5 it gives `[0, 1, 1, 0, 1, 0]`. I always put parentheses around bit operations."

**Nuance:** the compiler accepts it without an error, because all types fit. A test with n = 2 passes. The first wrong entry is at 3.

## 10. Follow-up questions the interviewer might ask

**"Only one number n, not all of them."**
Then there is no table to reuse. Remove the lowest one until 0 is left: one step per 1, O(log n) time, O(1) space. See [[nc-number-of-1-bits|Number of 1 Bits]].

**"Only the total number of ones from 0 to n, for a very large n."**
Do not build the array. Count column by column: in the column worth 2^k, the numbers repeat in blocks of 2^(k+1), and half of each block are ones. This needs O(log n) time and O(1) space. It is [[cses-counting-bits|Counting Bits (CSES)]].

**"Return for each i whether the number of ones is odd."**
Store one digit per entry: `odd[i] = odd[i >> 1] ^ (i & 1)`. O(n) time. If the result may be packed, 32 entries fit in one `int`.

**"The numbers come in blocks, from L to R."**
Without entries below L there is nothing to look up. Two options: count each number alone, in O((R − L + 1) · log R) time. Or build a table for all 16-bit values once, 65,536 entries, and add two lookups per number: O(R − L + 1) time after that for `int` values.

**"The list should grow when n grows."**
Keep the array and append. A new entry i only needs entry `i >> 1`, which exists. O(1) per new entry.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Thinking that one more in value means one more 1.** `ans[i] = ans[i - 1] + 1` gives `[0, 1, 2, 3, 4, 5]` for n = 5 (verified). From 3 (`11`) to 4 (`100`) the count falls.
- **Adding 1 in every step of the `i >> 1` version.** That gives `[0, 1, 2, 2, 3, 3]` for n = 5 (verified). It counts digits instead of ones.
- **Calling Approach 2 linear.** It halves the steps and keeps the factor log n.
- **Counting the result array as extra space.** It is the output.

### Implementation mistakes

> [!MISTAKE] No parentheses around `i & 1`
> `ans[i >> 1] + i & 1` compiles and returns `[0, 1, 1, 0, 1, 0]` for n = 5 (verified). Example 1 with n = 2 still passes.

- **`i < n` in the loop.** The last entry stays 0: `[0, 1, 1, 2, 1, 0]` for n = 5 (verified).
- **An array of length n.** Writing index n throws an `ArrayIndexOutOfBoundsException` (verified for n = 5).
- **Shifting the loop counter in Approach 1.** With `while (i > 0) i >>= 1`, i is 0 after the inner loop, the outer loop makes it 1, and this repeats forever. In my test it was still running after 1,000 steps (verified). Copy i to `x` first.
- **Starting the Alternative at i = 0.** `0 & -1` is 0, so entry 0 becomes 0 + 1. Then all entries are one too high: `[1, 2, 2, 3, 2, 3]` (verified).

## 12. Pattern recognition

**The pattern:** a table over all numbers, where each number is a smaller number plus one digit. The same view, "drop the last digit", works for many questions about binary numbers.

**Signals in the problem statement:**

- An answer is wanted for every number from 0 to n, not for one.
- The answer for i depends on its binary digits.
- Removing one digit or one 1 leads to a smaller number.
- The follow-up asks for O(n) after an easy O(n log n).

**Related problems in this list:**

- [[nc-number-of-1-bits|Number of 1 Bits]]: the same count for a single number.
- [[cses-counting-bits|Counting Bits (CSES)]]: the total for all numbers up to n, with n far too large for a table.
- [[cses-gray-code|Gray Code]]: also builds the list for one more digit from the list before.
- [[nc-climbing-stairs|Climbing Stairs]]: a first dynamic programming problem, where each entry needs two earlier ones.
- [[nc-reverse-bits|Reverse Bits]]: takes a number apart with the same `& 1` and shift.

**Takeaway:** when you need an answer for all numbers up to n, ask which smaller number is almost the same. Its answer is already there.

## 13. 60-second revision card

**Key insight:** i is `i >> 1` with the digit `i & 1` written after it.

**Invariant:** before step i, entries 0 to i − 1 are correct, and `i >> 1` is one of them.

**Complexity:** O(n) time, O(1) space besides the output.

**Code skeleton:**

```java title="Counting Bits: table" fragment="public int[] countBits(int n)"
int[] ans = new int[n + 1];                 // ans[0] = 0
for (int i = 1; i <= n; i++) {
    ans[i] = ans[i >> 1] + (i & 1);         // same as ans[i & (i - 1)] + 1
}
return ans;
```

**Main traps:**

- Parentheses around `i & 1`.
- Length n + 1 and `i <= n`.
- Start the loop at 1.
- The count does not grow steadily: it falls back to 1 at every power of two.

**What to say in one breath:** "Without its last binary digit, i is a smaller number, and I already know how many ones that has. I add the last digit. I fill the array from left to right, so each entry takes constant time, and the whole method is linear."
