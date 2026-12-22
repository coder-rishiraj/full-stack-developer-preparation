---
problemId: nc-last-stone-weight
title: Last Stone Weight
source: neetcode
sourceUrl: https://leetcode.com/problems/last-stone-weight/
difficulty: easy
patterns: [heap, sorting]
relatedLessons: [a7-min-heap, a7-priority-queues, c1-priorityqueue, a3-counting-sort, a14-deriving-optimization]
companies: []
timeToSolve: 15
---

## 1. Problem restatement

You have a pile of stones, each with a whole-number weight. You play a game in rounds. In every round you take the two heaviest stones and smash them together:

- If they weigh the same, both are gone.
- If not, the lighter one is gone, and the heavier one goes back with a new weight: the difference of the two.

The game ends when at most one stone is left. Return its weight, or 0 if no stone is left.

**Example 1**

- Input: `stones = [2, 7, 4, 1, 8, 1]`
- Output: `1`
- Why: 8 and 7 leave a 1. Then 4 and 2 leave a 2. Then 2 and 1 leave a 1. Then 1 and 1 destroy each other. One stone of weight 1 remains.

**Example 2**

- Input: `stones = [1]`
- Output: `1`
- Why: there is only one stone, so no round is played.

**Example 3** (an extra example)

- Input: `stones = [10, 4, 2, 10]`
- Output: `2`
- Why: 10 and 10 destroy each other. Then 4 and 2 leave a 2.

**What the problem statement guarantees**

- There are between 1 and 30 stones.
- Every weight is between 1 and 1000.

## 2. Practice first: try it before reading on

If you have not solved this yourself yet, stop here. The rules tell you what to do in each round. The interesting part is how you find the two stones, again and again, while the pile keeps changing. Everything below this section stays hidden until you ask for it.

**How to practise**

1. Set a timer for 15 minutes and talk out loud.
2. Play Example 1 on paper. After each round, write down the whole pile.
3. Write the most direct program you can think of and state its cost.
4. Look at your paper again. How many stones changed from one round to the next?
5. Trace your final program on two equal stones, `[5, 5]`.

Open a hint only after two minutes without progress.

> [!HINT] Hint 1: a small nudge
> In one round, two stones leave the pile and at most one comes back. All the others stay as they were. Which part of your work do you repeat for stones that did not change?

> [!HINT] Hint 2: the kind of tool you need
> You need two operations only: "give me the largest and remove it" and "add this value". You never need the full order. Which data structure is made for these two operations?

> [!HINT] Hint 3: almost the whole plan
> Put all weights into a priority queue that hands out the largest first. While it holds at least two stones, take out two. If they differ, add the difference. At the end, return the one that is left, or 0 if the queue is empty.

**Check yourself before revealing the walkthrough**

- [ ] My program returns 1 for Example 1 and 2 for Example 3
- [ ] It returns 0 for `[5, 5]` and does not crash
- [ ] I can explain why the loop must end
- [ ] I can say what one round costs in my solution

## 3. Interview script: understand the problem (≈2 min)

**Me:** Each round uses the two heaviest stones at that moment. So the stone that comes back from a round can be used again in the next one?

**Interviewer:** Yes. It is a normal stone with its new weight.

**Me:** Then I can't plan the pairs in advance. In the first example, 8 and 7 leave a 1, and that 1 is smashed two rounds later. What if two stones share the second place, for example 9, 5, 5?

**Interviewer:** Then either of them is fine.

**Me:** Right, they weigh the same, so the pile afterwards has the same weights. And if everything is destroyed, I return 0, not −1?

**Interviewer:** 0.

**Me:** Does my program choose anything? For example, may I pair the stones in a clever way to end with a small stone?

**Interviewer:** No. The rule is fixed: always the two heaviest.

**Me:** Good, so this is a simulation. The result is determined, and my job is to carry it out without wasted work. Let me play `[10, 4, 2, 10]` by hand. The two 10s vanish. 4 and 2 leave a 2. One stone is left, so the answer is 2.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| 1 ≤ number of stones ≤ 30 | Any reasonable method is fast enough. The interviewer looks at the choice of structure, not at the running time. The pile never starts empty. |
| 1 ≤ weight ≤ 1000 | Weights are positive, so a difference is never larger than the heavier stone. Nothing can overflow. The small range also allows an array indexed by weight. |
| Always the two heaviest | The order of rounds is fixed. I have to find the maximum of a changing pile. |
| Return 0 if no stone is left | The end of the loop has two cases. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| The leftover stone goes back into the pile | One sort at the start is not enough by itself. |
| Ties may be broken either way | I don't have to remember positions, only weights. |
| I don't choose the pairs | No search and no dynamic programming. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| The input array should stay as it is | The statement doesn't say. A copy of 30 numbers costs nothing, and it avoids a surprise for the caller. |

