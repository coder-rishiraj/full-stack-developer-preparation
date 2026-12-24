---
problemId: cses-distributing-apples
title: Distributing Apples
source: cses
sourceUrl: https://cses.fi/problemset/task/1716
difficulty: medium
patterns: [mathematics, combinatorics, number-theory, dynamic-programming]
relatedLessons: [a9-combinations, a11-1d-dp, a11-2d-dp, a1-time-complexity]
companies: []
timeToSolve: 25
---

## 1. Problem restatement

There are n children and m apples. All apples are given away. A child may get any number of apples, also none. In how many ways can this be done? Print the number modulo 10^9 + 7, so the remainder after dividing by 10^9 + 7.

Only the number of apples per child matters. The children are different persons, so `[0,1,1]` and `[1,1,0]` are two ways.

**Example 1** (the CSES example)

```text
Input     Output
3 2       6
```

The six ways are `[0,0,2]`, `[0,1,1]`, `[0,2,0]`, `[1,0,1]`, `[1,1,0]` and `[2,0,0]`.

**Example 2** (an extra example)

```text
Input     Output
4 3       20
```

**Example 3** (an extra example)

```text
Input     Output
18 17     333606206
```

For 18 children and 17 apples there are 2333606220 ways. The remainder is 333606206.

**What the problem statement guarantees**

- 1 ≤ n, m ≤ 10^6. (n is the number of children, m the number of apples.)
- Time limit: 1 second (memory limit 512 MB).

## 2. Practice first: try it before reading on

If you have not solved this yet, stop here and try. The program is short. The work is to find a different picture for the same question.

**How to practise**

1. Set a timer for 25 minutes and talk out loud.
2. Write down all ways for 3 children and 2 apples. Then for 2 children and 3 apples.
3. Find a slow solution that surely works. Count its steps for the largest input.
4. Use it to fill a small table of answers, and look for a rule in the numbers.
5. Test with both small examples, with one child, and with one apple.

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> Walk along the line of children with all apples. At each moment you do one of two things: you hand one apple to the child in front of you, or you go to the next child. Write down your actions.

> [!HINT] Hint 2: the kind of tool you need
> How often does each action happen? The numbers are fixed, only the order changes. So count the orders of two kinds of signs. You need a binomial coefficient.

> [!HINT] Hint 3: almost the whole plan
> There are m signs for "apple" and n − 1 signs for "next child". The answer is (n + m − 1) choose m. Compute the product of the upper factors and the product of the lower factors modulo p = 10^9 + 7. Then multiply the first by the second to the power p − 2.

**Check yourself before revealing the walkthrough**

- [ ] `3 2` gives 6 and `4 3` gives 20
- [ ] `1 5` gives 1
- [ ] `5 1` gives 5
- [ ] I can explain my rule without quoting a formula
- [ ] My solution also works for a million children and a million apples

## 3. Interview script: understand the problem (≈3 min)

**Me:** Before I count anything: are the apples all the same?

**Interviewer:** Yes. Only the number per child matters.

**Me:** That's important. If the apples were different, each apple could choose a child, and I'd have n^m ways. For 3 children and 2 apples that would be 9. The example says 6, so they are the same. And the children?

**Interviewer:** They are different.

**Me:** So `[2,0,0]` and `[0,0,2]` are two ways. May a child get nothing? The example has zeros, so yes. And do I have to give away all the apples?

**Interviewer:** All of them.

**Me:** So I count lists of n numbers, each at least 0, with the sum m. For 2 children and 3 apples: `[0,3]`, `[1,2]`, `[2,1]`, `[3,0]`. That's four. With two children the first number decides everything.

**Interviewer:** And with a million children?

