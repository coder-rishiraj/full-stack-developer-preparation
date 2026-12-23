---
problemId: nc-perfect-squares
title: Perfect Squares
source: neetcode
sourceUrl: https://leetcode.com/problems/perfect-squares/
difficulty: medium
patterns: [1d-dp, dynamic-programming, bfs, math]
relatedLessons: [a11-1d-dp, a11-memoization, a11-tabulation, a8-bfs, a10-local-vs-global, a1-recursion]
companies: []
timeToSolve: 30
---

## 1. Problem restatement

A perfect square is a whole number times itself: 1, 4, 9, 16, 25 and so on. You are given an integer n. Write n as a sum of perfect squares, and use as few of them as possible. The same square may be used several times. Return how many squares you need.

**Example 1** (a LeetCode example)

- Input: `n = 12`
- Output: `3`
- Why: 12 = 4 + 4 + 4. Two squares are not enough.

**Example 2** (a LeetCode example)

- Input: `n = 13`
- Output: `2`
- Why: 13 = 9 + 4.

**What the problem statement guarantees**

- 1 ≤ n ≤ 10^4.

## 2. Practice first: try it before reading on

If you have not solved this yet, stop here and try. The first rule that comes to mind solves Example 2 and fails on Example 1. There are also several good solutions that look at the problem from different sides.

**How to practise**

1. Set a timer for 30 minutes and talk out loud.
2. Find the answers for n = 1 to 13 by hand.
3. Write down your first rule for choosing squares, and test it with n = 12.
4. Write a solution that you trust, and estimate its number of steps for n = 10,000.
5. Look at your answers for small n. What is the largest one?

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> Suppose one of the squares in the sum for 12 is a 4. What remains, and what do you want to know about the remainder?

> [!HINT] Hint 2: the kind of tool you need
> The answer for n depends on the answers for n − 1, n − 4, n − 9 and so on. Work out every number once, from small to large. Or think of numbers as places, with a step from each number to the numbers you get by subtracting a square. Then you look for a shortest route to 0.

> [!HINT] Hint 3: almost the whole plan
> Keep an array with the smallest count for each number. The count for 0 is 0. For each x from 1 to n, try all squares that are at most x, read the count for x minus this square, take the smallest, and add 1. The entry for n is the answer.

**Check yourself before revealing the walkthrough**

- [ ] n = 12 gives 3, not 4
- [ ] n = 13 gives 2
- [ ] n = 7 gives 4
- [ ] n = 1 and n = 10,000 both give 1
- [ ] I know roughly how many steps my program takes for n = 10,000

## 3. Interview script: understand the problem (≈3 min)

**Me:** I write n as a sum of squares with as few summands as possible. May I use a square more than once?

**Interviewer:** Yes. Look at the example with 12.

**Me:** Right, 4 + 4 + 4. Is there always a solution?

**Interviewer:** You tell me.

**Me:** 1 is a square, so I can always use n ones. Good, there's no special "impossible" answer. My first idea is to take the largest square that fits, again and again. Let me test that on both examples.

```text
n = 13     9 + 4                  2 squares    best: 2
n = 12     9 + 1 + 1 + 1          4 squares    best: 4 + 4 + 4, 3 squares
```

**Me:** For 13 it works, for 12 it doesn't. After the 9, only 3 is left, and 3 is an expensive remainder. So I have to compare several squares.

**Interviewer:** Is 0 a square?

**Me:** 0 · 0 is 0, so formally yes. But adding 0 never helps, so I ignore it. How large is n?

**Interviewer:** Up to ten thousand.

**Me:** Then only the squares from 1 to 100² can appear. That's at most 100 choices for a number. Ten thousand numbers times one hundred choices is a million steps, which is little.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| 1 ≤ n ≤ 10^4 | An array with one entry per number is small. At most 100 squares fit into n, so all pairs of number and square are below 10^6. |
| Each summand is a perfect square | The set of choices is fixed: 1, 4, 9, …, up to n. |
| The fewest squares are wanted | Each entry is a minimum, not a sum. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| A square may be used several times | After taking a 4, I may take a 4 again. I don't have to remember which squares were used. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| 0 is not used as a summand | It would make the sum longer without changing it. In a table, an entry would depend on itself. |
| Only the number of squares is wanted | To name the squares, I'd store one choice per entry. |

