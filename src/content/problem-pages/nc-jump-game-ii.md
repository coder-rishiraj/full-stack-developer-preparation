---
problemId: nc-jump-game-ii
title: Jump Game II
source: neetcode
sourceUrl: https://leetcode.com/problems/jump-game-ii/
difficulty: medium
patterns: [greedy, bfs, dynamic-programming]
relatedLessons: [a10-local-vs-global, a8-bfs, a11-1d-dp, a10-interval-scheduling, a2-intervals]
companies: []
timeToSolve: 25
---

## 1. Problem restatement

You stand on index 0 of an array. The number at your position is the **maximum** length of your next jump to the right. With a 3 you may move 1, 2 or 3 positions.

Return the smallest number of jumps that takes you to the last index. The input is always made so that the last index can be reached.

**Example 1**

- Input: `nums = [2, 3, 1, 1, 4]`
- Output: `2`
- Why: jump from index 0 to index 1, and from there with length 3 to index 4. One jump is not enough, because index 0 reaches only index 2.

**Example 2**

- Input: `nums = [2, 3, 0, 1, 4]`
- Output: `2`
- Why: again 0 to 1 to 4. The jump from 0 to 2 would end on a zero.

**What the problem statement guarantees**

- The array has between 1 and 10^4 elements.
- Each number lies between 0 and 1000.
- The last index can be reached.

## 2. Practice first: try it before reading on

If you have not solved this problem yourself yet, stop here. The final loop has about five lines, and nearly every line can go wrong by one. So do not only look for the idea, also trace it.

**How to practise**

1. Set a timer for 25 minutes and talk out loud.
2. Write down a slow solution that is certainly right.
3. Take `[2, 4, 1, 1, 2, 2, 1, 0]`. Mark all positions that you can reach with one jump. Then all that are new with two jumps.
4. Look at the marked groups. What shape do they have?
5. When your code is done, trace it on `[0]` and on `[1, 1, 1, 1]`. Count the jumps with your fingers.

Open a hint only after some minutes without progress.

> [!HINT] Hint 1: a small nudge
> Do not ask "which jump should I make now?". Ask "which positions can I reach with one jump? With two jumps?"

> [!HINT] Hint 2: the kind of tool you need
> The smallest number of steps between two points, where every step costs the same: that is what breadth-first search computes, level by level. Here, each level is a block of neighbouring indices.

> [!HINT] Hint 3: almost the whole plan
> Scan from the left. Keep the end of the current block and the furthest index that any position seen so far can reach. When the scan arrives at the end of the block, you need one more jump, and the furthest index becomes the new end. Do not let the last index start another jump.

**Check yourself before revealing the walkthrough**

- [ ] `[2, 4, 1, 1, 2, 2, 1, 0]` gives 3
- [ ] `[0]` gives 0, and `[5, 0]` gives 1
- [ ] `[1, 1, 1, 1]` gives 3, not 4
- [ ] I can say why "always make the longest jump" is wrong, with an example
- [ ] I can explain why the last index must not be processed

## 3. Interview script: understand the problem (≈2 min)

You often get this problem right after [[nc-jump-game|Jump Game]]. The rules are the same, so confirm them quickly. The new parts are the counting and the guarantee.

**Me:** The number is a maximum, so I may jump any shorter distance too?

**Interviewer:** Yes.

**Me:** Only to the right, and I may not land outside of the array?

**Interviewer:** Right. You have to end on the last index.

**Me:** Every jump counts as one, whether it is long or short?

**Interviewer:** Yes. I want the smallest number of jumps.

**Me:** Is it possible that the last index can't be reached?

**Interviewer:** No, that's guaranteed.

**Me:** Good, then I need no value for "impossible". With one element I'm already there, so the answer is 0?

**Interviewer:** Yes.

**Me:** Can there be zeros on the way?

**Interviewer:** Yes. But there's always some path around them.

**Me:** Let me take `[2, 4, 1, 1, 2, 2, 1, 0]`.

```text
index     0    1    2    3    4    5    6    7
value     2    4    1    1    2    2    1    0

longest jump first:    0 -> 2 -> 3 -> 4 -> 6 -> 7     5 jumps
better:                0 -> 1 -> 5 -> 7               3 jumps
```

**Me:** From 0 I can go to 1 or 2. If I take the longer jump, I land on a 1 and lose time. Index 1 has a 4 and brings me to index 5. So the answer is at most 3. Two jumps aren't enough: with one jump I'm at 1 or 2, and from there index 5 is the furthest place. So it's 3.

