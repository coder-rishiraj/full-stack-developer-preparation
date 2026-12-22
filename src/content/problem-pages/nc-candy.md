---
problemId: nc-candy
title: Candy
source: neetcode
sourceUrl: https://leetcode.com/problems/candy/
difficulty: hard
patterns: [greedy, arrays, sorting]
relatedLessons: [a10-local-vs-global, a10-sorting-greedy, a2-prefix-suffix, a2-array-string-traversal]
companies: []
timeToSolve: 35
---

## 1. Problem restatement

Children stand in a line. Each child has a rating, a whole number. You hand out candies and must follow two rules:

- Every child gets at least one candy.
- If two children stand next to each other and one has a higher rating, that child gets more candies than the other.

Return the smallest total number of candies that is enough.

**Example 1**

- Input: `ratings = [1, 0, 2]`
- Output: `5`
- Why: give 2, 1 and 2 candies. The child in the middle has the lowest rating and gets 1. Both others need more than that.

**Example 2**

- Input: `ratings = [1, 2, 2]`
- Output: `4`
- Why: give 1, 2 and 1 candies. The last two children have the same rating. No rule connects them, so the last one can get 1.

**What the problem statement guarantees**

- There are between 1 and 5 · 10^4 children.
- Every rating is between 0 and 5 · 10^4.

## 2. Practice first: try it before reading on

If you have not solved this problem yourself yet, stop here. The rules are easy to follow for a few children. The difficulty is that a child in the middle must satisfy both neighbours, and one of them has not been served yet when you walk along the line.

**How to practise**

1. Set a timer for 35 minutes and talk out loud.
2. Draw the ratings 1, 3, 4, 3, 2, 1, 1 as hills and valleys. Then find the candies by hand.
3. Say in which order you filled in the numbers. Which children were easy?
4. Write a version that is slow but certainly correct.
5. For the child with the rating 4, explain why it needs exactly that many candies and not one fewer.

Open a hint only after a few minutes without progress. After each hint, close it and try again before opening the next one.

> [!HINT] Hint 1: a small nudge
> Forget one half of the rules. Suppose a child only compares with the neighbour on the left. Can you now find the smallest numbers in one walk?

> [!HINT] Hint 2: the kind of tool you need
> There are two independent demands on each child, one from the left and one from the right. One walk can compute all demands from the left. A walk in the other direction computes those from the right. How do you combine two demands of the form "at least this many"?

> [!HINT] Hint 3: almost the whole plan
> Give everyone 1. Walk from left to right: if a child is rated higher than the left neighbour, it gets one more than that neighbour. Then walk from right to left: if a child is rated higher than the right neighbour, it gets the larger of what it has and one more than the right neighbour. Add everything up.

**Check yourself before revealing the walkthrough**

- [ ] `[1, 2, 2]` gives 4, not 5
- [ ] `[1, 2, 3, 1]` gives 7: the second walk must not take candies away from the third child
- [ ] `[4, 3, 2, 1]` gives 10
- [ ] I can say why nobody can get fewer candies than in my solution
- [ ] I know the largest possible total, and whether it fits in an `int`

## 3. Interview script: understand the problem (≈4 min)

**Me:** Each child needs at least one candy, and a higher rating than a neighbour means more candies than that neighbour. I minimise the total. Is it only about direct neighbours?

**Interviewer:** Only direct neighbours.

**Me:** So a child with a high rating at one end can have fewer candies than someone with a lower rating at the other end?

**Interviewer:** Yes, that's allowed.

**Me:** What about equal ratings next to each other? Do they have to get the same number?

**Interviewer:** What does the rule say?

**Me:** It only speaks about a *higher* rating. So nothing is required. In `[1, 2, 2]` the last child gets 1, although the neighbour with the same rating gets 2. It feels unfair, but it's cheaper.

**Interviewer:** Correct. That's intended.

**Me:** Does the difference between the ratings matter? 1 next to 100, compared with 1 next to 2?

**Interviewer:** No. Higher is higher.

**Me:** So only the ups and downs matter. Let me draw one line: 1, 3, 4, 3, 2, 1, 1.

```text
rating   4            #
         3        #   #   #
         2        #   #   #   #
         1    #   #   #   #   #   #   #
child         0   1   2   3   4   5   6
```

**Me:** The low points get 1: child 0, child 5, and child 6. From child 5 I go up to the left: child 4 gets 2, child 3 gets 3. From child 0 I go up to the right: child 1 gets 2. Child 2 is the top. It needs more than 2 because of the left side, and more than 3 because of the right side. So 4. The total is 1 + 2 + 4 + 3 + 2 + 1 + 1 = 14.

**Interviewer:** Good. How large can the total get?

**Me:** In the worst case the ratings only go up. Then it's 1 + 2 + … + n. For 50,000 children that's 1,250,025,000. It fits in an `int`, but not by a large margin.

### Given constraints

