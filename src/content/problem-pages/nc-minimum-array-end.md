---
problemId: nc-minimum-array-end
title: Minimum Array End
source: neetcode
sourceUrl: https://leetcode.com/problems/minimum-array-end/
difficulty: medium
patterns: [bit-manipulation, greedy]
relatedLessons: [a13-and-or-xor, a13-set-bit, a13-bitmasking, a14-edge-cases]
companies: []
timeToSolve: 25
---

## 1. Problem restatement

You get two numbers n and x. Think of an array of n positive whole numbers in which every number is larger than the one before it. If you combine all n numbers with the bitwise AND, the result must be exactly x.

Many arrays fulfil this. You want the one whose last number is as small as possible. Return that last number.

**Example 1**

- Input: `n = 3`, `x = 4`
- Output: `6`
- Why: `[4, 5, 6]` works, because 4 & 5 & 6 = 4. No array with three numbers ends in 5 or less.

**Example 2**

- Input: `n = 2`, `x = 7`
- Output: `15`
- Why: `[7, 15]` works. None of the numbers from 8 to 14 gives 7 when combined with 7.

**Example 3** (an extra example)

- Input: `n = 6`, `x = 5`
- Output: `23`
- Why: `[5, 7, 13, 15, 21, 23]` works, and nothing smaller is possible at the end.

**What the problem statement guarantees**

- 1 ≤ n ≤ 10^8
- 1 ≤ x ≤ 10^8
- The method returns a `long`.

## 2. Practice first: try it before reading on

If you have not solved this problem yet, stop here and try it. The statement talks about an array, but you never have to build one. Finding out what the array looks like is the exercise. Everything below this section stays hidden until you ask for it.

**How to practise**

1. Set a timer for 25 minutes and talk out loud.
2. Take x = 5. Write the numbers from 5 to 23 in base 2, one below the other. Mark the ones that may appear in the array.
3. Write only the marked numbers below each other. Look at the columns.
4. Code the first version that comes to mind. Count its steps for n = 10^8.
5. Test n = 6, x = 5. Then n = 1, and then n = 100 with x = 67108863.

> [!HINT] Hint 1: a small nudge
> When can a number be part of the array at all? Look at one column where x has a 1. What must every number in the array have in that column?

> [!HINT] Hint 2: the kind of tool you need
> In the columns where x has a 1, nothing is left to choose. Cover these columns in your list for x = 5 and read only the others. What do you see from top to bottom?

> [!HINT] Hint 3: almost the whole plan
> The uncovered columns count 0, 1, 2, 3 and so on in base 2. The last number of the array is the n-th in the list, so its uncovered columns contain n − 1. Write the bits of n − 1, from the lowest up, into the places where x has a 0.

**Check yourself before revealing the walkthrough**

- [ ] My code gives 23 for n = 6 and x = 5, and x itself for n = 1
- [ ] It gives 6710886399 for n = 100 and x = 67108863, so no `int` overflows on the way
- [ ] I can say why the AND of the whole array is x and not something larger
- [ ] I know how many rounds my loop makes for n = 10^8

## 3. Interview script: understand the problem (≈3 min)

**Me:** I choose n increasing positive numbers whose AND is exactly x, and I return the smallest possible last number. I don't have to return the array?

**Interviewer:** Only the last number.

**Me:** Strictly increasing, so no number twice?

**Interviewer:** Right.

**Me:** What does the AND tell me about a single number? A bit is 1 in the result only if it is 1 in every number. So where x has a 1, each of my numbers has a 1. I'll say: each number *contains* x. It may have more ones than x.

**Interviewer:** And where x has a 0?

**Me:** There, at least one number must have a 0. If I put x itself into the array, that's settled for all these places at once. And x is the smallest number that contains x, so it belongs at the front anyway.

**Interviewer:** Good. So what is the question now?

**Me:** I list all numbers that contain x in increasing order: x first, then the next one, and so on. The answer is the n-th in that list. For x = 4 the list starts 4, 5, 6, so for n = 3 it's 6.