**Me:** Then I need a formula, or at least something close to linear. A table with one cell per child and apple would have 10^12 cells.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| n, m ≤ 10^6 | n + m steps are fine, n · m steps are not. |
| n, m ≥ 1 | There is always at least one child, so the answer is at least 1. |
| Answer modulo 10^9 + 7 | A division has to be replaced by an inverse. |
| Time limit 1 s | A few million multiplications are fine. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| The apples are all the same | Only the numbers count. The answer is not n^m. |
| The children are different | The order of the numbers in the list matters. |
| All apples are given away, and a child may get none | I count lists of n numbers ≥ 0 with the sum m. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| 10^9 + 7 is a prime | The inverse with x^(p − 2) depends on it. It's a well-known prime. |
| There is one question per run | Then I don't need tables that are prepared for many questions. |

### Edge cases I will keep in mind

- One child: the child gets everything.
- One apple: it goes to one of the n children.
- One child and one apple.
- An answer above 10^9 + 7 before the remainder is taken.
- n = m = 10^6, where n + m − 1 is nearly 2 · 10^6.

## 4. Think out loud: from first idea to best solution

> "I can list all ways child by child, but there are too many. If I only store counts, I get a table over children and apples. That's 10^12 cells. When I look at how the table is filled, there are only two kinds of steps. So each way is a row of two signs, and rows of two signs can be counted with one binomial coefficient."

### Approach 1: Try every number for each child (too slow)

#### What I say out loud

> "I go from child to child. For each one I try every number of apples from 0 to what is left. The last child has no choice and takes the rest."

#### Intuition

This is a plain search. The state is small: how many children still wait, and how many apples are left.

```mermaid title="All 10 calls for 3 children and 2 apples: each arrow is the number for one child"
flowchart TD
    R["3 children, 2 apples"] -->|0| A["2 children, 2 apples"]
    R -->|1| B["2 children, 1 apple"]
    R -->|2| C["2 children, 0 apples"]
    A -->|0| A0["0 0 2"]
    A -->|1| A1["0 1 1"]
    A -->|2| A2["0 2 0"]
    B -->|0| B0["1 0 1"]
    B -->|1| B1["1 1 0"]
    C -->|0| C0["2 0 0"]
```

Notice that the last child has no arrow. After the first two decisions the list is complete.

#### Algorithm

1. `give(children, apples)`: if only one child is left, return 1.
2. Otherwise, for `own` from 0 to `apples`: add `give(children - 1, apples - own)`.
3. Print the result modulo 10^9 + 7.

#### Why it is correct

The first number of a list is one of 0, …, m, and the loop tries each once. Lists with different first numbers are different, so nothing is counted twice. The rest of the list is a smaller case of the same question. With one child, the sum fixes the only number.

#### Dry run

`3 2`:

| Child 1 | Apples left | Child 2 | Child 3 takes | Lists so far |
|---|---|---|---|---|
| 0 | 2 | 0 | 2 | 1 |
| 0 | 2 | 1 | 1 | 2 |
| 0 | 2 | 2 | 0 | 3 |
| 1 | 1 | 0 | 1 | 4 |
| 1 | 1 | 1 | 0 | 5 |
| 2 | 0 | 0 | 0 | 6 |

The output is 6. For `4 3` the same program makes 35 calls and returns 20.

#### Java code

```java title="Approach 1: try every number for each child (only for small inputs)"
import java.util.Scanner;

public class Main {
    static final long MOD = 1_000_000_007;

    public static void main(String[] args) {
        Scanner in = new Scanner(System.in);                // one short line, so Scanner is fast enough
        int n = in.nextInt(), m = in.nextInt();
        System.out.println(give(n, m) % MOD);
    }

    /** Number of ways to give all these apples to the last `children` children. */
    static long give(int children, int apples) {
        if (children == 1) {
            return 1;                                       // the last child takes the rest
        }
        long ways = 0;
        for (int own = 0; own <= apples; own++) {           // this child gets `own` apples
            ways += give(children - 1, apples - own);
        }
        return ways;
    }
}
```

The input is one short line, so `Scanner` is fast enough on this page.

#### Time complexity

**At least one step per way.** Each finished list is one call, so the time is at least the answer itself. For 10 children and 10 apples there are 92,378 ways, and I counted 167,960 calls. In general there are (n + m) choose (n − 1) calls. For 20 and 20 there are already 68,923,264,410 ways. That's more than ten minutes at a rough 10^8 simple steps per second.

