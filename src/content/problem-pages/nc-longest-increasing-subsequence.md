---
problemId: nc-longest-increasing-subsequence
title: Longest Increasing Subsequence
source: neetcode
sourceUrl: https://leetcode.com/problems/longest-increasing-subsequence/
difficulty: medium
patterns: [1d-dp, dynamic-programming, memoization, binary-search, array]
relatedLessons: [a11-lis, a11-1d-dp, a11-subsequences, a11-memoization, a11-tabulation, a3-lower-upper-bounds]
companies: []
timeToSolve: 30
---

## 1. Problem restatement

You get an array `nums`. Choose some of its elements and keep them in their original order. Each chosen element must be larger than the one chosen before it. Return the largest possible number of chosen elements.

**Example 1** (a LeetCode example)

- Input: `nums = [10, 9, 2, 5, 3, 7, 101, 18]`
- Output: `4`
- Why: 2, 3, 7, 101 is one such choice. There are others with four elements, but none with five.

**Example 2** (an extra example)

- Input: `nums = [4, 1, 3, 5, 2]`
- Output: `3`
- Why: 1, 3, 5. The last element, 2, can't be added after the 5.

**What the problem statement guarantees**

- 1 ≤ `nums.length` ≤ 2500.
- −10^4 ≤ `nums[i]` ≤ 10^4.
- The statement also asks, as a follow-up, whether O(n log n) is possible.

## 2. Practice first: try it before reading on

If you have not solved this yet, stop here and try. Look at the limit for the length before you decide how fast your solution must be.

**How to practise**

1. Set a timer for 30 minutes and talk out loud.
2. Solve `[4, 1, 3, 5, 2]` by hand.
3. Describe a solution that decides element by element: choose it or leave it. Which facts about the earlier decisions does it need?
4. Make it fast enough for 2500 elements, and code it.
5. Test it with one element, with equal elements, and with negative numbers.

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> To decide whether an element may be chosen, you don't need the whole selection so far. Which single element of it matters?

> [!HINT] Hint 2: the kind of tool you need
> Ask a more precise question: how long is the best selection whose **last** element is this one? Its answer is built from the answers for elements further left. So store one number for each element.

> [!HINT] Hint 3: almost the whole plan
> Go from left to right. Give each element the value 1. Compare it with every element to its left. If the left one is smaller, the value can be the value of the left one plus 1; keep the largest. At the end, return the largest value in the whole table.

**Check yourself before revealing the walkthrough**

- [ ] `[4, 1, 3, 5, 2]` gives 3, not 2
- [ ] `[7, 7, 7, 7, 7, 7, 7]` gives 1
- [ ] `[5]` gives 1
- [ ] `[-3, -2, -1]` gives 3
- [ ] I can say in one sentence what each number that I store means

## 3. Interview script: understand the problem (≈3 min)

**Me:** I choose elements from left to right, and each one must be larger than the last one I chose. May I skip elements in between?

**Interviewer:** As many as you like.

**Me:** And equal elements? In `[7, 7]`, is the answer 1 or 2?

**Interviewer:** 1. Strictly larger.

**Me:** You want the length. Do you also want to see the elements?

**Interviewer:** The length first. Maybe I'll ask for the elements later.

**Me:** Then I'll choose an approach from which I can get them back. How long is the array?

**Interviewer:** At most 2500.

**Me:** That's useful. 2500 squared is about 6 million, so comparing every pair is no problem. But all selections are 2^2500, so I can't try those. Let me do a small example.

```text
index    0    1    2    3    4
nums     4    1    3    5    2

         4              5              length 2
              1    3    5              length 3   <- the longest
              1              2         length 2
```

**Me:** The longest one ends at index 3, not at the last index. I'll remember that for the end of my program. And the numbers can be negative?

**Interviewer:** Yes, down to −10,000.

