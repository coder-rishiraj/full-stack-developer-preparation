---
problemId: nc-decode-ways
title: Decode Ways
source: neetcode
sourceUrl: https://leetcode.com/problems/decode-ways/
difficulty: medium
patterns: [1d-dp, dynamic-programming, counting, memoization, string]
relatedLessons: [a11-1d-dp, a11-memoization, a11-tabulation, a1-recursion, a14-edge-cases]
companies: []
timeToSolve: 30
---

## 1. Problem restatement

Letters were written as numbers: A is 1, B is 2, and so on up to Z, which is 26. All numbers were put together without spaces. You get the resulting string of digits `s`. Return how many different messages could have produced it. If there is none, return 0.

A number is written without leading zeros. So `6` is F, but `06` is nothing.

**Example 1** (a LeetCode example)

- Input: `s = "226"`
- Output: `3`
- Why: `2 2 6` is BBF, `22 6` is VF, and `2 26` is BZ.

**Example 2** (from the LeetCode statement)

- Input: `s = "11106"`
- Output: `2`
- Why: `1 1 10 6` is AAJF, and `11 10 6` is KJF. The split `1 11 06` is not allowed because of `06`.

**What the problem statement guarantees**

- 1 ≤ length of `s` ≤ 100.
- `s` contains only digits. It may start with zeros.
- The answer fits in a 32-bit integer.

## 2. Practice first: try it before reading on

If you have not solved this yet, stop here and try. The code is short. Most wrong solutions fail on one special digit, so spend your time on examples.

**How to practise**

1. Set a timer for 30 minutes and talk out loud.
2. Write down the answers for `"0"`, `"10"`, `"27"`, `"30"` and `"100"` before you write any code.
3. List all messages for `"1111"`. Is there a system in your list?
4. Write a first solution, and estimate its time for 100 digits.
5. Improve it, and test it with your examples from step 2.

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> Look at the last letter of a message. How many digits did it use? What is left when you remove them?

> [!HINT] Hint 2: the kind of tool you need
> The count for the whole string is made of the counts for two shorter strings. Both conditions need care: when is one digit a letter, and when are two digits a letter? Don't work out the same shorter string twice.

> [!HINT] Hint 3: almost the whole plan
> Go through the digits from left to right. For each position, keep the number of ways to decode everything up to it. Start with 0. If the current digit is not 0, add the number of ways up to the previous digit. If the previous and the current digit form a number from 10 to 26, add the number of ways up to the digit before those two. An empty string has one way.

**Check yourself before revealing the walkthrough**

- [ ] `"0"` gives 0, and `"10"` gives 1
- [ ] `"27"` gives 1, and `"26"` gives 2
- [ ] `"30"` and `"100"` give 0
- [ ] `"2101"` gives 1
- [ ] I can say why an empty string has one way, and not zero

## 3. Interview script: understand the problem (≈4 min)

**Me:** Each letter is one or two digits, and there are no spaces between them. So I have to find all ways to cut the string into numbers from 1 to 26, and count them.

**Interviewer:** Correct.

**Me:** What about a zero? No letter has the number 0.

**Interviewer:** What do you think happens with it?

**Me:** A zero can't stand alone. And it can't be the first digit of a number, because `06` isn't allowed. So it must be the second digit. The only numbers up to 26 that end in 0 are 10 and 20. That means a zero needs a 1 or a 2 directly before it. Otherwise the whole string is impossible.

**Interviewer:** And then you return 0. Good. Work through an example with a zero.

**Me:** `11106`. I write it with the possible cuts.

```text
digits      1   1   1   0   6
                    |---|          the 0 must belong to "10"
            1 | 1 | 1   0 | 6      A A J F
            1   1 | 1   0 | 6      K J F
            1 | 1   1 | 0 ...      not possible: "0" or "06" is left
```

**Me:** So the zero takes the third 1 for itself. The two ones before it are free: `1 1` or `11`. That gives 2.

**Interviewer:** Let's collect the small cases before you go on.

**Me:** I'll make a table. These are the ones where I expect mistakes.

