---
problemId: nc-maximum-subarray
title: Maximum Subarray
source: neetcode
sourceUrl: https://leetcode.com/problems/maximum-subarray/
difficulty: medium
patterns: [greedy, dynamic-programming, divide-and-conquer]
relatedLessons: [a2-kadane, a11-1d-dp, a3-merge-sort, a1-recursion, a12-segment-trees]
companies: []
timeToSolve: 30
---

## 1. Problem restatement

You get an array `nums` of integers, some of which can be negative. Among all non-empty parts of the array without gaps, find the one with the largest sum. Return this sum.

**Example 1**

- Input: `nums = [-2, 1, -3, 4, -1, 2, 1, -5, 4]`
- Output: `6`
- Why: the part `[4, -1, 2, 1]` has the sum 6.

**Example 2**

- Input: `nums = [5, 4, -1, 7, 8]`
- Output: `23`
- Why: the complete array is the best part. The −1 costs less than the numbers on both sides bring.

**Example 3** (an extra example)

- Input: `nums = [-3, 4, -1, 5]`
- Output: `8`
- Why: the part `[4, -1, 5]` has the sum 8.

**What the problem statement guarantees**

- The array has 1 to 10^5 values.
- Each value is between −10^4 and 10^4.

The statement ends with a follow-up: once you have a solution in linear time, write a second one that splits the array into halves. This page spends most of its time there, because this is where an interview about this problem gets interesting.

## 2. Practice first: try it before reading on

If you have not solved this yet, stop here. There are two tasks in this problem, and you should try both.

**How to practise**

1. Set a timer for 30 minutes and talk out loud.
2. Find a solution that goes through the array once. If you have solved this task before, write it down in five minutes, with a test for negative values.
3. Now take the second task. Cut Example 3 in the middle. Which parts do the two halves know about? Which parts does neither of them know about?
4. Write the solution with halves, and count its steps.
5. Ask yourself whether the halves could give you more than one number each.

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> Cut the array in the middle. The best part lies on the left, or on the right, or it goes over the cut. For the first two cases you can ask the same question again, for a smaller array.

> [!HINT] Hint 2: the kind of tool you need
> A part that goes over the cut consists of two pieces: one that stops at the cut, and one that begins there. These two pieces can be chosen independently of each other.

> [!HINT] Hint 3: almost the whole plan
> Write a recursion for a range of the array. One value is its own answer. For a longer range, get the answers for both halves. Then walk from the middle to the left and remember the largest sum, and the same to the right. Add the two. Return the largest of the three candidates. To save the walking, let each half return four facts: its total, its best sum from the left edge, its best sum up to the right edge, and its best sum anywhere.

**Check yourself before revealing the walkthrough**

- [ ] Both of my solutions return `6`, `23` and `8`
- [ ] `[-3, -1, -2]` returns `-1` in both of them
- [ ] I can say how deep my recursion gets for 100,000 values
- [ ] I can say which solution I would use in real code, and why
- [ ] I could also return where the best part begins and ends

## 3. Interview script: understand the problem (≈3 min)

**Me:** I look for a part without gaps that has the largest sum, and I return the sum. The part has at least one value?

**Interviewer:** Yes, at least one.

**Me:** So if all values are negative, the answer is the largest single value. Do you also want to know where the part is?

**Interviewer:** Not now. Maybe later.

**Me:** Good to know. If several parts have the same sum, that will matter then, and not now. The values go up to 10,000 in size, and there are up to 100,000 of them. So a sum is at most 10^9, and `int` is enough.

**Interviewer:** Right. Do you know this problem?

**Me:** Yes. I know a solution with one pass, and I'd like to derive it for you and not recite it. I also know that people ask for a second solution with divide and conquer.

**Interviewer:** I will ask for that. Start wherever you like.

**Me:** Then let me use a small example for both, `[-3, 4, -1, 5]`. The best part is `[4, -1, 5]` with 8. If I cut the array in the middle, the left half has `[4]` as its best part, and the right half has `[5]`. The true answer goes over the cut.

```text
           left half   |   right half
index        0     1   |     2     3
value       -3     4   |    -1     5
best part         [4]  |          [5]      each half alone: 4 and 5
                  [4   |    -1     5]      over the cut:    8
```

**Me:** So this example forces me to handle the cut correctly. That makes it a good test.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| 1 ≤ length ≤ 10^5 | There are about 5 · 10^9 parts, so I can't look at all of them. The array is never empty, so `nums[0]` exists. |
| −10^4 ≤ value ≤ 10^4 | Every sum is between −10^9 and 10^9. `int` is enough here. |
| The answer is one number | I don't need borders in the first version. |
| The follow-up asks for divide and conquer | I need a second solution, and I should be able to compare the two. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| The part is not empty | No candidate may start with the sum 0. This is true for the halves and for the cut as well. |
| The borders may be asked for later | I pick a structure to which I can add them. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| The array must not be changed | A known trick writes the results into `nums`. I don't need it. |
| With several best parts, the one that ends first is fine | It matters only for the follow-up with borders. |