**Me:** Then I can't use 0 as a value that is smaller than everything.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| 1 ≤ `nums.length` ≤ 2500 | All pairs are about 3 million. O(n²) is fast enough. The array is never empty. |
| −10^4 ≤ `nums[i]` ≤ 10^4 | `int` is enough. 0 is a normal value and can't serve as "nothing chosen yet". |
| Strictly increasing | I compare with `<`, not with `<=`. |
| Follow-up: O(n log n) | The table is a full answer. The faster way is a second step. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| Elements may be skipped | It's a subsequence. A count of rising neighbours is not enough. |
| The elements may be asked for later | A table with one entry per element is a good basis for that. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| The input array should stay as it is | None of my solutions writes to it. |
| Several selections may have the best length | I return only the length, so I don't have to choose one of them. |

### Edge cases I will keep in mind

- One element: `[5]`.
- All elements equal: `[7, 7, 7, 7, 7, 7, 7]`.
- Only negative numbers: `[-3, -2, -1]`.
- Falling numbers: `[3, 2, 1]`.
- The best one ends before the last element: `[4, 1, 3, 5, 2]`.
- The longest input: 2500 rising numbers.

## 4. Think out loud: from first idea to best solution

> "Element by element, I choose it or leave it. For that, I need the last chosen element. So the recursion has two pieces of information: where I am, and what I chose last. I can store the results for all such pairs. Then I look for a smaller question, one that needs a single index. That gives the well-known table. If you want it faster, I can add a binary search at the end."

If tables of this kind are new to you, read [[cses-dice-combinations|Dice Combinations]] first. It explains the three ideas used here: a **state** is what I must know to ask a smaller question, **memoization** stores the result of each recursive question, and a **table** computes the same results in a loop.

### Approach 1: Choose it or leave it (too slow)

#### What I say out loud

> "`choose(i, prev)` is the largest number of elements I can still choose from index i on, if `nums[prev]` was the last one I chose. I can leave element i out, and nothing changes. Or, if it's larger than `nums[prev]`, I choose it, count 1, and it becomes the new last one. I return the larger result."

#### Intuition

For `[4, 1, 3, 5, 2]`, the first decisions look like this. "last" is the element that was chosen last. The value after the arrow sign is the result of the call.

```mermaid title="The first decisions for [4, 1, 3, 5, 2]"
flowchart TD
    A["i = 0, last: none → 3"] -->|leave 4| B["i = 1, last: none → 3"]
    A -->|choose 4| C["i = 1, last: 4 → 1"]
    B -->|leave 1| D["i = 2, last: none → 2"]
    B -->|choose 1| E["i = 2, last: 1 → 2"]
    C -->|leave 1| F["i = 2, last: 4 → 1"]
    C -->|choose 1| G["not allowed: 1 is not larger than 4"]
    D -->|choose 3| H["i = 3, last: 3 → 1"]
    E -->|choose 3| I["i = 3, last: 3 → 1, again"]
```

Notice the two boxes at the bottom. One comes from "leave 4, leave 1, choose 3", the other from "leave 4, choose 1, choose 3". The past is different, but the question is the same. Only the last chosen element matters for the future.

#### Algorithm

1. If i is behind the last index, return 0.
2. `skip = choose(i + 1, prev)`.
3. If nothing was chosen yet (`prev` is −1) or `nums[prev] < nums[i]`: `take = 1 + choose(i + 1, i)`. Otherwise `take = 0`.
4. Return the larger one. The answer is `choose(0, -1)`.

#### Why it is correct

- **All selections are covered:** each one either contains element i or it doesn't, and both cases are tried.
- **Only allowed selections are counted:** an element is chosen only if it is larger than the last chosen one. The earlier ones are smaller still, so there is no need to compare with them.
- **It ends**, since i grows with every call.

`prev` is an index and not a value. So −1 can mean "none yet", although −1 is also a possible element.

#### Dry run

`nums = [4, 1, 3, 5, 2]`. These are the calls along the best path, from the end to the start.

| Call | Leave it | Choose it | Returns |
|---|---|---|---|
| i = 4 (2), last 5 | 0 | not allowed | 0 |
| i = 3 (5), last 3 | 0 | 1 + 0 = 1 | 1 |
| i = 2 (3), last 1 | 1 | 1 + 1 = 2 | 2 |
| i = 1 (1), last none | 2 | 1 + 2 = 3 | 3 |
| i = 0 (4), last none | 3 | 1 + 1 = 2 | 3 |

