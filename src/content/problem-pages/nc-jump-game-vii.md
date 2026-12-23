---
problemId: nc-jump-game-vii
title: Jump Game VII
source: neetcode
sourceUrl: https://leetcode.com/problems/jump-game-vii/
difficulty: medium
patterns: [greedy, 1d-dp, sliding-window, prefix-sum, bfs]
relatedLessons: [a11-1d-dp, a11-tabulation, a2-sliding-window, a2-prefix-suffix, a8-bfs, a11-memoization]
companies: []
timeToSolve: 35
---

## 1. Problem restatement

You are given a string `s` of the characters `'0'` and `'1'`, and two numbers `minJump` and `maxJump`. You stand at index 0, which holds a `'0'`. A jump takes you forward by at least `minJump` and at most `maxJump` places. You must land inside the string, and only on a `'0'`. Return `true` if you can reach the last index, and `false` otherwise.

**Example 1** (a LeetCode example)

- Input: `s = "011010"`, `minJump = 2`, `maxJump = 3`
- Output: `true`
- Why: jump from index 0 to index 3, and from there to index 5, the last one.

**Example 2** (a LeetCode example)

- Input: `s = "01101110"`, `minJump = 2`, `maxJump = 3`
- Output: `false`
- Why: from index 0 only index 3 is possible. From 3 you could go to 5 or 6, but both hold a `'1'`.

**What the problem statement guarantees**

- 2 ≤ `s.length` ≤ 10^5.
- Each character is `'0'` or `'1'`, and `s[0]` is `'0'`.
- 1 ≤ `minJump` ≤ `maxJump` < `s.length`.

## 2. Practice first: try it before reading on

If you have not solved this yet, stop here and try. A correct solution is not hard to find. The difficulty is to make it fast when the jumps can be very long.

**How to practise**

1. Set a timer for 35 minutes and talk out loud.
2. Solve both examples by hand. Mark every index that you can reach.
3. Do the same for `s = "0100100"` with jumps of 2 or 3.
4. Write a first correct solution. Then count its steps for a string of length 100,000 and jumps from 1 to 50,000.
5. Ask yourself which work is repeated when you go from one index to the next.

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> Turn the question round. Do not ask where you can go from index i. Ask from which indices you could have come to index j.

> [!HINT] Hint 2: the kind of tool you need
> Those indices form one block without gaps. For the next j, the block moves by one place. You only need to know whether the block contains an index that can be reached. How can you keep this knowledge while the block moves?

> [!HINT] Hint 3: almost the whole plan
> Keep an array that says for each index whether it can be reached, and one counter: the number of reachable indices in the block from j − maxJump to j − minJump. When j grows by one, the index j − minJump enters the block and the index j − maxJump − 1 leaves it. Index j can be reached if it holds a '0' and the counter is above 0.

**Check yourself before revealing the walkthrough**

- [ ] `"011010"` with 2 and 3 gives `true`
- [ ] `"01101110"` with 2 and 3 gives `false`
- [ ] `"0000"` with 2 and 2 gives `false`, although there is no `'1'`
- [ ] A string that ends with `'1'` gives `false`
- [ ] My solution looks at each index only a few times, however long the jumps are

## 3. Interview script: understand the problem (≈4 min)

**Me:** I start at index 0 and jump to the right. A jump has a length between `minJump` and `maxJump`, and I must land on a `'0'`. May I jump over ones?

**Interviewer:** Yes. Only the landing place matters.

**Me:** Can I jump backwards, or past the end?

**Interviewer:** Neither.

**Me:** And I must land exactly on the last index. If that index holds a `'1'`, the answer is `false`. Let me try `"0100100"` with jumps of 2 or 3.

```text
index     0   1   2   3   4   5   6
s         0   1   0   0   1   0   0
          S       *   *       *   E

from 0:  2 and 3 are both '0'
from 2:  4 holds a '1',  5 is a '0'
from 5:  7 and 8 are outside            dead end
from 3:  5 is a '0',  6 is a '0'        the end
```

**Me:** Here the way over 2 and 5 ends badly: from 5 I can't jump, because a jump of 1 is not allowed. The way 0 → 3 → 6 works.

**Interviewer:** You may know Jump Game. Is this the same?

**Me:** There, if I can reach an index, I can reach every index before it as well. So one number, the farthest reach, was enough. Here that's not true: index 1 can't be reached, but 2 can. There are holes, from the ones and from the smallest jump. So I need to know for each index whether I can stand there.

