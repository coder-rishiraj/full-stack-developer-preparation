---
problemId: nc-jump-game
title: Jump Game
source: neetcode
sourceUrl: https://leetcode.com/problems/jump-game/
difficulty: medium
patterns: [greedy, dynamic-programming, arrays]
relatedLessons: [a10-local-vs-global, a11-1d-dp, a11-memoization, a1-recursion, a14-responding-to-hints]
companies: []
timeToSolve: 20
---

## 1. Problem restatement

You stand on the first position of an array. The number at your position says how far you may jump to the right **at most**. With a 3 you may move 1, 2 or 3 positions. With a 0 you cannot move at all.

Return `true` if you can get to the last position, and `false` if you cannot.

**Example 1**

- Input: `nums = [2, 3, 1, 1, 4]`
- Output: `true`
- Why: jump 1 step to index 1. The 3 there takes you to index 4, the last one.

**Example 2**

- Input: `nums = [3, 2, 1, 0, 4]`
- Output: `false`
- Why: from the first three positions you can get to index 3 at most. The number there is 0, so nobody gets past it.

**What the problem statement guarantees**

- The array has between 1 and 10^4 elements.
- Each number lies between 0 and 10^5. There are no negative numbers.
- You begin at index 0.

## 2. Practice first: try it before reading on

If you have not solved this problem yourself yet, stop here. The best solution has one loop and one variable. The path to it is worth more than the code, because the same path helps in many problems.

**How to practise**

1. Set a timer for 20 minutes and talk out loud.
2. Write the slow solution that tries every jump. Do not skip it.
3. Look for a question that this solution answers more than once.
4. Try your idea on `[2, 3, 0, 0, 1, 0]`. Which jumps lead into a trap?
5. Say in one sentence what a zero in the array means. Is one zero enough to block you?

Open a hint only after some minutes without progress.

> [!HINT] Hint 1: a small nudge
> You do not have to find the path. You only have to say whether one exists. For each position, ask only: can I get there, yes or no?

> [!HINT] Hint 2: the kind of tool you need
> If you can get to position 5, can you also get to position 4? Think about why the positions you can reach have no holes. How many numbers do you need to describe such a set?

> [!HINT] Hint 3: almost the whole plan
> Go from left to right and remember the furthest index that you can reach so far. At each index i, first check that i is not beyond it. Then see whether `i + nums[i]` is further. If you ever stand beyond the furthest reach, the answer is false.

**Check yourself before revealing the walkthrough**

- [ ] `[2, 3, 0, 0, 1, 0]` gives true, although it contains three zeros
- [ ] `[0]` gives true, and `[0, 2]` gives false
- [ ] `[3, 2, 1, 0, 4]` gives false, and my loop does not use the 4 at the end
- [ ] I can explain why the reachable positions have no holes
- [ ] I know the time and the extra space of my solution

## 3. Interview script: understand the problem (≈2 min)

The most common misunderstanding is the word "maximum". Clear it up first, then ask about zeros and about the smallest array.

**Me:** The number is the *maximum* jump length. So with a 3 I may also jump only 1 or 2 positions?

**Interviewer:** Yes, any length from 1 to 3.

**Me:** And a 0 means that I'm stuck there.

**Interviewer:** Right.

**Me:** Can I jump back to the left?

**Interviewer:** No, only forward.

**Me:** May a jump go past the end of the array? With `[5, 1]`, do I have to land exactly on the last index?

**Interviewer:** You have to be able to stand on the last index. A 5 lets you jump 1 step, so that case is true.

**Me:** So a number that is too large is never a problem. What about an array with one element?

**Interviewer:** You are at the end already.

**Me:** Then the answer is true, whatever the number is, even a 0. And I return only true or false, not the path?

**Interviewer:** Only true or false.

**Me:** Let me take an example with a trap: `[2, 3, 0, 0, 1, 0]`.

```text
index     0    1    2    3    4    5
value     2    3    0    0    1    0
                                   last

0 -> 2              stuck, value 0
0 -> 1 -> 2         stuck
0 -> 1 -> 3         stuck
0 -> 1 -> 4 -> 5    done
```