| Constraint | How it shapes the solution |
|---|---|
| 1 ≤ n ≤ 5 · 10^4 children | n² is 2.5 · 10^9, too slow. I want n log n or n. |
| 0 ≤ rating ≤ 5 · 10^4 | The values are only compared, never added. |
| At least one candy each | Everybody starts at 1. The total is at least n. |
| A higher rating than a neighbour means more candies | A strict comparison of direct neighbours. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| Equal neighbours have no rule between them | Compare with `>`, never with `>=`. |
| Only the order of two neighbours matters, not the distance of their ratings | The line is a sequence of steps: up, down, level. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| The total fits in an `int` | The largest is n(n + 1) / 2 = 1,250,025,000, below 2,147,483,647. For n above 65,535 I would need a `long`. |
| I do not change the array of ratings | The statement does not say that I may. I do not need to. |

### Edge cases I will keep in mind

- One child: `[7]`.
- All ratings equal: `[5, 5, 5, 5]`.
- Only rising: `[1, 2, 3, 4]`. Only falling: `[4, 3, 2, 1]`.
- Equal neighbours after a rise: `[1, 2, 2]`.
- Two equal tops next to each other: `[1, 2, 3, 3, 2, 1]`.
- A longer side on the left of the top: `[1, 2, 3, 1]`.
- Large jumps: `[0, 50000, 0, 50000]`.

## 4. Think out loud: from first idea to best solution

> "I can give everybody one candy and then repair broken rules until none is broken. That's correct, but a repair can travel through the whole line, n squared. The repairs travel from low ratings to high ones. So if I handle the children by rating, each one is final at once: n log n for the sort. Then I see that the demands only come from two directions. Two walks are enough, no sort. And if memory matters, I can add up the slopes in one walk."

### Approach 1: Repair until nothing is broken (too slow)

#### What I say out loud

> "Everyone gets one candy. Then I walk along the line. If a child is rated higher than a neighbour but doesn't have more, I raise it to one more than that neighbour. I repeat the walk until nothing changes. The result is minimal, because I only raise when a rule forces me to. But for falling ratings each walk repairs only one more place, so it's n squared."

#### Intuition

Start with the cheapest attempt, 1 for everybody, and let the broken rules tell you what to change. A raise can break another rule: the child who got more may now have as many as a higher-rated neighbour. Then that neighbour must be raised in a later step.

Here the ratings are 4, 3, 2, 1. The information "I need more" has to travel from right to left, but the walk goes from left to right:

```text
ratings       4   3   2   1
start         1   1   1   1
walk 1        2   2   2   1
walk 2        3   3   2   1
walk 3        4   3   2   1
walk 4        4   3   2   1    nothing changed, stop
```

The final numbers are 4, 3, 2, 1. Notice how slowly they arrive: after walk 1 the last two are right, after walk 2 the last three. Each walk finishes only one more child.

#### Algorithm

1. Give everyone 1 candy.
2. Walk along the line. For each child compute what it needs: 1, or one more than the left neighbour if that one is rated lower, or one more than the right neighbour if that one is rated lower. Take the largest. If the child has fewer, raise it.
3. Repeat step 2 until a walk changes nothing.
4. Add up the candies.

#### Why it is correct

- **The result follows the rules.** The last walk changed nothing, so no rule is broken.
- **It is minimal.** Take any valid distribution. At the start nobody has more than in it, because it gives everyone at least 1. Whenever the code raises a child to "neighbour + 1", the valid distribution must also give that child at least one more than the neighbour, and the neighbour has at least as many there as here. So the code never goes above any valid distribution, for any child.
- **It ends.** Nobody ever gets more than n candies, and each walk but the last one raises somebody.

This shows more than a minimal total. The code finds the smallest possible number for *every single child* at the same time.

#### Dry run

`ratings = [1, 3, 4, 3, 2, 1, 1]`

| Walk | Candies afterwards | What changed |
|---|---|---|
| start | 1, 1, 1, 1, 1, 1, 1 | |
| 1 | 1, 2, 3, 2, 2, 1, 1 | the left slope is right; children 3 and 4 see 1 on their right and get 2 |
| 2 | 1, 2, 3, 3, 2, 1, 1 | child 3 sees that child 4 has 2, gets 3 |
| 3 | 1, 2, 4, 3, 2, 1, 1 | child 2 sees that child 3 has 3, gets 4 |
| 4 | 1, 2, 4, 3, 2, 1, 1 | nothing, stop |

The total is `14`.

#### Java code

