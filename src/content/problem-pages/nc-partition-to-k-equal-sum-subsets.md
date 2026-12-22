---
problemId: nc-partition-to-k-equal-sum-subsets
title: Partition to K Equal Sum Subsets
source: neetcode
sourceUrl: https://leetcode.com/problems/partition-to-k-equal-sum-subsets/
difficulty: medium
patterns: [backtracking, memoization, bitmask-dp]
relatedLessons: [a11-bitmask-dp, a11-memoization, a13-bitmasking, a9-pruning, a1-recursion]
companies: []
timeToSolve: 35
---

## 1. Problem restatement

You get an array of positive integers and a number k. Decide whether the numbers can be divided into k groups so that all groups have the same sum. Every number belongs to exactly one group, and no group is empty.

Only yes or no is asked.

**Example 1**

- Input: `nums = [4, 3, 2, 3, 5, 2, 1]`, `k = 4`
- Output: `true`
- Why: the total is 20, so each group needs 5. The groups 5, 4 + 1, 3 + 2 and 3 + 2 work.

**Example 2**

- Input: `nums = [1, 2, 3, 4]`, `k = 3`
- Output: `false`
- Why: the total is 10, and 10 is not divisible by 3.

**What the problem statement guarantees**

- 1 ≤ k ≤ number of values ≤ 16.
- Every value is between 1 and 10^4.
- No value occurs more than 4 times.

## 2. Practice first: try it before reading on

If you have not solved this problem yet, stop here and try it. Everything below this section stays hidden until you ask for it.

**How to practise**

1. Set a timer for 35 minutes and talk out loud.
2. Solve `[4, 2, 3, 5, 3, 3]` with k = 2 by hand. Start with the two largest numbers in one group and see what happens.
3. Write a version that tries everything. How does its work grow with k?
4. Then ask: when two attempts have used the same numbers so far, is there any difference left between them?

> [!HINT] Hint 1: a small nudge
> You know the sum of every group before you start. So you can fill one group completely before you open the next one.

> [!HINT] Hint 2: the kind of tool you need
> While you fill group after group, write down which numbers are used. Many different orders lead to the same set of used numbers. Remember which sets you have seen. With 16 numbers, a set fits into the bits of one integer.

> [!HINT] Hint 3: almost the whole plan
> Make a table with one entry for each of the 2^n sets, telling whether you can reach it. Start with the empty set. From a reachable set, add any unused number that still fits into the open group. How full the open group is follows from the set: it is the sum of the set modulo the target. The answer is the entry for the full set.

**Check yourself before revealing the walkthrough**

- [ ] My code gives `true` for `[4, 2, 3, 5, 3, 3]` with k = 2
- [ ] It gives `false` for `[6, 6, 9]` with k = 3, although 21 is divisible by 3
- [ ] It works for k = 1 and for k = n
- [ ] I can explain why the set of used numbers is all I have to remember

## 3. Interview script: understand the problem (≈3 min)

**Me:** I divide all numbers into k groups with equal sums. Does every number have to be used?

**Interviewer:** Yes. It's a partition.

**Me:** Do the groups have to be next to each other in the array?

**Interviewer:** No, any numbers can be in a group.

**Me:** Then each group has the sum total / k. I'll call that the target. If the total isn't divisible by k, the answer is no. Are the numbers positive?

**Interviewer:** Yes, from 1 to 10^4. There are at most 16 of them.

**Me:** Good. Positive numbers mean that a group which is too large stays too large. They also take care of empty groups: the target is at least 1, so a group with the right sum has at least one number. What about k?

**Interviewer:** Between 1 and the number of values.

**Me:** So k can be large, up to 16. An approach that costs k to the power of n would be bad. Let me try an example. `[4, 2, 3, 5, 3, 3]`, k = 2. The total is 20, the target is 10. I'd start with the largest numbers: 5 + 4 = 9. Now I need a 1, and there is none.

**Interviewer:** So the answer is no?

**Me:** No, it only means that 5 and 4 don't belong together. 5 + 3 + 2 = 10 and 4 + 3 + 3 = 10. So `true`. Always taking the largest number that fits is a greedy method, and it fails here. I have to try alternatives.

**Interviewer:** How will you keep the number of alternatives small?

**Me:** I don't know yet. I'll write down the full search first and look at what it repeats.

### Given constraints

| Constraint | How it shapes the solution |
|---|---|
| n ≤ 16 | 2^16 = 65,536 sets of numbers. A table over all sets is small. |
| 1 ≤ k ≤ n | k^n can be as large as 16^16. The running time should not have k in the base. |
| 1 ≤ value ≤ 10^4 | All positive: sums only grow. The total is at most 160,000, far inside `int`. |
| Each value at most 4 times | Equal numbers occur. They are allowed as different items, and a search can skip a repeated one. No approach here depends on this limit. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| Every number is used | The target is fixed: total / k. |
| The groups are free, not contiguous parts of the array | Positions don't matter, so sorting is allowed. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| The input array stays as it is | Where I need sorted numbers, I sort a copy. |

### Edge cases I will keep in mind

- k = 1: everything is one group, always `true`.
- k = n: every number is its own group, so all must be equal. `[6, 6, 6]` works.
- A total that is not divisible by k: Example 2.
- One number larger than the target: `[1, 1, 6]` with k = 2.
- A divisible total without a solution: `[6, 6, 9]` with k = 3, and `[2, 2, 2, 2, 3, 4, 5]` with k = 4.
- 16 numbers with the largest possible total.

## 4. Think out loud: from first idea to best solution