### Given constraints

| Constraint | How it shapes the solution |
|---|---|
| 1 ≤ n ≤ 10^4, for n elements | Trying all paths is out of the question. A quadratic table may pass. |
| 0 ≤ nums[i] ≤ 1000 | From one position there are at most 1000 targets. So a table costs at most about 10^7 steps. |
| The last index can be reached | No return value for "impossible". The scan can never get stuck. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| Every jump costs 1 | The first level that contains the end gives the answer. With different costs I would need another method. |
| One element gives 0 | The loop must not count a jump there. |
| Zeros are possible | In a table I need a value for "the end cannot be reached from here". |

### My assumptions

| Assumption | Why I state it |
|---|---|
| The input array is not changed | I only read it. |
| I return the number only, not the path | The statement asks for the number. The path is a follow-up. |

### Edge cases I will keep in mind

- One element: `[0]` needs 0 jumps.
- One jump that could go far past the end: `[5, 0]` needs 1.
- Only ones: `[1, 1, 1, 1]` needs n - 1 = 3 jumps.
- One jump over zeros: `[3, 0, 0, 0]` needs 1.
- A zero that must be avoided: `[2, 3, 0, 1, 4]` needs 2.

## 4. Think out loud: from first idea to best solution

> "First I try all jumps and take the minimum. That's exponential. The answer for a position is always the same, so a table makes it quadratic at worst. Then I see that all jumps cost the same. So it's a shortest path without weights: breadth-first search. And its levels turn out to be blocks of neighbouring indices. A block needs only two numbers, and the queue disappears."

### Approach 1: Try every jump and take the minimum (too slow)

#### What I say out loud

> "From each position I try all allowed jumps, and ask for each target how many more jumps it needs. I take the smallest and add one. That's right by definition, but the number of calls doubles with each extra position in the worst case."

#### Intuition

The method `fewest(i)` promises to return the smallest number of jumps from i to the last index. It asks the same question for every position that it can jump to. All of them lie further right, so this ends.

Some positions may be dead ends, for example a zero. They need a value that never wins the minimum. No path visits an index twice, so a real answer is at most n - 1. So the value n can stand for "impossible".

```mermaid title="All calls for [2, 3, 1, 1, 4]"
flowchart TD
    A["index 0: 2"] --> B["index 1: 1"]
    A --> C["index 2: 2"]
    B --> D["index 2: 2"]
    B --> E["index 3: 1"]
    B --> F["index 4: 0"]
    C --> G["index 3: 1"]
    D --> H["index 3: 1"]
    E --> I["index 4: 0"]
    G --> J["index 4: 0"]
    H --> K["index 4: 0"]
```

The number after the colon is what the call returns. Notice that index 2 is computed twice, and index 3 three times.

#### Algorithm

`fewest(i)`:

1. If i is the last index, return 0.
2. Set `best = n` ("impossible").
3. For each j from i + 1 to `i + nums[i]`, but not past the end: `best = min(best, 1 + fewest(j))`.
4. Return `best`.

#### Why it is correct

Every path from i begins with one of the jumps in the loop. After a jump to j, the best way to continue is the best way from j. So the minimum over all j is the best answer for i. If all targets are dead ends, `1 + n` never beats `best = n`, so the value n is passed on.

#### Dry run

`[2, 3, 1, 1, 4]`, in the order in which the calls return. The calls for index 4 return 0 and are left out.

| Call | Targets and their answers | Returns |
|---|---|---|
| fewest(3), called from 2 | 4: 0 | 1 |
| fewest(2), called from 1 | 3: 1 | 2 |
| fewest(3), called from 1 | 4: 0 | 1 |
| fewest(1), called from 0 | 2: 2, 3: 1, 4: 0 | 1 |
| fewest(3), called from 2 | 4: 0 | 1 |
| fewest(2), called from 0 | 3: 1 | 2 |
| fewest(0) | 1: 1, 2: 2 | 2 |

11 calls in total, 4 of them for index 4. The answer is `2`. There is nothing to undo, since each call only has its own `best`.

#### Java code

```java title="Approach 1: try every jump and take the minimum (only for small n)"
class Solution {
    public int jump(int[] nums) {
        return fewest(nums, 0);
    }

    /** Fewest jumps from i to the last index; nums.length means "impossible". */
    private static int fewest(int[] nums, int i) {
        int last = nums.length - 1;
        if (i == last) {
            return 0;
        }
        int best = nums.length;                  // more than any real answer
        for (int j = i + 1; j <= Math.min(last, i + nums[i]); j++) {
            best = Math.min(best, 1 + fewest(nums, j));
        }
        return best;
    }
}
```

