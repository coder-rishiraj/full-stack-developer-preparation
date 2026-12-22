---
problemId: cses-apple-division
title: Apple Division
source: cses
sourceUrl: https://cses.fi/problemset/task/1623
difficulty: easy
patterns: [introductory, backtracking, recursion, bit-manipulation, meet-in-the-middle]
relatedLessons: [a9-subsets, a1-recursion, a13-bitmasking, a11-knapsack]
companies: []
timeToSolve: 25
---

## 1. Problem restatement

You have n apples and know the weight of each one. Put every apple into one of two groups. The weights of the two groups should be as close to each other as possible. Print the smallest possible difference.

The groups do not need the same number of apples. Apples cannot be cut.

**Example 1**

- Input: `5`, then `3 2 7 4 1`
- Output: `1`
- Why: 2 + 3 + 4 = 9 and 1 + 7 = 8. The total is 17, an odd number, so a difference of 0 is impossible.

**Example 2** (an extra example)

- Input: `3`, then `100 10 5`
- Output: `85`
- Why: the best you can do is 100 against 10 + 5. One heavy apple can force a large difference.

**What the problem statement guarantees**

- 1 ≤ n ≤ 20.
- Each weight is an integer from 1 to 10^9.
- Time limit: 1 second. Memory limit: 512 MB.

## 2. Practice first: try it before reading on

If you have not solved this problem yet, stop here and try it. Everything below this section stays hidden until you ask for it.

**How to practise**

1. Set a timer for 25 minutes and talk out loud.
2. Solve `8 7 6 5 4` by hand. Write down how you decide where each apple goes.
3. Look at the limit for n again, and ask yourself why it is so small.
4. Write the program and test it with one apple, too.

> [!HINT] Hint 1: a small nudge
> How many ways are there to divide 3 apples into two groups? And 20 apples? Compare that number with what a computer can do in one second.

> [!HINT] Hint 2: the kind of tool you need
> Trying everything is fine here. Each apple has two options. If you know the weight of one group, you know the other one too, because the total is fixed.

> [!HINT] Hint 3: almost the whole plan
> Write a method that gets the index of the next apple and the weight of group 1 so far. It calls itself twice: once with the apple added to group 1, and once without. When no apple is left, the difference is |total − 2 · group 1|. Return the smaller of the two results.

**Check yourself before revealing the walkthrough**

- [ ] My answer for `8 7 6 5 4` is 0
- [ ] One apple of weight 10^9 gives 10^9
- [ ] I can say how large the total can get, and which type I need for it
- [ ] I can say how many times my method is called for n = 20

## 3. Interview script: understand the problem (≈2 min)

**Me:** I divide the apples into two groups and make the difference of the weights as small as possible. Must both groups have the same number of apples?

**Interviewer:** No. Only the weights count.

**Me:** Can a group be empty? With one apple I don't see another way.

**Interviewer:** Yes. For one apple, the answer is its weight.

**Me:** Do you want the groups, or only the difference?

**Interviewer:** Only the difference.

**Me:** My first thought is greedy: heaviest apple first, always into the lighter group. Let me test that before I trust it. `8 7 6 5 4`: 8 to the left, 7 to the right. The right is lighter, so it gets the 6: 13. The left gets the 5: 13. Then the 4 goes to either side: 17 against 13, a difference of 4.

**Interviewer:** Is that the best?

**Me:** The total is 30. Is there a group with 15? 8 + 7 = 15, and 6 + 5 + 4 = 15. So the answer is 0, and greedy is wrong. It separated the 8 and the 7 at the start and could never bring them together again. How many apples can there be?

**Interviewer:** At most 20.

**Me:** Then I can try all divisions. Each apple goes left or right: 2^20, about a million. That small limit suggests that trying everything is intended. And the weights?

**Interviewer:** Up to 10^9 each.

**Me:** So the total can be 2 · 10^10. That does not fit in an `int`. I'll use `long`.

### Given constraints