**Me:** The answer is true. The longest first jump, to index 2, is a mistake: it lands on a zero. So "always jump as far as possible" is not a rule I can trust.

### Given constraints

| Constraint | How it shapes the solution |
|---|---|
| 1 ≤ n ≤ 10^4, for n elements | n² is 10^8 steps at most, so a quadratic solution may pass. Trying all paths will not. |
| 0 ≤ nums[i] ≤ 10^5 | No negative numbers, so I never move to the left. `i + nums[i]` is at most about 1.1 · 10^5 and fits into an `int`. |
| The number is a maximum | From i, *all* positions from i + 1 to i + nums[i] can be reached. This is the property that the best solution uses. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| One element means true | The loop must not say false because of a 0 on the last index. |
| Large numbers may point past the end | In solutions that visit the targets, I have to cut at n - 1. |
| Only yes or no | I do not store a path. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| The input array is not changed | I only read it. |
| The array is not null or empty | The constraints say n ≥ 1. I add no check. |

### Edge cases I will keep in mind

- One element, and it is 0: `[0]` is true.
- Stuck at the start: `[0, 2]` is false.
- A zero at the very end does no harm: `[1, 0]` is true.
- One jump over a row of zeros: `[3, 0, 0, 0]` is true.
- A zero that cannot be jumped over: `[1, 0, 1]` is false.
- A number much larger than the array: `[100000, 0, 0]` is true.

## 4. Think out loud: from first idea to best solution

> "I first try every jump. That's exponential, because I ask the same question about the same position again and again. So I store the answer for each position: quadratic. Then I see that I never need the whole table, only the nearest good position. And in the end I turn the direction around, so that I read from left to right and can stop early."

### Approach 1: Try every jump (too slow)

#### What I say out loud

> "From each position I try all allowed jumps and ask whether the end can be reached from there. If one of them works, the answer is yes. That's certainly correct. But the number of paths can double with each new position, so it's exponential."

#### Intuition

The method `canReachEnd(i)` makes a promise: it says whether the last index can be reached from position i. To keep the promise, it asks the same question about each position that one jump can reach. All of them lie further right, so the calls come to an end. (See [[a1-recursion|Recursion]].)

This is the search for `[3, 2, 1, 0, 4]`. Each node is one call.

```mermaid title="All calls for [3, 2, 1, 0, 4]: every path ends at index 3"
flowchart TD
    A["index 0, value 3"] --> B["index 1, value 2"]
    A --> C["index 2, value 1"]
    A --> D["index 3, value 0: stuck"]
    B --> E["index 2, value 1"]
    B --> F["index 3, value 0: stuck"]
    C --> G["index 3, value 0: stuck"]
    E --> H["index 3, value 0: stuck"]
```

Notice that index 3 is asked four times, always with the same answer. Index 2 is asked twice.

#### Algorithm

`canReachEnd(i)`:

1. If i is the last index, return true.
2. For each j from i + 1 to `i + nums[i]`, but not past the last index: if `canReachEnd(j)`, return true.
3. Return false.

The answer is `canReachEnd(0)`.

#### Why it is correct

- **A yes is real:** each true comes from a chain of allowed jumps that ends at the last index.
- **A no is real:** a path from i has a first jump. The loop tries every possible one. If none of them leads to the end, there is no path.

#### Dry run

`[2, 3, 0, 0, 1, 0]`. The rows are in the order in which the calls return.

| Call | Jumps tried | Returns |
|---|---|---|
| canReachEnd(2) | none, the value is 0 | false |
| canReachEnd(3) | none, the value is 0 | false |
| canReachEnd(5) | this is the last index | true |
| canReachEnd(4) | to 5: true | true |
| canReachEnd(1) | to 2: false, to 3: false, to 4: true | true |
| canReachEnd(0) | to 1: true, so 2 is not tried again | true |

6 calls. The search goes into the two traps, comes back, and tries the next jump. There is nothing to undo, because each call has its own i.

#### Java code