#### Space complexity

**O(n)** for the recursion, one level per child.

#### The bridge to the next approach

> "In the tree, '2 children, 1 apple' always has the same result, no matter what happened before. In larger inputs the same pair is reached many times. So I store one number per pair of children and apples. And I may not need the loop over `own` either: getting `own` apples is the same as getting one apple `own` times."

### Approach 2: A table over children and apples (too slow)

#### What I say out loud

> "Let `ways[j]` be the number of ways to give j apples to the children so far. A new child gets nothing, or at least one apple. If they get nothing, it's the old number for j. If they get at least one, I take one apple away and have the same question for j − 1, with the new child included."

#### Intuition

This is [[a11-1d-dp|dynamic programming]] with one row that is updated for each child. It works like the coin tasks, for example [[cses-coin-combinations-ii|Coin Combinations II]].

```text
apples j              0     1     2
no child yet          1     0     0
after child 1         1     1     1
after child 2         1     2     3
after child 3         1     3     6
                            |     ^
                            +-----+   3 (from the left) + 3 (from above)
```

Notice the 6 at the bottom right. From above come the ways in which child 3 gets nothing: `[0,2]`, `[1,1]`, `[2,0]`, and then 0. From the left come the 3 ways to give one apple to three children. Child 3 gets one more in each of them.

#### Algorithm

1. `ways[0] = 1` and all others 0: without children, only 0 apples can be given.
2. For each child, for j from 1 to m: `ways[j] = ways[j] + ways[j - 1]`, modulo 10^9 + 7.
3. Print `ways[m]`.

#### Why it is correct

**Invariant:** after a child is handled, `ways[j]` is the number of ways to give j apples to the children up to this one. Before the update, `ways[j]` still belongs to the children before, so it counts the ways where the new child gets nothing. The loop runs upwards, so `ways[j - 1]` already includes the new child. Adding one apple for this child to each of those ways gives exactly the ways in which they get at least one. The two cases don't overlap, and together they cover everything.

#### Dry run

`4 3`:

| After child | `ways[0]` | `ways[1]` | `ways[2]` | `ways[3]` |
|---|---|---|---|---|
| none | 1 | 0 | 0 | 0 |
| 1 | 1 | 1 | 1 | 1 |
| 2 | 1 | 2 | 3 | 4 |
| 3 | 1 | 3 | 6 | 10 |
| 4 | 1 | 4 | 10 | **20** |

The output is 20. The third row contains the answer for `3 2` as well: `ways[2]` = 6.

#### Java code

```java title="Approach 2: a table over children and apples (only for small inputs)"
import java.util.Scanner;

public class Main {
    static final long MOD = 1_000_000_007;

    public static void main(String[] args) {
        Scanner in = new Scanner(System.in);                // one short line, so Scanner is fast enough
        int n = in.nextInt(), m = in.nextInt();
        System.out.println(table(n, m));
    }

    /** One row: ways[j] = number of ways to give j apples to the children so far. */
    static long table(int n, int m) {
        long[] ways = new long[m + 1];
        ways[0] = 1;                                        // no child: only 0 apples can be given
        for (int child = 1; child <= n; child++) {
            for (int j = 1; j <= m; j++) {
                ways[j] = (ways[j] + ways[j - 1]) % MOD;    // no apple for this child, or one more
            }
        }
        return ways[m];
    }
}
```

#### Time complexity

**O(n · m)**, one addition per child and number of apples. For the largest input that is 10^12 additions, so nearly three hours at a rough 10^8 per second.

#### Space complexity

**O(m)**: one row, about 8 MB.

#### The bridge to the next approach

> "I look at how a single way is built in this table. There are only two moves. One goes to the right: the current child gets one more apple. The other goes down: next child. A way is a path through the table, and I can write it as a row of two signs.
>
> How long is this row? There are m moves for the apples. And I start at child 1 and end at child n, so there are n − 1 moves to the next child. These numbers are the same for every way. Only the order is different. And I know how to count such orders."

