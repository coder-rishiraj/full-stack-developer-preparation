---
problemId: nc-find-the-duplicate-number
title: Find The Duplicate Number
source: neetcode
sourceUrl: https://leetcode.com/problems/find-the-duplicate-number/
difficulty: medium
patterns: [linked-list, fast-slow-pointers, binary-search, bit-manipulation]
relatedLessons: [a4-cycle-detection, a4-fast-slow-pointers, a3-binary-search-on-answer, a2-frequency-counting, a13-set-bit]
companies: []
timeToSolve: 30
---

## 1. Problem restatement

You get an array `nums` with n + 1 integers. Every value lies between 1 and n. One value appears two or more times, and every other value that appears does so only once. Return the value that repeats.

Two rules make this harder than it looks. You may **not modify** `nums`, and you may use only **constant extra space**: a fixed number of variables, whatever n is.

**Example 1**

- Input: `nums = [1, 3, 4, 2, 2]`
- Output: `2`
- Why: here n = 4. The values 1, 3 and 4 appear once, and 2 appears twice.

**Example 2**

- Input: `nums = [3, 1, 3, 4, 2]`
- Output: `3`
- Why: the 3 is at index 0 and at index 2.

**Example 3**

- Input: `nums = [3, 3, 3, 3, 3]`
- Output: `3`
- Why: the repeated value may appear more than twice. Then some values from 1 to n are missing, here 1, 2 and 4.

**What the problem statement guarantees**

- 1 ≤ n ≤ 10^5, and `nums.length` is n + 1.
- 1 ≤ `nums[i]` ≤ n.
- Exactly one value repeats. It appears two or more times.

The statement also asks two follow-up questions. How can you prove that at least one value must repeat? And can you solve the problem in linear time?

## 2. Practice first: try it before reading on

If you have not solved this problem yourself yet, stop here. Finding the repeated value is easy. Finding it under both rules is the exercise. Everything below this section stays hidden until you ask for it.

**How to practise**

1. Set a timer for 30 minutes and talk out loud.
2. List every method you can think of, and write next to each one which rule it breaks.
3. Look at the odd facts in the statement: n + 1 numbers, all between 1 and n. Ask what they allow you to do.
4. Find a method that keeps both rules, even if it is not linear.
5. Trace your code on all three examples. Example 3 breaks many ideas.

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> Suppose nothing repeated. How many of the numbers could be 2 or smaller? Now count them in Example 1. What does the count tell you?

> [!HINT] Hint 2: the kind of tool you need
> That count lets you halve the range of possible values again and again. For linear time, use the other odd fact: every value is also a valid index. So you can go from an index to the value there, and use that value as the next index. What shape does this walk have?

> [!HINT] Hint 3: almost the whole plan
> Start at index 0 and jump from i to `nums[i]`. The walk must go round in a cycle at some point. Two positions with the same value jump to the same place, and that place is where the cycle begins. Find the first position of the cycle with two walkers at different speeds, and then with two walkers at the same speed.

**Check yourself before revealing the walkthrough**

- [ ] My method returns 3 for `[3, 3, 3, 3, 3]`
- [ ] It never writes to `nums` and never creates an array
- [ ] I can prove that a repeated value must exist
- [ ] If I start a walk at index 0, I can say why that is a safe start
- [ ] I can state the time, the space, and why the method cannot miss the answer

## 3. Interview script: understand the problem (≈3 min)

**Me:** I have n + 1 numbers, all between 1 and n, and I return the one that repeats. Is it exactly one value that repeats?

**Interviewer:** Exactly one.

**Me:** Exactly twice?

**Interviewer:** No. It can appear twice or more often.

**Me:** Good that I asked. Then the array isn't "1 to n plus one extra number". With `[3, 3, 3, 3, 3]`, the values 1, 2 and 4 are missing. So I can't take the sum and subtract 1 + 2 + … + n.

**Interviewer:** Right.

**Me:** May I sort the array, or change it for a moment and put it back?

**Interviewer:** No. Treat it as read-only. And use constant extra space.

**Me:** So no copy, no hash set, no boolean array. How long can it be?

**Interviewer:** n is up to 10^5.

**Me:** Then a quadratic method means about 5 × 10^9 pairs, and that's too slow. Let me look at why a repeat must exist. There are n + 1 positions and only n possible values. If all values were different, there would be n + 1 different values from a set of n, and that's impossible. So at least two positions share a value.

**Interviewer:** Yes. That is the pigeonhole principle.

**Me:** Let me do Example 1 by hand: 1, 3, 4, 2, 2. How many numbers are 2 or smaller? The 1 and the two 2s, so three. But only two different values, 1 and 2, are that small. So one of them must repeat. That's a way to locate the answer by counting. I'll keep it in mind.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| n + 1 numbers, each from 1 to n | A repeat must exist. Every value is also a valid index of the array, since the indices are 0 to n. |
| No value is 0 | Index 0 is never named by a value. This becomes important in Approach 6. |
| Exactly one value repeats, two or more times | There is one answer. But sum and XOR tricks fail when it appears three times or more. |
| `nums` must not be modified | No sorting in place, no swapping, no marks. |
| Only constant extra space | No copy, no set, no counting array. |
| 1 ≤ n ≤ 10^5 | O(n²) is too slow. O(n log n) is about 1.7 × 10^6 steps, which is fine. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| Changing the array and restoring it also counts as modifying | Approach 4 is out, even with a repair step. |
| The value can appear many times | I test with `[3, 3, 3, 3, 3]`. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| A few `int` variables count as constant space | An `int` is large enough for every index and count here. |
| If the promise is broken, any behaviour is acceptable | Approaches 1 to 4 throw an exception. Approaches 5 and 6 would return some number, since they rely on the promise. |