> "I start with 'each number chooses a group', which is k to the n. Then I turn it around: each group chooses its numbers, one group after the other. That is much better, but it still meets the same set of used numbers many times. So I remember the sets that failed. And once I see that the set is the whole state, I can fill a table over all sets without recursion."

### Approach 1: Every number chooses a group (too slow for large k)

#### What I say out loud

> "There are k groups. The first number goes into one of them, then the second, and so on. When all numbers are placed, I compare the sums. That's every possible assignment, so it's correct. For n numbers there are k to the n assignments."

#### Intuition

With k = 2, every number makes the picture twice as wide. With k groups, it gets k times as wide.

```text
4 goes to:          group 0                  group 1
                   /       \                /       \
2 goes to:     group 0   group 1        group 0   group 1
sums:            6, 0      4, 2           2, 4      0, 6
                 …         …              …         …
```

Notice that the right half is the left half with the names exchanged. The method does not know this.

#### Algorithm

1. `tryAll(i, buckets)`: if every number is placed, return whether all sums are equal.
2. For each bucket b: add `nums[i]`, call `tryAll(i + 1, buckets)`, and return `true` if that worked.
3. Otherwise subtract `nums[i]` again and try the next bucket.

#### Why it is correct

- Every assignment is tried, so a solution cannot be missed.
- `true` is returned only if all k sums are equal and every number is in one bucket. Equal sums are total / k, which is more than 0. So no bucket is empty.

#### Dry run

`[4, 2, 3, 5, 3, 3]`, k = 2. The complete assignments come in this order:

| Assignment no. | Sums | Equal? |
|---|---|---|
| 1 | 20, 0 | no |
| 2 | 17, 3 | no: the last 3 moved |
| 3 | 17, 3 | no: the 3 before it moved, the last one is back in bucket 0 |
| 4 | 14, 6 | no: both moved |
| … | … | … |
| 22 | 10, 10 | yes: 4, 3, 3 and 2, 5, 3 |

46 calls. Assignments 2 and 3 are different for the method, but they are the same split.

#### Java code

```java title="Approach 1: every number chooses a group (only for small n)"
class Solution {
    public boolean canPartitionKSubsets(int[] nums, int k) {
        return tryAll(nums, 0, new int[k]);
    }

    /** Puts nums[i], nums[i + 1], … into buckets in every possible way. */
    private static boolean tryAll(int[] nums, int i, int[] buckets) {
        if (i == nums.length) {
            for (int sum : buckets) {
                if (sum != buckets[0]) {
                    return false;
                }
            }
            return true;
        }
        for (int b = 0; b < buckets.length; b++) {
            buckets[b] += nums[i];
            if (tryAll(nums, i + 1, buckets)) {
                return true;
            }
            buckets[b] -= nums[i];
        }
        return false;
    }
}
```

#### Time complexity

**O(k · k^n)** in the worst case: k^n complete assignments, and comparing the sums costs k. Fine for k = 2 and n = 16, which has 65,536 assignments. For k = 8 and n = 16 there are about 2.8 · 10^14.

#### Space complexity

**O(n + k)**: at most n + 1 waiting calls, and k sums.

#### The bridge to the next approach

> "k is in the base of the power. All k groups are open at the same time, and every number has to look at all of them. What if only one group is open? Then I ask: which numbers complete this group? When it is full, I open the next one. I know when it's full, because I know the target. A sum above the target can be cut off at once."

### Approach 2: Fill one group after the other

#### What I say out loud

> "I sort the numbers. I fill the first group: take a free number, then a smaller one, until the sum is the target. Then I open the next group with the numbers that are left. If a group can't be completed, I take the last number out and try another one. The largest free number always starts the group. It has to go into some group, so it may as well be this one."

#### Intuition

Three observations keep the search small:

1. **Within a group, the order does not matter.** 5, 3, 2 is the same group as 2, 5, 3. So I take the numbers only from large to small: after index i, only indices below i.
2. **The largest free number starts each group.** It must be in one of the remaining groups, and those are all alike. If no completion with it works, nothing else can help: return `false`.
3. **The last group needs no search.** If k − 1 groups are full, the rest has the sum of exactly one target.

```mermaid title="The search of Approach 2 for 5, 4, 3, 3, 3, 2 with target 10"
flowchart TD
    A["open: empty, sum 0"] -->|"take 5"| B["5, sum 5"]
    B -->|"take 4"| C["5 4, sum 9"]
    C --> X["3 and 2 are too big: go back"]
    B -->|"put 4 back, take 3"| D["5 3, sum 8"]
    D -->|"3 is too big, take 2"| E["5 3 2, sum 10: full"]
    E --> F["one group left: 4 3 3, true"]
```

The left branch is what the greedy method does: always the largest number that fits. It ends at 9. The difference is the way back.

#### Algorithm

1. If the total is not divisible by k, return `false`. Sort a copy. If the largest number is above the target, return `false`.
2. `fill(bucketsLeft, from, sum)`: if one bucket is left, return `true`.
3. If the sum is the target, open the next bucket: all free indices are allowed again.
4. Otherwise try the free numbers from index `from` down to 0 that still fit. Mark the number as used, recurse, and unmark it if that failed.
5. If the bucket was empty before this number, return `false` instead of trying the next one.

#### Why it is correct

- **Only valid groups:** a bucket is closed exactly at the target, and no number is used twice.
- **Nothing is missed inside a bucket:** each set of numbers can be written from large to small in one way, and that way is tried.
- **Rule 2 loses nothing:** take any solution for the free numbers. One group contains the largest free number. The groups have no names, so call that one the current group.