It returns 3. The program makes 33 calls in total.

#### Java code

```java title="Approach 1: choose it or leave it (only for small arrays)"
class Solution {
    public int lengthOfLIS(int[] nums) {
        return choose(nums, 0, -1);
    }

    /** The most numbers I can still take from index i on, if nums[prev] was taken last (-1: none yet). */
    private static int choose(int[] nums, int i, int prev) {
        if (i == nums.length) return 0;
        int skip = choose(nums, i + 1, prev);
        int take = 0;
        if (prev == -1 || nums[prev] < nums[i]) {
            take = 1 + choose(nums, i + 1, i);           // now nums[i] is the last one
        }
        return Math.max(skip, take);
    }
}
```

#### Time complexity

**O(2^n) in the worst case.** For rising numbers every element may be chosen, so each call makes two more. For 20 rising numbers I counted 2,097,151 calls, which is 2^21 − 1. Random numbers are kinder: for one array of 20 random numbers there were 2,889 calls. But I can't rely on a kind input, and 2500 rising numbers are allowed.

#### Space complexity

**O(n)** for the call stack. The depth is always n + 1, because every call moves one element further.

#### The bridge to the next approach

> "The result depends only on i and `prev`. Both are indices, so there are about n²/2 different pairs. For 2500 elements that's about 3 million, but there are up to 2^n calls. So I store the result of each pair."

### Approach 2: Store the result for each pair (i, prev)

#### What I say out loud

> "I add a two-dimensional array: one row for each i, one column for each `prev`. Since `prev` starts at −1, I shift the column by one. Before I compute a pair, I look whether it's there. 0 is a real result, so I store the result plus 1, and 0 means 'unknown'."

#### Intuition

This is **[[a11-memoization|memoization]]** with a state of two numbers. Here are the 15 stored results for `[4, 1, 3, 5, 2]`. A column belongs to the element that was chosen last.

```text
                 last chosen
             none    4    1    3    5
i = 0  (4)     3
i = 1  (1)     3     1
i = 2  (3)     2     1    2
i = 3  (5)     1     1    1    1
i = 4  (2)     1     0    1    0    0
```

Notice the triangle. The last chosen element always stands before i, so only half of the array is ever used.

#### Algorithm

1. Make `memo` with n rows and n + 1 columns, filled with 0 by Java.
2. `remember(i, prev)`: return 0 behind the last index. If `memo[i][prev + 1]` is not 0, return it minus 1.
3. Otherwise compute `skip` and `take` as before, store the larger one plus 1, and return the larger one.

#### Why it is correct

The method reads only `nums`, i and `prev`. So two calls with the same pair must have the same result, and the first one can be used again. It is stored after both branches have returned.

#### Dry run

`nums = [4, 1, 3, 5, 2]`. The first calls go down on the "leave it" side to the end. The table shows some of the 15 pairs in the order in which they are stored.

| Stored as number | Pair | Leave it | Choose it | Result |
|---|---|---|---|---|
| 1 | i = 4, last none | 0 | 1 | 1 |
| 3 | i = 3, last none | 1 | 1 | 1 |
| 5 | i = 3, last 3 | 0 | 1 | 1 |
| 6 | i = 2, last none | 1 | 1 + 1 = 2 | 2 |
| 9 | i = 2, last 1 | 1 | 1 + 1 = 2, **the pair (3, last 3) is read** | 2 |
| 10 | i = 1, last none | 2 | 1 + 2 = 3 | 3 |
| 15 | i = 0, last none | 3 | 1 + 1 = 2 | 3 |

It returns 3, after 26 calls instead of 33. Four of them only read a stored result. For 20 rising numbers it is 421 calls instead of 2,097,151.

#### Java code