### Edge cases I will keep in mind

- n = 1: the array is `[1, 1]`.
- All numbers are equal: `[3, 3, 3, 3, 3]`.
- The repeated value is 1, the smallest possible, or n, the largest.
- Three or more copies, with some other value missing: `[2, 1, 2, 4, 2]`.
- A position that holds its own index: `[3, 1, 3, 2]` has a 1 at index 1.

## 4. Think out loud: from first idea to best solution

> "Pairs first: allowed, but quadratic. Then I buy speed by breaking a rule: sort a copy, or keep a seen array. If the memory must go, I can put the marks into the array, but that's writing. To keep both rules, I search over the values instead of the positions: count how many numbers are at most mid, and halve the range. That's n log n. For linear time, I read the array as a linked list, and the duplicate is where its cycle starts."

### Approach 1: Compare all pairs (too slow)

#### What I say out loud

> "For each position, I look at all later positions for the same value. It keeps both rules, but it's quadratic, and with 10^5 numbers that's about 5 × 10^9 comparisons. It's my baseline."

#### Intuition

A repeated value means two positions with equal numbers. Checking every pair finds them for certain.

#### Algorithm

1. For each index `i`, look at every index `j > i`.
2. If `nums[j] == nums[i]`, return that value.

#### Why it is correct

- **Only valid answers:** the returned value was seen at two different positions.
- **Cannot miss it:** the repeated value has two positions p < q. When i = p, the inner loop reaches j = q.

#### Dry run

`nums = [1, 3, 4, 2, 2]`

| i | nums[i] | Later values compared | Result |
|---|---|---|---|
| 0 | 1 | 3, 4, 2, 2 | none equal |
| 1 | 3 | 4, 2, 2 | none equal |
| 2 | 4 | 2, 2 | none equal |
| 3 | 2 | 2 | equal: return 2 |

All 10 pairs were compared.

#### Java code

```java title="Approach 1: compare all pairs (too slow)"
class Solution {
    public int findDuplicate(int[] nums) {
        for (int i = 0; i < nums.length - 1; i++) {
            if (appearsLater(nums, i)) {
                return nums[i];
            }
        }
        throw new IllegalArgumentException("no value repeats");
    }

    private static boolean appearsLater(int[] nums, int i) {
        for (int j = i + 1; j < nums.length; j++) {
            if (nums[j] == nums[i]) {
                return true;
            }
        }
        return false;
    }
}
```

#### Time complexity

**O(n²)** in the worst case. There are n(n + 1)/2 pairs. For n = 10^5 that is 5,000,050,000. By the rough guide of 10^8 simple steps per second, this takes most of a minute.

#### Space complexity

**O(1)**: two indices.

#### The bridge to the next approach

> "For each number I search the whole rest of the array for an equal one. The search is long because equal numbers can be far apart. If they were next to each other, one pass over neighbours would do. Sorting puts equal numbers next to each other. I'm not allowed to sort `nums` itself, so I'd have to copy it first. That breaks the space rule, but let me see how fast it gets."

### Approach 2: Sort a copy (breaks the space rule)

#### What I say out loud

> "Copy, sort, and look for two equal neighbours. O(n log n). The copy costs O(n) memory. Sorting the original would save the copy but modify the input. So either way one rule is broken."

#### Intuition

In sorted order, equal values stand side by side, so only n neighbour pairs have to be checked.

#### Algorithm

1. Make a copy of `nums` and sort it.
2. Walk over it. When an element equals the one before it, return it.

#### Why it is correct

- **Only valid answers:** the copy holds the same numbers, so two equal neighbours are two copies of one value in `nums`.
- **Cannot miss it:** all copies of the repeated value form one block in sorted order, and a block of two or more contains an equal pair of neighbours.

#### Dry run

`nums = [1, 3, 4, 2, 2]`, sorted copy `[1, 2, 2, 3, 4]`.

| i | sorted[i − 1] | sorted[i] | Result |
|---|---|---|---|
| 1 | 1 | 2 | different |
| 2 | 2 | 2 | equal: return 2 |

#### Java code

```java title="Approach 2: sort a copy (breaks the space rule)"
import java.util.Arrays;

class Solution {
    public int findDuplicate(int[] nums) {
        int[] sorted = nums.clone();             // O(n) extra memory; nums stays as it is
        Arrays.sort(sorted);
        for (int i = 1; i < sorted.length; i++) {
            if (sorted[i] == sorted[i - 1]) {
                return sorted[i];
            }
        }
        throw new IllegalArgumentException("no value repeats");
    }
}
```

#### Time complexity

**O(n log n)**: the sort dominates the pass over the neighbours. For `int` arrays, current Java versions use a quicksort variant with a fallback for bad cases. That is implementation behaviour. For n = 10^5, n log₂ n is about 1.7 × 10^6.

#### Space complexity

**O(n)** for the copy, 400 KB at n = 10^5. This breaks the rule.

#### The bridge to the next approach

> "I paid for a complete order, but I only asked one question: have I seen this value before? The order of the other values doesn't matter. If I'm using O(n) memory anyway, I can use it better: one box per possible value. The values are 1 to n, so the value itself is the box number, and I don't even need hashing."

### Approach 3: Seen array (breaks the space rule)

#### What I say out loud

> "A boolean array with one slot per value. I walk through `nums`. If the slot is already true, this is the duplicate. Otherwise I set it. O(n) time, O(n) memory. A `HashSet` does the same with more overhead."

#### Intuition

The values are small and dense: 1 to n. So a plain array can replace a hash set, and a value is its own address. This is the idea of [[a2-frequency-counting|frequency counting]], with one bit per value.