### Edge cases I will keep in mind

- One stone: no round, return its weight.
- Two equal stones: nothing is left, return 0.
- An odd number of equal stones, `[3, 3, 3]`: one stays.
- A difference that ties with another stone, `[6, 3, 3]`.
- One stone that is much heavier than the rest, `[1000, 1, 1, 1]`: it is used in every round.

## 4. Think out loud: from first idea to best solution

Throughout, **n** is the number of stones at the start. **y** is the heaviest stone of a round and **x** is the second heaviest, so y − x is the leftover.

One fact holds for all approaches. A round removes two stones and adds at most one. So the pile shrinks by at least one per round, and **there are at most n − 1 rounds**.

### Approach 1: Sort before every round

#### What I say out loud

> "The most direct version: sort the pile, take the last two, put the difference back if there is one, and sort again. It does what the statement says, so it's correct. But it sorts the whole pile every round to learn two values."

#### Intuition

In a sorted pile the two heaviest stones are at the end. The leftover may belong somewhere else, so the pile has to be sorted again before the next round.

#### Algorithm

1. Copy the stones into `left`. `count` is the number of stones still in play.
2. While `count > 1`: sort the first `count` entries. `y` is the last one, `x` the one before it.
3. Remove both. If `y != x`, write `y - x` at the end of the pile.
4. Return the single stone, or 0 if `count` is 0.

#### Why it is correct

- After the sort, the last two entries are the two heaviest stones. The code then does exactly what the rule says.
- The loop ends, because `count` drops by 1 or 2 in every round.
- When it ends, `count` is 0 or 1, which are the two cases in the statement.

#### Dry run

`stones = [2, 7, 4, 1, 8, 1]`

| Round | Pile after sorting | y, x | What happens | Pile after the round |
|---|---|---|---|---|
| 1 | 1 1 2 4 7 8 | 8, 7 | Different: 1 goes back | 1 1 2 4 1 |
| 2 | 1 1 1 2 4 | 4, 2 | Different: 2 goes back | 1 1 1 2 |
| 3 | 1 1 1 2 | 2, 1 | Different: 1 goes back | 1 1 1 |
| 4 | 1 1 1 | 1, 1 | Equal: both are gone | 1 |

One stone is left, so the result is 1.

#### Java code

```java title="Approach 1: sort before every round"
import java.util.Arrays;

class Solution {
    public int lastStoneWeight(int[] stones) {
        int[] left = stones.clone();
        int count = left.length;            // the stones in play are left[0 .. count - 1]
        while (count > 1) {
            Arrays.sort(left, 0, count);
            int y = left[count - 1];
            int x = left[count - 2];
            count -= 2;
            if (y != x) {
                left[count++] = y - x;
            }
        }
        return count == 0 ? 0 : left[0];
    }
}
```

#### Time complexity

**O(n² log n).** There are at most n − 1 rounds, and a round sorts up to n numbers, which takes O(n log n). For n = 30 that is about 29 · 30 · 5 ≈ 4,350 steps as a rough upper estimate. This is nothing for a computer. At n = 10^5 it would be hopeless.

#### Space complexity

**O(n)** for the copy. Sorting an `int` array in Java needs only a little extra memory. If I may change the input, the copy goes away.

#### The bridge to the next approach

> "What does the sort give me? The order of all stones. What do I use? Two of them. For the largest value alone I don't need an order. One look at every stone is enough."

### Approach 2: Scan for the heaviest stone

#### What I say out loud

> "I write a helper that walks over the pile, finds the heaviest stone and removes it. I call it twice per round. The pile stays unsorted. A round now costs two passes, so O(n) instead of O(n log n)."

#### Intuition

Finding a maximum is easier than sorting. You keep the best stone seen so far and compare it with each next one.

Removing from the middle of an array would normally mean moving everything behind the gap. Here the order doesn't matter. So the last stone can jump into the gap.

```text
pile          2  7  4  1  8  1      count = 6
                          ^
                          heaviest: 8
fill the gap  2  7  4  1  1         count = 5
                          ^
                          the last stone moved here
```