#### Time complexity

**O(2ⁿ) in the worst case.** If every number is large enough to reach the end, the call for i calls all positions to its right. Each position further left doubles the number of calls. I counted 512 calls for n = 10 and 524,288 for n = 20, which is 2ⁿ⁻¹. The answer is 1 in both cases, but the code does not stop when it finds it.

#### Space complexity

**O(n) auxiliary space** for the call stack. With only ones, the depth is n, up to 10,000 calls inside each other. That case ran on my machine with Java's default settings, but this depends on the machine and the settings.

#### The bridge to the next approach

> "Index 3 is computed three times in this small tree. The result depends only on the index. So I store it. If I fill the table from the right, all targets of a position are finished before I need them."

### Approach 2: A table of fewest jumps, from right to left

#### What I say out loud

> "`fewest[i]` is the smallest number of jumps from i to the end. The last entry is 0. For each i from right to left I take the minimum over all targets and add one. There are at most 1000 targets per position, so about ten million steps for the largest input. That would pass."

#### Intuition

This is the same rule as before, with one entry per index instead of many calls. It is [[a11-1d-dp|dynamic programming]] on the suffixes: the answer for "from here to the end".

```text
index      0    1    2    3    4    5    6    7
value      2    4    1    1    2    2    1    0
fewest     3    2    4    3    2    1    1    0
           |    |                   |
           |    +-- targets 2..5: 4, 3, 2, 1    best 1, so 1 + 1 = 2
           +------- targets 1..2: 2, 4          best 2, so 2 + 1 = 3
```

Notice index 1 and index 2. Index 2 lies nearer to the end, but it needs four jumps, and index 1 only two.

#### Algorithm

1. Make a table `fewest` with n entries. `fewest[n - 1] = 0`.
2. For i from n - 2 down to 0:
   - set `fewest[i] = n`;
   - for each j from i + 1 to `min(n - 1, i + nums[i])`: `fewest[i] = min(fewest[i], 1 + fewest[j])`.
3. Return `fewest[0]`.

#### Why it is correct

When i is processed, all entries to its right are right. The first jump from i goes to one of the j in the loop, and the rest of a best path is a best path from j. So the minimum is right. A dead end keeps the value n. Another position that can only reach dead ends computes `min(n, 1 + n) = n`, so it is a dead end as well.

#### Dry run

`[2, 4, 1, 1, 2, 2, 1, 0]`

| i | nums[i] | Targets with their entries | fewest[i] |
|---|---|---|---|
| 6 | 1 | 7: 0 | 1 |
| 5 | 2 | 6: 1, 7: 0 | 1 |
| 4 | 2 | 5: 1, 6: 1 | 2 |
| 3 | 1 | 4: 2 | 3 |
| 2 | 1 | 3: 3 | 4 |
| 1 | 4 | 2: 4, 3: 3, 4: 2, 5: 1 | 2 |
| 0 | 2 | 1: 2, 2: 4 | 3 |

13 looks. The answer is `3`. The recursion of Approach 1 needs 39 calls for the same array.

#### Java code

```java title="Approach 2: a table of fewest jumps, from right to left"
class Solution {
    public int jump(int[] nums) {
        int n = nums.length;
        int[] fewest = new int[n];               // fewest[i]: jumps from i to the last index
        for (int i = n - 2; i >= 0; i--) {
            fewest[i] = n;                       // "impossible" until a target is found
            for (int j = i + 1; j <= Math.min(n - 1, i + nums[i]); j++) {
                fewest[i] = Math.min(fewest[i], 1 + fewest[j]);
            }
        }
        return fewest[0];
    }
}
```

#### Time complexity

**O(n · min(n, M)) in the worst case**, where M is the largest number, at most 1000. Each position looks at no more than M targets, and no more than there are to its right. With 10^4 elements that are all 1000, I counted 9,499,500 looks. That is about a tenth of a second by the rough guide of 10⁸ simple steps per second. Without the limit on the numbers this would be O(n²).

#### Space complexity

**O(n) auxiliary space** for the table.

#### The bridge to the next approach

> "It's fast enough for these limits. But I compute the exact answer for every position, also for those that the best path never comes near. I only want the distance from 0. All jumps cost the same. For equal costs there's a direct method: first everything that is one jump away, then everything that is two jumps away, and so on. The first time I see the last index, I'm done."

### Approach 3: Breadth-first search with a queue