#### Algorithm

1. Create `seen` with slots 0 to n, all `false`.
2. For each value: if `seen[value]` is `true`, return the value. Otherwise set it to `true`.

#### Why it is correct

**Invariant:** before a number is processed, `seen[v]` is `true` exactly for the values v that occurred earlier.

- **Only valid answers:** the returned value occurred earlier and occurs now.
- **Cannot miss it:** the second copy of the repeated value finds its slot set.

#### Dry run

`nums = [1, 3, 4, 2, 2]`

| i | value | Values already seen | Action |
|---|---|---|---|
| 0 | 1 | none | set slot 1 |
| 1 | 3 | 1 | set slot 3 |
| 2 | 4 | 1, 3 | set slot 4 |
| 3 | 2 | 1, 3, 4 | set slot 2 |
| 4 | 2 | 1, 2, 3, 4 | slot 2 is set: return 2 |

#### Java code

```java title="Approach 3: seen array (breaks the space rule)"
class Solution {
    public int findDuplicate(int[] nums) {
        boolean[] seen = new boolean[nums.length];   // slots 0..n; slot 0 stays unused
        for (int value : nums) {
            if (seen[value]) {
                return value;
            }
            seen[value] = true;
        }
        throw new IllegalArgumentException("no value repeats");
    }
}
```

#### Time complexity

**O(n)** in the worst case: one pass with one read and one write per number. With a `HashSet` it would be O(n) expected.

#### Space complexity

**O(n)**: n + 1 booleans, about 100 KB at n = 10^5. This breaks the rule.

#### The bridge to the next approach

> "This is linear. The only problem is the extra array. It has n + 1 slots, numbered 0 to n. And `nums` also has n + 1 slots, numbered 0 to n. All its numbers are positive, so their signs carry no information. I could use the sign of `nums[v]` as the flag for value v. That removes the array, but it writes to the input."

### Approach 4: Mark by sign (breaks the no-modification rule)

#### What I say out loud

> "To mark value v, I make `nums[v]` negative. If it's already negative, I've seen v before. O(n) time, O(1) extra space. It's the usual trick when writing is allowed. Here it isn't, so I mention it and move on."

#### Intuition

Slot v of the array now has two jobs. Its absolute value is still the original number, and its sign says whether the value v has occurred.

```text
index        0   1   2   3   4
start        1   3   4   2   2
value 1      1  -3   4   2   2      mark slot 1
value 3      1  -3   4  -2   2      mark slot 3
value 4      1  -3   4  -2  -2      mark slot 4
value 2      1  -3  -4  -2  -2      mark slot 2
value 2      1  -3  -4  -2  -2      slot 2 is negative already: return 2
```

Notice that slot 0 never changes, because no value is 0. Notice also that the array is damaged at the end. Taking absolute values would repair it, but the rule says no modification, and another reader could see the marks in between.

#### Algorithm

1. For each index `i`, take `value = |nums[i]|`, since the number may already carry a mark.
2. If `nums[value]` is negative, return `value`.
3. Otherwise make `nums[value]` negative.

#### Why it is correct

**Invariant:** `nums[v]` is negative exactly if v occurred at an earlier index, and |`nums[v]`| is always the original number.

- **Only valid answers:** a negative slot means that the value occurred earlier, and it occurs again now.
- **Cannot miss it:** the second copy finds the mark of the first. All values are from 1 to n, so every slot exists.

#### Dry run

`nums = [1, 3, 4, 2, 2]`

| i | nums[i] | value | nums[value] | Action |
|---|---|---|---|---|
| 0 | 1 | 1 | 3 | make slot 1 negative |
| 1 | −3 | 3 | 2 | make slot 3 negative |
| 2 | 4 | 4 | 2 | make slot 4 negative |
| 3 | −2 | 2 | 4 | make slot 2 negative |
| 4 | −2 | 2 | −4 | negative: return 2 |

At i = 1, 3 and 4 the number read is already negative. That is why the absolute value is needed.

#### Java code

```java title="Approach 4: mark by sign (breaks the no-modification rule)"
class Solution {
    public int findDuplicate(int[] nums) {
        for (int i = 0; i < nums.length; i++) {
            int value = Math.abs(nums[i]);       // the sign may already carry a mark
            if (!markSeen(nums, value)) {
                return value;
            }
        }
        throw new IllegalArgumentException("no value repeats");
    }

    /** Marks value by making nums[value] negative. Returns false if it was marked before. */
    private static boolean markSeen(int[] nums, int value) {
        if (nums[value] < 0) {
            return false;
        }
        nums[value] = -nums[value];              // this write breaks the statement's rule
        return true;
    }
}
```

#### Time complexity

**O(n)** in the worst case: one pass, constant work per number.

#### Space complexity

**O(1)** extra. The marks live in the input, and that is the rule it breaks. The same is true for sorting the values into place by swapping, the method of [[nc-first-missing-positive|First Missing Positive]].

#### The bridge to the next approach

> "Every fast method so far remembers which values it has seen. That takes n bits, either in a new array or hidden in the old one. With read-only input and constant memory, I can't remember that at all. So I need a question that I can answer by reading the whole array and keeping one number. A count is such a question. At the start I noticed: three numbers were at most 2, but only two different values are that small. So a count can tell me in which half of the values the duplicate lies. Then I halve again. That's a binary search, not over positions but over the values 1 to n."

### Approach 5: Binary search on the value

#### What I say out loud

> "The answer is a value between 1 and n. I take the middle value, mid, and count how many numbers are at most mid. If nothing small repeats, there are at most mid of them, one per value. If I count more than mid, a small value repeats, and the answer is at most mid. Otherwise it's above mid. That's 17 passes for n = 10^5. Both rules are kept."