### Edge cases I will keep in mind

- The smallest input: `n = 1`, answer 1.
- n is a square itself: `n = 16`, answer 1.
- The largest square is a bad start: `n = 12`, answer 3.
- The smallest number that needs four squares: `n = 7`.
- The largest input: `n = 10000`, which is 100², answer 1.
- A large input that needs four squares: `n = 9999`.

## 4. Think out loud: from first idea to best solution

> "I try every square as the first summand and ask the same question for the rest. That's an exponential recursion, but there are only n different rests. So I fill a table. A second view: the numbers are places, and subtracting a square is a step. Then I look for a shortest route, and breadth-first search finds one level by level. And there's number theory: a theorem says that four squares are always enough."

The table idea is **dynamic programming**: store the answer for each smaller number once. [[cses-dice-combinations|Dice Combinations]] explains it from the beginning. The main question here is a different one: the same problem can be seen as a table, as a shortest route, or as number theory.

### Approach 1: Try every square (too slow)

#### What I say out loud

> "Let fewest(rest) be the smallest number of squares with the sum `rest`. I try each square that fits as one summand. Then the remaining number is smaller, and I need the fewest squares for it. I take the best result plus 1. For 0, no square is needed."

#### Intuition

I do not know which square belongs to a best sum. So I try all of them. Here are all calls for n = 6. An arrow shows the square that is subtracted.

```mermaid title="All calls for n = 6"
flowchart TD
    A["fewest(6) = 3"] -->|1| B["fewest(5) = 2"]
    A -->|4| C["fewest(2) = 2, again"]
    B -->|1| D["fewest(4) = 1"]
    B -->|4| E["fewest(1) = 1, again"]
    D -->|1| F["fewest(3) = 3"]
    D -->|4| G["fewest(0) = 0"]
    F -->|1| H["fewest(2) = 2"]
    H -->|1| I["fewest(1) = 1"]
    I -->|1| J["fewest(0) = 0"]
    E -->|1| K["fewest(0) = 0"]
    C -->|1| L["fewest(1) = 1, again"]
    L -->|1| M["fewest(0) = 0"]
```

Notice that each way down to a 0 is one way to write 6 as an ordered sum of squares. The numbers 1 and 2 appear several times, each time with the same calls below them.

#### Algorithm

1. If `rest` is 0, return 0.
2. For k = 1, 2, 3, … while k · k ≤ `rest`: ask `fewest(rest - k * k)`.
3. Return the smallest of these results plus 1.

#### Why it is correct

- **Nothing is missing:** a best sum for `rest` contains some square k². The order of the summands doesn't matter, so I may say that this one is taken first. The other summands add up to rest − k².
- **The others are a best sum too:** if rest − k² could be written with fewer squares, I could exchange them, and the sum for `rest` would get shorter as well.
- **It ends:** the smallest square is 1, so the rest gets smaller with each call.

#### Dry run

n = 12. The table shows the loop of the first call.

| k | Square | Call | Returns | Calls made for it | Best so far |
|---|---|---|---|---|---|
| 1 | 1 | `fewest(11)` | 3 | 74 | 3 |
| 2 | 4 | `fewest(8)` | 2 | 25 | 2 |
| 3 | 9 | `fewest(3)` | 3 | 4 | 2 |

The method returns 2 + 1 = 3. With the first call, that is 104 calls. The best choice was the 4, not the 9.

#### Java code

```java title="Approach 1: try every square (only for small n)"
class Solution {
    public int numSquares(int n) {
        return fewest(n);
    }

    /** The smallest number of squares whose sum is rest. */
    private static int fewest(int rest) {
        if (rest == 0) return 0;
        int best = Integer.MAX_VALUE;
        for (int k = 1; k * k <= rest; k++) {
            best = Math.min(best, fewest(rest - k * k));
        }
        return best + 1;                                    // the square k * k itself
    }
}
```

