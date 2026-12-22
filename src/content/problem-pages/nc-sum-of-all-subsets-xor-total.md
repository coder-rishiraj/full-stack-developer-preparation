---
problemId: nc-sum-of-all-subsets-xor-total
title: Sum of All Subsets XOR Total
source: neetcode
sourceUrl: https://leetcode.com/problems/sum-of-all-subsets-xor-total/
difficulty: easy
patterns: [backtracking, bit-manipulation, mathematics]
relatedLessons: [a9-subsets, a13-bitmasking, a13-and-or-xor, a13-xor-tricks, a1-recursion]
companies: []
timeToSolve: 20
---

## 1. Problem restatement

The XOR total of a list of numbers is what you get when you combine all of them with bitwise XOR. For an empty list it is 0. You get an array `nums`. Form every subset of its elements, compute the XOR total of each subset, and return the sum of all these totals.

A subset is formed by leaving out some elements, maybe none and maybe all. If the array contains equal numbers, subsets that look the same are counted separately, because they use different positions.

**Example 1**

- Input: `nums = [1, 3]`
- Output: `6`
- Why: the subsets are `[]`, `[1]`, `[3]` and `[1, 3]`. Their totals are 0, 1, 3 and 1 XOR 3 = 2. Together 0 + 1 + 3 + 2 = 6.

**Example 2**

- Input: `nums = [5, 1, 6]`
- Output: `28`
- Why: the eight subsets have the totals 0, 5, 1, 6, 4, 3, 7 and 2, and these add up to 28.

**Example 3**

- Input: `nums = [3, 4, 5, 6, 7, 8]`
- Output: `480`
- Why: this is the sum over all 64 subsets.

**What the problem statement guarantees**

- 1 ≤ nums.length ≤ 12.
- 1 ≤ nums[i] ≤ 20.
- Subsets with the same elements are counted as often as they occur.

## 2. Practice first: try it before reading on

If you have not solved this yet, stop here and try it. A direct solution is enough for the limits. There is also a solution with one short loop, and finding the reason for it is worth more than the code. Everything below this section stays hidden until you ask for it.

**How to practise**

1. Set a timer for 20 minutes and talk out loud.
2. List all subsets of `[5, 1, 6]` on paper with their XOR totals. How many are there?
3. Write a program that visits every subset. How many steps does it need for 12 elements?
4. Write the eight totals in binary, one below the other. Count the ones in each column.
5. Explain what you see in the counts.

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> For each element there are two possibilities: it is in the subset or not. With at most 12 elements you can afford to look at every combination.

> [!HINT] Hint 2: the kind of tool you need
> Go through the elements one by one with a recursive function. It carries the XOR of the chosen elements. For the faster way, look at a single bit. In how many of the subsets does the XOR total have a 1 there?

> [!HINT] Hint 3: almost the whole plan
> If at least one element has a certain bit, exactly half of all subsets have this bit in their XOR total. If no element has it, no subset has it. So the answer is the OR of all elements, times 2^(n − 1).

**Check yourself before revealing the walkthrough**

- [ ] My method returns 6 for `[1, 3]`, 28 for `[5, 1, 6]` and 480 for `[3, 4, 5, 6, 7, 8]`
- [ ] It returns 4 for `[2, 2]`
- [ ] It returns 3 for `[3]`
- [ ] I can say how many subsets there are for 12 elements

## 3. Interview script: understand the problem (≈3 min)

**Me:** For each subset I compute the XOR of its elements, and then I add up these results with normal addition. So XOR inside a subset, plus between the subsets?

**Interviewer:** Exactly.

**Me:** Does the empty subset count?

**Interviewer:** Yes, with 0. So it changes nothing.

**Me:** What about equal numbers? For `[2, 2]`, do I have the subset `[2]` once or twice?

**Interviewer:** Twice. Count by position.