```java title="Approach 1: try every jump (only for small n)"
class Solution {
    public boolean canJump(int[] nums) {
        return canReachEnd(nums, 0);
    }

    /** Can the last index be reached from position i? */
    private static boolean canReachEnd(int[] nums, int i) {
        int last = nums.length - 1;
        if (i == last) {
            return true;
        }
        int furthest = Math.min(last, i + nums[i]);   // do not jump past the end
        for (int j = i + 1; j <= furthest; j++) {
            if (canReachEnd(nums, j)) {
                return true;
            }
        }
        return false;
    }
}
```

#### Time complexity

**O(2ⁿ) in the worst case.** The worst inputs are the ones where the answer is no. Let every position reach index n - 2 exactly, and let the value there be 0, as in Example 2. Then the call for a position makes one call for each position between it and the trap. Each position further left doubles the number of calls. I counted 8 calls for n = 5, 256 for n = 10, and 16,777,216 for n = 26. That is 2ⁿ⁻². For n = 60 no computer would finish.

#### Space complexity

**O(n) auxiliary space** for the call stack. The deepest path visits every position, for example with only ones: 10,000 calls inside each other for the largest n. That ran on my machine with Java's default settings, but the limit depends on the machine and the settings.

#### The bridge to the next approach

> "Look at the tree: the same positions show up again and again. But the answer for a position does not depend on how I got there. So there are only n different questions. If I store each answer once, I never compute it twice. And if I go from right to left, all the answers I need are there already, and I don't need recursion."

### Approach 2: A table of good positions, from right to left

#### What I say out loud

> "I call a position good if the end can be reached from it. The last one is good. Then I go from right to left. A position is good if one of the positions it can jump to is good. At the end I look whether position 0 is good. That's quadratic at worst: about fifty million looks for ten thousand elements. It would run, but I think I can do better."

#### Intuition

To store the answers to smaller questions and build the next answer from them is called [[a11-1d-dp|dynamic programming]]. Here, the smaller questions are the positions further right.

```text
index     0    1    2    3    4    5
value     2    3    0    0    1    0
good      ?    ?    ?    ?    ?    yes     begin at the end
good      ?    ?    ?    ?    yes  yes     4 jumps to 5
good      ?    ?    no   no   yes  yes     zeros cannot move
good      ?    yes  no   no   yes  yes     1 can jump to 4
good      yes  yes  no   no   yes  yes     0 can jump to 1
```

#### Algorithm

1. Make a table `good` with n entries, all false. Set `good[n - 1] = true`.
2. For i from n - 2 down to 0: look at the positions from i + 1 to `min(n - 1, i + nums[i])`. If one of them is good, set `good[i] = true` and stop looking.
3. Return `good[0]`.

#### Why it is correct

When the loop comes to i, the entries for all positions further right are already right. Position i is good exactly if its first jump can go to a good position. The inner loop checks this for all possible first jumps. So `good[i]` is right too, and in the end `good[0]`.

#### Dry run

`[2, 3, 0, 0, 1, 0]`

| i | nums[i] | Positions looked at | good[i] |
|---|---|---|---|
| 5 | 0 | none, it is the last index | true |
| 4 | 1 | 5 good | true |
| 3 | 0 | none | false |
| 2 | 0 | none | false |
| 1 | 3 | 2 no, 3 no, 4 good | true |
| 0 | 2 | 1 good | true |

`good[0]` is true. 5 looks were needed.

#### Java code

```java title="Approach 2: a table of good positions, from right to left"
class Solution {
    public boolean canJump(int[] nums) {
        int last = nums.length - 1;
        boolean[] good = new boolean[nums.length];    // good[i]: the end can be reached from i
        good[last] = true;
        for (int i = last - 1; i >= 0; i--) {
            int furthest = Math.min(last, i + nums[i]);
            for (int j = i + 1; j <= furthest && !good[i]; j++) {
                good[i] = good[j];                    // one good target is enough
            }
        }
        return good[0];
    }
}
```

#### Time complexity