#### Time complexity

**Exponential in n.** Every ordered sum of squares ends in its own call for 0, and the number of such sums grows exponentially. I counted 104 calls for n = 12, 1,701 for n = 20, 55,778 for n = 30 and 1,829,911 for n = 40. Ten more in n mean about 33 times as many calls. For n = 100, adding up the calls gives about 2.3 · 10^15.

At a rough 10^8 simple steps per second, n = 100 would take most of a year.

#### Space complexity

**O(n)** for the call stack: the deepest branch subtracts only ones.

#### The bridge to the next approach

> "For n = 12 there are only 13 different rests, 0 to 12, but 104 calls. The answer for a rest never changes. So I store it.
>
> With stored results in the recursion, the first branch would still go down in steps of 1, ten thousand calls deep. I don't want to rely on the call stack for that. Each number needs only smaller ones, so a loop from 1 to n can fill the array."

### Approach 2: A table for all numbers up to n (recommended)

#### What I say out loud

> "`count[x]` is the smallest number of squares with the sum x. `count[0]` is 0. For each x, I try every square k² up to x: that costs one square plus `count[x - k * k]`. I keep the smallest. The answer is `count[n]`."

#### Intuition

This is **[[a11-tabulation|tabulation]]**: the entries are filled in an order in which everything that is needed is already there. For x = 12, three entries are read.

```text
x           0   1   2   3   4   5   6   7   8   9  10  11  12
count[x]    0   1   2   3   1   2   3   4   2   1   2   3   ?
                        ^                   ^           ^
                        12 - 9              12 - 4      12 - 1

count[12] = 1 + min(3, 2, 3) = 3
```

Notice that `count` goes up and down. 7 needs four squares, 9 needs one. So "get as low as possible" is no good rule here: from 12, the lowest number is 3, but 8 is the better place to be. This is why the greedy rule fails.

The structure is the same as for coins of the values 1, 4, 9, …, with the fewest coins for the amount n. The general version is [[cses-minimizing-coins|Minimizing Coins]].

#### Algorithm

1. Make an array `count` with the places 0 to n. `count[0]` is 0.
2. For x from 1 to n: start with `best = x`, which means x ones.
3. For k = 1, 2, … while k · k ≤ x: `best = min(best, count[x - k * k] + 1)`.
4. Store `best` in `count[x]`. At the end, return `count[n]`.

#### Why it is correct

**Invariant:** when the loop comes to x, the entries for 0 to x − 1 are correct.

- `count[0] = 0`: the empty sum needs no square.
- A best sum for x contains at least one square k², with k² ≤ x. The other summands form a best sum for x − k². This number is smaller than x, so its entry is final. The loop tries every such k, and so it finds the best value.
- No candidate is too small, because each one belongs to a real sum: the squares for x − k², and k² itself.

**The 20-second version to say to the interviewer:**

> "Some square k² is in the best sum for x. The rest, x − k², must then be written with as few squares as possible, and I have already worked that out, because it's a smaller number. So I try all squares up to x and take the best, plus one. That's at most a hundred squares for each of ten thousand numbers."

#### Dry run

n = 12.

| x | Entries that are read | `count[x]` | One best sum |
|---|---|---|---|
| 0 | | 0 | empty |
| 1 | `count[0]` = 0 | 1 | 1 |
| 2 | `count[1]` = 1 | 2 | 1 + 1 |
| 3 | `count[2]` = 2 | 3 | 1 + 1 + 1 |
| 4 | `count[3]` = 3, `count[0]` = 0 | 1 | 4 |
| 5 | `count[4]` = 1, `count[1]` = 1 | 2 | 1 + 4 |
| 6 | `count[5]` = 2, `count[2]` = 2 | 3 | 1 + 1 + 4 |
| 7 | `count[6]` = 3, `count[3]` = 3 | 4 | 1 + 1 + 1 + 4 |
| 8 | `count[7]` = 4, `count[4]` = 1 | 2 | 4 + 4 |
| 9 | `count[8]` = 2, `count[5]` = 2, `count[0]` = 0 | 1 | 9 |
| 10 | `count[9]` = 1, `count[6]` = 3, `count[1]` = 1 | 2 | 1 + 9 |
| 11 | `count[10]` = 2, `count[7]` = 4, `count[2]` = 2 | 3 | 1 + 1 + 9 |
| 12 | `count[11]` = 3, `count[8]` = 2, `count[3]` = 3 | 3 | 4 + 4 + 4 |