**Interviewer:** How large can the answer get?

**Me:** x can be 2^26 − 1, twenty-six ones in a row. Then all numbers in the list differ only above these bits. With n = 10^8, that's about 10^8 times 2^26, near 6.7 · 10^15. Too large for an `int`, fine for a `long`. That explains the return type.

### Given constraints

| Constraint | How it shapes the solution |
|---|---|
| 1 ≤ n ≤ 10^8 | One step per array element is about 10^8 steps: at the edge of what is comfortable. Building the array in memory would take 800 MB as `long` values. |
| 1 ≤ x ≤ 10^8 | x fits in 27 bits. |
| Strictly increasing | No number twice, so I need n different numbers. |
| The AND is exactly x | Every number contains x, and the array may have no further common bit. |
| The result is a `long` | The answer can reach 6,710,886,399,999,999, for n = 10^8 and x = 2^26 − 1. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| Only the last number is returned | I don't have to build the array. |
| No number may repeat | The n-th number of the list, not the first one repeated. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| The numbers of the array may be larger than 10^8 and larger than an `int` | The statement limits n and x, not the numbers I choose. Example 2 would not work with small limits. |

### Edge cases I will keep in mind

- n = 1: the array is `[x]`.
- x with ones at the right end only, such as 7: every other number is far away.
- x with zeros at the right end, such as 8: the next numbers follow directly.
- n − 1 with a zero bit inside, such as n = 6.
- The largest answer: n = 10^8 and x = 67108863.

## 4. Think out loud: from first idea to best solution

> "I need the n-th number that contains x. The direct way: go up one by one from x and count the hits. That can take forever, because the hits may be far apart. Better: jump from one hit to the next. Best: look at the list as a table of bits and see that the free columns are a counter. Then I can write down the n-th entry at once."

One word for this page: a number m **contains** x if m has a 1 wherever x has a 1. In code: `(m & x) == x`. The AND keeps only the places where both have a 1. If that is all of x, nothing of x is missing. (See [[a13-bitmasking|Bitmasking]], where the same test asks whether one set contains another.)

### Approach 1: Go up one by one and test (too slow)

#### What I say out loud

> "x is the first number. I go up by 1 and test each number: does it contain x? If yes, I count it. When I have counted n, I return the number. It follows the definition, so it's a good reference for small inputs."

#### Intuition

Walk along the number line and mark every number that contains x. The n-th mark is the answer. For x = 5 (`101`):

```text
 5  6  7  8  9 10 11 12 13 14 15 16 17 18 19 20 21 22 23
 *     *                 *     *                 *     *
 1st   2nd               3rd   4th               5th   6th
```

Notice the gaps. Between 7 and 13 there are five numbers that are tested for nothing.

#### Algorithm

1. `current = x`, `found = 1`.
2. While `found < n`: raise `current` by 1. If it contains x, raise `found` by 1.
3. Return `current`.

#### Why it is correct

**The last number cannot be smaller.** All n numbers of the array contain x. They are different and increasing. So the last one is at least the n-th number that contains x.

**That value can be reached.** Take the first n numbers that contain x. Each of them has all ones of x, so the AND has them too. The first one is x itself, so the AND has no other ones. The AND is exactly x.

This argument holds for all three approaches. They differ only in how they find the n-th number.

#### Dry run

n = 6, x = 5.

| Hit | Numbers tested on the way | current | found |
|---|---|---|---|
| start | | 5 (`00101`) | 1 |
| 2nd | 6, 7 | 7 (`00111`) | 2 |
| 3rd | 8, 9, 10, 11, 12, 13 | 13 (`01101`) | 3 |
| 4th | 14, 15 | 15 (`01111`) | 4 |
| 5th | 16, 17, 18, 19, 20, 21 | 21 (`10101`) | 5 |
| 6th | 22, 23 | 23 (`10111`) | 6 |

18 tests for 5 new numbers. The answer is 23.

#### Java code