### Approach 3: Stars and bars (recommended)

#### What I say out loud

> "I draw each apple as a star and each step to the next child as a bar. Then every way is a row with m stars and n − 1 bars, and every such row is a way. To describe a row, I say on which places the stars are. So the answer is n + m − 1 choose m."

#### Intuition

This picture is called **stars and bars**. The bars cut the row into n parts, one part per child.

```text
list         row           read it like this
[0,0,2]      | | * *       next, next, apple, apple
[0,1,1]      | * | *       next, apple, next, apple
[0,2,0]      | * * |       next, apple, apple, next
[1,0,1]      * | | *       apple, next, next, apple
[1,1,0]      * | * |       apple, next, apple, next
[2,0,0]      * * | |       apple, apple, next, next
```

Notice that all rows have 4 signs: 2 stars and 2 bars. A child without apples is an empty part, for example between two bars that stand next to each other. And these 6 rows are all ways to choose 2 of 4 places: 4 choose 2 = 6.

**Why n − 1 bars?** Three children need two borders between them. A bar behind the last child would always stand at the end and would carry no information.

**Fewer factors.** Choosing the places of the stars or the places of the bars describes the same row. So I may take the smaller number of the two: k = min(m, n − 1).

#### Algorithm

1. `signs = n + m - 1`, `k = min(m, n - 1)`.
2. For i = 1 to k: multiply `above` by `signs - k + i` and `below` by `i`, with a remainder each time.
3. Print `above * power(below, MOD - 2) % MOD`.

The power is the inverse of `below`: modulo a prime p, x^(p − 2) undoes a multiplication by x. [[cses-binomial-coefficients|Binomial Coefficients]] derives this in its second approach. [[cses-exponentiation-ii|Exponentiation II]] proves the theorem behind it.

#### Why it is correct

**Every way gives one row.** Write the apples of child 1 as stars, then a bar, the apples of child 2, a bar, and so on. There is no bar after child n. The row has m stars and n − 1 bars.

**Every row gives one way.** Take any row with m stars and n − 1 bars. The bars cut it into n parts, and some may be empty. Give child i the stars of part i. The sum is m.

**The two translations undo each other.** So there are exactly as many ways as rows. A row is fixed by the k places of the rarer sign among n + m − 1 places. That's (n + m − 1) choose k.

**The remainder.** Let C be this number. Then C · (1 · 2 · … · k) = (signs − k + 1) · … · signs, with whole numbers. So the remainders satisfy C · `below` = `above`, and the inverse of `below` leaves C. The inverse exists, since k is below 10^6 and the prime p is larger, so p doesn't divide k!.

**The 30-second version to say to the interviewer:**

> "I walk along the children with the basket. Each action is 'give one apple here' or 'go to the next child'. I write a star for an apple and a bar for a step. Every distribution is one row with m stars and n minus 1 bars, and every such row can be read back as one distribution. So I count rows: choose the m places of the stars among n plus m minus 1. That's one binomial coefficient, and modulo a prime I compute it with two products and one inverse."

#### Dry run

`4 3`: signs = 6, k = min(3, 3) = 3.

| i | Factor above | `above` | `below` |
|---|---|---|---|
| start | | 1 | 1 |
| 1 | 4 | 4 | 1 |
| 2 | 5 | 20 | 2 |
| 3 | 6 | 120 | 6 |

The inverse of 6 is 166666668. The output is 120 · 166666668 = 20000000160, with the remainder 20.

`3 2`: signs = 4, k = 2.

| i | Factor above | `above` | `below` |
|---|---|---|---|
| start | | 1 | 1 |
| 1 | 3 | 3 | 1 |
| 2 | 4 | 12 | 2 |

The inverse of 2 is 500000004, and the output is 6.

#### Java code