**Me:** Good, so there are always 2^n subsets, and I never have to look for equal ones. For `[2, 2]` the totals are 0, 2, 2 and 2 XOR 2 = 0. The answer is 4. How long is the array?

**Interviewer:** At most 12 elements, with values up to 20.

**Me:** 2^12 is 4096 subsets. That's little. I can visit them all.

**Interviewer:** Fine. Later I'd like to know whether you can avoid that.

**Me:** Let me do `[1, 3]` by hand first, in binary.

```text
subset     XOR total
[]         0 0         0
[1]        0 1         1
[3]        1 1         3
[1, 3]     1 0         2      01 ^ 11 = 10
                      ---
                       6
```

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| 1 ≤ nums.length ≤ 12 | At most 4096 subsets. Visiting each one is fine. |
| 1 ≤ nums[i] ≤ 20 | All values fit into 5 bits, so every XOR total is at most 31. |
| Equal subsets are counted separately | I choose positions, not values. No removal of duplicates. |
| The empty subset has total 0 | It never changes the sum. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| XOR inside a subset, addition between subsets | Two different operations that I must not mix. |
| A solution without visiting all subsets is wanted later | I look for a pattern per bit. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| The answer fits in an `int` | At most 4096 subsets with a total of at most 31 each: below 130,000. |
| The array is not changed | I only read it. |

### Edge cases I will keep in mind

- One element: `[3]`. The answer is the element itself.
- Two equal elements: `[2, 2]`.
- All elements equal: `[4, 4, 4]`.
- Twelve elements, the largest case.

## 4. Think out loud: from first idea to best solution

> "There are 2^n subsets. I can number them and compute each total from the start. Then I notice that many subsets share elements, so I build them step by step and carry the XOR along. At the end I look at single bits, to find the sum without visiting the subsets."

### Approach 1: Number all subsets and compute each total

#### What I say out loud

> "A subset is a yes or no for each element. That is a binary number with n digits. So I count from 0 to 2^n − 1, and each number tells me which elements to take. For each one I go through the array and combine the chosen elements. That's 4096 times 12 steps at most."

#### Intuition

Write one binary digit per element: 1 means "in the subset". Such a number is called a **bitmask**; see [[a13-bitmasking|bitmasks]]. Counting through all numbers with n digits gives every combination of yes and no once.

```text
mask      6   1   5        nums = [5, 1, 6], bit 0 belongs to nums[0]
          -----------
5   =     1   0   1        the subset {5, 6}
6   =     1   1   0        the subset {1, 6}
```

#### Algorithm

1. `sum = 0`.
2. For each `mask` from 0 to 2^n − 1:
   - `xor = 0`. For each i, if bit i of `mask` is 1, do `xor ^= nums[i]`.
   - Add `xor` to `sum`.
3. Return `sum`.

#### Why it is correct

Every subset of positions belongs to exactly one number from 0 to 2^n − 1, and every such number to one subset. So each subset is counted once, also when values are equal. The inner loop computes the XOR total by its definition.

#### Dry run

`[5, 1, 6]`:

| mask | In binary | Subset | XOR total | sum after |
|---|---|---|---|---|
| 0 | `000` | none | 0 | 0 |
| 1 | `001` | 5 | 5 | 5 |
| 2 | `010` | 1 | 1 | 6 |
| 3 | `011` | 5, 1 | 4 | 10 |
| 4 | `100` | 6 | 6 | 16 |
| 5 | `101` | 5, 6 | 3 | 19 |
| 6 | `110` | 1, 6 | 7 | 26 |
| 7 | `111` | 5, 1, 6 | 2 | 28 |

#### Java code

```java title="Approach 1: one bitmask per subset (O(n · 2^n))"
class Solution {
    public int subsetXORSum(int[] nums) {
        int n = nums.length;
        int sum = 0;
        for (int mask = 0; mask < (1 << n); mask++) {
            int xor = 0;
            for (int i = 0; i < n; i++) {
                if ((mask & (1 << i)) != 0) xor ^= nums[i];   // bit i: element i is chosen
            }
            sum += xor;
        }
        return sum;
    }
}
```