### Edge cases I will keep in mind

- One value: `[1]` returns 1, and `[-7]` returns −7.
- Only negative values: `[-3, -1, -2]` returns −1.
- The best part lies at the front, with a deep hole behind it: `[9, -20, 3, 4]` returns 9.
- The smallest cut: `[-1, 4]` returns 4.
- Several best parts: `[1, -1, 1]` returns 1.
- Zero is the best: `[-2, 0, -1]` returns 0.
- All values are 10,000, and there are 100,000 of them: 10^9.

## 4. Think out loud: from first idea to best solution

> "I start with all parts, to have something that is right. Then I follow the halves, since you will ask for them: first the plain version, which walks from the cut in both directions, and then a version in which the halves deliver enough information to save the walks. From there it is one small step to the single pass."

If the single pass comes to your mind at once, say it first. The order on this page is one of rising speed, and it shows how the solutions belong together.

### Approach 1: Try every part with a running sum (too slow)

#### What I say out loud

> "I fix the start and move the end to the right. The sum gets one value more in each step. I keep the largest sum."

#### Intuition

Every part has a first and a last index. If the end moves by one, the sum changes by one value. So it is not necessary to add up each part from the beginning. ([[cses-maximum-subarray-sum|Maximum Subarray Sum]], the CSES twin of this problem, starts one step earlier, with adding up each part again in O(n³).)

#### Algorithm

1. `best = nums[0]`.
2. For each start, set `sum = 0`. For each end from there on, add the value and compare `sum` with `best`.

#### Why it is correct

The two loops reach each pair (first index, last index) once. After the addition, `sum` is the sum of this part. So the maximum is taken over all parts.

#### Dry run

Example 3, `[-3, 4, -1, 5]`.

| from | sum for to = from … 3 | best afterwards |
|---|---|---|
| 0 | −3, 1, 0, 5 | 5 |
| 1 | 4, 3, 8 | 8 |
| 2 | −1, 4 | 8 |
| 3 | 5 | 8 |

It returns `8`, after 10 additions.

#### Java code

```java title="Approach 1: try every part with a running sum (only for small arrays)"
class Solution {
    public int maxSubArray(int[] nums) {
        return growFromEachStart(nums);
    }

    private static int growFromEachStart(int[] nums) {
        int best = nums[0];
        for (int from = 0; from < nums.length; from++) {
            int sum = 0;                                    // nums[from] + ... + nums[to]
            for (int to = from; to < nums.length; to++) {
                sum += nums[to];
                best = Math.max(best, sum);
            }
        }
        return best;
    }
}
```

#### Time complexity

**O(n²)**, where n is the length of the array. There are n(n + 1)/2 parts with one addition each. For n = 100,000 that is 5,000,050,000 additions, about a minute by the rough guide of 10^8 simple steps per second.

#### Space complexity

**O(1)** beyond the input.

#### The bridge to the next approach

> "Where do these 5 billion parts come from? Mostly from combining each start with each end. Now I cut the array in the middle. A part that goes over the cut has its start on the left and its end on the right. And the best start doesn't depend on the end! Whatever I choose on the right, I want the largest sum on the left. So for the parts over the cut, I need two searches with n/2 steps each, and not n/2 times n/2 combinations. The parts on one side are the same problem again, with half the size."

### Approach 2: Divide and conquer, walking from the cut

#### What I say out loud

> "I solve the left half and the right half with the same function. Then I look at the parts that go over the cut. Such a part has a left arm that ends at the middle, and a right arm that starts behind it. I find the best arm on each side by walking away from the cut. The answer is the largest of three numbers."

#### Intuition

**Divide and conquer** means: split the input, solve the pieces with the same method, and combine the results. [[a3-merge-sort|Merge Sort]] works like this too. Here, the combining step is a question about the cut.

```mermaid title="The ranges for Example 3, and what each call returns"
flowchart TD
    A["0..3: max(4, 5, cut 4 + 4) = 8"] --> B["0..1: max(-3, 4, cut -3 + 4) = 4"]
    A --> C["2..3: max(-1, 5, cut -1 + 5) = 5"]
    B --> D["0: -3"]
    B --> E["1: 4"]
    C --> F["2: -1"]
    C --> G["3: 5"]
```

Notice the root. Neither 4 nor 5 is the answer. It comes from the cut: the left arm `[4]` brings 4, and the right arm `[-1, 5]` brings 4 as well.