#### What I say out loud

> "I see each index as a node, with an edge to every index that one jump can reach. I need the shortest path from 0 to the last node, and all edges cost 1. That's breadth-first search. I process the queue level by level. The number of the level is the number of jumps."

#### Intuition

**Breadth-first search** (BFS) visits a graph in rings around the start. Level 0 is the start. Level 1 is everything one edge away. Level k + 1 is everything that can be reached from level k and was not seen before. So a node is found at its smallest distance. (See [[a8-bfs|Breadth-First Search]].)

```mermaid title="BFS levels for [2, 4, 1, 1, 2, 2, 1, 0]; edges show who found a node first"
flowchart TD
    A["level 0: index 0"] --> B["level 1: index 1"]
    A --> C["level 1: index 2"]
    B --> D["level 2: index 3"]
    B --> E["level 2: index 4"]
    B --> F["level 2: index 5"]
    E --> G["level 3: index 6"]
    F --> H["level 3: index 7, the end"]
```

Read the levels: 0, then 1 to 2, then 3 to 5, then 6 to 7. Each level is a block of neighbouring indices. Keep this in mind for the next step.

#### Algorithm

1. Put index 0 into a queue and mark it as seen. `jumps = 0`.
2. While the queue is not empty, process as many entries as it holds now (this is one level):
   - if the entry is the last index, return `jumps`;
   - otherwise add every target that was not seen before, and mark it.
3. After each level, `jumps++`, and continue with step 2.

#### Why it is correct

By induction, level k contains exactly the indices whose smallest number of jumps is k. That is true for level 0. An index with the distance k + 1 has a predecessor on a best path with the distance k. That one is in level k, so the index is found from there. It was not found earlier, because then its distance would be smaller. So when the last index comes out of the queue, `jumps` is its smallest distance.

#### Dry run

`[2, 4, 1, 1, 2, 2, 1, 0]`

| jumps | Queue at the start of the level | What is added |
|---|---|---|
| 0 | 0 | from 0: 1, 2 |
| 1 | 1, 2 | from 1: 2 is known, then 3, 4, 5. From 2: 3 is known |
| 2 | 3, 4, 5 | from 3: 4 is known. From 4: 5 is known, then 6. From 5: 6 is known, then 7 |
| 3 | 6, 7 | from 6: 7 is known. Then 7 is the last index: return `3` |

#### Java code

```java title="Approach 3: breadth-first search with a queue"
import java.util.ArrayDeque;
import java.util.Queue;

class Solution {
    public int jump(int[] nums) {
        int last = nums.length - 1;
        boolean[] seen = new boolean[nums.length];
        Queue<Integer> queue = new ArrayDeque<>();
        queue.add(0);
        seen[0] = true;
        for (int jumps = 0; !queue.isEmpty(); jumps++) {
            for (int left = queue.size(); left > 0; left--) {   // one level
                int i = queue.remove();
                if (i == last) {
                    return jumps;
                }
                for (int j = i + 1; j <= Math.min(last, i + nums[i]); j++) {
                    if (!seen[j]) {
                        seen[j] = true;
                        queue.add(j);
                    }
                }
            }
        }
        throw new IllegalArgumentException("the last index cannot be reached");
    }
}
```

#### Time complexity

**O(n · min(n, M)) in the worst case.** Each index enters the queue at most once. But for each index the code looks at all its targets, also at those that are known already. With 10^4 elements that are all 1000, these are 9,499,500 looks, as many as in Approach 2. If the numbers are small or the end is near, BFS can stop early.

#### Space complexity

**O(n) auxiliary space** for the queue and the marks.

#### The bridge to the next approach

> "Nearly all of these looks are wasted: they find an index that is known already. And I can see which ones. The known indices are always one block from 0 to some border, because every shorter jump is allowed too. So new indices only appear right behind the border. That means that each level is a block, and I don't have to store its members. Its end is enough. And the end of the next level is the furthest index that any member of this level can reach. So I need no queue and no marks."

### Approach 4: Levels as windows, one pass (recommended)

#### What I say out loud

> "I scan the array once. `end` is the last index that I can reach with the jumps I've counted. `furthest` is the best that one more jump could reach, from anything I've scanned. When the scan arrives at `end`, this level is finished. Then I have to jump: I count one, and `end` becomes `furthest`. I stop the scan before the last index, because from there I don't need another jump."

#### Intuition

The jump is not chosen when you stand on a position. It is counted only when you cannot go on without it. By then you have seen all the places you could have jumped to, and you know the best reach among them.