Notice that one single write closes the gap, wherever it is.

#### Algorithm

1. `takeHeaviest(left, count)`: find the position of the largest of the first `count` entries. Remember its weight. Copy the last entry into its place. Return the weight.
2. While `count > 1`: call it for `y` and lower `count`. Call it for `x` and lower `count`.
3. If `y != x`, write `y - x` at the end and raise `count`.

#### Why it is correct

- The helper compares every stone in play with the best one so far. So it returns a maximum.
- After the first call, the first `count - 1` entries hold all other stones. So the second call returns the second heaviest.
- If the heaviest stone is itself the last one, the copy writes it onto itself, and lowering `count` drops it.

#### Dry run

`stones = [2, 7, 4, 1, 8, 1]`

| Round | Pile | y | Pile without y | x | Pile without x | Leftover | Pile after |
|---|---|---|---|---|---|---|---|
| 1 | 2 7 4 1 8 1 | 8 | 2 7 4 1 1 | 7 | 2 1 4 1 | 1 | 2 1 4 1 1 |
| 2 | 2 1 4 1 1 | 4 | 2 1 1 1 | 2 | 1 1 1 | 2 | 1 1 1 2 |
| 3 | 1 1 1 2 | 2 | 1 1 1 | 1 | 1 1 | 1 | 1 1 1 |
| 4 | 1 1 1 | 1 | 1 1 | 1 | 1 | none | 1 |

The result is 1. The pile is never sorted.

#### Java code

```java title="Approach 2: scan for the heaviest stone"
class Solution {
    public int lastStoneWeight(int[] stones) {
        int[] left = stones.clone();
        int count = left.length;
        while (count > 1) {
            int y = takeHeaviest(left, count);
            count--;
            int x = takeHeaviest(left, count);
            count--;
            if (y != x) {
                left[count++] = y - x;
            }
        }
        return count == 0 ? 0 : left[0];
    }

    /** Returns the heaviest of the first count stones; the last of them fills its place. */
    private static int takeHeaviest(int[] left, int count) {
        int best = 0;
        for (int i = 1; i < count; i++) {
            if (left[i] > left[best]) {
                best = i;
            }
        }
        int weight = left[best];
        left[best] = left[count - 1];
        return weight;
    }
}
```

#### Time complexity

**O(n²).** Two passes over at most n stones, at most n − 1 times. On one random pile of 30 stones I counted 817 comparisons. On one random pile of 1000 stones it was 705,335.

#### Space complexity

**O(n)** for the copy, O(1) if the input may be changed.

#### The bridge to the next approach

> "The scan learns a lot and forgets it. In round 1 it compares 2, 4, 1 and 1 with each other. In round 2 it does so again, although none of them changed. So I'd like to keep the order from one round to the next. Only one stone is new. Can I sort once and then put the new stone in the right place?"

### Approach 3: Keep the pile sorted

#### What I say out loud

> "I sort once. The two heaviest are at the end, so reading them costs nothing. Then the leftover has to go where it belongs. I move larger stones one place to the right until I find its place. That's the inner step of insertion sort."

#### Intuition

A sorted array stays almost sorted after a round. Removing from the end does no harm. Only the leftover needs work.

```text
round 1, after removing 8 and 7:    1  1  2  4        leftover 1
4 is larger, move it right:         1  1  2  _  4
2 is larger, move it right:         1  1  _  2  4
1 is not larger, write here:        1  1  1  2  4
```

The gap walks to the left until the stone on its left is not larger than the leftover.

#### Algorithm

1. Copy and sort the stones.
2. While `count > 1`: read `y` and `x` from the end and lower `count` by 2.
3. If they differ: start at the last stone. While it is larger than the leftover, move it one place right and go left. Write the leftover into the gap.

#### Why it is correct

**Invariant:** at the start of each round, the first `count` entries are sorted.

- The sort makes it true at the start.
- Removing the last two entries keeps the rest sorted.
- The insertion puts the leftover right after the last stone that is not larger. All stones behind it are larger. So the pile is sorted again.

With a sorted pile, the last two entries are the two heaviest.

#### Dry run

`stones = [2, 7, 4, 1, 8, 1]`