**Interviewer:** Good. The string can have 100,000 characters.

**Me:** And the jumps can be almost as long as the string. So for each index there can be tens of thousands of indices to look at. That will be the difficulty.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| 2 ≤ `s.length` ≤ 10^5 | About 10^5 steps are fine, 10^10 are not. Start and end are different indices. |
| `s[0]` is `'0'` | The start is always a legal place. |
| 1 ≤ `minJump` ≤ `maxJump` < `s.length` | Every jump goes forward, so indices can be worked out from left to right. The range of jumps can be as wide as the string. |
| The last index must be reached exactly | If it holds a `'1'`, the answer is `false`. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| Ones between start and landing place don't matter | I check only the character where I land. |
| No jumps backwards or outside | The indices before 0 and after the end never count. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| Only yes or no is wanted | I don't have to store the way or its length. |
| The input keeps to the guarantees | I don't check for an empty string or for a `'1'` at index 0. |

### Edge cases I will keep in mind

- The shortest string: `"00"` with jumps of 1.
- The last index holds a `'1'`: `"01"` with jumps of 1.
- Only zeros, but the jumps don't fit: `"0000"` with jumps of exactly 2.
- Only zeros, and they fit: `"00000"` with jumps of exactly 2.
- One jump over everything: `"01110"` with 1 to 4.
- The same string with 1 to 3: the end is one place too far.
- The largest input, with very long jumps.

## 4. Think out loud: from first idea to best solution

> "I could try every jump, but then I visit the same indices many times. Better: for each index from left to right, I note whether it can be reached. To decide that, I look back at the block of indices from which I could come. With long jumps this block is large, and looking through it each time is too slow. But the block moves by only one place per index. So I can keep a counter for it. Or I turn it round and never look at an index twice when I look forward."

The array of notes is **dynamic programming** with true and false instead of numbers. [[cses-dice-combinations|Dice Combinations]] explains the technique from the beginning. The new difficulty on this page is that one entry depends on a very large number of earlier ones.

### Approach 1: Try every jump (too slow)

#### What I say out loud

> "From my index, I try each allowed jump, from short to long. If I land on a '0', I continue from there in the same way. If any way reaches the last index, the answer is true. If all fail, I go back."

#### Intuition

This is how a person would try it with a finger on the string. Here are all calls for `"0100100"` with jumps of 2 or 3. An arrow shows the length of the jump.

```mermaid title="All tried jumps for the string 0100100"
flowchart TD
    A["index 0"] -->|2| B["index 2"]
    A -->|3| C["index 3"]
    B -->|2| D["index 4 holds a 1"]
    B -->|3| E["index 5: dead end"]
    C -->|2| F["index 5: dead end, again"]
    C -->|3| G["index 6: the end"]
```

Notice that index 5 is tried twice. It was a dead end the first time, and nothing has changed since. The program does not remember that.

#### Algorithm

1. `reachesEnd(i)`: if i is the last index, return `true`.
2. For j from i + `minJump` to i + `maxJump`, but not past the end: if `s[j]` is `'0'` and `reachesEnd(j)` is `true`, return `true`.
3. If no jump worked, return `false`.
4. The answer is `reachesEnd(0)`.

#### Why it is correct

It returns `true` only after a chain of allowed jumps that ends at the last index. It returns `false` only after every allowed jump from i has failed. So it can't miss a way. Every jump goes forward, so the calls end.

#### Dry run

`s = "0100100"`, `minJump = 2`, `maxJump = 3`.

| Call | Jumps that are tried | Result |
|---|---|---|
| `reachesEnd(0)` | to 2 first | waits for index 2 |
| `reachesEnd(2)` | 4 holds a `'1'`, then to 5 | waits for index 5 |
| `reachesEnd(5)` | 7 is outside | `false`, and so index 2 is `false` too |
| `reachesEnd(3)` | called from 0; to 5 first | waits for index 5 |
| `reachesEnd(5)` | the same as before | `false` |
| `reachesEnd(6)` | the last index | `true`, and so 3 and 0 are `true` |

That is 6 calls. It returns `true`.

#### Java code