```java title="Approach 1: go up one by one and test (only for small answers)"
class Solution {
    public long minEnd(int n, int x) {
        long current = x;                        // the first number of the array
        int found = 1;
        while (found < n) {
            current++;
            if (contains(current, x)) {
                found++;
            }
        }
        return current;
    }

    /** Does number have a 1 wherever x has a 1? */
    private static boolean contains(long number, int x) {
        return (number & x) == x;
    }
}
```

#### Time complexity

**O(answer − x)**: one test for every number between x and the answer. This depends on the value of the answer, not on n alone. For n = 10^8 and x = 67108863 it would be about 6.7 · 10^15 tests. By the rough guide of 10^8 simple operations per second, that is about two years.

#### Space complexity

**O(1)**: two variables.

#### The bridge to the next approach

> "Most tests fail, and I can say why. After 7 comes 8, which is `1000`. The plus one has wiped out the ones at the right end, and two of them belong to x. Then I walk through 9, 10, 11, 12 until they are back by chance. I know which bits are missing. I can put them back at once."

### Approach 2: Jump from hit to hit

#### What I say out loud

> "From a number that contains x, I add 1. That may destroy some ones of x. I put them back with an OR: `(current + 1) | x`. That's the next number that contains x. I do this n − 1 times. Now n is what counts, not the size of the answer."

#### Intuition

Adding 1 turns the block of ones at the right end into zeros and the 0 in front of it into a 1. OR with x then switches on every bit of x that got lost (see [[a13-set-bit|setting bits]]).

```text
x = 5                 0 0 0 1 0 1

current = 15          0 0 1 1 1 1
plus 1                0 1 0 0 0 0      the ones of x are gone
or x                  0 1 0 1 0 1      put back: 21
```

The slow walk tests 16, 17, 18, 19 and 20 for nothing. This step skips all five.

Is 21 really the next one, or could the OR jump too far? Everything to the right of the new 1 is 0 after the plus. The OR adds only what x requires there. A smaller choice is not allowed.

#### Algorithm

1. `current = x`.
2. Repeat n − 1 times: `current = (current + 1) | x`.
3. Return `current`.

#### Why it is correct

Let `current` contain x, and let p be the place of its first 0 from the right. All places to the right of p are ones.

- **The result contains x,** because of the OR.
- **It is larger** than `current`, because `current + 1` is, and OR never makes a number smaller.
- **Nothing is skipped.** Take any larger number m that contains x. Look at the leftmost place where m and `current` differ. m has a 1 there and `current` has a 0. To the right of p there are no zeros, so that place is p or lies further left. If it lies further left, m is larger than our result, which agrees with `current` there. If it is p, then m and our result agree at p and at everything left of it. To the right of p, our result has only the ones of x, and m must have those too. So m is at least as large.

So each step goes to the next number of the list. After n − 1 steps we stand on the n-th. The argument from Approach 1 says that this is the answer.

#### Dry run

n = 6, x = 5 (`000101`).

| Step | current | current + 1 | after `\| x` |
|---|---|---|---|
| 1 | 5 | 6 (`000110`) | 7 (`000111`) |
| 2 | 7 | 8 (`001000`) | 13 (`001101`) |
| 3 | 13 | 14 (`001110`) | 15 (`001111`) |
| 4 | 15 | 16 (`010000`) | 21 (`010101`) |
| 5 | 21 | 22 (`010110`) | 23 (`010111`) |

Five steps instead of 18 tests. The answer is 23.

#### Java code

```java title="Approach 2: jump from hit to hit"
class Solution {
    public long minEnd(int n, int x) {
        long current = x;                        // the first number of the array
        for (int i = 1; i < n; i++) {
            current = (current + 1) | x;         // one up, then put the ones of x back
        }
        return current;
    }
}
```

#### Time complexity

**O(n)**: n − 1 steps with two operations each. For n = 10^8 that is about 10^8 steps, near one second by the rough guide. That may pass, but it has no reserve.

#### Space complexity

**O(1)**. The array itself is never stored.

#### The bridge to the next approach

