---
problemId: nc-matchsticks-to-square
title: Matchsticks to Square
source: neetcode
sourceUrl: https://leetcode.com/problems/matchsticks-to-square/
difficulty: medium
patterns: [backtracking, pruning, bitmask-dp]
relatedLessons: [a9-pruning, a9-constraint-backtracking, a1-recursion, a11-bitmask-dp, a13-bitmasking]
companies: []
timeToSolve: 30
---

## 1. Problem restatement

You get the lengths of some matchsticks. Lay them end to end so that they form the outline of a square. Every stick must be used, exactly once, and no stick may be broken. Return `true` if this is possible and `false` if not.

You do not have to say which stick goes where. Only yes or no is asked.

**Example 1**

- Input: `matchsticks = [1, 1, 2, 2, 2]`
- Output: `true`
- Why: the four sides are 2, 2, 2 and 1 + 1.

**Example 2**

- Input: `matchsticks = [3, 3, 3, 3, 4]`
- Output: `false`
- Why: the sticks have length 16 together, so each side would need 4. The stick of length 4 makes one side. No 3 can be completed to 4, because there is no stick of length 1.

**What the problem statement guarantees**

- There are between 1 and 15 sticks.
- Every length is between 1 and 10^8.

## 2. Practice first: try it before reading on

If you have not solved this problem yet, stop here and try it. Everything below this section stays hidden until you ask for it.

**How to practise**

1. Set a timer for 30 minutes and talk out loud.
2. Solve `[2, 2, 7, 7, 2, 3, 3, 2]` by hand. Watch what you do when a stick fits nowhere.
3. Write the first version that is certainly correct, even if it is slow.
4. Count how much work it does for 15 sticks. Then look for work that cannot lead to a square.

> [!HINT] Hint 1: a small nudge
> You know how long each side must be before you lay down a single stick. Which inputs can you answer with that number alone?

> [!HINT] Hint 2: the kind of tool you need
> Take the sticks one after the other. For each one, try each of the four sides, continue with the next stick, and take the stick away again if that did not work out. This is called backtracking.

> [!HINT] Hint 3: almost the whole plan
> Three things keep the search small. Never lay a stick on a side that would become too long. Start with the longest sticks, because they have the fewest places. And if two sides have the same length right now, try the stick on only one of them: the other one would lead to the same situation again.

**Check yourself before revealing the walkthrough**

- [ ] My code gives `true` for `[2, 2, 7, 7, 2, 3, 3, 2]`
- [ ] It gives `false` for `[1, 1, 1, 2]`, for `[9, 1, 1, 1]` and for a single stick
- [ ] I can say why each shortcut never throws away a square
- [ ] I can say how often my method is called for 15 sticks in a bad case

## 3. Interview script: understand the problem (≈3 min)

**Me:** I get stick lengths, and I want to know whether they form a square. All sticks must be used. May I leave one out if it doesn't fit?

**Interviewer:** No. Every stick is part of the outline.

**Me:** So a side is a group of sticks whose lengths add up to the side length. The order of the sticks on one side doesn't matter, and it doesn't matter which side is which. I'm splitting the sticks into four groups with the same sum.

**Interviewer:** That's a good way to see it.

**Me:** Then the side length isn't a choice. It's the total divided by four. If the total isn't divisible by four, the answer is no.

**Interviewer:** Right.

**Me:** How many sticks are there, and how long can they be?

**Interviewer:** Up to 15 sticks, each up to 10^8.

**Me:** The total is at most 1.5 · 10^9. That still fits in an `int`, which goes up to about 2.147 · 10^9. Fifteen sticks sounds small, so trying things out may be fine. But the lengths are large, so a table indexed by length is out.

**Interviewer:** Go on.

**Me:** Let me do one by hand. `[2, 2, 7, 7, 2, 3, 3, 2]`. The total is 28, so each side is 7. The two 7s are finished sides. That leaves 2, 2, 2, 2, 3, 3 for two sides of 7. If I take 3 + 3, I have 6 and need a 1. There is none. So I go back: 3 + 2 + 2, twice. That works.

**Interviewer:** What did you learn from that?

**Me:** That the natural first choice, 3 with 3, was wrong. A method that never takes anything back would answer `false` here. So I need to be able to undo a choice.

### Given constraints

| Constraint | How it shapes the solution |
|---|---|
| 1 ≤ number of sticks ≤ 15 | Exponential methods are possible, but 4^15 is about 10^9. So the plain search is too slow, and 2^15 = 32,768 is small. |
| 1 ≤ length ≤ 10^8 | A table with one entry per length is too large. The total is at most 1.5 · 10^9 and fits in an `int`. |
| All lengths are positive | A side never gets shorter when a stick is added. So a side that is too long stays too long. |
| Every stick is used exactly once | If no side is longer than the side length at the end, all four are exactly right. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| No stick may be left out | The side length is fixed: total / 4. |
| Only the four sums count, not the order of the sticks | I decide "which side", never "which position". |

### My assumptions

| Assumption | Why I state it |
|---|---|
| The caller wants its array back unchanged | I will sort a copy. If changing the input is fine, the copy can go. |