**O(n²) in the worst case.** For each i, the inner loop looks at up to n - 1 - i positions. The worst case is again the array in which all positions reach only index n - 2. No look is successful, so no loop ends early. For n = 10^4 I counted 49,985,001 looks. By the rough guide of 10⁸ simple steps per second that is about half a second.

#### Space complexity

**O(n) auxiliary space** for the table. No recursion.

#### The bridge to the next approach

> "What does the inner loop search? Any good position in the range from i + 1 to i + nums[i]. The range begins right next to i. So if there is a good position in it, then the *nearest* good position is in it as well. I never need the others. So one number replaces the table and the search: the index of the nearest good position on the right."

### Approach 3: Remember only the nearest good position

#### What I say out loud

> "I keep one variable, `goal`. At the beginning it's the last index. I go from right to left. If position i can jump to the goal or further, then i is good itself, and it becomes the new goal. At the end I check whether the goal has moved to position 0."

#### Intuition

Think of it as moving the finish line. If you can get from position 4 to the end, then it is enough to get to position 4. So position 4 is the new finish line, and the rest of the array can be forgotten.

```text
index     0    1    2    3    4    5
value     2    3    0    0    1    0
goal                               G     4 + 1 >= 5: move
                              G          3 + 0 <  4: stay
                              G          2 + 0 <  4: stay
                              G          1 + 3 >= 4: move
               G                         0 + 2 >= 1: move
          G                              the goal is index 0: true
```

#### Algorithm

1. Set `goal = n - 1`.
2. For i from n - 2 down to 0: if `i + nums[i] >= goal`, set `goal = i`.
3. Return whether `goal == 0`.

#### Why it is correct

**Invariant:** `goal` is the smallest good position among those already visited.

- It holds at the start: the last index is good.
- If `i + nums[i] >= goal`, position i can jump to the goal, since the jump may be shorter than the maximum. So i is good, and it is the smallest one now.
- If `i + nums[i] < goal`, the jumps from i end before the goal. All positions between i and the goal are not good. So i is not good, and the goal stays.

At the end, position 0 is good exactly if the goal is 0.

#### Dry run

`[2, 3, 0, 0, 1, 0]`

| i | i + nums[i] | goal before | Reaches the goal? | goal after |
|---|---|---|---|---|
| 4 | 5 | 5 | yes | 4 |
| 3 | 3 | 4 | no | 4 |
| 2 | 2 | 4 | no | 4 |
| 1 | 4 | 4 | yes | 1 |
| 0 | 2 | 1 | yes | 0 |

The goal is 0, so the answer is true.

#### Java code

```java title="Approach 3: remember only the nearest good position"
class Solution {
    public boolean canJump(int[] nums) {
        int goal = nums.length - 1;              // smallest index known to reach the end
        for (int i = nums.length - 2; i >= 0; i--) {
            if (i + nums[i] >= goal) {
                goal = i;                        // it is enough to get to i
            }
        }
        return goal == 0;
    }
}
```

#### Time complexity

**O(n) in every case**: one pass with one comparison per position.

#### Space complexity

**O(1) auxiliary space**: one index.

#### The bridge to the next approach

> "This is linear with one variable. It can't get faster in order of growth. But it always reads the whole array from the back, also for `[0, 1, 1, 1, …]`, where I'm stuck at once. Someone who walks from the front would see that immediately. So let me ask the question the other way round: not 'from where can I get to the end?', but 'how far can I get from the start?'"

### Approach 4: Furthest reach from the left (recommended)

#### What I say out loud

> "I go from left to right and keep the furthest index that I can reach. If I come to an index beyond it, I'm at a place nobody can get to, so the answer is false. Otherwise I update the reach with i plus the value at i. If I get through the whole array, the last index is reachable."

#### Intuition

The numbers are *maximum* lengths. If you can get to index 5 with some jump, you can make that jump shorter. So you can also stop at every index between its start and 5. Therefore the reachable positions are always one block from 0 to some index, **without holes**. One number describes the whole block: its right end.

