---
problemId: nc-longest-turbulent-subarray
title: Longest Turbulent Subarray
source: neetcode
sourceUrl: https://leetcode.com/problems/longest-turbulent-subarray/
difficulty: medium
patterns: [greedy, dynamic-programming, sliding-window]
relatedLessons: [a11-1d-dp, a11-state-machine-dp, a2-kadane, a2-sliding-window]
companies: []
timeToSolve: 25
---

## 1. Problem restatement

You get an array `arr`. Between two neighbours, the values go up, go down, or stay equal. A part of the array without gaps is called **turbulent** if its steps take turns: up, down, up, down, or down, up, down, up. Two steps in the same direction are not allowed, and equal neighbours are not allowed either. Return the length of the longest turbulent part, counted in values.

**Example 1**

- Input: `arr = [9, 4, 2, 10, 7, 8, 8, 1, 9]`
- Output: `5`
- Why: the part `4, 2, 10, 7, 8` goes down, up, down, up.

**Example 2**

- Input: `arr = [4, 8, 12, 16]`
- Output: `2`
- Why: all steps go up. Two neighbours have only one step, and one step alone is fine.

**Example 3**

- Input: `arr = [100]`
- Output: `1`
- Why: one value has no steps, so nothing is wrong with it.

**Example 4** (an extra example)

- Input: `arr = [3, 5, 5, 2, 4, 1, 0]`
- Output: `4`
- Why: the part `5, 2, 4, 1` goes down, up, down. It can't be longer to the left, because 5 and 5 are equal. It can't be longer to the right, because the next step goes down again.

**What the problem statement guarantees**

- The array has 1 to 4 · 10^4 values.
- Each value is between 0 and 10^9.

## 2. Practice first: try it before reading on

If you have not solved this yet, stop here. The definition in the statement looks harder than it is. The first task is to translate it.

**How to practise**

1. Set a timer for 25 minutes and talk out loud.
2. Write the steps of Example 1 as arrows. Then find the longest stretch in which the arrows take turns.
3. Say what a single value counts, what two different neighbours count, and what two equal neighbours count.
4. Write the code. Trace it at the place with the two equal values.
5. Test an array in which all values are equal.

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> Forget the values and look at the steps between neighbours. Each step is up, down or equal. What does the definition say about two steps that follow each other?

> [!HINT] Hint 2: the kind of tool you need
> Go through the array once. For the part that ends at the current value, you need to know its length and the direction of its last step. Nothing else about the past matters.

> [!HINT] Hint 3: almost the whole plan
> Keep two lengths: the longest good part that ends here with a step up, and the longest one that ends here with a step down. If the new step goes up, the first length becomes the old second length plus 1, and the second one becomes 1. If it goes down, the other way round. If the neighbours are equal, both become 1.

**Check yourself before revealing the walkthrough**

- [ ] My code returns `5`, `2`, `1` and `4` for the four examples
- [ ] `[7, 7, 7]` returns `1`, and `[7, 3]` returns `2`
- [ ] I count values and not steps
- [ ] I can say why the lengths fall back to 1 in some cases, and to 2 in others
- [ ] My code compares the values and does not multiply differences

## 3. Interview script: understand the problem (≈4 min)

**Me:** The formal definition talks about even and odd positions. Let me translate it. "Larger at odd positions, smaller at even ones" means that the signs between neighbours take turns. And because the second line is the opposite, it doesn't matter with which sign I start.

**Interviewer:** That's what it means.

**Me:** So I can write the array as a row of steps. For the first example:

```text
value    9     4     2    10     7     8     8     1     9
step        \     \     /     \     /     =     \     /
                 [ 4     2    10     7     8 ]            5 values
```

**Me:** The first two steps both go down, so the 9 can't belong to the part that starts with 4. Then the directions take turns, until the two equal values.

**Interviewer:** What do you do with equal values?

**Me:** The definition uses "larger" and "smaller", both strict. So an equal pair can't be inside a turbulent part at all. That is stronger than two steps in the same direction. After two steps down, I can keep the last two values. After an equal pair, I can keep only one.

**Interviewer:** Good observation. How do you count?