| Constraint | How it shapes the solution |
|---|---|
| 1 ≤ n ≤ 20 | 2^20 = 1,048,576 divisions. Trying all of them is possible. |
| 1 ≤ weight ≤ 10^9 | The total reaches 2 · 10^10, about nine times the largest `int`. All sums must be `long`. A table with one entry per possible weight is out of reach. |
| Weights are integers | No rounding. If the total is odd, the difference is odd too, so it is at least 1. |
| Time limit 1 s, memory limit 512 MB | About 10^8 simple steps as a rough guide. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| The groups may have different sizes, and one may be empty | Every way to put apples left or right is allowed. I need no extra check. |
| Only the difference is printed | I don't have to remember who went where. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| The two groups have no names | "A left, B right" and "B left, A right" are the same division. This can save half of the work. |

### Edge cases I will keep in mind

- One apple: the other group is empty.
- Two equal apples: the difference is 0.
- One apple that is heavier than all others together: `100 10 5`.
- The largest total: 20 apples of 10^9, and 19 of them, where the difference cannot be 0.

## 4. Think out loud: from first idea to best solution

> "Greedy failed on a small example, so I try all divisions. First with a counter whose bits say where each apple goes. That adds up the weights again for every division. A recursion carries the sum along and saves that work. Then I notice that every division is tried twice, with left and right exchanged, so I fix one apple. For 20 apples I'd stop there. For 40 apples I'd need one more idea: divide the apples into two halves and combine their sums."

### Approach 1: Try every division with a bitmask

#### What I say out loud

> "I number the divisions from 0 to 2^n − 1. Bit i of the number says whether apple i is in group 1. For each number I add up group 1. Group 2 is the total minus that. I keep the smallest difference. That's 2^20 times 20, about 21 million steps, which fits in a second."

#### Intuition

One apple has two options, two apples have 2 · 2, and so on. A number written with n binary digits holds one yes-or-no answer for each apple. Such a number is called a **bitmask**. (See [[a13-bitmasking|Bitmasking]].)

You do not need to add up both groups. If group 1 weighs g, then group 2 weighs `total − g`, and the difference is |g − (total − g)| = |total − 2g|.

#### Algorithm

1. Read the weights and compute `total`.
2. For each `mask` from 0 to 2^n − 1: add up the weights of the apples whose bit is 1.
3. Keep the smallest |total − 2 · group|.

#### Why it is correct

- **Every division is tried:** a division is fixed by the set of apples in group 1, and every set belongs to one mask.
- **Every result is possible:** each mask describes a real division. So the smallest value found can be reached, and nothing smaller exists.

#### Dry run

Weights `3 2 4`, total 9. Bit 0 (on the right) belongs to the 3.

| `mask` | Bits | Group 1 | Weight | Difference | Best |
|---|---|---|---|---|---|
| 0 | 000 | none | 0 | 9 | 9 |
| 1 | 001 | 3 | 3 | 3 | 3 |
| 2 | 010 | 2 | 2 | 5 | 3 |
| 3 | 011 | 3, 2 | 5 | 1 | 1 |
| 4 | 100 | 4 | 4 | 1 | 1 |
| 5 | 101 | 3, 4 | 7 | 5 | 1 |
| 6 | 110 | 2, 4 | 6 | 3 | 1 |
| 7 | 111 | 3, 2, 4 | 9 | 9 | 1 |

It prints `1`. Read the difference column from the top and from the bottom: 9, 3, 5, 1 both times. We will come back to that.

#### Java code

```java title="Approach 1: try every division with a bitmask"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.StringTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        int n = Integer.parseInt(in.readLine().trim());
        StringTokenizer st = new StringTokenizer(in.readLine());
        long[] p = new long[n];
        long total = 0;                          // up to 2 * 10^10: too large for int
        for (int i = 0; i < n; i++) {
            p[i] = Long.parseLong(st.nextToken());
            total += p[i];
        }
        long best = Long.MAX_VALUE;
        for (int mask = 0; mask < (1 << n); mask++) {
            long group = 0;                      // weight of the group described by mask
            for (int i = 0; i < n; i++) {
                if ((mask >> i & 1) == 1) {
                    group += p[i];
                }
            }
            best = Math.min(best, Math.abs(total - 2 * group));
        }
        System.out.println(best);
    }
}
```

#### Time complexity

