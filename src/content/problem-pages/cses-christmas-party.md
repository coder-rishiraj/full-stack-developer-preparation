---
problemId: cses-christmas-party
title: Christmas Party
source: cses
sourceUrl: https://cses.fi/problemset/task/1717
difficulty: medium
patterns: [mathematics, combinatorics, dynamic-programming, inclusion-exclusion]
relatedLessons: [a9-permutations, a11-1d-dp, a11-bitmask-dp, a1-time-complexity]
companies: []
timeToSolve: 30
---

## 1. Problem restatement

There are n children at a party. Each child has brought one gift. The gifts are handed out again, one per child, and nobody may get the gift that they brought. In how many ways can this be done? Print the number modulo 10^9 + 7, so the remainder after dividing by 10^9 + 7.

**Example 1** (the CSES example)

```text
Input     Output
4         9
```

I write a way as a row: the gift of child 1, the gift of child 2, and so on. The nine ways are 2143, 2341, 2413, 3142, 3412, 3421, 4123, 4312 and 4321.

**Example 2** (an extra example)

```text
Input     Output
3         2
```

The two ways are 231 and 312.

**Example 3** (an extra example)

```text
Input     Output
1         0
```

One child alone would have to take their own gift. That is not allowed, so there is no way.

**What the problem statement guarantees**

- 1 ≤ n ≤ 10^6.
- Everybody gets a gift that was brought by someone else.
- Time limit: 1 second (memory limit 512 MB).

## 2. Practice first: try it before reading on

If you have not solved this yet, stop here and try. The final program is a loop of a few lines. All the work is in finding the right question to ask.

**How to practise**

1. Set a timer for 30 minutes and talk out loud.
2. Write down all ways for n = 2, 3 and 4.
3. Find a slow solution that surely works, and count its steps.
4. Try to get the answer for n = 4 from the answers for smaller parties.
5. Test your rule with n = 5. The answer is 44.

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> Look at one child, the last one. By symmetry, it doesn't matter whose gift they take. So count the ways for one choice and multiply.

> [!HINT] Hint 2: the kind of tool you need
> Say the last child takes the gift of child i. Now there are two cases. Child i takes the gift of the last child, or not. Each case is the same party with fewer children.

> [!HINT] Hint 3: almost the whole plan
> Let D(n) be the answer. In the first case both children are done, and D(n − 2) ways are left. In the second case, treat the gift of the last child as if it were child i's own gift. Then D(n − 1) ways are left. So D(n) = (n − 1) · (D(n − 1) + D(n − 2)), with D(0) = 1 and D(1) = 0. Two variables are enough.

**Check yourself before revealing the walkthrough**

- [ ] n = 1 gives 0
- [ ] n = 4 gives 9 and n = 5 gives 44
- [ ] n = 13 gives 290792918
- [ ] I can explain every step of my rule with n = 4
- [ ] My solution needs only a few steps per child

## 3. Interview script: understand the problem (≈3 min)

**Me:** Every child gets exactly one gift, and every gift is given to somebody. Is that right?

**Interviewer:** Yes, n gifts for n children.

**Me:** So a way is an order of the numbers 1 to n: at place i stands the gift that child i gets. And the rule is that the number i is never at place i.

**Interviewer:** Exactly.

**Me:** May two children swap their gifts? Then both get something from someone else.

**Interviewer:** Sure, that's allowed.

**Me:** Small cases, then. With one child there's no way. With two, they have to swap: one way. With three: child 1 takes gift 2 or gift 3. If it's gift 2, then child 3 can't take 3, so they take 1, and child 2 takes 3. That's 231. The other one is 312. So two ways.

**Interviewer:** Can you guess the number for four?