```java title="Approach 3: stars and bars (recommended)"
import java.util.Scanner;

public class Main {
    static final long MOD = 1_000_000_007;

    public static void main(String[] args) {
        Scanner in = new Scanner(System.in);                // one short line, so Scanner is fast enough
        int n = in.nextInt(), m = in.nextInt();
        int signs = m + n - 1;                              // m apples and n - 1 bars in one row
        int k = Math.min(m, n - 1);                         // choose the places of the rarer sign
        long above = 1, below = 1;
        for (int i = 1; i <= k; i++) {
            above = above * (signs - k + i) % MOD;
            below = below * i % MOD;
        }
        System.out.println(above * power(below, MOD - 2) % MOD);
    }

    /** base^e modulo MOD. */
    static long power(long base, long e) {
        long result = 1, square = base;
        while (e > 0) {
            if ((e & 1) == 1) result = result * square % MOD;
            square = square * square % MOD;
            e >>= 1;
        }
        return result;
    }
}
```

#### Time complexity

**O(min(n, m) + log p).** The loop makes k ≤ 999,999 rounds with two multiplications each. The fast power needs 45 more. For n = m = 10^6 that is about 2 · 10^6 multiplications with a remainder, so a few hundredths of a second by the rough rule.

#### Space complexity

**O(1)**: a handful of variables.

#### The bridge to the alternative

> "For one question, this is as small as it gets. If there were 100,000 questions, each could cost a million rounds. Then I'd store the factorials once."

### Alternative: Factorial tables (for many questions)

#### What I say out loud

> "The same formula, written with factorials: (n + m − 1)! over m! times (n − 1)!. I prepare all factorials and their inverses. Then a question costs two multiplications."

#### Intuition

A row of n + m − 1 signs has (n + m − 1)! orders if all signs are different. The m stars can change places without changing the row, and so can the n − 1 bars. This is the rule from [[cses-creating-strings-ii|Creating Strings II]] for a word with two different letters.

```text
row for 3 2        * | * |       a word with 2 stars and 2 bars

orders             4! / (2! · 2!)  =  24 / 4  =  6
```

#### Algorithm

1. `fact[i]` = i! modulo p, for i up to n + m − 1.
2. `inverse[i]` = the inverse of i!. The last one comes from a fast power, the others from `inverse[i - 1] = inverse[i] * i`.
3. Print `fact[n + m - 1] * inverse[m] * inverse[n - 1]`, with a remainder after each multiplication.

#### Why it is correct

It is the same binomial coefficient, since n + m − 1 − m = n − 1. [[cses-binomial-coefficients|Binomial Coefficients]] proves the step for the inverses in its fourth approach. All factors are below 2 · 10^6 and so smaller than p.

#### Dry run

`3 2`, so the largest index is 4:

| i | 0 | 1 | 2 | 3 | 4 |
|---|---|---|---|---|---|
| `fact[i]` | 1 | 1 | 2 | 6 | 24 |
| `inverse[i]` | 1 | 1 | 500000004 | 166666668 | 41666667 |

24 · 500000004 has the remainder 12, and 12 · 500000004 has the remainder 6. The output is 6.

#### Java code

```java title="Alternative: factorial tables"
import java.util.Scanner;

public class Main {
    static final long MOD = 1_000_000_007;

    public static void main(String[] args) {
        Scanner in = new Scanner(System.in);                // one short line, so Scanner is fast enough
        int n = in.nextInt(), m = in.nextInt();
        int largest = n + m - 1;
        long[] fact = new long[largest + 1];                // fact[i] = i! modulo MOD
        long[] inverse = new long[largest + 1];             // inverse[i] = the inverse of i!
        fact[0] = 1;
        for (int i = 1; i <= largest; i++) fact[i] = fact[i - 1] * i % MOD;
        inverse[largest] = power(fact[largest], MOD - 2);
        for (int i = largest; i >= 1; i--) inverse[i - 1] = inverse[i] * i % MOD;

        System.out.println(fact[largest] * inverse[m] % MOD * inverse[n - 1] % MOD);
    }

    /** base^e modulo MOD. */
    static long power(long base, long e) {
        long result = 1, square = base;
        while (e > 0) {
            if ((e & 1) == 1) result = result * square % MOD;
            square = square * square % MOD;
            e >>= 1;
        }
        return result;
    }
}
```