**O(n · 2^n)**: 2^n masks with n checks each. For n = 20 that is 20,971,520 checks, a fraction of a second by the rough guide of 10^8 simple operations per second.

#### Space complexity

**O(n)** for the weights, and a few variables.

#### The bridge to the next approach

> "It would pass. But look at masks 6 and 7: both contain the 2 and the 4, and I add 2 + 4 again each time. For 20 apples, neighbouring masks often share almost all apples. If I decide the apples one after another and pass the current sum along, all divisions with the same beginning share the additions for it."

### Approach 2: Recursion with a running sum

#### What I say out loud

> "My method gets the index of the next apple and the weight of group 1 so far. It tries both options for this apple and returns the smaller difference. When all apples are placed, it computes the difference from the sum. Every call does a constant amount of work."

#### Intuition

This is [[a1-recursion|recursion]]: a method that settles one apple and calls itself for the rest. The calls form a tree. Each level of the tree decides one apple.

```text
group 1 so far:

start     3 in/out       2 in/out       4 in/out       difference

0         3              5              9              9
                                        5              1
                         3              7              5
                                        3              3
          0              2              6              3
                                        2              5
                         0              4              1
                                        0              9
```

Read it from left to right. The upper of two entries has the apple in group 1. The sum 5 in the first block is computed once and used by both entries to its right.

Nothing has to be undone here. The sum is a number that each call gets as its own copy. This differs from [[nc-subsets|Subsets]], where all calls share one list.

#### Algorithm

1. `split(i, group)`: if i = n, return |total − 2 · group|.
2. Otherwise return the smaller of `split(i + 1, group + p[i])` and `split(i + 1, group)`.
3. The answer is `split(0, 0)`.

#### Why it is correct

**Invariant:** in `split(i, group)`, the first i apples are placed, and `group` is the weight of those in group 1.

- At the end, i = n, so `group` is the weight of a complete group 1, and the difference is right.
- Before that, apple i is in group 1 or it is not. The best result for these beginnings is the better one of the two options. So each call returns the smallest difference that can still be reached.

#### Dry run

Weights `3 2 4`, total 9. These are the calls with apple 0 in group 1, in the order in which they return.

| Call | What it does | Returns |
|---|---|---|
| `split(3, 9)` | all placed: 9 against 0 | 9 |
| `split(3, 5)` | all placed: 5 against 4 | 1 |
| `split(2, 5)` | smaller of 9 and 1 | 1 |
| `split(3, 7)` | all placed: 7 against 2 | 5 |
| `split(3, 3)` | all placed: 3 against 6 | 3 |
| `split(2, 3)` | smaller of 5 and 3 | 3 |
| `split(1, 3)` | smaller of 1 and 3 | 1 |

The other half, `split(1, 0)`, also returns 1. So `split(0, 0)` returns 1.

#### Java code

```java title="Approach 2: recursion with a running sum"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.StringTokenizer;

public class Main {
    static long[] p;
    static long total;

    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        int n = Integer.parseInt(in.readLine().trim());
        StringTokenizer st = new StringTokenizer(in.readLine());
        p = new long[n];
        total = 0;
        for (int i = 0; i < n; i++) {
            p[i] = Long.parseLong(st.nextToken());
            total += p[i];
        }
        System.out.println(split(0, 0));
    }

    /** Apples 0..i-1 are placed, and "group" is the weight of group 1. Returns the smallest difference. */
    static long split(int i, long group) {
        if (i == p.length) {
            return Math.abs(total - 2 * group);  // group 2 weighs total - group
        }
        return Math.min(split(i + 1, group + p[i]),    // apple i into group 1
                split(i + 1, group));                  // apple i into group 2
    }
}
```

#### Time complexity

**O(2^n)**. The tree has 1 + 2 + 4 + … + 2^n = 2^(n+1) − 1 calls with constant work each: 2,097,151 calls for n = 20. That is a tenth of the steps of Approach 1.

#### Space complexity

**O(n)**: the weights, and at most n + 1 calls that wait at the same time, 21 for n = 20.

#### The bridge to the next approach