> "Now I walk through the array without storing it. But I only need the last number. Can I compute the n-th entry without visiting the ones before it? Then I need a rule for the list. Let me look at the five results in base 2: `00111`, `01101`, `01111`, `10101`, `10111`. The columns of x are always 1. The other three columns read 001, 010, 011, 100, 101. That's counting."

### Approach 3: Write n − 1 into the free places (recommended)

#### What I say out loud

> "Where x has a 1, every number in the list has a 1. These places are fixed. The other places are free, and going through the list in increasing order is counting in the free places. x itself has 0 there. So the n-th number has n − 1 there. I take the bits of n − 1 from the lowest up and put them into the places where x has a 0."

#### Intuition

Write the list for x = 5 in base 2 and separate fixed and free places. A dot marks a free place.

```text
place value    16   8   4   2   1
x = 5           .   .   1   .   1

 k   in binary                          free places only    number
 0      000     0   0  [1]  0  [1]         0 0 0               5
 1      001     0   0  [1]  1  [1]         0 0 1               7
 2      010     0   1  [1]  0  [1]         0 1 0              13
 3      011     0   1  [1]  1  [1]         0 1 1              15
 4      100     1   0  [1]  0  [1]         1 0 0              21
 5      101     1   0  [1]  1  [1]         1 0 1              23
```

Compare the second column with the free places. They are the same. The places in brackets are a pattern that never changes, and the counter runs around it.

For n = 6 we need k = 5, which is `101`. Put its bits into the free places, from right to left:

```text
k = 5                      1   0       1
                           |   |       |
                           v   v       v
free places of x           .   .   1   .   1
                         -------------------
answer                     1   0   1   1   1      = 23
```

#### Algorithm

1. `result = x`, `rest = n − 1`. A mask called `place` starts at 1.
2. While `rest` is not 0:
   - if x has a 0 at `place`: this place is free. If the lowest bit of `rest` is 1, set `place` in `result`. Then drop that bit of `rest`;
   - move `place` one to the left.
3. Return `result`.

`rest` moves on only at free places. At a fixed place it waits.

#### Why it is correct

Call `fill(k)` the number that has the ones of x and the bits of k in the free places.

- **Every number that contains x is `fill(k)` for exactly one k.** Read its free places as a binary number, and you have k.
- **A larger k gives a larger number.** Compare k and a larger k'. Look at the highest bit where they differ: there k has 0 and k' has 1. The filling keeps the order of the bits from left to right. So the leftmost place where `fill(k)` and `fill(k')` differ is the place of that bit, and `fill(k')` has the 1 there.

So `fill(0)`, `fill(1)`, `fill(2)`, … is the complete list in increasing order. It starts with `fill(0)` = x. The n-th entry is `fill(n − 1)`.

**The 20-second version to say to the interviewer:**

> "Every number in the array must have all ones of x. The other bits are free. The smallest array takes the first n such numbers. In increasing order, their free bits count 0, 1, 2 and so on. So the last number has n − 1 in its free bits. I go through the places from the right, skip those where x has a 1, and copy the next bit of n − 1 into the others. The array starts with x, so the AND is exactly x."

#### Dry run

n = 6, x = 5, so `rest` starts at 5 (`101`).

| place | x there | rest before | What happens | result | rest after |
|---|---|---|---|---|---|
| 1 | 1 | `101` | fixed: skip | 5 (`00101`) | `101` |
| 2 | 0 | `101` | free: the bit is 1, set it | 7 (`00111`) | `10` |
| 4 | 1 | `10` | fixed: skip | 7 (`00111`) | `10` |
| 8 | 0 | `10` | free: the bit is 0, nothing to set | 7 (`00111`) | `1` |
| 16 | 0 | `1` | free: the bit is 1, set it | 23 (`10111`) | `0` |

`rest` is 0, so the loop ends. The answer is 23.

#### Java code

```java title="Approach 3: write n - 1 into the free places (recommended)"
class Solution {
    public long minEnd(int n, int x) {
        long result = x;
        int rest = n - 1;                        // its bits go into the places where x has a 0
        for (long place = 1; rest > 0; place <<= 1) {
            if ((x & place) == 0) {              // a free place
                if ((rest & 1) == 1) {
                    result |= place;
                }
                rest >>= 1;                      // this bit is done
            }
        }
        return result;
    }
}
```