#### Time complexity

**O(n + m + log p)** for the tables, then O(1) per question.

#### Space complexity

**O(n + m)**: two tables with up to 2 · 10^6 `long` values, about 32 MB together. Tables for 10^6 would be too small here, because the index goes up to n + m − 1.

**When to use it:** for many questions, or inside a larger counting task that needs many binomial coefficients.

## 5. Comparison table

n = number of children, m = number of apples, W = number of ways before the remainder, p = 10^9 + 7. Nothing here depends on chance.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Try every number for each child (too slow) | O((n + m) choose (n − 1)), at least W | the same | O(n) |
| 2. A table over children and apples (too slow) | O(n · m) | O(n · m) | O(m) |
| 3. Stars and bars (recommended) | O(min(n, m) + log p) | O(min(n, m) + log p) | O(1) |
| Alternative: factorial tables | O(n + m + log p) | O(n + m + log p) | O(n + m) |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Try every number for each child (too slow) | Shows the lists themselves | Too many ways from about 15 children and apples on | To check a formula |
| 2. A table over children and apples (too slow) | Easy to extend with a limit per child, works for every modulus | 10^12 steps | If n · m is at most about 10^8, or the rules differ from child to child |
| 3. Stars and bars (recommended) | One loop, no table | You must see the picture | The answer |
| Alternative: factorial tables | Two multiplications per question | 32 MB, more code | For many questions |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 3. Draw the row of stars and bars for the example while you explain it. That's the proof.

**Is it optimal?** The input has only two numbers, so reading gives no useful lower bound. The loop has at most 10^6 rounds, and that is far below the time limit. I don't know of a reason to look for something faster here.

**When another one is better in practice:** the tables for many questions. The row of Approach 2 if each child has its own rule and the numbers are small.

**Where to stop:** after Approach 3. The step from k = m to k = min(m, n − 1) is optional. Without it, the loop has at most 10^6 rounds too.

## 7. Interview script: code it and test it

### What I say while coding

> "`signs` is n + m − 1. I say it out loud: m stars and n − 1 bars."

> "`above` starts right after `signs - k`. Its last factor is `signs`. So for i = 1 to k the factor is `signs - k + i`."

> "I take the remainder after each multiplication. The variables are `long`, so a product of two remainders fits."

> "At the end there is one division, and it's a multiplication with the inverse."

### Testing out loud

**A normal case, `4 3`:** 6 signs, k = 3. Above 4 · 5 · 6 = 120, below 6, output 20. Correct.

**The official example, `3 2`:** above 12, below 2, output 6. Correct.

**One child, `1 5`:** 5 signs and no bar, so k = 0. The loop doesn't run. 1 times the inverse of 1 is 1. Correct.

**One apple, `5 1`:** 5 signs, k = 1. Above 5, below 1, output 5. Correct.

**One child and one apple, `1 1`:** 1 sign, k = 0, output 1. Correct.

**An answer above p, `18 17`:** 34 signs, k = 17. `above` ends as 635727291 and `below` as 425606191. The inverse is 514049213, and the output is 333606206. That is 2333606220 − 2 · 1000000007. Correct.

**The largest input, `1000000 1000000`:** 1,999,999 signs, k = 999,999. `above` is 655822557, `below` is 128233642, and the output is 96075800. I can't check that by hand. My tests compute it a second way, from its prime factors, and get the same.

**The borders `1 1000000` and `1000000 1`:** they print 1 and 1000000. Correct.

**Official tests:** the site stores 12 of the 13 CSES tests. Approach 3 and the alternative pass all 12. Approach 2 passes the 7 with small numbers. I did not run it on the 5 large ones. Approach 1 passes the two tiny ones, `1 2` and `2 2`. The others have far too many ways for it.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 4 min | Equal apples, different children, zeros allowed |
| Small cases | 4 min | List `3 2`, count with a search |
| Table | 5 min | One row, two kinds of steps |
| Stars and bars | 8 min | The picture, n − 1 bars, both directions |
| Code | 6 min | Two products, one inverse |
| Test | 4 min | `4 3`, one child, one apple |
| Follow-ups | 11 min | At least one apple, upper limits |
| Reserve | 3 min | |