#### Intuition

Think of mid boxes labelled 1 to mid. Every number that is at most mid goes into its box. If there are more numbers than boxes, some box holds two.

The array is not sorted, and that doesn't matter. The search runs over the possible answers, which are 1, 2, …, n in order. This is [[a3-binary-search-on-answer|binary search on the answer]].

```text
nums = [1, 3, 4, 2, 2]        candidates 1..4

mid = 2    numbers <= 2:  1, 2, 2   3 numbers for 2 boxes   too many
           candidates 1..2
mid = 1    numbers <= 1:  1         1 number for 1 box      fits
           candidates 2..2          the answer is 2
```

Notice that the array never changes and is never cut. Only the range of candidates gets smaller.

#### Algorithm

1. `low = 1`, `high = n`.
2. While `low < high`:
   - `mid` = the middle, rounded down;
   - count the numbers that are at most `mid`, over the whole array;
   - if the count is above `mid`, set `high = mid`; otherwise set `low = mid + 1`.
3. Return `low`.

#### Why it is correct

**Invariant:** the repeated value d is in [`low`, `high`].

The step is right if "count above mid" means exactly "d ≤ mid". Check both directions:

- **If d > mid,** each value from 1 to mid appears at most once. So the count is at most mid.
- **If d ≤ mid,** each value from mid + 1 to n appears at most once. So at most n − mid numbers are above mid. There are n + 1 numbers in total, so at least (n + 1) − (n − mid) = mid + 1 are at most mid. The count is above mid.

This also covers three or more copies with missing values, because nothing in it assumes exactly two. Each step makes the range smaller. When one candidate is left, it is d.

#### Dry run

`nums = [1, 3, 4, 2, 2]`, n = 4.

| low | high | mid | Numbers ≤ mid | Decision |
|---|---|---|---|---|
| 1 | 4 | 2 | 3 | 3 > 2, so `high = 2` |
| 1 | 2 | 1 | 1 | 1 is not above 1, so `low = 2` |
| 2 | 2 | | | one candidate left: return 2 |

#### Java code

```java title="Approach 5: binary search on the value"
class Solution {
    public int findDuplicate(int[] nums) {
        int low = 1;
        int high = nums.length - 1;              // n, the largest possible value
        while (low < high) {
            int mid = low + (high - low) / 2;
            if (countUpTo(nums, mid) > mid) {
                high = mid;                      // too many small values: the duplicate is <= mid
            } else {
                low = mid + 1;                   // the small values fit: the duplicate is > mid
            }
        }
        return low;
    }

    private static int countUpTo(int[] nums, int limit) {
        int count = 0;
        for (int value : nums) {
            if (value <= limit) {
                count++;
            }
        }
        return count;
    }
}
```

#### Time complexity

**O(n log n)** in every case. The range of n candidates is halved each time, so there are at most ⌈log₂ n⌉ rounds, 17 for n = 10^5. Each round reads all n + 1 numbers. That is about 1.7 × 10^6 steps, a small part of a second.

#### Space complexity

**O(1)**: four variables and one counter. The array is only read.

#### The bridge to the next approach

> "Both rules hold now. The price is the log factor: I read the whole array 17 times, and from each pass I keep one bit, 'lower half' or 'upper half'. To be linear, I need a pass that uses the positions as well. What do I know about positions? Every value is between 1 and n, so every value is a valid index. I can jump: from index i to index `nums[i]`, and on from there. Each index has exactly one jump. That's a linked list, where `nums[i]` is the `next` of node i. And two positions with the same value jump to the same node. In a linked list, a node with two incoming links is where a tail meets a cycle."

### Approach 6: Floyd's cycle entry (recommended)

#### What I say out loud

> "I read index i as a node, and `nums[i]` as its next link. Starting at index 0, the walk never leaves the array and never ends, so it runs into a cycle. No value is 0, so nothing links back to index 0, and the start is outside the cycle. So the first node of the cycle has two incoming links: one from the tail and one from the cycle. Two indices with the same value. So its number is the duplicate. Floyd's algorithm finds that node in O(n) time with two variables."

#### Intuition

Draw the jumps for Example 1.

```text
index i     0   1   2   3   4
nums[i]     1   3   4   2   2

walk from index 0:    0 -> 1 -> 3 -> 2 -> 4 -> 2 -> 4 -> ...
```

```mermaid title="Example 1: index i links to index nums[i]"
flowchart LR
    A["index 0"] -->|"nums[0] = 1"| B["index 1"]
    B -->|"nums[1] = 3"| C["index 3"]
    C -->|"nums[3] = 2"| D["index 2"]
    D -->|"nums[2] = 4"| E["index 4"]
    E -->|"nums[4] = 2"| D
```

Notice index 2: two arrows arrive there. They come from index 3 and index 4, and these are the two positions that hold the value 2. **A node with two incoming arrows is a value that occurs twice.** So the first node of the cycle, its **entry**, is the answer.

**Why index 0 is a safe start.** An arrow arrives at index v only if some number equals v. No number is 0, so no arrow arrives at index 0. A node in a cycle always has an incoming arrow. So index 0 is not in a cycle, and at least one step of tail comes before the entry. Without that, the entry would have only one arrow, and the argument would fail.

**How to find the entry.** Phase 1 is the method of [[nc-linked-list-cycle|Linked List Cycle]]: `slow` makes one jump per round and `fast` two, until they meet. Phase 2 starts a new walker at index 0 and lets `slow` go on from the meeting point. Both make one jump at a time. They meet at the entry. The next part explains why.

#### Algorithm