```text
index     0    1    2    3    4    5
value     2    3    0    0    1    0

i = 0     [=========]                      reach max(0, 0 + 2) = 2
i = 1     [===================]            reach max(2, 1 + 3) = 4
i = 2     [===================]            reach max(4, 2 + 0) = 4
i = 3     [===================]            reach max(4, 3 + 0) = 4
i = 4     [========================]       reach max(4, 4 + 1) = 5
```

The zeros at 2 and 3 do no harm. At that time the block already ends at 4, so they lie inside it. A zero is a wall only if the block ends exactly there:

```text
index     0    1    2    3    4
value     3    2    1    0    4

i = 0     [==============]                 reach 3
i = 1     [==============]                 reach 3
i = 2     [==============]                 reach 3
i = 3     [==============]                 reach max(3, 3 + 0) = 3
i = 4                         outside      4 > 3: false
```

This is a **greedy** method: it keeps only the best reach and never goes back. It does not choose jumps. That matters, because rules that choose jumps, or that look only at the numbers, are wrong here:

| Rule | Input | Right answer | The rule returns |
|---|---|---|---|
| Always make the longest jump | `[2, 3, 0, 0, 1, 0]` | true | false, stuck at index 2 |
| A zero before the end blocks the way | `[2, 3, 0, 0, 1, 0]` | true | false |
| It is enough that the values sum to n - 1 or more | `[3, 2, 1, 0, 4]` | false | true, 3 + 2 + 1 + 0 = 6 |

I ran all three on these inputs.

#### Algorithm

1. Set `furthest = 0`.
2. For i from 0 to n - 1:
   - if `i > furthest`, return false;
   - set `furthest = max(furthest, i + nums[i])`.
3. Return true.

#### Why it is correct

**Invariant:** after index i has been processed, `furthest` is the largest index that can be reached by jumps from the positions 0 to i, and every index from 0 to `furthest` can be reached (as far as the array goes).

- **At the start** only index 0 can be reached, and `furthest` is 0.
- **Step, i ≤ furthest:** by the invariant, i can be reached. From i, all indices up to `i + nums[i]` can be reached. The old block reaches at least to i, so the two parts have no hole between them. The new block ends at the larger of the two ends.
- **Step, i > furthest:** no position before i can jump to i or past it. There is no way to jump back from the right. So neither i nor anything behind it can be reached, and false is right.

If the loop ends, the last index was not beyond the reach. So it can be reached.

**The 20-second version to say to the interviewer:**

> "Each number is a maximum, so every shorter jump is allowed too. That means that the positions I can reach form one block without holes, and I only need its right end. I scan from the left. Each index inside the block can move the end further. If I ever stand outside of the block, nothing can bring me there, and the answer is false."

#### Dry run

`[2, 3, 0, 0, 1, 0]`

| i | furthest before | i > furthest? | i + nums[i] | furthest after |
|---|---|---|---|---|
| 0 | 0 | no | 2 | 2 |
| 1 | 2 | no | 4 | 4 |
| 2 | 4 | no | 2 | 4 |
| 3 | 4 | no | 3 | 4 |
| 4 | 4 | no | 5 | 5 |
| 5 | 5 | no | 5 | 5 |

The loop ends: true.

#### Java code

```java title="Approach 4: furthest reach from the left (recommended)"
class Solution {
    public boolean canJump(int[] nums) {
        int furthest = 0;                        // every index up to here can be reached
        for (int i = 0; i < nums.length; i++) {
            if (i > furthest) {
                return false;                    // nobody can get to i or past it
            }
            furthest = Math.max(furthest, i + nums[i]);
        }
        return true;
    }
}
```

You can also return true as soon as `furthest` is at least n - 1. That saves some steps for large numbers, but it needs one more test. I leave it out.

#### Time complexity

**O(n) in the worst case**: at most one round per element, with one comparison and one addition. For n = 10^4 that is nothing to worry about. If the answer is false, the loop ends right behind the wall.

It is optimal. In the worst case a correct program has to look at essentially every element. Take an array with only ones, and change any one of them, but not the last, to 0. The answer changes from true to false.

#### Space complexity

**O(1) auxiliary space**: one index.

## 5. Comparison table

