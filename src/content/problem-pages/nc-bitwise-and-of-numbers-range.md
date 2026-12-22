---
problemId: nc-bitwise-and-of-numbers-range
title: Bitwise AND of Numbers Range
source: neetcode
sourceUrl: https://leetcode.com/problems/bitwise-and-of-numbers-range/
difficulty: medium
patterns: [bit-manipulation]
relatedLessons: [a13-and-or-xor, a13-set-bit, a13-powers-of-two, a14-edge-cases]
companies: []
timeToSolve: 20
---

## 1. Problem restatement

You get two whole numbers, `left` and `right`. Take every whole number from `left` to `right`, both ends included, and combine all of them with the bitwise AND. Return the result.

**Example 1**

- Input: `left = 5`, `right = 7`
- Output: `4`
- Why: 5 & 6 & 7 = 4. In base 2 these are `101`, `110` and `111`. Only the first digit is 1 in all three.

**Example 2**

- Input: `left = 0`, `right = 0`
- Output: `0`
- Why: there is only one number, and it is the result.

**Example 3**

- Input: `left = 1`, `right = 2147483647`
- Output: `0`
- Why: 1 & 2 is already 0, and a 0 stays 0.

**What the problem statement guarantees**

- 0 ≤ left ≤ right ≤ 2^31 − 1

## 2. Practice first: try it before reading on

If you have not solved this problem yet, stop here and try it. The direct program has four lines. It has a trap at the upper limit, and it can be very slow. Finding both is part of the exercise. Everything below this section stays hidden until you ask for it.

**How to practise**

1. Set a timer for 20 minutes and talk out loud.
2. Write the direct loop. What happens for `left = right = 2147483647`?
3. Find an input for which the loop must visit a billion numbers.
4. Write 26, 27, 28, 29 and 30 in base 2, one below the other. Mark the columns that contain only ones.
5. Find a method that looks only at `left` and `right`.

> [!HINT] Hint 1: a small nudge
> A digit of the result is 1 only if it is 1 in every number of the range. While you count upwards, which digits change all the time, and which ones stay the same for a long while?

> [!HINT] Hint 2: the kind of tool you need
> Compare the first and the last number from the left, digit by digit. Look at the first place where they differ. What must have happened in this place, and in all places to the right of it, somewhere between the two numbers?

> [!HINT] Hint 3: almost the whole plan
> The result is the common beginning of `left` and `right`, followed by zeros. To get it, cut off the last digit of both until they are equal, and count the cuts. Or remove the lowest 1 of `right` until `right` is not larger than `left` any more.

**Check yourself before revealing the walkthrough**

- [ ] My code gives 24 for 26 to 30, and 4 for 5 to 7
- [ ] It gives 2147483647 for `left = right = 2147483647`
- [ ] It returns at once for 1073741824 to 2147483647
- [ ] I can say why every place after the first difference becomes 0

## 3. Interview script: understand the problem (≈2 min)

**Me:** I combine all numbers from `left` to `right` with AND, both ends included. If they are equal, the result is that number.

**Interviewer:** Yes.

**Me:** Can the numbers be negative?

**Interviewer:** No, they start at 0.

**Me:** And they go up to 2^31 − 1, the largest `int`. So a range can have two billion numbers. Also, a loop `for (int i = left; i <= right; i++)` is dangerous there. If `right` is the largest `int`, then i can never be larger than `right`. It wraps around to a negative number instead.

**Interviewer:** Good to know. How would you start?

**Me:** With an example. 5, 6, 7 are `101`, `110`, `111`. The first digit is 1 in all of them, so it stays. The second is 0 in 5. The third is 0 in 6. Result `100`, which is 4.

**Interviewer:** What decides whether a digit survives?

**Me:** It must be 1 in every number. Digits on the right change quickly while I count, so they'll have a 0 soon. Digits far to the left may not change at all within the range. I think the result is the part on the left that `left` and `right` share.

### Given constraints