#### Time complexity

**O(log n + log x)**. Each round handles one place. At a free place, `rest` loses a bit, and n − 1 has at most 27 bits. At a fixed place, x has a 1, and a number up to 10^8 has at most 26 ones. So there are at most 27 + 26 = 53 rounds. That happens for n = 10^8 and x = 67108863. Compare that with 10^8 steps before.

#### Space complexity

**O(1)**: three variables.

## 5. Comparison table

n is the length of the array, "answer" is the number we return. Nothing here is random, so expected and worst case are the same.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Go up one by one (too slow) | O(answer − x) | O(answer − x), up to 6.7 · 10^15 | O(1) |
| 2. Jump from hit to hit | O(n) | O(n) | O(1) |
| 3. Write n − 1 into the free places | O(log n + log x) | O(log n + log x), at most 53 rounds | O(1) |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Go up one by one (too slow) | It is the definition | Can take years | To check the others for small inputs |
| 2. Jump from hit to hit | One line in the loop; also delivers the whole array | 10^8 steps in the worst case | If the array itself is wanted, or as a safe first version |
| 3. Write n − 1 into the free places | At most 53 rounds; finds any entry directly | You must see that the free places count | The answer |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 3. Say Approach 2 on the way. It is a correct solution in one line, and its results show the pattern that Approach 3 uses.

**Is it optimal?** For practical purposes, yes. The method has to look at the bits of n and x, and it touches each place once.

**Could a machine do it faster?** Newer processors have one instruction for "put these bits into those places". Java offers it since version 19 as `Long.expand`, so the answer is `x | Long.expand(n - 1, ~x)`. Mention it if you like, but write the loop. The interviewer wants to see that you know what it does.

**When to stop:** after a trace with a free place that gets a 0, such as n = 6 and x = 5. Then say why the result is a `long`.

## 7. Interview script: code it and test it

### What I say while coding

> "`result` starts as x: all fixed places are done. `rest` is n − 1, because x itself is entry number 0."

> "`place` is a `long` that moves to the left. It has to go past 32 bits, so an `int` won't do. If I shift a 1 of type `int` by 32 or more, Java starts again from the right."

> "At a free place, I copy the lowest bit of `rest` and drop it. At a fixed place, `rest` stays as it is. So the shift of `rest` belongs inside the if."

> "The loop ends when `rest` is 0. All higher free places stay 0, which keeps the number as small as possible."

### Testing out loud

**Normal case, n = 3, x = 4:** rest = 2 (`10`). Place 1 is free, bit 0, rest = `1`. Place 2 is free, bit 1, result = `110`, rest = 0. Answer 6. Correct.

**One element, n = 1, x = 5:** rest = 0, so the loop does not run. Answer 5. Correct.

**Ones at the right end, n = 2, x = 7:** rest = 1. Places 1, 2 and 4 are fixed. Place 8 is free, bit 1, result = `1111`. Answer 15. Correct.

**Zeros at the right end, n = 4, x = 8:** rest = 3 (`11`). Place 1 is free: result = 9, rest = 1. Place 2 is free: result = 11, rest = 0. Answer 11. The array is 8, 9, 10, 11. Correct.

**A 0 inside n − 1, n = 6, x = 5:** the table above. Place 8 is used up by the 0 bit. Answer 23. Correct.

**Largest answer, n = 10^8, x = 67108863:** x fills the 26 lowest places. So all bits of 99,999,999 move up by 26 places. The answer is 99,999,999 · 2^26 + 67,108,863 = 6,710,886,399,999,999. That needs 53 bits. Correct for a `long`.

## 8. Time plan for the interview