An arm must touch the cut. That is why I walk from the middle to the outside, and not from the outside to the middle:

```text
left arm, walking to the left        right arm, walking to the right

 -3    4 |                                | -1    5
       4 |  sum  4, best 4                | -1       sum -1, best -1
 -3 +  4 |  sum  1, best 4                | -1 + 5   sum  4, best  4
```

#### Algorithm

The function `best(lo, hi)` promises to return the largest sum of a non-empty part inside `nums[lo..hi]`.

1. If `lo == hi`, return this value. It is the only part.
2. `mid` is the middle. Get the answers for `lo..mid` and `mid + 1..hi`.
3. Left arm: start with `nums[mid]`, walk to `lo`, and keep the largest sum.
4. Right arm: start with `nums[mid + 1]`, walk to `hi`, and keep the largest sum.
5. Return the largest of the two answers and left arm + right arm.

#### Why it is correct

- **Three cases cover everything:** a part of `lo..hi` lies in the left half, or in the right half, or it contains both `mid` and `mid + 1`. There is no fourth way.
- **The first two cases** are answered by the calls. I may trust them, because their ranges are shorter, and the function is right for one value.
- **The third case:** the part is a left arm followed by a right arm. Its sum is the sum of the two. The arms don't influence each other, so the best sum is best arm plus best arm.
- **Never empty:** each arm starts with a real value. So the case over the cut has at least two values.

#### Dry run

Example 3. The calls finish in this order.

| Call | Left half | Right half | Left arm | Right arm | Over the cut | Returns |
|---|---|---|---|---|---|---|
| `best(0, 1)` | −3 | 4 | −3 | 4 | 1 | 4 |
| `best(2, 3)` | −1 | 5 | −1 | 5 | 4 | 5 |
| `best(0, 3)` | 4 | 5 | 4 | 4 | 8 | 8 |

The four calls for single values return the value itself. In total there are 7 calls.

#### Java code

```java title="Approach 2: divide and conquer, walking from the cut"
class Solution {
    public int maxSubArray(int[] nums) {
        return best(nums, 0, nums.length - 1);
    }

    /** The largest sum of a non-empty subarray inside nums[lo..hi]. */
    private static int best(int[] nums, int lo, int hi) {
        if (lo == hi) return nums[lo];
        int mid = lo + (hi - lo) / 2;                       // left half lo..mid, right half mid+1..hi
        int inOneHalf = Math.max(best(nums, lo, mid), best(nums, mid + 1, hi));

        int sum = nums[mid], leftArm = sum;                 // best sum that ends exactly at mid
        for (int i = mid - 1; i >= lo; i--) {
            sum += nums[i];
            leftArm = Math.max(leftArm, sum);
        }
        sum = nums[mid + 1];
        int rightArm = sum;                                 // best sum that starts exactly at mid + 1
        for (int i = mid + 2; i <= hi; i++) {
            sum += nums[i];
            rightArm = Math.max(rightArm, sum);
        }
        return Math.max(inOneHalf, leftArm + rightArm);
    }
}
```

#### Time complexity

**O(n log n)**. On each level of the recursion, the walks together visit each value at most once. That is n steps per level. Since the ranges are halved, there are about log₂ n levels with a cut, at most 17 for n = 100,000.

I counted the steps of all walks for n = 100,000: 1,668,928, in 199,999 calls. So it is a factor of 3,000 below Approach 1, and fast enough.

As a formula: T(n) = 2 · T(n/2) + O(n), the same as for merge sort.

#### Space complexity

**O(log n)** for the open calls. For 100,000 values, 18 calls are open at the deepest point. A depth like this is no danger for the call stack.

#### The bridge to the next approach

> "The walks are the expensive part. Without them, each call would cost a constant number of steps. What do they find out? The best sum that ends at the right edge of the left half, and the best sum that starts at the left edge of the right half. But when I solved the left half, I visited all its values already. Couldn't that call tell me about its edge?
>
> So the function has to return more than one number. I need to check that these additional numbers can be combined in the same way."

### Approach 3: Divide and conquer with four numbers per half

#### What I say out loud

> "Each call returns four facts about its range: the total, the best sum from the left edge, the best sum up to the right edge, and the best sum anywhere. I check that I can compute all four for a range from the four of its halves. Then there are no walks, and each call takes constant time."

#### Intuition

I started with `best` and asked what I need for it. The case over the cut needs `suffix` of the left half (the best sum that stops at its right edge) and `prefix` of the right half (the best sum that starts at its left edge).

But now I must also compute `prefix` for the whole range. It either stays in the left half, or it takes the **whole** left half and goes on into the right one. For this, I need the total. And the total is easy to add up. So the list is complete with four numbers.