**Me:** Values, not steps. A single value counts 1. So the answer is at least 1, even if all values are equal.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| 1 ≤ length ≤ 4 · 10^4 | There can be 8 · 10^8 parts, so checking all of them is slow. The array is never empty, so the answer is at least 1. |
| 0 ≤ value ≤ 10^9 | A difference fits into `int`. A product of two differences doesn't. |
| Both comparisons are strict | Equal neighbours separate the array. |
| Either pattern of signs is allowed | I don't have to look at even and odd positions. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| Turbulent means that the directions take turns | I need the direction of the last step and nothing else. |
| The result counts values | One step is two values. The counters start with 1. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| Only the length is needed | The position would need one more variable. |
| The array is not changed | I only read it. |

### Edge cases I will keep in mind

- One value: `[100]` returns 1.
- All values equal: `[7, 7]` and `[7, 7, 7]` return 1.
- Two different values: `[7, 3]` returns 2.
- Only one direction: `[4, 8, 12, 16]` and `[9, 8, 7]` return 2.
- The whole array is turbulent: `[1, 5, 2, 6]` returns 4.
- Equal values at the front: `[6, 6, 1, 6]` returns 3.
- The largest differences: `[0, 1000000000, 0]` returns 3.
- Two steps up in the middle: `[5, 3, 4, 5, 4]` returns 3.

## 4. Think out loud: from first idea to best solution

> "I start at each value and walk as long as the directions take turns. That can visit the same stretch many times. Then I look at the parts by their last value. For each of them I need the length and the last direction. That's two cases, so I keep two lengths per position, first in tables, and then in two variables."

### Approach 1: Walk from every start (too slow)

#### What I say out loud

> "I take each value as a start and go to the right. I remember the direction of the last step. When the next step has the same direction, or the values are equal, I stop and compare the length."

#### Intuition

A turbulent part stays turbulent if you cut something off at its end. So the longest part for a fixed start is found by walking until the first bad step. Nothing behind this step can help.

#### Algorithm

1. For each start `from`: `to = from`, and the direction of the last step is 0, which means "none yet".
2. Compare `arr[to + 1]` with `arr[to]`. If they are equal, or the direction is the same as the last one, stop.
3. Otherwise store the direction and move `to` by one.
4. Compare the length `to − from + 1` with `longest`.

#### Why it is correct

Each part that is found has only strict steps that take turns. So it is turbulent. And the longest turbulent part has some start. From there, the walk passes all of its steps, because none of them is bad.

#### Dry run

Example 4, `[3, 5, 5, 2, 4, 1, 0]`. The steps are up, equal, down, up, down, down.

| from | Walk | Stops because of | Length | longest |
|---|---|---|---|---|
| 0 | 3, 5 | 5 = 5 | 2 | 2 |
| 1 | 5 | 5 = 5 | 1 | 2 |
| 2 | 5, 2, 4, 1 | 1 → 0 goes down again | 4 | 4 |
| 3 | 2, 4, 1 | the same step | 3 | 4 |
| 4 | 4, 1 | the same step | 2 | 4 |
| 5 | 1, 0 | end of the array | 2 | 4 |
| 6 | 0 | end of the array | 1 | 4 |

It returns `4`. The starts 3 and 4 walk over values that start 2 has visited before.

#### Java code

```java title="Approach 1: walk from every start (only for small arrays)"
class Solution {
    public int maxTurbulenceSize(int[] arr) {
        return extendFromEachStart(arr);
    }

    private static int extendFromEachStart(int[] arr) {
        int longest = 1;
        for (int from = 0; from < arr.length; from++) {
            int to = from;
            int before = 0;                                 // direction of the last step, 0 = no step yet
            while (to + 1 < arr.length) {
                int step = Integer.compare(arr[to + 1], arr[to]);   // 1 up, -1 down, 0 equal
                if (step == 0 || step == before) break;
                before = step;
                to++;
            }
            longest = Math.max(longest, to - from + 1);
        }
        return longest;
    }
}
```

#### Time complexity

**O(n²)** in the worst case, where n is the length of the array. If the whole array is turbulent, each walk goes to the end. Then there are n(n − 1)/2 comparisons: 799,980,000 for n = 40,000. By the rough guide of 10^8 simple steps per second, that is about eight seconds. If all good parts are short, the walks are short, and the time is close to O(n).

#### Space complexity

**O(1)**: a few variables.

#### The bridge to the next approach