> "The two halves of the tree returned the same result, 1. That's no accident. In Approach 1, the differences read the same from the top and from the bottom. If I exchange the two groups, the difference stays the same. So every division is counted twice, and I only need one of each pair. How do I keep one? I decide that apple 0 is always in group 1."

### Approach 3: Fix the first apple (recommended)

#### What I say out loud

> "The groups have no names. So I may call the group that contains apple 0 'group 1'. Then I start the recursion at apple 1, with the weight of apple 0 already in the sum. That halves the work and changes one line."

#### Intuition

Take any division. If apple 0 is in group 2, exchange the names of the groups. The weights and the difference stay the same. So every possible difference shows up among the divisions with apple 0 in group 1.

This kind of argument is called **symmetry**: some solutions are mirror images of each other, and one of each pair is enough.

```mermaid title="The calls for 3 2 4 with apple 0 fixed"
flowchart TD
    A["group 1: 3"] -->|"2 in"| B["5"]
    A -->|"2 out"| C["3"]
    B -->|"4 in"| D["9: difference 9"]
    B -->|"4 out"| E["5: difference 1"]
    C -->|"4 in"| F["7: difference 5"]
    C -->|"4 out"| G["3: difference 3"]
```

7 calls and not 15. The four differences 9, 1, 5, 3 are the same four values that the other half of the tree would give.

#### Algorithm

1. Read the weights and compute `total`.
2. Print `split(1, p[0])`, with `split` as in Approach 2.

#### Why it is correct

- **Nothing is lost:** for each division with apple 0 in group 2 there is the mirrored one with the same difference, and that one is tried.
- **The rest** is the argument of Approach 2: each call returns the smallest difference that its beginning allows.
- **One apple:** `split(1, p[0])` has i = n at once and returns |p[0] − 2 · p[0]| = p[0]. That is right, because group 2 is empty.

**The 20-second version to say to the interviewer:**

> "Every apple goes into group 1 or not. I try both, and carry the weight of group 1 along. At the end the difference is the absolute value of total minus twice that weight. Exchanging the groups changes nothing, so the first apple is fixed in group 1. That gives 2^19 divisions for 20 apples, about a million calls, and the stack is only 20 deep."

#### Dry run

Weights `3 2 4`, total 9.

| Call | What it does | Returns |
|---|---|---|
| `split(3, 9)` | all placed: 9 against 0 | 9 |
| `split(3, 5)` | all placed: 5 against 4 | 1 |
| `split(2, 5)` | smaller of 9 and 1 | 1 |
| `split(3, 7)` | all placed: 7 against 2 | 5 |
| `split(3, 3)` | all placed: 3 against 6 | 3 |
| `split(2, 3)` | smaller of 5 and 3 | 3 |
| `split(1, 3)` | the first call: smaller of 1 and 3 | 1 |

It prints `1`.

#### Java code

```java title="Approach 3: fix the first apple (recommended)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.StringTokenizer;

public class Main {
    static long[] p;
    static long total;

    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        int n = Integer.parseInt(in.readLine().trim());
        StringTokenizer st = new StringTokenizer(in.readLine());
        p = new long[n];
        total = 0;                               // up to 2 * 10^10: too large for int
        for (int i = 0; i < n; i++) {
            p[i] = Long.parseLong(st.nextToken());
            total += p[i];
        }
        System.out.println(split(1, p[0]));      // apple 0 is in group 1, always
    }

    /** Apples 0..i-1 are placed, and "group" is the weight of group 1. Returns the smallest difference. */
    static long split(int i, long group) {
        if (i == p.length) {
            return Math.abs(total - 2 * group);  // group 2 weighs total - group
        }
        return Math.min(split(i + 1, group + p[i]),    // apple i into group 1
                split(i + 1, group));                  // apple i into group 2
    }
}
```

#### Time complexity

**O(2^n)**: 2^n − 1 calls, 1,048,575 for n = 20. Half of Approach 2, with the same order of growth. By the rough guide of 10^8 simple operations per second, that is about a hundredth of a second.

#### Space complexity

**O(n)**: the weights and at most n nested calls, 20 for n = 20.

#### The bridge to the next approach