```text
         a (left half)      b (right half)

total    [==============]   [==============]    a.total + b.total

prefix   [======]                               a.prefix, or
         [==============]   [=====]             a.total + b.prefix

suffix                              [======]    b.suffix, or
                 [======]   [==============]    a.suffix + b.total

best        [=====]              [====]         a.best, b.best, or
                 [======]   [=====]             a.suffix + b.prefix
```

Notice that each of the four lines uses only the four numbers of a and b. This is the property that makes the method work. Strengthening the promise of a recursion like this is a common step: ask for more, so that the caller has less to do.

#### Algorithm

1. For one value v, all four numbers are v.
2. For a longer range, solve both halves and join them with the rules in the picture.
3. Return `best` of the complete array.

#### Why it is correct

For one value there is only one non-empty part, so all four numbers are right. For the join:

- **prefix:** a part from the left edge ends in a or in b. If it ends in b, it contains all of a. The best way to go on is the best prefix of b.
- **suffix:** the same, seen in a mirror.
- **best:** the three cases of Approach 2. The left arm is `a.suffix`, and the right arm is `b.prefix`.

So if the numbers of both halves are right, the numbers of the whole range are right.

#### Dry run

Example 3. Each line shows the four numbers of a range.

| Range | total | prefix | suffix | best | How |
|---|---|---|---|---|---|
| 0..0 | −3 | −3 | −3 | −3 | one value |
| 1..1 | 4 | 4 | 4 | 4 | one value |
| 0..1 | 1 | 1 | 4 | 4 | prefix max(−3, −3 + 4), suffix max(4, −3 + 4), best max(−3, 4, −3 + 4) |
| 2..2 | −1 | −1 | −1 | −1 | one value |
| 3..3 | 5 | 5 | 5 | 5 | one value |
| 2..3 | 4 | 4 | 5 | 5 | prefix max(−1, −1 + 5), suffix max(5, −1 + 5), best max(−1, 5, −1 + 5) |
| 0..3 | 5 | 5 | 8 | 8 | prefix max(1, 1 + 4), suffix max(5, 4 + 4), best max(4, 5, 4 + 4) |

It returns `8`.

#### Java code

```java title="Approach 3: divide and conquer with four numbers per half"
class Solution {
    /** Four facts about one part of the array. All sums are of non-empty pieces. */
    private static final class Part {
        final int total;                                    // sum of the whole part
        final int prefix;                                   // best sum of a piece that starts at its left end
        final int suffix;                                   // best sum of a piece that stops at its right end
        final int best;                                     // best sum of any piece inside

        Part(int total, int prefix, int suffix, int best) {
            this.total = total;
            this.prefix = prefix;
            this.suffix = suffix;
            this.best = best;
        }
    }

    public int maxSubArray(int[] nums) {
        return solve(nums, 0, nums.length - 1).best;
    }

    private static Part solve(int[] nums, int lo, int hi) {
        if (lo == hi) return new Part(nums[lo], nums[lo], nums[lo], nums[lo]);
        int mid = lo + (hi - lo) / 2;
        return join(solve(nums, lo, mid), solve(nums, mid + 1, hi));
    }

    /** The facts about the part that consists of a, followed directly by b. */
    private static Part join(Part a, Part b) {
        return new Part(
                a.total + b.total,
                Math.max(a.prefix, a.total + b.prefix),
                Math.max(b.suffix, a.suffix + b.total),
                Math.max(Math.max(a.best, b.best), a.suffix + b.prefix));
    }
}
```

#### Time complexity

**O(n)**. There are n calls for single values and n − 1 joins, and each join takes a constant number of steps. For n = 100,000 that is 199,999 calls. As a formula: T(n) = 2 · T(n/2) + O(1).

#### Space complexity

**O(log n)** for the open calls, 18 for n = 100,000. The small `Part` objects are garbage as soon as they are joined. At any time only O(log n) of them are in use.

#### The bridge to the next approach

> "The join works for two neighbours of **any** size. They don't have to be halves. So what if the right part is always a single value x? Then I go through the array from left to right, and join one value after the other.
>
> For b = x, all four numbers are x. The rules become: suffix = max(x, a.suffix + x), and best = max(a.best, x, a.suffix + x). The total and the prefix don't appear there. They were needed only to extend something to the right by more than one value. So two numbers are left."

### Approach 4: One pass, Kadane's algorithm (recommended)

#### What I say out loud

> "`endHere` is the best sum of a part that ends at the current index. It is either the value alone, or the best part that ended one step earlier, plus the value. `best` is the maximum over all indices. Both start with the first value."

#### Intuition

This is Approach 3 with the most uneven cut that is possible: everything so far on the left, and one value on the right. `endHere` is the `suffix`, and `best` is the `best`.