| Round | Sorted pile | y, x | Leftover | Stones moved | Pile after |
|---|---|---|---|---|---|
| 1 | 1 1 2 4 7 8 | 8, 7 | 1 | 2 (the 4 and the 2) | 1 1 1 2 4 |
| 2 | 1 1 1 2 4 | 4, 2 | 2 | 0 | 1 1 1 2 |
| 3 | 1 1 1 2 | 2, 1 | 1 | 0 | 1 1 1 |
| 4 | 1 1 1 | 1, 1 | none | 0 | 1 |

The result is 1.

#### Java code

```java title="Approach 3: keep the pile sorted"
import java.util.Arrays;

class Solution {
    public int lastStoneWeight(int[] stones) {
        int[] left = stones.clone();
        Arrays.sort(left);
        int count = left.length;
        while (count > 1) {
            int y = left[count - 1];
            int x = left[count - 2];
            count -= 2;
            if (y != x) {
                int rest = y - x;
                int i = count - 1;
                while (i >= 0 && left[i] > rest) {
                    left[i + 1] = left[i];   // larger stones move one place right
                    i--;
                }
                left[i + 1] = rest;
                count++;
            }
        }
        return count == 0 ? 0 : left[0];
    }
}
```

#### Time complexity

**O(n²) in the worst case.** The sort is O(n log n). Each of up to n − 1 rounds may move all remaining stones. This happens when the leftovers are small and the other stones are large. With the weights 971 to 1000, the code moved 210 stones in total. That is far fewer than the comparisons of the scan, but the growth is still quadratic: 170,137 moves for a random pile of 1000.

Binary search would find the place faster. It would not help, because the stones still have to move.

#### Space complexity

**O(n)** for the copy.

#### The bridge to the next approach

> "Reading the maximum is now free, but inserting is O(n). In the scan it was the other way round: adding was free and the maximum was O(n). Each version pays for one of the two operations. A sorted array keeps more order than I need: I never ask how the light stones compare with each other. I want something in between, with enough order to know the largest and so little that an insert is cheap. That is a heap."

### Approach 4: Max-heap (recommended)

#### What I say out loud

> "I use a max-heap. It gives me the largest value and lets me add a value, both in O(log n). In Java that's `PriorityQueue`. By default it hands out the smallest first, so I pass a reversed comparator. Then the program reads like the statement: poll two, and if they differ, offer the difference."

#### Intuition

A **heap** is a tree with one rule. In a max-heap, every parent is at least as large as its children. So the largest value is at the top. Brothers and cousins are not ordered. This is the "in between" from the bridge.

```mermaid title="The max-heap after all six stones of Example 1 were added"
flowchart TD
    A["8"] --> B["7"]
    A --> C["4"]
    B --> D["1"]
    B --> E["2"]
    C --> F["1"]
```

Notice that the 2 is one level below the 4 and in another branch. The heap doesn't say which of the two is larger, and we never ask.

Adding a value puts it at the bottom and lets it climb while it is larger than its parent. Removing the top moves the last value to the top and lets it sink. Both walk along one path of the tree, and a heap with n values has about log₂ n levels. The lesson [[a7-min-heap|Min Heap and Max Heap]] shows both moves step by step.

#### Algorithm

1. Create a `PriorityQueue` with `Comparator.reverseOrder()` and add all stones.
2. While it holds more than one stone: `y = poll()`, `x = poll()`.
3. If `y != x`, add `y - x`.
4. Return 0 if the heap is empty, otherwise the last stone.

#### Why it is correct

**Invariant:** at the start of each round, the heap holds exactly the weights of the stones that are still in the game.

- It is true at the start, because every stone was added.
- The first `poll` returns the largest weight. The second returns the largest of the others. So y and x are the two heaviest stones.
- If they differ, exactly one stone with weight y − x is added. If they are equal, nothing is added. This is the rule of the game, so the invariant holds after the round.
- Each round makes the heap smaller, so the loop ends with zero stones or one.

**The 20-second version to say to the interviewer:**

> "The heap always holds the current pile. Two polls give me the two heaviest stones, and I add the difference if there is one. That is the rule word for word. Each round removes at least one stone, so there are at most n − 1 rounds. Each has at most three heap operations, so it's O(n log n)."

#### Dry run

`stones = [2, 7, 4, 1, 8, 1]`. The heap is written level by level, as Java stores it.

| Round | Heap | y | Heap after the first poll | x | Heap after the second poll | Decision |
|---|---|---|---|---|---|---|
| 1 | 8 7 4 1 2 1 | 8 | 7 2 4 1 1 | 7 | 4 2 1 1 | Differ: add 1 |
| 2 | 4 2 1 1 1 | 4 | 2 1 1 1 | 2 | 1 1 1 | Differ: add 2 |
| 3 | 2 1 1 1 | 2 | 1 1 1 | 1 | 1 1 | Differ: add 1 |
| 4 | 1 1 1 | 1 | 1 1 | 1 | 1 | Equal: add nothing |