```java title="Approach 1: try every jump (only for small inputs)"
class Solution {
    public boolean canReach(String s, int minJump, int maxJump) {
        return reachesEnd(s, 0, minJump, maxJump);
    }

    /** Can I get from index i to the last index? */
    private static boolean reachesEnd(String s, int i, int minJump, int maxJump) {
        int last = s.length() - 1;
        if (i == last) return true;
        for (int j = i + minJump; j <= Math.min(i + maxJump, last); j++) {
            if (s.charAt(j) == '0' && reachesEnd(s, j, minJump, maxJump)) return true;
        }
        return false;
    }
}
```

#### Time complexity

**Exponential in n** in the worst case, where n is the length of the string. Take zeros with a single `'1'` at the end, and jumps of 1 or 2. Then every way fails, and all of them are tried. I counted 88 calls for n = 10, 10,945 for n = 20, 1,346,268 for n = 30 and 165,580,140 for n = 40. Each further index multiplies the calls by about 1.6.

#### Space complexity

**O(n)** for the call stack, when all jumps have length 1.

#### The bridge to the next approach

> "The result of an index never changes: 5 is a dead end, whichever way I came. There are only n indices, so I should decide each one once.
>
> I could store the results in the recursion. But with jumps of 1, it gets up to 100,000 calls deep. Since all jumps go forward, I can go through the indices from left to right with a loop."

### Approach 2: Look back from every index (too slow)

#### What I say out loud

> "`reachable[j]` says whether I can stand on index j. Index 0 is reachable. For any other j, `s[j]` must be '0', and there must be a reachable index i from which a jump leads to j. A jump has a length from `minJump` to `maxJump`. So i lies between j − `maxJump` and j − `minJump`. I look through this block."

#### Intuition

The question has been turned round. Instead of "where can I go from i", I ask "where could I have come from". All possible origins of j lie next to each other. I call this block the **window** of j.

```text
j = 5,  minJump = 2,  maxJump = 3

index        0   1   2   3   4   5   6
s            0   1   0   0   1   0   0
reachable    T   F   T   T   F   ?   .
                    [T   T]                  the window of j = 5
                     |   |
                     |   5 - minJump = 3
                     5 - maxJump = 2
```

Notice that the window ends `minJump` places before j, and not directly before it. Its length is `maxJump - minJump + 1`, here 2. Index 4 is not in it: from 4 to 5 the jump would be too short.

This is **[[a11-tabulation|tabulation]]**: `reachable` is filled from left to right, and every entry in the window of j is already final.

#### Algorithm

1. Make an array `reachable` of n values `false`. Set `reachable[0] = true`.
2. For j from 1 to n − 1: if `s[j]` is `'0'`, look through the indices from max(0, j − `maxJump`) to j − `minJump`. If one of them is reachable, set `reachable[j] = true`.
3. Return `reachable[n - 1]`.

#### Why it is correct

**Invariant:** when the loop comes to j, all entries before j are right.

To stand on j > 0, I must have made a last jump, from some index i. Then i was reachable, and j − i lies between `minJump` and `maxJump`. This means that i is in the window. The other way round, if the window has a reachable index and `s[j]` is `'0'`, one more jump leads to j. So the test finds exactly the reachable indices.

#### Dry run

`s = "0100100"`, `minJump = 2`, `maxJump = 3`.

| j | `s[j]` | Window (cut off at 0) | Found | `reachable[j]` |
|---|---|---|---|---|
| 1 | 1 | not looked at | | F |
| 2 | 0 | 0 to 0 | 0 | T |
| 3 | 0 | 0 to 1 | 0 | T |
| 4 | 1 | not looked at | | F |
| 5 | 0 | 2 to 3 | 2 | T |
| 6 | 0 | 3 to 4 | 3 | T |

`reachable[6]` is T, so it returns `true`. Index 5 is reachable too, although it is a dead end. That does no harm.

#### Java code

```java title="Approach 2: look back from every index (only for small inputs)"
class Solution {
    public boolean canReach(String s, int minJump, int maxJump) {
        int n = s.length();
        boolean[] reachable = new boolean[n];
        reachable[0] = true;
        for (int j = 1; j < n; j++) {
            if (s.charAt(j) == '0') {
                reachable[j] = anyReachable(reachable, Math.max(0, j - maxJump), j - minJump);
            }
        }
        return reachable[n - 1];
    }

    /** Is one of the indices from..to reachable? An empty range gives false. */
    private static boolean anyReachable(boolean[] reachable, int from, int to) {
        for (int i = from; i <= to; i++) {
            if (reachable[i]) return true;
        }
        return false;
    }
}
```