#### Dry run

Sorted: `[2, 3, 3, 3, 4, 5]`, target 10.

| Call | Buckets left | from | Open bucket | sum | What happens |
|---|---|---|---|---|---|
| 1 | 2 | 5 | empty | 0 | take 5 |
| 2 | 2 | 4 | 5 | 5 | take 4 |
| 3 | 2 | 3 | 5, 4 | 9 | 3, 3, 3 and 2 are too big: `false` |
| (2) | 2 | 4 | 5 | 5 | undo: 4 is free again. Take 3 (index 3) |
| 4 | 2 | 2 | 5, 3 | 8 | 3 and 3 are too big, take 2 (index 0) |
| 5 | 2 | −1 | 5, 3, 2 | 10 | full: open the next bucket |
| 6 | 1 | 5 | empty | 0 | one bucket left: `true` |

6 calls instead of 46.

#### Java code

```java title="Approach 2: fill one group after the other"
import java.util.Arrays;

class Solution {
    private int[] nums;                          // ascending
    private boolean[] used;
    private int target;

    public boolean canPartitionKSubsets(int[] input, int k) {
        int sum = Arrays.stream(input).sum();
        if (sum % k != 0) {
            return false;
        }
        nums = input.clone();
        Arrays.sort(nums);
        used = new boolean[nums.length];
        target = sum / k;
        if (nums[nums.length - 1] > target) {
            return false;                        // the largest number fits in no bucket
        }
        return fill(k, nums.length - 1, 0);
    }

    /** bucketsLeft buckets are not full yet. The open one holds sum and may take indices from..0. */
    private boolean fill(int bucketsLeft, int from, int sum) {
        if (bucketsLeft == 1) {
            return true;                         // the rest has exactly the right sum
        }
        if (sum == target) {
            return fill(bucketsLeft - 1, nums.length - 1, 0);
        }
        for (int i = from; i >= 0; i--) {
            if (used[i] || sum + nums[i] > target) {
                continue;
            }
            used[i] = true;
            if (fill(bucketsLeft, i - 1, sum + nums[i])) {
                return true;
            }
            used[i] = false;                     // take it out again
            if (sum == 0) {
                return false;                    // the largest free number fits nowhere
            }
        }
        return false;
    }
}
```

#### Time complexity

**O(n · k^n)** as a proven bound. Each call belongs to a different situation, in which every number is either unused or in one of the first k − 1 buckets. That gives at most k^n situations, plus one more call for each bucket that gets full. Each call loops over at most n numbers. Sorting is small next to that.

In practice it is far better than that. For an impossible input with 16 numbers and k = 7, I counted 105 calls. The rule about the largest free number matters: without it, the same input takes 943,778 calls.

#### Space complexity

**O(n + k)**: the sorted copy, the marks, and one waiting call for each number taken and each bucket closed. That is at most n + k calls, 32 here.

#### The bridge to the next approach

> "This is fast in my tests, but the bound has k^n in it. Is there something that the search does twice? Suppose I fill bucket 1 with 7 + 5 and bucket 2 with 8 + 4. Later I fill bucket 1 with 8 + 4 and bucket 2 with 7 + 5. Then the same numbers are used, and the same numbers are left. If the rest failed the first time, it will fail again. So I should remember the sets that failed."

### Approach 3: Remember the sets that failed

#### What I say out loud

> "I number the numbers from 0 to n − 1 and store the used ones as bits of an integer. My method asks: these are used, can the rest be finished? If the answer is no, I note it for this set. The next time I come to the same set, I return at once. There are only 2 to the n sets, so there is a limit on the work, no matter how large k is."

#### Intuition

A set of used numbers as an integer is a **[[a13-bitmasking|bitmask]]**: bit i is 1 if `nums[i]` is used. Remembering the result of a call by its arguments is called **[[a11-memoization|memoization]]**.

But the method also has the sum of the open bucket. Don't I have to remember that as well? No, and this is the key point of the problem.

```text
used: 4, 2, 3, 3        their sum is 12, the target is 10

order 4 3 3 | 2         bucket 1: 4 3 3 (full)     open: 2
order 2 ...             the numbers can come in other orders,
                        but one bucket of 10 is full and 2 is left over

12 = 1 full bucket of 10 + 2 in the open one
```

Buckets are filled one after the other, and a full bucket holds exactly the target. So the used numbers consist of some full buckets and the open one. The open one holds less than the target. Therefore:

- number of full buckets = sum of the used numbers / target
- content of the open bucket = sum of the used numbers % target

Both follow from the set. **The set is the whole state.** Two ways of using the same numbers can never differ in the open sum.

For `[4, 2, 3, 5, 3, 3]`, call the three 3s a, b and c. This is how two orders meet:

```mermaid title="Two orders lead to the same set, which is examined once"
flowchart TD
    A["used: 4, open 4"] --> B["used: 4 2, open 6"]
    A --> C["used: 4 3a, open 7"]
    B --> D["used: 4 2 3a, open 9"]
    C -->|"known to fail"| D
    D --> X["5, 3b, 3c are too big: failed"]
    C --> E["used: 4 3a 3b, open 0"]
    E --> F["and on to the full set"]
```

This time I give up the rules about order from Approach 2: every free number may come next. That makes the method shorter, and the memory takes care of the repetition.

#### Algorithm

1. If the total is not divisible by k, return `false`.
2. `finish(mask, sum)`: if all bits are set, return `true`. If `dead[mask]` is set, return `false`.
3. For each free number that fits into the open bucket: call `finish` with its bit added and the new sum modulo the target.
4. If none returns `true`, set `dead[mask]` and return `false`.