| Constraint | How it shapes the solution |
|---|---|
| 0 ≤ left ≤ right | No negative numbers and never an empty range. |
| right ≤ 2^31 − 1 | Up to 2^31 numbers in a range: too many for a loop. A loop variable of type `int` overflows at the upper limit. |
| The result is an `int` | AND never makes a non-negative number larger, so the result is at most `left`. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| Both ends belong to the range | For `left = right` the result is that number. |
| No negative numbers | I need no thoughts about the sign bit. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| The method may be called many times | So a loop over a billion numbers is not acceptable, even if one call would finish. |

### Edge cases I will keep in mind

- `left = right`, such as 12 to 12: the number itself.
- `left = 0`: the result is 0.
- The range contains a power of two larger than `left`, such as 7 to 8: the result is 0.
- `left = right = 2147483647`: the overflow trap.
- 1073741824 to 2147483647: a billion numbers with a result that is not 0.

## 4. Think out loud: from first idea to best solution

> "Direct: a loop over the range. I can stop as soon as the result is 0, but there are ranges where it never gets 0. Then I look at the digits. What `left` and `right` have in common at the front survives, and everything after that is lost. I can find this common front by cutting digits off both numbers. And there is a shorter way that removes ones from `right` only."

### Approach 1: Combine all numbers in a loop (too slow)

#### What I say out loud

> "I start with `left` and combine it with every following number. If the result is 0, I stop, because it can't change any more. My loop variable is a `long`, since an `int` could never get past 2^31 − 1. This is right for every input, but some ranges have a billion numbers and a result that isn't 0."

#### Intuition

An AND over many numbers works like a filter with many layers. A 1 gets through only if every layer has a 1 in that place.

```text
place value    16   8   4   2   1

26              1   1   0   1   0
27              1   1   0   1   1
28              1   1   1   0   0
29              1   1   1   0   1
30              1   1   1   1   0
              --------------------
AND             1   1   0   0   0      = 24
```

The columns for 16 and 8 are full of ones. Every other column has at least one 0.

#### Algorithm

1. `result = left`.
2. For i from `left + 1` to `right`: `result = result & i`. Stop when `result` is 0.
3. Return `result`.

#### Why it is correct

It is the definition. The early stop is safe, because 0 & i is 0 for every i.

#### Dry run

`left = 26`, `right = 30`. The result starts with 26 (`11010`).

| i | i in base 2 | result after |
|---|---|---|
| 27 | `11011` | `11010` (26) |
| 28 | `11100` | `11000` (24) |
| 29 | `11101` | `11000` (24) |
| 30 | `11110` | `11000` (24) |

The answer is 24. It was complete after 28, but the loop cannot know that.

#### Java code

```java title="Approach 1: combine all numbers in a loop (only for small ranges)"
class Solution {
    public int rangeBitwiseAnd(int left, int right) {
        int result = left;
        // long, because an int i could never become larger than 2^31 - 1
        for (long i = (long) left + 1; i <= right && result != 0; i++) {
            result &= (int) i;
        }
        return result;
    }
}
```

#### Time complexity

**O(right − left)** in the worst case. How much does the early stop help? If the range contains a power of two larger than `left`, that number has none of the ones of `left`, so the result is 0 there at the latest. For 1 to 2147483647 the loop ends after one step.

But if there is no such power of two in the range, the leading 1 of `left` stays to the end, and the whole range is visited. The longest such range is 2^30 to 2^31 − 1. That takes 1,073,741,823 steps, about ten seconds by the rough guide of 10^8 simple operations per second.

#### Space complexity

**O(1)**: two variables.

#### The bridge to the next approach

> "The loop did all its useful work in one step, from 27 to 28. There, `11011` became `11100`: a 0 turned into a 1, and the ones to the right of it turned into 0. After such a step, that place and all places to its right have shown a 0 somewhere. So I don't need the numbers in between. I need to know the leftmost place that changes. That's the first place where `left` and `right` differ."

### Approach 2: Cut digits off until both are equal

#### What I say out loud