#### Time complexity

**O(n · w)**, where w = `maxJump - minJump + 1` is the length of the window. In the worst case w is about as large as n, which gives O(n²).

A bad input: n = 100,000 with jumps from 1 to 50,000. The string is a `'0'`, then 50,000 ones, then zeros. No zero after the ones can be reached, so each of these 49,999 windows is searched to its end. I counted 2,499,950,000 checks. At a rough 10^8 simple steps per second, that is about 25 seconds.

#### Space complexity

**O(n)** for the array.

#### The bridge to the next approach

> "What do I repeat? The window of j = 6 is 3 to 4, and the window of j = 5 was 2 to 3. They overlap: one index leaves on the left, one enters on the right. With a window of 50,000, I read 49,999 values again.
>
> And I don't need to know which index in the window is reachable, only whether there is one. A yes-or-no answer can't be updated when an index leaves: maybe it was the only one, maybe not. A **count** can. So I count the reachable indices in the window."

### Approach 3: Count the reachable indices in a moving window (recommended)

#### What I say out loud

> "I keep `open`, the number of reachable indices in the window of j. When j grows by one, index j − `minJump` enters the window. If it's reachable, I add 1. Index j − `maxJump` − 1 leaves. If it was reachable, I subtract 1. Then j is reachable exactly if `open` is above 0 and `s[j]` is '0'."

#### Intuition

This is a **[[a2-sliding-window|sliding window]]** of a fixed length over the array `reachable`. It is unusual in one point: the array is being filled while the window moves over it. That works because the window always stays at least `minJump` ≥ 1 places behind j.

```text
index        0   1   2   3   4   5   6
reachable    T   F   T   T   F   ?   ?

j = 5               [T   T]              open = 2
j = 6                   [T   F]          open = 1
                     |       |
                     |       4 enters: not reachable, + 0
                     2 leaves: reachable, - 1
```

Notice that the step from j = 5 to j = 6 reads two values, however long the window is.

The same idea works with **[[a2-prefix-suffix|prefix sums]]**: `before[k]` is the number of reachable indices among the first k. Then the count for a window is the difference of two entries. It costs an additional array. The counter is the same calculation with one variable.

#### Algorithm

1. `reachable[0] = true`, `open = 0`.
2. For j from 1 to n − 1:
   - If j ≥ `minJump` and `reachable[j - minJump]`, add 1 to `open`.
   - If j > `maxJump` and `reachable[j - maxJump - 1]`, subtract 1 from `open`.
   - Set `reachable[j]` to: `open > 0` and `s[j]` is `'0'`.
3. Return `reachable[n - 1]`.

#### Why it is correct

**Invariant:** after both updates in the round for j, `open` is the number of reachable indices i with j − `maxJump` ≤ i ≤ j − `minJump` and i ≥ 0.

- For j = 1 the window contains index 0 if `minJump` is 1, and nothing otherwise. The first update handles this.
- From j − 1 to j, both borders of the window move by one. The index j − `minJump` is new, and j − `maxJump` − 1 is no longer inside. All others stay. The conditions j ≥ `minJump` and j > `maxJump` make sure that both indices exist.
- An index that leaves was added earlier, with the same value, because an entry of `reachable` never changes after its round. So `open` never gets negative.

With the right count, the decision for j is the same as in Approach 2.

**The 20-second version to say to the interviewer:**

> "An index can be reached if it holds a zero and some reachable index lies between `maxJump` and `minJump` places before it. These candidates form a window that moves by one place with every index. I keep the number of reachable indices in it: one enters, one leaves. So each index costs constant time, and the whole string is O(n)."

#### Dry run

`s = "0100100"`, `minJump = 2`, `maxJump = 3`.

| j | `s[j]` | Enters | Leaves | `open` | `reachable[j]` |
|---|---|---|---|---|---|
| 1 | 1 | | | 0 | F |
| 2 | 0 | 0 is T, + 1 | | 1 | T |
| 3 | 0 | 1 is F | | 1 | T |
| 4 | 1 | 2 is T, + 1 | 0 is T, − 1 | 1 | F, it holds a `'1'` |
| 5 | 0 | 3 is T, + 1 | 1 is F | 2 | T |
| 6 | 0 | 4 is F | 2 is T, − 1 | 1 | T |