1. `slow = fast = 0`. Repeat: `slow = nums[slow]`, `fast = nums[nums[fast]]`, until they are equal.
2. `entry = 0`. While `entry != slow`: `entry = nums[entry]`, `slow = nums[slow]`.
3. Return `entry`.

#### Why it is correct

Let L be the number of jumps from index 0 to the entry, and C the number of nodes in the cycle.

**The walk has a cycle.** It never ends, because every value is a valid index. There are only n + 1 indices, so one of them comes again.

**The pointers meet (phase 1).** After L rounds, both are in the cycle. From then on, the distance from `fast` forward to `slow` drops by 1 per round, so it reaches 0.

**What the meeting tells us.** Say they meet after k rounds. `slow` made k jumps and `fast` 2k. They are on the same node of the cycle, so the extra k jumps of `fast` are a whole number of laps. So **k is a multiple of C**.

**Phase 2 ends at the entry.**

- The new walker reaches the entry after L jumps, by the definition of L.
- `slow` has made k jumps already. After L more, it has made k + L. The first L of them lead to the entry, and the other k are whole laps, which lead back to the entry. So `slow` is at the entry as well.
- They cannot meet earlier. Before jump L, the new walker is on the tail, and `slow` is always in the cycle.

**The entry is the duplicate.** L is at least 1, because index 0 is not in the cycle. So the entry is reached from the last tail index and also from the last cycle index. These are two different indices, one outside the cycle and one inside, and both hold the entry's number. So that number occurs at least twice, and only one value does.

```text
     tail, L jumps               cycle, C jumps
  0 -> ... -> t  ->  E -> ... -> M -> ... -> c
                     ^                       |
                     +-----------------------+

  nums[t] = E  and  nums[c] = E       t is outside the cycle, c inside
  k is a multiple of C:  L jumps from M end at E, like L jumps from 0
```

**The 25-second version to say to the interviewer:**

> "Index i points to index nums[i]. From 0 the walk must run into a cycle. Nothing points to 0, so there is a tail before the cycle. The cycle's entry is reached from the tail and from inside the cycle, so two positions hold that number: it's the duplicate. To find it, slow and fast meet after k rounds, where k is a whole number of laps. So a walker from the start and slow from the meeting point reach the entry after the same number of steps."

#### Dry run

`nums = [1, 3, 4, 2, 2]`, walk `0 -> 1 -> 3 -> 2 -> 4 -> 2 …`. Here L = 3 and C = 2.

Phase 1:

| Round | slow | fast | Same? |
|---|---|---|---|
| start | 0 | 0 | not compared yet |
| 1 | 1 | 3 | no |
| 2 | 3 | 4 (3 → 2 → 4) | no |
| 3 | 2 | 4 (4 → 2 → 4) | no |
| 4 | 4 | 4 (4 → 2 → 4) | yes: phase 2 |

They met after k = 4 rounds, which is two laps of 2. They met at index 4, and that is **not** the answer.

Phase 2:

| Step | entry | slow | Same? |
|---|---|---|---|
| start | 0 | 4 | no |
| 1 | 1 | 2 | no |
| 2 | 3 | 4 | no |
| 3 | 2 | 2 | yes: return 2 |

```text
phase 2     0 -> 1 -> 3 -> 2 -> 4 -> (back to 2)
start       e                   s
step 1           e         s
step 2                e         s
step 3                     es
```

Notice that `s` stays inside the cycle and `e` comes along the tail. The first place they can share is the entry.

#### Java code

```java title="Approach 6: Floyd's cycle entry (recommended)"
class Solution {
    public int findDuplicate(int[] nums) {
        // Read index i as a node whose arrow points to index nums[i].
        int slow = 0;
        int fast = 0;
        do {
            slow = nums[slow];
            fast = nums[nums[fast]];
        } while (slow != fast);

        // Same speed from the start and from the meeting point: they meet at the cycle's entry.
        int entry = 0;
        while (entry != slow) {
            entry = nums[entry];
            slow = nums[slow];
        }
        return entry;
    }
}
```

The loop is a `do … while`, because both pointers start on the same index. The comparison must come after the first move.

#### Time complexity

**O(n)** in the worst case. Phase 1 needs at most L + C rounds, and phase 2 needs L steps. The walk visits L + C different indices, and there are n + 1, so both are at most n + 1. With three reads per round in phase 1 and two per step in phase 2, that is at most about 5 × 10^5 array reads for n = 10^5.

#### Space complexity

**O(1)**: three `int` variables. The array is only read.

#### The bridge to the next approach

> "This is linear and keeps both rules, so the ladder ends here. There is one thing it needs, though: it jumps around in the array, so the whole array must be available for random access. If the numbers came one after another from a file or a network, I couldn't jump. A method that only counts can live with one pass. In Approach 5 I kept one bit per pass. If I look at the binary digits of the values instead, I can collect all bits in the same pass."

### Alternative: Count the bits

This is not faster than Approach 6. It is worth knowing because it reads the numbers once, in order, so it also works on a stream.

#### What I say out loud

> "I build the answer bit by bit. For each binary digit, I count how many numbers in the array have a 1 there, and subtract how many of 1 to n have a 1 there. If the difference is positive, the duplicate has a 1 in that position. 17 counters are enough, and one pass."

#### Intuition

Compare the array with the list 1, 2, …, n. If the duplicate d appears twice, the array is that list plus one extra d. So every bit of d shows up as one surplus 1.

If d appears more often, there are more extra copies of d, but some other values are missing. The missing values can pull a counter down, but never enough to hide a bit of d.

The bits for Example 1:

```text
                  bit 2  bit 1  bit 0
array  1            0      0      1
       3            0      1      1
       4            1      0      0
       2            0      1      0
       2            0      1      0
ones in array       1      3      2
ones in 1..4        1      2      2        (001, 010, 011, 100)
surplus             0      1      0        binary 010 = 2
```