It returns 3.

#### Java code

```java title="Approach 2: a table for all numbers up to n (recommended)"
class Solution {
    public int numSquares(int n) {
        int[] count = new int[n + 1];                       // count[x] = fewest squares with sum x
        for (int x = 1; x <= n; x++) {
            int best = x;                                   // x ones always work
            for (int k = 1; k * k <= x; k++) {
                best = Math.min(best, count[x - k * k] + 1);
            }
            count[x] = best;
        }
        return count[n];
    }
}
```

#### Time complexity

**O(n · √n).** For each x, the inner loop runs once for each k with k² ≤ x, so at most √x times. For n = 10^4 I counted 661,750 rounds, which is about two thirds of n · √n. At a rough 10^8 simple steps per second, that is less than a hundredth of a second.

#### Space complexity

**O(n)** for the array.

#### The bridge to the next approach

> "The table works out every number up to n, even if the answer for n is 1. For n = 10,000 that's 661,750 rounds to find out that 100² fits. Can I start at n instead, and look at numbers with one square, then with two squares, and so on? Then I could stop at the first hit."

### Approach 3: Search level by level from n

#### What I say out loud

> "I think of the numbers as places. From a number I can step to any number that is smaller by a square. The answer is the length of a shortest route from n to 0. All steps count the same, so breadth-first search finds it. Level 1 has all numbers I can reach with one square, level 2 those with two squares, and so on."

#### Intuition

**[[a8-bfs|Breadth-first search]]** (BFS) looks at all places at distance 1 first, then at all places at distance 2, and so on. The first time it reaches 0, no shorter route can exist. For n = 12:

```text
level 0    12
level 1    11   8   3               one square used
level 2    10   7   2   4           two squares used
level 3     9   6   1   0  <- found three squares used
```

Notice that the 4 in level 2 comes from 8, and the 0 comes from this 4. The route is 12 → 8 → 4 → 0, so the sum is 4 + 4 + 4.

A number can be reached in several ways. For example, 7 is 11 − 4 and also 8 − 1. It is enough to keep it once, at its first appearance: a later one is never shorter. So I mark each number as seen.

#### Algorithm

1. Put n into a queue. Set `level = 0`.
2. Add 1 to `level`. Take out all numbers that are in the queue at this moment.
3. For each of them, subtract every square that fits. If the result is 0, return `level`.
4. Otherwise, if the result has not been seen yet, mark it and put it into the queue.
5. Go back to step 2.

#### Why it is correct

- **Levels are distances:** the numbers taken out in the round `level` are those that can be reached with `level - 1` squares, and not with fewer. Their neighbours need at most one more.
- **The first 0 is the best:** if a sum with fewer squares existed, 0 would have been reached in an earlier round.
- **Skipping seen numbers is safe:** the number was reached before with the same number of squares or fewer. Everything that follows from it is already covered.
- **It ends with a result:** from every number there is the step "subtract 1", so 0 is always reached.

#### Dry run

n = 12. The queue is shown after the numbers have been added.

| `level` | Number taken out | New numbers | Seen before | Queue after |
|---|---|---|---|---|
| 1 | 12 | 11, 8, 3 | | 11, 8, 3 |
| 2 | 11 | 10, 7, 2 | | 8, 3, 10, 7, 2 |
| 2 | 8 | 4 | 7 | 3, 10, 7, 2, 4 |
| 2 | 3 | | 2 | 10, 7, 2, 4 |
| 3 | 10 | 9, 6, 1 | | 7, 2, 4, 9, 6, 1 |
| 3 | 7 | | 6, 3 | 2, 4, 9, 6, 1 |
| 3 | 2 | | 1 | 4, 9, 6, 1 |
| 3 | 4 | **0** | 3 | return 3 |

