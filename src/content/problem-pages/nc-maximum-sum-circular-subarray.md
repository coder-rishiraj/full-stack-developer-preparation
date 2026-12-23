---
problemId: nc-maximum-sum-circular-subarray
title: Maximum Sum Circular Subarray
source: neetcode
sourceUrl: https://leetcode.com/problems/maximum-sum-circular-subarray/
difficulty: medium
patterns: [greedy, dynamic-programming, kadane]
relatedLessons: [a2-kadane, a2-prefix-suffix, a5-monotonic-queue, a14-edge-cases]
companies: []
timeToSolve: 30
---

## 1. Problem restatement

The numbers in `nums` stand in a ring: after the last one comes the first one again. Choose one or more neighbours on this ring and return the largest sum they can have. Each position may be used at most once, so you can walk around the ring once at most, and not further.

**Example 1**

- Input: `nums = [1, -2, 3, -2]`
- Output: `3`
- Why: the single value 3 is the best choice. Going over the end of the array does not help here.

**Example 2**

- Input: `nums = [5, -3, 5]`
- Output: `10`
- Why: the last 5 and the first 5 are neighbours on the ring.

**Example 3**

- Input: `nums = [-3, -2, -3]`
- Output: `-2`
- Why: at least one value must be chosen, and −2 is the largest one.

**Example 4** (an extra example)

- Input: `nums = [4, -6, 2, -1, 3]`
- Output: `8`
- Why: start at the 2, go on with −1 and 3, and continue at the front with 4.

**What the problem statement guarantees**

- The array has n values, and 1 ≤ n ≤ 3 · 10^4.
- Each value is between −3 · 10^4 and 3 · 10^4.
- The choice is not empty, and no position is used twice.

## 2. Practice first: try it before reading on

If you have not solved this yet, stop here. It helps if you can already find the largest sum in an ordinary array without a ring. If not, do that problem first.

**How to practise**

1. Set a timer for 30 minutes and talk out loud.
2. Draw Example 4 as a ring. Mark the best choice, and then look at what you did **not** mark.
3. Which choices exist on the ring that do not exist in the plain array?
4. Write the code and test it with Example 3 before you believe it.
5. Test an array with one value.

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> There are two kinds of choices: those that stay inside the array, and those that go over the end. You know how to find the best one of the first kind. What shape does the second kind have, seen in the plain array?

> [!HINT] Hint 2: the kind of tool you need
> A choice that goes over the end consists of the front and the back of the array. What it leaves out is one connected block in the middle. The sum of everything is fixed. So what should the block in the middle look like?

> [!HINT] Hint 3: almost the whole plan
> In one pass, compute the total, the largest sum of a connected part, and the smallest sum of a connected part. The best choice over the end is the total minus the smallest sum. Return the larger of the two candidates. But think about an array with only negative values: what does the second candidate choose there?

**Check yourself before revealing the walkthrough**

- [ ] My code returns `3`, `10`, `-2` and `8` for the four examples
- [ ] `[-4]` returns `-4`, and `[4]` returns `4`
- [ ] I can say which choice the value 0 would stand for in Example 3
- [ ] I can explain why I don't need to check that the left-out block is really in the middle

## 3. Interview script: understand the problem (≈3 min)

**Me:** The array is a ring, so I can choose the last values together with the first ones. Can I go around more than once?

**Interviewer:** No. Each position counts at most once.

**Me:** So a choice has between 1 and n values. May it be empty?

**Interviewer:** No.

**Me:** Then a row of negative values has a negative answer. Let me draw an example with a choice over the end.

```text
index       0     1     2     3     4
value       4    -6     2    -1     3
          [ 4 ]       [ 2    -1     3 ]       chosen:   4 + 4 = 8
                [-6 ]                         left out: -6
          back at the front <----- end
```

**Me:** On the ring, I start at index 2, go to the end, and take index 0 as well. In the plain array, this looks like two pieces, one at each end. What I leave out is one piece in the middle.

**Interviewer:** And if you don't go over the end?