```java title="Approach 2: store the result for each pair (only for small arrays)"
class Solution {
    public int lengthOfLIS(int[] nums) {
        int n = nums.length;
        int[][] memo = new int[n][n + 1];                // memo[i][prev + 1]: the result plus 1, 0 = unknown
        return remember(nums, 0, -1, memo);
    }

    /** The most numbers I can still take from index i on, if nums[prev] was taken last (-1: none yet). */
    private static int remember(int[] nums, int i, int prev, int[][] memo) {
        if (i == nums.length) return 0;
        if (memo[i][prev + 1] != 0) return memo[i][prev + 1] - 1;
        int skip = remember(nums, i + 1, prev, memo);
        int take = 0;
        if (prev == -1 || nums[prev] < nums[i]) {
            take = 1 + remember(nums, i + 1, i, memo);
        }
        int most = Math.max(skip, take);
        memo[i][prev + 1] = most + 1;                    // plus 1, because 0 is a real result
        return most;
    }
}
```

#### Time complexity

**O(n²).** There are n(n + 1)/2 pairs, and each one is computed once with at most two calls. For 2500 rising numbers I counted 3,126,250 stored pairs and 6,252,501 calls.

#### Space complexity

**O(n²)** for the array: 2500 · 2501 `int` values, about 25 MB. The call stack is O(n). With 2500 elements it gets 2501 calls deep. That worked on my computer with JDK 17 and default settings, but the limit depends on the JVM.

#### The bridge to the next approach

> "This is fast enough. But 25 MB for an array of 2500 numbers is a lot, and the shifted column is easy to get wrong. Look at what happens after I choose element i: the next pair is (i + 1, i). Both numbers are given by i alone. So the interesting question has one index: how good can it get with element i as the last chosen one? If I ask this, I need no `prev` and no 'leave it' any more."

### Approach 3: For each element, the longest one that ends there (recommended)

#### What I say out loud

> "`length[i]` is the length of the longest increasing subsequence whose last element is `nums[i]`. Element i alone gives 1. Otherwise some smaller element j stands directly before it, and I get `length[j] + 1`. I try all j on the left. The longest subsequence can end at any element, so I return the maximum of the table."

#### Intuition

A state like this is called **"ends at i"**. It does two jobs at once. It says how long the subsequence is, and since the last element is known, it also says what may follow. A state like "the best among the first i elements" would lose the second part.

```text
index       0    1    2    3    4
nums        4    1    3    5    2
length      1    1    2    3    ?

element 2 can follow:   4? no    1? yes, 1 + 1    3? no    5? no
length[4] = 2           but the answer is 3, at index 3
```

Notice that the last entry is smaller than the one before it. The table is not a running maximum. Each entry speaks only about its own element.

#### Algorithm

1. For i from 0 to n − 1: set `length[i] = 1`.
2. For each j < i with `nums[j] < nums[i]`: if `length[j] + 1` is larger, use it for `length[i]`.
3. Keep the largest `length[i]` in `best`, and return `best`.

#### Why it is correct

**Invariant:** when the outer loop reaches i, all entries to the left are right.

- **Nothing is missing:** take the longest increasing subsequence that ends at i. If it has more than one element, let j be the index before the last one. Without element i, it is an increasing subsequence that ends at j, so it has at most `length[j]` elements. So the length for i is at most `length[j] + 1`, and the loop tries this j.
- **Nothing impossible is counted:** for each j with a smaller element, there really is a subsequence with `length[j]` elements that ends there, and element i may be added to it.
- **The answer:** the best subsequence has some last element, so it is counted in the entry of this element. The maximum finds it.

**The 25-second version to say to the interviewer:**

> "For every element, I compute the longest increasing subsequence that ends exactly there. The element before it must be to the left and smaller. So I take the best of those entries and add one, or I start with one. Going from left to right, the entries I need are ready. The answer is the maximum, because the best one may end anywhere. That's n squared over two comparisons, about three million here."

#### Dry run

`nums = [4, 1, 3, 5, 2]`.

| i | `nums[i]` | Smaller elements to the left, with `length[j] + 1` | `length[i]` | `best` |
|---|---|---|---|---|
| 0 | 4 | none | 1 | 1 |
| 1 | 1 | none, 4 is larger | 1 | 1 |
| 2 | 3 | 1 → 2 | 2 | 2 |
| 3 | 5 | 4 → 2, 1 → 2, 3 → 3 | 3 | 3 |
| 4 | 2 | 1 → 2 | 2 | 3 |

It returns 3.

#### Java code