> "Start 2 walked over 5, 2, 4, 1. Start 3 walked over 2, 4, 1 again and stopped at the same place. So the second walk can't tell me anything new.
>
> I turn it round and look at the last value. If I know the longest good part that ends at the 4, can I get the one that ends at the 1? The step 4 → 1 goes down. So the part before must end with a step up. I have to know the length together with the last direction. Two directions, two numbers."

### Approach 2: Two lengths for each position, in tables

#### What I say out loud

> "`up[i]` is the length of the longest turbulent part that ends at i and whose last step goes up. `down[i]` is the same with a last step down. If there is no such step, the value is 1, for the single value. A step up at i can only follow a step down, so `up[i] = down[i − 1] + 1`. And the other way round."

#### Intuition

The best answer for each end is stored and used for the next one. That is **dynamic programming**, introduced in [[cses-dice-combinations|Dice Combinations]]. The question that belongs to a stored number is called its state. Here, "ends at i" alone is not enough as a state, because the next step has to know the last direction. So the direction becomes a part of the state. [[a11-state-machine-dp|State-Machine DP]] has more examples of this kind.

```mermaid title="How one step changes the two lengths"
flowchart LR
    U["up[i-1]"] -- "step down: + 1" --> D2["down[i]"]
    D["down[i-1]"] -- "step up: + 1" --> U2["up[i]"]
    O["1 (the value alone)"] -- "no step up into i" --> U2
    O -- "no step down into i" --> D2
```

Notice that the arrows with "+ 1" cross. A length never goes from `up` to `up`. This is the rule "the directions take turns".

What about a second step in the same direction? Suppose the last step went up, and so does the new one. Then `down[i − 1]` is 1, since no step down led to i − 1. So `up[i]` becomes 2: the last two values. The formula covers this case without an extra rule.

#### Algorithm

1. `up[0] = down[0] = 1`.
2. For i = 1 … n − 1: set both to 1. If `arr[i] > arr[i − 1]`, set `up[i] = down[i − 1] + 1`. If `arr[i] < arr[i − 1]`, set `down[i] = up[i − 1] + 1`.
3. Return the largest number in the two tables.

#### Why it is correct

- **Base:** one value has no step. Its length is 1, whatever comes next.
- **Step up into i:** a turbulent part that ends with this step is the value i, attached to a part that ends at i − 1. This part has either only one value, or its last step goes down. `down[i − 1]` is the longest length of both kinds, because it is 1 when no step down led there.
- **Step down:** the mirror image.
- **Equal:** no part with two or more values can end here. So both are 1.
- **The answer:** the longest part ends somewhere, with a step up, a step down, or no step.

#### Dry run

Example 4.

| i | arr[i] | Step | up[i] | down[i] | longest |
|---|---|---|---|---|---|
| 0 | 3 | – | 1 | 1 | 1 |
| 1 | 5 | up | 1 + 1 = 2 | 1 | 2 |
| 2 | 5 | equal | 1 | 1 | 2 |
| 3 | 2 | down | 1 | 1 + 1 = 2 | 2 |
| 4 | 4 | up | 2 + 1 = 3 | 1 | 3 |
| 5 | 1 | down | 1 | 3 + 1 = 4 | 4 |
| 6 | 0 | down | 1 | 1 + 1 = 2 | 4 |

It returns `4`. In the last row, `up[5]` is 1, so the second step down leads to 2.

#### Java code

```java title="Approach 2: two lengths for each position, in tables"
class Solution {
    public int maxTurbulenceSize(int[] arr) {
        int n = arr.length;
        int[] up = new int[n];                              // longest piece ending at i, last step up
        int[] down = new int[n];                            // longest piece ending at i, last step down
        up[0] = 1;
        down[0] = 1;
        int longest = 1;
        for (int i = 1; i < n; i++) {
            up[i] = 1;
            down[i] = 1;
            if (arr[i] > arr[i - 1]) up[i] = down[i - 1] + 1;
            if (arr[i] < arr[i - 1]) down[i] = up[i - 1] + 1;
            longest = Math.max(longest, Math.max(up[i], down[i]));
        }
        return longest;
    }
}
```

#### Time complexity

**O(n)**: n − 1 rounds with a constant number of steps.

#### Space complexity

**O(n)**: two tables, 80,000 numbers for the largest array.

#### The bridge to the next approach