| String | One digit at the end | Two digits at the end | Ways |
|---|---|---|---|
| `0` | 0 is no letter | there is only one digit | 0 |
| `10` | 0 is no letter | 10 is J | 1 |
| `27` | 7 is G, after `2` | 27 is too large | 1 |
| `30` | 0 is no letter | 30 is too large | 0 |
| `100` | 0 is no letter | 00 is not a number from 10 to 26 | 0 |
| `06` | 6 is F, but `0` before it has no way | 06 has a leading zero | 0 |

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| 1 ≤ length ≤ 100 | A solution with one step per digit is instant. Listing all messages is not possible: 45 ones already have more than 1.8 billion. |
| Only digits, leading zeros possible | I don't check for other characters. But the first digit may be 0, and then the answer is 0. |
| The answer fits in a 32-bit integer | I return an `int`. That is a promise about the answer only. The counts on the way can be larger. I'll come back to that. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| `06` is not F | A two-digit number must be at least 10, not only at most 26. |
| An impossible string gives 0 | No exception and no −1. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| Two messages are different if their cuts are different | Different cuts give different letters, since each number stands for one letter. So counting cuts is the same as counting messages. |
| The empty string is not an input | I use "empty: one way" only as a helper value. |

### Edge cases I will keep in mind

- A single digit: `"1"` and `"0"`.
- A zero after 1 or 2: `"10"`, `"2101"`.
- A zero after another digit: `"30"`.
- Two zeros in a row: `"100"`.
- A zero at the start: `"06"`.
- Around the upper limit: `"26"` and `"27"`.
- A long string whose counts get very large on the way: 98 ones and two zeros.

## 4. Think out loud: from first idea to best solution

> "At each point I decide: does the next letter use one digit or two? That is a recursion with at most two branches, like climbing stairs with steps of 1 and 2. The difference is that a step can be forbidden. The recursion repeats work, so I store results. Then I fill a table instead. In the end two numbers are enough. The real work is to get the two conditions right."

### Approach 1: Try one digit and two digits (too slow)

#### What I say out loud

> "waysFrom(i) is the number of ways to decode the string from index i to the end. If the digit at i is 0, there's no way, because no number starts with 0. Otherwise the next letter uses one digit, and I go on at i + 1. Or it uses two digits, if they form a number up to 26, and I go on at i + 2. I add both counts. At the end of the string there's one way: nothing more to do."

#### Intuition

Here is every call for `"11106"`. The arrows show the number that is read.

```mermaid title="All calls of waysFrom for 11106"
flowchart TD
    A["from 0 = 2"] -->|1| B["from 1 = 1"]
    A -->|11| C["from 2 = 1, again"]
    B -->|1| D["from 2 = 1"]
    B -->|11| E["from 3 = 0: starts with 0"]
    D -->|1| F["from 3 = 0: starts with 0"]
    D -->|10| G["from 4 = 1"]
    G -->|6| H["from 5 = 1: end"]
    C -->|1| I["from 3 = 0: starts with 0"]
    C -->|10| J["from 4 = 1"]
    J -->|6| K["from 5 = 1: end"]
```

Notice two things. Each box `end` is one message: the arrows on the way to it spell `1 1 10 6` and `11 10 6`. The boxes with 0 are dead ends, because of the zero at index 3. And the part below `from 2` appears twice.

#### Algorithm

1. `waysFrom(i)`: if i is the length of the string, return 1.
2. If the digit at i is `0`, return 0.
3. Set `ways = waysFrom(i + 1)`.
4. If there is a next digit and the two digits form a number up to 26, add `waysFrom(i + 2)`.
5. Return `ways`. The answer is `waysFrom(0)`.

#### Why it is correct

- **Nothing is missing:** the next letter uses one digit or two, because the largest number is 26.
- **Nothing is counted twice:** a cut after one digit and a cut after two digits are different, so the two groups do not overlap.
- **Why no check for "at least 10" is needed here:** the first digit is not 0 at this point (step 2), so two digits are always 10 or more.
- **Why the end counts 1:** the last letter of a message leaves nothing behind it. This finished message must be counted once.

#### Dry run

`"11106"`, in the order in which the calls end.

| Finished call | One digit | Two digits | Result |
|---|---|---|---|
| `waysFrom(3)` | | | 0, the digit is `0` |
| `waysFrom(4)` | `6`: 1 from the end | no next digit | 1 |
| `waysFrom(2)` | `1`: 0 from index 3 | `10`: 1 from index 4 | 1 |
| `waysFrom(3)`, second time | | | 0 |
| `waysFrom(1)` | `1`: 1 from index 2 | `11`: 0 from index 3 | 1 |
| `waysFrom(3)`, third time | | | 0 |
| `waysFrom(4)`, second time | `6`: 1 from the end | no next digit | 1 |
| `waysFrom(2)`, second time | `1`: 0 | `10`: 1 | 1 |
| `waysFrom(0)` | `1`: 1 from index 1 | `11`: 1 from index 2 | 2 |