> "For n = 20 I'm done. But each new apple doubles the work. With 40 apples it would be about 10^12 calls. What could I do then? The last ten apples go through the same 1024 combinations for every choice of the first ones. I could compute those 1024 sums once, sort them, and then look up the best partner for each sum of the first half."

### Approach 4: Divide the apples into two halves and combine

#### What I say out loud

> "I list all possible sums of the first half, and all of the second half: 1024 each. Group 1 takes one sum from each list. I want the two together to be as close to half of the total as possible. With both lists sorted, two pointers find that in one pass. For n = 20 this is not needed, but it also works for n = 40."

#### Intuition

This idea is called **meet in the middle**: solve two halves separately, then combine them. The page [[cses-meet-in-the-middle|Meet in the Middle]] explains it in detail.

For `3 2 4`, the halves are `3` and `2 4`. Group 1 should weigh about 4.5.

```text
sums of the first half  (3)       0   3               a goes to the right
sums of the second half (2, 4)    0   2   4   6       b goes to the left

a = 0:   0 + 6 = 6  too heavy,  0 + 4 = 4  not too heavy: stop here
a = 3:   3 + 4 = 7  too heavy,  3 + 2 = 5  too heavy,  3 + 0 = 3
```

When a grows, the partner b can only shrink. So neither pointer ever goes back.

#### Algorithm

1. Compute all subset sums of the first n/2 apples, and all of the others. Sort both lists.
2. Let j point to the largest sum of the second list.
3. For each `a` of the first list, from small to large:
   - while j > 0 and `a + right[j]` is more than half of the total: note the difference and move j down;
   - note the difference for the current j.
4. Print the smallest difference.

#### Why it is correct

- **Every division** gives group 1 one sum from each half. So the best division is a pair (a, b).
- **A partner that was passed is not needed again.** If a + b is already more than half of the total, then a larger a with the same b is even farther above. That pair is worse than the one noted.
- **Smaller partners are not needed for this a.** Once a + b is at most half of the total, a smaller b moves farther away from it.

So every pair that is not looked at is no better than one that is.

#### Dry run

Weights `3 2 4`, total 9. `left = [0, 3]`, `right = [0, 2, 4, 6]`.

| a | `right[j]` | Group 1 | Difference | Best | Next |
|---|---|---|---|---|---|
| 0 | 6 | 6 | 3 | 3 | too heavy: j down |
| 0 | 4 | 4 | 1 | 1 | not too heavy: next a |
| 3 | 4 | 7 | 5 | 1 | too heavy: j down |
| 3 | 2 | 5 | 1 | 1 | too heavy: j down |
| 3 | 0 | 3 | 3 | 1 | j is 0: next a |

5 of the 8 pairs were looked at.

#### Java code

```java title="Approach 4: divide the apples into two halves and combine"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.Arrays;
import java.util.StringTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        int n = Integer.parseInt(in.readLine().trim());
        StringTokenizer st = new StringTokenizer(in.readLine());
        long[] p = new long[n];
        long total = 0;
        for (int i = 0; i < n; i++) {
            p[i] = Long.parseLong(st.nextToken());
            total += p[i];
        }
        long[] left = sums(p, 0, n / 2);         // group 1's weight from the first half
        long[] right = sums(p, n / 2, n);        // group 1's weight from the second half
        Arrays.sort(left);
        Arrays.sort(right);
        long best = Long.MAX_VALUE;
        int j = right.length - 1;
        for (long a : left) {                    // a grows, so the partner we want shrinks
            while (j > 0 && 2 * (a + right[j]) > total) {
                best = Math.min(best, 2 * (a + right[j]) - total);
                j--;
            }
            best = Math.min(best, Math.abs(total - 2 * (a + right[j])));
        }
        System.out.println(best);
    }

    /** The sums of all subsets of p[from..to-1]. */
    static long[] sums(long[] p, int from, int to) {
        long[] s = new long[1 << (to - from)];   // s[0] = 0: the empty subset
        int size = 1;
        for (int i = from; i < to; i++) {
            for (int k = 0; k < size; k++) {
                s[size + k] = s[k] + p[i];
            }
            size *= 2;
        }
        return s;
    }
}
```