#### Why it is correct

- **The search** tries every order of the numbers in which no bucket is overfilled. If a partition exists, listing its groups one after the other is such an order. And reaching the full set means k full buckets.
- **The memory:** `dead[mask]` is set only after every continuation of this set has failed. The continuations depend on the set and on the open sum, and the open sum follows from the set. So the result is valid for every later visit.
- **Only failures are stored,** because the first success ends the whole search.

#### Dry run

`[4, 2, 3, 5, 3, 3]`, target 10. The array is not sorted here. 3a, 3b, 3c are the numbers at index 2, 4 and 5.

| Call | Used | Open sum | What happens |
|---|---|---|---|
| 1 | none | 0 | take 4 |
| 2 | 4 | 4 | take 2 |
| 3 | 4, 2 | 6 | take 3a |
| 4 | 4, 2, 3a | 9 | 5, 3b, 3c too big: dead |
| 5 | 4, 2, 3b | 9 | 5 was too big for call 3. Now 3a, 5, 3c too big: dead |
| 6 | 4, 2, 3c | 9 | 3a, 5, 3b too big: dead |
| | 4, 2 | 6 | nothing left to try: dead, go back to call 2 |
| 7 | 4, 3a | 7 | take 2 |
| 8 | 4, 2, 3a | 9 | **known to be dead**: return at once |
| 9 | 4, 3a, 3b | 0 | 5 was too big, 3b made 10: bucket full. Take 2 |
| 10 | 4, 2, 3a, 3b | 2 | take 5 |
| 11 | 4, 2, 3a, 5, 3b | 7 | take 3c |
| 12 | all | 0 | `true` |

There is no array to clean up here. Going back is the undo: `mask` and `sum` are parameters, so the waiting call still has its old values.

#### Java code

```java title="Approach 3: remember the sets that failed"
import java.util.Arrays;

class Solution {
    private int[] nums;
    private int target;
    private boolean[] dead;                      // dead[mask]: the rest was tried and does not work

    public boolean canPartitionKSubsets(int[] input, int k) {
        int sum = Arrays.stream(input).sum();
        if (sum % k != 0) {
            return false;
        }
        nums = input;
        target = sum / k;
        dead = new boolean[1 << nums.length];
        return finish(0, 0);
    }

    /** The numbers in mask are used, the open bucket holds sum. Can the rest be placed? */
    private boolean finish(int mask, int sum) {
        if (mask == (1 << nums.length) - 1) {
            return true;
        }
        if (dead[mask]) {
            return false;
        }
        for (int i = 0; i < nums.length; i++) {
            boolean free = (mask & (1 << i)) == 0;
            if (free && sum + nums[i] <= target
                    && finish(mask | (1 << i), (sum + nums[i]) % target)) {
                return true;
            }
        }
        dead[mask] = true;                       // remember the failure, not the path to it
        return false;
    }
}
```

#### Time complexity

**O(n · 2^n)**: each of the 2^n sets runs its loop at most once, with n steps. Calls that find a dead set return at once, and there are at most n for each set. For n = 16 that is at most 1,048,576 loop steps, for every k.

On the impossible input with k = 7 from before, there were 57,510 calls, and 40,522 of them ended at a dead set. The same method without the memory made 208,267,435 calls.

#### Space complexity

**O(2^n)** for the table of 65,536 marks, plus at most n + 1 = 17 waiting calls.

#### The bridge to the next approach

> "Now the state is one integer. The recursion goes from smaller sets to larger ones, so every step makes the integer larger. That means I don't need recursion at all. I can go through the integers from 0 up, and mark which sets can be reached."

### Approach 4: A table over all sets (recommended)

#### What I say out loud

> "One boolean per set: can I use exactly these numbers without ever overfilling a bucket? The empty set is reachable. From each reachable set I add every free number that fits into the open bucket. The open bucket holds the sum of the set modulo the target. At the end I look at the full set. It's one double loop, no recursion and nothing to undo."

#### Intuition

This is Approach 3 the other way round. There I asked "can I finish from here?". Here I ask "can I get here?". A table that is filled for all subsets, small ones first, is called a **[[a11-bitmask-dp|bitmask DP]]** (dynamic programming over sets).

One way through the table for `[4, 2, 3, 5, 3, 3]`. The bits are written with index 5 on the left:

```text
index       5 4 3 2 1 0
number      3 3 5 3 2 4

mask  0     . . . . . .     sum  0    open 0
mask  1     . . . . . 1     sum  4    open 4
mask  5     . . . 1 . 1     sum  7    open 7
mask 21     . 1 . 1 . 1     sum 10    open 0    first bucket full
mask 23     . 1 . 1 1 1     sum 12    open 2
mask 31     . 1 1 1 1 1     sum 17    open 7
mask 63     1 1 1 1 1 1     sum 20    open 0    second bucket full
```

Each step sets one more bit, so the number gets larger every time. Going through the masks in increasing order therefore handles each set after all sets that lead to it.

#### Algorithm

1. If the total is not divisible by k, return `false`.
2. `reachable[0] = true`, `sum[0] = 0`.
3. For each mask from 0 to 2^n − 2 that is reachable: `open = sum[mask] % target`.
4. For each number i that is not in the mask and has `open + nums[i] ≤ target`: mark the mask with bit i as reachable, and set its sum.
5. Return `reachable` for the full mask.

#### Why it is correct

**Invariant:** when the loop comes to a mask, `reachable[mask]` is `true` exactly if its numbers can be put down in some order without ever overfilling a bucket.