**Me:** Not from 0, 1, 2. I'd say each of the four children has three gifts to choose from. But 3 · 3 · 3 · 3 = 81 allows the same gift twice. And 3 · 2 · 1 · … doesn't work either. How many choices a child has depends on whether their own gift is already gone. That's the difficulty here.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| n ≤ 10^6 | A loop with a few steps per child is fine. n² steps are not. |
| n ≥ 1 | n = 1 is legal, and the answer is 0. |
| Nobody gets their own gift | The number of choices of a child depends on earlier choices. |
| Answer modulo 10^9 + 7 | A remainder in each step. |
| Time limit 1 s | About 10^8 simple steps by a rough rule. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| Each child gets exactly one gift | A way is an order of the numbers 1 to n. |
| Two children may swap | Swaps are one of the two cases later. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| The gifts are all different | The example with 9 ways for 4 children fits only then. |
| There is one number per run | I don't need to store all answers. |

### Edge cases I will keep in mind

- n = 1: no way.
- n = 2: only the swap.
- n = 3: the first case without a swap.
- n = 13: the first answer above 10^9 + 7.
- n = 10^6.

## 4. Think out loud: from first idea to best solution

> "I can try all orders, but n! is far too much. If I hand out gifts child by child, I only need to know which gifts are gone. That's 2^n sets, still too many. Then I notice that the names of the children don't matter. If the last child takes gift i, only child i becomes special. This gives a rule with two smaller parties."

### Approach 1: Try all orders (too slow)

#### What I say out loud

> "I go from child to child. Each one tries every gift that is still there and isn't their own. If I reach the end, I've found one way."

#### Intuition

It is the search for all permutations, as in the lesson [[a9-permutations|Permutations]], with one more condition.

```mermaid title="All 8 calls for n = 3: the text is the row so far"
flowchart TD
    R["nobody has a gift"] -->|"child 1 takes 2"| A["2"]
    R -->|"child 1 takes 3"| B["3"]
    A -->|"child 2 takes 1"| A1["21"]
    A -->|"child 2 takes 3"| A3["23"]
    B -->|"child 2 takes 1"| B1["31"]
    A1 --> X["only gift 3 is left: dead end"]
    A3 -->|"child 3 takes 1"| OK1["231: one way"]
    B1 -->|"child 3 takes 2"| OK2["312: one way"]
```

Notice the difference on the second level. After `2`, child 2 has two choices, since their own gift is gone. After `3`, child 2 has only one choice, because gift 2 is still there and forbidden. That is why no product of numbers of choices gives the answer. The box "dead end" is not a call of its own.

#### Algorithm

1. `assign(child, taken)`: if all children have a gift, return 1.
2. Otherwise, for each gift that is not taken and not the child's own: mark it, add the result for the next child, and unmark it.

#### Why it is correct

Every allowed row is one path through the choices, and each path that reaches the end is an allowed row. Two paths differ at some child, so their rows are different.

#### Dry run

n = 4. The program finds the ways in this order:

| Child 1 takes | Complete rows | Ways so far |
|---|---|---|
| 2 | 2143, 2341, 2413 | 3 |
| 3 | 3142, 3412, 3421 | 6 |
| 4 | 4123, 4312, 4321 | 9 |

It makes 31 calls and prints 9.

#### Java code

```java title="Approach 1: try all orders (only for small n)"
import java.util.Scanner;

public class Main {
    static final long MOD = 1_000_000_007;

    public static void main(String[] args) {
        Scanner in = new Scanner(System.in);                // one short line, so Scanner is fast enough
        int n = in.nextInt();
        System.out.println(assign(1, new boolean[n + 1]) % MOD);
    }

    /** Number of ways to give the children child..n a gift that is not taken and not their own. */
    static long assign(int child, boolean[] taken) {
        if (child == taken.length) {
            return 1;                                       // everybody has a gift
        }
        long ways = 0;
        for (int gift = 1; gift < taken.length; gift++) {
            if (gift == child || taken[gift]) continue;
            taken[gift] = true;
            ways += assign(child + 1, taken);
            taken[gift] = false;                            // put it back
        }
        return ways;
    }
}
```

#### Time complexity

**O(n · n!)** as an upper bound. Each call stands for the beginning of an order. There are n! / k! beginnings that leave k gifts, and all of these together are fewer than 2.72 · n!. Each call tries n gifts. For n = 10 there are 1,334,961 ways, and I counted 4,012,711 calls. For n = 11 there were 43,733,976 calls, about eleven times as many.