It returns `true`.

#### Java code

```java title="Approach 3: count the reachable indices in a moving window (recommended)"
class Solution {
    public boolean canReach(String s, int minJump, int maxJump) {
        int n = s.length();
        boolean[] reachable = new boolean[n];
        reachable[0] = true;
        int open = 0;                                       // reachable indices in the window of j
        for (int j = 1; j < n; j++) {
            if (j >= minJump && reachable[j - minJump]) open++;           // enters
            if (j > maxJump && reachable[j - maxJump - 1]) open--;        // leaves
            reachable[j] = open > 0 && s.charAt(j) == '0';
        }
        return reachable[n - 1];
    }
}
```

#### Time complexity

**O(n).** One round per index, with two look-ups and one decision. The lengths of the jumps play no role. For n = 10^5 that is 10^5 rounds. For the bad input from Approach 2, this replaces 2.5 · 10^9 checks.

In the worst case a correct algorithm must read essentially the whole string, so O(n) is optimal up to a constant factor.

#### Space complexity

**O(n)** for the array. Only the last `maxJump + 1` entries are ever read, so a ring buffer of that length would be enough. In the worst case this is O(n) again.

#### The bridge to the next approach

> "In time there's nothing left to gain in the order of growth. But this version always goes through the whole string. I could also start from index 0 and look forward, and stop as soon as I reach the end or have no index left. If I do this without care, I look at the same landing places again and again. So I need a rule that prevents this."

### Approach 4: Search forward with a border that never goes back

#### What I say out loud

> "I put index 0 into a queue. For each index I take out, I look at the places I can land on. The queue gives me the indices from left to right, so their landing ranges move to the right as well. I remember the last place I've already looked at, and start behind it. So no place is looked at twice."

#### Intuition

This is a **[[a8-bfs|breadth-first search]]** (BFS) over the indices. A usual BFS marks each index as seen. That is not enough here: it would still read the marks of the same places many times. Take 100,000 characters, all zeros except for a `'1'` at the end, and jumps from 1 to 50,000. That would be 3,749,975,000 looks.

The ranges help. Suppose I take out i, and later i′ > i. The range of i′ starts and ends further to the right. So everything up to the end of the range of i is settled.

```text
i = 0     range 2..3     looks at 2, 3                farthest = 3
i = 2     range 4..5     looks at 4, 5                farthest = 5
i = 3     range 5..6     5 is settled, looks at 6     the end

index            0   1   2   3   4   5   6
s                0   1   0   0   1   0   0
looked at from           0   0   2   2   3
                     ^
                     never looked at: every jump is too long
```

Notice that each index has at most one number in the last row. Now look at index 1. It lies before the first range, so nobody can land on it. In general, a place that is skipped between two ranges can't be reached later either, because all later ranges start even further to the right.

#### Algorithm

1. Put 0 into the queue. `farthest = 0` is the last place that is settled.
2. While the queue is not empty, take out i.
   - Look at each j from max(i + `minJump`, `farthest` + 1) to min(i + `maxJump`, n − 1).
   - If `s[j]` is `'0'`: return `true` if j is the last index. Otherwise add j to the queue.
   - Set `farthest` to the end of this range.
3. If the queue gets empty, return `false`.

#### Why it is correct

- **The queue is in ascending order:** each round adds only places behind `farthest`, from left to right. So the indices are taken out from left to right.
- **Only reachable indices are added:** j holds a `'0'` and is one allowed jump away from i, which is reachable.
- **None is missed:** let j be a reachable place, and let i be the first index in the queue from which a jump leads to j. When i is taken out, j is in its range. Could j be at most `farthest` already? Then an earlier range ended at j or behind it. That range also started before the range of i, so it contained j, and i would not be the first. So j is looked at in the round for i.
- **It ends:** each index is added at most once.

#### Dry run

`s = "0100100"`, `minJump = 2`, `maxJump = 3`.

| Taken out | Looks at | What happens | `farthest` | Queue after |
|---|---|---|---|---|
| 0 | 2 to 3 | both hold `'0'`, add them | 3 | 2, 3 |
| 2 | 4 to 5 | 4 holds a `'1'`, add 5 | 5 | 3, 5 |
| 3 | 6 to 6 | `'0'` at the last index | | return `true` |

Index 5 is never taken out, because the end is found first.

#### Java code