> "Row i uses only row i − 1. So two variables are enough. I have to be careful with the order: when I overwrite `up`, the old `up` is gone. But look at the rule. If the step goes up, I need the old `down`, and `down` becomes 1 after that. If the step goes down, I need the old `up`. In each case I read one variable, write the other one, and then reset the one that I have read. Nothing is lost."

### Approach 3: Two lengths in two variables (recommended)

#### What I say out loud

> "Three cases. Step up: `up = down + 1`, then `down = 1`. Step down: `down = up + 1`, then `up = 1`. Equal: both are 1. After each step I compare the longer one with the record."

#### Intuition

It is the same table with only the last row kept. The three cases can be read as a story. A flip of the direction continues the old part. A repeated direction leaves the last two values. An equal pair leaves only the last value.

```text
value      3     5     5     2     4     1     0
step          /     =     \     /     \     \
up         1     2     1     1     3     1     1
down       1     1     1     2     1     4     2
                       ^                       ^
              equal: both are 1      same direction: back to 2
```

Notice that at least one of the two numbers is 1 at every position. A value has only one step that leads to it, so only one of the two directions can be real.

#### Algorithm

1. `up = down = longest = 1`.
2. For i = 1 … n − 1, compare `arr[i]` with `arr[i − 1]` and apply one of the three cases.
3. Update `longest` with the larger one of `up` and `down`.
4. Return `longest`.

#### Why it is correct

**Invariant:** after index i, `up` is `up[i]` and `down` is `down[i]` from Approach 2, and `longest` is the largest length of a turbulent part inside `arr[0..i]`.

At the start this is true, with one value. In the case "step up", `down` still has its old value when `up` is computed. The case "step down" is the mirror image. Both resets match the tables. So the invariant holds after each step.

**The 20-second version to say to the interviewer:**

> "For each position I keep the longest turbulent part that ends here with a step up, and the longest one that ends here with a step down. A step up can only follow a step down, so `up` becomes `down + 1`, and `down` falls back to 1. The other direction is symmetric. Equal values set both to 1. The answer is the largest length that I see. One pass, constant memory."

#### Dry run

Example 4.

| i | Comparison | Case | up | down | longest |
|---|---|---|---|---|---|
| start | – | – | 1 | 1 | 1 |
| 1 | 5 > 3 | up = down + 1, down = 1 | 2 | 1 | 2 |
| 2 | 5 = 5 | both 1 | 1 | 1 | 2 |
| 3 | 2 < 5 | down = up + 1, up = 1 | 1 | 2 | 2 |
| 4 | 4 > 2 | up = down + 1, down = 1 | 3 | 1 | 3 |
| 5 | 1 < 4 | down = up + 1, up = 1 | 1 | 4 | 4 |
| 6 | 0 < 1 | down = up + 1, up = 1 | 1 | 2 | 4 |

It returns `4`.

#### Java code

```java title="Approach 3: two lengths in two variables (recommended)"
class Solution {
    public int maxTurbulenceSize(int[] arr) {
        int up = 1;                                         // longest piece ending here, last step up
        int down = 1;                                       // longest piece ending here, last step down
        int longest = 1;
        for (int i = 1; i < arr.length; i++) {
            if (arr[i] > arr[i - 1]) {
                up = down + 1;
                down = 1;
            } else if (arr[i] < arr[i - 1]) {
                down = up + 1;
                up = 1;
            } else {
                up = 1;
                down = 1;
            }
            longest = Math.max(longest, Math.max(up, down));
        }
        return longest;
    }
}
```

#### Time complexity

**O(n)**: at most two comparisons of values and a few simple steps per position. For n = 40,000 that is a few hundred thousand steps.

#### Space complexity

**O(1)**: three variables.

#### The bridge to the next approach

> "One of the two numbers is always 1. So I store a length and a direction in disguise. I can also write them down like this: one length, and the last direction. This is the walk of Approach 1, but without going back to a new start."

### Alternative: One length and the last direction

#### What I say out loud

> "I keep the length of the longest good part that ends here, and the direction of the step that led here. If the new direction is the opposite, the length grows. If the values are equal, it is 1. Otherwise it is 2."

#### Intuition

The direction is 1 for up, −1 for down and 0 for equal. `Integer.compare` gives the sign of the comparison. "Opposite" means `step == −before`. This needs care: at the start and after an equal pair, `before` is 0, and 0 is its own opposite. So the equal case has to be tested first.