#### Time complexity

**O(n · 2^n)**, where n is the number of elements: 2^n masks with n checks each. For n = 12 that is 4096 · 12 = 49,152 checks, which takes no noticeable time.

#### Space complexity

**O(1)**: a few variables. No subset is stored.

#### The bridge to the next approach

> "For the masks 3 and 7, I compute 5 XOR 1 twice, and then add 6 in one case. In general, two subsets that agree on the first elements repeat the same work. If I decide the elements one after another, I can compute the common part once and continue from there in both directions."

### Approach 2: Decide element by element and carry the XOR

#### What I say out loud

> "I write a recursive function. It gets the position and the XOR of the elements chosen so far. For each element there are two branches: take it, or skip it. At the end of the array, the XOR is the total of one subset, and I return it. Each call adds the results of its two branches."

#### Intuition

A function that calls itself is called **recursive**. Here one call promises: "I return the sum of the XOR totals of all subsets that agree with the choices made so far." The call may trust that its two calls for the next position keep the same promise, because they have one element less to decide.

This is the search from [[nc-subsets|Subsets]], but it carries one number instead of a list. The lesson [[a9-subsets|on subsets]] explains the two branches.

The calls for `[5, 1, 6]`. Each line shows the XOR so far and the value the call returns:

```text
start: xor 0, returns 28
|-- take 5: xor 5, returns 14
|   |-- take 1: xor 4, returns 6
|   |   |-- take 6: xor 2, end: 2
|   |   `-- skip 6: xor 4, end: 4
|   `-- skip 1: xor 5, returns 8
|       |-- take 6: xor 3, end: 3
|       `-- skip 6: xor 5, end: 5
`-- skip 5: xor 0, returns 14
    |-- take 1: xor 1, returns 8
    |   |-- take 6: xor 7, end: 7
    |   `-- skip 6: xor 1, end: 1
    `-- skip 1: xor 0, returns 6
        |-- take 6: xor 6, end: 6
        `-- skip 6: xor 0, end: 0
```

Notice the eight ends on the right. They are the eight totals from Approach 1. The value 5 XOR 1 = 4 is computed once and used by both ends below it.

#### Algorithm

`total(i, xor)`:

1. If i is the length of the array, return `xor`.
2. Return `total(i + 1, xor ^ nums[i])` plus `total(i + 1, xor)`.

The answer is `total(0, 0)`.

#### Why it is correct

- **Every subset once:** each path from the start to an end is a different sequence of "take" and "skip". There are 2^n such sequences, one per subset.
- **The right value:** at the end of a path, `xor` contains exactly the elements that were taken.
- **The right sum:** a call returns the sum over all ends below it. For an end this is the total itself. For other calls it is the sum of two groups that have no subset in common and miss none: subsets with element i, and subsets without it.

#### Dry run

`[5, 1, 6]`, the first calls in the order in which they run:

| Call | i | xor | What happens |
|---|---|---|---|
| 1 | 0 | 0 | take 5: call 2 |
| 2 | 1 | 5 | take 1: call 3 |
| 3 | 2 | 4 | take 6: call 4 |
| 4 | 3 | 2 | end, returns 2 |
| 5 | 3 | 4 | call 3 skips 6. Its own `xor` is still 4. Returns 4 |
| 3 again | 2 | 4 | returns 2 + 4 = 6 to call 2 |
| 6 | 2 | 5 | call 2 skips 1. Its own `xor` is still 5 |

Where is the undo step of this search? In the rows for call 5 and call 6. Taking an element created a new value for the next call and left the caller's `xor` as it was. So going back needs no code. With one shared variable for all calls, `xor ^= nums[i]` would have to be repeated after the branch, because XOR undoes itself.

#### Java code

```java title="Approach 2: take or skip, carrying the XOR (O(2^n))"
class Solution {
    public int subsetXORSum(int[] nums) {
        return total(nums, 0, 0);
    }