```java title="Approach 4: search forward with a border that never goes back"
import java.util.ArrayDeque;
import java.util.Queue;

class Solution {
    public boolean canReach(String s, int minJump, int maxJump) {
        int last = s.length() - 1;
        Queue<Integer> queue = new ArrayDeque<>();
        queue.add(0);
        int farthest = 0;                                   // every place up to here is settled
        while (!queue.isEmpty()) {
            int i = queue.remove();
            int end = Math.min(i + maxJump, last);
            for (int j = Math.max(i + minJump, farthest + 1); j <= end; j++) {
                if (s.charAt(j) == '0') {
                    if (j == last) return true;
                    queue.add(j);
                }
            }
            farthest = end;                                 // end never gets smaller
        }
        return false;
    }
}
```

#### Time complexity

**O(n).** The inner loop starts behind `farthest`, and `farthest` never goes back. So each place is looked at at most once over all rounds. Each index enters the queue at most once.

#### Space complexity

**O(n)** for the queue in the worst case. For 100,000 zeros and jumps from 1 to 50,000, the first round adds 50,000 indices.

## 5. Comparison table

n = the length of the string, w = `maxJump - minJump + 1`. No approach depends on chance.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Try every jump | exponential in n | exponential in n | O(n) call stack |
| 2. Look back from every index | O(n · w) | O(n · w), up to O(n²) | O(n) |
| 3. Count in a moving window | O(n) | O(n) | O(n) |
| 4. Search forward with a border | O(n), can stop early | O(n) | O(n) |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Try every jump | Follows the statement | Repeats dead ends; hopeless from about n = 45 | To explain the idea, and for small tests |
| 2. Look back | Easy to see that it is right | Up to 2.5 · 10^9 checks | As the step before Approach 3, or for short jumps |
| 3. Moving window | Short; the same work for every input | Two index borders to get right | The answer |
| 4. Search forward | Stops early; needs no array over all indices | The border needs a careful argument | If you think in graphs, or if the search often fails early |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 3. It grows out of the look-back table by one idea, and it has no special cases except the two borders.

**Is it optimal?** In time, yes: O(n), and the string must be read. The array could be shortened to the last `maxJump + 1` entries, which doesn't help for long jumps.

**When another one is better in practice:** Approach 4, if many strings are blocked near the start. It stops when the queue is empty. Approach 3 goes on to the end of the string.

**Where to stop:** after Approach 3 and one sentence about Approach 4. Both have the same order of growth, so writing both gains nothing.

## 7. Interview script: code it and test it

### What I say while coding

> "`reachable[0]` is true, that's the start. The loop begins at 1."

> "First the index that enters: j − `minJump`. It exists only if j is at least `minJump`."

> "Then the index that leaves. The window starts at j − `maxJump`, so the one that falls out is one further left: j − `maxJump` − 1. It exists if j is greater than `maxJump`."

> "I update `open` even if `s[j]` is a '1'. The window moves in any case. If I skipped the update, the count would be wrong for the next index."

> "At the end I read the entry for the last index. If it holds a '1', this entry is false."

### Testing out loud

**A normal case, `"011010"` with 2 and 3:** at j = 3, `open` is 1 from index 0, and `s[3]` is `'0'`, so 3 is reachable. At j = 4, index 0 leaves and `open` is 0. At j = 5, index 3 enters and `open` is 1. It returns `true`. Correct.

**A failing case, `"01101110"` with 2 and 3:** only 0 and 3 are reachable. At j = 7, index 5 enters with F and index 3 leaves, so `open` is 0. It returns `false`. Correct.

**The shortest string, `"00"` with 1 and 1:** at j = 1, index 0 enters. `open` is 1. It returns `true`. Correct.

**A `'1'` at the end, `"01"` with 1 and 1:** `open` is 1, but the character is `'1'`. It returns `false`. Correct.

**Zeros that don't fit, `"0000"` with 2 and 2:** 2 is reachable. At j = 3, index 1 enters with F and index 0 leaves. `open` is 0. It returns `false`. Correct: jumps of 2 only reach even indices.

**Zeros that fit, `"00000"` with 2 and 2:** at j = 4, index 2 enters. `open` is 1. It returns `true`. Correct.

**One long jump, `"01110"` with 1 and 4:** index 0 enters at j = 1 and is still inside at j = 4. It returns `true`. Correct.