### Edge cases I will keep in mind

- Fewer than four sticks: `[4]` and `[2, 1, 1]`. There cannot be four sides.
- Four equal sticks: `[5, 5, 5, 5]`.
- A total that is not divisible by 4: `[1, 1, 1, 2]`.
- One stick longer than a side: `[9, 1, 1, 1]`, where the total 12 is divisible by 4.
- A divisible total, but no square: `[3, 3, 3, 3, 4]`.
- 15 equal sticks, also with the largest length, 10^8.

## 4. Think out loud: from first idea to best solution

> "Every stick goes to one of four sides. I can try all of that. Then I cut away what cannot work: sides that are too long, and situations that are copies of others. That makes it fast on every input I can think of, but I cannot prove a good bound. If a bound is needed, I look at sets of used sticks instead. With 15 sticks there are only 32,768 sets."

### Approach 1: Put every stick on every side (too slow for 15 sticks)

#### What I say out loud

> "I take the sticks in the given order. For each one I try side 0, 1, 2 and 3, and let the recursion place the rest. When all sticks are placed, I compare the four sides. That checks every possible distribution, so it can't miss a square. It's 4 to the power of n, which is about a billion for 15 sticks."

#### Intuition

A distribution is a list of decisions: "stick 0 goes to side 2, stick 1 goes to side 0, …". With four options per stick, two sticks have 16 distributions:

```text
stick 0:         side 0          side 1          side 2          side 3
               /  |  |  \      /  |  |  \      /  |  |  \      /  |  |  \
stick 1:      0   1  2   3    0   1  2   3    0   1  2   3    0   1  2   3
```

Each further stick makes the lowest row four times as long. This picture is called the **search tree**. The method walks through it from left to right.

Walking through it needs only one array `sides`. Going down one level adds a stick. Coming back up takes it away again. This "choose, go on, undo" is called **[[a9-constraint-backtracking|backtracking]]**.

#### Algorithm

1. `tryAll(i, sides)`: if all sticks are placed, return whether the four sides are equal.
2. For each side s: add stick i to side s and call `tryAll(i + 1, sides)`.
3. If that returns `true`, return `true`. Otherwise subtract the stick again.
4. If no side works, return `false`.

#### Why it is correct

- **Only real squares:** `true` comes only from a distribution with four equal sides that uses every stick once.
- **None is missed:** every stick is tried on every side, in combination with every distribution of the sticks before it.
- **The undo is exact:** the recursive call leaves `sides` as it found it, so subtracting the stick restores the state before the choice.

#### Dry run

`[2, 2, 7, 7, 2, 3, 3, 2]`. The method reaches complete distributions in this order. I show the first ones and the one that works.

| Complete distribution no. | sides | Equal? |
|---|---|---|
| 1 | 28, 0, 0, 0 | no: everything is on side 0 |
| 2 | 26, 2, 0, 0 | no: the last 2 was taken back and put on side 1 |
| 3 | 26, 0, 2, 0 | no |
| 4 | 26, 0, 0, 2 | no: the last 2 has no side left, so the 3 before it moves on |
| 5 | 25, 3, 0, 0 | no |
| … | … | … |
| 1744 | 7, 7, 7, 7 | yes, return `true` |

It took 2,329 calls. Notice distribution 1: after four sticks, side 0 already holds 18, although a side must be 7. The method goes on filling it anyway.

#### Java code

```java title="Approach 1: put every stick on every side (only for small n)"
class Solution {
    public boolean makesquare(int[] matchsticks) {
        return tryAll(matchsticks, 0, new int[4]);
    }

    /** Can the sticks from index i on be added to the four sides so that all sides end up equal? */
    private static boolean tryAll(int[] sticks, int i, int[] sides) {
        if (i == sticks.length) {
            return sides[0] == sides[1] && sides[1] == sides[2] && sides[2] == sides[3];
        }
        for (int s = 0; s < 4; s++) {
            sides[s] += sticks[i];               // choose side s
            if (tryAll(sticks, i + 1, sides)) {
                return true;
            }
            sides[s] -= sticks[i];               // undo
        }
        return false;
    }
}
```

#### Time complexity

**O(4^n)** for n sticks. The tree has 1 + 4 + 16 + … + 4^n nodes, which is (4^(n+1) − 1) / 3 calls. If there is no square, all of them are made. For n = 15 that is 1,431,655,765 calls. At a rough 10^8 simple steps per second, this takes more than ten seconds.

#### Space complexity

**O(n)**: at most n + 1 calls wait at the same time, plus four numbers.

#### The bridge to the next approach

> "In the first distribution, side 0 was too long after three sticks. Everything below that point in the tree is wasted, because lengths are positive and a side never gets shorter again. I know the side length from the start: total / 4. So I can stop at once when a side would pass it. And some inputs need no search at all."

### Approach 2: Check first, and never make a side too long

#### What I say out loud

> "Before the search: the total must be divisible by four, and the longest stick must fit on a side. During the search: I skip a side if the stick would make it too long. Then I don't have to compare anything at the end. If all sticks are placed and no side is too long, all four must be full."

#### Intuition

