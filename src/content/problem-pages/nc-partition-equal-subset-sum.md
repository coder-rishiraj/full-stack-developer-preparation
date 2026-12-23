---
problemId: nc-partition-equal-subset-sum
title: Partition Equal Subset Sum
source: neetcode
sourceUrl: https://leetcode.com/problems/partition-equal-subset-sum/
difficulty: medium
patterns: [1d-dp, dynamic-programming, knapsack, subset-sum, bitset]
relatedLessons: [a11-knapsack, a11-memoization, a11-tabulation, a13-bitmasking, a9-subsets, a1-time-complexity]
companies: []
timeToSolve: 30
---

## 1. Problem restatement

You are given an array `nums` of positive whole numbers. Split all of them into two groups. Return `true` if there is a split in which both groups have the same sum, and `false` otherwise.

**Example 1** (a LeetCode example)

- Input: `nums = [1, 5, 11, 5]`
- Output: `true`
- Why: 11 on one side, and 1 + 5 + 5 = 11 on the other side.

**Example 2** (an extra example)

- Input: `nums = [2, 2, 3, 5]`
- Output: `false`
- Why: all numbers together make 12, so each side would need 6. The possible sums below 8 are 2, 3, 4, 5 and 7. There is no 6.

**What the problem statement guarantees**

- 1 ≤ nums.length ≤ 200.
- 1 ≤ nums[i] ≤ 100.

## 2. Practice first: try it before reading on

If you have not solved this yet, stop here and try. The question sounds like it is about two groups. Look for a way to ask it about something smaller.

**How to practise**

1. Set a timer for 30 minutes and talk out loud.
2. Solve `[1, 5, 11, 5]`, `[2, 2, 3, 5]` and `[1, 2, 3, 5]` on paper. Which of them can you answer without trying any split?
3. Write a first solution, and estimate its work for 200 numbers.
4. Look at the limits: how large can the sum of one side be?
5. Improve your solution, and test it with one single number.

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> If the split is fair, you know the sum of each side before you start. What is it? When can you say `false` at once?

> [!HINT] Hint 2: the kind of tool you need
> You only have to fill one side. The other side gets the rest. The sum of one side is at most 10,000, so you can write down for every sum whether it can be made.

> [!HINT] Hint 3: almost the whole plan
> Let `half` be half of the total. Keep an array of true and false for the sums 0 to `half`. At the start only the sum 0 is possible. For each number, go through the sums from large to small, and mark a sum as possible if the sum minus this number was possible before. At the end, look at the place `half`.

**Check yourself before revealing the walkthrough**

- [ ] `[1, 5, 11, 5]` gives true
- [ ] `[2, 2, 3, 5]` gives false, not true
- [ ] `[1, 2, 3, 5]` gives false because of its odd sum
- [ ] `[100]` gives false and does not crash
- [ ] 200 numbers finish in a moment

## 3. Interview script: understand the problem (≈3 min)

**Me:** I split the array into two groups with equal sums. Do the groups have to be next to each other in the array, like a left part and a right part?

**Interviewer:** No. Any number can go to either group.

**Me:** Do they need the same number of elements?

**Interviewer:** No. Only the sums count.

**Me:** And every number must be in one of the groups. What about an empty group?

**Interviewer:** Would that ever help?

**Me:** An empty group has the sum 0. The other group has all numbers, and they're at least 1, so its sum is larger. They can't be equal. It never matters. Do I return the groups?

**Interviewer:** Only true or false.

**Me:** Let me try `[2, 2, 3, 5]`. The total is 12. So each side needs exactly 6.

```text
side with the 5:   5 + ?  = 6    needs a 1. There is none.
side without 5:    2, 2, 3       makes 2, 3, 4, 5, 7. No 6.
=> false
```

**Me:** So I don't have to compare two sides at all. I look for one group with the sum 6. The rest has the sum 6 by itself. And for `[1, 2, 3, 5]` the total is 11. Half of 11 is not a whole number, so the answer is false without any search.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| 1 ≤ nums.length ≤ 200 | There are up to 2^200 selections. Trying them all is impossible. |
| 1 ≤ nums[i] ≤ 100 | The total is at most 20,000, so one side needs at most 10,000. That is a small range, and I can keep a table over all sums. |
| All numbers are positive | A sum only grows when I add a number. Sums above the goal can be ignored. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| The groups can be any selection | I can't use prefix sums. The order of the array does not matter. |
| The groups may have different sizes | I only track sums, not how many numbers I used. |
| Only true or false is wanted | One bit per sum is enough. I do not need to know how a sum was made. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| Equal values at different places are separate numbers | `[7, 7]` can be split into 7 and 7. |
| I must not change the input array | None of my solutions needs to. |