```java title="Approach 1: repair until nothing is broken (O(n²), too slow for the largest input)"
import java.util.Arrays;

class Solution {
    public int candy(int[] ratings) {
        int[] candies = new int[ratings.length];
        Arrays.fill(candies, 1);                         // the least that everyone must get
        while (raiseOnce(ratings, candies)) {
            // go over the line again until nobody has to be raised
        }
        int total = 0;
        for (int c : candies) {
            total += c;
        }
        return total;
    }

    /** One walk along the line. Returns true if somebody got more candies. */
    private static boolean raiseOnce(int[] ratings, int[] candies) {
        boolean changed = false;
        for (int i = 0; i < ratings.length; i++) {
            int need = 1;
            if (i > 0 && ratings[i] > ratings[i - 1]) {
                need = candies[i - 1] + 1;
            }
            if (i + 1 < ratings.length && ratings[i] > ratings[i + 1]) {
                need = Math.max(need, candies[i + 1] + 1);
            }
            if (candies[i] < need) {
                candies[i] = need;
                changed = true;
            }
        }
        return changed;
    }
}
```

#### Time complexity

**O(n²) in the worst case.** One walk costs n steps. For rising ratings two walks are enough. For falling ratings it takes n walks: I counted 5,000 for 5,000 children. For n = 5 · 10^4 that is 2.5 · 10^9 child visits. At a rough 10⁸ simple steps per second, that takes tens of seconds.

#### Space complexity

**O(n) auxiliary space** for the candies.

#### The bridge to the next approach

> "Child 3 is raised once, then again, because its lower neighbour wasn't final yet. A child only ever depends on neighbours with a *lower* rating. So if the lower ones are finished first, I can compute each child once and never touch it again. That's an order I know: ascending by rating."

### Approach 2: Serve the lowest ratings first

#### What I say out loud

> "I sort the children by rating and serve them from the lowest to the highest. When it's a child's turn, all neighbours with lower ratings are final. So the child gets one more than the larger of them, or 1 if there are none. Everyone is served once. The sort makes it n log n."

#### Intuition

A child whose neighbours are not rated lower has no demands to meet. It gets 1. These are the valleys. From there the numbers grow uphill.

An arrow in the picture means "must be served before":

```mermaid title="Who depends on whom: ratings 1, 3, 4, 3, 2, 1, 1"
flowchart LR
    A["child 0: rating 1, gets 1"] --> B["child 1: rating 3, gets 2"]
    B --> C["child 2: rating 4, gets 4"]
    F["child 5: rating 1, gets 1"] --> E["child 4: rating 2, gets 2"]
    E --> D["child 3: rating 3, gets 3"]
    D --> C
    G["child 6: rating 1, gets 1"]
```

Notice that all arrows go from a lower to a higher rating, so there can be no circle. Child 6 has no arrow: its only neighbour has the same rating. The number of candies is the length of the longest path that ends at the child, counted in children.

#### Algorithm

1. Make a list of the positions 0 to n − 1, sorted by rating.
2. For each position in this order: `need = 1`. If the left neighbour is rated lower, `need` is one more than its candies. If the right one is rated lower, take the larger of `need` and one more than its candies.
3. Store `need` and add it to the total.

#### Why it is correct

When a child is served, every lower-rated neighbour stands earlier in the sorted order. So their numbers are final. The child gets the smallest number that respects them. A higher-rated neighbour comes later and will respect this child. Equal neighbours do not look at each other, so their order in the sort does not matter.

It is minimal by the same argument as before: each number is forced by numbers that were forced themselves.

#### Dry run