Skipping a branch that cannot lead to an answer is called **[[a9-pruning|pruning]]**. The earlier a branch is cut, the more is saved, because everything below it goes away too.

Here is the search for the same input. One line is one state of the four sides:

```text
stick   side 0   side 1   side 2   side 3
2       2
2       2 2
7       2 2      7
7       2 2      7        7
2       2 2 2    7        7                  side 0 has 6
3       2 2 2    7        7        3
3       2 2 2    7        7        3 3       side 3 has 6
2       fits nowhere: each side has 6 or 7

undo 3, undo 3, undo 2

2       2 2      7        7        2         the fifth stick moves to side 3
3       2 2 3    7        7        2
3       2 2 3    7        7        2 3
2       2 2 3    7        7        2 3 2     all four sides are 7
```

Notice where the mistake was: at the fifth stick. The search found out three sticks later. It then took back the sticks one by one until it reached a stick with another option.

#### Algorithm

1. Compute the total and the longest stick. If the total is not divisible by 4, or the longest stick is longer than total / 4, return `false`.
2. Search as in Approach 1, but skip side s if `sides[s] + stick > side`.
3. When all sticks are placed, return `true`.

#### Why it is correct

- **The checks:** four equal whole numbers have a sum divisible by 4. And a stick that is longer than a side cannot be part of one.
- **The skipped branches** contain no square. A side that is too long stays too long, since all lengths are positive.
- **`true` at the end:** no side is longer than `side`, and together they are 4 · `side`. If one were shorter, the others could not make up for it. So all four are exactly `side`.

#### Dry run

The same input, `side` = 7. One row per change of `sides`.

| Step | Stick | What happens | sides |
|---|---|---|---|
| 1 | 2 | on side 0 | 2, 0, 0, 0 |
| 2 | 2 | on side 0 | 4, 0, 0, 0 |
| 3 | 7 | too long for side 0, on side 1 | 4, 7, 0, 0 |
| 4 | 7 | too long for 0 and 1, on side 2 | 4, 7, 7, 0 |
| 5 | 2 | on side 0 | 6, 7, 7, 0 |
| 6 | 3 | too long for 0, 1 and 2, on side 3 | 6, 7, 7, 3 |
| 7 | 3 | too long for 0, 1 and 2, on side 3 | 6, 7, 7, 6 |
| 8 | 2 | fits nowhere: return `false` | 6, 7, 7, 6 |
| 9 | 3 | undo, no side left | 6, 7, 7, 3 |
| 10 | 3 | undo, no side left | 6, 7, 7, 0 |
| 11 | 2 | undo, then on side 3 | 4, 7, 7, 2 |
| 12 | 3 | on side 0 | 7, 7, 7, 2 |
| 13 | 3 | on side 3 | 7, 7, 7, 5 |
| 14 | 2 | on side 3: all placed, `true` | 7, 7, 7, 7 |

12 calls instead of 2,329.

#### Java code

```java title="Approach 2: check first, and never make a side too long"
class Solution {
    public boolean makesquare(int[] matchsticks) {
        int sum = 0;
        int longest = 0;
        for (int stick : matchsticks) {
            sum += stick;                        // at most 15 * 10^8, fits in an int
            longest = Math.max(longest, stick);
        }
        if (sum % 4 != 0 || longest > sum / 4) {
            return false;
        }
        return place(matchsticks, 0, new int[4], sum / 4);
    }

    private static boolean place(int[] sticks, int i, int[] sides, int side) {
        if (i == sticks.length) {
            return true;                         // no side is over, and the total is 4 * side
        }
        for (int s = 0; s < 4; s++) {
            if (sides[s] + sticks[i] > side) {
                continue;                        // this side would become too long
            }
            sides[s] += sticks[i];
            if (place(sticks, i + 1, sides, side)) {
                return true;
            }
            sides[s] -= sticks[i];
        }
        return false;
    }
}
```

#### Time complexity

**O(4^n)** is still the only bound I can prove this way. The checks cost O(n). In practice far fewer calls are made. But there are bad inputs: 15 sticks of length 4 have a side of 15, so three sticks fit on a side and only 12 can be placed. The search needs 1,107,697 calls to find that out.

#### Space complexity

**O(n)** for the waiting calls.

#### The bridge to the next approach

> "Fifteen equal sticks, and I make a million calls. Why? With the first stick, I try side 0, then side 1, then side 2, then side 3. But all sides are empty. It's the same situation four times, with other names for the sides. That happens again further down, whenever two sides have the same length. And there is a second thing: a long stick has few places. If I place it late, I find out late that it doesn't fit."

### Approach 3: Longest first, and skip equal sides (recommended)

#### What I say out loud

> "Two changes. I sort, and place the longest sticks first. They have the fewest options, so wrong branches end near the root of the tree. And before I put a stick on side s, I check whether an earlier side has the same length at the moment. If so, I skip s, because I have already tried that. Both changes keep the answer the same. They only remove work."

#### Intuition

**Equal sides.** Look at the state after the two 7s:

```text
side 0   side 1   side 2   side 3
7        7        0        0          next stick: 3

on side 2:   7  7  3  0
on side 3:   7  7  0  3      the same four lengths in another order
```