**One place too far, `"01110"` with 1 and 3:** at j = 4, index 0 leaves. `open` is 0. It returns `false`. Correct.

**The largest input:** n = 100,000 with jumps from 1 to 50,000 and a wall of 50,000 ones after the start. It returns `false` after 99,999 rounds.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 4 min | Landing only on zeros, exact end, difference from Jump Game |
| By hand | 3 min | `"0100100"`, with a dead end |
| Look-back table | 7 min | Meaning of `reachable[j]`, the window, its cost |
| Moving window | 8 min | Why a count, what enters, what leaves |
| Code | 6 min | One loop, two borders |
| Test | 6 min | Examples, `"0000"` with 2 and 2 |
| Challenges and follow-ups | 9 min | Forward search, fewest jumps |
| Reserve | 2 min | |

**Where the time should go:** into the two borders of the window. Write them down for one concrete j before you code.

**If you get stuck:**

1. Code the look-back version first. It is correct, and you can improve it.
2. Write the windows of two neighbouring indices below each other. What changes?
3. If the counter goes wrong, print j, the entering index and the leaving index for a string of seven characters.

## 9. Interviewer challenges

### About the difference from Jump Game

#### In Jump Game, one variable for the farthest reach was enough. Why do you need an array?

**What they are testing:** whether you notice which property has been lost.

**How to reason:** find an index that lies before the farthest reach but can't be reached.

**What I say:** "In [[nc-jump-game|Jump Game]] every index up to the farthest reach can be reached, because a jump may always be shorter. Here a jump has a smallest length, and places with a '1' are forbidden. So the reachable indices have holes. For `"0000"` with jumps of exactly 2, a farthest reach of 4 lies past the end. But index 3 can't be reached. One number would say `true`, and the right answer is `false`."

**Nuance:** Approach 4 has a variable `farthest` too, but with another meaning. It says how far I have looked, not how far everything can be reached. The queue holds the information about the holes.

### About the window

#### Why do you count? Wouldn't a variable "there is a reachable index in the window" do?

**What they are testing:** whether you know what an update needs.

**How to reason:** the window holds two reachable indices, and one leaves. What should the variable say now?

**What I say:** "With yes or no, I can't tell whether the index that leaves was the only one. A count can be reduced by one, and it says 'none left' at 0. Another good choice is the position of the last reachable index that has entered the window. As long as it's at least j − `maxJump`, there is one. That needs no subtraction at all."

**Nuance:** the version with the last position works because the newest index always stays in the window longest. For a question like "the smallest value in the window" neither a count nor a position is enough, and you would need a [[a5-monotonic-queue|monotonic queue]].

#### You read `reachable` while you are still filling it. Is that safe?

**What they are testing:** the order of the calculation.

**How to reason:** which is the largest index that you read in the round for j?

**What I say:** "The largest one is j − `minJump`. `minJump` is at least 1, so that's at most j − 1. These entries are final. If `minJump` could be 0, an index would depend on itself, and I'd have to think again."

**Nuance:** for the same reason the prefix sums can't be computed in advance. They must grow together with `reachable`.

### About the forward search

#### Your BFS skips places between `farthest` and i + `minJump`. Could one of them be reached later?

**What they are testing:** the correctness of the border.

**How to reason:** who could still land on such a place? Which indices come after i in the queue?

**What I say:** "Let j be such a place, so j is smaller than i + `minJump`. Every index that comes later is larger than i, so its shortest jump lands behind i + `minJump`. And the earlier indices have already looked at everything in their ranges. So nobody can reach j."

**Nuance:** this needs the queue to be in ascending order. With a stack instead of a queue (depth-first search), a later index can be smaller, and the border would skip places that are reachable.

## 10. Follow-up questions the interviewer might ask

**"What is the smallest number of jumps?"**
Use Approach 4 and count the rounds of the BFS level by level, as in [[nc-jump-game-ii|Jump Game II]]. The first time the last index is found, the level is the answer. O(n) time and space.

**"In how many ways can you reach the end?"**
Store the number of ways instead of true and false. `open` becomes the sum of the ways in the window, modulo some number. Subtract the entry that leaves, and add the modulus if the result is negative. O(n) time and space.

**"Every place has a price. Find the cheapest way."**
`cost[j]` is the price of j plus the smallest cost in the window. The smallest value of a moving window needs a [[a5-monotonic-queue|monotonic queue]]. O(n) time, O(w) space for the queue and O(n) for the costs.