```text
index      0    1    2    3    4    5    6    7
value      2    4    1    1    2    2    1    0
reach      2    5    3    4    6    7    7    -

level 0   [0]
level 1        [1 .. 2]                          end 2 = reach of 0
level 2                  [3 ....... 5]           end 5 = best reach in 1..2
level 3                                 [6 .. 7] end 7 = best reach in 3..5
```

The row "reach" is `i + nums[i]`. In level 1, index 1 reaches 5 and index 2 only 3. The scan does not have to decide between them. It takes the maximum.

This is a **greedy** method, and here it matters a lot what you compare. These rules sound similar:

| Rule | Input | Right answer | The rule returns | What goes wrong |
|---|---|---|---|---|
| Jump as far as possible | `[2, 4, 1, 1, 2, 2, 1, 0]` | 3 | 5 | lands on a 1 instead of the 4 |
| Jump to the largest number in range | `[2, 1, 1, 0]` | 2 | 3 | both are 1; the nearer one is worse, and its place is ignored |
| Count a jump whenever the reach grows | `[2, 4, 1, 1, 2, 2, 1, 0]` | 3 | 4 | the reach grows twice inside one level |
| Jump to the largest **index + number** in range | any | right | right | proof below |

I ran the first three on these inputs. (The second rule takes the first of equal numbers.) The scan does the same as the last rule, without naming the landing place.

#### Algorithm

1. Set `jumps = 0`, `end = 0`, `furthest = 0`.
2. For i from 0 to n - 2:
   - `furthest = max(furthest, i + nums[i])`;
   - if `i == end`: `jumps++` and `end = furthest`.
3. Return `jumps`.

#### Why it is correct

**Invariant:** after k counted jumps, `end` is the furthest index that can be reached with at most k jumps. All indices up to `end` can be reached with at most k jumps too, since every jump may be shorter.

- **Start:** with 0 jumps only index 0 can be reached, and `end` is 0.
- **Step:** when the scan arrives at `end`, it has looked at all indices from 0 to `end`. These are exactly the places where one can stand after at most k jumps. The next jump begins at one of them. So with at most k + 1 jumps the furthest index is the maximum of `i + nums[i]` over all these i. That is `furthest`, the new `end`.

So no other way of jumping is ever ahead: after k jumps nobody can be beyond `end`. This kind of proof is called **greedy stays ahead**. (See [[a10-interval-scheduling|Interval Scheduling]].)

**Why the count is the smallest.** A jump is counted at i = `end` only if i is before the last index. At that moment, the jumps counted so far do not reach the last index. So one more is needed by everyone, not only by this method. When the loop is over, `end` is at least n - 1: if it were smaller, the scan would have met it and moved it. So the counted jumps are enough.

**Why the last index must not count.** The loop stops at n - 2. If `end` is exactly n - 1, a loop that goes on to n - 1 would see `i == end` and count one more jump. But I am standing at the goal. For the example the wrong loop returns 4.

**Why it cannot get stuck.** The new `end` is always larger than the old one. Otherwise no index beyond `end` could be reached at all, and the statement promises that the last one can.

**The 30-second version to say to the interviewer:**

> "With k jumps I can reach a block of indices from 0 to some end, because shorter jumps are allowed. With one more jump, the furthest I can get is the maximum of i plus nums[i] over that block. So I scan, keep this maximum, and when I arrive at the end of the block, I count a jump and move the end. That's breadth-first search, but a level is a window instead of a queue. Nobody can be further with the same number of jumps, so the count is minimal."

#### Dry run

`[2, 4, 1, 1, 2, 2, 1, 0]`

| i | i + nums[i] | furthest | i == end? | jumps | end |
|---|---|---|---|---|---|
| 0 | 2 | 2 | 0 = 0, yes: level 0 is done | 1 | 2 |
| 1 | 5 | 5 | no | 1 | 2 |
| 2 | 3 | 5 | 2 = 2, yes: level 1 is done | 2 | 5 |
| 3 | 4 | 5 | no | 2 | 5 |
| 4 | 6 | 6 | no | 2 | 5 |
| 5 | 7 | 7 | 5 = 5, yes: level 2 is done | 3 | 7 |
| 6 | 7 | 7 | no | 3 | 7 |

Index 7 is not processed. Return `3`.

#### Java code