For the rest of the search, only the four lengths matter, not the names of the sides. If one of the two states can be completed, so can the other: exchange the two sides. So one of them is enough. This is called **breaking a symmetry**.

**Longest first.** Think of packing a car. You start with the large suitcases, and the small bags go into the gaps. In the other order, the bags lie everywhere and the last suitcase does not fit.

This is the search for `[2, 2, 7, 7, 2, 3, 3, 2]`, now as 7, 7, 3, 3, 2, 2, 2, 2. The boxes show the lengths of the four sides.

```mermaid title="The search tree of Approach 3: 13 calls"
flowchart TD
    A["7, 7, 0, 0"] -->|"3"| B["7, 7, 3, 0"]
    B -->|"3 on side 2"| C["7, 7, 6, 0"]
    C -->|"2, 2, 2"| D["7, 7, 6, 6"]
    D -->|"2"| X["fits nowhere: go back"]
    B -->|"3 on side 3"| E["7, 7, 3, 3"]
    E -->|"2"| F["7, 7, 5, 3"]
    F -->|"2"| G["7, 7, 7, 3"]
    G -->|"2"| H["7, 7, 7, 5"]
    H -->|"2"| I["7, 7, 7, 7: true"]
    E -.->|"2 on side 3"| Y["same as side 2: not needed"]
```

Notice the left branch. It is the mistake I made by hand: 3 + 3 = 6 needs a 1. The three 2s have to be taken back before the second 3 can move to side 3.

The dotted branch is never reached here, because the solution was found first. In a search that ends with `false`, the skip is what keeps such copies away.

#### Algorithm

1. Sort a copy in ascending order. Start the recursion at the last index and go down.
2. Do the two checks of Approach 2.
3. For stick i, go through the sides. Skip side s if the stick makes it too long, or if an earlier side has the same length now.
4. Otherwise add the stick, recurse, and undo if the call returns `false`.

#### Why it is correct

- **The order** of the sticks does not matter for the question. A square is a square, no matter which stick I place first. So sorting cannot change the answer.
- **The equal-side rule:** suppose side t < s has the same length as side s, and there is a square with this stick on side s. Exchange the names of s and t. That gives a square with the stick on side t. Side t was tried before. If the search had found a square there, it would have returned `true` already. So trying side s must fail as well.
- **It ends:** every call places one stick, so the depth is at most n + 1.

**The 20-second version to say to the interviewer:**

> "I try each stick on each side and undo what doesn't work, so no distribution is forgotten. I leave out two kinds of branches. Sides that would become too long can never be repaired, because lengths are positive. And two sides with the same length are interchangeable, so one of them is enough. If all sticks are placed, no side is too long and the total is four sides, so all four are full."

#### Dry run

`side` = 7. The sorted copy is `[2, 2, 2, 2, 3, 3, 7, 7]`, and i starts at 7.

| Step | i | Stick | What happens | sides |
|---|---|---|---|---|
| 1 | 7 | 7 | on side 0 | 7, 0, 0, 0 |
| 2 | 6 | 7 | side 0 is full, on side 1 | 7, 7, 0, 0 |
| 3 | 5 | 3 | 0 and 1 are full, on side 2 | 7, 7, 3, 0 |
| 4 | 4 | 3 | on side 2 | 7, 7, 6, 0 |
| 5 | 3 | 2 | too long for side 2, on side 3 | 7, 7, 6, 2 |
| 6 | 2 | 2 | on side 3 | 7, 7, 6, 4 |
| 7 | 1 | 2 | on side 3 | 7, 7, 6, 6 |
| 8 | 0 | 2 | fits nowhere: return `false` | 7, 7, 6, 6 |
| 9 | 1 | 2 | undo, no side left | 7, 7, 6, 4 |
| 10 | 2 | 2 | undo, no side left | 7, 7, 6, 2 |
| 11 | 3 | 2 | undo, no side left | 7, 7, 6, 0 |
| 12 | 4 | 3 | undo, then on side 3 | 7, 7, 3, 3 |
| 13 | 3 | 2 | on side 2 | 7, 7, 5, 3 |
| 14 | 2 | 2 | on side 2 | 7, 7, 7, 3 |
| 15 | 1 | 2 | on side 3 | 7, 7, 7, 5 |
| 16 | 0 | 2 | on side 3 | 7, 7, 7, 7 |
| 17 | −1 | | all placed: `true` | 7, 7, 7, 7 |

This small input takes 13 calls, one more than Approach 2. The new rules pay off when the search is long. The table in the next part shows that.

#### Java code