    /** Sum of the XOR totals of all subsets whose choices before position i gave this xor. */
    private static int total(int[] nums, int i, int xor) {
        if (i == nums.length) return xor;
        int taken = total(nums, i + 1, xor ^ nums[i]);
        int skipped = total(nums, i + 1, xor);
        return taken + skipped;
    }
}
```

#### Time complexity

**O(2^n)**. There are 2^i calls at position i, together 2^(n+1) − 1, and each does constant work. For three elements that is 15 calls. For n = 12 I counted 8191. Compared with Approach 1 the factor n is gone.

#### Space complexity

**O(n)** for the recursion: at most n + 1 calls wait at the same time, so 13 for the largest input.

#### The bridge to the next approach

> "I still visit all 2^n subsets. If I want to avoid that, I must know the sum without knowing the single totals. The totals look random: 0, 5, 1, 4, 6, 3, 7, 2. But XOR works on each bit alone, and a sum can also be split into bits. So I count for each column how many totals have a 1 there."

```text
column:       4  2  1
              -------
0             0  0  0
5             1  0  1
1             0  0  1
4             1  0  0
6             1  1  0
3             0  1  1
7             1  1  1
2             0  1  0
              -------
ones          4  4  4        out of 8 totals
```

> "Every column has exactly four ones, half of the eight. That can't be chance. If it's always half, the answer needs no search."

### Approach 3: OR of all elements, times 2^(n − 1) (recommended)

#### What I say out loud

> "I look at one bit. If no element has it, no XOR total has it. If at least one element has it, then exactly half of the subsets have it in their total. Half of 2^n is 2^(n−1). The bits that appear in at least one element are the OR of all elements. So the answer is the OR times 2^(n−1)."

#### Intuition

Why exactly half? Take a bit and one element that has it, for example the bit worth 4 and the element 5. Put the subsets into pairs: one without 5, and the same one with 5.

```text
bit worth 4, element 5 = 101