n = number of elements, at most 10^4. Nothing depends on chance.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Try every jump | O(2ⁿ) | O(2ⁿ) | O(n) for the call stack |
| 2. A table of good positions, from right to left | O(n²) | O(n²) | O(n) |
| 3. Remember only the nearest good position | O(n) | O(n) | O(1) |
| 4. Furthest reach from the left | O(n) | O(n), stops early if blocked | O(1) |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Try every jump | Follows the statement | Exponential | As the first idea, and as a check for small inputs |
| 2. A table of good positions, from right to left | Works for other jump rules too | Quadratic; a table | When a jump must have an exact length |
| 3. Remember only the nearest good position | Shortest code; follows from the table | Must read everything, from the back | When you came from the table and want to stay close to it |
| 4. Furthest reach from the left | Stops early; works on a stream; leads to Jump Game II | You have to see that there are no holes | The answer |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 4. It reads in the natural direction, and its proof is one sentence: the reachable positions have no holes.

**Is it optimal?** Yes, O(n) time and O(1) space. Approach 3 has the same bounds, so it is a full answer as well. If you derived it from the table and can explain it, you do not have to switch.

**When another one is better in practice:** if the rule is "exactly `nums[i]` steps" or "either 2 or 5 steps", then the reachable positions do have holes. Approaches 3 and 4 are then wrong, and the table of Approach 2 is the right tool.

**When to stop:** after Approach 4. Do not write code for the first two. Name them, give their cost, and say what makes them slow.

## 7. Interview script: code it and test it

### What I say while coding

> "`furthest` starts at 0, because I stand on index 0."

> "First the check, then the update. If i is outside of the block, its number must not count. I can never stand on it."

> "I add the *index* to the number. The number is a length, not a target."

> "I take the maximum. A small number at i must not pull the reach back."

> "No special case for one element. The loop runs once, 0 is not beyond 0, and I return true."

### Testing out loud

**Normal case:** `[2, 3, 0, 0, 1, 0]`. The reach goes 2, 4, 4, 4, 5, 5. No index is beyond it. Returns `true`. Correct.

**A wall:** `[3, 2, 1, 0, 4]`. The reach is 3 after each of the first four indices. Index 4 is beyond 3. Returns `false`. Correct. The 4 at the end is never used.

**One element, 0:** `[0]`. 0 > 0 is false, the reach stays 0. Returns `true`. Correct.

**Stuck at the start:** `[0, 2]`. The reach is 0. Index 1 is beyond it. Returns `false`. Correct.

**A zero at the end:** `[1, 0]`. The reach is 1. Index 1 is not beyond it. Returns `true`. Correct.

**One jump over zeros:** `[3, 0, 0, 0]`. The reach is 3 and stays there. Returns `true`. Correct.

**A zero that blocks:** `[1, 0, 1]`. The reach is 1, then max(1, 1 + 0) = 1. Index 2 is beyond it. Returns `false`. Correct.

**A very large number:** `[100000, 0, 0]`. The reach is 100000. It is never used as an index, so nothing goes out of bounds. Returns `true`. Correct.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 2 min | Maximum length, zeros, one element |
| Example by hand | 2 min | An array with a trap and a way around it |
| All jumps, then the table | 5 min | Exponential, then n²; say which work repeats |
| Find the one number | 5 min | No holes; the reach |
| Code | 3 min | One loop |
| Trace | 3 min | Normal case, wall, `[0]` |
| Challenges and follow-ups | the rest, about 25 min | Proof, exact jumps, then very likely Jump Game II |

**Where the time should go:** this problem is short, so expect a second one. Many interviewers continue with "and what is the smallest number of jumps?". Keep time for that.

**If you get stuck:**

1. Write the recursion. It is five lines, and it makes the repeated questions visible.
2. Ask what the answer depends on. Only the position. That gives you the table, and with it a complete solution.
3. Mark all reachable positions of an example by hand. You will see a block without holes.
4. If greedy ideas confuse you, look for one that chooses jumps, and break it with `[2, 3, 0, 0, 1, 0]`. Then drop the idea of choosing jumps.