```java title="Approach 3: for each element, the longest one that ends there (recommended)"
class Solution {
    public int lengthOfLIS(int[] nums) {
        int n = nums.length;
        int[] length = new int[n];                       // length[i] = longest one that ends at index i
        int best = 0;
        for (int i = 0; i < n; i++) {
            length[i] = 1;                               // nums[i] alone
            for (int j = 0; j < i; j++) {
                if (nums[j] < nums[i]) {                 // nums[i] may follow nums[j]
                    length[i] = Math.max(length[i], length[j] + 1);
                }
            }
            best = Math.max(best, length[i]);            // the longest one may end anywhere
        }
        return best;
    }
}
```

#### Time complexity

**O(n²).** For element i, the inner loop runs i times. In total that is n(n − 1)/2 rounds, which is 3,123,750 for n = 2500. By the rough guide of 10^8 simple steps per second, this takes a few hundredths of a second.

#### Space complexity

**O(n)** for the table. There is no recursion.

#### The bridge to the next approach

> "That is my answer for this limit. The follow-up asks for O(n log n). The outer loop has to stay, so the inner loop must become a search. It looks for the longest subsequence whose last element is smaller than x. For that, I don't need all entries. Two subsequences of the same length are equally long, but the one with the smaller last element is easier to continue. So one number for each length is enough."

### Approach 4: One number for each length (the O(n log n) follow-up)

#### What I say out loud

> "`tails[k]` is the smallest last element of an increasing subsequence with k + 1 elements. This array is sorted, because removing the last element of a longer one gives a shorter one with a smaller end. For each x, I search the place where x belongs. If x is larger than everything, I append it. Otherwise I overwrite the first entry that isn't smaller. In Java, `Arrays.binarySearch` can do the search."

#### Intuition

The table of Approach 3 is sorted by position. This one is sorted by length. Here are both after the last element of the example:

```text
by position:   nums      4    1    3    5    2
               length    1    1    2    3    2

by length:     length 1:  ends 4, 1    smallest end 1
               length 2:  ends 3, 2    smallest end 2
               length 3:  end  5       smallest end 5

               tails  =  1  2  5
```

Notice that 1, 2, 5 is **not** a subsequence of the input, because the 2 comes after the 5. The answer is how many entries there are, 3.

The full proof, the search written by hand and a version for weighted elements are on the page for the big limit, [[cses-increasing-subsequence|Increasing Subsequence]] with n up to 200,000. Here I only show what you need as a second answer.

#### Algorithm

1. `size = 0`. For each x, search for x in `tails[0..size-1]`.
2. If x is found at k, k is the place. If not, `Arrays.binarySearch` returns −(place) − 1, and I turn this back into the place.
3. Write x to `tails[k]`. If k was `size`, increase `size`.
4. Return `size`.

#### Why it is correct

- **Sorted:** `tails[k] < tails[k + 1]`, by the argument above. So a binary search is allowed, and no value occurs twice. That matters, because the method doesn't say which of several equal entries it would find.
- **x belongs to one place:** it can follow every entry that is smaller. The longest result has as many elements as there are smaller entries, plus 1. That is index k.
- **Overwriting is safe:** whatever could follow the old, larger end can also follow x.

#### Dry run

`nums = [4, 1, 3, 5, 2]`.

| x | Result of `binarySearch` | k | `tails[0..size-1]` | What happened |
|---|---|---|---|---|
| 4 | −1 | 0 | `4` | appended |
| 1 | −1 | 0 | `1` | better end for one element |
| 3 | −2 | 1 | `1 3` | appended |
| 5 | −3 | 2 | `1 3 5` | appended |
| 2 | −2 | 1 | `1 2 5` | better end for two elements |

It returns 3.

#### Java code

```java title="Approach 4: one number for each length (the O(n log n) follow-up)"
import java.util.Arrays;

class Solution {
    public int lengthOfLIS(int[] nums) {
        int[] tails = new int[nums.length];              // tails[k] = smallest end of length k + 1
        int size = 0;
        for (int x : nums) {
            int k = Arrays.binarySearch(tails, 0, size, x);
            if (k < 0) k = -k - 1;                       // not found: the place where x belongs
            tails[k] = x;
            if (k == size) size++;
        }
        return size;
    }
}
```