### Edge cases I will keep in mind

- One number: `[100]`. The total is even, but there is nothing for the other side.
- An odd total: `[1, 2, 3, 5]`.
- Two equal numbers: `[7, 7]`.
- One number that is larger than all the others together: `[1, 1, 1, 5]`.
- The largest input: 200 numbers with the value 100.

## 4. Think out loud: from first idea to best solution

> "First I make the question smaller: from two equal groups to one group with half of the total. Then I search for this group by taking or skipping each number. That doubles with each number, so I remember which situations have failed. After that I turn it into a row of true and false values. At the end each value is one bit, and the computer can handle 64 of them at once."

### Approach 1: Take or skip each number (too slow)

#### What I say out loud

> "The total must be even. Then I look for a selection with the sum half. canFill(i, left) says whether I can make the sum `left` from the numbers from index i on. If `left` is 0, I'm done. If no number remains, I failed. Otherwise I try to take number i, if it fits, and after that I try to skip it."

#### Intuition

Here is the search for `[2, 2, 3, 5]`, where the total is 12 and half is 6. A box shows (index, sum that is still missing). The calls after the last number are not drawn, and neither are the calls below the box marked "again".

```mermaid title="Calls (index, missing sum) for nums = [2, 2, 3, 5]"
flowchart TD
    A["(0, 6)"] -->|take 2| B["(1, 4)"]
    A -->|skip 2| C["(1, 6)"]
    B -->|take 2| D["(2, 2)"]
    B -->|skip 2| E["(2, 4)"]
    C -->|take 2| F["(2, 4) again"]
    C -->|skip 2| G["(2, 6)"]
    D -->|"skip 3, too large"| H["(3, 2) false"]
    E -->|take 3| I["(3, 1) false"]
    E -->|skip 3| J["(3, 4) false"]
    G -->|take 3| K["(3, 3) false"]
    G -->|skip 3| L["(3, 6) false"]
```

Notice the box (2, 4) that appears twice. Taking the first 2 or taking the second 2 leaves the same problem: make 4 from the numbers 3 and 5. It failed the first time, and it will fail again.

#### Algorithm

1. Add up all numbers. If the total is odd, return false.
2. `canFill(i, left)`: if `left` is 0, return true. If i is n, return false.
3. If number i is at most `left`, and `canFill(i + 1, left - nums[i])` is true, return true.
4. Return `canFill(i + 1, left)`.
5. The answer is `canFill(0, total / 2)`.

#### Why it is correct

- **From two groups to one:** if a group has the sum half, the remaining numbers have the sum total − half, which is also half. In the other direction, in a fair split each group has the sum half. So the two questions have the same answer.
- **Nothing is missed:** the group we look for contains number i or it doesn't. Both are tried.
- **Numbers that are too large can be skipped:** all numbers are positive, so a sum that is above the goal can never come down again.

#### Dry run

`[2, 2, 3, 5]`, half = 6. These are the finished calls with only the number 5 left, in the order in which they finish.

| Call | How it was reached | Take the 5? | Returns |
|---|---|---|---|
| `canFill(3, 2)` | took 2 and 2 | too large | false |
| `canFill(3, 1)` | took the first 2 and the 3 | too large | false |
| `canFill(3, 4)` | took the first 2 | too large | false |
| `canFill(3, 1)`, second time | took the second 2 and the 3 | too large | false |
| `canFill(3, 4)`, second time | took the second 2 | too large | false |
| `canFill(3, 3)` | took the 3 | too large | false |
| `canFill(3, 6)` | took nothing | yes, 1 is missing | false |

It returns false after 22 calls.

For Example 1, `[1, 5, 11, 5]`, the search is lucky: it takes 1 and 5, finds the 11 too large, takes the last 5, and is done after 5 calls.

#### Java code