One value is left: the result is 1. In every row, the first number is the largest. The rest is not sorted: look at `8 7 4 1 2 1`.

#### Java code

```java title="Approach 4: max-heap (recommended)"
import java.util.Comparator;
import java.util.PriorityQueue;

class Solution {
    public int lastStoneWeight(int[] stones) {
        PriorityQueue<Integer> heap = new PriorityQueue<>(Comparator.reverseOrder()); // largest first
        for (int weight : stones) {
            heap.offer(weight);
        }
        while (heap.size() > 1) {
            int y = heap.poll();   // the heaviest
            int x = heap.poll();   // the second heaviest
            if (y != x) {
                heap.offer(y - x);
            }
        }
        return heap.isEmpty() ? 0 : heap.poll();
    }
}
```

#### Time complexity

**O(n log n)**, in the worst case too.

- Filling the heap: n insertions, each O(log n).
- The game: at most n − 1 rounds with two polls and at most one offer. Each is O(log n).

On the random pile of 30 stones from above, the heap made 379 comparisons, where the scan needed 817. On the pile of 1000 it was 20,703 against 705,335. So the advantage grows with n. For n = 30 no user would notice it.

#### Space complexity

**O(n)** for the heap. The input is not changed. The heap never grows beyond its first size, because each round removes two values and adds at most one.

#### The bridge to the alternative

> "The heap compares weights and works for any numbers. This problem promises more: the weights are whole numbers up to 1000. When values are small integers, I can use the value as an array index, and then I don't need comparisons at all."

### Alternative: Count the stones of each weight

Useful when there are very many stones with small weights. With 30 stones and 1000 possible weights it does more work than the heap.

#### What I say out loud

> "I keep one counter per weight and walk from 1000 down to 1. When I arrive at a weight, all stones there are equal, so they destroy each other in pairs. If one is left over, I hold it in my hand. The next stone I meet is the second heaviest, and I smash the two."

#### Intuition

Think of 1000 boxes in a row. Box w holds the stones of weight w. Walking from the heavy end, you never have to go back: a leftover is never heavier than the stone it came from. It either stays in your hand, because it is still the heaviest, or it goes into a box that you have not finished yet.

Example 1, printed by the code. Only visits to boxes with stones are shown.

```text
box  stones in box  in hand before   what happens
 8        1             none         take it: hand = 8
 7        1             8            8-7 = 1, put into box 1
 4        1             none         take it: hand = 4
 2        1             4            4-2 = 2, put into box 2
 2        1             none         take it: hand = 2
 1        3             2            2-1 = 1, put into box 1
 1        3             none         a pair is gone, one left: hand = 1
```

Look at the two lines for box 2. The leftover fell into the box we were standing at, so we have to look at it once more before we go on.

#### Algorithm

1. Count the stones of each weight. `held = 0` means an empty hand. Start with `w = 1000`.
2. If box w is empty, go to w − 1.
3. Empty hand: if the count is odd, one stone survives, so `held = w`. Clear the box and go to w − 1.
4. Stone in hand: take one stone from box w. `rest = held - w`. If `rest > w`, keep it in the hand. Otherwise put it into box `rest` and empty the hand. Stay at w.
5. At w = 0, return `held`.

#### Why it is correct

**Invariant:** all stones in boxes have weight at most w, and a stone in the hand is heavier than w.

- So a stone in the hand is the heaviest of all, and a stone from box w is the second heaviest. Step 4 plays a legal round.
- With an empty hand, the stones in box w are the heaviest. The rounds pair them up until none or one is left. That is step 3.
- After step 4, a leftover above w is still the heaviest and stays in the hand. Any other leftover goes into a box at or below w. So the invariant holds.
- `rest` is never 0, because the held stone is strictly heavier than w.

#### Dry run

The drawing above is the full trace for `[2, 7, 4, 1, 8, 1]`. The hand holds 1 at the end, so the result is 1. For `[1000, 1, 1, 1]` the hand keeps its stone:

| w | Count | held before | rest | Decision |
|---|---|---|---|---|
| 1000 | 1 | 0 | – | Odd count: held = 1000 |
| 1 | 3 | 1000 | 999 | 999 > 1: stays in the hand |
| 1 | 2 | 999 | 998 | Stays in the hand |
| 1 | 1 | 998 | 997 | Stays in the hand |