#### Java code

```java title="Approach 3: search level by level from n"
import java.util.ArrayDeque;
import java.util.Queue;

class Solution {
    public int numSquares(int n) {
        boolean[] seen = new boolean[n + 1];
        Queue<Integer> queue = new ArrayDeque<>();
        queue.add(n);
        int level = 0;                                      // squares used so far
        while (true) {                                      // ends: subtracting 1s reaches 0
            level++;
            for (int left = queue.size(); left > 0; left--) {
                int x = queue.remove();
                for (int k = 1; k * k <= x; k++) {
                    int next = x - k * k;
                    if (next == 0) return level;
                    if (!seen[next]) {
                        seen[next] = true;                  // mark now, not when it is taken out
                        queue.add(next);
                    }
                }
            }
        }
    }
}
```

#### Time complexity

**O(n · √n)** in the worst case: each number enters the queue at most once, and then up to √n squares are subtracted.

How much is saved depends on n. I counted the subtractions: 100 for n = 10,000, 3,409 for n = 9,992, and 186,798 for n = 9,999. The highest count for any n up to 10^4 is 533,793, at n = 9,984. So it is never more than the table for the largest n, but sometimes not much less.

#### Space complexity

**O(n)**: the array `seen`, and the queue. The queue held up to 7,306 numbers in my runs over all n up to 10^4.

#### The bridge to the next approach

> "In all my runs the search ended at level 4 or earlier. Among the numbers up to 10,000, no answer is larger than 4. That's no accident. A theorem says that four squares are enough for every number. If that's so, I only have to tell the cases 1, 2, 3 and 4 apart. I would only offer this if the interviewer likes mathematics, because I can state the theorems, but not prove them here."

### Alternative: Four squares are always enough

#### What I say out loud

> "Lagrange's four-square theorem says that every positive integer is a sum of at most four squares. Legendre's three-square theorem says exactly which numbers can't be written with three: those of the form 4^a · (8b + 7). So I test: is n a square? Is it a sum of two squares? Does it have this special form? I use both theorems without proof."

#### Intuition

The answer can only be 1, 2, 3 or 4. Three of the four cases can be recognised, and the remaining one is the answer 3.

```mermaid title="Four questions instead of a table"
flowchart TD
    A{"Is n a square?"} -->|yes| B["return 1"]
    A -->|no| C{"Is n - a * a a square for some a?"}
    C -->|yes| D["return 2"]
    C -->|no| E{"Divide by 4 while possible. Remainder 7 modulo 8?"}
    E -->|yes| F["return 4"]
    E -->|no| G["return 3"]
```

Notice the order. The answer 3 is never tested directly: it is what remains when 1, 2 and 4 are excluded.

One half of the second theorem can be checked quickly. A square leaves the remainder 0, 1 or 4 after division by 8. No three of these numbers add up to 7, 15 or 23 … so a number of the form 8b + 7 can't be a sum of three squares. The other half, that all numbers outside the form *do* work, is the deep part.

#### Algorithm

1. If n is a square, return 1.
2. For a = 1, 2, … while a · a < n: if n − a² is a square, return 2.
3. Divide n by 4 as long as it is divisible by 4. If the result leaves 7 after division by 8, return 4.
4. Otherwise return 3.

#### Why it is correct

- Steps 1 and 2 test the answers 1 and 2 directly, by trying all possible squares.
- If they fail, the answer is 3 or 4, by Lagrange's theorem.
- By Legendre's theorem, three squares are enough unless n = 4^a · (8b + 7). Step 3 removes the factors 4 and looks at the rest, which is this test.

The two theorems are cited, not proved. As a check, I compared the program with the table for every n from 1 to 10,000, and they agree. This supports the code, but it does not prove the theorems.