```java title="Approach 1: take or skip each number (only for small n)"
class Solution {
    public boolean canPartition(int[] nums) {
        int total = 0;
        for (int x : nums) total += x;
        if (total % 2 != 0) return false;
        return canFill(0, total / 2, nums);
    }

    /** Can some of nums[i..] add up to exactly `left`? */
    private static boolean canFill(int i, int left, int[] nums) {
        if (left == 0) return true;
        if (i == nums.length) return false;
        if (nums[i] <= left && canFill(i + 1, left - nums[i], nums)) return true;
        return canFill(i + 1, left, nums);
    }
}
```

#### Time complexity

**O(2^n)** in the worst case, with n = the number of elements. If the answer is true, it can be much faster, because the search stops at the first success. If the answer is false, it must try everything that fits.

I counted the calls for arrays that contain only the number 2, with an odd length, so that the answer is false: 2,449,867 calls for n = 21, and 38,754,731 for n = 25. Four more numbers make it about 16 times slower. With 200 numbers there is no hope.

#### Space complexity

**O(n)** for the call stack, at most 201 calls deep.

#### The bridge to the next approach

> "The picture shows the waste: (2, 4) is searched twice and fails twice. A call depends only on the index and the missing sum. There are at most 200 times 10,000 such pairs, so 2 million. And note that a success ends the whole search at once. So the only thing worth remembering is failure."

### Approach 2: Remember what failed

#### What I say out loud

> "I keep a table `failed[i][left]`. When both choices of a call have failed, I mark the pair. When I come to a marked pair again, I return false right away. I don't need a third value for 'not known yet'. If a pair isn't marked, I search it."

#### Intuition

Storing the results of calls is called **[[a11-memoization|memoization]]**. Usually one needs a sign for "not known yet". Here `true` never has to be stored: the first `true` is passed up through all open calls, and no further call is made.

In the picture above, (2, 4) is marked the first time. The second time it is a leaf.

#### Algorithm

1. Check the total as before.
2. `canFill(i, left)` as before, with one more line: if `failed[i][left]`, return false.
3. If taking and skipping both fail, set `failed[i][left] = true` and return false.

#### Why it is correct

Whether the sum `left` can be made from the numbers i to n − 1 does not depend on the way we got there. So a pair that failed once always fails. A pair is marked only after both of its choices have been tried completely.

#### Dry run

`[2, 2, 3, 5]`, half = 6.

| Order | Pair marked as failed, or read |
|---|---|
| 1 | (3, 2), then (2, 2) |
| 2 | (3, 1), (3, 4), then (2, 4), then (1, 4) |
| 3 | (2, 4) is **read** and not searched again |
| 4 | (3, 3), (3, 6), then (2, 6), (1, 6), (0, 6) |

It returns false after 18 calls instead of 22.

#### Java code

```java title="Approach 2: remember what failed"
class Solution {
    public boolean canPartition(int[] nums) {
        int total = 0;
        for (int x : nums) total += x;
        if (total % 2 != 0) return false;
        int half = total / 2;
        return canFill(0, half, nums, new boolean[nums.length][half + 1]);
    }

    /** Can some of nums[i..] add up to exactly `left`? */
    private static boolean canFill(int i, int left, int[] nums, boolean[][] failed) {
        if (left == 0) return true;
        if (i == nums.length || failed[i][left]) return false;
        if (nums[i] <= left && canFill(i + 1, left - nums[i], nums, failed)) return true;
        if (canFill(i + 1, left, nums, failed)) return true;
        failed[i][left] = true;                               // both choices failed
        return false;
    }
}
```

#### Time complexity

**O(n · H)**, with H = half of the total, at most 10,000. Each pair is searched at most once and makes at most two calls. That is at most about 4 million calls. The largest number I saw in 400 random arrays of 200 even numbers was 845,930. For the array with 25 twos it is 482 calls instead of 38,754,731.

#### Space complexity

**O(n · H)**: up to 200 · 10,001 `boolean` values. On the usual JVMs each takes one byte in an array, so this is about 2 MB. The call stack is at most 201 calls deep, which is harmless.

#### The bridge to the next approach

> "This is fast enough. But the table is large for a yes or no question. I can turn the view around. Instead of asking 'what is still missing', I ask: which sums can I make with the numbers seen so far? This is one row with true and false. A new number changes it in one pass, and the old rows are not needed."