The box is empty now, w goes to 0, and the result is 997.

#### Java code

```java title="Alternative: count the stones of each weight"
class Solution {
    private static final int MAX_WEIGHT = 1000;

    public int lastStoneWeight(int[] stones) {
        int[] count = new int[MAX_WEIGHT + 1];
        for (int weight : stones) {
            count[weight]++;
        }
        int held = 0;                      // the heaviest stone, or 0 for an empty hand
        int w = MAX_WEIGHT;
        while (w > 0) {
            if (count[w] == 0) {
                w--;
            } else if (held == 0) {
                if (count[w] % 2 == 1) {   // pairs of equal stones destroy each other
                    held = w;
                }
                count[w] = 0;
                w--;
            } else {
                count[w]--;
                int rest = held - w;
                if (rest > w) {
                    held = rest;           // still heavier than everything else
                } else {
                    count[rest]++;
                    held = 0;
                }
            }
        }
        return held;
    }
}
```

#### Time complexity

**O(n + W)**, where W = 1000 is the largest possible weight. Each step either lowers w or plays a round, and there are at most n − 1 rounds. For the random pile of 30 stones that made 1,024 steps, most of them over empty boxes. For 1000 stones it was only 1,310 steps, against 20,703 comparisons in the heap.

#### Space complexity

**O(W)**: 1001 counters, however many stones there are.

## 5. Comparison table

n = number of stones, W = largest possible weight (1000). No approach depends on chance, so expected and worst case are the same.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Sort before every round | O(n² log n) | O(n² log n) | O(n) copy |
| 2. Scan for the heaviest | O(n²) | O(n²) | O(n) copy, O(1) if the input may change |
| 3. Keep the pile sorted | O(n²) | O(n²) | O(n) copy |
| 4. Max-heap | O(n log n) | O(n log n) | O(n) |
| Alternative: count per weight | O(n + W) | O(n + W) | O(W) |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Sort before every round | Shortest path from the statement to code | Sorts stones that did not change | As the baseline to mention |
| 2. Scan for the heaviest | No order needed, constant extra memory | Compares the same stones again in every round | Tiny piles, or when extra memory is forbidden |
| 3. Keep the pile sorted | Reading the two heaviest is free | Inserting moves up to n stones | Rarely; it is the step that leads to the heap |
| 4. Max-heap | Fits the two operations exactly; short code | Needs the reversed order in Java | The answer |
| Alternative: count per weight | Linear for small weights | Works only for whole numbers in a small range; more cases in the loop | Very many stones with small weights |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** the max-heap. Mention the repeated sort in one sentence, name what it wastes, and go to the heap.

**Is it optimal?** Every stone must be read once, so no method can beat O(n) in the worst case. The heap needs O(n log n). For small whole numbers the counting version closes that gap. For general weights I don't know a simple faster method, and I would say so instead of claiming that O(n log n) is the limit.

**When another one is better:** for 30 stones, all versions take far less than a millisecond. If someone reads this code later, clarity is what counts, and the heap is also the clearest version. With millions of stones and weights up to 1000, count.

**When to stop:** as soon as the heap version is written and traced. Don't build the counting version unless the interviewer asks about small weights.

## 7. Interview script: code it and test it

### What I say while coding

> "A `PriorityQueue` of `Integer`. Java puts the smallest first, so I pass `Comparator.reverseOrder()`."

> "Add all stones. The loop runs while there are at least two, because a round needs two."

> "I poll into `int` variables called y and x, like in the statement. y comes out first, so it's the heavier one, and y minus x can't be negative."

> "Storing them as `int` also matters for the comparison. `y != x` compares numbers. With two `Integer` objects it would compare references."

> "Only if they differ, I put the rest back."

> "At the end there may be nothing left. `poll` on an empty queue returns `null`, and turning that into an `int` would throw. So I check first and return 0."

### Testing out loud

**Normal case:** `[2, 7, 4, 1, 8, 1]`. Poll 8 and 7, add 1. Poll 4 and 2, add 2. Poll 2 and 1, add 1. Poll 1 and 1, add nothing. One stone with weight 1 is left. Return 1. Correct.

**One stone:** `[1]`. The size is 1, so the loop doesn't run. Return 1. Correct.