- It holds for the empty set.
- The last number of such an order was added to a smaller set that is reachable too. That set is a smaller integer, so it was handled before, and it marked this mask.
- Marking happens only if the number fits. So nothing wrong gets marked.

**The full set is reachable exactly if a partition exists.** If there is a partition, put down group after group: nothing is ever overfilled. If the full set is reachable, the total is k times the target, and buckets were only closed when full. So there are k full buckets.

**The 20-second version to say to the interviewer:**

> "I fill the buckets one after the other. So the used numbers always form some full buckets plus one open one, and the open sum is the sum of the set modulo the target. That means that the set of used numbers is the complete state. There are 2 to the n sets. From each reachable one I try n numbers. So it's n times 2 to the n, and k does not appear."

#### Dry run

The same input. 55 of the 64 masks are reachable. These rows are the way to the solution and two dead ends:

| mask | Used | sum | open | Numbers that fit | Too big |
|---|---|---|---|---|---|
| 0 | none | 0 | 0 | all six | |
| 1 | 4 | 4 | 4 | 2, 3a, 5, 3b, 3c | |
| 3 | 4, 2 | 6 | 6 | 3a, 3b, 3c | 5 |
| 5 | 4, 3a | 7 | 7 | 2, 3b, 3c | 5 |
| 7 | 4, 2, 3a | 9 | 9 | none: a dead end | 5, 3b, 3c |
| 11 | 4, 2, 5 | | | not reachable, skipped | |
| 21 | 4, 3a, 3b | 10 | 0 | 2, 5, 3c | |
| 23 | 4, 2, 3a, 3b | 12 | 2 | 5, 3c | |
| 31 | 4, 2, 3a, 5, 3b | 17 | 7 | 3c | |
| 63 | all | 20 | | the answer: `true` | |

Look at mask 11. The numbers 4, 2 and 5 have the sum 11. In any order, the third one would push the bucket from below 10 to 11. So no smaller set marks it.

Nothing is undone in a table. A dead end like mask 7 has no effect: it marks no other mask.

#### Java code

```java title="Approach 4: a table over all sets (recommended)"
import java.util.Arrays;

class Solution {
    public boolean canPartitionKSubsets(int[] nums, int k) {
        int n = nums.length;
        int total = Arrays.stream(nums).sum();
        if (total % k != 0) {
            return false;
        }
        int target = total / k;
        int all = (1 << n) - 1;
        boolean[] reachable = new boolean[all + 1];
        int[] sum = new int[all + 1];            // sum[mask]: sum of the numbers in mask
        reachable[0] = true;
        for (int mask = 0; mask < all; mask++) {
            if (!reachable[mask]) {
                continue;
            }
            int open = sum[mask] % target;       // what lies in the bucket being filled
            for (int i = 0; i < n; i++) {
                if ((mask & (1 << i)) == 0 && open + nums[i] <= target) {
                    int next = mask | (1 << i);
                    reachable[next] = true;
                    sum[next] = sum[mask] + nums[i];
                }
            }
        }
        return reachable[all];
    }
}
```

#### Time complexity

**O(n · 2^n)**: the outer loop has 2^n − 1 rounds, the inner one n. For n = 16 that is about a million simple steps, for every k and every input. At a rough 10^8 steps per second, that is around a hundredth of a second.

#### Space complexity

**O(2^n)**: a `boolean` and an `int` per mask, about 330 KB for n = 16. The sum could also be stored without the boolean, with −1 for "not reachable".

#### The bridge to the next approach

> "This is the version with the best guarantee. There is one more that people often write, because it's closest to the first idea: keep all buckets open, but cut the copies. It's worth knowing when it is good and when it isn't."

### Alternative: every number chooses a group, with pruning

This is Approach 1 with three rules: largest number first, never above the target, and skip a bucket that has the same sum as an earlier one. It needs only O(n + k) memory. Pick it when n is larger than about 25, so that a table over all sets no longer fits, or when the assignment itself is wanted. The page [[nc-matchsticks-to-square|Matchsticks to Square]] develops it step by step for k = 4.

#### What I say out loud

> "Each number, from large to small, tries the buckets. I skip a bucket if the number doesn't fit, or if an earlier bucket has the same sum, because that would be the same situation again. It's short and usually fast. But I can't give a good bound."

#### Intuition

If two buckets hold the same sum, they are interchangeable for everything that comes later. So a number has to try only one of them. At the start, all buckets are empty, and the first number tries one instead of k.

```text
target 10, numbers 5 4 3 3 3 2

5 | -         5 into the first bucket (the second is empty too: same case)
5 4 | -       4
5 4 | 3       3 does not fit on the left
5 4 | 3 3 3   9 and 9, the 2 fits nowhere: undo 3, 3, 3 and 4
5 | 4         4 moves to the second bucket
5 3 | 4 3 3   8 and 10
5 3 2 | 4 3 3 done
```

#### Algorithm

1. Check divisibility, and sort a copy.
2. Place the numbers from the last index down. For each bucket: skip it if the number does not fit or if an earlier bucket has the same sum.
3. Otherwise add, recurse, and subtract again after a failure.

#### Why it is correct

Every assignment is covered up to the names of the buckets. A skipped bucket has a twin with the same sum that was tried before and failed. If all numbers are placed, no bucket is above the target, and the total is k targets, so all are exactly full.

#### Dry run

Target 10, sorted numbers from the end: 5, 4, 3, 3, 3, 2.