**Where the time should go:** into the follow-ups. This task is a base for many others, and interviewers like to change one condition.

**If you get stuck:**

1. Offer the table. It is correct, and it shows the two kinds of steps.
2. Look at the numbers in the table: 1, 3, 6 and 1, 4, 10, 20 are the diagonals of Pascal's triangle. So the answer must be a binomial coefficient. Then find out which one with `3 2`.
3. If you're unsure about n or n − 1, test with one child. The answer must be 1 for every m.

## 9. Interviewer challenges

### About the picture

#### Why are there n − 1 bars and not n?

**What they are testing:** whether you can defend the formula against an off-by-one error.

**How to reason:** use the smallest case.

**What I say:** "A bar means 'go to the next child'. I start at the first child and stop at the last one, so I go n − 1 times. With n bars, I would allow something after the last child. For `3 2` that gives 10 instead of 6. It would count the ways for four children."

**Nuance:** that wrong formula answers a real question. If not all apples have to be given away, the part behind the last bar is the rest in the basket.

#### Why is the answer not n^m, or n^m divided by m!?

**What they are testing:** the difference between equal and different things.

**How to reason:** ask how often each list is counted if the apples have names.

**What I say:** "n^m is right if the apples are different: each apple chooses a child. For `3 2` that's 9. Dividing by 2! gives 4.5, so that can't be right. The groups don't have the same size. `[1,1,0]` is counted twice, once for each order of the two apples. But `[2,0,0]` is counted only once."

**Nuance:** in [[cses-creating-strings-ii|Creating Strings II]] the division works, because there every string has the same number of labellings. Always check this before dividing.

#### How do you know that no way is lost or counted twice?

**What they are testing:** whether you can prove a one-to-one relation.

**How to reason:** give the translation in both directions.

**What I say:** "From a list to a row: write the apples of each child as stars, with bars between the children. From a row to a list: count the stars between the bars. If I translate a list to a row and back, I get the same list. The same is true the other way round. So both sets have the same size."

**Nuance:** empty parts are the critical point. Two bars next to each other, or a bar at the very beginning, are allowed. They stand for a child without apples.

#### Why can you use the inverse here?

**What they are testing:** the condition for the division.

**How to reason:** look at the factors of `below`.

**What I say:** "`below` is k! with k below a million. The modulus is a prime of about a billion, so it divides none of the factors and also not the product. Then Fermat's theorem gives the inverse."

**Nuance:** a normal division of the remainders is right only by luck. For `4 3` it prints 20. For `11 10` it prints 121 instead of 184756 (I ran it).

## 10. Follow-up questions the interviewer might ask

**"What if every child must get at least one apple?"**
Give one apple to each child first. Then m − n apples are left for the normal question. That's (m − n + n − 1) choose (n − 1) = (m − 1) choose (n − 1), or 0 if m < n. O(min(n, m) + log p) time, O(1) space.

**"What if apples may be left over?"**
Add one more "child" for the rest. The answer is (n + m) choose m. O(min(n, m) + log p) time, O(1) space.

**"What if no child may get more than L apples?"**
Count all ways, subtract those where a chosen child gets at least L + 1, add those for two chosen children, and so on. The sum runs over j: (−1)^j · (n choose j) · ((m − j(L + 1) + n − 1) choose (n − 1)), as long as m − j(L + 1) is not negative. This is inclusion–exclusion, taught on [[cses-prime-multiples|Prime Multiples]]. O(n + m) with the factorial tables, O(n + m) space.

**"What if each child has their own limit?"**
Then the table of Approach 2 is the tool. For each child, `next[j]` is the sum of `ways[j - L]` to `ways[j]`. With prefix sums that's O(1) per cell. O(n · m) time, O(m) space.