With the two calls at the end of the string there are 11 calls. The result is 2.

#### Java code

```java title="Approach 1: try one digit and two digits (only for small inputs)"
class Solution {
    public int numDecodings(String s) {
        return waysFrom(s, 0);
    }

    /** In how many ways can the digits from index i to the end be decoded? */
    private static int waysFrom(String s, int i) {
        if (i == s.length()) return 1;                      // everything is decoded: one way
        if (s.charAt(i) == '0') return 0;                   // no number starts with 0
        int ways = waysFrom(s, i + 1);                      // the next letter uses one digit
        if (i + 1 < s.length() && twoDigits(s, i) <= 26) {
            ways += waysFrom(s, i + 2);                     // the next letter uses two digits
        }
        return ways;
    }

    private static int twoDigits(String s, int i) {
        return (s.charAt(i) - '0') * 10 + (s.charAt(i + 1) - '0');
    }
}
```

#### Time complexity

**Exponential**: O(1.62^n) for n digits. The worst case is a string of ones, where both branches are always open. Then the calls grow like the Fibonacci numbers, as on the page [[nc-climbing-stairs|Climbing Stairs]].

I counted 232 calls for 10 ones, 28,656 for 20 and 3,524,577 for 30. One might hope that the promise "the answer fits in 32 bits" saves this solution. It does not. For 28 ones followed by `00` the answer is 0, and it still makes 1,664,079 calls. With 98 ones and `00` it would be more than 10^20.

#### Space complexity

**O(n)** for the call stack, at most 101 calls deep.

#### The bridge to the next approach

> "from 2 was worked out twice in the small example, with everything below it. The result depends only on the index. There are 101 indices at most, so I store one result for each."

### Approach 2: Store the result for each start index

#### What I say out loud

> "I add an array `memo`. The question is what I use as the sign for 'not known yet'. Zero would be wrong here, because 0 is a real answer: a dead end. I take −1."

#### Intuition

The recursion stays as it is, and each index is worked out once. This is **[[a11-memoization|memoization]]**, explained from the beginning on the page [[cses-dice-combinations|Dice Combinations]].

The sign for "unknown" matters more than in other problems. In Climbing Stairs every staircase has at least one way, so 0 can mean "unknown". Here the expensive case is the one where everything ends in 0. With 0 as the sign, these results would be stored and never recognised.

#### Algorithm

1. Fill `memo` with −1.
2. `remember(i)`: return 1 at the end of the string, and 0 if the digit is `0`.
3. If `memo[i]` is not −1, return it.
4. Otherwise compute the sum as in Approach 1, store it, and return it.

#### Why it is correct

The result for index i depends only on the digits from i on, and these never change. A real result is never negative, so −1 cannot be mistaken for one.

Can a stored number be too large for an `int`? No. Each index that is asked for can be reached from the start by valid numbers. So each way to decode the rest belongs to at least one way to decode the whole string. No stored count is larger than the final answer, and that one fits.

#### Dry run

`"11106"`. A question mark stands for −1.

| Step | What happens | `memo[0..4]` after |
|---|---|---|
| 1 | go down 0, 1, 2; index 3 is `0`, returns 0 | `? ? ? ? ?` |
| 2 | index 4: `6` leads to the end, 1 | `? ? ? ? 1` |
| 3 | index 2: 0 + 1 | `? ? 1 ? 1` |
| 4 | index 1: 1 from index 2, 0 from index 3 | `? 1 1 ? 1` |
| 5 | index 0: 1 from index 1, then **`memo[2]` is read**: 1 | `2 1 1 ? 1` |

8 calls instead of 11. `memo[3]` stays unknown, because a `0` is answered before the array is used. The result is 2.

#### Java code