**Me:** Then it's the usual question for the largest sum in an array. Here that would be 4. So I have two kinds of choices, and I need the better one.

**Interviewer:** Good. Watch the special cases.

**Me:** I will. When I think about "leaving something out", I must not leave out everything.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| n ≤ 3 · 10^4 | There are n starts and n lengths, so 9 · 10^8 choices. I want something much faster. |
| Values between −3 · 10^4 and 3 · 10^4 | A sum of n values is at most 9 · 10^8 in size. `int` is enough. |
| Not empty | The answer can be negative. This becomes the main trap. |
| Each position at most once | At most n values. I can't write the array twice and forget about the length. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| The choice may start anywhere | The start can be behind the end, in terms of indices. |
| All n values may be chosen | This is a choice without a gap. It counts as an ordinary one. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| The input stays as it is | I don't rotate or change the array. |
| Only the sum is asked for | The indices would need a few more variables. |

### Edge cases I will keep in mind

- One value: `[-4]` returns −4, and `[4]` returns 4.
- Only negative values: `[-3, -2, -3]` returns −2.
- Only positive values: `[1, 2, 3]` returns 6. Nothing is left out.
- Zero is the best: `[-1, 0, -2]` returns 0.
- The bad value stands at an end: `[-5, 3, 4]` and `[3, 4, -5]` return 7.
- The total is negative, but going over the end is best: `[3, -9, 2, -9, 3]` returns 6.
- One positive value between negative ones: `[-8, 5, -8]` returns 5.

## 4. Think out loud: from first idea to best solution

> "Trying each start and each length is right but slow. Then I split the choices into two kinds. The first kind is a problem that I know. For the second kind I first look at it directly, as a front piece plus a back piece. After that I turn the question around and look at what is left out."

### Approach 1: Walk around the ring from every start (too slow)

#### What I say out loud

> "I take each index as a start and walk n steps at most. When the index passes the end, I go on at 0, with a remainder. After each step I compare the sum with the best one."

#### Intuition

On a ring, a choice is described by its start and its length. After a full round of n steps, I have seen all lengths for this start.

#### Algorithm

1. For each `start` from 0 to n − 1, set `sum = 0`.
2. For each `length` from 1 to n, add `nums[(start + length − 1) % n]` and compare.

#### Why it is correct

Each allowed choice has a start and a length between 1 and n, and the loops visit all of these pairs. No walk is longer than n, so no position is used twice.

#### Dry run

Example 4, `[4, -6, 2, -1, 3]`.

| start | sum for length = 1 … 5 | best afterwards |
|---|---|---|
| 0 | 4, −2, 0, −1, 2 | 4 |
| 1 | −6, −4, −5, −2, 2 | 4 |
| 2 | 2, 1, 4, 8, 2 | 8 |
| 3 | −1, 2, 6, 0, 2 | 8 |
| 4 | 3, 7, 1, 3, 2 | 8 |

It returns `8`: start 2, length 4. The last sum in each row is the total, 2.

#### Java code

```java title="Approach 1: walk around the ring from every start (only for small arrays)"
class Solution {
    public int maxSubarraySumCircular(int[] nums) {
        return walkFromEachStart(nums);
    }

    private static int walkFromEachStart(int[] nums) {
        int n = nums.length;
        int best = nums[0];
        for (int start = 0; start < n; start++) {
            int sum = 0;
            for (int length = 1; length <= n; length++) {   // at most one full round
                sum += nums[(start + length - 1) % n];
                best = Math.max(best, sum);
            }
        }
        return best;
    }
}
```

#### Time complexity

**O(n²)**, where n is the number of values: n starts with n steps each. For n = 30,000 that is 9 · 10^8 steps with a division each. By the rough guide of 10^8 simple steps per second, this takes about nine seconds or more.

#### Space complexity

**O(1)** beyond the input.

#### The bridge to the next approach

> "Many of these walks never pass the end. They are parts of the plain array, and for those I know a method with one pass. The others consist of a front piece `0..i` and a back piece `j..n − 1`, with j behind i.
>
> So I need the best pair of front and back. If I fix the front piece, I want the best back piece that begins behind it. That is a question about the rest of the array, and I can answer it in advance for each index."