`ratings = [1, 3, 4, 3, 2, 1, 1]`. Sorted by rating, the positions are 0, 5, 6, 4, 1, 3, 2. (Java's sort for objects keeps equal ones in their order.)

| Child | Rating | Lower-rated neighbours and their candies | Gets | Total |
|---|---|---|---|---|
| 0 | 1 | none | 1 | 1 |
| 5 | 1 | none (child 6 is equal) | 1 | 2 |
| 6 | 1 | none | 1 | 3 |
| 4 | 2 | child 5 with 1 | 2 | 5 |
| 1 | 3 | child 0 with 1 | 2 | 7 |
| 3 | 3 | child 4 with 2 | 3 | 10 |
| 2 | 4 | child 1 with 2, child 3 with 3 | 4 | 14 |

#### Java code

```java title="Approach 2: serve the lowest ratings first"
import java.util.Arrays;

class Solution {
    public int candy(int[] ratings) {
        int n = ratings.length;
        Integer[] byRating = new Integer[n];             // the children, lowest rating first
        for (int i = 0; i < n; i++) {
            byRating[i] = i;
        }
        Arrays.sort(byRating, (a, b) -> Integer.compare(ratings[a], ratings[b]));
        int[] candies = new int[n];
        int total = 0;
        for (int i : byRating) {
            int need = 1;
            if (i > 0 && ratings[i] > ratings[i - 1]) {
                need = candies[i - 1] + 1;               // a lower neighbour is already final
            }
            if (i + 1 < n && ratings[i] > ratings[i + 1]) {
                need = Math.max(need, candies[i + 1] + 1);
            }
            candies[i] = need;
            total += need;
        }
        return total;
    }
}
```

#### Time complexity

**O(n log n) in the worst case** for the sort. Serving the children takes n steps. For n = 5 · 10^4, n log₂ n is about 8 · 10^5.

#### Space complexity

**O(n) auxiliary space** for the positions, the candies, and the temporary memory of the sort.

#### The bridge to the next approach

> "The sort creates one order for the whole line. But a child only cares about two neighbours. Look at the arrows in the picture: along a rising slope they all point to the right, along a falling slope they all point to the left. So if I walk to the right, I meet every rising slope in the right order. If I walk to the left, I meet every falling slope in the right order. Two walks replace the sort."

### Approach 3: Two walks (recommended)

#### What I say out loud

> "I split the rule into two halves. In the first walk, from left to right, I only respect left neighbours: higher than the left one means one more than it, otherwise 1. In the second walk, from right to left, I respect the right neighbours. A child must satisfy both, so it keeps the larger number. That's two walks and one array."

#### Intuition

Think of two demands on each child:

- from the left: how many children in a row, ending here, have rising ratings?
- from the right: the same, looking from the other side.

A child at the end of a rising run of 3 children needs at least 3 candies. If a falling run of 4 begins at the same child, it needs at least 4. Four candies satisfy both demands.

```text
child            0   1   2   3   4   5   6
rating           1   3   4   3   2   1   1

from the left    1   2   3   1   1   1   1     -->
from the right   1   1   4   3   2   1   1     <--
larger one       1   2   4   3   2   1   1     total 14
```

Notice child 2, the top. Both slopes end there, and the longer one decides. For all other children one of the two demands is 1.

Shorter rules do not work. I ran these on small inputs:

| Rule | Ratings | Right answer | The rule gives | What goes wrong |
|---|---|---|---|---|
| Only the walk from the left | `[1, 0, 2]` | 5 | 4 | gives 1, 1, 2: the first child has no more than the second |
| Equal neighbours count as higher (`>=`) | `[1, 2, 2]` | 4 | 8 | gives 1, 4, 3: too many candies |
| The second walk overwrites instead of taking the larger number | `[1, 2, 3, 1]` | 7 | 6 | gives 1, 2, 2, 1: the third child has no more than the second |

#### Algorithm

1. Give everyone 1 candy.
2. For i from 1 to n − 1: if `ratings[i] > ratings[i − 1]`, set `candies[i] = candies[i − 1] + 1`.
3. For i from n − 2 down to 0: if `ratings[i] > ratings[i + 1]`, set `candies[i]` to the larger of `candies[i]` and `candies[i + 1] + 1`.
4. Return the sum. It can be added up in the second walk.

#### Why it is correct

Call the demand from the left L and the demand from the right R. The code gives every child the larger of the two.

**Nobody can get less.** L is the length of the rising run that ends at the child. Each child in the run needs more than the one before, and the first needs at least 1. So the last one needs at least L. The same holds for R from the other side. So every valid distribution gives this child at least max(L, R).

**The numbers follow the rules.** Take two neighbours, and let the right one be rated higher. Then its L is the L of the left one plus 1. What about the R of the left one? The right neighbour is not rated lower, so this R is 1. So the left one gets max(L, 1) = L, and the right one gets at least L + 1. That is more. If the left one is rated higher, use R in the same way.

Every child has the smallest number that is possible for it, and the rules hold. So the total is minimal. This kind of proof, a lower bound that is reached, is called a **matching bound** (see [[a10-local-vs-global|Local vs Global Optimum]]).

**Does the code compute max(L, R)?** In the second walk it uses `candies[i + 1] + 1`, and `candies[i + 1]` is already a maximum. If child i is rated higher than child i + 1, then child i + 1 does not continue a rising run, so its L is 1. Its value is R. So `candies[i + 1] + 1` is the R of child i.

**The 25-second version to say to the interviewer:**

> "A child at the end of a rising run of length L needs at least L candies, because each one in the run needs more than the one before. The same from the right side with R. So max of L and R is a lower bound for every child. And if everyone gets exactly that, all rules hold: between two neighbours the higher one has a run that is longer by one. So the bound is reached, for every child at once."

#### Dry run

`ratings = [1, 3, 4, 3, 2, 1, 1]`

| Walk | Child | Comparison | Action | Candies afterwards |
|---|---|---|---|---|
| right | 1 | 3 > 1 | 1 + 1 = 2 | 1, 2, 1, 1, 1, 1, 1 |
| right | 2 | 4 > 3 | 2 + 1 = 3 | 1, 2, 3, 1, 1, 1, 1 |
| right | 3, 4, 5, 6 | not higher | stay at 1 | 1, 2, 3, 1, 1, 1, 1 |
| left | 5 | 1 > 1 no | stays at 1 | 1, 2, 3, 1, 1, 1, 1 |
| left | 4 | 2 > 1 | max(1, 2) = 2 | 1, 2, 3, 1, 2, 1, 1 |
| left | 3 | 3 > 2 | max(1, 3) = 3 | 1, 2, 3, 3, 2, 1, 1 |
| left | 2 | 4 > 3 | max(3, 4) = 4 | 1, 2, 4, 3, 2, 1, 1 |
| left | 1 | 3 > 4 no | stays at 2 | 1, 2, 4, 3, 2, 1, 1 |
| left | 0 | 1 > 3 no | stays at 1 | 1, 2, 4, 3, 2, 1, 1 |

In the second walk the running total is 1 (child 6), 2, 4, 7, 11, 13, `14`.

#### Java code

```java title="Approach 3: two walks (recommended)"
import java.util.Arrays;

class Solution {
    public int candy(int[] ratings) {
        int n = ratings.length;
        int[] candies = new int[n];
        Arrays.fill(candies, 1);
        for (int i = 1; i < n; i++) {
            if (ratings[i] > ratings[i - 1]) {
                candies[i] = candies[i - 1] + 1;         // the rule for the left neighbour
            }
        }
        int total = candies[n - 1];
        for (int i = n - 2; i >= 0; i--) {
            if (ratings[i] > ratings[i + 1]) {
                candies[i] = Math.max(candies[i], candies[i + 1] + 1);   // and for the right one
            }
            total += candies[i];
        }
        return total;
    }
}
```

#### Time complexity

**O(n) in the worst case**: two walks with a fixed number of steps per child. For n = 5 · 10^4 that is about 10^5 steps, far below a second by the rough guide of 10⁸ simple steps per second.

#### Space complexity

**O(n) auxiliary space** for the array of candies.

#### The bridge to the next approach

> "The array is only there because the demand from the right is not known on the first walk. But I don't need the single numbers, only their sum. The sum of a slope is a formula: 1 + 2 + 3 and so on. So I could walk once and keep count of how long the current slope is. The difficult part is the top, because it belongs to two slopes. That saves the array, and it costs readability."

### Approach 4: One walk, counting slopes

#### What I say out loud

> "I walk once and remember three numbers: how many steps I've been going up, how many down, and how many steps up led to the last top. On the way up, the new child gets one more than the last. On the way down, I pretend that the new child gets 1 and that everyone on this falling slope gets one more. If the falling side becomes longer than the rising side, the top must be raised as well."

#### Intuition

On a rising slope the numbers are 1, 2, 3, …. The next child gets one more than the last one. That can be added at once.

On a falling slope the end is not known yet. So start with the assumption that the slope ends here. The newest child gets 1. If another child follows with a lower rating, everybody on the slope before it needs one more:

```text
ratings 1, 3, 4, 3, 2, 1: after the top, the slope falls three times

                 0   1   2   3   4   5     added   total
top reached      1   2   3                           6
falls once       1   2   3   1               1       7
falls twice      1   2   3   2   1           2       9
falls 3 times    1   2   4   3   2   1       3 + 1   13
                         ^
                         3 falling steps, only 2 rising: raise the top
```

Notice the last line. The new child adds 1. The two children between it and the top add 1 each. That is 3, the number of falling steps. The top itself had 3 candies, enough for a neighbour with 1 or 2. When that neighbour gets 3, the top needs 4.

So the top belongs to the longer of its two slopes. With `peak` rising steps before it, it has `peak + 1` candies. With `down` falling steps after it, it needs `down + 1`. As long as `down <= peak`, it has enough. From the first step with `down > peak` on, each further step raises it by one.

#### Algorithm

1. `total = 1` for the first child. `up = down = peak = 0`.
2. For each further child, compare with the one before:
   - **higher:** `up` grows by 1, `down = 0`, `peak = up`. Add `up + 1`.
   - **equal:** `up = down = peak = 0`. Add 1.
   - **lower:** `up = 0`, `down` grows by 1. Add `down`. If `down > peak`, add 1 more.
3. Return `total`.

#### Why it is correct

**Invariant:** after child i, `total` is the smallest number of candies for the children 0 to i alone, as if the line ended there.

- **Higher.** The new child's rising run has `up + 1` children, so it needs `up + 1` candies. Nobody else changes, since a higher-rated new child makes no demand on the left neighbour.
- **Equal.** There is no rule between the two. The new child gets 1, and a new part of the line begins.
- **Lower.** The new child gets 1. The falling run now has `down` steps. For each child on it, the demand from the right grows by 1. The children between the top and the new one have L = 1, since they are lower than their left neighbours. So their number is R, and each grows by 1. There are `down − 1` of them. Together with the new child that is `down`. The top has max(`peak + 1`, `down + 1`). This grows by 1 exactly when `down > peak`.

If the line starts by falling, or falls after two equal ratings, then `peak` is 0. The "top" is a child with no rising steps before it, and it is raised with every step. That is right, because it has only the falling run.

#### Dry run

`ratings = [1, 3, 4, 3, 2, 1, 1]`. The total starts at 1.

| i | Rating | Compared with the one before | up | down | peak | Added | total |
|---|---|---|---|---|---|---|---|
| 1 | 3 | higher | 1 | 0 | 1 | 2 | 3 |
| 2 | 4 | higher | 2 | 0 | 2 | 3 | 6 |
| 3 | 3 | lower | 0 | 1 | 2 | 1 | 7 |
| 4 | 2 | lower | 0 | 2 | 2 | 2 (2 > 2 is false) | 9 |
| 5 | 1 | lower | 0 | 3 | 2 | 3 + 1, the top is raised | 13 |
| 6 | 1 | equal | 0 | 0 | 0 | 1 | 14 |

#### Java code

```java title="Approach 4: one walk, counting slopes"
class Solution {
    public int candy(int[] ratings) {
        int total = 1;                                   // the first child
        int up = 0;                                      // rising steps that end here
        int down = 0;                                    // falling steps that end here
        int peak = 0;                                    // rising steps that led to the last peak
        for (int i = 1; i < ratings.length; i++) {
            if (ratings[i] > ratings[i - 1]) {
                up++;
                down = 0;
                peak = up;
                total += up + 1;
            } else if (ratings[i] == ratings[i - 1]) {
                up = 0;
                down = 0;
                peak = 0;
                total += 1;                              // equal ratings: start again with 1
            } else {
                up = 0;
                down++;
                total += down;                           // 1 for this child, 1 more for the others
                if (down > peak) {
                    total++;                             // the falling side is longer: raise the peak
                }
            }
        }
        return total;
    }
}
```

#### Time complexity

**O(n) in the worst case**: one walk with a fixed number of steps per child.

#### Space complexity

**O(1) auxiliary space**: four numbers.

## 5. Comparison table

n = number of children, at most 5 · 10^4. Nothing depends on chance.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Repair until nothing is broken | O(n · w) for w walks | O(n²), for falling ratings | O(n) |
| 2. Serve the lowest ratings first | O(n log n) | O(n log n) | O(n) |
| 3. Two walks | O(n) | O(n) | O(n) |
| 4. One walk, counting slopes | O(n) | O(n) | O(1) |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Repair until nothing is broken | Follows the rules directly; easy to believe | Quadratic on falling ratings | As a judge for small tests |
| 2. Serve the lowest ratings first | Works for any arrangement of neighbours, also circles and grids | A sort that a line does not need | If the children do not stand in a line |
| 3. Two walks | Short, linear, easy to prove; also gives the distribution | One extra array | The answer |
| 4. One walk, counting slopes | Constant memory; can read the ratings as a stream | Three counters that are easy to get wrong; gives only the total | If the interviewer asks for constant space |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 3. It is linear, it has about ten lines, and its proof is a clean lower bound.

**Is it optimal?** In time, yes. In the worst case a correct algorithm must look at essentially every rating, since one changed rating can change the total. In space, Approach 4 is better: O(1) instead of O(n). For 50,000 children the array takes 200 KB, so this rarely matters.

**When another one is better in practice:**

- The ratings arrive as a stream and you want only the total: Approach 4.
- Children stand in a circle or a grid: Approach 2.
- You need the distribution itself: Approach 3 has it in the array.

**When to stop:** after Approach 3 with its proof. Offer Approach 4 as a possible next step: "I can get rid of the array by counting slopes, at the price of more careful code." Write it only if the interviewer wants it.

## 7. Interview script: code it and test it

### What I say while coding

> "I fill the array with 1. That covers the rule that everyone gets at least one, and all children without demands."

> "The first loop starts at 1, because child 0 has no left neighbour. Strictly higher means one more than the left one."

> "The second loop runs from right to left. The direction matters: when I look at the right neighbour, its number must be final."

> "Here I take the maximum. The child may already have more because of its left side, and I must not take that away."

> "I add up in the second loop. The last child is not visited by it, so the total starts with `candies[n - 1]`."

> "The total is at most about 1.25 billion, so an `int` is enough."

### Testing out loud

**Normal case:** `[1, 3, 4, 3, 2, 1, 1]`. From the left: 1, 2, 3, 1, 1, 1, 1. After the second walk: 1, 2, 4, 3, 2, 1, 1. Total `14`. Correct.

**One child:** `[7]`. No loop runs. The total starts with `candies[0]` = `1`. Correct.

**All equal:** `[5, 5, 5, 5]`. Nobody is higher than a neighbour. Total `4`. Correct.

**Only rising:** `[1, 2, 3, 4]`. The first walk gives 1, 2, 3, 4. The second changes nothing. `10`. Correct.

**Only falling:** `[4, 3, 2, 1]`. The first walk changes nothing. The second gives 4, 3, 2, 1. `10`. Correct.

**Equal after a rise:** `[1, 2, 2]`. First walk: 1, 2, 1. Second walk: 2 > 2 is false, so nothing changes. `4`. Correct.

**Two equal tops:** `[1, 2, 3, 3, 2, 1]`. First walk: 1, 2, 3, 1, 1, 1. Second walk: 1, 2, 3, 3, 2, 1. Each top belongs to one slope. `12`. Correct.

**The longer side is on the left:** `[1, 2, 3, 1]`. First walk: 1, 2, 3, 1. Second walk: child 2 is higher than child 3, max(3, 2) = 3. `7`. Correct.

**Large jumps:** `[0, 50000, 0, 50000]`. 1, 2, 1, 2. The size of the jump plays no role. `6`. Correct.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 4 min | Equal neighbours, only direct neighbours, size of the total |
| Example by hand | 3 min | Draw one hill with sides of different length |
| Correct but slow | 3 min | Repair until stable; why it is n squared |
| Better order | 4 min | Low ratings first; mention the sort |
| Two walks | 5 min | Split the rule into left and right |
| Prove it | 3 min | Lower bound for each child, and it is reached |
| Code | 5 min | Two loops |
| Trace | 5 min | A top with a longer right side, equal neighbours |
| Challenges and follow-ups | the rest, about 13 min | Constant space, circle, equal ratings |

**Where the time should go:** into splitting the rule into two halves. After that, code and proof follow quickly.

**If you get stuck:**

1. Draw the ratings as hills. Fill in the valleys first. Your own order of filling shows the dependencies.
2. Solve half of the problem: only left neighbours count. Then ask how to add the other half.
3. If you cannot combine the two halves, use Approach 2. Sorting by rating is easy to find and to prove, and it is fast enough.
4. Do not start with the version that needs constant space. It is the hardest one to get right under pressure.

## 9. Interviewer challenges

### About correctness

#### How do you know that your total is minimal?

**What they are testing:** whether you can prove a minimum, not only that the result is valid.

**How to reason:** find a lower bound for each child that comes from the rules alone. Then show that your numbers are equal to it.

**What I say:** "Take a child at the end of a rising run of length L. The first one in the run has at least 1, the next one at least 2, and so on. So this child needs at least L in any valid distribution. The same from the right with R. I give exactly the maximum of the two. So no child can have less, and the total can't be smaller either."

**Nuance:** in many greedy problems a smaller number in one place forces a larger one elsewhere. Here there is no such conflict. All children can have their minimum at the same time. That is why a local rule gives the best total.

#### In the second walk you use `candies[i + 1]`, which may already be a maximum of both sides. Could that give child i too many?

**What they are testing:** whether you noticed that the two walks are not completely independent.

**How to reason:** child i uses its right neighbour only if it is rated higher than that neighbour. What did the first walk give the neighbour in this case?

**What I say:** "No. I only use `candies[i + 1]` if child i is rated higher. Then child i + 1 is lower than its left neighbour, so the first walk left it at 1. Its current value comes from its right side alone. So I add one to the pure demand from the right."

**Nuance:** if you prefer to avoid this argument, use two separate arrays for left and right, and take the maximum at the end. The result is the same, with twice the memory.

### About the design

#### Why two walks? Can't you compare with both neighbours in one walk?

**What they are testing:** whether you see which information is missing.

**How to reason:** try falling ratings from left to right. What do you know about the right neighbour when you need it?

**What I say:** "The right neighbour's number isn't final yet. For `[4, 3, 2, 1]`, one walk that looks at both sides gives 2, 2, 2, 1, a total of 7. The answer is 10. The first child needs to know how long the falling run is, and that's only known at its end."

**Nuance:** one walk is possible if you do not fix the numbers but only their sum. Then you can correct the past by adding to the total. That is Approach 4.

#### Can you do it with constant extra space?

**What they are testing:** whether you can go one step further, and explain a tricky counter.

**How to reason:** the slopes have sums with a simple form. The top is the only child that belongs to two slopes.

**What I say:** "Yes. I count the rising steps before the last top and the falling steps after it. For each falling step I add the number of falling steps, as if everyone on the slope got one more. The top is raised only when the falling side is longer than the rising side. Equal ratings reset everything."

**Nuance:** the comparison is `down > peak`, not `>=`. For `[1, 3, 1]` both sides have one step, and the top has 2 candies, which is enough. With `>=` the total is 5 instead of 4.

## 10. Follow-up questions the interviewer might ask

**"Return the number of candies for each child."**
Approach 3 has the array already. The distribution is unique: every other one with the same total would have to give some child fewer than its lower bound. O(n) time, O(n) space for the output.

**"Neighbours with equal ratings must get the same number."**
Join equal neighbours into one block with a rating and a size. Run the two walks on the blocks. Multiply each block's number by its size when adding up. O(n) time, O(n) space. For `[1, 2, 2]` the answer is then 5.

**"The children sit in a circle."**
The first and the last child are neighbours as well. Approach 2 works without a change, except that the neighbours are computed modulo n: O(n log n). For O(n), start at a child with the lowest rating of all. It gets 1 in any case, so the circle can be cut there. Put this child at both ends of the line, use the two walks, and count it once.

**"The children stand in a grid, with up to four neighbours."**
There are no two directions any more, but "lower ratings first" still works. Sort the cells by rating, and give each one 1 more than the largest lower-rated neighbour. The number is the length of the longest rising path that ends there, as in [[nc-longest-increasing-path-in-a-matrix|Longest Increasing Path in a Matrix]]. O(m log m) time for m cells with the sort, O(m) space.

**"One rating changes, and I want the new total quickly."**
Only the rising and falling runs that touch this child or its neighbours can change. Recompute from the nearest unaffected valley on each side. The cost is the length of these runs: short for random ratings, O(n) in the worst case.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Giving equal neighbours equal numbers.** The rule only speaks about higher ratings. With `>=` instead of `>`, `[1, 2, 2]` gives 8 instead of 4.
- **Using only one direction.** The first walk alone gives 10 for `[1, 3, 4, 3, 2, 1, 1]`. The answer is 14.
- **Using the difference between the ratings.** `[0, 50000]` needs 1 and 2 candies.
- **Adding the demands of both sides.** The top of a hill needs the larger one, not the sum. A single number satisfies both.
- **Claiming a minimum without a lower bound.** "I only give what is needed" is a feeling. Say what is needed, and why.

### Implementation mistakes

> [!MISTAKE] Overwriting in the second walk
> `candies[i] = candies[i + 1] + 1` without the maximum gives 6 for `[1, 2, 3, 1]`. The third child had 3 from the left side and is set to 2, no more than its left neighbour. The answer is 7. The mistake is hard to see, because the main example `[1, 3, 4, 3, 2, 1, 1]` still gives 14: there the right side of the top is the longer one.

- **Running the second walk from left to right.** The right neighbour is not final then. `[4, 3, 2, 1]` gives 7 instead of 10.
- **One walk with both comparisons, without repeating it.** The main example gives 12 instead of 14.
- **`down >= peak` in the version with slopes.** The top is raised one step too early. The main example gives 15.
- **Not resetting `peak` at equal ratings.** `[1, 2, 3, 3, 2, 1]` gives 10 instead of 12. The second top has no rising side, but the code believes that it still has the old one.
- **An `int` for larger inputs.** From n = 65,536 on, n(n + 1) / 2 is larger than the largest `int`.

## 12. Pattern recognition

**The pattern:** split a two-sided condition into two one-sided ones. Compute each in its own walk, and combine them with a maximum. The proof is a lower bound for each element that is reached.

**Signals in the problem statement:**

- Each element is compared with its left and its right neighbour.
- "At least", "more than the neighbour", and a minimal total.
- A walk from one side gives half of the right answer.

**Related problems in this list:**

- [[nc-trapping-rain-water|Trapping Rain Water]]: one value from the left and one from the right for each position, there combined with a minimum.
- [[nc-product-of-array-except-self|Product of Array Except Self]]: two walks that collect information from both sides.
- [[cses-increasing-array|Increasing Array]]: raise each element only as far as the rule forces you, with one direction only.
- [[nc-longest-increasing-path-in-a-matrix|Longest Increasing Path in a Matrix]]: the same dependencies from low to high, on a grid.
- [[cses-stick-lengths|Stick Lengths]]: another minimal total with a proof by a lower bound.

**Takeaway:** if a rule looks to both sides, solve it for one side at a time. Then ask how two demands combine.

## 13. 60-second revision card

**Key insight:** a child needs at least as many candies as the rising run that ends at it has children, seen from the left and from the right. The larger of the two numbers is enough.

**Invariant:** after the first walk every left demand is met. In the second walk, everything to the right of i is final.

**Complexity:** O(n) time, O(n) space. With slope counters: O(1) space.

**Code skeleton:**

```java title="Candy: two walks" fragment="public int candy(int[] ratings)"
int n = ratings.length, total = 0;
int[] c = new int[n];
for (int i = 0; i < n; i++) {
    c[i] = i > 0 && ratings[i] > ratings[i - 1] ? c[i - 1] + 1 : 1;
}
for (int i = n - 1; i >= 0; i--) {
    if (i + 1 < n && ratings[i] > ratings[i + 1]) {
        c[i] = Math.max(c[i], c[i + 1] + 1);        // keep the larger demand
    }
    total += c[i];
}
return total;
```

**Main traps:**

- Strictly higher: equal neighbours have no rule.
- The maximum in the second walk.
- The second walk goes from right to left.
- With slopes: the top is raised when `down > peak`, and equal ratings reset `peak`.

**What to say in one breath:** "Everyone starts with one. Walking right, a child with a higher rating than the left neighbour gets one more than it. Walking left, the same for the right neighbour, but I keep the larger number. Each number is the length of the longer rising run that ends at the child, and nobody can have less than that. So the total is minimal, in linear time."