Notice that the surplus row spells the answer.

#### Algorithm

1. Keep 17 counters, all 0. (10^5 is less than 2^17.)
2. For each index i from 0 to n and each bit b: add bit b of `nums[i]` and subtract bit b of `i`. The indices 0 to n supply the list 1 to n, and 0 has no bits.
3. The answer has a 1 at each bit whose counter is positive.

#### Why it is correct

Let d appear c times, with c ≥ 2. The array has n + 1 numbers, so it holds n + 1 − c other values, all different. From the n − 1 values other than d, that leaves (n − 1) − (n + 1 − c) = c − 2 missing.

Compared with 1..n, the array has c − 1 more copies of d and lacks c − 2 other values.

- **Bit b of d is 1:** the surplus is at least (c − 1) − (c − 2) = 1. It is positive.
- **Bit b of d is 0:** the extra copies add nothing, and missing values can only lower the count. The surplus is at most 0.

So a counter is positive exactly when d has that bit.

#### Dry run

`nums = [1, 3, 4, 2, 2]`. Only bits 2, 1 and 0 matter here. The other counters stay 0.

| i | nums[i] | Added bits | Subtracted bits of i | bit 2, bit 1, bit 0 after |
|---|---|---|---|---|
| 0 | 1 = 001 | 001 | 000 | 0, 0, 1 |
| 1 | 3 = 011 | 011 | 001 | 0, 1, 1 |
| 2 | 4 = 100 | 100 | 010 | 1, 0, 1 |
| 3 | 2 = 010 | 010 | 011 | 1, 0, 0 |
| 4 | 2 = 010 | 010 | 100 | 0, 1, 0 |

Only bit 1 is positive: the answer is binary 010 = 2.

#### Java code

```java title="Alternative: count the bits"
class Solution {
    static final int BITS = 17;                  // 10^5 < 2^17

    public int findDuplicate(int[] nums) {
        int[] surplus = new int[BITS];           // per bit: ones in nums minus ones in 1..n
        for (int i = 0; i < nums.length; i++) {
            for (int b = 0; b < BITS; b++) {
                surplus[b] += (nums[i] >> b & 1) - (i >> b & 1);
            }
        }
        int duplicate = 0;
        for (int b = 0; b < BITS; b++) {
            if (surplus[b] > 0) {
                duplicate |= 1 << b;
            }
        }
        return duplicate;
    }
}
```

#### Time complexity

**O(n log n)**: for each of the n + 1 numbers, one step per bit, and a value up to n has about log₂ n bits. With 17 bits that is about 1.7 × 10^6 steps, as in Approach 5, but in one pass.

#### Space complexity

**O(log n)**: one counter per bit. Here that is a fixed array of 17 `int`s, which most interviewers accept as constant. With one pass per bit you need only one counter, at the price of 17 passes.

## 5. Comparison table

n + 1 is the length of the array. The values are 1 to n.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. All pairs | O(n²) | O(n²) | O(1) |
| 2. Sort a copy | O(n log n) | O(n log n) | O(n): breaks a rule |
| 3. Seen array | O(n) | O(n) | O(n): breaks a rule |
| 4. Mark by sign | O(n) | O(n) | O(1), but modifies the array: breaks a rule |
| 5. Binary search on the value | O(n log n) | O(n log n) | O(1) |
| 6. Floyd's cycle entry | O(n) | O(n) | O(1) |
| Alternative: count the bits | O(n log n) | O(n log n) | O(log n): 17 counters |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. All pairs | Keeps both rules, needs no idea | About 5 × 10^9 steps | As the baseline |
| 2. Sort a copy | A few lines | O(n) memory | When memory is free and n is moderate |
| 3. Seen array | Linear and very easy | O(n) memory | The best choice in practice when the space rule does not exist |
| 4. Mark by sign | Linear without extra memory | Writes to the input | When you may write and memory is tight |
| 5. Binary search | Keeps both rules; short proof | Log factor | When you cannot explain the cycle argument with confidence |
| 6. Floyd | Linear, keeps both rules | The argument needs care; needs random access | The answer to give |
| Alternative: bits | One pass in order | Log factor; the proof with missing values is subtle | When the numbers arrive as a stream |

## 6. Which solution to give, and when to stop optimizing

**The solution I recommend:** Approach 6. It is the only one here that is linear and keeps both rules.

**Give Approach 5 on the way.** It keeps both rules as well, and its proof is two lines of counting. If the time runs out before you can explain the cycle, Approach 5 is a complete answer that you can defend. A correct O(n log n) with a proof is better than a linear method recited without one.

**Is it optimal?** Yes, up to the constant. In the worst case, a correct algorithm must inspect essentially every element: with only one unread position left out, there are inputs where the second copy could be there. That is an Ω(n) worst-case lower bound. The space is constant.

**When another is better in practice:** without the space rule, take the seen array. It is easier to read, and it walks through memory in order. Floyd's jumps go all over the array.

**Where to stop:** after Approach 6 with its proof. The bit counting is worth one sentence, or an answer to the streaming question.

## 7. Interview script: code it and test it

### What I say while coding

> "The variables hold indices. `nums[slow]` is the next node after `slow`."

> "Both start at index 0, so I use a `do … while`. A normal `while` would stop before the first move."

> "Phase 2 starts at index 0 as well, not at `nums[0]`. Both phases have to use the same start, or the step counts don't match."

> "I return the index where they meet. That index is the number: it's the value that both arrows point to."

### Testing out loud

**Normal case:** Example 1, traced in section 4. The pointers meet at 4, and phase 2 returns `2`.