**Two equal stones:** `[5, 5]`. Poll 5 and 5, add nothing. The heap is empty. Return 0. Correct.

**Odd number of equal stones:** `[3, 3, 3]`. Poll 3 and 3, add nothing. One 3 is left. Return 3. Correct.

**The difference ties with another stone:** `[6, 3, 3]`. Poll 6 and 3, add 3. The heap is 3, 3. Poll both, add nothing. Return 0. Correct.

**One very heavy stone:** `[1000, 1, 1, 1]`. Poll 1000 and 1, add 999. Poll 999 and 1, add 998. Poll 998 and 1, add 997. Return 997. Correct.

## 8. Time plan for the interview

This is a warm-up. Expect it to take 15 to 20 minutes of a 45-minute interview, followed by a harder problem or by follow-ups.

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 2 min | The leftover goes back, 0 for an empty pile, no choice of pairs |
| Example by hand | 1 min | One round with a leftover, one with equal stones |
| Baseline and bottleneck | 2 min | Sort every round; only one stone changed |
| Heap idea | 2 min | Two operations: take the largest, add one |
| Code | 3–4 min | Approach 4 |
| Trace | 3 min | Example 1 and `[5, 5]` |
| Follow-ups | 5 min | Cost of building the heap, small weights |
| Reserve | the rest | The next problem |

**Where the time should go:** the sentence that leads to the heap. The code is ten lines, so the interviewer learns more from why you chose it.

**If you get stuck:**

1. Code the version that sorts every round. It is correct and passes these limits.
2. Then write down which operations your loop needs from the pile: "take the largest" twice, "add" once. Go through the structures you know and give the cost of each operation.
3. If you forget how to turn `PriorityQueue` around, store the negative weights in a normal min-heap. Say that you do it, and turn the sign back when you read.

## 9. Interviewer challenges

### About the design

#### Why not sort once at the beginning?

**What they are testing:** whether you noticed that the pile changes.

**How to reason:** find an input where a leftover is not the heaviest stone after its round.

**What I say:** "Because the leftover can land anywhere in the order. In Example 1, the first round leaves a 1, while a 4 and a 2 are still there. If I put the 1 at the end of the sorted array and go on, I smash 1 with 4. I tried that: the program returns −7. So I would have to insert it at the right place, and that costs O(n) in an array."

**Nuance:** on `[10, 4, 2, 10]` the version without the insertion still gives 2. So that example does not reveal the mistake.

#### Can you do it with Java's default heap, without a comparator?

**What they are testing:** whether you know that a min-heap and a max-heap are the same structure with the order turned around.

**How to reason:** ask which change makes the largest value the smallest.

**What I say:** "Yes. I store the negative weights. The most negative one is the heaviest stone, and it comes out first. If a and b come out, with a ≤ b, I put back a − b when they differ. That is the negative of the leftover. At the end I return the value with the sign turned."

**Nuance:** negation is safe here because weights are at most 1000. For `Integer.MIN_VALUE` it would overflow, which is why the comparator is the better habit.

#### What if you always put y − x back, even when it is 0?

**What they are testing:** whether you can reason about a small change instead of guessing.

**How to reason:** follow a stone of weight 0 through later rounds.

**What I say:** "The answer stays right. A 0 stays at the bottom of the heap until everything else is used. If it is smashed with a stone y, the result is y − 0 = y, so it changes nothing. And the heap can never become empty, so I could drop the check at the end. `[5, 5]` leaves a 0, and 0 is the right answer."

**Nuance:** it can play extra rounds, but still at most n − 1, because every round now removes exactly one stone. I keep the check, since it follows the statement word for word.

### About complexity

#### Can you build the heap faster than with n insertions?

**What they are testing:** whether you know that a heap can be built in linear time.

**How to reason:** compare inserting one by one with fixing the whole array from the bottom up.

**What I say:** "Yes, bottom-up building takes O(n). Most nodes are near the bottom and sink only a short way. In Java, a `PriorityQueue` built from a collection may do that, but the constructor that takes a collection doesn't take a comparator. With negative weights in a list I could use it. The total stays O(n log n), because the rounds cost that much."

**Nuance:** so it improves one part and not the bound. For a problem that polls only a few times, it would matter.

## 10. Follow-up questions the interviewer might ask

**"What if you may choose which two stones to smash, and you want the last stone as small as possible?"**
That is a different problem, [[nc-last-stone-weight-ii|Last Stone Weight II]]. In the end, every stone gets a plus or a minus sign, so you split the stones into two groups with sums as close as possible. Dynamic programming over reachable sums does it in O(n · S) time and O(S) memory, where S is the total weight. Taking the heaviest pair each time does not solve it.