```java title="Approach 3: longest first, and skip equal sides (recommended)"
import java.util.Arrays;

class Solution {
    public boolean makesquare(int[] matchsticks) {
        int[] sticks = matchsticks.clone();      // the caller's array keeps its order
        Arrays.sort(sticks);                     // ascending: the longest stick is at the end
        int sum = 0;
        for (int stick : sticks) {
            sum += stick;
        }
        int last = sticks.length - 1;
        if (sum % 4 != 0 || sticks[last] > sum / 4) {
            return false;
        }
        return place(sticks, last, new int[4], sum / 4);
    }

    /** Places sticks[i], then sticks[i - 1], and so on: longest first. */
    private static boolean place(int[] sticks, int i, int[] sides, int side) {
        if (i < 0) {
            return true;
        }
        for (int s = 0; s < 4; s++) {
            if (sides[s] + sticks[i] > side || sameAsEarlier(sides, s)) {
                continue;
            }
            sides[s] += sticks[i];
            if (place(sticks, i - 1, sides, side)) {
                return true;
            }
            sides[s] -= sticks[i];
        }
        return false;
    }

    /** True if a side before s has the same length: then this stick was already tried there. */
    private static boolean sameAsEarlier(int[] sides, int s) {
        for (int t = 0; t < s; t++) {
            if (sides[t] == sides[s]) {
                return true;
            }
        }
        return false;
    }
}
```

#### Time complexity

**O(4^n) in the worst case**, as far as I can prove. The four sides start out empty and equal, so the copies of one distribution under other side names mostly disappear. There are up to 4! = 24 such names. That changes the constant, not the growth. Sorting adds O(n log n).

I counted the calls on two inputs with 15 sticks and no square. A is `[5, 6, 7, 12, 7, 6, 13, 6, 8, 6, 6, 5, 7, 7, 7]` with side 27. B is fifteen sticks of length 4 with side 15.

| Version | Calls on A | Calls on B |
|---|---|---|
| Approach 1 (from the formula, not run) | 1,431,655,765 | 1,431,655,765 |
| Approach 2 | 7,108,585 | 1,107,697 |
| Approach 2 with sorting only | 5,422,353 | 1,107,697 |
| Approach 2 with the equal-side rule only | 153,738 | 2,035 |
| Approach 3, both | 136,076 | 2,035 |

On these inputs the equal-side rule does most of the work. Sorting helps more when the lengths differ a lot. A is the worst input I found among about a hundred thousand random ones. It is not a proven maximum.

#### Space complexity

**O(n)**: the sorted copy and at most n + 1 waiting calls, 16 for n = 15.

#### The bridge to the next approach

> "A hundred thousand calls is nothing. But I found that number by trying inputs, I didn't prove it. Can I get a guarantee? Let me look at what the search repeats. After I have used a certain set of sticks, I may have used them in many different orders and on different sides. If I fill the sides one after the other, then the only thing that matters for the future is which sticks are used. There are 2^15 such sets, and that is 32,768."

### Approach 4: One entry per set of used sticks (guaranteed bound)

#### What I say out loud

> "Now I fill one side at a time. When it's full, I open the next one. A state is the set of sticks used so far, stored as the bits of an integer. For each set that I can reach, I note how long the open side is. From there I try to add each unused stick that still fits. If I can reach the set of all sticks, there is a square."

#### Intuition

A set of sticks fits in one `int`: bit i is 1 if stick i is used. Such a number is called a **[[a13-bitmasking|bitmask]]**. For `[1, 1, 2, 2, 2]`:

```text
stick i        4  3  2  1  0
length         2  2  2  1  1

mask 00000     nothing used                 open side: 0
mask 00001     stick 0                      open side: 1
mask 00011     sticks 0 and 1, sum 2        side full, new one: 0
mask 00111     sticks 0, 1, 2, sum 4        side full, new one: 0
mask 11111     all sticks, sum 8            fourth side full: 0
```

The length of the open side does not depend on the order in which the sticks came. It is the sum of the used sticks, minus the full sides: the sum modulo `side`. So one number per mask is enough. The page [[nc-partition-to-k-equal-sum-subsets|Partition to K Equal Sum Subsets]] looks at this point in detail.

A table with one entry per subset, where larger sets are built from smaller ones, is called a **[[a11-bitmask-dp|bitmask DP]]**.

#### Algorithm

1. If the total is not divisible by 4, return `false`.
2. `open[mask]` = length of the open side, or −1 if the mask cannot be reached. `open[0] = 0`.
3. Go through the masks from 0 upwards. For each reachable one, try each unused stick i. If `open[mask] + stick ≤ side`, the mask with bit i added is reachable. Its open length is that sum, modulo `side`.
4. Return whether the full mask is reachable.

#### Why it is correct

- **A reachable full mask gives a square.** Each step respects the side length, and a new side starts only when the open one is exactly full. The total is 4 · `side`, so at the end four sides are full.
- **Every square is found.** Write down its sticks side by side: first all sticks of one side, then the next. In this order every step fits, so each mask on the way is reachable.
- **The order of the loop:** adding a bit makes the number larger. So a mask is final before the loop comes to it.

#### Dry run

`[1, 1, 2, 2, 2]`, `side` = 2. All 32 masks are reachable here. These are the first ones and the last two:

| mask | Used | open | Sticks that fit → new mask | Too long |
|---|---|---|---|---|
| 00000 | none | 0 | 0 → 00001, 1 → 00010, 2 → 00100, 3 → 01000, 4 → 10000 | |
| 00001 | 1 | 1 | 1 → 00011 (open 0) | the three 2s |
| 00010 | 1 | 1 | 0 → 00011 (open 0) | the three 2s |
| 00011 | 1, 1 | 0 | 2 → 00111, 3 → 01011, 4 → 10011 | |
| 00100 | 2 | 0 | 0 → 00101, 1 → 00110, 3 → 01100, 4 → 10100 | |
| 00101 | 1, 2 | 1 | 1 → 00111 | 2, 2 |
| … | | | | |
| 11101 | 1, 2, 2, 2 | 1 | 1 → 11111 (open 0) | |
| 11110 | 1, 2, 2, 2 | 1 | 0 → 11111 (open 0) | |

`open[11111]` is 0, so the answer is `true`. Notice row 00011: the two 1s can come in two orders, but there is only one entry for them.

#### Java code

```java title="Approach 4: one entry per set of used sticks"
import java.util.Arrays;

class Solution {
    public boolean makesquare(int[] matchsticks) {
        int n = matchsticks.length;
        int sum = 0;
        for (int stick : matchsticks) {
            sum += stick;
        }
        if (sum % 4 != 0) {
            return false;
        }
        int side = sum / 4;
        int all = (1 << n) - 1;
        // open[mask]: length on the side being built when exactly the sticks in mask are used, -1 = unreachable
        int[] open = new int[all + 1];
        Arrays.fill(open, -1);
        open[0] = 0;
        for (int mask = 0; mask < all; mask++) {
            if (open[mask] == -1) {
                continue;
            }
            for (int i = 0; i < n; i++) {
                if ((mask & (1 << i)) != 0) {
                    continue;                    // stick i is used already
                }
                int length = open[mask] + matchsticks[i];
                if (length <= side) {
                    open[mask | (1 << i)] = length % side;   // a full side counts as a new empty one
                }
            }
        }
        return open[all] == 0;
    }
}
```

#### Time complexity

**O(n · 2^n)**, guaranteed: at most 2^n masks, and n sticks are checked for each. For n = 15 that is at most 491,520 checks. On input A above, 16,021 masks are reachable and 240,315 checks are made.

#### Space complexity

**O(2^n)**: one `int` per mask, 32,768 entries or about 128 KB for n = 15.

## 5. Comparison table

n is the number of sticks, at most 15. No approach uses chance, so the expected time is the same bound as the worst case. The counts belong to input A from Approach 3.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Every stick on every side (too slow for 15 sticks) | O(4^n) | O(4^n), 1.4 · 10^9 calls | O(n) |
| 2. Never too long | O(4^n), 7.1 million calls on A | O(4^n) | O(n) |
| 3. Longest first, skip equal sides | O(4^n), 136,076 calls on A | O(4^n) | O(n) |
| 4. One entry per set | O(n · 2^n), 240,315 checks on A | O(n · 2^n) | O(2^n) |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Every stick on every side | Correct by inspection | A billion calls for 15 sticks | As the first sentence, and to test the others |
| 2. Never too long | One extra line; ends early on most inputs | Repeats the same state under other side names | As the step on the way to Approach 3 |
| 3. Longest first, skip equal sides | Short, needs little memory, very few calls in practice | No good bound that I can prove | The answer for the interview |
| 4. One entry per set | A guaranteed bound of half a million checks | The state is harder to explain; memory doubles with each stick | When a guarantee is asked for |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 3. It grows out of the first idea in small steps, and each step has a one-sentence reason. That is what the interviewer wants to hear.

**Is it optimal?** Not in terms of a proven bound. Approach 4 has the better guarantee, O(n · 2^n) instead of O(4^n). Say that openly, and explain the state of Approach 4 if there is time.

**When is Approach 4 better?** If the inputs may be chosen by someone who wants the search to be slow, or if the same running time is needed for every input.

**Can it be polynomial?** No such algorithm is known. Splitting numbers into two groups of equal sum is already NP-complete. For small lengths, a table over the sums would work, but here a length can be 10^8.

**When to stop:** after Approach 3 is written, traced with one undo, and the equal-side rule is explained. Do not add more rules.

## 7. Interview script: code it and test it

### What I say while coding

> "I sort a copy. `Arrays.sort` on an `int` array sorts in ascending order, so I start at the last index and count down. Then I don't have to reverse anything."

> "The total stays below 1.5 · 10^9, so `int` is enough. I say that because the lengths are large."

> "Two checks before the search: divisible by four, and the longest stick fits."

> "In the loop, I first ask whether the stick may go on this side. Too long, or same length as an earlier side: next side."

> "Then add, recurse, and subtract if it failed. The subtraction undoes exactly the addition above it."

> "When i is below zero, everything is placed. I return `true` without comparing the sides, because none is too long and the total is right."

### Testing out loud

**Normal case:** `[2, 2, 7, 7, 2, 3, 3, 2]`. The dry run above, with one wrong turn at the second 3. It returns `true`.

**Example 1:** `[1, 1, 2, 2, 2]`, side 2. The three 2s fill sides 0, 1 and 2. Both 1s go to side 3. `true` after 6 calls, without an undo.