**Example 2:** `[3, 1, 3, 4, 2]`. The walk is `0 -> 3 -> 4 -> 2 -> 3 …`. Phase 1 gives the pairs (3, 4), (4, 3), (2, 2). Phase 2 starts with 0 and 2, then 3 and 3. Returns `3`.

**n = 1:** `[1, 1]`. Round 1: both are at 1. Phase 2: 0 and 1, then 1 and 1. Returns `1`. The cycle is index 1, which points to itself.

**All equal:** `[3, 3, 3, 3, 3]`. Round 1: both are at 3. Phase 2: 0 and 3, then 3 and 3. Returns `3`. Five arrows arrive at index 3, and that does no harm.

**The duplicate is 1:** `[1, 4, 3, 1, 2]`. The walk is `0 -> 1 -> 4 -> 2 -> 3 -> 1`.

| Phase | Pairs |
|---|---|
| 1, (slow, fast) | (1, 4), (4, 3), (2, 4), (3, 3) |
| 2, (entry, slow) | (0, 3), (1, 1) |

Returns `1`.

**The duplicate is n:** `[4, 1, 2, 3, 4]`. Index 4 points to itself. Round 1: both are at 4. Phase 2: 0 and 4, then 4 and 4. Returns `4`.

**Three copies, one value missing:** `[2, 1, 2, 4, 2]`. Round 1: both are at 2, because index 2 points to itself. Phase 2: 0 and 2, then 2 and 2. Returns `2`.

**A position that holds its own index:** `[3, 1, 3, 2]`. Index 1 points to itself, but no other arrow leads there, so the walk from 0 never sees it. The walk is `0 -> 3 -> 2 -> 3`. Phase 1: (3, 2), (2, 2). Phase 2: (0, 2), (3, 3). Returns `3`.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 4 min | Both rules, "two or more times", why a repeat must exist |
| Rule-breaking ideas | 4 min | Sort, seen array, marks: one sentence each, with the broken rule |
| Binary search on the value | 8 min | The counting argument, then the code if the interviewer wants it |
| Cycle idea | 10 min | The drawing, index 0, why the entry is the duplicate |
| Code | 4 min | About ten lines |
| Test | 6 min | Example 1 and `[3, 3, 3, 3, 3]` |
| Challenges and follow-ups | 9 min | The phase 2 proof, streams, several duplicates |

**If you get stuck:** do not wait for the cycle idea to appear. Go through the facts of the statement and ask what each one is for. "n + 1 numbers from 1 to n" gives the counting argument and Approach 5. "Every value is an index" gives the jumps.

**If you see the cycle but forget phase 2:** draw a tail and a circle, and mark the meeting point. Write "slow: k steps, fast: 2k steps, the difference is whole laps". The rest follows from there. If it does not, say so and code Approach 5.

## 9. Interviewer challenges

### About the cycle argument

#### Why is the entry of the cycle the duplicate?

**What they are testing:** whether you understand the translation from array to list, or have memorised the answer.

**How to reason:** say what an arrow means, and count the arrows that arrive at the entry.

**What I say:** "An arrow from i to v means `nums[i] = v`. The entry is the first cycle node that the walk from 0 reaches. One arrow comes from the last index of the tail. Another comes from the last index of the cycle. One of these indices is outside the cycle and one is inside, so they're different. Two different indices hold the same number, and that number is the entry."

**Nuance:** the meeting point of phase 1 is not the answer in general. In Example 1 the pointers meet at 4, and the duplicate is 2.

#### Why start at index 0? Could you start anywhere else?

**What they are testing:** the role of the fact that no value is 0.

**How to reason:** find a start that lies inside a cycle, and see what the method returns.

**What I say:** "Index 0 can't be in a cycle, because nothing points to it. That guarantees a tail. If I start inside a cycle, the entry is the start itself, and it may have only one arrow. For `[3, 1, 3, 2]` and a start at index 1, the walk stays at index 1, because `nums[1]` is 1. The method would return 1, and the answer is 3."

**Nuance:** you may start both phases at `nums[0]` instead. That is the same walk with the first step already made, and it reaches the same entry. What fails is mixing them: phase 1 from 0 and phase 2 from `nums[0]` never stops on Example 1.

#### Can the walk miss the duplicate, if some indices are never visited?

**What they are testing:** whether you notice that the walk may skip parts of the array.

**How to reason:** ask what the proof uses. It uses the walk's own cycle, not the whole array.

**What I say:** "Some indices may never be visited, and that's fine. The walk from 0 always runs into some cycle, and its entry has two incoming arrows. So it's a repeated value. The statement promises that only one value repeats, so it's the right one. Other cycles may exist, but they are closed loops where every node has one arrow."

**Nuance:** if several values repeated, the method would still return one of them, but you could not choose which.

### About the alternatives

#### In the binary search, the array isn't sorted. Why is that allowed?

**What they are testing:** whether you know what binary search needs.

**How to reason:** name the sequence that is searched, and the yes-or-no question that changes only once.

**What I say:** "I don't search the array. I search the values 1 to n. The question is 'are there more than mid numbers that are at most mid?'. For mid below the duplicate the answer is no, and from the duplicate on it's yes. It changes exactly once, and that's all binary search needs."

**Nuance:** the whole array is counted in every round. Counting only a part of it would need the numbers to be split by value, and that means writing or copying.

#### Why not subtract the expected sum?

**What they are testing:** whether you read "two or more times".

**How to reason:** try Example 3.

**What I say:** "The sum minus 1 + … + n gives the duplicate only if it appears exactly twice. For `[3, 3, 3, 3, 3]` the sum is 15, and 1 + 2 + 3 + 4 is 10, so I'd return 5. That isn't even in the range. XOR has the same problem: it gives 7."