> "I look for the common beginning of `left` and `right` in base 2. As long as they are different, I drop the last digit of both. When they are equal, what remains is the common beginning. I count how many digits I dropped, and put that many zeros back at the end. That's at most 31 rounds."

#### Intuition

Write both numbers in base 2, one below the other:

```text
left  = 26       1 1 | 0 1 0
right = 30       1 1 | 1 1 0
                 ----  -----
                 same  different from here on
result           1 1 | 0 0 0       = 24
```

Why do all places behind the line become 0? In the first different place, `left` has a 0 and `right` has a 1, since `right` is larger. While you count from `left` to `right`, this place must change from 0 to 1 at some moment. Look at the two numbers around this moment:

```mermaid title="The range 26 to 30 crosses from one half to the other"
flowchart TD
    P["beginning 11: numbers 24 to 31"] -->|"next digit 0"| A["24 to 27, left = 26 is here"]
    P -->|"next digit 1"| B["28 to 31, right = 30 is here"]
    A --> C["last number: 27 = 11011"]
    B --> D["first number: 28 = 11100"]
    C --> E["27 & 28 = 11000 = 24"]
    D --> E
```

The last number of the lower half is the beginning, a 0, and only ones. The first number of the upper half is the beginning, a 1, and only zeros. Both are in the range. Their AND keeps the beginning and nothing else.

#### Algorithm

1. `shifts = 0`.
2. While `left` and `right` are different: shift both one place to the right, and raise `shifts` by 1.
3. Return `left` shifted back to the left by `shifts` places.

#### Why it is correct

- **If `left = right`,** nothing is shifted and the result is that number.
- **The common beginning survives.** Every number between `left` and `right` has the same beginning. It could only change by going up, and then the number would be larger than `right`.
- **Everything behind it becomes 0.** That is the argument with the two neighbours above. They exist for every range with `left < right`.
- **The loop finds the beginning.** Two numbers are equal after cutting j digits exactly when all their other digits agree. The loop stops at the smallest such j.
- **It ends,** because after at most 31 cuts both numbers are 0.

#### Dry run

`left = 26`, `right = 30`.

| shifts | left | right | Equal? |
|---|---|---|---|
| 0 | `11010` (26) | `11110` (30) | no: cut |
| 1 | `1101` (13) | `1111` (15) | no: cut |
| 2 | `110` (6) | `111` (7) | no: cut |
| 3 | `11` (3) | `11` (3) | yes |

3 shifted back by 3 places is `11000`, which is 24.

#### Java code

```java title="Approach 2: cut digits off until both are equal"
class Solution {
    public int rangeBitwiseAnd(int left, int right) {
        int shifts = 0;
        while (left != right) {
            left >>= 1;                          // drop the last digit of both
            right >>= 1;
            shifts++;
        }
        return left << shifts;                   // the common beginning, then zeros
    }
}
```

#### Time complexity

**O(log right)**: one round per digit that is cut off. Numbers up to 2^31 − 1 have at most 31 digits, so there are at most 31 rounds, for example for 1 to 2147483647.

#### Space complexity

**O(1)**: one counter.

#### The bridge to the next approach

> "This is fast and easy to prove, and I could stop here. One detail: it cuts one digit per round, also when the digits are zeros. For 7 to 8 it needs four rounds, although `1000` has only a single 1. I want zeros behind the common beginning anyway. `right` has the common beginning too. So I only need to remove the ones behind it, and there's an operation that removes the lowest 1 of a number."

### Approach 3: Remove the lowest ones of `right` (recommended)

#### What I say out loud

> "`right & (right - 1)` removes the lowest 1 of `right`. I do that as long as `right` is larger than `left`. The first different place has a 1 in `right`. While this 1 is still there, `right` stays larger than `left`. When it's removed, everything behind it is already gone, and what is left is the common beginning with zeros. So I need no counter and no shifting back."

#### Intuition

Why does `right & (right - 1)` remove the lowest 1? Subtracting 1 turns the lowest 1 into a 0 and the zeros behind it into ones. Everything in front stays. The AND keeps only what both have (see [[a13-set-bit|clearing the lowest set bit]]).