`sums` builds the list the way you would by hand: start with 0, and for each apple write down the old sums again with its weight added.

#### Time complexity

**O(n · 2^(n/2))**: each half has at most 2^⌈n/2⌉ sums. Sorting a list of that length costs its length times about n/2. The pass moves each pointer only forward. For n = 20 there are 1024 sums per half and at most 2047 steps in the pass. For n = 40 it would be about a million sums per half.

#### Space complexity

**O(2^(n/2))** for the two lists: 2048 numbers for n = 20.

## 5. Comparison table

n = number of apples. Nothing depends on chance.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Try every division with a bitmask | O(n · 2^n) | O(n · 2^n) | O(n) |
| 2. Recursion with a running sum | O(2^n) | O(2^n) | O(n) |
| 3. Fix the first apple | O(2^n), half of it | O(2^n), half of it | O(n) |
| 4. Two halves | O(n · 2^(n/2)) | O(n · 2^(n/2)) | O(2^(n/2)) |

For n = 20: 20,971,520 checks, 2,097,151 calls, 1,048,575 calls, and two sorted lists of 1024 sums.

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Try every division with a bitmask | Two loops, no recursion | Adds up each group from zero | If you prefer loops; it is fast enough here |
| 2. Recursion with a running sum | Short, constant work per call | Tries each division twice | As the step before Approach 3 |
| 3. Fix the first apple | Half the work for one changed line | You must explain why it is allowed | The answer for n ≤ 20 |
| 4. Two halves | Works up to about n = 40 | More code, more memory, more places for mistakes | If n is larger than about 28 |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 3. Say Approach 1 or 2 first, then mention the symmetry.

**Is it optimal?** No. Approach 4 does much less work. But for n ≤ 20 the difference is between a hundredth of a second and even less, and Approach 3 has about ten lines that matter. No method is known that is fast for every n and every weight: the question whether two groups can weigh exactly the same is a famous hard problem (the **partition problem**, which is NP-complete).

**When another one is better:** for n around 40, Approach 4. If the weights are small numbers, a table over all possible sums works for many more apples. The follow-ups show it.

**When to stop:** after the symmetry. Then explain Approach 4 in two sentences, and code it only if the interviewer raises the limit.

## 7. Interview script: code it and test it

### What I say while coding

> "I read the weights into a `long` array and add up the total. `long`, because 20 times 10^9 is too large for an `int`."

> "`split` gets the next apple and the weight of group 1. If there's no apple left, it returns the absolute value of total minus two times group."

> "Otherwise it returns the smaller result of the two calls: with this apple and without it."

> "The first call is `split(1, p[0])`: apple 0 is already in group 1. So I start at index 1. Starting at 0 would count apple 0 twice."

### Testing out loud

**Normal case:** `3 2 7 4 1`, total 17. One of the ends is 3 + 2 + 4 = 9 against 8, a difference of 1. The total is odd, so 0 is impossible. It prints `1`. Correct.

**The case that breaks greedy:** `8 7 6 5 4`, total 30. The path "7 in, 6 out, 5 out, 4 out" ends with group 1 = 15. It prints `0`. Correct.

**One apple:** `1000000000`. The first call is `split(1, 10^9)`, and 1 = n. It returns |10^9 − 2 · 10^9| = 10^9. Correct.

**Two equal apples:** `7 7`, total 14. `split(1, 7)` compares group 1 = 14 (difference 14) with group 1 = 7 (difference 0). It prints `0`. Correct.

**One heavy apple:** `100 10 5`, total 115. The best end is group 1 = 100 against 15. It prints `85`. Correct.

**Largest total:** 20 apples of 10^9. Ten on each side: `0`. With 19 apples, nine against ten: `1000000000`. The sums go up to 2 · 10^10 and fit easily in a `long`. Correct.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 2 min | Empty group, group sizes, only the difference |
| Test greedy | 3 min | Find a counterexample and let the idea go |
| Count the divisions | 1–2 min | 2^20 is about a million |
| Explain the recursion | 3 min | State: next apple and weight of group 1 |
| Code | 5 min | Input, `split`, first call |
| Trace | 4 min | Three apples, one apple |
| Follow-ups | the rest, about 25 min | n = 40, small weights, printing the groups |