### Approach 3: One row of possible sums (recommended)

#### What I say out loud

> "possible[s] is true if some of the numbers seen so far add up to s. At the start only s = 0 is true. For a number x, a sum s is possible if it was possible before, or if s − x was possible before. I go from half down to x, so that s − x still has its old value. As soon as possible[half] is true, I can stop."

#### Intuition

The picture shows the row for `[1, 5, 11, 5]` with half = 11.

```text
s          0  1  2  3  4  5  6  7  8  9 10 11
start      T  .  .  .  .  .  .  .  .  .  .  .
after 1    T  T  .  .  .  .  .  .  .  .  .  .
after 5    T  T  .  .  .  T  T  .  .  .  .  .
after 11   T  T  .  .  .  T  T  .  .  .  .  T     found: stop
```

Notice how each number x copies the pattern of the T marks x places to the right. The old marks stay, because the number can also be skipped.

This is the **0/1 knapsack** pattern: each item is used once or not at all. [[cses-book-shop|Book Shop]] explains it in detail, with the full table and the step to one row. Here the "best value" is replaced by "possible or not".

**Why downwards?** For `[2, 2, 3, 5]`, look at the first 2. Upwards, the mark at 0 creates a mark at 2. When the loop comes to 4, it sees this fresh mark at 2 and creates one at 4, and then one at 6:

```text
s                  0  1  2  3  4  5  6
start              T  .  .  .  .  .  .
upwards, one 2     T  .  T  .  T  .  T     2 + 2 + 2 with a single 2
downwards, one 2   T  .  T  .  .  .  .     correct
```

Notice that the upward loop claims that the sum 6 is possible after one number. For this array it returns true, and that is wrong.

#### Algorithm

1. Add up all numbers. If the total is odd, return false. Let `half` be half of it.
2. Make a `boolean` array with the places 0 to `half`. Set place 0 to true.
3. For each x: for s from `half` down to x, if `possible[s - x]` is true, set `possible[s]` to true.
4. After each number: if `possible[half]` is true, return true.
5. After all numbers, return false.

#### Why it is correct

**Invariant:** after the round for a number, `possible[s]` is true exactly if some of the numbers seen so far have the sum s.

- At the start there are no numbers. Only the empty selection exists, with sum 0.
- A selection with the sum s either leaves x out, and then s was possible before. Or it contains x, and then the rest has the sum s − x and was possible before. The step covers both cases.
- When s is handled, `possible[s - x]` has not been touched in this round, because s − x is smaller than s and the loop goes down. So x is not used twice.
- Sums above `half` are never stored. They are not needed, because numbers are positive and a sum can't shrink.

**The 20-second version to say to the interviewer:**

> "A fair split exists exactly if some of the numbers add up to half of the total. So an odd total is false. Otherwise I keep a row of possible sums up to half. Each number x makes s possible if s − x was possible before it. I go downwards, so that no number is used twice. That's 200 times 10,000, two million small steps."

#### Dry run

`[2, 2, 3, 5]`, half = 6. The table lists the sums that are true.

| x | s runs over | Possible sums after | `possible[6]` | What happened |
|---|---|---|---|---|
| start | | 0 | false | the empty selection |
| 2 | 6 to 2 | 0 2 | false | 0 + 2 |
| 2 | 6 to 2 | 0 2 4 | false | 2 + 2; the 2 was there already |
| 3 | 6 to 3 | 0 2 3 4 5 | false | 0 + 3 and 2 + 3; 4 + 3 = 7 is too large |
| 5 | 6, 5 | 0 2 3 4 5 | false | 6 would need the sum 1 |

It returns false after 16 steps of the inner loop.

#### Java code

```java title="Approach 3: one row of possible sums (recommended)"
class Solution {
    public boolean canPartition(int[] nums) {
        int total = 0;
        for (int x : nums) total += x;
        if (total % 2 != 0) return false;                     // two equal whole sums make an even total

        int half = total / 2;
        boolean[] possible = new boolean[half + 1];           // possible[s] = some numbers add up to s
        possible[0] = true;                                   // the empty selection
        for (int x : nums) {
            for (int s = half; s >= x; s--) {                 // downwards: x is used at most once
                if (possible[s - x]) possible[s] = true;
            }
            if (possible[half]) return true;
        }
        return false;
    }
}
```