**"You may also jump backwards."**
Then the order from left to right is lost, and so are the table and the border. Use a BFS with marks. To skip places that have been seen, keep the unseen places in a structure that finds the next one, such as union-find. Each place is removed once, so this takes nearly O(n) time, and O(n) space.

**"The characters arrive one by one."**
Approach 3 can do that. For each new character it says whether this index can be reached. It needs only the last `maxJump + 1` entries, in a ring buffer: O(1) time per character, O(`maxJump`) space.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Using the farthest reach from Jump Game.** `"0000"` with 2 and 2 gives `true` instead of `false` (verified).
- **Believing that a BFS with marks is fast enough.** Each index is added once, but the same places are looked at again and again: 3,749,975,000 looks for 99,999 zeros and a final `'1'`, with jumps from 1 to 50,000 (counted).
- **Treating ones as walls.** You may jump over them. Only the landing place counts.

### Implementation mistakes

> [!MISTAKE] The wrong index leaves the window
> `if (j >= maxJump && reachable[j - maxJump]) open--` removes an index one round too early, and the longest jump is lost. `"0100100"` with 2 and 3 gives `false` instead of `true` (verified).

- **Never subtracting.** Then `open` only grows, and `"01101110"` with 2 and 3 gives `true` instead of `false` (verified).
- **Not checking the character.** With `reachable[j] = open > 0`, `"01"` with 1 and 1 gives `true` (verified).
- **Skipping the round for a `'1'` with `continue`.** The window must move in every round, even if j itself can't be reached.
- **Starting the inner loop of the BFS only at `farthest + 1`.** Then jumps that are too short are allowed. Take the larger one of `farthest + 1` and i + `minJump`.

## 12. Pattern recognition

**The pattern:** a table where each entry depends on a block of earlier entries, and the block moves along with the index. Keep a summary of the block (a count, a sum, a minimum) instead of reading it again. See [[a11-1d-dp|1D Dynamic Programming]] and [[a2-sliding-window|Sliding Window]].

**Signals in the problem statement:**

- "From i you can go to i + a up to i + b": a range of steps, not a short list.
- The range can be as long as the input, so looking through it each time is O(n²).
- You move in one direction only, so there is an order for the table.
- You only need a small fact about the block, such as "is there one?".

**Related problems in this list:**

- [[nc-jump-game|Jump Game]]: no smallest jump and no forbidden places, so one number is enough.
- [[nc-jump-game-ii|Jump Game II]]: the fewest jumps, with levels of a hidden BFS.
- [[cses-dice-combinations|Dice Combinations]]: a window of six entries, and their sum. With a large dice you would use the same trick.
- [[cses-sliding-window-sum|Sliding Window Sum]]: the moving sum alone, without a table.
- [[cses-removing-digits|Removing Digits]]: a table where each entry looks back at only a few places.

**Takeaway:** first write the slow look-back. Then ask what changes in the block when the index moves by one. Usually it is two values.

## 13. 60-second revision card

**Key insight:** j can be reached if `s[j]` is `'0'` and the window from j − `maxJump` to j − `minJump` contains a reachable index. Keep the count of these.

**Invariant:** in the round for j, `open` is the number of reachable indices in the window of j.

**Complexity:** O(n) time, O(n) space, for every length of the jumps.

**Code skeleton:**

```java fragment="public boolean canReach(String s, int minJump, int maxJump)" title="Jump Game VII"
int n = s.length(), open = 0;
boolean[] reachable = new boolean[n];
reachable[0] = true;
for (int j = 1; j < n; j++) {
    if (j >= minJump && reachable[j - minJump]) open++;
    if (j > maxJump && reachable[j - maxJump - 1]) open--;
    reachable[j] = open > 0 && s.charAt(j) == '0';
}
return reachable[n - 1];
```

**Main traps:**

- The leaving index is j − `maxJump` − 1.
- Move the window in every round, also for a `'1'`.
- The farthest reach alone is not enough.
- The last index may hold a `'1'`.

**What to say in one breath:** "I go from left to right and note which indices I can reach. An index needs a zero and a reachable index between `maxJump` and `minJump` places before it. That's a window that moves by one place each time, so I keep the number of reachable indices in it: add the one that enters, subtract the one that leaves. That's O(n), however long the jumps are."