**Where the time should go:** in the first five minutes, show that you test a greedy idea before you trust it. The code itself is short. After that, the interviewer will probably raise n.

**If you get stuck:**

1. Write down all divisions of three apples. You will notice that you decide apple by apple.
2. If you hold on to a greedy rule, try to break it with five numbers. If you can't prove a rule, don't use it.
3. If the two sums confuse you, keep only one. The other is the total minus that one.
4. If recursion doesn't come to you, write the bitmask loops. They pass.

## 9. Interviewer challenges

### About correctness

#### Why doesn't greedy work? Heaviest first, into the lighter group, sounds reasonable.

**What they are testing:** whether you check an idea or defend it.

**How to reason:** find a case where the two heaviest apples belong together. Greedy always separates them.

**What I say:** "It fails for 8, 7, 6, 5, 4. Greedy puts 8 and 7 on different sides and ends with 17 against 13. The best is 8 + 7 against 6 + 5 + 4, with a difference of 0. A greedy step can't be taken back, and here the right first step depends on all the other weights."

**Nuance:** greedy gives the right answer, 1, for the example in the statement. So passing the example proves nothing. As a quick estimate for thousands of apples, it is still useful.

#### Why may you put the first apple into group 1?

**What they are testing:** whether your shortcut has a reason.

**How to reason:** take a division that you don't try, and find one that you do try with the same difference.

**What I say:** "If the best division has apple 0 in group 2, I exchange the two groups. The difference is the same, and now apple 0 is in group 1. So the best value is always among the ones I try."

**Nuance:** this works because the groups follow the same rules. If the groups were different, for example if group 1 could hold only 10 kilos, the exchange would not be allowed.

### About complexity

#### Isn't this the knapsack problem? Why no dynamic programming?

**What they are testing:** whether you choose a technique by looking at the limits.

**How to reason:** a table over sums needs one entry for each possible weight. Compute its size.

**What I say:** "I could keep a table that says for every weight up to half of the total whether a group can reach it. But half of the total is up to 10^10. Even with one bit per entry that's over a gigabyte, and I'd go through it once for each apple. There are only about a million divisions, so trying them is far cheaper."

**Nuance:** with weights up to 1000, the opposite is true. Half of the total is then at most 10,000 for 20 apples, and the table is tiny. (See [[a11-knapsack|Knapsack]].)

#### Can you cut branches to make it faster?

**What they are testing:** whether you know what pruning can and cannot promise.

**How to reason:** when is it certain that a branch can't improve the best result?

**What I say:** "If group 1 already weighs at least half of the total, adding more apples only makes it worse. So I can note the difference and stop there. If I ever find a difference of 0, I can stop altogether. That helps on many inputs, but the worst case is still exponential."

**Nuance:** for n = 20 it isn't worth extra code. Say it, and leave it out.

## 10. Follow-up questions the interviewer might ask

**"What if there are 40 apples?"**
Use Approach 4. Each half has 2^20 sums, about a million. Sorting and one pass with two pointers take O(n · 2^(n/2)) time and O(2^(n/2)) memory.

**"Print the two groups."**
Remember the mask of the best division: in Approach 1 it is the loop variable, in the recursion pass it along as one more `int`. At the end, read the groups off its bits. Still O(2^n) time and O(n) memory.

**"The weights are small, but there are many apples."**
Let S be the total. Keep a boolean table of all reachable weights up to S/2, and update it for each apple. Then take the largest reachable weight. O(n · S) time, O(S) memory. This is [[nc-last-stone-weight-ii|Last Stone Weight II]] and [[nc-partition-equal-subset-sum|Partition Equal Subset Sum]].

**"Both groups must have the same number of apples."**
Count the apples in group 1 as a second value in the recursion. Accept an end only if the count is n/2, and stop a branch when the count is too large. O(2^n) time, O(n) memory.

**"Three groups, and the heaviest should be as light as possible."**
Each apple has three options, so there are 3^n divisions: about 3.5 · 10^9 for n = 20. Fix the first apple in group 1. Also stop a branch when one group is already as heavy as the best result so far. The worst case stays O(3^n), with O(n) memory. [[nc-matchsticks-to-square|Matchsticks to Square]] works with four groups in this way.