```java title="Approach 4: levels as windows, one pass (recommended)"
class Solution {
    public int jump(int[] nums) {
        int jumps = 0;
        int end = 0;                             // furthest index with `jumps` jumps
        int furthest = 0;                        // furthest index with one jump more
        for (int i = 0; i < nums.length - 1; i++) {   // the last index needs no jump
            furthest = Math.max(furthest, i + nums[i]);
            if (i == end) {                      // this level is finished: a jump is due
                jumps++;
                end = furthest;
            }
        }
        return jumps;
    }
}
```

#### Time complexity

**O(n) in every case**: one pass over n - 1 elements, with a constant amount of work for each. For n = 10^4 that is about a thousand times less than the 9.5 million looks of the table in the worst case.

It is optimal in order of growth. In the worst case, essentially every element has to be read: in an array of only ones, changing one of them to 2 can save a jump.

#### Space complexity

**O(1) auxiliary space**: three numbers.

## 5. Comparison table

n = number of elements, at most 10^4. M = the largest number, at most 1000. Nothing depends on chance.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Try every jump and take the minimum | O(2ⁿ) | O(2ⁿ) | O(n) for the call stack |
| 2. A table of fewest jumps, from right to left | O(n · min(n, M)) | O(n · min(n, M)) | O(n) |
| 3. Breadth-first search with a queue | O(n · min(n, M)) | O(n · min(n, M)) | O(n) |
| 4. Levels as windows, one pass | O(n) | O(n) | O(1) |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Try every jump and take the minimum | Follows the statement | Exponential | As the first idea, and to test the others |
| 2. A table of fewest jumps, from right to left | Works if jumps have different costs | A table; looks at every target | When landing on a position costs something |
| 3. Breadth-first search with a queue | A known method; works for any set of allowed jumps | Looks at known targets again and again | When the allowed jumps have gaps, or go both ways |
| 4. Levels as windows, one pass | Short, linear, no extra memory | Easy to get wrong by one | The answer |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 4, explained as breadth-first search with windows. This explanation gives you the proof for free, and it tells you what each variable means.

**Is it optimal?** Yes, O(n) time and O(1) space.

**When another one is better in practice:**

- Jumps with different costs: use the table, or a shortest path method.
- Jumps to the left, or exact lengths: the reachable indices have holes, so use the real BFS.

**When to stop:** after Approach 4. If you know the table and the time is short, the table is within the limits here. Say that, and then try to get to the window version.

## 7. Interview script: code it and test it

### What I say while coding

> "Three variables. `end` belongs to the jumps I've counted. `furthest` belongs to one jump more. I say that out loud, because these two are easy to mix up."

> "The loop runs to `nums.length - 1`, exclusive. The last index never starts a jump."

> "First the update, then the test. When i is the end of the level, its own reach still belongs to this level."

> "If i equals `end`, I count a jump, and the new end is `furthest`."

> "I return `jumps`. For one element the loop doesn't run, so it's 0."

### Testing out loud

**Normal case:** `[2, 4, 1, 1, 2, 2, 1, 0]`. Jumps are counted at i = 0, 2 and 5. The ends are 2, 5, 7. Returns `3`. Correct.

**One element:** `[0]`. The loop does not run. Returns `0`. Correct.

**A jump far past the end:** `[5, 0]`. At i = 0 the reach is 5, one jump, `end` = 5. The loop is over. Returns `1`. Correct. The value 5 is never used as an index.

**Only ones:** `[1, 1, 1, 1]`. A jump at each of i = 0, 1, 2. The end is 3. Returns `3`. Correct.

**One jump over zeros:** `[3, 0, 0, 0]`. At i = 0: one jump, `end` = 3. At 1 and 2 nothing changes. Returns `1`. Correct.

**A zero to avoid:** `[2, 3, 0, 1, 4]`. At i = 0: `end` = 2. At i = 1 the reach becomes 4. At i = 2, on the zero, the level ends: second jump, `end` = 4. Returns `2`. Correct. The scan passes the zero, but the jump that is counted there started at index 1.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 2 min | Maximum length, reachable for sure, one element |
| Example by hand | 3 min | An array in which the longest jump is a mistake |
| Table | 4 min | State the rule and its cost, do not code it |
| From BFS to windows | 7 min | Mark the levels, see the blocks |
| Code | 4 min | One loop, three variables |
| Trace | 5 min | The normal case with all columns, `[0]`, only ones |
| Challenges and follow-ups | the rest, about 20 min | Last index, the path, costs |

**Where the time should go:** into the levels and into the trace. The code is short, but errors by one are common here, and a trace on `[1, 1, 1, 1]` finds them.

**If you get stuck:**