```text
right          1 1 1 1 0      30
right - 1      1 1 1 0 1      29
AND            1 1 1 0 0      28      the lowest 1 is gone

right          1 1 1 0 0      28
right - 1      1 1 0 1 1      27
AND            1 1 0 0 0      24      24 <= 26: stop
```

Compare this with the picture of Approach 2. The first step removes a 1 behind the first different place. The second step removes the 1 in that place. What remains is `11` and three zeros.

#### Algorithm

1. While `right > left`: `right = right & (right - 1)`.
2. Return `right`.

#### Why it is correct

If `left = right`, the loop does not run, and the number is returned.

Otherwise let d be the first place from the left where they differ. `left` has a 0 there, `right` a 1.

- **While `right` still has its 1 in d,** it has the same beginning as `left` and a 1 against a 0 in d. So it is larger than `left`, and the loop goes on.
- **The ones go from right to left.** The 1 in d is removed only when all ones behind it are gone. The beginning is not touched before that.
- **After the 1 in d is removed,** `right` is the common beginning followed by zeros. That is at most `left`, so the loop stops exactly there.

And Approach 2 showed that this number is the AND of the range.

**The 20-second version to say to the interviewer:**

> "The result is the common binary beginning of left and right, then zeros. At the first different place, the range steps from beginning-0-ones to beginning-1-zeros, and the AND of these two neighbours wipes out everything behind the beginning. To get there, I remove the lowest 1 of right until right is no longer larger than left. At most one round per 1 in right."

#### Dry run

`left = 26`, `right = 30`.

| Round | right | right − 1 | right after the AND | Larger than 26? |
|---|---|---|---|---|
| 1 | `11110` (30) | `11101` (29) | `11100` (28) | yes: go on |
| 2 | `11100` (28) | `11011` (27) | `11000` (24) | no: stop |

The answer is 24, after 2 rounds instead of 3.

#### Java code

```java title="Approach 3: remove the lowest ones of right (recommended)"
class Solution {
    public int rangeBitwiseAnd(int left, int right) {
        while (right > left) {
            right &= right - 1;                  // remove the lowest 1 of right
        }
        return right;
    }
}
```

#### Time complexity

**O(log right)**: one round per removed 1, and a number up to 2^31 − 1 has at most 31 ones. For 1 to 2147483647 all 31 are removed. For 7 to 8 one round is enough.

#### Space complexity

**O(1)**. The method only changes its own copy of `right`.

#### The bridge to the alternative

> "The loop removes the ones one at a time until it has passed the first different place. Java can also tell me directly where this place is: xor marks all differences, and `Integer.numberOfLeadingZeros` finds the first one. Then a single mask removes everything behind the beginning. That's no loop at all, but the edge cases need care."

### Alternative: Find the first difference directly

This is useful if the method is called very often, or if you need the length of the common beginning itself. Network software does this with addresses: the common beginning of the first and the last address of a block is the block's prefix.

#### What I say out loud

> "`left ^ right` has a 1 in every place where they differ. The number of zeros in front of the first 1 tells me how long the common beginning is, counted in 32 digits. The remaining digits must become 0. I build a mask with ones in front and zeros behind, and combine it with `left`."

#### Intuition

```text
left            1 1 0 1 0      26
right           1 1 1 1 0      30
xor             0 0 1 0 0       4      first difference: value 4
mask          …1 1 0 0 0               ones in front of it, zeros from it on
left & mask     1 1 0 0 0      24
```

#### Algorithm

1. `behind = 32 − numberOfLeadingZeros(left ^ right)`: the number of digits from the first difference on.
2. The mask is −1 (all ones) shifted to the left by `behind` places.
3. Return `left & mask`.

#### Why it is correct

The mask keeps the common beginning of `left` and sets the rest to 0. That is the result by the argument of Approach 2. If the numbers are equal, the xor is 0. Java returns 32 leading zeros for it, so `behind` is 0, the mask is all ones, and the result is `left`. Both numbers are below 2^31, so the first digit is always equal and `behind` is at most 31.