#### Time complexity

**O(n · H)**. There is one round for each number, with at most H steps. With n = 200 and H = 10,000 that is at most 2 · 10^6 steps. At a rough 10^8 simple steps per second, this is a small part of a second.

#### Space complexity

**O(H)**: at most 10,001 `boolean` values, about 10 KB.

#### The bridge to the next approach

> "The picture says it: each number copies the row, x places further, and lays it over the old one. I do this one place at a time. But a place holds only true or false, which is one bit. A `long` has 64 bits, and moving all of them is one machine instruction. So I can handle 64 sums at once."

### Approach 4: 64 sums in one step

#### What I say out loud

> "I pack the row into an array of `long` values. Bit s of the row is bit s % 64 of word s / 64. For a number x, the new row is the old row OR the old row shifted by x. A shift over several words has two parts: whole words, and the remaining bits. The remaining bits can cross the border between two words, so I take a piece from the word below."

#### Intuition

A row of bits like this is called a **bitset**. For `[2, 2, 3, 5]` one word is enough. Bit 0 is on the right.

```text
sum            12 11 10  9  8  7  6  5  4  3  2  1  0
start                                               1
OR moved by 2                                 1  0  1
OR moved by 2                           1  0  1  0  1
OR moved by 3                  1  0  1  1  1  1  0  1
OR moved by 5   1  0  1  1  1  1  0  1  1  1  1  0  1
                                  ^
                               sum 6: 0, not possible
```

Notice that sums above 6 appear as well. They are correct sums, and they don't disturb anything. We only read bit 6.

If the row is longer than 64 bits, a shift crosses word borders. Take x = 5 and the sum 62:

```text
word 1 (sums 127..64)            word 0 (sums 63..0)
. . . . . . . . . . . .          . 1 . . . . . . . .
                                   ^ bit 62
        moved by 5: 62 + 5 = 67
. . . . . . . . 1 . . .          bit 62 falls out of word 0
                ^ bit 3          (word 0 << 5 loses it,
                                  word 0 >>> 59 finds it: 62 - 59 = 3)
```

Notice the two shifts: `<< 5` for the bits that stay in their word, and `>>> 59` (64 − 5) for the bits that move into the next one.

#### Algorithm

1. Check the total as before. Make `half / 64 + 1` words, and set bit 0.
2. For each x: `wordShift` = x / 64, `bitShift` = x % 64.
3. For w from the last word down to `wordShift`: take the word `wordShift` places below, shifted left by `bitShift`. If `bitShift` is not 0 and there is one more word below, add its upper bits with `>>> (64 - bitShift)`. Put the result into word w with OR.
4. At the end, return bit `half`.

#### Why it is correct

Bit s of the shifted row is bit s − x of the old row. So "old OR shifted" is the rule from Approach 3 for all s together.

The words are changed from the last to the first. Word w reads only words with the same or a smaller index. The smaller ones have not been changed yet. If `wordShift` is 0, word w reads itself, but the new bits are computed completely before the word is written. So no number is used twice.

#### Dry run

`[2, 2, 3, 5]`, half = 6. There is 6 / 64 + 1 = 1 word.

| x | Moved row | Word after OR | Sums in it |
|---|---|---|---|
| start | | `1` | 0 |
| 2 | `100` | `101` | 0 2 |
| 2 | `10100` | `10101` | 0 2 4 |
| 3 | `10101000` | `10111101` | 0 2 3 4 5 7 |
| 5 | `1011110100000` | `1011110111101` | 0 2 3 4 5 7 8 9 10 12 |

Bit 6 is 0. It returns false.

#### Java code

```java title="Approach 4: 64 sums in one step"
class Solution {
    public boolean canPartition(int[] nums) {
        int total = 0;
        for (int x : nums) total += x;
        if (total % 2 != 0) return false;

        int half = total / 2;
        long[] row = new long[half / 64 + 1];                 // sum s is bit s % 64 of word s / 64
        row[0] = 1;                                           // the sum 0
        for (int x : nums) {
            int wordShift = x / 64, bitShift = x % 64;
            for (int w = row.length - 1; w >= wordShift; w--) {
                long moved = row[w - wordShift] << bitShift;
                if (bitShift > 0 && w > wordShift) {          // bits that cross a word border
                    moved |= row[w - wordShift - 1] >>> (64 - bitShift);
                }
                row[w] |= moved;
            }
        }
        return (row[half / 64] >>> (half % 64) & 1) == 1;
    }
}
```