You can also see it as a window that slides over the array. Its right border moves by one each time. Its left border jumps: to the value before when a direction repeats, and to the current value when two are equal.

#### Algorithm

1. `length = 1`, `before = 0`, `longest = 1`.
2. For each i ≥ 1, `step` is the sign of the comparison of `arr[i]` with `arr[i − 1]`.
   - `step` is 0: `length = 1`.
   - `step` is the opposite of `before`: `length` grows by 1.
   - Otherwise: `length = 2`.
3. Store `step` in `before`, and update `longest`.

#### Why it is correct

If the direction flips, the best part that ended one position earlier can be extended. If the direction is the same, a good part can't contain both steps. The longest one consists of the last two values. The same holds if there was no real step before (`before` is 0), because then the part before was a single value. If the values are equal, only the current value is left.

#### Dry run

Example 4.

| i | step | before | Case | length | longest |
|---|---|---|---|---|---|
| 1 | 1 | 0 | no step before | 2 | 2 |
| 2 | 0 | 1 | equal | 1 | 2 |
| 3 | −1 | 0 | no step before | 2 | 2 |
| 4 | 1 | −1 | flipped | 3 | 3 |
| 5 | −1 | 1 | flipped | 4 | 4 |
| 6 | −1 | −1 | same direction | 2 | 4 |

It returns `4`. The length is always the larger one of `up` and `down`.

#### Java code

```java title="Alternative: one length and the last direction"
class Solution {
    public int maxTurbulenceSize(int[] arr) {
        int length = 1;                                     // longest turbulent piece that ends at i
        int before = 0;                                     // direction of the step into i
        int longest = 1;
        for (int i = 1; i < arr.length; i++) {
            int step = Integer.compare(arr[i], arr[i - 1]); // 1 up, -1 down, 0 equal
            if (step == 0) length = 1;                      // only arr[i] itself
            else if (step == -before) length++;             // the direction flipped
            else length = 2;                                // arr[i - 1] and arr[i]
            before = step;
            longest = Math.max(longest, length);
        }
        return longest;
    }
}
```

#### Time complexity

**O(n)**: one comparison of values per position, and a few simple steps.

#### Space complexity

**O(1)**.

## 5. Comparison table

n = length of the array. Nothing depends on chance.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Walk from every start | between O(n) and O(n²), depending on the array | O(n²), about 8 · 10^8 comparisons | O(1) |
| 2. Two lengths, in tables | O(n) | O(n) | O(n) |
| 3. Two lengths, in two variables | O(n) | O(n) | O(1) |
| Alternative: one length and the last direction | O(n) | O(n) | O(1) |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Walk from every start | Close to the definition | Slow for long turbulent parts | As a reference for tests |
| 2. Two lengths, in tables | Every number can be checked | Stores more than needed | To explain the rule |
| 3. Two lengths, in two variables | Symmetric; no code for the direction | Needs both resets | The answer |
| Alternative: one length and the last direction | One counter; easy to get the borders from it | The order of the cases matters | You think in windows, or the position is asked for |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 3. The two sentences "ends with a step up" and "ends with a step down" explain the code completely. The alternative is as good. Take the one that you can explain with less hesitation, and don't mix them.

**Is it optimal?** Yes, up to a constant factor. In the worst case, a correct algorithm must look at essentially every value, so Ω(n) is a lower bound.

**When another one is better in practice:** for the position of the part, the alternative is a little easier, because the start is `i − length + 1`.

**Where to stop:** when equal values and a single value are tested. There is nothing to gain after that.

## 7. Interview script: code it and test it

### What I say while coding

> "Everything starts with 1, since one value is a turbulent part. So an array with one value needs no special case."

> "I use `if`, `else if`, `else`, so that exactly one of the three cases happens."

> "In the case 'step up' I write `up` first and then reset `down`. The other order would destroy the number that I need."

> "The `else` is the case with equal values. It is easy to forget, because the code seems to work without it."

### Testing out loud

**Example 1 (normal case):** up/down is 1/1, then 1/2, 1/2, 3/1, 1/4, 5/1, 1/1, 1/2, 3/1. The largest number is 5. Returns `5`. Correct.

**One value:** `[100]`. No loop. Returns `1`. Correct.