The lesson [[a14-responding-to-hints|Responding to Interviewer Hints]] helps with the case where the interviewer pushes you from the table towards the reach.

## 9. Interviewer challenges

### About the idea

#### Why is one number enough to describe everything you can reach?

**What they are testing:** whether you know which property of the problem makes the short solution possible.

**How to reason:** suppose index 7 can be reached. Which jump led there, and what if you shorten it?

**What I say:** "Because there are no holes. The last jump to index 7 started at some j and had at least the length 7 minus j. All shorter jumps from j are allowed as well, so I can stop at every index between j and 7. And j itself can be reached, so I can say the same about j. In the end, everything from 0 to 7 can be reached. So the right end describes the whole set."

**Nuance:** this depends on the word "maximum". With exact jump lengths, `[2, 1, 0]` can reach index 2 but not index 1. Then I need the table.

#### Your loop looks at every index. But you would never stand on all of them on one path. Is that a problem?

**What they are testing:** whether you keep the set of reachable positions and one path apart.

**How to reason:** what does the loop follow: one player, or all players at the same time?

**What I say:** "The loop doesn't follow a path. It asks for each index whether *some* path leads there, and what this index adds to the reach. Each index inside the block can be reached by some path, so I may use its number. For a real path I would have to choose jumps. That's not needed for a yes or no."

**Nuance:** if they want a path, store for each improvement of the reach which index caused it. Then walk back from the end.

### About the code

#### Why do you check `i > furthest` before the update? Does the order matter?

**What they are testing:** whether you see the dangerous line.

**How to reason:** what would happen with the 4 at the end of `[3, 2, 1, 0, 4]`?

**What I say:** "It matters. If I'm outside of the block, I must not use the number there. If I leave the check out and only compare the reach with the last index at the end, `[3, 2, 1, 0, 4]` returns true: the 4 at the end pushes the reach to 8. The check makes sure that only reachable positions count."

**Nuance:** if the check comes after the update, `i > furthest` can never be true any more, since `i + nums[i]` is at least i. So this wrong order is the same as no check.

#### Can the last element ever change the answer?

**What they are testing:** precise reading, and the off-by-one at the end.

**How to reason:** what is the number on the last index good for?

**What I say:** "No. When I stand on the last index, I'm done. So its number doesn't matter. My loop reads it, but it only updates a reach that nobody uses after that. If I wrote a check like 'the reach is not beyond i, so I'm stuck', I would have to stop before the last index. Otherwise `[1, 0]` would return false."

**Nuance:** in Approach 3 the loop begins at n - 2 for the same reason.

#### Dynamic programming or greedy: which one is this?

**What they are testing:** whether you see how the two are related.

**How to reason:** compare what Approach 2 and Approach 4 store.

**What I say:** "The table is dynamic programming: one answer per position. The greedy version is the same computation, after I have noticed that the table has a very regular shape. From the left, it is a row of 'reachable' and then a row of 'not reachable'. So I store only the border."

**Nuance:** this shape has to be proved. The table from the *right*, "the end can be reached from i", does have holes. In the main example it is yes, yes, no, no, yes, yes. That version works with one number for another reason: only the nearest good position matters.

## 10. Follow-up questions the interviewer might ask

**"What is the smallest number of jumps?"**
That is [[nc-jump-game-ii|Jump Game II]]. Keep the same reach, and count how often you need a new jump: each time the scan arrives at the end of what the current number of jumps can reach. O(n) time, O(1) space.

**"Now the number is the exact jump length, not the maximum."**
Then there is only one path. Follow it: `i = i + nums[i]`, until you are at the end, past it, or on a zero. O(n) time, O(1) space.

**"You may jump by nums[i] to the left or to the right, and you have to reach a position with the value 0."**
This is a search in a graph. Each index is a node with at most two edges. Use [[a8-bfs|breadth-first search]] with a set of visited nodes, because you can now run in circles. O(n) time, O(n) space.

**"The jump length lies between a minimum and a maximum, and some positions are blocked."**
Now the reachable positions have holes. Keep a table of reachable positions, and a running count of the reachable ones in the window from i - max to i - min. Each index enters and leaves the window once. O(n) time, O(n) space.