#### Dry run

| n | A square? | a² + square? | After removing factors 4 | Remainder modulo 8 | Returns |
|---|---|---|---|---|---|
| 12 | no | 11, 8 and 3 are no squares | 3 | 3 | 3 |
| 13 | no | 13 − 4 = 9, yes | | | 2 |
| 28 | no | 27, 24, 19, 12 and 3 are no squares | 7 | 7 | 4 |

#### Java code

```java title="Alternative: four squares are always enough"
class Solution {
    public int numSquares(int n) {
        if (isSquare(n)) return 1;
        for (int a = 1; a * a < n; a++) {
            if (isSquare(n - a * a)) return 2;
        }
        int core = n;
        while (core % 4 == 0) core /= 4;
        return core % 8 == 7 ? 4 : 3;                       // Legendre, then Lagrange
    }

    private static boolean isSquare(int x) {
        int root = (int) Math.round(Math.sqrt(x));
        return root * root == x;                            // checked with whole numbers
    }
}
```

#### Time complexity

**O(√n)**: the loop runs at most √n times, with one square root each. Dividing by 4 takes at most log₄ n rounds. For n = 10^4 that is at most about 100 rounds.

#### Space complexity

**O(1)**.

## 5. Comparison table

n = the wanted sum. No approach depends on chance.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Try every square | exponential in n | exponential in n | O(n) call stack |
| 2. Table | O(n · √n) | O(n · √n) | O(n) |
| 3. Level by level | O(n · √n), often far less | O(n · √n) | O(n) |
| Alternative: four squares | O(√n) | O(√n) | O(1) |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Try every square | Follows the statement | Hopeless from about n = 60 | To explain the idea, and for small tests |
| 2. Table | Short, no cited theorem, answers all numbers up to n | Always does the full work | The answer in an interview |
| 3. Level by level | Stops as soon as 0 is reached | More code; a queue and marks | If the interviewer thinks in graphs, or for a single n |
| Alternative: four squares | By far the fastest, no array | Rests on two theorems; can't be adapted to other summands | For very large n, or as a remark at the end |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 2. It needs no theorem, it is short, and 661,750 rounds are nothing for a computer. Mention the view as a shortest route in one sentence, because it shows that you see the connection.

**Is it optimal?** No. The number theory gets by with O(√n). But an interviewer who asks this question wants to see how you derive a solution, and the theorems can't be derived in 45 minutes.

**When another one is better in practice:** for a single huge n, such as 10^12, the table is impossible, and only the number theory is left. For many small n, the table is best: fill it once.

**Where to stop:** after Approach 2, with one sentence about BFS and one about Lagrange.

## 7. Interview script: code it and test it

### What I say while coding

> "`count` has n + 1 places, because I need the entry for 0. Java fills it with zeros, and `count[0] = 0` is right."

> "`best` starts with x, for x ones. So I need no infinity that could overflow when I add 1."

> "The inner loop runs while `k * k <= x`. The equal sign matters: if x is a square itself, I must reach `count[0]`."

> "`k * k` is at most 10,000, so there's no overflow."

### Testing out loud

**A normal case, n = 13:** the entries for 12, 9 and 4 are 3, 1 and 1. The best is 1 + 1 = 2. It returns 2. Correct: 9 + 4.

**The smallest input, n = 1:** k = 1 fits and reads `count[0]` = 0. It returns 1. Correct.

**A square, n = 16:** the entries for 15, 12, 7 and 0 are 4, 3, 4 and 0. It returns 1. Correct.

**A bad greedy start, n = 12:** the entries for 11, 8 and 3 are 3, 2 and 3. It returns 3. Correct.

**The first number with four, n = 7:** the entries for 6 and 3 are 3 and 3. It returns 4. Correct: 4 + 1 + 1 + 1.

**The largest input, n = 10,000:** k = 100 reads `count[0]`. It returns 1. Correct.