#### Time complexity

**O(n · H / 64)**. For H = 10,000 there are 157 words, so at most 200 · 157 = 31,400 word steps instead of 2,000,000 steps. For a growth rate, 64 is a constant, so this is still O(n · H). In practice the smaller number counts.

#### Space complexity

**O(H / 64)** words: 157 `long` values, about 1.3 KB.

## 5. Comparison table

n = the number of elements (at most 200), H = half of the total (at most 10,000). No approach depends on chance.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Take or skip | O(2^n) | O(2^n) | O(n) call stack |
| 2. Remember what failed | O(n · H) | O(n · H) | O(n · H), about 2 MB |
| 3. One row of possible sums | O(n · H) | O(n · H) | O(H), about 10 KB |
| 4. 64 sums in one step | O(n · H / 64) | O(n · H / 64) | O(H / 64) words, about 1.3 KB |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Take or skip | Shows the decision; can be fast if the answer is true | Hopeless for a false answer from about 35 numbers on | To start, and as a reference for tests |
| 2. Remember what failed | Visits only the pairs that really come up; stops at the first success | Large table, recursion | If you think in recursion, or if few sums can come up |
| 3. One row | Two short loops, little memory | The direction of the loop matters | The answer in an interview |
| 4. Bits | 64 sums per step | The word border is easy to get wrong | If H is in the millions, or if the interviewer asks for speed |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 3. The step from two groups to one group with half of the total is the main thought. Say it first, together with the check for an odd total.

**Is it optimal?** Two million steps are far below any limit here. No algorithm is known that is fast for all inputs with huge values: the general question, called **partition**, is NP-complete. The table works because the values are small. Its time depends on the size of the values, not only on how many there are. This is called **pseudo-polynomial**.

**When another one is better in practice:** Approach 4 if the sums are much larger. Java can also do the shift with `BigInteger`, in one short line. [[cses-money-sums|Money Sums]] shows that version.

**Where to stop:** after Approach 3 is tested. Offer the bits in one sentence.

## 7. Interview script: code it and test it

### What I say while coding

> "I add up all numbers. The total is at most 20,000, so an `int` is more than enough."

> "If the total is odd, I return false. Without this check, 11 / 2 would become 5, and I'd answer another question."

> "The array has `half + 1` places, because the sum `half` itself needs a place."

> "The inner loop goes from half down to x. If x is larger than half, it doesn't run at all. That's right: such a number can't be in a group with the sum half."

> "I only ever write true. I never set a place back to false, since a possible sum stays possible."

### Testing out loud

**A normal case, `[1, 5, 11, 5]`:** the total is 22, half is 11. After 1: 0 1. After 5: 0 1 5 6. After 11: 0 1 5 6 11. Place 11 is true, so it returns true before it looks at the last 5. Correct.

**A false case, `[2, 2, 3, 5]`:** traced above, false. Correct.

**One number, `[100]`:** half is 50. The loop would start at 50 and must be at least 100, so it doesn't run. Place 50 is false. It returns false. Correct. `[1]` has an odd total and returns false at once.

**An odd total, `[1, 2, 3, 5]`:** the total is 11. It returns false. Correct.

**Two equal numbers, `[7, 7]`:** half is 7. After the first 7, place 7 is true. It returns true. Correct.

**One very large number, `[1, 1, 1, 5]`:** the total is 8, half is 4. The ones make 1, 2 and 3. The 5 is larger than 4, and its loop doesn't run. Place 4 is false. It returns false. Correct.

**200 numbers with the value 100:** half is 10,000. After 100 numbers, place 10,000 is true. It returns true. If I change one of them to 98, half is 9,999, which is odd, while all sums are even. It returns false after all rounds.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 3 min | Any selection, sizes don't matter |
| Smaller question | 4 min | Half of the total, odd total |
| Take or skip | 5 min | Recursion, 2^200, repeated pairs |
| One row | 7 min | Meaning of the row, direction |
| Code | 5 min | Two loops |
| Test | 5 min | A true case, a false case, one number |
| Bits, if asked | 6 min | OR with the shifted row |
| Challenges and follow-ups | 8 min | Greedy, large values, more groups |
| Reserve | 2 min | |