| Step | Number | What happens | Sums |
|---|---|---|---|
| 1 | 5 | bucket 0 | 5, 0 |
| 2 | 4 | bucket 0 | 9, 0 |
| 3–5 | 3, 3, 3 | bucket 0 is too full, all into bucket 1 | 9, 9 |
| 6 | 2 | fits nowhere | 9, 9 |
| 7 | 3, 3, 3 | undo one after the other, no other bucket | 9, 0 |
| 8 | 4 | undo, then bucket 1 | 5, 4 |
| 9 | 3 | bucket 0 | 8, 4 |
| 10 | 3, 3 | bucket 0 is too full, both into bucket 1 | 8, 10 |
| 11 | 2 | bucket 0: all placed, `true` | 10, 10 |

11 calls with 4 undos.

#### Java code

```java title="Alternative: every number chooses a group, with pruning"
import java.util.Arrays;

class Solution {
    public boolean canPartitionKSubsets(int[] nums, int k) {
        int sum = Arrays.stream(nums).sum();
        if (sum % k != 0) {
            return false;
        }
        int[] sorted = nums.clone();
        Arrays.sort(sorted);
        return assign(sorted, sorted.length - 1, new int[k], sum / k);
    }

    /** Puts sorted[i], then sorted[i - 1], … into buckets: largest first. */
    private static boolean assign(int[] sorted, int i, int[] buckets, int target) {
        if (i < 0) {
            return true;
        }
        for (int b = 0; b < buckets.length; b++) {
            if (buckets[b] + sorted[i] > target || sameAsEarlier(buckets, b)) {
                continue;
            }
            buckets[b] += sorted[i];
            if (assign(sorted, i - 1, buckets, target)) {
                return true;
            }
            buckets[b] -= sorted[i];
        }
        return false;
    }

    private static boolean sameAsEarlier(int[] buckets, int b) {
        for (int j = 0; j < b; j++) {
            if (buckets[j] == buckets[b]) {
                return true;
            }
        }
        return false;
    }
}
```

#### Time complexity

**O(k² · k^n)** in the worst case, counting up to k comparisons for each of the k buckets in a call. The real number of calls depends on the input, and it varies a lot. These are the calls I counted on three impossible inputs with 16 numbers. For Approach 4, I give the number of reachable sets.

| Input | Approach 2 | Approach 3 | Approach 4 | Alternative |
|---|---|---|---|---|
| k = 7: 9, 3, 5, 7, 5, 10, 12, 12, 5, 12, 3, 11, 12, 6, 8, 6 | 105 | 57,510 | 16,988 | 98 |
| k = 5: 149, 179, 176, 180, 157, 194, 176, 185, 199, 147, 195, 162, 174, 158, 188, 181 | 309 | 6,533 | 2,313 | 2,026,997 |
| k = 2: 5766, 8691, 8891, 8699, 9251, 6731, 9432, 9770, 9668, 9174, 9724, 8378, 6649, 5731, 5449, 8834 | 12,511 | 210,681 | 32,768 | 8,754 |

In the second line, even the four smallest numbers together are above the target of 560. So a bucket holds at most three numbers, and five buckets hold 15 of the 16. The Alternative does not see that. It keeps five half-full buckets and tries millions of combinations. Approach 2 asks for a sum of exactly 560 at the first bucket, and few triples have it.

#### Space complexity

**O(n + k)**: a sorted copy, k sums and at most n + 1 waiting calls.

## 5. Comparison table

n is the number of values, at most 16. k is the number of groups. Nothing here depends on chance, so expected and worst case have the same bound.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Every number chooses a group (too slow for large k) | O(k · k^n) | O(k · k^n) | O(n + k) |
| 2. Fill one group after the other | O(n · k^n), few calls in practice | O(n · k^n) | O(n + k) |
| 3. Remember the sets that failed | O(n · 2^n) | O(n · 2^n) | O(2^n) |
| 4. A table over all sets | O(n · 2^n) | O(n · 2^n) | O(2^n) |
| Alternative: a group for each number, with pruning | O(k² · k^n), varies a lot | O(k² · k^n) | O(n + k) |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Every number chooses a group | Follows the question word for word | k^n | As the first sentence, and to test the others |
| 2. Fill one group after the other | The fewest calls overall on my test inputs; little memory | More code, with an undo and three rules; no good bound | When n is too large for a table over sets |
| 3. Remember the sets that failed | Guaranteed bound; grows out of a plain recursion | You must explain why the sum is not part of the memory | If you think in recursions |
| 4. A table over all sets | Guaranteed bound; short; no recursion, no undo | Looks at many sets that a clever search would skip | The answer |
| Alternative | Short; gives the assignment directly | Sometimes millions of calls | As a second search method for larger n |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 4. It has a guarantee that does not depend on k, and it is about 25 lines without recursion. Get there through Approach 2 in words, because the idea "one bucket after the other" is what makes the state small.

**Is it optimal?** It is the best bound on this page. No polynomial algorithm is known: already for k = 2 the question is NP-complete.

**When is another one better?** On my test inputs, Approach 2 makes far fewer calls than the table has entries. For n = 30, the table would need 2^30 entries, and only a search is left. For n ≤ 16, a million steps are nothing, and the guarantee is worth more.

**When to stop:** when you have the table, a trace, and the explanation why the set is the whole state. The pruning rules from Approach 2 are not needed in it.

## 7. Interview script: code it and test it

### What I say while coding

> "First the total and the check for divisibility. This check is needed for a correct answer. It's not only a shortcut."

> "`all` is the mask with n ones. The arrays have one entry per mask, so the size is `all + 1`."