#### Dry run

| left | right | xor | Leading zeros | behind | Result |
|---|---|---|---|---|---|
| 26 | 30 | `100` (4) | 29 | 3 | 24 |
| 12 | 12 | 0 | 32 | 0 | 12 |
| 7 | 8 | `1111` (15) | 28 | 4 | 0 |

#### Java code

```java title="Alternative: find the first difference directly"
class Solution {
    public int rangeBitwiseAnd(int left, int right) {
        // how many digits there are from the first difference on; 0 if the numbers are equal
        int behind = 32 - Integer.numberOfLeadingZeros(left ^ right);
        return left & (-1 << behind);            // keep the beginning, clear the rest
    }
}
```

#### Time complexity

**O(1)** for a fixed 32-bit type: five operations. `numberOfLeadingZeros` is a short fixed computation, and on common processors Java uses a single instruction for it. That is how the JVM behaves today and not a promise of the language.

#### Space complexity

**O(1)**.

## 5. Comparison table

There is no randomness here, so expected and worst case are the same. For Approach 1, the time depends on whether the early stop applies.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Loop over the range (too slow) | O(right − left), less if the result becomes 0 | O(right − left), up to 2^30 − 1 steps | O(1) |
| 2. Cut digits off both | O(log right) | O(log right), at most 31 rounds | O(1) |
| 3. Remove the lowest ones of `right` | O(log right) | O(log right), at most 31 rounds | O(1) |
| Alternative: first difference directly | O(1) | O(1) for 32 bits | O(1) |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Loop over the range (too slow) | It is the definition | A billion steps for some inputs; overflow trap | As a first sentence, and to check the others |
| 2. Cut digits off both | The easiest to prove and to draw | One more variable, and you must shift back | If you feel safer with it; it is a full answer |
| 3. Remove the lowest ones of `right` | One line in the loop; nothing to undo | You must say why it stops at the right moment | The answer |
| Alternative: first difference directly | No loop | Easy to get wrong for `left = right` | Very many calls, or if the prefix length is needed |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 3, explained with the picture of Approach 2. The picture is the proof. The loop is a short way to compute it. If you cannot explain why the loop stops at the right moment, give Approach 2.

**Is it optimal?** 31 rounds is the most it ever needs. The version without a loop saves a few steps, and nobody will notice them.

**When to stop:** after you have traced 26 to 30 and `left = right`, and have mentioned the overflow of the direct loop. Most of the credit is in the sentence "the common beginning survives, everything behind it is lost", with its reason.

## 7. Interview script: code it and test it

### What I say while coding

> "While `right` is larger than `left`: remove the lowest 1 of `right`. It must be strictly larger. If they are equal, `right` is already the answer."

> "I return `right`, not `left`. `left` still has its own digits behind the beginning."

> "`right - 1` can't underflow, because `right` is larger than `left`, and `left` is at least 0. So `right` is at least 1 inside the loop."

### Testing out loud

**Normal case, 26 to 30:** 30 → 28 → 24. 24 is not larger than 26. Result 24. Correct.

**Example 1, 5 to 7:** 7 → 6 → 4. Result 4. Correct.

**Equal numbers, 12 to 12:** the loop does not run. Result 12. Correct.

**`left = 0`, 0 to 5:** 5 → 4 → 0. 0 is not larger than 0. Result 0. Correct.

**Across a power of two, 7 to 8:** 8 is `1000`. One round gives 0. Result 0. Correct: 7 and 8 have no common 1.

**The upper limit, 2147483647 to 2147483647:** the loop does not run. Result 2147483647. There is no counter that could overflow.

**The long range, 1073741824 to 2147483647:** `right` is thirty-one ones. Each round removes the last one. After 30 rounds only the first 1 is left, which is 1073741824. That is not larger than `left`. Result 1073741824. Correct, and without a billion steps.

## 8. Time plan for the interview