#### Space complexity

**O(n)** for the array and the recursion.

#### The bridge to the next approach

> "After `34…` and after `43…`, the same gifts are left for children 3 and 4. So the search does the same work twice. When some children are served, the rest of the search depends only on *which* gifts are gone, not on who has them. So I can store one number per set of gifts."

### Approach 2: One number per set of gifts (too slow)

#### What I say out loud

> "The children come one after the other. `ways[set]` is the number of ways in which the first children took exactly the gifts of this set. The size of the set tells me whose turn it is. This child adds one gift that isn't in the set and isn't their own."

#### Intuition

This is a dynamic program over sets, as in the lesson [[a11-bitmask-dp|Bitmask DP]]. A set is stored in the bits of an `int`: bit 0 for gift 1, bit 1 for gift 2, and so on. `1 << gift` is a number in which only this bit is 1. `set & (1 << gift)` is 0 if the gift is still there, and `set | (1 << gift)` adds it.

```text
set {1, 2, 3} for n = 4: the first three children took these gifts

from {1, 2}  child 3 can't take gift 3          forbidden
from {1, 3}  child 3 takes gift 2               ways 1
from {2, 3}  child 3 takes gift 1               ways 1
                                                sum  2
```

Notice that the last gift can be any gift of the set, except the child's own.

#### Algorithm

1. `ways[0] = 1`: nobody was served, one way.
2. Go through all sets in increasing order. `child` is the number of gifts in the set, counted from 0. This child is next.
3. For each gift that is not in the set and not the child's own: add `ways[set]` to `ways[set + gift]`.
4. Print the number for the full set.

#### Why it is correct

**Invariant:** when the loop comes to a set, `ways[set]` is complete. Every way to get this set comes from a set with one gift less. As a number, that set is smaller, so it was handled before. Different last gifts mean different ways, so nothing is counted twice.

#### Dry run

n = 4. The sets are grouped by size here. The program goes through them in the order of their numbers.

| Children served | `ways` for each set of gifts |
|---|---|
| 0 | { }: 1 |
| 1 | {1}: 0, {2}: 1, {3}: 1, {4}: 1 |
| 2 | {1,2}: 1, {1,3}: 1, {2,3}: 1, {1,4}: 1, {2,4}: 1, {3,4}: 2 |
| 3 | {1,2,3}: 2, {1,2,4}: 3, {1,3,4}: 3, {2,3,4}: 3 |
| 4 | {1,2,3,4}: **9** |

For example, {3,4} has 2 ways: child 1 takes 3 and child 2 takes 4, or the other way round. The set {1} has 0 ways, since child 1 can't take gift 1. The last step adds 3 + 3 + 3 = 9: child 4 comes from the sets without gift 1, 2 or 3. The set {1,2,3} doesn't count, because then only gift 4 would be left.

#### Java code

```java title="Approach 2: one number per set of gifts (only for small n)"
import java.util.Scanner;

public class Main {
    static final long MOD = 1_000_000_007;

    public static void main(String[] args) {
        Scanner in = new Scanner(System.in);                // one short line, so Scanner is fast enough
        System.out.println(overSets(in.nextInt()));
    }

    /** ways[set] = number of ways in which the first children took exactly the gifts of this set. */
    static long overSets(int n) {
        long[] ways = new long[1 << n];                     // bit g of set: gift g is taken (from 0)
        ways[0] = 1;
        for (int set = 0; set < 1 << n; set++) {
            int child = Integer.bitCount(set);              // so many children are served; this one is next
            for (int gift = 0; gift < n; gift++) {
                if (gift == child || (set & (1 << gift)) != 0) continue;
                int larger = set | (1 << gift);
                ways[larger] = (ways[larger] + ways[set]) % MOD;
            }
        }
        return ways[(1 << n) - 1];
    }
}
```

#### Time complexity

**O(n · 2^n).** There are 2^n sets, and each one tries n gifts. For n = 20 that's about 2 · 10^7 steps. For n = 30 it's 3 · 10^10, which is minutes by a rough 10^8 steps per second.

#### Space complexity