1. Break the longest-jump rule with an example. That stops you from searching in the wrong direction.
2. Say "shortest path, all edges cost 1". From there BFS is a standard answer, and you can code it.
3. Write the levels under the array, as in the drawing. The blocks become visible.
4. If the single loop confuses you, write two loops: one over the levels, one over the indices of a level. That is also O(n).

## 9. Interviewer challenges

### About correctness

#### Your code never decides where to land. How can it count the right number of jumps?

**What they are testing:** whether you understand what `jumps++` means.

**How to reason:** separate two questions. How many jumps are needed to get past this block? And which index was the best landing place?

**What I say:** "I count a jump when I'm forced to make one: the scan is at the end of what the current number of jumps can reach. At this moment I've seen every place where I could stand. `furthest` belongs to the best of them. So I know that a good landing place existed, I only haven't stored which one. If you want the path, I store that index too."

**Nuance:** the index at which the jump is counted is usually not on the path. In `[2, 3, 0, 1, 4]`, the second jump is counted at index 2, which holds a zero. The real jump starts at index 1.

#### Why does the loop stop before the last index? What happens if it does not?

**What they are testing:** the most common error in this problem.

**How to reason:** at which index is a jump counted, and may that index be the last one?

**What I say:** "At `i == end` I say: I must leave this block, so I need one more jump. At the last index I don't want to leave. If `end` happens to be exactly the last index, a loop that includes it counts one jump too many. `[1, 1, 1, 1]` would give 4 instead of 3, and `[0]` would give 1."

**Nuance:** the error does not always show. For `[5, 0]` the wrong loop also returns 1, because `end` is 5 and i never gets there. So test with an input where the last level ends exactly at the end.

#### Can you prove that no other strategy needs fewer jumps?

**What they are testing:** a clean greedy proof.

**How to reason:** compare the furthest index after k jumps, for my method and for any other one.

**What I say:** "By induction, after k jumps nobody can be further than my `end`. It's true for 0 jumps. If it's true for k, then every other player stands somewhere in my block before the next jump. I take the maximum reach over the whole block, so their next jump can't go further than my new end. So if I need k jumps to get to the last index, nobody gets there with k - 1."

**Nuance:** the proof uses that I look at *all* indices of the block. If I followed one concrete path instead, I would have to show that its landing place is the best one.

### About the guarantee

#### What does your code do if the last index cannot be reached?

**What they are testing:** whether you know where you use the promise.

**How to reason:** take `[1, 0, 1]` and trace it.

**What I say:** "It would return a wrong number. For `[1, 0, 1]` it counts a jump at index 0 and another one at index 1, and returns 2, although nobody gets past index 1. The sign is that `furthest` doesn't grow. So I'd add a test: if `i == end` and `furthest == i`, return -1. With the guarantee this never happens."

**Nuance:** the table shows the same case with the value n, and the queue version throws an exception. If the interviewer drops the guarantee, say that you will change exactly this line.

#### Could you also work backwards from the end?

**What they are testing:** whether you can compare two correct greedy methods.

**How to reason:** the last jump ends at the last index. From which position should it start?

**What I say:** "Yes. Find the leftmost index that can reach the end, go there, and repeat. The leftmost one is best by a similar argument: whoever can reach a later start of the last jump can reach an earlier one with no more jumps. But finding it needs a scan from the left each time. With only ones, that's about n squared over two. So it's right, but slower, unless I prepare more."

**Nuance:** it gives you the path directly. That can be worth it for small inputs.

## 10. Follow-up questions the interviewer might ask

**"Return the path, not only the number."**
Store the index that gave `furthest` its current value. When a jump is counted, this index is the place where the jump starts. Collect these indices, and add the last index at the end. For the main example the path is 0, 1, 5, 7. O(n) time, O(1) space next to the output.

**"The last index may be unreachable. Return -1 then."**
At `i == end`, after the update: if `furthest == i` too, nobody can go on. Return -1. O(n) time, O(1) space.

**"Landing on index i costs cost[i]. Find the cheapest path."**
Levels do not help any more, since the fewest jumps need not be the cheapest. Use the table: `cheapest[i]` is `cost[i]` plus the minimum over the last positions that can reach i, or the same from the right. O(n · min(n, M)) time. From the right, the targets of i are a window that begins next to i, so a segment tree for range minimums gives O(n log n). O(n) space.

**"Every position is a sprinkler that waters a range. Open as few as possible to water the whole garden."**
The same scan. For each left end, store the furthest right end. Then `reach[i]` plays the part of `i + nums[i]`. In general this is "cover a line with as few intervals as possible", see [[a10-interval-scheduling|Interval Scheduling]]. O(n) time after the preparation, O(n) space.