**All equal:** `[7, 7]` and `[7, 7, 7]`. Both numbers stay 1. Returns `1`. Correct.

**Two different values:** `[7, 3]`. up/down is 1/2. Returns `2`. Correct.

**Only one direction:** `[4, 8, 12, 16]`. up/down is 2/1 three times. `[9, 8, 7]` gives 1/2 twice. Both return `2`. Correct.

**The whole array:** `[1, 5, 2, 6]`. up/down is 2/1, 1/3, 4/1. Returns `4`. Correct.

**Equal values at the front:** `[6, 6, 1, 6]`. up/down is 1/1, 1/2, 3/1. Returns `3`. Correct.

**The largest differences:** `[0, 1000000000, 0]`. up/down is 2/1, 1/3. Returns `3`. There is no arithmetic with the values, so nothing can overflow. Correct.

**Two steps up in the middle:** `[5, 3, 4, 5, 4]`. up/down is 1/2, 3/1, 2/1, 1/3. Returns `3`. Correct.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 4 min | Translate the definition, equal values, count values |
| Slow solution | 4 min | Walk from every start, worst case |
| Two lengths | 7 min | What must be known about the past? The crossing rule |
| Code | 5 min | Three cases, two resets |
| Trace | 5 min | Example 4 with the equal pair |
| Challenges | 8 min | Resets, differences, one number |
| Follow-ups | 10 min | Position, gaps allowed, stream |
| Reserve | 2 min | |

**Where the time should go:** into the translation of the definition at the beginning. With arrows instead of even and odd positions, the problem becomes much easier.

**If you get stuck:**

1. Write the arrows below the array and mark the bad places.
2. Ask what you must know about the part before to decide whether the new value fits. Two facts: its length and its last arrow.
3. If one test is wrong, check the two resets and the equal case first.

## 9. Interviewer challenges

### About the rule

#### Why does the length fall back to 2 for a repeated direction, but to 1 for equal values?

**What they are testing:** whether you see that these are two different kinds of breaks.

**How to reason:** look at the last two values alone. Are they a turbulent part?

**What I say:** "After a repeated direction, the last two values are different. Two different values are always turbulent, so 2 remains. Two equal values are not turbulent. So only the last value remains, and that's 1."

**Nuance:** in the version with two variables, the 2 is not written anywhere. It comes from `down + 1` with `down = 1`. In the version with one length, both numbers are in the code, and a wrong one is a typical mistake.

#### Is it necessary to reset the other variable? It looks as if it does no harm.

**What they are testing:** whether you know what each variable promises.

**How to reason:** find an array in which the old number is read later.

**What I say:** "Yes. After a step up, no part that ends here has a last step down, so `down` must be 1. If I leave the old number, a second step up would read it. For `[5, 3, 4, 5, 4]`, the version without a reset returns 4 instead of 3."

**Nuance:** in the first example, the mistake makes no difference, and the result is still 5. So a passing example says little about the resets.

### About the implementation

#### Couldn't you test for a flip by multiplying two neighbouring differences and checking for a negative product?

**What they are testing:** whether you check ranges before you use arithmetic.

**How to reason:** take the largest possible difference and square it.

**What I say:** "The idea is right, but with `int` it overflows. Differences go up to 10^9, and their product up to 10^18. For `[0, 1000000000, 0]`, the product is −10^18, but as an `int` it is 1486618624. That is positive, so the flip is not seen, and the result is 2 instead of 3. I'd use `long`, or compare the signs."

**Nuance:** the differences themselves are safe here, because the values are not negative. If values could be negative, `arr[i] − arr[i − 1]` could overflow as well. `Integer.compare` has no such problem.

## 10. Follow-up questions the interviewer might ask

**"Return the part itself, not only its length."**
Remember the index i at each new record. The part starts at `i − longest + 1`. O(n) time, and O(1) space without the copy of the part.

**"You may leave out values: the longest turbulent subsequence."**
Then a repeated direction or an equal value doesn't break anything. For a step up, set `up = down + 1` and keep `down`. For a step down, set `down = up + 1` and keep `up`. For equal values, keep both. O(n) time and O(1) space. This is the "wiggle" version of the problem.

**"The values arrive one by one, and I want the current answer at any time."**
Nothing changes. Store the last value and the three variables. O(1) time for each new value, O(1) space.