without 5              with 5                 bit worth 4 in the totals
{}       000           {5}        101         0  and  1
{1}      001           {5, 1}     100         0  and  1
{6}      110           {5, 6}     011         1  and  0
{1, 6}   111           {5, 1, 6}  010         1  and  0
```

Notice the last column. Adding 5 flips the bit, always. So in each pair exactly one of the two totals has the bit. There are 2^(n−1) pairs, so 2^(n−1) totals have it.

Each of them adds the worth of the bit to the sum. So a bit worth w that occurs in some element adds w · 2^(n−1).

#### Algorithm

1. `or = 0`. For each x: `or |= x`.
2. Return `or · 2^(n − 1)`, written as `or << (n - 1)`.

#### Why it is correct

Look at each bit alone. Its worth is w = 1, 2, 4 and so on.

- **No element has the bit.** Then every XOR total has a 0 there. The bit adds nothing. In the OR it is 0 as well.
- **Some element e has the bit.** Pair each subset without e with the subset that also contains e. Every subset is in exactly one pair. The two totals of a pair differ by one XOR with e, and e has a 1 at this place, so the bit is different in the two. Exactly one of them has it. So 2^(n−1) totals have the bit, and together they add w · 2^(n−1).

The answer is the sum over all bits that occur in some element: (sum of these w) · 2^(n−1). The sum of these w is the OR of all elements.

It does not matter how many elements have the bit. One is enough for the pairing, and equal elements cause no problem, because the pairs are made of positions.

**The 25-second version:** "Take a bit that some element has. Pair up the subsets that differ only in this element. Adding the element flips the bit, so exactly one subset of each pair has it. That's half of all subsets, for each such bit. So I add up the bits that occur, which is the OR, and multiply by 2^(n−1)."

#### Dry run

`[5, 1, 6]`:

| x | In binary | or before | or after |
|---|---|---|---|
| 5 | `101` | `000` | `101` (5) |
| 1 | `001` | `101` | `101` (5), nothing new |
| 6 | `110` | `101` | `111` (7) |

n − 1 = 2, so the result is 7 · 4 = 28. In the table of columns above, each of the three columns has 4 ones: 4 · 4 + 4 · 2 + 4 · 1 = 28.

#### Java code

```java title="Approach 3: OR times 2^(n-1) (O(n))"
class Solution {
    public int subsetXORSum(int[] nums) {
        int or = 0;
        for (int x : nums) {
            or |= x;                        // collect every bit that occurs
        }
        return or << (nums.length - 1);     // each of these bits is in half of the 2^n totals
    }
}
```

#### Time complexity

**O(n)**: one OR per element, so 12 steps in the largest case, instead of 8191 calls.

#### Space complexity

**O(1)**: one variable. For the given limits the largest possible answer is 31 · 2^11 = 63,488, far inside an `int`.

## 5. Comparison table

n is the number of elements.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. One bitmask per subset | O(n · 2^n) | O(n · 2^n) | O(1) |
| 2. Take or skip with recursion | O(2^n) | O(2^n) | O(n) for the recursion |
| 3. OR times 2^(n − 1) | O(n) | O(n) | O(1) |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Bitmasks | No recursion, follows the statement | Computes shared parts again | As a first version, or as a checker |
| 2. Recursion | No repeated work, easy to adapt to other questions | Still visits all subsets | If the question is not linear per bit, such as "how many totals are above 10" |
| 3. OR formula | Linear, two lines | Needs the proof | After the proof, the answer to give |

## 6. Which solution to give, and when to stop optimizing

**The solution I recommend:** first Approach 2 as working code, then Approach 3 with its reason. The limit of 12 elements tells me that visiting all subsets is accepted. The formula shows that I can go further.

If I cannot prove the formula, I stay with Approach 2. A correct search is worth more than a formula I only guess.

**Is it optimal?** Approach 3 is. In the worst case one unread element can bring a new bit, so a correct method has to read essentially all elements. O(n) cannot be improved.

**When another is better in practice:** for a sum over all subsets the formula wins always. For questions about single subsets, such as the largest total up to a limit, it does not help.

**Where to stop:** at the formula. After it, spend the time on the proof and on variants with AND and OR.

## 7. Interview script: code it and test it

### What I say while coding

> "`or` starts at 0 and collects the bits of all elements."

> "The factor is 2 to the power n − 1. As a shift: `or << (nums.length - 1)`. The array has at least one element, so the shift is not negative."

### Testing out loud

**Example 2 (normal case):** traced in section 4. OR is 7, times 4 is 28.

**Example 1:** `[1, 3]`: `01 | 11` = `11`, which is 3. Times 2 is 6.

**Example 3:** `[3, 4, 5, 6, 7, 8]`: 3 | 4 is 7. 5, 6 and 7 bring nothing new. 8 brings the bit worth 8, so OR is 15. Times 2^5 = 32 is 480.

**One element:** `[3]`: OR is 3, times 2^0 = 1. It returns 3. The two subsets have the totals 0 and 3.

**Two equal elements:** `[2, 2]`: OR is 2, times 2. It returns 4, the same as by hand in section 3.

**All equal:** `[4, 4, 4]`: OR is 4, times 4. It returns 16. Check: subsets with one or with three elements have the total 4. There are 3 + 1 = 4 of them, and 4 · 4 = 16.

**Twelve elements:** `[16, 15, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1]`: OR is 31, times 2^11 = 2048. It returns 63,488. My tests compare this with a list of all 4096 totals.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 3 min | Empty subset, equal numbers, XOR inside and plus between |
| Search | 8 min | Take or skip, code, number of calls |
| Look for a pattern | 8 min | Totals in binary, ones per column |
| Prove it | 6 min | Pairs of subsets with and without one element |
| Code and test | 4 min | Two lines, three examples |
| Follow-ups | 11 min | AND, OR, subarrays |
| Reserve | 5 min | |

Write the search first, even if you know the formula. It gives you numbers to check the formula with.

**When stuck on the search:** draw the tree for two elements. Every level is one question: take it or not?

**When stuck on the formula:** look at a single bit, and at an array with one element, then two. Count how many totals have the bit: 1 of 2, then 2 of 4.

**If you see "half" and cannot explain it:** say so. Then ask what changes in the total when you add one certain element. This leads to the pairs.

## 9. Interviewer challenges

### About the idea

#### Prove that exactly half of the subsets have the bit.

**What they are testing:** whether the formula is understood or remembered.

**How to reason:** find a rule that pairs subsets with the bit and subsets without it.

**What I say:** "I pick one element that has the bit. Each subset without this element gets a partner: the same subset plus the element. Adding it flips the bit in the total. So one of the two has it and the other one doesn't. All subsets are in such pairs, so it's exactly half."

**Nuance:** the proof needs only one element with the bit. If there is none, the pairing fails, and the count is 0 and not half.

#### Why OR and not XOR of all elements?

**What they are testing:** the difference between "occurs" and "occurs an odd number of times".

**How to reason:** test an array in which a bit occurs twice.

**What I say:** "The question for each bit is: does any element have it? That's OR. XOR would ask whether an odd number of elements have it. For `[1, 3]` the last bit occurs twice. XOR of all is 2, times 2 is 4, but the answer is 6."

**Nuance:** for `[4, 4, 4]` both give 16, because the bit occurs three times. A single test is not enough to separate them.

#### The limit is only 12. Why look for a better solution?

**What they are testing:** whether you can read constraints and still see more.

**How to reason:** say what the limit means, and what the better solution gives.

**What I say:** "The limit says that a search over 4096 subsets is accepted, and I would hand that in. With 40 elements it would be 10^12 subsets, and the search is hopeless. The formula needs 40 steps then. Only the number type must be larger."

**Nuance:** a small limit such as 12 or 20 is often a sign that a search over all subsets is expected. It does not say that nothing better exists.

### About the code

#### Could you use one shared variable for the XOR in the recursion?

**What they are testing:** the undo step of backtracking.

**How to reason:** ask what the variable holds when the first branch returns.

**What I say:** "Yes, but then I have to undo it: `xor ^= nums[i]` before the first call, and the same line again after it. XOR undoes itself, so the second one restores the old value. As a parameter, each call has its own copy, and nothing can be forgotten."

**Nuance:** this bug is hard to see here. Without the undo, my test version returned the right answers 6, 28 and 480 for all three examples of the statement. For `[3]` it returned 6 instead of 3.

## 10. Follow-up questions the interviewer might ask

**"The sum of the OR of every subset."**
For each bit, count the c elements that have it. The OR has the bit unless none of them is chosen: 2^n − 2^(n−c) subsets. Multiply by the worth and add up. O(n · B) time for B bits, O(1) space. I checked it against all subsets for 3,000 random arrays.

**"The sum of the AND of every non-empty subset."**
A subset has the bit in its AND only if all its elements have it. So choose any non-empty group of the c elements with the bit: 2^c − 1 subsets. O(n · B) time. Checked in the same way.

**"The same sum for subarrays, that is, connected parts only."**
The formula does not hold, because there is no free choice for each element. Work per bit with prefix XORs: the bit is set in a subarray if the prefixes at its two ends differ in it. Count the prefixes with 0 and with 1 while going through the array. O(n · B) time, O(1) space. Checked in the same way.

**"n is up to 10^5, and the answer is wanted modulo 10^9 + 7."**
Compute the OR as before, and 2^(n−1) with repeated doubling modulo 10^9 + 7, or with fast powers as in [[nc-pow-x-n|Pow(x, n)]]. O(n) time.

**"What is the largest XOR total of a subset?"**
The bits are no longer independent: a subset that is good for one bit may be bad for another. This needs a reduced set of numbers, a so-called XOR basis: O(n · B) time. See [[cses-maximum-xor-subset|Maximum Xor Subset]].

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Removing duplicate subsets.** `[2, 2]` must give 4. With equal subsets counted once, only `[]`, `[2]` and `[2, 2]` are left, and the sum is 2.
- **Using the sum of the elements.** 2^(n−1) times the sum gives 8 for `[1, 3]` (verified). That is the answer for normal sums of subsets. XOR loses bits that occur twice.
- **Using the XOR of all elements.** It gives 4 for `[1, 3]` and 8 for `[5, 1, 6]` (verified).
- **Trusting the formula because the examples fit.** The pairing argument is short. Learn it together with the formula.

### Implementation mistakes

> [!MISTAKE] A shared XOR variable without undo
> With a field that is changed before the first call and never restored, `[1, 3]`, `[5, 1, 6]` and `[3, 4, 5, 6, 7, 8]` still give the right results. `[3]` gives 6 instead of 3, and `[11, 10]` gives 24 instead of 22 (verified). Test with one element.

- **OR inside the subset.** `xor |= nums[i]` gives 7 for `[1, 3]` (verified).
- **Shift by n instead of n − 1.** The result is doubled: 12 for `[1, 3]` (verified).
- **`mask <= (1 << n)` in Approach 1.** The extra mask has a 1 only at position n, where no element exists. It adds 0 here, so the bug stays hidden, but it is wrong in other subset problems.
- **`(mask & (1 << i)) == 1`.** This is true only for i = 0. Compare with `!= 0`.

## 12. Pattern recognition

**The pattern:** visit all subsets with "take or skip". Then change the question: instead of the value of each subset, ask how many subsets each bit belongs to.

**Signals in the problem statement:**

- "Every subset", with at most 12 to 20 elements: a search over all subsets is accepted.
- A sum over all subsets: maybe it can be counted per element or per bit.
- XOR, AND or OR: each bit can be treated alone.

**Related problems in this list:**

- [[nc-subsets|Subsets]]: the same search, but it lists the subsets.
- [[nc-subsets-ii|Subsets II]]: there equal subsets must appear only once, unlike here.
- [[cses-apple-division|Apple Division]]: also carries one number through take or skip, and then really needs all subsets.
- [[cses-maximum-xor-subset|Maximum Xor Subset]]: the largest XOR total, where bits cannot be treated alone.
- [[cses-hamming-distance|Hamming Distance]]: another problem about single bits and XOR.

**Takeaway:** when a sum runs over a huge number of cases, ask how often each small part is counted. Here each bit that occurs is counted 2^(n−1) times.

## 13. 60-second revision card

**Key insight:** adding an element that has a bit flips this bit in the XOR total. So exactly half of the subsets have it.

**Invariant:** in the recursion, `xor` is the XOR of the elements taken before position i. In the formula, `or` holds all bits that have occurred.

**Complexity:** search O(2^n) time and O(n) space. Formula O(n) time and O(1) space.

**Code skeleton:**

```java title="Sum of All Subsets XOR Total: formula" fragment="public int subsetXORSum(int[] nums)"
int or = 0;
for (int x : nums) or |= x;
int half = 1 << (nums.length - 1);   // 2^(n-1) subsets have each bit
return or * half;
```

**Main traps:**

- XOR inside a subset, plus between subsets.
- Equal subsets are counted separately.
- 2^(n−1), not 2^n.
- With a shared variable in the recursion: undo the XOR after the first branch.

**What to say in one breath:** "I can visit all subsets by taking or skipping each element and carrying the XOR. It's faster per bit: if some element has a bit, pairing the subsets with and without this element shows that exactly half of them have it. So the answer is the OR of all elements times 2 to the n minus 1."