**Nuance:** if the statement said "exactly twice", the sum would be a very good answer: one pass and one variable. For n = 10^5 the sum is about 5 × 10^9, so it needs `long`, or the wrap-around of `int` arithmetic, which cancels out in the difference.

## 10. Follow-up questions the interviewer might ask

**"Prove that a duplicate must exist."**
There are n + 1 positions and n possible values. If all positions had different values, there would be n + 1 different values among n, which is impossible.

**"The numbers arrive as a stream, and you see each one once."**
Floyd needs to jump, so it does not work. Use the bit counters: one pass, O(log n) memory, O(n log n) time.

**"You may modify the array."**
Then the marks of Approach 4 are the shortest linear method: O(n) time, O(1) extra space. Restore the signs afterwards if the caller needs the array.

**"Several values can repeat, and you should return all of them."**
With marks: each time you meet a value whose slot is already marked, report it. O(n) time, O(1) extra space besides the output, if every value appears at most twice. Without writing, use a seen array with O(n) memory. Floyd finds only one of them.

**"One value is missing and one appears twice. Return both."**
If writing is allowed, mark by sign, and then the unmarked slot is the missing value. Without writing, compare the sum and the sum of squares with their expected values, and solve the two equations. O(n) time and O(1) space, with `long` arithmetic. For the simpler case with only a missing value, see [[nc-missing-number|Missing Number]].

**"The array is on disk and does not fit in memory."**
Approach 5 reads it in order, 17 times. The bit counters read it once. Both are better than Floyd here, since each random jump on a disk is expensive.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Assuming exactly two copies.** The sum trick returns `5` for `[3, 3, 3, 3, 3]`, and XOR returns `7` (verified). Both are right on Examples 1 and 2, so test Example 3.
- **Returning the meeting point.** Phase 1 alone gives `4` on Example 1 and `2` on Example 2 (verified). On Example 3 it happens to give the right `3`.
- **Calling "mark and restore" read-only.** It writes, and the statement forbids that.
- **Forgetting why index 0 is special.** Without "no value is 0", the start could lie in the cycle, and the entry would prove nothing.

### Implementation mistakes

> [!MISTAKE] Starting the two phases at different places
> With phase 1 from index 0 and `entry = nums[0]`, Example 1 never ends: I stopped it after 10^6 steps (verified). `entry` is one step ahead, so the two walkers go round the cycle of length 2 and always miss each other. On `[3, 3, 3, 3, 3]` the bug stays hidden, and the answer is right.

- **`while (slow != fast)` with both at 0.** The loop never starts, phase 2 stops at once, and every input gives `0` (verified). Use `do … while`.
- **`count >= mid` in the binary search.** Example 1 then returns `1` (verified). A count equal to `mid` is normal: one number per value.
- **No absolute value when marking.** On Example 1, the number read at index 1 is already −3, and using it as an index throws an `ArrayIndexOutOfBoundsException` (verified). Examples 2 and 3 still pass.
- **`surplus != 0` instead of `> 0` in the bit method.** A missing value makes a counter negative. `[3, 3, 3, 3, 3]` then gives `7` (verified).

## 12. Pattern recognition

**The pattern:** when the values of an array are also valid indices, the array is a set of arrows. Each index has one outgoing arrow, so a walk is a linked list, and the tools for linked lists apply.

**Signals in the problem statement:**

- "n + 1 integers in the range 1 to n", or any other promise that a value can be used as an index.
- Read-only input together with constant space. Then marks and sets are out, and a cycle or a count is left.
- A question about something that is reached twice.

**Related problems in this list:**

- [[nc-linked-list-cycle|Linked List Cycle]]: phase 1 alone, on a real list.
- [[nc-happy-number|Happy Number]]: another hidden list, where the next node is computed.
- [[nc-first-missing-positive|First Missing Positive]]: values as indices, but writing is allowed.
- [[nc-missing-number|Missing Number]]: the same kind of range, where sum and XOR do work.
- [[nc-koko-eating-bananas|Koko Eating Bananas]]: binary search over the possible answers, as in Approach 5.
- [[cses-planets-queries-i|Planets Queries I]]: each planet has one outgoing jump, the same shape at a larger scale.

**Takeaway:** if every value is a valid index, follow the values. A value that occurs twice is a place that two arrows point to.

## 13. 60-second revision card

**Key insight:** index i points to index `nums[i]`. The walk from 0 has a tail and a cycle, and the cycle's entry has two incoming arrows: it is the repeated value.

**Invariant:** after k rounds, `slow` has made k jumps from index 0 and `fast` 2k. When they meet, k is a multiple of the cycle length.

**Complexity:** O(n) time, O(1) space, read-only. Binary search on the value: O(n log n) time, O(1) space.

**Code skeleton:**

```java title="Find The Duplicate Number, the body of the method" fragment="public int findDuplicate(int[] nums)"
int slow = 0, fast = 0;
do {
    slow = nums[slow];
    fast = nums[nums[fast]];
} while (slow != fast);
int entry = 0;
while (entry != slow) {
    entry = nums[entry];
    slow = nums[slow];
}
return entry;
```

**Main traps:**

- The value may appear more than twice: no sum, no XOR.
- Start both phases at index 0, and use `do … while`.
- The meeting point is not the answer; the entry is.

**What to say in one breath:** "Every value is a valid index, so I follow i to nums[i]. Nothing points to 0, so the walk from 0 has a tail and then a cycle, and the entry of the cycle is pointed to from two positions: that's the duplicate. Slow and fast meet after a whole number of laps, so a second walker from 0 meets slow exactly at the entry. O(n) time, O(1) space, and the array is never written."