For a 45-minute interview:

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 3 min | Only the last number? Strictly increasing? How large? |
| Translate | 5 min | Every number contains x; the first is x; the answer is the n-th |
| Step by step | 4 min | Approach 1 in one sentence, Approach 2 with one jump drawn |
| Find the counter | 6 min | List for x = 5 in base 2, cover the fixed columns |
| Code | 4 min | Approach 3 |
| Trace | 4 min | n = 6, x = 5, then x = 7 |
| Challenges and follow-ups | about 15 min | Why exactly x, why nothing is skipped, why `long` |

**Where the time should go:** the translation. As soon as the question is "the n-th number that contains x", the rest is a search for a pattern.

**If you get stuck:**

1. Forget the array. Ask what one single number must look like.
2. Write the first six numbers for x = 5 in base 2, one below the other.
3. If you do not see the counter, code Approach 2. It is short and correct.
4. Try x = 1 if x = 5 is confusing. The list is 1, 3, 5, 7: the free places are everything left of the last bit.

## 9. Interviewer challenges

### About correctness

#### How do you know that the AND is exactly x, and not larger?

**What they are testing:** whether you noticed that "each number contains x" is only half of the condition.

**How to reason:** look for one number in the array that has no other ones.

**What I say:** "All my numbers contain x, so the AND has at least the ones of x. My first number is x itself, and it has no other ones. A bit survives an AND only if every number has it. So nothing else survives."

**Nuance:** without x, it can go wrong. For x = 5, the numbers 7, 15 and 23 all contain 5, but their AND is 7. So x at the front is needed for a second reason, besides being the smallest.

#### In Approach 2, can `(current + 1) | x` jump over a valid number?

**What they are testing:** whether you accept a trick because it works on one example.

**How to reason:** describe what the plus one does to the bits, and what is left to the right of the new 1.

**What I say:** "After the plus one, everything to the right of the new 1 is 0. The OR fills in only what x requires. Any other number with the same left part must have those ones too, so it isn't smaller."

**Nuance:** the rule needs that `current` itself contains x. For any other number y, `y | x` need not be the smallest number from y on that contains x. Take y = 5 (`101`) and x = 2 (`010`): `y | x` is 7, but 6 also contains 2 and is at least 5.

### About the code

#### Where would an `int` break your code?

**What they are testing:** whether you check the size of values in between, and know Java's shift rules.

**How to reason:** find the largest answer first. Then go through the variables one by one.

**What I say:** "The answer has up to 53 bits, so `result` and `place` must be `long`. `rest` is at most 10^8 and may stay an `int`. In `x & place`, x is widened to a `long`. x is positive, so it gets zeros on the left, which is right."

**Nuance:** a common variant is `(x >> pos) & 1` with an `int` x. Java uses only the last five bits of the distance for an `int`, so `x >> 32` is x again, and the ones of x appear a second time. For n = 200 and x = 67108863 that gives 864691128992006143 instead of 13421772799.

#### Why n − 1 and not n?

**What they are testing:** care with the start of a count.

**How to reason:** check the smallest input.

**What I say:** "For n = 1 the answer is x, and x has only zeros in the free places. So the first number belongs to 0, and the n-th belongs to n − 1."

**Nuance:** with n instead of n − 1, the input n = 3 and x = 4 gives 7 instead of 6.

## 10. Follow-up questions the interviewer might ask

**"Return the whole array."**
Use Approach 2 and store each number. O(n) time, and O(n) memory for the output. It is the best choice in every position at once: the i-th number of any valid array is at least the i-th number that contains x. So the sum of the array is as small as possible too.

**"x is fixed, and many values of n are asked."**
Answer each with Approach 3 in O(log n + log x). No preparation is needed, because it jumps to any entry directly. That is not possible with Approach 2.

**"How many numbers from 1 to L contain x?"**
Go through the places from the left, and follow the bits of L. At a free place where L has a 1, you could choose 0 instead. Then all free places further right may be anything: add 2 to the power of their number. At a fixed place where L has a 0, stop, because staying equal to L is impossible. If you reach the end, L itself counts as well. O(log L) time, O(1) memory.