The code is short. In a 45-minute interview, plan about 20 minutes.

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 2 min | Both ends included? Negative numbers? Upper limit? |
| Direct loop | 3 min | Early stop, the overflow, the range that never becomes 0 |
| Draw five numbers | 4 min | 26 to 30 in columns: the beginning survives |
| Reason | 4 min | The two neighbours where the first difference flips |
| Code | 2 min | Approach 3 or 2 |
| Trace | 3 min | 26 to 30, equal numbers, 7 to 8 |
| The rest | about 25 min | Follow-ups, or the next problem |

**Where the time should go:** the reason why the places behind the beginning are lost. Many candidates see the pattern but cannot say why it holds.

**If you get stuck:**

1. Write a small range in base 2, in columns, and look for columns full of ones.
2. Ask how often the last column changes while you count, then the one before it.
3. If the trick with `right & (right - 1)` does not come to mind, use shifts. Approach 2 is an equally good answer.
4. If you mix up what to return, test with 26 to 30, where all candidates give different numbers.

## 9. Interviewer challenges

### About correctness

#### Why is `left & right` not enough?

**What they are testing:** whether you think about the numbers in between.

**How to reason:** find a place where both ends have a 1, but some number between them has a 0.

**What I say:** "Because a place can go through 0 in between. 26 is `11010` and 30 is `11110`. Both have a 1 in the place of value 2. But 28 is `11100` and has a 0 there. `left & right` gives 26, and the right result is 24."

**Nuance:** it is right for some ranges, such as 9 to 14, where 9 & 14 = 8. So a single lucky test proves nothing. Example 1 shows the mistake: 5 & 7 is 5, and the answer is 4.

#### How do you know that the loop in Approach 3 does not remove too much?

**What they are testing:** whether you can connect the stop condition with the common beginning.

**How to reason:** follow the 1 of `right` in the first different place.

**What I say:** "As long as that 1 is there, `right` is larger than `left`, because they agree in front of it and `left` has a 0 there. The ones are removed from the right, so that 1 goes last. The moment it's gone, `right` is the common beginning with zeros behind it, which is at most `left`. So the loop stops. It never touches the beginning."

**Nuance:** with `right >= left` the loop would go one step too far when they are equal: 12 to 12 gives 8. For `left = 0` it would never end, because 0 stays 0.

### About the code

#### Your first loop uses a `long`. What happens with an `int`?

**What they are testing:** whether you know that a loop variable can overflow.

**How to reason:** ask for which i the condition `i <= right` becomes false, if `right` is the largest `int`.

**What I say:** "For none. After 2^31 − 1, i wraps around to −2^31, which is smaller than `right`, so the loop goes on. −2^31 has only the first bit set, so the AND with my result is 0. With the early stop, the program returns 0. Without the early stop, it doesn't end."

**Nuance:** I ran it. For `left = right = 2147483647`, starting the loop at `left`, the version with the early stop returned 0 instead of 2147483647. For 2147483645 to 2147483647 it returned 0 instead of 2147483644. The version without the early stop was still running after five billion rounds, when I stopped it.

#### Which of your fast versions would you put into real code?

**What they are testing:** judgement about readability.

**How to reason:** all of them are fast enough. So compare how easily the next reader can check them.

**What I say:** "The shifting loop or the version with `right & (right - 1)`, with one comment: the result is the common binary prefix. The version without a loop is fine in a library that does this millions of times. It has a special case for equal numbers that isn't visible in the code, so I'd add a test for it."

**Nuance:** building the mask from `Integer.highestOneBit(left ^ right)` looks similar, but for equal numbers it can turn into a mask of zeros. My attempt returned 0 for 12 to 12.

## 10. Follow-up questions the interviewer might ask

**"Now the bitwise OR of the range."**
Use the same two neighbours: beginning-0-ones and beginning-1-zeros. Their OR has a 1 in every place behind the beginning. So the result is the common beginning followed by ones. For 26 to 30 that is `11111` = 31. O(log right) with the shifting loop, O(1) memory.

**"Now the xor of the range."**
Xor has no early stop and no common beginning. Use prefixes: the xor of 0 to n follows a pattern that depends on n modulo 4. The result is `upTo(right) ^ upTo(left - 1)`, with 0 for the empty prefix. O(1) time and memory. See [[a13-xor-tricks|XOR tricks]].