### Approach 2: A front piece plus the best back piece

#### What I say out loud

> "I treat the two kinds separately. For choices inside the array I use the best sum that ends here. For choices over the end, I prepare a table: `tail[i]` is the best sum of a piece that starts at i or later and goes to the last index. Then I walk from the left, and add to each front piece the best tail behind it."

#### Intuition

The first kind is [[cses-maximum-subarray-sum|Maximum Subarray Sum]]. The best sum that ends at an index is the value alone, or the value plus the best sum that ends one index before. This is **[[a2-kadane|Kadane's algorithm]]**.

For the second kind, front and back are chosen under one condition: they must not overlap. By fixing the front, the condition becomes "starts at i + 1 or later", and the table knows this answer. Sums from the front are called prefix sums, and those from the back suffix sums; see [[a2-prefix-suffix|Prefix and Suffix]].

```text
index                    0     1     2     3     4
value                    4    -6     2    -1     3
sum from here to end     2    -2     4     2     3
tail (best from here)    4     4     4     3     3

front 0..0:  4  +  tail[1] = 4   gives 8
front 0..1: -2  +  tail[2] = 4   gives 2
front 0..2:  0  +  tail[3] = 3   gives 3
front 0..3: -1  +  tail[4] = 3   gives 2
```

Notice that `tail[1]` is 4, although the back piece from index 1 has the sum −2. The best back piece behind index 0 starts at index 2.

#### Algorithm

1. From right to left, add up the values. `tail[i]` is the larger one of `tail[i + 1]` and the sum from i to the end.
2. From left to right, update the best sum that ends at i, and the sum `head` of the front piece `0..i`.
3. Compare `best` with both candidates: the best sum that ends at i, and `head + tail[i + 1]` if i is not the last index.

#### Why it is correct

- **Inside the array:** each such choice ends at some i, and the best one for each i is compared.
- **Over the end:** each such choice has a last index i in the front part, and starts at some j > i in the back part. For this i, the best j is contained in `tail[i + 1]`.
- **Nothing is counted twice:** the tail starts behind i. Both pieces have at least one value.

If front and back touch, the choice is the whole ring. That is allowed.

#### Dry run

Example 4, with the table from above.

| i | Best sum that ends at i | head | head + tail[i + 1] | best |
|---|---|---|---|---|
| 0 | 4 | 4 | 4 + 4 = 8 | 8 |
| 1 | −2 | −2 | −2 + 4 = 2 | 8 |
| 2 | 2 | 0 | 0 + 3 = 3 | 8 |
| 3 | 1 | −1 | −1 + 3 = 2 | 8 |
| 4 | 4 | 2 | – | 8 |

It returns `8`.

#### Java code

```java title="Approach 2: a front piece plus the best back piece"
class Solution {
    public int maxSubarraySumCircular(int[] nums) {
        int n = nums.length;
        // tail[i]: best sum of a piece that starts at i or later and runs to the end of the array
        int[] tail = new int[n];
        int sum = nums[n - 1];
        tail[n - 1] = sum;
        for (int i = n - 2; i >= 0; i--) {
            sum += nums[i];
            tail[i] = Math.max(tail[i + 1], sum);
        }

        int endHere = 0, best = nums[0];
        int head = 0;                                       // nums[0] + ... + nums[i]
        for (int i = 0; i < n; i++) {
            endHere = Math.max(nums[i], endHere + nums[i]);
            best = Math.max(best, endHere);                 // a piece without the seam
            head += nums[i];
            if (i + 1 < n) best = Math.max(best, head + tail[i + 1]);   // over the seam
        }
        return best;
    }
}
```

#### Time complexity

**O(n)**: one pass from the right and one from the left, with a constant number of steps per value.

#### Space complexity

**O(n)** for the table `tail`, here up to 30,000 numbers.

#### The bridge to the next approach

> "This is fast. But I need a table, because front and back are two pieces that I must keep apart. Is there something about such a choice that is only **one** piece? Yes: the gap. Chosen values plus the gap give the total, and the total never changes. So the largest sum over the end belongs to the gap with the smallest sum. And a smallest sum of one connected piece is the same problem that I solve already, with minimum instead of maximum."

### Approach 3: The total minus the smallest part (recommended)

#### What I say out loud

> "In one pass I compute three things: the total, the largest sum of a part, and the smallest sum of a part. The best choice inside the array is the largest sum. The best choice over the end is the total minus the smallest sum. There is one special case: if all values are negative, the smallest part is the whole array, and I would choose nothing. Then I return the largest sum."

#### Intuition

```mermaid title="Two kinds of choices, and where each candidate comes from"
flowchart TD
    A["choice on the ring"] --> B["stays inside the array"]
    A --> C["goes over the end"]
    B --> D["largest sum of a part: max"]
    C --> E["everything except one gap"]
    E --> F["smallest gap: total - min"]
    F --> G{"gap = whole array?"}
    G -- "yes: nothing chosen" --> H["not allowed, use max"]
    G -- "no" --> I["allowed"]
```

Look at the numbers of Example 4. The total is 2. The smallest part is `[-6]`. Without it, the sum is 2 − (−6) = 8. Leaving out something negative makes the rest larger than the total.

Now Example 3, `[-3, -2, -3]`. The total is −8, and the smallest part is the whole array, also −8. The difference is 0: the sum of no values. The number is computed correctly, but it doesn't belong to a legal choice.

#### Algorithm

1. Start all variables with `nums[0]`: `total`, `maxHere`, `max`, `minHere`, `min`.
2. For each further value x:
   - add x to `total`;
   - `maxHere = max(x, maxHere + x)`, and update `max`;
   - `minHere = min(x, minHere + x)`, and update `min`.
3. If `max < 0`, return `max`.
4. Otherwise return the larger one of `max` and `total − min`.

#### Why it is correct

- **The smallest part:** the rule for `minHere` is the mirror image of the rule for `maxHere`. A part that ends here is the value alone, or a part that ended one index before, plus the value.
- **No choice is missed:** a choice over the end leaves out a gap in the middle, or nothing. If it leaves out a gap, its sum is the total minus the gap, so at most `total − min`. If it leaves out nothing, it is the whole array, which is also covered by `max`.
- **No illegal choice is returned:** `total − min` is the sum of all values outside the smallest part. If this part lies in the middle, the rest is a choice over the end. If it touches one end, the rest is an ordinary part of the array. Both are legal. Only one case is illegal: the part is the whole array, and the rest is empty with the sum 0.
- **The special case:** if `max < 0`, all values are negative, and `max` is the answer, because going over the end adds only negative values. If `max ≥ 0`, an illegal 0 can't win against `max`, so it does no harm.

**Invariant:** after index i, `total` is the sum of `nums[0..i]`. `max` and `min` are the largest and the smallest sum of a non-empty part inside `nums[0..i]`.

**The 30-second version to say to the interviewer:**

> "A choice either stays inside the array or goes over the end. Inside, it's the usual largest sum. Over the end, it leaves out one connected gap, so its sum is the total minus the gap, and I want the gap with the smallest sum. Both are found in the same pass. If everything is negative, the smallest gap is the whole array, and nothing would be chosen. So in this case I return the largest value."

#### Dry run

Example 4.

| x | total | maxHere | max | minHere | min |
|---|---|---|---|---|---|
| 4 | 4 | 4 | 4 | 4 | 4 |
| −6 | −2 | −2 | 4 | −6 | −6 |
| 2 | 0 | 2 | 4 | −4 | −6 |
| −1 | −1 | 1 | 4 | −5 | −6 |
| 3 | 2 | 4 | 4 | −2 | −6 |

`max` is 4 and not negative. `total − min` = 2 − (−6) = 8. The larger one is `8`.

#### Java code

```java title="Approach 3: the total minus the smallest part (recommended)"
class Solution {
    public int maxSubarraySumCircular(int[] nums) {
        int total = nums[0];
        int maxHere = nums[0], max = nums[0];               // largest sum: ending here, anywhere
        int minHere = nums[0], min = nums[0];               // smallest sum: ending here, anywhere
        for (int i = 1; i < nums.length; i++) {
            int x = nums[i];
            total += x;
            maxHere = Math.max(x, maxHere + x);
            max = Math.max(max, maxHere);
            minHere = Math.min(x, minHere + x);
            min = Math.min(min, minHere);
        }
        if (max < 0) return max;                            // all negative: total - min would keep nothing
        return Math.max(max, total - min);
    }
}
```

#### Time complexity

**O(n)**: one pass with three additions and four comparisons per value. For n = 30,000 that is about 210,000 steps.

#### Space complexity

**O(1)**: five variables, and the current value.

#### The bridge to the next approach

> "This can't be improved in its growth. But the trick with the gap uses a coincidence: a choice may have any length up to n. If the length is limited to k, a small gap is not allowed any more, and the trick breaks. For this case I'd like a method that looks at the length directly."

### Alternative: The array written twice, with a window

#### What I say out loud

> "I write the array twice, one copy behind the other. Then every choice on the ring is an ordinary part with at most n values. With sums from the start, I look for the largest difference between two positions that are at most n apart. For each end, I need the smallest earlier sum inside a window. A queue with increasing sums gives it to me."

#### Intuition

In `4 -6 2 -1 3 4 -6 2 -1 3`, the best choice of Example 4 is the connected part `2 -1 3 4`. The ring has disappeared. In exchange, the length matters now: without a limit, values would be used twice.

The sum of a part is a difference of two sums from the start. For a fixed end, the sum before the start should be small. The start may be at most n positions back. "The smallest value in a sliding window" is solved by a **[[a5-monotonic-queue|monotonic queue]]**: a new sum removes all larger or equal sums from the back, because they are older and not smaller. So they can never win again. The front is the smallest one.

#### Algorithm

1. `sum[i]` is the sum of the first i values of the doubled array.
2. For each `end` from 1 to 2n:
   - remove positions from the back while their sum is ≥ `sum[end − 1]`, and add the position `end − 1`;
   - remove the front position if it is more than `maxLength` before `end`;
   - compare `sum[end] − sum[front]` with `best`.

#### Why it is correct

Each choice on the ring appears as a part of the doubled array with at most n values. In the other direction, each part with at most n values uses no position twice.

A position that is removed from the back can't be the best start for any later end: the new position is allowed for longer, and its sum is not larger. The front leaves when it is too far away. Since `end` grows by one, at most one position has to leave per step. The new position `end − 1` is always inside, so the part has at least one value.

#### Dry run

Example 4. The sums are 0, 4, −2, 0, −1, 2, 6, 0, 2, 1, 4 for the positions 0 to 10.

| end | sum[end] | Positions in the queue | Best part that ends here | best |
|---|---|---|---|---|
| 1 | 4 | 0 | 4 | 4 |
| 2 | −2 | 0, 1 | −2 | 4 |
| 3 | 0 | 2 | 2 | 4 |
| 4 | −1 | 2, 3 | 1 | 4 |
| 5 | 2 | 2, 4 | 4 | 4 |
| 6 | 6 | 2, 4, 5 | 8 | 8 |
| 7 | 0 | 2, 4, 5, 6 | 2 | 8 |
| 8 | 2 | 4, 7 | 3 | 8 |
| 9 | 1 | 4, 7, 8 | 2 | 8 |
| 10 | 4 | 7, 9 | 4 | 8 |

At end 6, the start is position 2: these are the values 2, −1, 3, 4. At end 8, position 2 would be six steps back, so it leaves.

#### Java code

```java title="Alternative: the array written twice, with a window"
class Solution {
    public int maxSubarraySumCircular(int[] nums) {
        return bestUpToLength(nums, nums.length);
    }

    /** Largest sum of 1 to maxLength neighbours on the ring. Needs 1 <= maxLength <= nums.length. */
    private static int bestUpToLength(int[] nums, int maxLength) {
        int n = nums.length;
        int[] sum = new int[2 * n + 1];                     // sum[i]: the first i values of nums, nums
        for (int i = 0; i < 2 * n; i++) sum[i + 1] = sum[i] + nums[i % n];

        int[] window = new int[2 * n + 1];                  // positions; their sums increase from left to right
        int left = 0, right = 0;                            // the window is window[left..right-1]
        int best = nums[0];
        for (int end = 1; end <= 2 * n; end++) {
            while (right > left && sum[window[right - 1]] >= sum[end - 1]) right--;
            window[right++] = end - 1;
            if (window[left] < end - maxLength) left++;     // this start is too far away now
            best = Math.max(best, sum[end] - sum[window[left]]);
        }
        return best;
    }
}
```

#### Time complexity

**O(n)**: each of the 2n positions enters the queue once and leaves it at most once.

#### Space complexity

**O(n)**: two arrays with 2n + 1 numbers each. The sums in them reach at most 60,000 · 30,000 = 1.8 · 10^9 in size, so `int` is still enough, with little room left.

## 5. Comparison table

n = number of values. Nothing depends on chance, so both time columns are equal.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Walk around the ring from every start | O(n²) | O(n²), 9 · 10^8 steps | O(1) |
| 2. A front piece plus the best back piece | O(n) | O(n) | O(n) |
| 3. The total minus the smallest part | O(n) | O(n) | O(1) |
| Alternative: the array written twice | O(n) | O(n) | O(n) |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Walk around the ring from every start | Follows the statement word by word | Too slow at the limit | As a reference for tests |
| 2. A front piece plus the best back piece | No special case for negative values | A table, two passes | The idea with the gap doesn't come to mind |
| 3. The total minus the smallest part | One pass, five variables | The all-negative trap | The answer |
| Alternative: the array written twice | Works for any limit on the length | More code, more memory | The choice may have at most k values |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 3. Explain it with the picture of the gap, and name the trap yourself before the interviewer does.

**A safe second choice:** Approach 2. It never subtracts, so an empty choice can't appear. If you feel unsure about the special case, this version is easier to defend, and it is linear too.

**Is it optimal?** Yes, up to a constant factor. In the worst case a correct algorithm has to look at essentially every value, so Ω(n) is a lower bound. The extra memory is constant.

**Where to stop:** after the test with negative values. Mention the window only if the length is limited.

## 7. Interview script: code it and test it

### What I say while coding

> "All five variables start with the first value. The loop starts at index 1."

> "The lines for the minimum are the lines for the maximum with the other comparison. I write them next to each other, so that a mistake is easy to see."

> "Now the special case, before the final result: if `max` is below 0, there is no value that is 0 or larger. Then the smallest part is everything, and I return `max`."

> "`int` is enough: 30,000 times 30,000 is 9 · 10^8. And `total − min` is a sum of array values too, so it stays in the same range."

### Testing out loud

**Example 4 (normal case, over the end):** total 2, max 4, min −6. Returns the larger of 4 and 8: `8`. Correct.

**Example 1 (inside the array):** total 0, max 3, min −2. The candidates are 3 and 2. Returns `3`. Correct.

**Example 2:** total 7, max 7, min −3. The candidates are 7 and 10. Returns `10`. Correct.

**Only negative values:** `[-3, -2, -3]`. Total −8, max −2, min −8. `max < 0`, so it returns `-2`. Correct.

**One value:** `[-4]` has max −4 and returns `-4`. `[4]` has total 4, max 4, min 4. The candidates are 4 and 0, and it returns `4`. Correct.

**Only positive values:** `[1, 2, 3]`. Total 6, max 6, min 1. The candidates are 6 and 5. Returns `6`. Correct.

**Zero is the best:** `[-1, 0, -2]`. Total −3, max 0, min −3. Both candidates are 0. Returns `0`, which is the value in the middle. Correct.

**The bad value at an end:** `[-5, 3, 4]` and `[3, 4, -5]`. Total 2, max 7, min −5. Both candidates are 7. The gap touches the end, so the rest is an ordinary part. Returns `7`. Correct.

**Negative total:** `[3, -9, 2, -9, 3]`. Total −10, max 3, min −16, from the three values in the middle. The candidates are 3 and 6. Returns `6`. Correct.

**One positive value:** `[-8, 5, -8]`. Total −11, max 5, min −11. The candidates are 5 and 0. Returns `5`. Correct.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 3 min | One round at most, not empty |
| Slow solution | 3 min | Start and length, 9 · 10^8 steps |
| Two kinds of choices | 5 min | Drawing, the known method for the first kind |
| The gap | 5 min | Total minus smallest part |
| The trap | 3 min | What 0 means for negative values |
| Code | 6 min | One pass, the special case |
| Trace | 5 min | Example 4, Example 3, one value |
| Challenges and follow-ups | 13 min | Total below 0, limited length, positions |
| Reserve | 2 min | |

**Where the time should go:** into the drawing with the gap. The formula and the special case can both be read from it.

**If you get stuck:**

1. Write the formula for the first kind and code it. That solves a part of the examples.
2. Mark the chosen values of `[5, -3, 5]` and say what is not marked.
3. If the gap doesn't help you, use front plus best back piece, with a table.

## 9. Interviewer challenges

### About the gap

#### You take the smallest part anywhere. What if it isn't in the middle but at an end of the array?

**What they are testing:** whether you noticed a gap in your own argument.

**How to reason:** remove such a part and look at the rest.

**What I say:** "Then the rest is not a choice over the end, but it is still a legal choice: one connected part at the other end. For `[-5, 3, 4]`, removing −5 leaves `[3, 4]`. The first candidate covers it as well. So I may compute the minimum over all parts, and I don't need to exclude the ends."

**Nuance:** the only part that must not be removed is the whole array. A part can touch both ends only if it is the whole array.

#### Why is it enough to check `max < 0`? You could also compare `min` with `total`.

**What they are testing:** whether you understand the special case or have learned a line by heart.

**How to reason:** list when the empty choice could win.

**What I say:** "The empty choice has the sum 0. It can only do harm if it is larger than the true answer, so if the true answer is negative. That happens exactly when all values are negative, which is the same as `max < 0`. In that case the smallest part is the whole array, so `min == total` is true as well. Returning `max` when `min == total` also works."

**Nuance:** the two conditions are not the same. For `[-8, 5, -8]`, `min` equals `total`, but `max` is 5. Both versions return 5 there. A condition that is really wrong is `total < 0`: for `[3, -9, 2, -9, 3]` it returns 3 instead of 6.

### About other ways

#### Why not write the array twice and run the usual algorithm on it?

**What they are testing:** a tempting shortcut.

**How to reason:** ask how long the best part in the doubled array can be.

**What I say:** "Because it can use a value twice. For `[5, -3, 5]`, the doubled array is 5, −3, 5, 5, −3, 5, and the usual algorithm finds the sum of everything, 14. The answer is 10. The doubled array needs a limit of n on the length, and the usual algorithm doesn't know the length."

**Nuance:** adding a length counter and restarting when it exceeds n is not a repair. The best part that ends here and is short enough may start in the middle of the dropped one. A window over the sums does it correctly.

## 10. Follow-up questions the interviewer might ask

**"The choice may have at most k values."**
Use the alternative with `maxLength = k`. O(n) time and O(n) space. Without the ring, this is a part of [[cses-maximum-subarray-sum-ii|Maximum Subarray Sum II]].

**"Return the start index and the length."**
For `max`, remember the start of the current part and copy it at each record. Do the same for `min`. If the second candidate wins, the choice starts directly behind the gap and has n minus the length of the gap as its length. O(n) time and O(1) space.

**"The empty choice is allowed."**
Then the special case disappears. The answer is the larger one of 0, `max` and `total − min`. O(n) time and O(1) space.

**"I want the smallest sum on the ring."**
Change all signs, solve the problem, and change the sign of the result. Or use the mirror image directly: the smaller one of `min` and `total − max`, with a special case if all values are positive. O(n) time and O(1) space.

**"Choose values that are not next to each other on the ring."**
That is another question: [[nc-house-robber-ii|House Robber II]]. There the ring is cut open in another way: solve the array once without the first value, and once without the last one. O(n) time and O(1) space.

## 11. Common mistakes: reasoning and implementation

Every wrong result below comes from running the mistake.

### Reasoning mistakes

> [!MISTAKE] Forgetting the case with only negative values
> `total − min` is 0 there, the sum of nothing. `[-3, -2, -3]` returns `0` instead of `-2`, and `[-4]` returns `0` instead of `-4`.

- **Returning only `total − min`.** The best choice may stay inside the array. Example 1 returns 2 instead of 3, and `[1, 2, 3]` returns 5 instead of 6.
- **Using a negative total as the sign for the special case.** `[3, -9, 2, -9, 3]` returns 3 instead of 6.
- **Doubling the array without a limit.** Example 2 returns 14, and Example 4 returns 12 instead of 8.

### Implementation mistakes

- **Starting `max` and `min` with 0.** Then `max` is never negative, and the special case is never reached. `[-3, -2, -3]` returns 0.
- **In Approach 2: adding `tail[i]` instead of `tail[i + 1]`.** The value at i can be counted twice. Example 2 returns 12 instead of 10.
- **In Approach 1: letting the length grow beyond n.** Then positions are used twice, as in the doubled array.
- **Forgetting one of the two resets.** `minHere` needs its own rule. It is not the negative of `maxHere`.

## 12. Pattern recognition

**The pattern:** if a choice is complicated, look at what it leaves out. The total is fixed, so the best choice belongs to the worst rest.

**Signals in the problem statement:**

- "Circular", "ring", "the end is connected to the beginning".
- A connected choice with a largest sum.
- The complement of the choice has a simpler shape than the choice.

**Related problems in this list:**

- [[cses-maximum-subarray-sum|Maximum Subarray Sum]]: the same question without the ring. It explains the rule "alone or continue".
- [[nc-maximum-subarray|Maximum Subarray]]: the same with halves. Its best prefix and best suffix are the front and back pieces of this page.
- [[cses-maximum-subarray-sum-ii|Maximum Subarray Sum II]]: sums with a limited length.
- [[nc-house-robber-ii|House Robber II]]: another ring that is cut open.
- [[nc-gas-station|Gas Station]]: a walk around a ring, where the total also decides.

**Takeaway:** a choice over the end of a ring is everything except one gap. Check whether the gap may be everything.

## 13. 60-second revision card

**Key insight:** the best choice stays inside the array (largest sum), or it leaves out one gap (total minus smallest sum).

**Invariant:** after each index, `maxHere` and `minHere` are the largest and the smallest sum of a part that ends here, and `max` and `min` are the records.

**Complexity:** O(n) time, O(1) space.

**Code skeleton:**

```java title="Maximum Sum Circular Subarray: the core" fragment="public int maxSubarraySumCircular(int[] nums)"
int total = nums[0], maxHere = nums[0], max = nums[0], minHere = nums[0], min = nums[0];
for (int i = 1; i < nums.length; i++) {
    int x = nums[i];
    total += x;
    maxHere = Math.max(x, maxHere + x);
    max = Math.max(max, maxHere);
    minHere = Math.min(x, minHere + x);
    min = Math.min(min, minHere);
}
return max < 0 ? max : Math.max(max, total - min);
```

**Main traps:**

- All values negative: `total − min` is 0 and stands for no value at all.
- A negative total alone is not this case.
- Start with the first value and not with 0.
- The doubled array needs a limit on the length.

**What to say in one breath:** "Either the choice stays inside the array, then it's the usual largest sum. Or it goes over the end, then it leaves out one connected gap, and its sum is the total minus the smallest sum of a part. I compute both in one pass. If the largest sum is negative, all values are negative, and I return it, because the other candidate would choose nothing. O(n) time, constant space."