**"You may also jump to the left."**
Then the reachable indices still form a block, and a level can only grow at its two ends. If the length is the same maximum in both directions, a left jump from index i lands on an index below i. Everything there is already reachable, because the block begins at 0. So the answer does not change. With *exact* lengths this breaks, and you need the BFS with a queue: O(n) time and space, since each index then has at most two edges.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Always making the longest jump.** `[2, 4, 1, 1, 2, 2, 1, 0]` gives 5 instead of 3. For `[2, 3, 0, 1, 4]` this rule even gets stuck on the zero.
- **Jumping to the largest number.** The number alone says nothing. What counts is index plus number. `[2, 1, 1, 0]` gives 3 instead of 2.
- **Counting a jump each time the reach grows.** Within one level the reach can grow several times, but you make only one jump.
- **Mixing up `end` and `furthest`.** One belongs to the jumps already counted, the other to one jump more.
- **Leaving out the reason for the greedy choice.** Say the sentence with the levels before you code.

### Implementation mistakes

> [!MISTAKE] Letting the loop run to the last index
> With `i < nums.length`, `[2, 3, 1, 1, 4]` returns 3 instead of 2, and `[0]` returns 1 instead of 0. The last index must not start a jump.

- **Testing `i == end` before updating `furthest`.** Then the reach of index i itself is missing. The main example returns 1 instead of 3.
- **`Integer.MAX_VALUE` for "impossible" in the table.** `1 + Integer.MAX_VALUE` overflows and becomes the smallest `int`. `[2, 3, 0, 1, 4]` returns -2147483648. Use n.
- **Reading `nums[j]` past the end.** `i + nums[i]` can be larger than the last index. In the versions with an inner loop, cut it with a minimum.
- **Marking an index in the BFS when it leaves the queue.** Then the same index can be added many times before that. Mark it when you add it.

## 12. Pattern recognition

**The pattern:** breadth-first search on a line. If every shorter step is allowed, each level is a window, and the window needs only its end. The next end is the best reach in the current window.

**Signals in the problem statement:**

- "Smallest number of steps", and every step costs the same.
- "At most k", "maximum length", so there are no holes.
- Cover a range from left to right with as few pieces as possible.
- Taking the longest step fails on a small example, but some other local measure works.

**Related problems in this list:**

- [[nc-jump-game|Jump Game]]: only asks whether the end can be reached. The same reach without counting.
- [[nc-word-ladder|Word Ladder]]: the smallest number of steps in a graph without such windows. It needs a real queue.
- [[nc-coin-change|Coin Change]]: also "fewest steps", but the steps have fixed sizes, so it needs the table.
- [[nc-non-overlapping-intervals|Non Overlapping Intervals]]: another greedy method with a "stays ahead" proof.
- [[nc-minimum-interval-to-include-each-query|Minimum Interval to Include Each Query]]: intervals over positions, with a different goal.

**Takeaway:** do not choose the jump, count the level. When the scan reaches the end of what k jumps can do, jump number k + 1 is needed, and it goes to the best reach seen so far.

## 13. 60-second revision card

**Key insight:** the indices that need exactly k jumps form a block. The end of the next block is the largest `i + nums[i]` in the blocks so far.

**Invariant:** `end` is the furthest index that anyone can reach with `jumps` jumps. `furthest` is the furthest index that one more jump can reach from the indices scanned so far.

**Complexity:** O(n) time, O(1) auxiliary space.

**Code skeleton:**

```java title="Jump Game II: levels as windows" fragment="public int jump(int[] nums)"
int jumps = 0, end = 0, furthest = 0;
for (int i = 0; i < nums.length - 1; i++) {      // never jump from the last index
    furthest = Math.max(furthest, i + nums[i]);  // update first
    if (i == end) {                              // level finished
        jumps++;
        end = furthest;
    }
}
return jumps;
```

**Main traps:**

- The loop ends at n - 2.
- Update `furthest` before you test `i == end`.
- Compare `i + nums[i]`, not `nums[i]`.
- The longest jump is not always the best one.
- Without the guarantee, test whether `furthest` still grows.

**What to say in one breath:** "It's a shortest path with equal costs, so breadth-first search. Since shorter jumps are allowed, each level is a block of indices. I scan, keep the furthest reach, and whenever I arrive at the end of the block, I count a jump and set the end to that reach. The last index doesn't start a jump. One pass, three variables."