**"There are ten million stones, with weights up to 1000."**
Use the counting version. O(n + W) time and O(W) memory. The stones can even be read one by one, because only the counters are kept.

**"In each round, smash the three heaviest stones."**
First ask for the rule: what is left of three stones? If it is a single value, the loop stays the same with three polls. O(n log n) time, O(n) memory.

**"New stones may arrive between the rounds."**
The heap handles this without a change: a new stone is one more `offer`, O(log n). The versions that sort once would need an insertion with O(n). The memory is O(m) for m stones in the pile.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Thinking that the order of smashing doesn't matter.** For `[1, 1, 2]`, the rule gives 2 − 1 = 1, then 1 − 1 = 0. Smashing the two 1s first would leave a 2.
- **Looking for a formula.** The largest weight minus the sum of the others is right for `[1000, 1, 1, 1]`, but in Example 1 it is negative.
- **Calling the sorted version O(n log n).** The sort is, but each insertion can move all other stones.

### Implementation mistakes

Every result below comes from running the mistake.

> [!MISTAKE] Forgetting that Java's PriorityQueue gives the smallest first
> Without the comparator, y is the smallest stone and x the next one. Then y − x is negative. Example 1 returns −17 instead of 1. With `Math.abs` around the difference it returns 3, which looks believable and is still wrong. `[1]`, `[5, 5]` and `[3, 3, 3]` do not show the mistake.

> [!MISTAKE] Returning `heap.poll()` without a check
> For `[5, 5]` the heap is empty at the end, and `poll()` returns `null`. Turning `null` into an `int` throws a `NullPointerException`.

- **`while (!heap.isEmpty())` as the loop condition.** With one stone left, the second `poll()` returns `null`, and the program crashes on `[1]`.
- **Polling into `Integer` and comparing with `!=`.** That compares objects. Java promises to share the objects only for −128 to 127. With `[1000, 1000]` the two objects differ, a 0 goes back, and the result happens to be right. Don't rely on such luck; use `int`.

## 12. Pattern recognition

**The pattern:** repeat "take the most extreme item, change it, put it back". A heap is the structure for that.

**Signals in the problem statement:**

- Every step asks for the largest or smallest item, and the collection changes between the steps.
- Items return with a new value.
- Nobody asks for the full order.

**Related problems in this list:**

- [[nc-last-stone-weight-ii|Last Stone Weight II]]: the same stones, but you choose the pairs. That turns it into dynamic programming.
- [[nc-kth-largest-element-in-stream|Kth Largest Element in a Stream]]: a heap that is kept small on purpose.
- [[nc-task-scheduler|Task Scheduler]]: takes the most frequent task again and again, with a waiting time.
- [[nc-longest-happy-string|Longest Happy String]]: takes the letter with the largest remaining count and puts it back with a smaller one.
- [[nc-ipo|IPO]]: a max-heap that receives new candidates between the picks.

**Takeaway:** when a loop needs "the largest right now" and also adds new values, sorting is too much order and scanning is too little. A heap gives both operations in O(log n).

## 13. 60-second revision card

**Key insight:** only one stone changes per round. A max-heap finds the two heaviest and takes the leftover back in O(log n).

**Invariant:** the heap holds exactly the stones that are still in the game.

**Complexity:** O(n log n) time, O(n) memory. With counters per weight: O(n + W) time, O(W) memory.

**Code skeleton:**

```java title="Last stone weight, the body of the method" fragment="public int lastStoneWeight(int[] stones)"
PriorityQueue<Integer> heap = new PriorityQueue<>(Comparator.reverseOrder());
for (int weight : stones) heap.offer(weight);
while (heap.size() > 1) {
    int y = heap.poll(), x = heap.poll();
    if (y != x) heap.offer(y - x);
}
return heap.isEmpty() ? 0 : heap.poll();
```

**Main traps:**

- Java's `PriorityQueue` gives the smallest first.
- The heap can be empty at the end: return 0.
- Compare `int` values, not `Integer` objects.
- One sort at the start is not enough.

**What to say in one breath:** "I keep the stones in a max-heap. While there are two or more, I poll the two heaviest and put back the difference if it isn't zero. Each round removes at least one stone, so it's at most n − 1 rounds and O(n log n) time with O(n) memory."