**"What if the children are the same too, and only the group sizes matter?"**
Then `[2,0,0]` and `[0,0,2]` are one way. There is no short formula like this one. A table works: count the ways to write m as a sum of at most n numbers, like coins with the values 1 to n. O(n · m) time, O(m) space. The loop is the same as in [[cses-coin-combinations-ii|Coin Combinations II]].

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Using n bars.** `3 2` prints `10` instead of 6 (verified). With one child, both formulas give 1, so test with more children.
- **Treating the apples as different.** That gives 9 for `3 2`. If you swap the two loops of the table in Approach 2, you get exactly this: `9`, and `64` for `4 3` (verified). The order in which the apples are given is counted then.
- **Letting a child get at most one apple.** If the inner loop of Approach 2 runs downwards, `3 2` prints `3` and `4 3` prints `4` (verified). Then `ways[j - 1]` doesn't include the new child yet.
- **Building the table for the large limits.** 10^12 steps.

### Implementation mistakes

> [!MISTAKE] A normal division at the end
> `above / below` prints the right 6 and 20 for the small examples. For `18 17` it prints `1` (verified).

- **Choosing the wrong smaller number.** With `min(m, n)` instead of `min(m, n - 1)`, `3 2` and `4 3` are right. But `2 5` prints `15` instead of 6 (verified).
- **No remainder inside the loop.** `18 17` prints `-561030428`, because the product overflows (verified).
- **The exponent p − 1.** `3 2` prints `12` (verified). The division is lost.
- **Factorial tables that end at 10^6.** The index goes up to 1,999,999.

## 12. Pattern recognition

**The pattern:** stars and bars. The number of lists of n numbers ≥ 0 with the sum m is (n + m − 1) choose m.

**Signals in the problem statement:**

- Equal things are put into different boxes, and a box may stay empty.
- "In how many ways can m be written as a sum of n numbers", with the order of the numbers being important.
- Each way can be written as a row of two signs with fixed numbers of each.

**Related problems in this list:**

- [[cses-binomial-coefficients|Binomial Coefficients]]: the tool, for many questions.
- [[cses-creating-strings-ii|Creating Strings II]]: rows with more than two kinds of signs.
- [[nc-unique-paths|Unique Paths]]: rows of "right" and "down", counted in the same way.
- [[cses-coin-combinations-ii|Coin Combinations II]]: the loop of Approach 2 with coins.
- [[cses-bracket-sequences-i|Bracket Sequences I]]: rows of two signs with an extra rule.

**Takeaway:** if you can't count something, look for another description of the same thing. Write each way as a row of actions, and count the rows.

## 13. 60-second revision card

**Key insight:** a distribution is a row of m stars and n − 1 bars. The answer is (n + m − 1) choose m.

**Invariant:** after round i, `above / below` stands for (signs − k + i) choose i, as exact numbers.

**Complexity:** O(min(n, m) + log p) time, O(1) space.

**Code skeleton:**

```java title="Distributing Apples, compact"
import java.util.Scanner;

public class Main {
    static final long MOD = 1_000_000_007;

    public static void main(String[] args) {
        Scanner in = new Scanner(System.in);
        int n = in.nextInt(), m = in.nextInt(), k = Math.min(m, n - 1);
        long above = 1, below = 1;
        for (int i = 1; i <= k; i++) {
            above = above * (m + n - 1 - k + i) % MOD;
            below = below * i % MOD;
        }
        for (long e = MOD - 2; e > 0; e >>= 1) {            // above * below^(MOD - 2)
            if ((e & 1) == 1) above = above * below % MOD;
            below = below * below % MOD;
        }
        System.out.println(above);
    }
}
```

**Main traps:**

- n − 1 bars, not n.
- Equal apples: not n^m.
- No `/` on remainders.

**What to say in one breath:** "I walk along the children. A star means give an apple, a bar means next child. Every distribution is one row of m stars and n minus 1 bars, and every row is one distribution. So the answer is n plus m minus 1 choose m, computed with two products and one modular inverse."