```java title="Approach 2: store the result for each start index"
import java.util.Arrays;

class Solution {
    private static final int UNKNOWN = -1;                  // 0 is a real result, so it cannot be the sign

    public int numDecodings(String s) {
        int[] memo = new int[s.length()];
        Arrays.fill(memo, UNKNOWN);
        return remember(s, 0, memo);
    }

    private static int remember(String s, int i, int[] memo) {
        if (i == s.length()) return 1;
        if (s.charAt(i) == '0') return 0;
        if (memo[i] != UNKNOWN) return memo[i];
        int ways = remember(s, i + 1, memo);
        if (i + 1 < s.length() && twoDigits(s, i) <= 26) {
            ways += remember(s, i + 2, memo);
        }
        memo[i] = ways;
        return ways;
    }

    private static int twoDigits(String s, int i) {
        return (s.charAt(i) - '0') * 10 + (s.charAt(i + 1) - '0');
    }
}
```

#### Time complexity

**O(n).** Each index is computed once and makes at most two calls. So there are at most 2n + 1 calls. I counted 57 calls for 28 ones and `00`, instead of 1,664,079. With 0 as the sign for "unknown" it was 1,664,079 again: the array was useless.

#### Space complexity

**O(n)** for the array and the call stack, both at most about 100 places.

#### The bridge to the next approach

> "This is a complete solution. The recursion fills the array from the back. I can turn it round and go from the front, in the order in which I read the string. Then I ask for the last letter instead of the next one. This gives a plain loop and leads to a version with constant memory."

### Approach 3: Fill a table from left to right

#### What I say out loud

> "`ways[len]` is the number of ways to decode the first `len` digits. The last letter used one digit or two. If the last digit isn't 0, it can be a letter alone, and what's before it has `ways[len - 1]` ways. If the last two digits form a number from 10 to 26, they can be a letter together, with `ways[len - 2]` ways before them. I start with 0 and add whatever is allowed."

#### Intuition

Think of the two conditions as two gates. Each gate lets a number from the left through, or blocks it.

```text
            ways[len - 2]                  ways[len - 1]
                  |                              |
        gate: last two digits          gate: last digit
        form 10 to 26?                 is not 0?
                  |                              |
                  +----------- add --------------+
                                |
                            ways[len]
```

| Last digit | Digit before it | Gate "one digit" | Gate "two digits" |
|---|---|---|---|
| 0 | 1 or 2 | closed | open |
| 0 | anything else, or none | closed | closed: `ways[len]` is 0 |
| 1 to 6 | 1 or 2 | open | open |
| 7 to 9 | 1 | open | open |
| 7 to 9 | 2 | open | closed |
| 1 to 9 | 0, or 3 to 9, or none | open | closed |

Notice the second row. It is the only one where both gates are closed. From there on everything stays 0: the next digit alone takes this 0 from the left, and a pair would start with the digit `0`, which is never allowed. So one bad zero makes the whole string impossible.

#### Algorithm

1. Make an array `ways` with n + 1 places. Set `ways[0] = 1`.
2. For `len` from 1 to n: if the last digit is not `0`, add `ways[len - 1]`.
3. If `len` is at least 2 and the last two digits form a number from 10 to 26, add `ways[len - 2]`.
4. Return `ways[n]`.

#### Why it is correct

**Invariant:** when the round for `len` begins, all entries for shorter beginnings are right.

- Each way to decode the first `len` digits has a last letter. It used one digit or two, never both. So the ways fall into two separate groups.
- If one digit alone is a letter, the group has as many members as there are ways for the digits before it. The same holds for two digits. If the gate is closed, the group is empty.
- **Why `ways[0] = 1`:** take `"12"` with the letter L. Before `12` there is nothing. This "nothing" must count as one way, or L would be lost and the result would be 1 instead of 2.
- **Why the check needs "at least 10" here:** I look at the pair from its end, so its first digit can be 0. In Approach 1 that case had been stopped before.

#### Dry run

`"11106"`.

| `len` | Last digit | Adds `ways[len - 1]` | Last two | Adds `ways[len - 2]` | `ways[0..5]` after |
|---|---|---|---|---|---|
| 0 | | | | | `1 0 0 0 0 0` |
| 1 | `1` | 1 | | | `1 1 0 0 0 0` |
| 2 | `1` | 1 | `11` | 1 | `1 1 2 0 0 0` |
| 3 | `1` | 2 | `11` | 1 | `1 1 2 3 0 0` |
| 4 | `0` | closed | `10` | 2 | `1 1 2 3 2 0` |
| 5 | `6` | 2 | `06` | closed, below 10 | `1 1 2 3 2 2` |