#### Time complexity

**O(n log n):** one binary search in at most n entries for each element. For n = 2500, a search takes at most 12 steps, so there are at most 30,000 steps in total.

#### Space complexity

**O(n)** for `tails`.

## 5. Comparison table

n = the length of the array. No approach depends on chance.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Choose it or leave it | exponential for rising input | O(2^n) | O(n) call stack |
| 2. Store each pair (i, prev) | O(n²) | O(n²) | O(n²), and calls n deep |
| 3. The longest one that ends at i | O(n²) | O(n²) | O(n) |
| 4. One number for each length | O(n log n) | O(n log n) | O(n) |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Choose it or leave it | Follows directly from the problem text | Hopeless for 2500 elements | As the first idea, and as a test reference |
| 2. Store each pair | A small change to the recursion | 25 MB, deep recursion, shifted column | If you don't find the better state |
| 3. Ends at i | Short; any rule for neighbours is possible; elements can be rebuilt | Too slow for 200,000 elements | The answer here |
| 4. One number per length | Fast | Needs a proof; the array is easily misread | When the follow-up is asked, or for large n |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 3. Its state is one sentence, the code has two loops, and 3 million steps are no problem.

**Is it optimal?** No. Approach 4 is faster in theory, O(n log n). For n = 2500 both finish long before anyone notices a difference.

**When another one is better in practice:** Approach 4 for large arrays. On the other side, Approach 3 is the better basis if the rule changes, for example "the next element may be larger by at most 5". Approach 4 depends on the plain comparison of two numbers.

**Where to stop:** write Approach 3, test it, and then offer: "I can bring this down to O(n log n) with a binary search." Let the interviewer decide. Many want to see it, so be able to write it.

## 7. Interview script: code it and test it

### What I say while coding

> "`length[i]`: the longest one that ends at index i, with `nums[i]` as its last element. I say this first, because the loops follow from it."

> "Every entry starts with 1. One element alone is always allowed."

> "The inner loop only looks to the left. `nums[j] < nums[i]` is strict, so equal elements never stand together."

> "I update `best` after the inner loop, for every i. If I did it only when a longer one is found, an array of equal elements would give 0."

> "I return `best`, not the last entry."

### Testing out loud

**A normal case, `[10, 9, 2, 5, 3, 7, 101, 18]`:** the table is 1, 1, 1, 2, 2, 3, 4, 4. The maximum is 4. It returns 4. Correct.

**One element, `[5]`:** the inner loop doesn't run. `length[0]` is 1. It returns 1. Correct.

**All equal, seven times 7:** no element is smaller than another. All entries stay 1. It returns 1. Correct.

**Negative numbers, `[-3, -2, -1]`:** the entries are 1, 2, 3. The code never compares with 0. It returns 3. Correct.

**Falling, `[3, 2, 1]`:** nothing on the left is smaller. It returns 1. Correct.

**The best one ends earlier, `[4, 1, 3, 5, 2]`:** the entries are 1, 1, 2, 3, 2. It returns 3, although the last entry is 2. Correct.

**2500 rising numbers:** entry i is i + 1. It returns 2500. Correct.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 3 min | Strict, gaps allowed, n = 2500 |
| Recursion | 6 min | Choose or leave, last element needed |
| A better state | 7 min | "Ends at i", why the answer is the maximum |
| Code | 5 min | Two loops |
| Test | 4 min | Equal elements, best one in the middle |
| O(n log n) | 10 min | One number per length, sorted, code |
| Rebuild and other follow-ups | 7 min | Previous index for each element |
| Reserve | 3 min | |

**Where the time should go:** into the step from "what is the best so far?" to "what is the best that ends here?".

**If you get stuck:**

1. Write the two-parameter recursion and store its results. It is O(n²), and it fits the limit.
2. If you don't find the table, compute "the longest one that ends here" by hand under each number of an example. Most people find the rule while doing this.
3. If the O(n log n) idea doesn't come, don't guess code. Say what the inner loop searches for, and that you would like to replace it by a binary search. The interviewer can help from there.

## 9. Interviewer challenges

### About the state