**O(2^n)**: for n = 20, about 8 MB. For n = 30 it would be 8 GB.

#### The bridge to the next approach

> "A set keeps too many details. All children are treated by the same rule, so the names shouldn't matter. Let me look at the nine ways for n = 4 and sort them by the gift that child 4 gets."

```text
child 4 gets gift 1      4321    2341  3421
child 4 gets gift 2      3412    3142  4312
child 4 gets gift 3      2143    2413  4123
                         ^^^^    ^^^^^^^^^^
                         swap    no swap
```

> "Each line has three ways, so I only need to understand one line. And in each line there is one way in which child 4 and the other child swapped. If I can count both groups with smaller parties, I have a rule."

### Approach 3: A rule with two smaller parties (recommended)

#### What I say out loud

> "The last child takes the gift of some child i. There are n − 1 possibilities for i. If child i takes the last child's gift, these two are finished, and n − 2 children play the same game. If not, I pretend that the last child's gift belongs to child i. Then n − 1 children play the same game."

#### Intuition

An order in which nothing is at its own place is called a **derangement**. D(n) is the number of derangements of n things.

**Case 1, a swap.** Child 4 takes gift 1, and child 1 takes gift 4. Children 2 and 3 remain, with the gifts 2 and 3. That's a normal party with 2 children.

**Case 2, no swap.** Child 4 takes gift 1, and child 1 does *not* take gift 4. The children 1, 2, 3 remain, with the gifts 2, 3 and 4. Each of them has exactly one forbidden gift:

```text
child                 1     2     3
forbidden gift        4     2     3
                      ^
                      not by the rules, but because this is case 2

call gift 4 "1":      1     2     3      a normal party with 3 children
```

Notice that this renaming changes nothing for the other children. They may still take gift 4. For example, 2341 becomes 231, and 3421 becomes 312. These are the two ways for n = 3.

```mermaid title="The rule for n = 4"
flowchart TD
    R["party with 4 children: D(4)"] -->|"3 choices"| T["child 4 takes the gift of child i"]
    T -->|"child i takes gift 4"| S["2 children are left: D(2) = 1"]
    T -->|"child i doesn't take gift 4"| N["3 children are left: D(3) = 2"]
    S --> P["1 + 2 = 3 ways for one i"]
    N --> P
    P -->|"times 3"| E["D(4) = 9"]
```

Notice that the two cases are added, because a way belongs to only one of them. The choices for i are multiplied, because each i gives the same number.

So the rule is **D(n) = (n − 1) · (D(n − 1) + D(n − 2))**.

**The start.** D(1) = 0. And D(0) = 1: for no children there is one way, namely to do nothing. We need this value for n = 2. There, the swap leaves nobody, and this swap is one way.

#### Algorithm

1. `before = 1` for D(0) and `now = 0` for D(1).
2. For i = 2 to n: `next = (i - 1) * (before + now) % MOD`. Then shift: `before = now`, `now = next`.
3. Print `now`.

#### Why it is correct

**The cases are complete and don't overlap.** The last child n has to take the gift of some i < n, which gives n − 1 choices. For a fixed i, child i either takes gift n or doesn't.

**Case 1 has D(n − 2) ways.** The children other than i and n have exactly their own gifts among them. The rule for them is unchanged.

**Case 2 has D(n − 1) ways.** The children 1 to n − 1 have all gifts except gift i. Replace the name "gift n" by "gift i". Now each child has one gift, and nobody may take the gift with their own number. For child i, that's the condition of case 2. For the others, it's the rule of the party. So each way of case 2 becomes a derangement of n − 1. Naming the gift back turns each such derangement into a way of case 2. So both numbers are equal.

**The loop.** Invariant: at the start of round i, `before` = D(i − 2) and `now` = D(i − 1), modulo p. The rule uses only additions and multiplications, and both work with remainders.

**The 30-second version to say to the interviewer:**

> "The last child takes the gift of child i, and there are n minus 1 choices for i. If child i takes the last gift in return, both are done, and that leaves the same problem for n minus 2. If not, the last gift is forbidden for child i, exactly like an own gift. So I rename it, and I have the same problem for n minus 1. That gives D of n equals n minus 1 times the sum of the two values before. The start is 1 for nobody and 0 for one child. Two variables, one loop."