> "`reachable[0]` is `true`. The loop goes up to the last mask before the full one, because nothing can be added to the full one."

> "For a reachable mask, I compute the open sum: sum modulo target. The target is at least 1, because all values are positive, so I never divide by zero."

> "Then all numbers that are not in the mask. If the number fits, I mark the next mask. Its sum doesn't depend on the way there, so it doesn't matter if I write it several times."

> "I don't sort, and I don't check for a number above the target. Such a number never fits, so the full mask stays unreachable."

### Testing out loud

**Normal case:** `[4, 2, 3, 5, 3, 3]`, k = 2. The masks 0, 1, 5, 21, 23, 31, 63 from the dry run. `true`.

**Example 1:** `[4, 3, 2, 3, 5, 2, 1]`, k = 4, target 5. 102 of 128 masks are reachable, and the full one is among them. `true`.

**Not divisible:** `[1, 2, 3, 4]`, k = 3. 10 % 3 is 1: `false`.

**k = 1:** `[7]`. The target is 7. From mask 0, the 7 fits exactly, and mask 1 is the full mask: `true`. With one group, nothing can be overfilled, so it's always `true`.

**k = n:** `[6, 6, 6]`, k = 3, target 6. Each number fills a bucket at once, the open sum is always 0. All 8 masks are reachable: `true`.

**A number above the target:** `[1, 1, 6]`, k = 2, target 4. The two 1s can be used, masks 1, 2 and 3. The 6 never fits. Mask 7 is not reachable: `false`.

**Divisible, but impossible:** `[6, 6, 9]`, k = 3, target 7. After one 6, the open sum is 6, and nothing fits. Three masks are reachable: 0, 1 and 2. `false`. For `[2, 2, 2, 2, 3, 4, 5]`, k = 4, target 5, the 4 needs a 1. 62 of 128 masks are reachable, not the full one: `false`.

**Largest total:** four times each of 9,997, 9,998, 9,999 and 10,000 with k = 2. The total is 159,976 and the target 79,988. `true`, with 54,722 reachable masks. No sum comes near the limit of `int`.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 3 min | Every number used, positive, target = total / k |
| Example by hand | 3 min | One where the largest numbers don't belong together |
| Search in words | 6 min | k^n, then one bucket after the other |
| The state | 6 min | Same set, same future; open sum = sum % target |
| Code | 7 min | The table over masks |
| Trace | 5 min | The way through the masks, one `false` case |
| Challenges and follow-ups | the rest, about 15 min | Return the groups, larger n, bounds |

**Where the time should go:** the state. If you can say why the open sum is not a second dimension, the code is a double loop.

**If you get stuck:**

1. Write the plain search with one bucket at a time. It is correct, and it is a good base.
2. If bit operations slow you down, talk about "the set of used numbers" and use the bits only in the code.
3. If you are not sure whether the open sum belongs to the state, take two orders of the same numbers and compute it for both.
4. If you run out of time, give the recursion with memory. It has the same bound as the table.

## 9. Interviewer challenges

### About correctness

#### Two ways can lead to the same set. Why can't they have different open sums?

**What they are testing:** whether you understand your state or copied it.

**How to reason:** write the sum of the set as full buckets plus the rest.

**What I say:** "Buckets are closed only when they hold exactly the target. So the sum of the used numbers is some number of targets plus the open sum, and the open sum is smaller than the target. Such a split of a number is unique. It's division with remainder. So the set determines the open sum."

**Nuance:** what may differ is which numbers lie in the open bucket. With target 5 and the used numbers 1, 1, 2, 3, the full bucket can be 2 + 3 with 1 + 1 open, or 3 + 1 + 1 with 2 open. The open sum is 2 both times. Later steps only ask for the open sum and the unused numbers, so the difference has no effect.

#### Why does the greedy method fail? You sort the numbers anyway.

**What they are testing:** whether you can give a counterexample instead of a feeling.

**How to reason:** find a case in which the largest number that fits leaves a gap that nothing fills.

**What I say:** "`[4, 2, 3, 5, 3, 3]` with two groups of 10. The largest first gives 5 + 4 = 9, and no 1 is left. But 5 + 3 + 2 and 4 + 3 + 3 work. I ran the greedy version, and it returns `false`. A choice that fits now can take a number that is needed elsewhere."

**Nuance:** one greedy decision in Approach 2 is safe: the largest free number starts the next bucket. It is safe because this number must go into some bucket and the empty ones are all alike. Its partners are what has to be tried.

### About complexity

#### Why doesn't k appear in your running time?

**What they are testing:** whether you can read the bound off the code.

**How to reason:** look for k in the loops. It is used once, to compute the target.

**What I say:** "The table has one entry per set of numbers, and each entry tries n numbers. How many buckets are full follows from the sum, so I don't store it. A different k changes the target, and so which sets are reachable, but not the size of the table."

**Nuance:** in the approach in which the numbers choose the buckets, k is in the base. That is the reason for turning it around.

#### Is the table faster than the search?

**What they are testing:** honesty about bounds and measurements.

**How to reason:** compare the guarantee and the counts.

**What I say:** "Not on most inputs. On my three impossible test inputs, the search that fills bucket after bucket made between 105 and 12,511 calls. The table always goes through 65,536 masks. But for the search I can't prove a bound near that. For the table I can, and a million steps is fast."

**Nuance:** if speed on typical inputs is important, the search is the better choice. You can also combine both: Approach 2, plus a memory of the sets that failed at a moment when a bucket was full.

## 10. Follow-up questions the interviewer might ask