**"Return the positions of one possible path."**
In Approach 3, each time the goal moves to i, position i can jump to the old goal. So collect the goals and reverse the list. For the main example that gives 0, 1, 4, 5. O(n) time, O(n) space for the output.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Reading the number as an exact length.** Then `[2, 3, 0, 0, 1, 0]` looks impossible: from 0 to 2, stuck.
- **Always making the longest jump.** The same array returns false. The best landing place is not the furthest one.
- **"Any zero blocks the way."** A zero blocks only if the reach ends exactly there. And a zero on the last index never matters.
- **Stopping at the exponential recursion with "I would add memoization".** Do the next step too, and say how many different questions there are: n.
- **Calling Approach 2 linear because each entry is computed once.** Computing one entry can take n looks.

### Implementation mistakes

> [!MISTAKE] Updating the reach without checking the index
> Without `if (i > furthest) return false`, and with `return furthest >= nums.length - 1` at the end, `[3, 2, 1, 0, 4]` returns true. The 4 is counted, although nobody can stand on it.

- **`furthest += nums[i]`.** The numbers are measured from i, not from the old reach. `[2, 1, 0, 0]` then returns true instead of false: the reach becomes 2 + 1 = 3.
- **Returning false when `furthest <= i` after the update.** On the last index this is a false alarm: `[1, 0]` returns false instead of true.
- **`>` instead of `>=` in Approach 3.** Reaching the goal exactly is enough. With `>`, `[1, 0]` returns false.
- **Visiting `nums[j]` for j up to `i + nums[i]` without a cut.** For `[100000, 0, 0]` that leaves the array. Use the minimum with the last index.
- **Starting Approach 3 with the goal at n.** The last index is n - 1.

## 12. Pattern recognition

**The pattern:** a reachable set without holes. Then one border replaces a table, and one scan moves the border.

**Signals in the problem statement:**

- "At most k steps", "up to", "maximum length": all shorter choices are allowed too.
- You move in one direction only.
- The question is yes or no, not which path.
- The table of a first solution looks like yes, yes, yes, no, no.

**Related problems in this list:**

- [[nc-jump-game-ii|Jump Game II]]: the same reach, but it counts jumps.
- [[nc-gas-station|Gas Station]]: one pass that decides whether you can go on, with an argument about failed starts.
- [[nc-merge-intervals|Merge Intervals]]: each index i is an interval from i to `i + nums[i]`. A gap between intervals is the wall.
- [[nc-word-break|Word Break]]: the same question about reaching the end, but with holes. There the table is needed.
- [[nc-climbing-stairs|Climbing Stairs]]: counts the paths instead of asking whether there is one.

**Takeaway:** if every shorter jump is allowed, the positions you can reach form one block. Remember its right end, and stop when you stand outside of it.

## 13. 60-second revision card

**Key insight:** the reachable positions have no holes, so their right end is all you need. Every index inside the block can push the end to `i + nums[i]`.

**Invariant:** all indices from 0 to `furthest` can be reached, and no jump from the positions seen so far goes beyond it.

**Complexity:** O(n) time, O(1) auxiliary space.

**Code skeleton:**

```java title="Jump Game: furthest reach" fragment="public boolean canJump(int[] nums)"
int furthest = 0;
for (int i = 0; i < nums.length; i++) {
    if (i > furthest) return false;              // check first ...
    furthest = Math.max(furthest, i + nums[i]);  // ... then use the number
}
return true;
```

**Main traps:**

- The number is a maximum, not an exact length.
- Check `i > furthest` before you use `nums[i]`.
- `i + nums[i]`, not `furthest + nums[i]`.
- A zero on the last index does not matter. `[0]` is true.

**What to say in one breath:** "Every shorter jump is allowed, so the positions I can reach form one block from the left. I keep its right end. I scan the array. If an index lies beyond the end, nobody can get there, so false. Otherwise it may push the end to i plus its number. If the scan gets through, the answer is true. Linear time, constant space."