The result is `ways[5]` = 2. Notice how the count goes **down** at `len` = 4: of the three ways for `111`, the zero allows only those that leave the last 1 free.

#### Java code

```java title="Approach 3: fill a table from left to right"
class Solution {
    public int numDecodings(String s) {
        int n = s.length();
        int[] ways = new int[n + 1];                        // ways[len] = decodings of the first len digits
        ways[0] = 1;                                        // the empty beginning
        for (int len = 1; len <= n; len++) {
            if (s.charAt(len - 1) != '0') {                 // the last letter used one digit
                ways[len] += ways[len - 1];
            }
            if (len >= 2) {
                int pair = (s.charAt(len - 2) - '0') * 10 + (s.charAt(len - 1) - '0');
                if (pair >= 10 && pair <= 26) {             // the last letter used two digits
                    ways[len] += ways[len - 2];
                }
            }
        }
        return ways[n];
    }
}
```

#### Time complexity

**O(n)**: one round per digit, with at most two additions.

#### Space complexity

**O(n)**: n + 1 numbers.

#### The bridge to the next approach

> "Each entry reads only the two entries before it. So I can keep two numbers instead of the array. That's the same step as from the table to two numbers in Climbing Stairs."

### Approach 4: Keep only two numbers (recommended)

#### What I say out loud

> "`here` is the number of ways to decode everything up to the digit I've read last. `before` is the number for one digit less. For a new digit I start `next` at 0, add `here` if the digit isn't 0, and add `before` if the pair is from 10 to 26. Then I shift the two."

#### Intuition

It is a walk along the string with two counters. If both gates were always open, the numbers would be the Fibonacci numbers, and the page would be Climbing Stairs. Here a zero or a pair above 26 closes one of the gates.

```text
digit              1    1    1    0    6
here (ways)   1    1    2    3    2    2
              ^    ^    ^    ^    ^    ^
           empty   |    |    |    |    only "one digit" open: 2
                   |    |    |    only "two digits" open: 2 from two back
                   |    |    both open: 2 + 1
                   |    both open: 1 + 1
                   only "one digit" open (no pair yet)
```

Notice that at the zero the value 2 is taken from two places back, over the 3.

#### Algorithm

1. `here = 1` for the empty beginning, and `before = 0`.
2. For each index i: `next = 0`. If the digit is not `0`, add `here`.
3. If i is at least 1 and the digits at i − 1 and i form a number from 10 to 26, add `before`.
4. Set `before = here`, then `here = next`.
5. Return `here`.

#### Why it is correct

**Invariant:** before the round for index i, `here` is the number of ways for the first i digits, and `before` the number for the first i − 1 digits. The round uses the rule of Approach 3, and the shift restores the invariant.

The first value of `before` is never used: for i = 0 there is no pair. By the time a pair is possible, `before` has been set to 1 for the empty beginning.

**Large counts on the way:** the promise is only that the answer fits in 32 bits. For 98 ones the exact count is 218,922,995,834,555,169,026. If two zeros follow, the answer is 0. Between these points `here` overflows. This does no harm. An `int` in Java works like a clock with 2^32 hours: additions stay right, except for multiples of 2^32. My loop only adds. So the last value is the true answer, apart from a multiple of 2^32, and since the true answer fits in an `int`, both are equal.

**The 25-second version to say to the interviewer:**

> "Every decoding ends with a letter that used one digit or two. If the last digit isn't zero, it can stand alone, and I add the count for one digit less. If the last two digits form a number from 10 to 26, I add the count for two digits less. The two groups don't overlap. The empty string counts as one way. I keep the last two counts, so it's linear time and constant space."

#### Dry run

`"11106"`.

| i | Digit | Digit alone: adds `here` | Pair: adds `before` | `next` | `before`, `here` after |
|---|---|---|---|---|---|
| start | | | | | 0, 1 |
| 0 | `1` | 1 | no pair yet | 1 | 1, 1 |
| 1 | `1` | 1 | `11`: 1 | 2 | 1, 2 |
| 2 | `1` | 2 | `11`: 1 | 3 | 2, 3 |
| 3 | `0` | not allowed | `10`: 2 | 2 | 3, 2 |
| 4 | `6` | 2 | `06`: not allowed | 2 | 2, 2 |

It returns `here` = 2.

#### Java code