#### Why can't length[i] be "the longest one within the first i elements"? That would give the answer directly.

**What they are testing:** whether you know why the state is chosen like this.

**How to reason:** try to add the next element. What must be known about the old subsequence?

**What I say:** "Because I couldn't continue from it. If I only know that the best of the first four elements has length 3, I can't say whether a 2 may be added. That depends on its last element, and there may be several best ones with different ends. With 'ends at i', the last element is known, and the check is one comparison. The price is small: I need a maximum at the end."

**Nuance:** in [[nc-house-robber|House Robber]] the state "the best of the first k houses" works. There, a new house only cares about a fixed distance, not about a value.

#### Could you also define it as "the longest one that starts at i"?

**What they are testing:** whether you understand the order in which a table is filled.

**How to reason:** which entries would be needed for i? Where do they stand?

**What I say:** "Yes. It's the mirror image. `start[i]` is 1 plus the best `start[j]` with j to the **right** and a larger element. So I have to fill the table from right to left. The result is the same maximum, with the same number of comparisons."

**Nuance:** with both tables together, `length[i] + start[i] - 1` is the longest one that passes through element i. That answers questions like "is this element part of some longest one?".

### About the choice of the approach

#### You know the O(n log n) solution. Why did you write the slower one?

**What they are testing:** whether you choose by the requirements, or show off.

**How to reason:** what does the limit need, and what are the risks of each version?

**What I say:** "With 2500 elements, the table needs three million simple steps. It's easy to check, and I can rebuild the elements from it. The faster version needs a proof that the array of ends is sorted. I'm happy to write it now. For 200,000 elements it would be my first choice."

**Nuance:** if the interviewer states the follow-up at the beginning, say the table in one minute and go directly to Approach 4.

#### What changes if equal elements are allowed next to each other?

**What they are testing:** whether you find every place that depends on "strictly".

**How to reason:** look at each comparison. In Approach 4, the search is the comparison.

**What I say:** "In the table, `<` becomes `<=`. The seven 7s then give 7. In Approach 4, I must search for the first entry that is larger than x. `Arrays.binarySearch` can't do that safely, because there are equal entries now, and it may return any of them. So I'd write the loop myself."

**Nuance:** the examples of the statement with different numbers don't show the difference. Only equal elements do.

## 10. Follow-up questions the interviewer might ask

**"Return the elements of one longest subsequence."**
For each i, also store `previous[i]`: the j that gave `length[i]` its value, or −1 if element i stands alone. Start at the index with the largest length and follow the links. The elements come out from last to first, so reverse them.

```text
index        0    1    2    3    4
nums         4    1    3    5    2
length       1    1    2    3    2
previous    -1   -1    1    2    1

start at index 3 (length 3):   3  ->  2  ->  1  ->  -1
elements:                      5      3      1
reversed:                      1  3  5
```

Notice that `previous` is written only when a **longer** one is found, so it always fits the final `length[i]`. O(n²) time, O(n) space. The same works in O(n log n): let `tails` hold indices instead of values. Then `previous[i]` is the index one place to the left of the place where i is written, at that moment. For this example it gives the same links.

**"n is up to 200,000."**
Then the pairs are 2 · 10^10, and only Approach 4 is left. That is [[cses-increasing-subsequence|Increasing Subsequence]]. O(n log n) time, O(n) space.

**"How many longest increasing subsequences are there?"**
Add a second table: `count[i]` is the number of the longest ones that end at i. If j gives a longer length, take over `count[j]`. If it gives an equal length, add `count[j]`. At the end, add the counts of all i with the best length. O(n²) time, O(n) space. The lesson [[a11-lis|Longest Increasing Subsequence]] has the program.

**"Neighbours in the subsequence may differ by at most d."**
In the table, one more condition in the `if`: `nums[i] - nums[j] <= d`. O(n²) time, O(n) space. The array of smallest ends doesn't work any more, because a smaller end is no longer always better: it may be too far away.