#### Dry run

n = 4:

| i | `before` | `now` | `next` = (i − 1) · (`before` + `now`) |
|---|---|---|---|
| 2 | 1 | 0 | 1 · 1 = 1 |
| 3 | 0 | 1 | 2 · 1 = 2 |
| 4 | 1 | 2 | 3 · 3 = **9** |

After the loop, `now` = 9, and this is printed. For n = 5 there is one more round: `before` = 2, `now` = 9, and 4 · 11 = 44.

#### Java code

```java title="Approach 3: a rule with two smaller parties (recommended)"
import java.util.Scanner;

public class Main {
    static final long MOD = 1_000_000_007;

    public static void main(String[] args) {
        Scanner in = new Scanner(System.in);                // one short line, so Scanner is fast enough
        int n = in.nextInt();
        long before = 1, now = 0;                           // the answers for 0 children and for 1 child
        for (int i = 2; i <= n; i++) {
            long next = (i - 1) * (before + now) % MOD;     // choices for child i, times the two cases
            before = now;
            now = next;
        }
        System.out.println(now);
    }
}
```

#### Time complexity

**O(n).** n − 1 rounds with one addition, one multiplication and one remainder. For n = 10^6 that's about a hundredth of a second by the rough rule.

#### Space complexity

**O(1)**: three numbers.

#### The bridge to the alternative

> "This is the answer. There's a second way to count, which doesn't need the trick with renaming. I start with all n! orders and correct for the forbidden ones. It's longer to prove, but it also works if only some of the children have a forbidden gift."

### Alternative: Count too much, then correct (inclusion–exclusion)

#### What I say out loud

> "I start with all orders. I subtract those in which a chosen child has their own gift, for each child. Then the orders with two such children were subtracted twice, so I add them again, and so on, with changing signs."

#### Intuition

This is inclusion–exclusion, taught on [[cses-prime-multiples|Prime Multiples]]. Choose k children and give them their own gifts. The other n − k gifts can go to the others in any order. That's (n choose k) · (n − k)! possibilities, and this is n! / k!.

```text
k chosen children      0       1       2       3       4
4! / k!               24      24      12       4       1
sign                   +       -       +       -       +

24 - 24 + 12 - 4 + 1 = 9
```

Notice that the first two numbers cancel. The number for k = 1 is so large because it counts an order once for *each* child with their own gift.

#### Algorithm

1. `orders = 1`, which is n! / k! for k = n.
2. For k = n down to 0: add `orders` to the result if k is even, subtract it if k is odd. Then multiply `orders` by k.
3. Print the result.

The loop goes down, because the step from n! / k! to n! / (k − 1)! is a multiplication by k. Going up would need divisions.

#### Why it is correct

Look at one order, and let j be the number of children who have their own gift in it. The order is counted for every choice of k children among these j. That's j choose k times, with the sign of k. So its total is

```text
(j choose 0) - (j choose 1) + (j choose 2) - ... +- (j choose j)
```

For j = 0 this is 1. For j ≥ 1 it's 0. The reason: pick one of the j children, and pair each choice without this child with the same choice including this child. The two sizes differ by one, so the signs are opposite, and the pair cancels. So exactly the derangements are counted, once each.

#### Dry run

n = 4. The result is kept between 0 and p − 1, so −3 appears as 1000000004.

| k | `orders` | Sign | `ways` after the step |
|---|---|---|---|
| 4 | 1 | + | 1 |
| 3 | 4 | − | 1000000004 (that is −3) |
| 2 | 12 | + | 9 |
| 1 | 24 | − | 999999992 (that is −15) |
| 0 | 24 | + | **9** |

#### Java code