```java title="Approach 4: keep only two numbers (recommended)"
class Solution {
    public int numDecodings(String s) {
        int before = 0;                                     // ways for one digit less than "here"
        int here = 1;                                       // ways for the digits read so far; empty: 1
        for (int i = 0; i < s.length(); i++) {
            int next = 0;
            if (s.charAt(i) != '0') next += here;           // this digit is a letter of its own
            if (i >= 1) {
                int pair = (s.charAt(i - 1) - '0') * 10 + (s.charAt(i) - '0');
                if (pair >= 10 && pair <= 26) next += before;   // it is the second digit of a letter
            }
            before = here;
            here = next;
        }
        return here;
    }
}
```

#### Time complexity

**O(n)**: at most 100 rounds with a few steps each. This is optimal in the worst case. A single digit can turn the answer into 0, so a correct program essentially has to look at every digit.

#### Space complexity

**O(1)**: a few numbers, whatever the length is.

## 5. Comparison table

n = the number of digits. No approach depends on chance.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Try one digit and two digits | O(1.62^n) | O(1.62^n) | O(n) call stack |
| 2. Store the result for each start | O(n) | O(n) | O(n) |
| 3. Fill a table from left to right | O(n) | O(n) | O(n) |
| 4. Keep only two numbers | O(n) | O(n) | O(1) |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. One digit or two | Handles zeros with one short line | 3.5 million calls for 30 ones | To explain the rule |
| 2. Store results | Small change; stored counts never overflow | Needs −1 as the sign, recursion | If you think best from the front of the string |
| 3. Table | Easy to print and check against a table on paper | Array that is not needed at the end | When you want to see all values, or to rebuild messages |
| 4. Two numbers | Shortest and constant space | The shift must be in the right order | The answer |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 4, or Approach 3 first and then the step to two numbers. Nobody will mind the array for 100 digits. Correct zeros are worth much more than saved memory.

**Is it optimal?** Yes, O(n) time and O(1) space. Fewer than n digits are not enough in the worst case.

**When another one is better in practice:** the table, if you need more than the count. With it you can list messages, or pick one at random.

**Where to stop:** when the six small cases from section 3 give the right results. There is nothing faster to look for.

## 7. Interview script: code it and test it

### What I say while coding

> "`here` starts at 1, for the empty beginning. `before` starts at 0, but it's not read before it gets a real value."

> "I start `next` at 0 and only add what is allowed. If nothing is allowed, it stays 0. So I need no special branch for a bad zero."

> "I compare with the character `'0'`, not with the number 0. That's an easy slip in Java, and the compiler accepts both."

> "For the pair I check both ends: at least 10 and at most 26. The lower end rejects `06`."

> "These are two separate `if`s, not `if` and `else`. For a digit like the last one in `26` both apply."

### Testing out loud

**A normal case, `"226"`:** `here` goes 1, then 1 for `2`, then 1 + 1 = 2 for `22`, then 2 + 1 = 3 for `226`. It returns 3. Correct.

**`"1"`:** one round, the digit is a letter. It returns 1. Correct.

**`"0"`:** the digit alone is not allowed, and there is no pair. `next` stays 0. It returns 0. Correct.

**`"10"`:** after `1`: `here` = 1. The `0` alone is not allowed. The pair 10 adds `before` = 1. It returns 1. Correct.

**`"2101"`:** `here` goes 1, 2, 1, 1. At the zero only the pair `10` is allowed, and it takes the 1 from two places back. The last pair `01` is below 10. It returns 1, for `2 10 1`. Correct.

**`"30"`:** the `0` alone is not allowed, and 30 is above 26. It returns 0. Correct.

**`"100"`:** `here` goes 1, 1, 0. The last pair is `00`, below 10. It returns 0. Correct.

**`"06"`:** after the `0`, `here` is 0. The `6` alone adds this 0. The pair `06` is below 10. It returns 0. Correct.

**`"26"` and `"27"`:** 26 adds 1 + 1 = 2. For 27 the pair is not allowed, so it is 1. Correct.

**98 ones and `00`:** `here` overflows on the way. The first zero takes the value from two back, and the second zero finds the pair `00` and sets `here` to 0. It returns 0. Correct.