**One stick:** `[4]`. The total is divisible by 4 and the side is 1. The longest stick has 4, which is more than 1: `false`. `[2, 1, 1]` ends the same way. With at most three sticks, the longest one has at least a third of the total, and that is more than a quarter. So this case needs no extra code.

**Four equal sticks:** `[5, 5, 5, 5]`, side 5. One stick per side, `true`. A stick exactly as long as a side is allowed.

**Not divisible:** `[1, 1, 1, 2]`. The total is 5: `false`.

**One stick too long:** `[9, 1, 1, 1]`. The total is 12, the side is 3, and 9 > 3: `false`.

**Divisible, but no square:** `[3, 3, 3, 3, 4]`, side 4. The 4 fills side 0. Three 3s go to sides 1, 2 and 3. The last 3 fits nowhere. On the way back, the other empty sides are skipped, because an equal side was tried before. `false` after 5 calls.

**Fifteen equal sticks:** all of length 10^8. The total is 1.5 · 10^9 and divisible by 4, the side is 375,000,000. Three sticks fit on a side, so three sticks are left over. `false` after 2,035 calls.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 3 min | All sticks used, side = total / 4, limits |
| Example by hand | 3 min | One with a wrong first choice |
| First version in words | 3 min | Four options per stick, 4^n |
| Improve | 6 min | Too long, longest first, equal sides, each with its reason |
| Code | 8 min | Checks, recursion, undo |
| Trace | 5 min | The hand example, and `[3, 3, 3, 3, 4]` |
| Bound and Approach 4 | 7 min | Why I can't prove more, and sets of sticks |
| Follow-ups | the rest, about 10 min | Return the sides, other shapes |

**Where the time should go:** the reasons for the three rules. Writing the loop is quick. The interviewer will ask why skipping an equal side is allowed.

**If you get stuck:**

1. Leave the square aside. Say "four groups with equal sums", and write the plain recursion with four options.
2. If it is too slow, write down the states for four equal sticks. The copies become visible.
3. If you cannot justify a rule, leave it out. A slower correct search is better than a fast one that loses answers.
4. If the undo confuses you, pass a new array to each call first. Then replace it by "add, call, subtract".

## 9. Interviewer challenges

### About correctness

#### Why may you skip a side that has the same length as an earlier one?

**What they are testing:** whether you can defend a shortcut or only remember it.

**How to reason:** ask what the rest of the search can see. It sees four lengths and the remaining sticks.

**What I say:** "The rest of the search depends only on the four lengths. If two sides have the same length, putting the stick on one or on the other gives the same lengths, with two names exchanged. The first attempt failed, otherwise I would have returned. So the second one fails too."

**Nuance:** the rule compares the lengths at this moment, not only empty sides. Many solutions check only for empty sides. That is also correct, but it removes less. And it must be "next side", not "return false": with an immediate return, the code answered `false` for `[1, 1, 2, 2, 2]` when I tried it.

#### Is the answer still right if you drop the check for divisibility?

**What they are testing:** whether you know which check is needed and which one only saves time.

**How to reason:** if the total is not divisible, `total / 4` is rounded down.

**What I say:** "In Approach 3 it would still be right. The side is rounded down, so four sides hold less than the total, and the last stick never fits. The search would only take longer to say no. But in Approach 4 the check is necessary. For five sticks of length 1, the side would be 1, and the table would fill five sides and say `true`."

**Nuance:** I ran both variants. This is why I keep the check in every version: it is cheap, and I don't have to think about whether it is needed.

### About complexity

#### You say O(4^n), but your code makes far fewer calls. What is the truth?

**What they are testing:** whether you can keep a proven bound and a measurement apart.

**How to reason:** the bound covers every input. The count belongs to one input.

**What I say:** "4^n is a bound that holds for every input. For 15 sticks it says about a billion. The worst count I saw is 136,076 calls, on an input I found by random search. I can't rule out that a worse one exists. If you need a guarantee, I take the table over sets of sticks, with at most 491,520 checks."

**Nuance:** the calls for a `true` answer say little, because the search stops early. Use an impossible input to compare versions.

#### Can the sums overflow?

**What they are testing:** whether you check the limits or hope.

**How to reason:** the largest number in the program is the total.

**What I say:** "Fifteen sticks of 10^8 are 1.5 · 10^9, and an `int` holds about 2.147 · 10^9. The sum of a side and one more stick is smaller than that. So nothing overflows here."

**Nuance:** with 22 sticks of that length the total would be 2.2 · 10^9 and wrap around to a negative number. Then the total has to be a `long`.

## 10. Follow-up questions the interviewer might ask

**"Return the four sides, not only yes or no."**
Keep an array with the side of each stick, and set it together with `sides[s]`. When the search returns `true`, the array holds the answer. The time stays the same, with O(n) more memory.

**"Any regular polygon with k sides."**
Replace 4 by k. The total must be divisible by k. The search has the bound O(k^n), and the table over sets stays at O(n · 2^n), since its state does not contain k. That is [[nc-partition-to-k-equal-sum-subsets|Partition to K Equal Sum Subsets]].