**"What is the n-th smallest number that shares no 1 with x?"**
The places where x has a 1 must be 0, and the others are free. It is the same filling without the ones of x. If 0 is not allowed, the n-th number has n in its free places instead of n − 1. O(log n + log x) time, O(1) memory.

**"n and x can be up to 10^18."**
The algorithm stays the same, but the answer can need up to about 120 bits. Use `BigInteger` with `setBit`, or two `long` values. The number of rounds stays below about 120.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Building the array.** Only the last number is asked for, and 10^8 `long` values take 800 MB.
- **Thinking that the array is x, x + 1, x + 2, …** That holds for x = 4 and n = 3. For x = 5 and n = 6 it gives 10 instead of 23.
- **Combining x with n − 1 directly.** `x | (n - 1)` gives the right 6 for n = 3 and x = 4. For n = 6 and x = 5 it gives 5, because the bits of n − 1 fall onto the ones of x.
- **Forgetting to show that the AND is not larger than x.** Say that x itself is in the array.

### Implementation mistakes

I ran each of these mistakes. The outputs are real.

> [!MISTAKE] Using int for the running number
> In Approach 2 with `int current`, the input n = 100 and x = 67108863 gives −1879048193 instead of 6710886399. The small examples do not show it.

> [!MISTAKE] Dropping a bit of n − 1 at a fixed place
> If `rest >>= 1` stands after the if instead of inside, bits get lost. n = 6 and x = 5 gives 5 instead of 23.

- **Using n instead of n − 1:** n = 3 and x = 4 gives 7 instead of 6.
- **Stopping at the highest 1 of x:** n = 6 and x = 5 gives 7. There are free places to the left of x, and the loop must go on until `rest` is 0.
- **Shifting an `int` x by 32 or more:** see the challenge above. For n = 10^8 and x = 10^8 the result is right by luck, for x = 67108863 it is −288230371856744449.

## 12. Pattern recognition

**The pattern:** some bits are fixed and the others are free. In increasing order, the free bits count upwards in binary. So the k-th such number is k, spread over the free places.

**Signals in the problem statement:**

- "The AND of all numbers is x": every number must contain x.
- "The smallest possible largest element": take the first n candidates.
- A bound of 10^8 on n and a `long` as return type: the result is large, and a formula or a loop over bits is expected.

**Related problems in this list:**

- [[nc-bitwise-and-of-numbers-range|Bitwise AND of Numbers Range]]: also about which bits survive an AND of many increasing numbers.
- [[nc-counting-bits|Counting Bits]]: practises reading the numbers 0, 1, 2, … as columns of bits.
- [[nc-sum-of-two-integers|Sum of Two Integers]]: shows what "plus 1" does to the ones at the right end, which Approach 2 repairs.
- [[nc-subsets|Subsets]]: the choices for the free places are all subsets of these places.

**Takeaway:** if a list of numbers looks irregular, write it in base 2 and cover the columns that never change.

## 13. 60-second revision card

**Key insight:** the array consists of the first n numbers that contain x. Their free bits, where x has a 0, count 0, 1, 2, … So the last number has n − 1 in its free bits.

**Invariant:** the bits of n − 1 that were taken from `rest` stand in the lowest free places, in the same order.

**Complexity:** O(log n + log x) time, at most 53 rounds. O(1) memory.

**Code skeleton:**

```java title="Fill the free places" fragment="public long minEnd(int n, int x)"
long result = x;
int rest = n - 1;
for (long place = 1; rest > 0; place <<= 1) {
    if ((x & place) == 0) {
        if ((rest & 1) == 1) result |= place;
        rest >>= 1;
    }
}
return result;
```

**Main traps:**

- `long` for the result and for the moving place.
- n − 1, because x is entry 0.
- `rest` moves on only at free places.
- Loop until `rest` is 0, not until x is used up.

**What to say in one breath:** "Every number must have all ones of x, and x itself makes the AND exact. The first n such numbers are the best choice. Their other bits count up from 0, so the n-th has n − 1 there. I copy the bits of n − 1 into the zero places of x, from the right. If I forget that, `(current + 1) | x` jumps to the next number, n − 1 times."