**"How many turbulent parts are there?"**
For each position, the length of the longest part that ends here is also the number of turbulent parts that end here, since each shorter one is turbulent too. Add up these lengths. The sum can be about 8 · 10^8 here, which still fits into `int`; for longer arrays use `long`. O(n) time and O(1) space.

**"Equal values should count as no step: they are allowed, but don't change the direction."**
Then an equal value makes the current part longer by 1 and leaves the direction as it is. When a direction repeats, the new part starts with the last block of equal values, so the length of this block must be stored as well. O(n) time and O(1) space.

## 11. Common mistakes: reasoning and implementation

Every wrong result below comes from running the mistake.

### Reasoning mistakes

- **Forgetting the case with equal values.** If nothing happens for an equal pair, the old lengths live on. Example 1 returns 7 instead of 5, and Example 4 returns 5 instead of 4.
- **Treating "equal" as "up".** With `>=` instead of `>`, `[7, 7, 7]` returns 2 instead of 1.
- **Starting again with a length of 1 after a repeated direction.** The last two values are lost as the start of a new part. Example 1 returns 4 instead of 5.
- **Counting steps instead of values.** Then all results are smaller by 1.

### Implementation mistakes

> [!MISTAKE] Not resetting the other length
> After `up = down + 1`, the line `down = 1` is missing. `[5, 3, 4, 5, 4]` returns `4` instead of `3`. Examples 1, 2 and 4 are still right, so the mistake is easy to miss.

> [!MISTAKE] Testing the flip before the equal case
> In the version with one length, `before` is 0 after an equal pair, and `0 == −0` is true. If the flip is tested first, `[7, 7]` returns `2`, and `[7, 7, 7]` returns `3`.

- **Multiplying differences as `int`.** `[0, 1000000000, 0]` returns 2 instead of 3.
- **Starting `longest` with 0** and updating it only inside the loop. An array with one value then returns 0.

## 12. Pattern recognition

**The pattern:** the longest good part that ends here, together with the one fact about its end that decides whether it can grow.

**Signals in the problem statement:**

- "Longest" and "subarray" or "consecutive".
- The rule is about neighbours only, not about the whole part.
- The rule for the next element depends on what the last one did: here, up or down.
- One bad pair splits the array, whatever comes later.

**Related problems in this list:**

- [[cses-maximum-subarray-sum|Maximum Subarray Sum]]: also "continue or start again", but the sum decides.
- [[nc-maximum-product-subarray|Maximum Product Subarray]]: also two values per position that change roles.
- [[nc-best-time-to-buy-and-sell-stock-with-cooldown|Best Time to Buy and Sell Stock with Cooldown]]: more states, and rules for which one can follow which.
- [[nc-longest-increasing-subsequence|Longest Increasing Subsequence]]: gaps are allowed, so one step back is not enough.
- [[nc-longest-substring-without-repeating-characters|Longest Substring Without Repeating Characters]]: a longest part with a rule about the whole window.

**Takeaway:** if "the best that ends here" is not enough to decide the next step, add the missing fact to the state.

## 13. 60-second revision card

**Key insight:** a step up can only continue a part whose last step went down, and the other way round.

**Invariant:** `up` and `down` are the lengths of the longest turbulent parts that end here with a step up and with a step down. They are 1 if there is no such step.

**Complexity:** O(n) time, O(1) space.

**Code skeleton,** here with the old values stored first, so that no order has to be remembered:

```java title="Longest Turbulent Subarray: the core" fragment="public int maxTurbulenceSize(int[] arr)"
int up = 1, down = 1, longest = 1;
for (int i = 1; i < arr.length; i++) {
    int wasUp = up, wasDown = down;
    up = arr[i] > arr[i - 1] ? wasDown + 1 : 1;
    down = arr[i] < arr[i - 1] ? wasUp + 1 : 1;
    longest = Math.max(longest, Math.max(up, down));
}
return longest;
```

**Main traps:**

- Equal values set both lengths to 1.
- Reset the length of the other direction.
- Compare values; don't multiply differences.
- The answer is at least 1, and it counts values.

**What to say in one breath:** "I keep the longest turbulent part that ends here with a step up, and the one with a step down. A step up makes `up = down + 1` and `down = 1`, a step down is the mirror image, and equal values set both to 1. The answer is the largest length on the way. O(n) time and constant space."