My tests compare all strings with up to 5 digits with a program that tries every set of cuts. Longer strings, also those that overflow on the way, are compared with exact arithmetic.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 4 min | The role of zero, `06`, return 0 if impossible |
| Small cases | 4 min | The table with `0`, `10`, `27`, `30`, `100`, `06` |
| Recursion and its cost | 5 min | One digit or two, repeated starts |
| Table | 6 min | Meaning of an entry, two gates, empty string |
| Two numbers and code | 6 min | Two `if`s and the shift |
| Test | 7 min | All small cases from the table |
| Challenges and follow-ups | 10 min | Zeros, base case, overflow, wildcard |
| Reserve | 3 min | |

**Where the time should go:** into the small cases. Most failed attempts at this problem have the right recurrence and a wrong zero.

**If you get stuck:**

1. Forget zeros for a moment and solve strings with digits 1 and 2 only. That is Climbing Stairs.
2. Then add the two conditions, one after the other, and test each with a case from the table.
3. If your code has many special branches for zeros, start again with `next = 0` and add only what is allowed.

## 9. Interviewer challenges

### About zeros and the base case

#### Why does an empty string have one decoding? That sounds strange.

**What they are testing:** whether the base case has a reason.

**How to reason:** take the shortest string with a two-digit letter, and see what the rule needs.

**What I say:** "The empty string stands for the part before the first letter. In `12`, the letter L uses both digits, and there's nothing before it. That is one possible beginning, so it counts 1. With 0 instead, no first letter could ever be counted, and the program would return 0 for every string."

**Nuance:** it does not mean that an empty input should give 1. The statement excludes an empty input. If it were allowed, I would ask what to return.

#### Can a string with only valid neighbours still have zero decodings?

**What they are testing:** whether you understand how far a zero reaches.

**How to reason:** which digits does a zero force? What happens if two zeros want the same digit, or if the digit before is too large?

**What I say:** "The answer is 0 exactly when some zero has no 1 or 2 directly before it. That covers a zero at the start, `30`, and `00`. If every zero has such a partner, I can cut the pairs `10` and `20` out and read every other digit alone. Then there's at least one way. Two zeros never share a partner, because each one uses the digit directly before it."

**Nuance:** this gives a quick test for "possible or not", but not the count. For the count, a partner that belongs to a zero is no longer free, as in `2101`, where `21` would leave `01`.

### About the numbers

#### The answer fits in 32 bits. Does that mean your variables do too?

**What they are testing:** whether you distinguish the answer from the values on the way.

**How to reason:** build a string with many ways that is killed at the end.

**What I say:** "No. 98 ones followed by two zeros have the answer 0, but the count for the 98 ones is about 2.2 · 10^20. That's even more than a `long` can hold. My `int` wraps round. I only add, never compare or divide these numbers, so the final value is right modulo 2^32. The true answer is between 0 and 2^31 − 1, so it's the same number."

**Nuance:** the argument breaks as soon as a count is used in a comparison. In the recursion with stored results the problem does not come up, because there each stored count is at most the final answer. [[nc-combination-sum-iv|Combination Sum IV]] has the same question about large values on the way.

#### Isn't this Climbing Stairs?

**What they are testing:** whether you see both the common part and the difference.

**How to reason:** one digit is a step of 1, two digits are a step of 2. Which steps are allowed?

**What I say:** "It's the same skeleton: the count for a place is the sum of the two counts before it. The difference is that each step has a condition that depends on the digits. For a string of ones all steps are allowed, and the answers are the same: 10 ones give 89, like 10 stairs. With zeros a step can be forbidden, and then a count can go down or become 0. That never happens on the stairs."

**Nuance:** because of the conditions there is no closed formula and no matrix power for a general string. Each digit has to be read.

## 10. Follow-up questions the interviewer might ask

**"The string may contain `*`, which stands for any digit from 1 to 9."**
Keep the same two numbers. Multiply each by the number of possibilities: `*` alone has 9, `1*` has 9, `2*` has 6, `*0` has 2, `*6` has 2, `*7` has 1, and `**` has 15. The counts get large, so a modulus is needed, with `long` for the products. O(n) time, O(1) space.

**"Print all messages."**
Use the recursion and carry the letters along. Skip a start whose stored count is 0, so that no work goes into dead ends. The time is O(n) per message plus O(n) for the counts, and the number of messages can be exponential. O(n) extra space without the output.