```java title="Alternative: inclusion–exclusion"
import java.util.Scanner;

public class Main {
    static final long MOD = 1_000_000_007;

    public static void main(String[] args) {
        Scanner in = new Scanner(System.in);                // one short line, so Scanner is fast enough
        int n = in.nextInt();
        long ways = 0;
        long orders = 1;                                    // n! / k!, so 1 for k = n
        for (int k = n; k >= 0; k--) {
            if (k % 2 == 0) ways += orders;                 // k chosen children have their own gift
            else ways += MOD - orders;
            ways %= MOD;
            orders = orders * k % MOD;                      // from n!/k! to n!/(k-1)!
        }
        System.out.println(ways);
    }
}
```

#### Time complexity

**O(n)**: n + 1 rounds with one multiplication and two remainders each.

#### Space complexity

**O(1)**.

**When to use it:** if only s of the n children have a forbidden gift. Then the sum runs over k = 0 to s, with (s choose k) · (n − k)!. The rule of Approach 3 doesn't fit this case directly.

## 5. Comparison table

n = number of children. Nothing here depends on chance.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Try all orders (too slow) | O(n · n!) | O(n · n!) | O(n) |
| 2. One number per set of gifts (too slow) | O(n · 2^n) | O(n · 2^n) | O(2^n) |
| 3. A rule with two smaller parties (recommended) | O(n) | O(n) | O(1) |
| Alternative: inclusion–exclusion | O(n) | O(n) | O(1) |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Try all orders (too slow) | Prints the ways themselves | Ends at about n = 11 | To check a formula |
| 2. One number per set of gifts (too slow) | Works for any list of forbidden gifts | 2^n numbers | Up to about n = 20, with special wishes |
| 3. A rule with two smaller parties (recommended) | Three lines, no division | The second case needs a careful explanation | The answer |
| Alternative: inclusion–exclusion | Also for "only some children" | Changing signs, negative numbers | If the rule applies to a part of the children |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 3. Say both cases slowly, and use n = 4 with child 4 and gift 1 as the example.

**Is it optimal?** I don't know a proof that fewer than about n steps are impossible. For n = 10^6, the loop is far below the limit, so there is no reason to look further.

**When another one is better in practice:** Approach 2 if each child has their own list of forbidden gifts and n is small.

**Where to stop:** after Approach 3. If there are many questions, store the values in an array. That's the only change worth making.

## 7. Interview script: code it and test it

### What I say while coding

> "`before` is the answer for zero children, so 1. `now` is the answer for one child, so 0."

> "The loop starts at 2. For n = 1 it doesn't run, and 0 is printed. So I need no special case."

> "The factor is i − 1, the number of gifts the last child can choose from."

> "`before + now` is below 2.1 · 10^9, and i − 1 is below 10^6. The product is about 2 · 10^15 at most. That's fine for a `long`, but not for an `int`."

> "I compute `next` first, then shift. If I overwrite `now` too early, the old value is gone."

### Testing out loud

**A normal case, n = 4:** 1, 2, 9. It prints 9. Correct.

**n = 1:** the loop doesn't run. It prints 0. Correct.

**n = 2:** one round: 1 · (1 + 0) = 1. It prints 1, the swap. Correct.

**n = 3:** `next` is 1, then 2 · (0 + 1) = 2. It prints 2. Correct.

**n = 13, the first answer above p:** in the last round, `before` = 14684570 and `now` = 176214841. 12 · 190899411 = 2290792932, and the remainder is 290792918. Correct.

**n = 1000000:** it prints 102701088. I can't check that by hand. My tests compute it with a second rule, D(n) = n · D(n − 1) + (−1)^n, and get the same. They compare this second rule with exact numbers up to n = 1000.

**Official tests:** the site stores 12 of the 15 CSES tests. Approach 3 and the alternative pass all 12. Approach 2 passes the 6 tests with n up to 23. Approach 1 passes the 5 tests with n up to 7. I did not run the two slow ones on the others.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 3 min | One gift each, swaps allowed, n = 1 |
| Small cases | 5 min | List n = 2, 3, 4 |
| Slow solutions | 5 min | All orders, sets of gifts |
| The rule | 12 min | Two cases, renaming, start values |
| Code | 4 min | One loop, two variables |
| Test | 4 min | n = 1, 2, 4, 5 |
| Follow-ups | 10 min | Some children only, random assignment |
| Reserve | 2 min | |