You can also find it directly, by asking for the best part with a fixed end. That is the usual way to explain **[[a2-kadane|Kadane's algorithm]]**, and [[cses-maximum-subarray-sum|Maximum Subarray Sum]] derives it step by step, over a table with one entry per index. In short: a negative sum before the current value can only hurt, so it is dropped. A positive one is kept.

| Join with one value x | becomes in the loop |
|---|---|
| `max(b.suffix, a.suffix + b.total)` | `endHere = max(x, endHere + x)` |
| `max(a.best, b.best, a.suffix + b.prefix)` | `best = max(best, endHere)` |

In the second line, `b.best` and `a.suffix + b.prefix` are x and `endHere + x`. The larger of the two is the new `endHere`.

#### Algorithm

1. `endHere = best = nums[0]`.
2. For i = 1 … n − 1: `endHere = max(nums[i], endHere + nums[i])`, and `best = max(best, endHere)`.
3. Return `best`.

#### Why it is correct

**Invariant:** after index i, `endHere` is the best sum of a part that ends at i, and `best` is the best sum of a part inside `nums[0..i]`.

- A part that ends at i is the value alone, or a part that ends at i − 1 with the value added. For the second kind, the best front part gives the best sum.
- A part inside `nums[0..i]` ends at i or earlier. `best` covers both.

**The 20-second version to say to the interviewer:**

> "Each part ends at some index. For each index I keep the best sum that ends there: the value alone, or the value plus the best sum that ends one index before. If that earlier sum is negative, I drop it. The answer is the maximum over all indices. One pass, two variables."

#### Dry run

Example 3.

| i | nums[i] | Alone | Continue | endHere | best |
|---|---|---|---|---|---|
| 0 | −3 | – | – | −3 | −3 |
| 1 | 4 | 4 | 1 | 4 | 4 |
| 2 | −1 | −1 | 3 | 3 | 4 |
| 3 | 5 | 5 | 8 | 8 | 8 |

It returns `8`.

#### Java code

```java title="Approach 4: one pass, Kadane's algorithm (recommended)"
class Solution {
    public int maxSubArray(int[] nums) {
        int endHere = nums[0];                              // best sum of a piece that ends at i
        int best = nums[0];                                 // best sum of any piece in nums[0..i]
        for (int i = 1; i < nums.length; i++) {
            endHere = Math.max(nums[i], endHere + nums[i]);
            best = Math.max(best, endHere);
        }
        return best;
    }
}
```

#### Time complexity

**O(n)**: n − 1 rounds with one addition and two comparisons each. Approach 3 has the same growth, but does more work per value.

#### Space complexity

**O(1)**: two variables, no recursion.

#### The bridge to the next approach

> "For the sum alone, this is the end. But you said that you may ask for the position. The decision 'alone or continue' tells me where the current part begins. So I need one more variable for this start, and I copy it whenever I have a new record."

### Alternative: One pass that also finds the borders

#### What I say out loud

> "I write the decision as an `if`, because I want to do two things when a new part starts. `start` is the first index of the current part. When `endHere` beats `best`, I store the borders `start` and `i`."

#### Intuition

There are two pieces of information that must not be mixed up: where the **current** part begins, and where the **best** part lies. The current part can start again and again after the best one has been found.

```text
index      0     1     2     3
value      9   -20     3     4
           [ best = 9, range 0..0 ]
                       [ current part starts at 2, sum 3, then 7 ]
```

Notice that at the end the current part starts at 2, but the best range is still 0..0.

#### Algorithm

1. The current part and the best part are both `0..0`.
2. For i = 1 … n − 1: if `endHere` is negative, start a new part at i. Otherwise add the value.
3. If `endHere` is larger than `best`, copy the sum, `start` and i.

#### Why it is correct

`max(x, endHere + x)` is x exactly when `endHere` is not positive. For `endHere = 0` both are equal, so the sums are the same as in Approach 4. `start` is always the first index of the part that has the sum `endHere`. The borders are copied together with the sum, so they belong to it.

Because the comparison is strict, a later part with the same sum does not replace an earlier one.

#### Dry run

`[9, -20, 3, 4]`

| i | nums[i] | Decision | endHere | start | best | Range |
|---|---|---|---|---|---|---|
| 0 | 9 | first value | 9 | 0 | 9 | 0..0 |
| 1 | −20 | 9 ≥ 0: continue | −11 | 0 | 9 | 0..0 |
| 2 | 3 | −11 < 0: start at 2 | 3 | 2 | 9 | 0..0 |
| 3 | 4 | 3 ≥ 0: continue | 7 | 2 | 9 | 0..0 |

The best sum is `9`, in the range 0 to 0. For Example 1, the same method finds the range 3 to 6, and for Example 3 the range 1 to 3.

#### Java code

```java title="Alternative: one pass that also finds the borders"
class Solution {
    public int maxSubArray(int[] nums) {
        return bestRange(nums)[0];
    }

    /** {sum, from, to} of a best subarray. With several best ones: the one that ends first. */
    static int[] bestRange(int[] nums) {
        int endHere = nums[0], start = 0;                   // the current piece is nums[start..i]
        int best = nums[0], from = 0, to = 0;
        for (int i = 1; i < nums.length; i++) {
            if (endHere < 0) {                              // the piece so far only pulls the sum down
                endHere = nums[i];
                start = i;
            } else {
                endHere += nums[i];
            }
            if (endHere > best) {                           // a new record: copy the borders
                best = endHere;
                from = start;
                to = i;
            }
        }
        return new int[] {best, from, to};
    }
}
```

#### Time complexity

**O(n)**: one pass with a constant number of steps per value.

#### Space complexity

**O(1)**: five variables.

## 5. Comparison table

n = number of values. Nothing depends on chance. The input is not counted.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Every part with a running sum | O(n²) | O(n²), about 5 · 10^9 additions | O(1) |
| 2. Divide and conquer, walking from the cut | O(n log n) | O(n log n), about 1.7 · 10^6 steps | O(log n) |
| 3. Divide and conquer with four numbers | O(n) | O(n) | O(log n) |
| 4. One pass, Kadane's algorithm | O(n) | O(n) | O(1) |
| Alternative: one pass with borders | O(n) | O(n) | O(1) |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Every part with a running sum | Certainly right | Too slow for 10^5 values | As a reference for tests |
| 2. Divide and conquer, walking from the cut | One number per call; the reason is easy to see | A factor log n more work | The follow-up, if you want the safest code |
| 3. Divide and conquer with four numbers | Linear; the join works for changing arrays and for several threads | Four rules to get right | The follow-up, as the better answer |
| 4. One pass, Kadane's algorithm | Shortest, fastest, no recursion | Answers one question for one array | The first answer, and real code |
| Alternative: one pass with borders | Tells you where the part is | Ties need a decision | The position is asked for |

## 6. Which solution to give, and when to stop optimizing

**The solution to give first:** Approach 4. It is optimal: in the worst case a correct algorithm must look at essentially every value, since an unseen one could change the answer. And it needs only constant memory.

**The solution to give for the follow-up:** start with Approach 2, because its idea takes one sentence. If there is time, say how four numbers remove the walks, and write Approach 3. Offer the choice to the interviewer.

**Is divide and conquer ever better?** Not for one array on one processor. Its strength is that parts can be computed independently and joined later. Then you can use several threads, or keep the results of the parts and repair only a few of them after a change.

**Where to stop:** after the comparison of the two. Don't look for something faster than O(n).

## 7. Interview script: code it and test it

### What I say while coding

For the single pass:

> "Both variables start with `nums[0]`, so a negative array is no special case. The loop starts at 1."

> "`int` is enough. 100,000 times 10,000 is 10^9."

For the halves:

> "First the smallest case: one value, return it. There is no empty range, because `lo ≤ hi` in every call."

> "The left half is `lo..mid` and the right one is `mid + 1..hi`. If I used `mid` in both, the call for two values would call itself for ever."

> "The arms start with a real value and not with 0. With 0, I would allow an empty arm, and then two empty arms, with the sum 0."

### Testing out loud

I trace Approach 4, and I say what the version with halves does where it is different.

**Example 1 (normal case):** `endHere` is −2, 1, −2, 4, 3, 5, 6, 1, 5. The largest is 6. Returns `6`. With halves, the first cut is behind index 4. The left half returns 4, the right half returns 4, and the arms bring 3 + 3 = 6. Correct.

**One value:** `[1]` returns `1`, and `[-7]` returns `-7`. The loop doesn't run, and the recursion stops at once. Correct.

**Only negative values:** `[-3, -1, -2]`. `endHere` is −3, −1, −2. Returns `-1`. Correct.

**The best part at the front:** `[9, -20, 3, 4]`. `endHere` is 9, −11, 3, 7. `best` keeps the 9. Returns `9`. Correct.

**The smallest cut:** `[-1, 4]`. `endHere` is −1, 4. Returns `4`. With halves: −1, 4, and 3 over the cut. Correct.

**Several best parts:** `[1, -1, 1]`. `endHere` is 1, 0, 1. Returns `1`. The version with borders gives 0..0, the part that ends first. Correct.

**Zero is the best:** `[-2, 0, -1]`. `endHere` is −2, 0, −1. Returns `0`. Correct.

**The largest sum:** 100,000 times 10,000. All fast versions return `1000000000`.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 2 min | Not empty, size of the sums, borders or not |
| Slow solution | 2 min | One sentence and O(n²) |
| Single pass | 7 min | The rule, the reason, the code, one trace |
| Halves: idea | 5 min | Three cases, arms are independent |
| Halves: code | 8 min | Approach 2, or directly Approach 3 |
| Halves: trace | 4 min | Example 3, which crosses the cut |
| Comparison and challenges | 7 min | Time, stack, when halves win |
| Follow-ups | 8 min | Borders, updates |
| Reserve | 2 min | |

**Where the time should go:** into the second solution. Most candidates know the first one, so the interviewer learns more from the second.

**If you get stuck:**

1. With the single pass: write down the best sum for each end of `[-3, 4, -1, 5]` by hand.
2. With the halves: draw the cut, and draw one part that goes over it. Which two questions does it ask?
3. With the four numbers: write only `best` first. Whenever a rule needs something that you don't have, add it to the list. The list stops growing at four.

## 9. Interviewer challenges

### About the halves

#### Why may you maximize the two arms separately?

**What they are testing:** the central step of the solution.

**How to reason:** write the sum over the cut as a sum of two terms, and ask which choices influence which term.

**What I say:** "The sum over the cut is the left arm plus the right arm. The start index changes only the first term, and the end index only the second one. There is no condition that connects them. So the maximum of the sum is the sum of the maxima."

**Nuance:** with an additional condition, this breaks. If the part may have at most k values, a long left arm leaves less room on the right. Then the arms are no longer independent.

#### Kadane's algorithm is linear and shorter. Why would anybody use halves?

**What they are testing:** whether you can see a use beyond the exercise.

**How to reason:** ask what happens if the data changes, or if there are several processors.

**What I say:** "For one pass over one array, I wouldn't. But the four numbers of a range don't depend on the rest of the array. If I store them in a tree, then after a change of one value I only recompute the ranges that contain it. That's about 17 joins for 100,000 values, and not a new pass. And two threads can work on two halves without talking to each other."

**Nuance:** the join must be applied to neighbours in the right order. a joined with b is not the same as b joined with a.

#### How deep does your recursion get? Is that a risk?

**What they are testing:** whether you know the difference between number of calls and depth.

**How to reason:** each call halves the range. How often can you do that?

**What I say:** "There are about 200,000 calls, but they are not open at the same time. The depth is the number of halvings plus one. For 100,000 values I counted 18. That's harmless."

**Nuance:** if someone splits off one value at a time in a recursion, the depth becomes n. With 100,000 open calls, a stack overflow is likely with usual settings. So the split in the middle matters for the memory too.

### About the single pass

#### Is Kadane's algorithm greedy or dynamic programming?

**What they are testing:** whether you can explain a method in more than one way, without a fight about names.

**How to reason:** say what is stored, and say what is decided.

**What I say:** "Both descriptions fit. As dynamic programming, I store the best sum for each end index, and each entry depends on the one before. I need only the last entry, so the table becomes a variable. As a greedy method, I drop the past as soon as its sum is negative, and I can prove that this never costs anything."

**Nuance:** what counts in an interview is the reason and not the label. "The best part that ends here" is the reason in both.

## 10. Follow-up questions the interviewer might ask

**"Return the first and the last index of the best part."**
That is the alternative above: one more variable for the start of the current part, and a copy of the borders at each record. O(n) time, O(1) space. With halves it works too: each of prefix, suffix and best carries its borders along.

**"If there are several best parts, return the shortest. Or the longest."**
The decision at the sum 0 matters now. For short parts, start again when `endHere ≤ 0`. For `[2, -2, 5]`, that gives the range 2..2 instead of 0..2, both with the sum 5. In addition, compare the length when a sum equals the record. O(n) time and O(1) space.

**"Values change, and I ask again after each change."**
Keep the four numbers of Approach 3 in a tree over the array, a [[a12-segment-trees|segment tree]]. Building takes O(n), a change O(log n), the answer is in the root. O(n) space. That is [[cses-subarray-sum-queries|Subarray Sum Queries]].

**"I ask for the best part inside a range l..r, many times."**
The same tree. A range is put together from O(log n) stored parts, which are joined from left to right: O(log n) time per question. See [[cses-subarray-sum-queries-ii|Subarray Sum Queries II]].

**"The array is a grid, and I want the rectangle with the largest sum."**
Choose a top and a bottom row, add up each column between them, and run the single pass on these column sums. With r rows and c columns, that is O(r² · c) time, if the column sums are updated while the bottom row moves down, and O(c) space.

## 11. Common mistakes: reasoning and implementation

Every wrong result below comes from running the mistake.

### Reasoning mistakes

- **Forgetting the parts over the cut.** Then the recursion only finds the largest single value. Example 3 returns 5 instead of 8, and Example 1 returns 4 instead of 6.
- **Using the best part of each half for the cut.** The two parts don't have to touch the cut, so they can't be joined. In Example 3, 4 + 5 = 9 would leave out the −1 between them.
- **Joining the prefixes as `max(a.prefix, b.prefix)`.** A prefix of b is not a prefix of the whole range. It needs the total of a. With this rule, Example 3 returns 9 instead of 8: the 5 at the end counts as a prefix of the right half, although the −1 lies before it.
- **Taking `b.suffix` alone as the suffix.** The array `[1, 1, 1]` then returns 2 instead of 3.

### Implementation mistakes

> [!MISTAKE] Arms that start with 0
> An arm with the sum 0 is an empty arm. For `[-3, -1, -2]` the result is `0` instead of `-1`. Arrays with a positive value hide the mistake.

> [!MISTAKE] A split that doesn't get smaller
> With `lo..mid` and `mid..hi`, the call for two values calls itself again. `[1, 2]` ends with a `StackOverflowError`.

- **Walking the left arm from `lo` to `mid`.** Then the arm doesn't have to touch the cut. Example 3 returns 5, and Example 1 returns 4.
- **Setting the best start at the moment when a new part starts.** For `[9, -20, 3, 4]` the result is the range 2..0, which is no range. Copy the start only together with a new record.
- **Starting `best` with 0 in the single pass.** The negative array returns 0. The CSES page shows this trap in detail.

## 12. Pattern recognition

**The pattern:** a value for a whole range that can be put together from a few numbers of its two parts. If the parts are halves, it is divide and conquer. If one part is a single element, it is a loop.

**Signals in the problem statement:**

- A best part without gaps, with positive and negative values.
- "Try another solution with divide and conquer."
- Later changes or many questions about ranges.
- The candidates fall into "left", "right" and "over the middle".

**Related problems in this list:**

- [[cses-maximum-subarray-sum|Maximum Subarray Sum]]: the twin, with larger values that need `long`. It explains the single pass from the beginning.
- [[cses-subarray-sum-queries|Subarray Sum Queries]]: the four numbers in a tree.
- [[nc-maximum-sum-circular-subarray|Maximum Sum Circular Subarray]]: the array is a ring.
- [[nc-binary-tree-max-path-sum|Binary Tree Maximum Path Sum]]: also two arms that meet in one place, in a tree.
- [[nc-sort-an-array|Sort an Array]]: halves with another joining step.

**Takeaway:** if joining two results is hard, let each part report more about its edges.

## 13. 60-second revision card

**Key insight:** the best part lies left of the cut, right of it, or over it. Over the cut, the two arms are independent. If the right part is one value, this becomes the single pass.

**Invariant:** `endHere` is the best sum that ends at i, and `best` is the best sum so far. For the halves: each range knows its total, prefix, suffix and best.

**Complexity:** single pass O(n) time and O(1) space. Halves with walks O(n log n), with four numbers O(n), both with O(log n) space.

**Code skeleton** for the first answer:

```java title="Maximum Subarray: the single pass" fragment="public int maxSubArray(int[] nums)"
int endHere = nums[0], best = nums[0];
for (int i = 1; i < nums.length; i++) {
    endHere = Math.max(nums[i], endHere + nums[i]);
    best = Math.max(best, endHere);
}
return best;
```

And for the follow-up:

```java title="Maximum Subarray: halves with four numbers"
class Solution {
    public int maxSubArray(int[] nums) {
        return solve(nums, 0, nums.length - 1)[3];
    }

    /** {total, best prefix, best suffix, best} of nums[lo..hi]. */
    private static int[] solve(int[] nums, int lo, int hi) {
        if (lo == hi) return new int[] {nums[lo], nums[lo], nums[lo], nums[lo]};
        int mid = lo + (hi - lo) / 2;
        int[] a = solve(nums, lo, mid), b = solve(nums, mid + 1, hi);
        return new int[] {
            a[0] + b[0],
            Math.max(a[1], a[0] + b[1]),
            Math.max(b[2], a[2] + b[0]),
            Math.max(Math.max(a[3], b[3]), a[2] + b[1])
        };
    }
}
```

**Main traps:**

- Nothing starts with 0: not `best`, and not the arms.
- The arms must touch the cut.
- The halves are `lo..mid` and `mid + 1..hi`.
- For the borders: the start of the current part is not the start of the best part.

**What to say in one breath:** "For each index I keep the best sum that ends there, the value alone or added to the previous best sum, and the maximum of all. That's O(n) with two variables. With divide and conquer, the best part is in the left half, in the right half, or it is the best suffix of the left half plus the best prefix of the right half. If each half returns total, prefix, suffix and best, joining takes constant time, so this is O(n) as well."