**"What if the alphabet has k letters, with numbers up to 1000?"**
Then a letter has up to 4 digits. Add up to 4 earlier counts, each with the check "no leading zero and at most k". O(n · d) time for d digits per number, and O(d) space.

**"Return the count modulo 10^9 + 7."**
Reduce after each addition. Two values below the modulus add up to less than 2^31, so an `int` is enough. Without the promise about 32 bits, this or `BigInteger` is necessary. O(n) time.

**"Digits are appended one at a time, and I want the count after each."**
The loop already does this. `before`, `here` and the last digit are the whole memory. O(1) time and space per new digit.

**"Only tell me whether a decoding exists."**
Check that each `0` has a `1` or a `2` directly before it. O(n) time, O(1) space.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Treating 0 as a letter.** If the check for `0` is missing, `"10"` gives `2` and `"11106"` gives `5` (both verified).
- **Checking only "at most 26".** In the loop version `06` then counts as 6. `"06"` gives `1`, and `"11106"` gives `5` (both verified).
- **Expecting the counts to grow.** For `11106` they are 1, 2, 3, 2, 2. A zero makes them smaller.
- **Returning early at every zero.** A zero after 1 or 2 is fine: `"10"` has one decoding.

### Implementation mistakes

> [!MISTAKE] Using 0 as "not computed yet"
> 0 is a real result here. With `if (memo[i] != 0) return memo[i];` all answers are still right, so tests on small strings pass. But a string of 28 ones and `00` needs 1,664,079 calls instead of 57 (counted). For 100 digits the program would not finish.

- **Writing `pair < 26`.** `"226"` gives `2` instead of `3`, since Z is lost (verified).
- **Starting with `ways[0] = 0`.** Every string gives `0` (verified for `"226"` and `"12"`).
- **Comparing with `0` instead of `'0'`.** The character `'0'` has the code 48. The check `s.charAt(i) != 0` is always true, which is the same as no check at all.
- **`else if` for the pair.** Then `"26"` gives `1`, because the two options are not alternatives.
- **Reading the pair at index 0.** `s.charAt(-1)` throws a `StringIndexOutOfBoundsException`. The test `i >= 1` prevents it.

## 12. Pattern recognition

**The pattern:** counting with one-dimensional dynamic programming, where a step is allowed only under a condition. Split all solutions by their last piece, and add the groups that are allowed. See [[a11-1d-dp|1D Dynamic Programming]].

**Signals in the problem statement:**

- "Return the number of ways to decode", split or read a string.
- Each piece has a small, limited length.
- Whether a piece is valid depends only on the piece itself.
- "Return 0 if it is impossible": the zero comes out by itself when nothing is added.

**Related problems in this list:**

- [[nc-climbing-stairs|Climbing Stairs]]: the same sum of two counts without conditions.
- [[nc-word-break|Word Break]]: the pieces are words from a list, and the question is yes or no.
- [[cses-word-combinations|Word Combinations]]: counting ways, with words as pieces.
- [[nc-combination-sum-iv|Combination Sum IV]]: counting ordered sums, also with large values on the way.
- [[cses-dice-combinations|Dice Combinations]]: six previous counts instead of two.

**Takeaway:** start each count at 0 and add only what is allowed. Then impossible cases need no code of their own.

## 13. 60-second revision card

**Key insight:** the last letter used one digit (not 0) or two digits (10 to 26). Add the counts of what is before it.

**Invariant:** `here` is the number of ways for the digits read so far, `before` the number for one digit less.

**Complexity:** O(n) time, O(1) space.

**Code skeleton:**

```java fragment="public int numDecodings(String s)" title="Decode Ways"
int before = 0, here = 1;
for (int i = 0; i < s.length(); i++) {
    int next = 0;
    if (s.charAt(i) != '0') next += here;
    if (i >= 1) {
        int pair = (s.charAt(i - 1) - '0') * 10 + (s.charAt(i) - '0');
        if (pair >= 10 && pair <= 26) next += before;
    }
    before = here;
    here = next;
}
return here;
```

**Main traps:**

- A single `0` is not a letter.
- The pair needs both limits, 10 and 26.
- The empty beginning counts 1.
- In a recursion with stored results, 0 cannot mean "unknown".

**What to say in one breath:** "A decoding ends with one digit or with two. If the last digit isn't zero, I add the count for one digit less. If the last two form 10 to 26, I add the count for two digits less. I start with one way for the empty string and keep only two counts."