**Where the time should go:** into the sentence "I need one group with half of the total", and into the direction of the inner loop.

**If you get stuck:**

1. Take a small array and write down all sums that its numbers can make. You will do it number by number, and this is the algorithm.
2. If you can't find the row, store the failed pairs of the recursion. It is a full solution.
3. If you get true too often, test an array with one single number, and check the direction of the loop.

## 9. Interviewer challenges

### About the idea

#### Why not sort the numbers and always give the next largest to the smaller side?

**What they are testing:** whether you can find an example against a greedy idea.

**How to reason:** greedy fixes the first two numbers on different sides. When must they be on the same side?

**What I say:** "It fails for `[3, 3, 2, 2, 2]`. The two threes go to different sides. Then 2, 2 and 2 make it 7 against 5. But 3 + 3 = 2 + 2 + 2 is a fair split. Greedy never tries to put both threes together, and it can't take a choice back."

**Nuance:** as a fast way to get nearly equal sides, this greedy is quite good. It is used for sharing jobs between machines. For an exact yes or no it is not enough.

#### This problem is NP-complete. How can your solution be fast?

**What they are testing:** whether you understand what the running time depends on.

**How to reason:** what happens to the table if all values are multiplied by a million?

**What I say:** "My time is n times half of the total. It's fast because the values are at most 100. If I multiply all values by a million, the answer stays the same, but my table gets a million times larger. The input gets only a few digits longer. So the time is not polynomial in the length of the input. It's called pseudo-polynomial."

**Nuance:** if all values share a common divisor, divide by it first. That undoes the example above, but not the general problem.

### About the code

#### Could you count the ways instead, and return "count is not 0"?

**What they are testing:** whether you think about overflow.

**How to reason:** how large can the number of selections get for 200 numbers?

**What I say:** "For 200 equal numbers there are about 9 · 10^58 ways to choose 100 of them. That overflows an `int` and a `long`. The counter wraps around, and it could in principle land on exactly 0 although there are ways. With `boolean` this question doesn't come up: true OR anything stays true."

**Nuance:** I searched for an input where an `int` counter ends at 0 by accident, and did not find one. The most I saw was a count that ends in 24 zero bits out of 32. So tests would probably not catch it, but I could not prove that it is safe. In [[nc-target-sum|Target Sum]] counting is fine, because there are at most 2^20 ways.

#### Is the early return worth it?

**What they are testing:** whether you know what a small optimization does and does not change.

**How to reason:** when does it help, and what is the worst case?

**What I say:** "It helps if the answer is true and shows up early, as in Example 1, where the last number isn't needed. If the answer is false, all rounds run anyway. So the worst case is the same. It's one comparison per number, and it costs nothing."

**Nuance:** another small one: the inner loop could start at the smaller of `half` and the sum of the numbers so far. This saves about half of the steps in some cases, but adds a variable. I would leave it out.

## 10. Follow-up questions the interviewer might ask

**"Return the two groups."**
One row does not tell how a sum was made. For each sum, store the index of the number that made it possible for the first time. Then go back from `half`: take this number, subtract it, and continue with the smaller sum. That smaller sum was possible before this number came, so its stored index is smaller, and no number is used twice. O(n · H) time, O(H) space.

**"If no fair split exists, make the difference as small as possible."**
Fill the row up to half of the total, rounded down. Take the largest possible sum s. The difference is total − 2s. That is [[nc-last-stone-weight-ii|Last Stone Weight II]]. O(n · H) time, O(H) space.

**"Split into k groups with equal sums."**
For k = 3 the row would need two sums as its state. For general k this gets too large, and with few numbers one uses the set of used numbers as the state: [[nc-partition-to-k-equal-sum-subsets|Partition to K Equal Sum Subsets]]. O(2^n · n) time there, for n up to about 16.