**Where the time should go:** into the second case. "Child i doesn't take gift n" is the only step that isn't mechanical.

**If you get stuck:**

1. Sort the ways for n = 4 by the gift of the last child. The three groups have equal size.
2. Ask what happens to the child whose gift is gone. Now this child is free to take anything. Then ask which gift would be special for them.
3. If the rule doesn't come, use inclusion–exclusion. It's longer, but it needs no trick.

## 9. Interviewer challenges

### About the rule

#### In the second case, child i may take any gift that is left. Why is there still a forbidden one?

**What they are testing:** whether you understand the renaming.

**How to reason:** separate the rules of the party from the definition of the case.

**What I say:** "By the party rules, child i has no forbidden gift any more, since their own one is gone. But I split into two cases, and I put 'child i takes gift n' into the first case. So in the second case, gift n is forbidden for child i by definition. Now every child has exactly one forbidden gift, and all of them are different. That's the same structure as a party with n − 1 children."

**Nuance:** without the first case, the rule would be wrong. With `now` alone, n = 4 gives 0 (I ran it), because D(1) = 0 makes everything after it 0.

#### Why is D(0) = 1? There is no party without children.

**What they are testing:** whether you can justify a base case.

**How to reason:** look at where the value is used.

**What I say:** "It's used for n = 2. The two children swap, and nobody is left. That is one complete way, so the rest must count as 1. If I start with 0, every answer is 0. The general reason: there is one way to give nothing to nobody."

**Nuance:** you can avoid the question by starting with D(1) = 0 and D(2) = 1. Then n = 1 needs a special case.

#### Can you explain the rule with circles?

**What they are testing:** a second view on permutations.

**How to reason:** draw an arrow from each child to the one whose gift they get.

**What I say:** "Following the arrows, every child is on a circle. A child with their own gift would be a circle of length 1, and that's forbidden. Now I remove the last child. If they were in a circle of two, the partner goes too: that's the case with n − 2. If the circle was longer, I connect the neighbours directly. The circle still has at least two children: that's the case with n − 1. Going back, the last child can be put on any of the n − 1 arrows."

**Nuance:** this is the same proof. Removing the last child and connecting the neighbours is the renaming of the gift.

#### How large is the answer compared with n!?

**What they are testing:** a feeling for the number, and the link to the alternative.

**How to reason:** divide the sum of inclusion–exclusion by n!.

**What I say:** "The sum becomes 1 − 1 + 1/2 − 1/6 + 1/24 and so on. That's the series for 1/e, about 0.368. So a bit more than a third of all orders are derangements, for small n already. For n = 4 it's 9 of 24, so 0.375. For n = 10 it's 0.36788, and that agrees with 1/e in the first six decimals."

**Nuance:** this is useful for checking the exact numbers of small cases. It says nothing about the remainders.

## 10. Follow-up questions the interviewer might ask

**"Exactly r children should get their own gift."**
Choose these children, and derange the others: (n choose r) · D(n − r). O(n) time. The binomial coefficient is computed as on [[cses-binomial-coefficients|Binomial Coefficients]]. O(1) extra space with two products and one inverse.

**"Only s of the children insist on the rule."**
Inclusion–exclusion over these s children: the sum over k from 0 to s of (−1)^k · (s choose k) · (n − k)!. O(n) time with tables of factorials, O(n) space.

**"All children should form one single circle."**
Then start with child 1. The next one in the circle is any of n − 1 children, then n − 2, and so on. The answer is (n − 1)!. O(n) time, O(1) space.

**"Answer 100,000 questions with different n."**
Fill an array D once up to the largest n, and look up each answer. O(largest n + number of questions) time, O(largest n) space.

**"Produce a random valid assignment, with all of them equally likely."**
Shuffle the gifts at random and start again if somebody has their own. Each try works with a probability of about 0.368, so about 2.7 tries are expected. O(n) expected time and O(n) space. There is no fixed upper limit for the number of tries.