**"Can you do it in O(2^n) without recursion?"**
Go through the masks in the order of a [[cses-gray-code|Gray code]]. Neighbouring masks differ in one apple, so one addition or subtraction updates the sum. O(2^n) time, O(1) memory besides the weights.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Trusting a greedy rule because the example passes.** Heaviest first into the lighter group gives 1 for the example, which is right, and 4 for `8 7 6 5 4`, where 0 is possible.
- **Being afraid of 2^n.** For n ≤ 20 it is about a million. The small limit is there for that reason.
- **Reaching for a table over all sums.** The sums go up to 2 · 10^10.
- **Assuming that both groups need an apple.** With n = 1, one group is empty.

### Implementation mistakes

Every result below comes from running the mistake.

> [!MISTAKE] `int` for the total
> For three apples of 10^9, a program with `int total` and `long` everywhere else prints `3294967296`, more than all apples weigh together. The right answer is 1000000000.

> [!MISTAKE] Using `int` everywhere
> Three apples of 10^9 give the right answer, by luck: the overflows cancel out. Five of them give `705032704` where the answer is 1000000000. So test with more than three large apples.

> [!MISTAKE] Counting apple 0 twice
> With `split(0, p[0])`, the weights `1 3` give 0, because a group 1 of 1 + 1 = 2 seems possible. The right answer is 2. The example from the statement still gives 1.

- **Leaving out `Math.abs`:** then the smallest value is the most negative one. The example gives `-17`.
- **Returning |total − group|:** that is the weight of group 2, not the difference. The example gives `0`.

## 12. Pattern recognition

**The pattern:** try every subset, and carry the part you need (here a sum) along the recursion.

**Signals in the problem statement:**

- "Divide into two groups" or "choose some of them", with a smallest or largest result.
- n is at most about 20.
- The numbers are too large for a table over sums.
- A greedy rule has a small counterexample.

**Related problems in this list:**

- [[nc-subsets|Subsets]]: the same take-or-skip tree, but every subset is stored.
- [[cses-meet-in-the-middle|Meet in the Middle]]: the step from n = 20 to n = 40.
- [[nc-partition-equal-subset-sum|Partition Equal Subset Sum]]: the same question with small weights, solved with a table.
- [[nc-partition-to-k-equal-sum-subsets|Partition to K Equal Sum Subsets]]: more than two groups, where cutting branches matters.

**Takeaway:** read the limits before you search for a clever rule. With n ≤ 20, trying all subsets is the intended solution. If two groups can be exchanged, fix one element.

## 13. 60-second revision card

**Key insight:** each apple is in group 1 or not, and the weight of group 1 decides the difference: |total − 2 · group|.

**Invariant:** in `split(i, group)`, the first i apples are placed, and `group` is the weight of those in group 1.

**Complexity:** O(2^n) time, about a million calls for n = 20. O(n) memory.

**Code skeleton:**

```java title="Apple Division: in or out, with the first apple fixed"
import java.util.Scanner;

public class Main {
    static long[] p;
    static long total;

    public static void main(String[] args) {
        Scanner in = new Scanner(System.in);
        p = new long[in.nextInt()];
        total = 0;
        for (int i = 0; i < p.length; i++) total += p[i] = in.nextLong();
        System.out.println(split(1, p[0]));
    }

    static long split(int i, long group) {
        if (i == p.length) return Math.abs(total - 2 * group);
        return Math.min(split(i + 1, group + p[i]), split(i + 1, group));
    }
}
```

**Main traps:**

- `long` for the total and the sums.
- Start at index 1 if apple 0 is already in the sum.
- Greedy fails for `8 7 6 5 4`.
- With one apple, the answer is its weight.

**What to say in one breath:** "With at most 20 apples I try every division. The recursion decides one apple at a time and carries the weight of group 1. At the end the difference is the absolute value of total minus twice that. The groups can be exchanged, so I fix the first apple and save half. That's about a million calls. For 40 apples I would split them into two halves and combine the sorted sums."