**A large number with four squares, n = 9,999:** it returns 4. I can check that with the remainder: 9,999 = 8 · 1,249 + 7, and such numbers can't be written with three squares.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 3 min | Repeated squares, always possible |
| Greedy counterexample | 3 min | 12 = 9 + 1 + 1 + 1 against 4 + 4 + 4 |
| Recursion | 5 min | Which square is in the sum, repeated rests |
| Table | 7 min | Meaning of `count[x]`, order, cost |
| Code | 5 min | Two loops |
| Test | 4 min | 1, 7, 12, 13 |
| Other views | 6 min | Shortest route, four squares |
| Challenges and follow-ups | 9 min | Greedy, order of loops, naming the squares |
| Reserve | 3 min | |

**Where the time should go:** into the table and its reason. The number theory is a remark, not the main part.

**If you get stuck:**

1. Fill the table by hand for 1 to 12. After three or four entries you will have the rule.
2. If you believe in a greedy rule, test it with 12.
3. If you find the BFS first, code it. It is a complete answer as well. Take care to mark numbers when you add them.

## 9. Interviewer challenges

### About the choice of squares

#### Would it be enough to try only the largest square and the second largest?

**What they are testing:** whether you test a shortcut before you believe it.

**How to reason:** look for a number whose best sum contains only much smaller squares.

**What I say:** "For 12, the second largest square is 4, and that works. But I have no reason why it should work in general, and I'd have to search for a counterexample. The loop over all squares costs at most 100 rounds per number, so I don't need the risk."

**Nuance:** the smallest counterexample is 48 (I searched for it). The two largest squares are 36 and 25, and both lead to 4 squares, but 48 = 16 + 16 + 16. It is good to say "I don't know, but I can check it" and to describe the check: compare the shortcut with the table for all n up to 10,000.

#### Why does "largest digit first" work for Removing Digits, but "largest square first" fails here?

**What they are testing:** the condition behind greedy rules.

**How to reason:** compare the two tables. Which one never goes down?

**What I say:** "In [[cses-removing-digits|Removing Digits]], a smaller number never needs more steps. So getting low is always good. Here, 3 needs three squares, but 4 needs one. A smaller rest can be worse. The greedy rule looks only at the size of the rest, and the size tells me nothing about its cost."

**Nuance:** the greedy rule is wrong for 6,440 of the first 10,000 numbers. I counted that by comparing it with the table.

### About the search

#### In the BFS, why do you mark a number when you add it, and not when you take it out?

**What they are testing:** a classic detail of BFS.

**How to reason:** how often can the same number be added before it is taken out for the first time?

**What I say:** "If I mark it late, the same number can wait in the queue many times. The answer is still right, but the queue gets large. For n = 9,984 I counted up to 474,783 waiting entries instead of at most 7,306. If I mark it when I add it, each number is in the queue at most once."

**Nuance:** without any marks at all, the search becomes exponential in the level, although level 4 is the last one here.

#### You use `Math.sqrt` in the version with the theorems. Is that exact?

**What they are testing:** care with floating-point numbers.

**How to reason:** where could a rounding error change the result? Is there a check with whole numbers?

**What I say:** "I don't rely on it. I round the root to the nearest integer, and then I test `root * root == x` with integers. If x is a square, the root is an integer up to 100, and a `double` holds it exactly. If x isn't a square, no integer passes the test."

**Nuance:** for numbers near 10^18 a `double` can't hold every integer. Then I would also test `root - 1` and `root + 1`, and use `long` for the product.

## 10. Follow-up questions the interviewer might ask

**"Return the squares, not only their number."**
Store the best k for each x in a second array. Then walk back: note k², go to x − k², until 0. O(n · √n) time, O(n) space. The walk back has at most four steps.

**"The summands come from a given list instead of the squares."**
Replace the loop over k by a loop over the list. Now a solution may not exist, so unreachable numbers need a special value. That is [[cses-minimizing-coins|Minimizing Coins]]. O(n · m) time for m values, O(n) space.

**"How many ways are there to write n as a sum of squares?"**
Then each entry is a sum instead of a minimum. If the order of the summands counts, keep the loops as they are. If it doesn't, put the loop over the squares outside. O(n · √n) time, O(n) space.