**"Boxes have a width and a height, and a box fits into another if both are smaller. How many can be nested?"**
Sort by width. For equal widths, put the larger height first, so that two boxes of the same width can't both be chosen. Then the answer is the longest increasing subsequence of the heights. O(n log n) time with Approach 4, O(n) space.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Returning the last entry.** `[4, 1, 3, 5, 2]` gives `2` instead of `3` (verified). Both official examples with different numbers end in an entry that is the maximum, so they don't show the mistake.
- **Remembering the past without the last element.** A recursion with i only can't decide whether element i may be chosen.
- **Calling `tails` the subsequence.** For `[4, 1, 3, 5, 2]` it is `[1, 2, 5]`, and these elements don't stand in this order in the input.

### Implementation mistakes

> [!MISTAKE] Updating `best` only when a longer one was found
> If `best = Math.max(best, length[i])` stands inside the `if`, it never runs for equal elements. `[7, 7, 7, 7, 7, 7, 7]` and `[5]` give `0` instead of `1` (verified). Update it after the inner loop.

- **Starting the entries with 0.** `[4, 1, 3, 5, 2]` gives `2` instead of `3` (verified): the first element of each subsequence isn't counted.
- **Passing on the wrong last element.** With `choose(nums, i + 1, prev)` in the "choose it" branch, `prev` stays −1 forever, and every element may be chosen. The result is `5` for five elements (verified).
- **Using the negative result of `binarySearch` as an index.** Without the line `k = -k - 1`, the program stops with an `ArrayIndexOutOfBoundsException` for index −1 at the first element (verified).
- **Searching all of `tails`.** The unused zeros behind `size` belong to no subsequence. `[1, 2, 3]` ends with an `ArrayIndexOutOfBoundsException` (verified). With `[-3, -2, -1]` the result is right by luck. So give `binarySearch` the range from 0 to `size`.

## 12. Pattern recognition

**The pattern:** dynamic programming with the state "ends at i". The last element is part of the question, because it decides what may follow. The lesson [[a11-subsequences|Subsequences]] compares this state with others, and [[a11-1d-dp|1D Dynamic Programming]] shows the family.

**Signals in the problem statement:**

- A subsequence is asked: the order is fixed, and gaps are allowed.
- Whether an element may be added depends only on the last one.
- "Longest" or "largest", and n is a few thousand: O(n²) is expected.

**Related problems in this list:**

- [[cses-increasing-subsequence|Increasing Subsequence]]: the same question with n up to 200,000. The O(n log n) way is explained there in full.
- [[cses-increasing-subsequence-ii|Increasing Subsequence II]]: the same table, but it counts, so the entries are added.
- [[nc-maximum-subarray|Maximum Subarray]]: also "ends at i", with only one possible predecessor.
- [[nc-longest-common-subsequence|Longest Common Subsequence]]: two sequences, so the state needs two indices.
- [[nc-longest-increasing-path-in-a-matrix|Longest Increasing Path in a Matrix]]: the same rule on a grid, where each cell has up to four possible predecessors.

**Takeaway:** when the next step depends on the last chosen element, put this element into the state. Then take the maximum over all possible ends.

## 13. 60-second revision card

**Key insight:** the longest increasing subsequence that ends at i is 1 plus the longest one that ends at a smaller element to the left.

**Invariant:** when i is computed, all entries to the left are final.

**Complexity:** O(n²) time, O(n) space. With one number per length and binary search: O(n log n) time.

**Code skeleton:**

```java title="Longest Increasing Subsequence with a table" fragment="public int lengthOfLIS(int[] nums)"
int[] length = new int[nums.length];
int best = 0;
for (int i = 0; i < nums.length; i++) {
    length[i] = 1;
    for (int j = 0; j < i; j++) {
        if (nums[j] < nums[i]) length[i] = Math.max(length[i], length[j] + 1);
    }
    best = Math.max(best, length[i]);
}
return best;
```

**Main traps:**

- Return the maximum, not the last entry.
- Every entry starts with 1, and `best` is updated for every i.
- `<` for strictly increasing.
- `tails` in the fast version is not the subsequence.

**What to say in one breath:** "For each element I compute the longest increasing subsequence that ends exactly there: one plus the best among the smaller elements to the left. The answer is the maximum of these values. That's O(n²) and enough for 2500 elements. For O(n log n), I keep the smallest end for each length and find the place of each new element by binary search."