**"You may leave sticks out. Is any square possible?"**
Now the side length is not known. First find all sets that split into two parts of equal sum, by going through the subsets of every set. That is O(3^n), about 14 million steps for n = 15. Then look for two such sets that have the same sum and no common stick, again in O(3^n). Memory O(2^n).

**"A rectangle instead of a square."**
Opposite sides are equal, so two different side lengths are allowed. Split the sticks into two parts that each split into two equal halves. With the sets from the previous answer: find a set and its complement that both split evenly. O(3^n) time, O(2^n) memory.

**"There are 40 sticks, but none is longer than 10."**
Then 2^40 sets are far too many, but the lengths are small. The total is at most 400, so a side is at most 100. Place the sticks one after the other, and remember which triples (side 0, side 1, side 2) are reachable. Side 3 follows from the total placed so far. That is O(n · side³) time, about 4 · 10^7 steps, and O(side³) memory.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Filling the sides greedily.** "Take the longest stick that fits" gives 7, 7, 6, 6 for `[2, 2, 7, 7, 2, 3, 3, 2]` and leaves a 2 over. A choice that looks good may have to be taken back.
- **Thinking that a divisible total is enough.** `[3, 3, 3, 3, 4]` has a total of 16 and no square.
- **Comparing versions on inputs with the answer `true`.** They stop at the first square. Use impossible inputs.

### Implementation mistakes

Every result below comes from running the mistake.

> [!MISTAKE] Forgetting the undo
> Without `sides[s] -= sticks[i]`, the code returns `false` for `[2, 2, 7, 7, 2, 3, 3, 2]`. Both official examples still come out right, because they need no undo to reach the answer.

> [!MISTAKE] Returning `false` at an equal side instead of trying the next one
> For `[1, 1, 2, 2, 2]` the code then returns `false`. The rule skips one side, not the whole stick.

- **Using `>=` in the length check:** then a side can never become full. `[5, 5, 5, 5]` gives `false`.
- **Leaving out `% side` in Approach 4:** a full side never makes room for a new one. `[1, 1, 2, 2, 2]` gives `false`.
- **Leaving out the divisibility check in Approach 4:** `[1, 1, 1, 1, 1]` gives `true`, with five sides of length 1.
- **Sorting the caller's array:** the answer is right, but the caller finds its data in another order.

## 12. Pattern recognition

**The pattern:** put items into groups with a fixed capacity. Try each group, undo, and prune with "too full", "largest first" and "equal groups are the same".

**Signals in the problem statement:**

- At most 15 or 16 items, but large values.
- Every item must be used exactly once.
- Several groups with the same sum, and the names of the groups do not matter.
- Only yes or no is asked, so the search may stop at the first success.

**Related problems in this list:**

- [[nc-partition-to-k-equal-sum-subsets|Partition to K Equal Sum Subsets]]: the same question with k groups. Its page explains the table over sets of numbers.
- [[cses-apple-division|Apple Division]]: two groups, and the sums should be as close as possible.
- [[nc-combination-sum-ii|Combination Sum II]]: sorting and skipping equal choices, for one group.
- [[cses-elevator-rides|Elevator Rides]]: also fills one group after the other, with a table over sets.
- [[nc-partition-equal-subset-sum|Partition Equal Subset Sum]]: two groups with small numbers, where a table over sums wins.

**Takeaway:** before you speed up a search, ask which states are the same state with other names.

## 13. 60-second revision card

**Key insight:** the side length is total / 4. Put each stick on one of four sides, longest first. Skip a side that would be too long, and a side that has the same length as an earlier one.

**Invariant:** no side is longer than `side`, and `sides` describes exactly the sticks placed so far.

**Complexity:** O(4^n) as a bound, about 10^5 calls on the worst input I found. O(n) memory. With a table over sets: O(n · 2^n) time and O(2^n) memory, guaranteed.

**Code skeleton:**

```java title="Matchsticks: longest first, skip equal sides"
import java.util.Arrays;

class Solution {
    public boolean makesquare(int[] matchsticks) {
        int[] a = matchsticks.clone();
        Arrays.sort(a);
        int sum = Arrays.stream(a).sum(), last = a.length - 1;
        return sum % 4 == 0 && a[last] <= sum / 4 && place(a, last, new int[4], sum / 4);
    }

    static boolean place(int[] a, int i, int[] sides, int side) {
        if (i < 0) return true;
        next:
        for (int s = 0; s < 4; s++) {
            if (sides[s] + a[i] > side) continue;                    // too long
            for (int t = 0; t < s; t++) if (sides[t] == sides[s]) continue next;   // tried already
            sides[s] += a[i];
            if (place(a, i - 1, sides, side)) return true;
            sides[s] -= a[i];                                        // undo
        }
        return false;
    }
}
```

**Main traps:**

- Undo the choice when the call returns `false`.
- "Next side" at an equal length, not "return false".
- A side may be exactly full: use `>`, not `>=`.
- Compare speed only on impossible inputs.

**What to say in one breath:** "The side must be a quarter of the total. I place the sticks from long to short, try each side, and undo what fails. I skip sides that would be too long and sides that look the same as an earlier one. The bound is 4 to the n, in practice it's tiny, and a table over the 2^n sets of used sticks gives a real guarantee."