**"Is there a rule with only the previous value?"**
Yes: D(n) = n · D(n − 1) + (−1)^n. Let E(n) = D(n) − n · D(n − 1). The rule of Approach 3 gives E(n) = −E(n − 1): replace D(n) by (n − 1) · D(n − 1) + (n − 1) · D(n − 2), and −D(n − 1) + (n − 1) · D(n − 2) is left. As E(1) = −1, the sign changes in each step. O(n) time, O(1) space.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Multiplying numbers of choices.** How many gifts a child can choose from depends on whether their own gift is gone. So neither (n − 1)^n nor (n − 1)! is right.
- **Subtracting only once.** "All orders minus the orders in which some child has their own gift" is right. But n · (n − 1)! is not the number of these orders. For n = 4 you'd get 24 − 24 = 0.
- **Forgetting a case.** With only the swap case, n = 4 gives `3` and n = 5 gives `0` (verified). With only the other case, n = 4 gives `0` (verified).
- **Adding instead of multiplying by i − 1.** Without the factor, n = 4 gives `2` (verified).
- **Using the factor n.** `i * (before + now)` prints `32` for n = 4 (verified). That would allow the last child to take their own gift.

### Implementation mistakes

> [!MISTAKE] The wrong start values
> With `now = 1`, n = 4 prints `24` (verified). These are all orders, 4!. With `before = 0`, every answer is `0` (verified).

- **Shifting in the wrong order.** With `now = next; before = now;`, n = 4 prints `24` (verified), because `before` gets the new value.
- **`int` arithmetic.** If `before` and `now` are `int`, the answers are right up to n = 12. For n = 13 the program prints `-4174350` (verified).
- **No remainder in the loop.** n = 13 prints `2290792932`, and n = 25 prints a negative number (verified).
- **Ending the sum too early in the alternative.** With `k >= 1`, n = 4 prints `999999992` (verified).

## 12. Pattern recognition

**The pattern:** a counting rule from the choice of one element. Fix what the last element does. Split into cases until each case is a smaller copy of the same problem. Rename things if you need to.

**Signals in the problem statement:**

- Orders in which certain places are forbidden, one for each element.
- All elements are treated in the same way, so one choice stands for all.
- n up to 10^6 and a modulus: a rule with a constant number of steps per element.

**Related problems in this list:**

- [[cses-prime-multiples|Prime Multiples]]: inclusion–exclusion from the beginning.
- [[cses-counting-permutations|Counting Permutations]]: orders in which neighbours are forbidden.
- [[cses-raab-game-ii|Raab Game II]]: derangements inside a larger counting task.
- [[nc-climbing-stairs|Climbing Stairs]]: a rule with the two values before.
- [[cses-hamiltonian-flights|Hamiltonian Flights]]: one number per set, as in Approach 2.
- [[cses-binomial-coefficients|Binomial Coefficients]]: needed for "exactly r children".

**Takeaway:** if a choice makes one element special, look for another element that can take over its role. Then the smaller problem has the old form again.

## 13. 60-second revision card

**Key insight:** D(n) = (n − 1) · (D(n − 1) + D(n − 2)). The last child takes gift i. Either child i takes the last gift, or it becomes the forbidden gift of child i.

**Invariant:** at the start of round i, `before` = D(i − 2) and `now` = D(i − 1).

**Complexity:** O(n) time, O(1) space.

**Code skeleton:**

```java title="Christmas Party, compact"
import java.util.Scanner;

public class Main {
    public static void main(String[] args) {
        int n = new Scanner(System.in).nextInt();
        long before = 1, now = 0;
        for (int i = 2; i <= n; i++) {
            long next = (i - 1) * (before + now) % 1_000_000_007;
            before = now;
            now = next;
        }
        System.out.println(now);
    }
}
```

**Main traps:**

- D(0) = 1 and D(1) = 0.
- The factor is n − 1.
- `long`, and a remainder in each round.

**What to say in one breath:** "The last child takes the gift of one of the n minus 1 others, say child i. If child i takes the last gift, two children are done. If not, the last gift plays the role of child i's own gift, and I have the same problem with one child less. So D of n is n minus 1 times the sum of the two values before, starting with 1 and 0."