**"Return the groups."**
Store for each reachable mask the number that was added last. At the end, start at the full mask and remove that number again and again. Going back, a group is complete each time the sum of the remaining mask is a multiple of the target. O(n · 2^n) time, O(2^n) memory.

**"The groups may have different sums, but none above a limit C. How few groups do you need?"**
Now the open sum no longer follows from the set, because groups may be closed early. Store the best pair for each set: fewest groups, and among these the smallest open sum. Still O(n · 2^n) time and O(2^n) memory. That is [[cses-elevator-rides|Elevator Rides]].

**"Negative numbers are allowed."**
Then "too big" is no longer final, because a negative number may repair it. Compute the sum of every subset. A set can be split into groups if it has a subset with the target sum and the rest can be split. Going through the subsets of all sets takes O(3^n) time, about 43 million steps for n = 16, and O(2^n) memory. You also have to ask about empty groups, since the target can be 0.

**"n is 30."**
A table with 2^30 entries is too large for most machines. Use Approach 2 with its rules. There is no guarantee, so agree on what should happen if it takes too long. For k = 2, splitting the numbers into two halves and combining their subset sums takes O(2^(n/2) · n) time and O(2^(n/2)) memory, as in [[cses-meet-in-the-middle|Meet in the Middle]].

**"The values are small and k is 2."**
Then a table over sums is better: which sums can be reached with some of the numbers? O(n · total) time and O(total) memory, as in [[nc-partition-equal-subset-sum|Partition Equal Subset Sum]]. This works for large n.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Always taking the largest number that fits.** It returns `false` for `[4, 2, 3, 5, 3, 3]` with k = 2.
- **Putting the open sum into the memory key.** It is not wrong, but the table gets a second dimension that never holds two different values for one set.
- **Remembering results by the sum only.** Two different sets can have the same sum and leave different numbers.

### Implementation mistakes

Every result below comes from running the mistake.

> [!MISTAKE] No check for divisibility in the table
> `[1, 1, 1, 1]` with k = 3 gives `true`. The target becomes 4 / 3 = 1 after rounding down, and the table fills four buckets of 1. Approach 3 has the same problem.

> [!MISTAKE] Not starting from the largest number again when a new bucket opens
> If Approach 2 passes on `from` instead of the last index, Example 1 gives `false`. The numbers that the first bucket skipped are never looked at again.

- **Forgetting to unmark a number in Approach 2:** `[4, 4, 5, 5, 6, 6, 7, 7, 7]` with k = 3 gives `false`. The groups 7 + 6 + 4, 7 + 6 + 4 and 7 + 5 + 5 exist. The small example with k = 2 still comes out right, so it does not reveal the bug.
- **Leaving out `% target`:** after the first full bucket nothing fits any more. Example 1 gives `false`, while k = 1 is still right.
- **Using `<` instead of `≤` in the check:** no bucket ever gets full. Even `[7]` with k = 1 gives `false`.

## 12. Pattern recognition

**The pattern:** search over sets. If different orders of using the same items lead to the same future, make the set of used items the state.

**Signals in the problem statement:**

- n ≤ 16 or n ≤ 20, while the values or the number of groups may be large.
- Every item is used exactly once.
- Groups with a fixed sum, so that they can be filled one after the other.
- The order in which items were used is forgotten in the end.

**Related problems in this list:**

- [[nc-matchsticks-to-square|Matchsticks to Square]]: the case k = 4, solved with a pruned search.
- [[cses-elevator-rides|Elevator Rides]]: a capacity instead of an exact sum, so the state needs a little more.
- [[cses-hamiltonian-flights|Hamiltonian Flights]]: the state is a set plus the last item, because there the last item matters.
- [[nc-partition-equal-subset-sum|Partition Equal Subset Sum]]: k = 2 with small values.
- [[cses-apple-division|Apple Division]]: k = 2, as close as possible.

**Takeaway:** write down everything your recursion passes along. Then cross out what follows from the rest. What is left is the state.

## 13. 60-second revision card

**Key insight:** fill the buckets one after the other. The set of used numbers determines the open sum: sum of the set % target. So a table over the 2^n sets is enough.

**Invariant:** `reachable[mask]` means that these numbers can be put down in some order without overfilling a bucket.

**Complexity:** O(n · 2^n) time, O(2^n) memory, for every k.

**Code skeleton:**

```java title="Partition into k groups: reachable sets" fragment="public boolean canPartitionKSubsets(int[] nums, int k)"
int n = nums.length, total = Arrays.stream(nums).sum();
if (total % k != 0) return false;
int target = total / k, all = (1 << n) - 1;
int[] sum = new int[all + 1];
Arrays.fill(sum, -1);                                // -1: not reachable
sum[0] = 0;
for (int mask = 0; mask < all; mask++) {
    if (sum[mask] == -1) continue;
    for (int i = 0; i < n; i++) {
        boolean free = (mask & (1 << i)) == 0;
        if (free && sum[mask] % target + nums[i] <= target) {
            sum[mask | (1 << i)] = sum[mask] + nums[i];
        }
    }
}
return sum[all] != -1;
```

**Main traps:**

- Check the divisibility first. Without it, the table gives wrong answers.
- The open sum is the sum modulo the target.
- A bucket may be exactly full: `<=`.
- Greedy choices need a way back.

**What to say in one breath:** "Each group must have the sum total divided by k. I fill the groups one after the other, so the state is only the set of used numbers, because the open sum is the set's sum modulo the target. From each reachable set I add every number that still fits. The answer is whether the full set is reachable. That's n times 2 to the n, for every k."