**"What if the values go up to 10^9, but there are only 40 of them?"**
The table is impossible. Split the array into two halves, list all 2^20 sums of each, and look for a pair with the sum half. With sorting it takes O(2^(n/2) · n) time and O(2^(n/2)) space. The page [[nc-target-sum|Target Sum]] shows this idea as its alternative.

**"What if there are a million numbers, still at most 100 each?"**
There are only 100 different values, so many are equal. Count how often each value appears, and handle all copies of a value in one pass over the row: for each sum, remember how many copies were needed. That is O(100 · H) for the passes. H itself grows with the number of elements, so the row gets long, and the bits of Approach 4 help. [[cses-book-shop-ii|Book Shop II]] is about such limited copies.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Looking for a cut in the array.** The groups don't have to be neighbours. For `[1, 5, 11, 5]` no cut between two places gives 11 and 11, but the answer is true.
- **Keeping both sums in the state.** If one group has the sum s, the other one has "sum of the numbers seen so far, minus s". The second value adds nothing.
- **Checking only whether the total is even.** `[2, 2, 3, 5]` has the total 12 and still no fair split.
- **Greedy.** It returns false for `[3, 3, 2, 2, 2]`, where the answer is true (verified).

### Implementation mistakes

> [!MISTAKE] Going through the sums upwards
> With `for (int s = x; s <= half; s++)` a number can be used again and again. `[2, 2, 3, 5]` gives `true` (verified), because 2 + 2 + 2 = 6. For `[1, 5, 11, 5]` the result is right by luck, so this example does not show the mistake.

- **Forgetting the odd total.** `[1, 2, 3, 5]` gives `true` (verified). 11 / 2 is cut off to 5, and the sum 5 is possible.
- **Even `[1]` goes wrong without this check.** Half becomes 0, and place 0 is always true. The result is `true` (verified).
- **In Approach 4: leaving out `bitShift > 0`.** For x = 64 the program then computes `>>> 64`. In Java this is the same as `>>> 0`, so a whole word is copied by mistake. `[64, 96, 96]` gives `true` instead of `false` (verified).
- **In Approach 4: writing `1 << s` with an `int`.** An `int` has 32 bits, and the shift distance is taken modulo 32. Use `long`.

## 12. Pattern recognition

**The pattern:** subset sum, the yes-or-no form of the 0/1 knapsack. See the lesson [[a11-knapsack|Knapsack]].

**Signals in the problem statement:**

- Split everything into two groups, and only the sums matter.
- The goal can be computed before the search.
- Values are small, so the sum has a small upper limit, although n is too large for trying all selections.
- The answer is only true or false.

**Related problems in this list:**

- [[nc-last-stone-weight-ii|Last Stone Weight II]]: the smallest difference instead of difference 0.
- [[nc-target-sum|Target Sum]]: a given difference, and count the ways.
- [[cses-money-sums|Money Sums]]: print all possible sums.
- [[cses-two-sets-ii|Two Sets II]]: count the fair splits of the numbers 1 to n.
- [[nc-partition-to-k-equal-sum-subsets|Partition to K Equal Sum Subsets]]: more than two groups, where the row of sums is not enough.

**Takeaway:** two equal groups are one group with half of the total. Then ask for each sum: can I make it?

## 13. 60-second revision card

**Key insight:** fill one group up to half of the total. The other group is right by itself. An odd total is false.

**Invariant:** after each number, `possible[s]` is true exactly if some of the numbers seen so far add up to s.

**Complexity:** O(n · H) time, O(H) space, with H = half of the total. That is 2 · 10^6 steps. With bits, 64 sums per step.

**Code skeleton:**

```java fragment="public boolean canPartition(int[] nums)" title="Partition Equal Subset Sum"
int total = 0;
for (int x : nums) total += x;
if (total % 2 != 0) return false;
boolean[] possible = new boolean[total / 2 + 1];
possible[0] = true;
for (int x : nums) {
    for (int s = total / 2; s >= x; s--) {
        if (possible[s - x]) possible[s] = true;
    }
}
return possible[total / 2];
```

**Main traps:**

- Check for an odd total.
- Go through the sums downwards.
- `half + 1` places.

**What to say in one breath:** "Both groups need half of the total, so an odd total is false, and otherwise I look for one group with this sum. I keep a row of possible sums, start with 0, and for each number x mark s if s minus x was possible. I go downwards, so each number is used once. Two million steps at most."