**"Each square may be used only once."**
Then the numbers already used matter. Go through the squares one by one, and for each square go through the sums from large to small, so that it can't be used twice. O(n · √n) time, O(n) space. Some numbers, such as 2, have no solution then.

**"n is up to 10^12."**
A table is impossible. Use the version with the theorems, with `long`: about 10^6 rounds for the test with two squares. O(√n) time, O(1) space.

**"Cubes instead of squares."**
The table works with k · k · k, in O(n · n^(1/3)) time and O(n) space. The version with the theorems doesn't carry over, since it is about squares only.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Always taking the largest square.** n = 12 gives `4` instead of `3` (verified). For 13 the rule is right, so one lucky example proves nothing.
- **Thinking that a larger n needs more squares.** 7 needs four, 9 needs one.
- **Presenting the four-square theorem as something you derived.** Name it, say that you use it without proof, and offer the table as the version you can prove.

### Implementation mistakes

> [!MISTAKE] Writing `k * k < x` in the table
> Then a square is never used for itself. For x = 1 the loop does not run at all, and the entry stays 1 by luck, because of the start value. But for n = 4 the result is `4`, and n = 13 gives `4` instead of `2` (verified).

- **Starting `best` with 0.** The minimum is then always 0. Start with x, or with a large number.
- **`Integer.MAX_VALUE` as a stored value, plus 1.** That overflows to a negative number, which then wins every comparison. The start value x avoids the question.
- **In the BFS, adding 1 to `level` for each number instead of for each round.** n = 12 gives `8` instead of `3`, since 0 is found at the eighth number taken out (verified).
- **Testing the form 4^a · (8b + 7) without removing the factors 4.** n = 28 gives `3` instead of `4` (verified).

## 12. Pattern recognition

**The pattern:** fewest summands for a target, with a fixed set of values. One entry per number, and each entry is 1 plus the best of several smaller entries. See [[a11-1d-dp|1D Dynamic Programming]]. The same question can be read as a shortest route with steps of equal cost, which leads to BFS.

**Signals in the problem statement:**

- "The least number of" pieces that add up to a target.
- Each piece may be used again.
- The first greedy rule fails on a small example.
- The target is small enough for an array.

**Related problems in this list:**

- [[cses-minimizing-coins|Minimizing Coins]]: the same table with given coins.
- [[cses-removing-digits|Removing Digits]]: fewest steps to 0, where the greedy rule can be proved.
- [[nc-integer-break|Integer Break]]: also splits a number, for the largest product.
- [[nc-open-the-lock|Open the Lock]]: a shortest route over states with BFS.
- [[cses-dice-combinations|Dice Combinations]]: counts the ways instead of taking the best one.

**Takeaway:** if every step costs the same, "fewest pieces" and "shortest route" are the same question. A table and a BFS are two ways to answer it.

## 13. 60-second revision card

**Key insight:** some square k² is in the best sum. The rest n − k² needs a best sum too, and that is a smaller question.

**Invariant:** when x is worked out, `count` is final for all smaller numbers.

**Complexity:** O(n · √n) time, O(n) space. With two theorems: O(√n) time, O(1) space.

**Code skeleton:**

```java fragment="public int numSquares(int n)" title="Perfect Squares"
int[] count = new int[n + 1];
for (int x = 1; x <= n; x++) {
    count[x] = x;
    for (int k = 1; k * k <= x; k++) {
        count[x] = Math.min(count[x], count[x - k * k] + 1);
    }
}
return count[n];
```

**Main traps:**

- The largest square first is wrong for 12.
- Use `k * k <= x`, with the equal sign.
- Start with x, not with 0.
- In a BFS, mark numbers when you add them.

**What to say in one breath:** "One square k² is in the best sum, and the rest must be split as well as possible. So the fewest squares for x is one plus the best entry at x − k², and I fill that table from 1 to n. That's about two thirds of a million steps for 10,000. It's also a shortest route to 0, and by Lagrange's theorem the answer is never more than four."