**"What if the numbers may be negative?"**
If `left` is negative and `right` is not, the range contains both −1 and 0, so the result is 0. Test this first. Both loops would run forever in that case. If both are negative, the bit patterns are in the same order as the values, and Approach 3 works unchanged. O(log) time, O(1) memory.

**"I give you an array and many queries: the AND of the elements from position i to j."**
The elements are not consecutive numbers, so the common beginning does not help. Store the AND of all blocks whose length is a power of two (a sparse table). Two overlapping blocks cover any query, and counting an element twice does no harm to an AND. O(n log n) time and memory to prepare, O(1) per query.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Combining only the two ends.** `left & right` gives 26 for 26 to 30, and 5 for 5 to 7. The numbers in between matter.
- **Trusting the early stop.** It helps only if the result becomes 0. From 2^30 to 2^31 − 1 it never does.
- **Seeing the pattern without a reason.** Be ready to show the two neighbours, such as 27 and 28.

### Implementation mistakes

I ran each of these mistakes. The outputs are real.

> [!MISTAKE] A loop variable of type int
> `for (int i = left; i <= right; i++)` cannot end normally if `right` is 2147483647. With the early stop, 2147483647 to 2147483647 returns 0. Without it, the loop does not end.

> [!MISTAKE] Writing right >= left in Approach 3
> 12 to 12 gives 8 instead of 12. The range 26 to 30 still gives the right 24, so test equal numbers.

- **Forgetting to shift back in Approach 2:** 26 to 30 gives 3 instead of 24.
- **Returning `left` in Approach 3:** 26 to 30 gives 26, because `left` is never changed.
- **Building the mask with `highestOneBit`** as `~((highestOneBit(left ^ right) << 1) - 1)`: for equal numbers the mask is 0, and 12 to 12 gives 0.

## 12. Pattern recognition

**The pattern:** a range of consecutive numbers looks regular in base 2. The digits in front are fixed, and behind the first difference every digit takes both values. So the two ends tell you everything.

**Signals in the problem statement:**

- An operation over all numbers from a to b, with b up to 2^31 − 1: no loop over the range.
- AND or OR: one 0, or one 1, decides a whole column. So ask for each column whether it is constant.
- An upper limit equal to the largest `int`: check every loop variable and every "+ 1".

**Related problems in this list:**

- [[nc-number-of-1-bits|Number of 1 Bits]]: uses the same step `n & (n - 1)`, and counts the rounds.
- [[nc-minimum-array-end|Minimum Array End]]: turns the question around: which increasing numbers have a given AND?
- [[cses-counting-bits|Counting Bits (CSES)]]: also looks at the columns of consecutive numbers, and counts the ones in them.
- [[nc-single-number|Single Number]]: combines many numbers with xor, where pairs cancel instead of zeros winning.

**Takeaway:** for consecutive numbers, compare the first and the last from the left. The first difference decides everything behind it.

## 13. 60-second revision card

**Key insight:** the AND of a range is the common binary beginning of `left` and `right`, followed by zeros.

**Invariant:** `right` always starts with the common beginning. It is larger than `left` exactly as long as it still has its 1 in the first different place.

**Complexity:** O(log right) time, at most 31 rounds. O(1) memory.

**Code skeleton:**

```java title="Common beginning of a range" fragment="public int rangeBitwiseAnd(int left, int right)"
while (right > left) {
    right &= right - 1;
}
return right;
```

**Main traps:**

- `right > left`, not `>=`.
- Return `right`.
- In the direct loop, an `int` counter overflows at 2^31 − 1.
- `left & right` ignores the numbers in between.

**What to say in one breath:** "Where left and right first differ, left has 0 and right has 1. Between them, the range steps from 0-followed-by-ones to 1-followed-by-zeros, so everything from there on is lost. What stays is the common beginning. I get it by removing the lowest 1 of right until right is not larger than left."
